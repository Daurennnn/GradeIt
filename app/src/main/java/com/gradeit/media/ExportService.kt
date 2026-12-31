package com.gradeit

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

/** One entry of the queue: an export, or a proxy when [proxy] is set. */
class Job(val clip: Clip, val spec: Spec, val proxy: Boolean) { @Volatile var progress = 0f; @Volatile var state = 0 /* 0 waits, 1 runs, 2 done, 3 failed, 4 stopped */; @Volatile var error: String? = null; @Volatile var files: List<Uri> = emptyList(); val cancel = Cancel(); var took = 0L }

/** The export queue. Runs as a service with a notification, so exports go on while other apps are open or the screen is off. */
class ExportService : Service() {
    override fun onBind(i: Intent?): IBinder? = null
    private var wake: PowerManager.WakeLock? = null
    /** Notification icon, drawn here: two overlapping circles. */
    private val icon by lazy { val b = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b); val p = android.graphics.Paint(1).apply { color = -1; style = android.graphics.Paint.Style.STROKE; strokeWidth = 4f }; c.drawCircle(18f, 24f, 13f, p); c.drawCircle(30f, 24f, 13f, p); android.graphics.drawable.Icon.createWithBitmap(b) }
    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i?.action == "stop") { jobs.forEach { it.cancel.on = true }; return START_NOT_STICKY }
        val n = getSystemService(NotificationManager::class.java); n.createNotificationChannel(NotificationChannel("export", "Exports", NotificationManager.IMPORTANCE_LOW))
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, note("Exporting", 0f), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(1, note("Exporting", 0f))
        if (running) return START_NOT_STICKY; running = true
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "gradeit:export").apply { acquire(6 * 3600_000L) }
        Thread({ while (true) { val j = synchronized(jobs) { jobs.firstOrNull { it.state == 0 } } ?: break; work(j, n) }
            running = false; runCatching { wake?.release() }; Handler(Looper.getMainLooper()).post { if (!running && jobs.any { it.state == 0 }) { onStartCommand(null, 0, 0); return@post }          // something came in at the last moment
                stopForeground(STOP_FOREGROUND_REMOVE); val ok = jobs.count { it.state == 2 && !it.proxy }; if (ok > 0) n.notify(2, Notification.Builder(this, "export").setSmallIcon(icon).setContentTitle(if (ok == 1) "Export finished" else "$ok exports finished").setAutoCancel(true).setContentIntent(open()).build()); stopSelf(); tell() } }, "gradeit-export").start()
        return START_NOT_STICKY
    }
    /** Android 15 and later allow six hours a day in the background; then everything has to end at once. */
    override fun onTimeout(startId: Int, type: Int) { jobs.forEach { it.cancel.on = true }; stopSelf() }
    /** Does one job of the queue. */
    private fun work(j: Job, n: NotificationManager) {
        j.state = 1; tell(); val t0 = System.currentTimeMillis(); var last = 0L
        val p = { v: Float -> j.progress = v; val now = System.currentTimeMillis(); if (now - last > 400) { last = now; n.notify(1, note((if (j.proxy) "Proxy: " else "") + j.clip.name, v)); tell() } }
        try { j.cancel.check(); if (j.proxy) Proxy.make(this, j.clip, Prefs(this).proxySize, j.cancel, p) else j.files = Exporter.run(this, j.clip, j.spec, j.cancel, p); j.state = 2 }
        catch (e: Cancel.Stopped) { j.state = 4 } catch (e: Throwable) { Crash.note(if (j.proxy) "proxy" else "export", e); j.error = if (e is OutOfMemoryError) "not enough memory" else e.message ?: e.javaClass.simpleName; j.state = 3 }
        j.took = System.currentTimeMillis() - t0; tell()
    }
    /** What a tap on the notification opens. */
    private fun open() = PendingIntent.getActivity(this, 0, Intent(this, LibraryActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    /** The notification with its progress. */
    private fun note(t: String, p: Float): Notification = Notification.Builder(this, "export").setSmallIcon(icon).setContentTitle(t).setProgress(100, (p * 100).toInt(), p <= 0f).setOngoing(true).setContentIntent(open())
        .addAction(Notification.Action.Builder(null, "Stop", PendingIntent.getService(this, 1, Intent(this, ExportService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)).build()).build()

    companion object {
        val jobs = java.util.concurrent.CopyOnWriteArrayList<Job>(); @Volatile private var running = false
        /** Screens that show the queue. */
        val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>(); private val main = Handler(Looper.getMainLooper())
        fun tell() { main.post { listeners.forEach { it() } } }
        /** Adds work. The clip is copied, so later changes don't touch a waiting export. */
        fun add(ctx: Context, l: List<Clip>, s: Spec, proxy: Boolean = false) { synchronized(jobs) { jobs.removeAll(jobs.filter { it.state >= 2 }.toSet()); if (s.resolve && !proxy) { s.group = l.map { Clip.from(it.toJson()) }; jobs.add(Job(s.group.first(), s, false)) } else for (c in l) if (!proxy || jobs.none { it.proxy && it.clip.id == c.id && it.state < 2 }) jobs.add(Job(Clip.from(c.toJson()), s, proxy)) }; ctx.startForegroundService(Intent(ctx, ExportService::class.java)); tell() }
        val busy get() = jobs.any { it.state < 2 }
    }
}
