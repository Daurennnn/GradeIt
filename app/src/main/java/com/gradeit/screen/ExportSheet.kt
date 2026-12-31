package com.gradeit

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

/** The export window: format, size, quality, name and folder, for one clip or many. The choices are remembered. */
object ExportSheet {
    private const val FOLDER = 31; private var reopen: (() -> Unit)? = null
    /** Answer of the folder picker. True when it was meant for this window. */
    fun result(a: Activity, q: Int, r: Int, i: Intent?): Boolean { if (q != FOLDER) return false; val u = i?.data; if (r == Activity.RESULT_OK && u != null) { runCatching { a.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }; Prefs(a).outTree = u.toString() }; reopen?.invoke(); return true }

    /** Opens the window for these clips. [frame] = one frame of a video at [frameMs] as a photo. */
    fun show(a: Activity, clips: List<Clip>, frameMs: Long = 0, frame: Boolean = false) {
        if (clips.isEmpty()) return; val p = Prefs(a); val video = clips.any { it.video } && !frame; val photo = clips.any { !it.video } || frame; val s = p.spec(); s.frame = frame; Exporter.frameMs = frameMs; val d = Dialog(a); val dp = { v: Float -> a.dp(v).toInt() }
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18f), dp(16f), dp(18f), dp(10f)) }; val sum = TextView(a).apply { textSize = Tok.CAPTION; setTextColor(Tok.FAINT); setPadding(0, dp(10f), 0, 0) }
        fun estimate() { val c = clips.first(); sum.text = buildString { if (s.resolve) append("One .zip with the original files, a LUT for each grade, a timeline and a script" + if (p.outTree == null) ", into Documents / ${p.folder}" else "") else if (s.lut) append("33 × 33 × 33 colours" + if (p.outTree == null) ", into Documents / ${p.folder}" else "") else if (video) { val v = clips.first { it.video }; val (w, h) = Exporter.videoSize(v, s); val mb = Exporter.mbit(w, h, if (s.fps > 0) s.fps else v.fps, s); val sec = (v.end - v.inUs) / 1e6f; append(String.format(Locale.US, "%d × %d · %.0f Mbit/s · about %.0f MB", w, h, mb, mb * sec / 8)); if (Exporter.encoder(s.codec, w, h) == null) append("\nThis phone can't encode this. Choose another format or size.") } else { val (w, h) = c.geo.size(c.w, c.h); val k = if (s.long == 0) 1f else minOf(1f, s.long.toFloat() / maxOf(w, h)); append("${(w * k).toInt()} × ${(h * k).toInt()} pixels") }} }
        var from = 0; var till = 0
        fun details() { for (i in from until till) col.getChildAt(i).visibility = if (s.lut || s.resolve) android.view.View.GONE else android.view.View.VISIBLE }          // a LUT has no size or quality
        fun head(t: String) = col.addView(TextView(a).apply { text = t; textSize = Tok.CAPTION; setTextColor(Theme.soft); setPadding(0, dp(10f), 0, 0) })
        fun chips(names: List<String>, sel: () -> Int, set: (Int) -> Unit) { val l = LinearLayout(a); val v = names.map { n -> uiButton(a, n, Variant.CHOICE) }; fun paint() = v.forEachIndexed { i, t -> t.isSelected = i == sel() }
            v.forEachIndexed { i, t -> t.setOnClickListener { set(i); paint(); estimate() }; l.addView(t, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) leftMargin = dp(6f) }) }; paint(); col.addView(HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(l) }) }
        col.addView(TextView(a).apply { text = if (frame) "Save this frame" else if (clips.size == 1) "Export" else "Export ${clips.size} clips"; textSize = Tok.TITLE; setTextColor(Color.WHITE) })
        if (!frame) { head("What"); chips(listOf(if (video && photo) "Videos and photos" else if (video) "Video" else "Photo", "LUT (.cube)", "DaVinci Resolve"), { if (s.resolve) 2 else if (s.lut) 1 else 0 }) { s.lut = it == 1; s.resolve = it == 2; details(); if (it > 0) a.pill("Masks, qualifier blur, sharpening, grain and glow can't be part of a LUT", true) } }
        from = col.childCount
        if (video) { val names = listOf("H.264", "H.265", "H.265 10-bit", "AV1"); head("Video format"); chips(names, { s.codec.ordinal }) { s.codec = VCodec.values()[it]; p.codec = it }
            val most = clips.filter { it.video }.maxOf { val (w, h) = it.geo.size(it.w, it.h); minOf(w, h) }; val sh = listOf(0, 2160, 1440, 1080, 720, 480).filter { it < most }; head("Size (shorter side)"); chips(sh.map { if (it == 0) "Original" else if (it == 2160) "4K" else "$it" }, { sh.indexOf(s.short).coerceAtLeast(0) }) { s.short = sh[it]; p.short = s.short }
            val f = listOf(0f, 60f, 50f, 30f, 25f, 24f); head("Frames per second"); chips(f.map { if (it == 0f) "Original" else "%.0f".format(it) }, { f.indexOf(s.fps).coerceAtLeast(0) }) { s.fps = f[it]; p.fps = s.fps }
            head("Quality"); chips(listOf("Small", "Good", "High", "Master", if (s.mbit > 0) "${s.mbit.toInt()} Mbit/s" else "Own …"), { if (s.mbit > 0) 4 else s.quality }) { if (it < 4) { s.mbit = 0f; s.quality = it; p.vQuality = it; p.mbit = 0f } else { val e = themedEdit(a, if (s.mbit > 0) "${s.mbit.toInt()}" else "50", "Mbit/s").apply { inputType = 2 }; themedDialog(a, "Bit rate", "In Mbit/s, from 1 to 400. More means better quality and larger files.", e.apply { check = { q -> if (q.toFloatOrNull()?.let { it in 1f..400f } == true) null else "Type a number from 1 to 400" } }) { e.text.toString().toFloatOrNull()?.let { v -> s.mbit = v.coerceIn(1f, 400f); p.mbit = s.mbit; estimate() } } } }
            head("Sound"); chips(listOf("With sound", "Silent"), { if (s.sound) 0 else 1 }) { s.sound = it == 0; p.sound = s.sound }; if (clips.any { it.video && (it.inUs > 0 || it.outUs > 0) }) { head("Part"); chips(listOf("In to out", "Whole clip"), { if (s.trim) 0 else 1 }) { s.trim = it == 0 } } }
        if (photo) { head("Photo format"); chips(PFormat.values().map { it.label.substringBefore(" (") + if (it == PFormat.TIFF) " 16-bit" else "" }, { s.photo.ordinal }) { s.photo = PFormat.values()[it]; p.photo = it }; val q = listOf(80, 90, 95, 100); head("JPEG and WebP quality"); chips(q.map { "$it" }, { q.indexOf(s.jpeg).coerceAtLeast(0) }) { s.jpeg = q[it]; p.jpeg = s.jpeg }
            val most = clips.filter { !it.video || frame }.maxOf { val (w, h) = it.geo.size(it.w, it.h); maxOf(w, h) }; val l = listOf(0, 6000, 4096, 2048, 1350, 1080).filter { it < most }; head("Size (longer side)"); chips(l.map { if (it == 0) "Original" else "$it" }, { l.indexOf(s.long).coerceAtLeast(0) }) { s.long = l[it]; p.long = s.long } }
        till = col.childCount
        head("Folder and name"); val lbl = TextView(a).apply { text = Output(a, p).label(); textSize = Tok.LABEL; setTextColor(Color.WHITE) }; col.addView(lbl)
        val fr = LinearLayout(a); fun b(t: String, f: () -> Unit) = uiButton(a, t, Variant.GHOST) { f() }.apply { textSize = Tok.LABEL; setPadding(0, 0, dp(18f), 0) }
        fr.addView(b("Choose folder") { reopen = { show(a, clips, frameMs, frame) }; d.dismiss(); runCatching { a.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), FOLDER) }.onFailure { a.pill("This phone has no folder picker") } }); if (p.outTree != null) fr.addView(b("Use gallery folders") { p.outTree = null; lbl.text = Output(a, p).label(); estimate() }); fr.addView(b("Name ending: ${s.suffix.ifEmpty { "none" }}") { val e = themedEdit(a, s.suffix); themedDialog(a, "Name ending", "Added to the name of the original.", e) { p.suffix = e.text.toString(); s.suffix = p.suffix; d.dismiss(); show(a, clips, frameMs, frame) } }); col.addView(HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(fr) })
        col.addView(sum); estimate(); val end = LinearLayout(a).apply { gravity = Gravity.END }; fun e(t: String, v: Variant, f: () -> Unit) = uiButton(a, t, v) { f() }
        end.addView(e("Cancel", Variant.GHOST) { d.dismiss() }.apply { setTextColor(Tok.TEXT) }); end.addView(e("Export", Variant.PRIMARY) { d.dismiss(); Library.save(a); if (android.os.Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) a.requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 5); ExportService.add(a, clips, s); QueueSheet.show(a) }.apply { setPadding(dp(28f), 0, dp(28f), 0) }, LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(4f), dp(6f), dp(18f), dp(10f)) }); (end.getChildAt(0).layoutParams as LinearLayout.LayoutParams).topMargin = dp(6f); val scroll = ScrollView(a).apply { addView(col); isVerticalScrollBarEnabled = false }
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.surface); cornerRadius = Theme.r(a.dp(22f)); setStroke(dp(1f), Theme.a(0x40)) }; addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f)); addView(end) }
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); d.setContentView(box); d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0)); val m = a.resources.displayMetrics; col.measure(View.MeasureSpec.makeMeasureSpec((m.widthPixels * .94f).toInt().coerceAtMost(dp(560f)), View.MeasureSpec.AT_MOST), 0); d.window?.setLayout((m.widthPixels * .94f).toInt().coerceAtMost(dp(560f)), (col.measuredHeight + dp(70f)).coerceAtMost((m.heightPixels * .88f).toInt())); d.show()
    }
}

/** Shows the running exports; can be closed, the work goes on. */
object QueueSheet {
    /** Opens the list of exports. */
    fun show(a: Activity) {
        val d = Dialog(a); val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; val p = a.dp(18f).toInt(); setPadding(p, p, p, a.dp(8f).toInt()); background = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.surface); cornerRadius = Theme.r(a.dp(22f)); setStroke(a.dp(1f).toInt(), Theme.a(0x40)) } }
        fun fill() { if (a.isDestroyed) return; col.removeAllViews(); col.addView(TextView(a).apply { text = if (ExportService.busy) "Exporting" else "Exports"; textSize = Tok.TITLE; setTextColor(Color.WHITE) })
            for (j in ExportService.jobs.takeLast(8)) { val t = when (j.state) { 0 -> "waiting"; 1 -> "${(j.progress * 100).toInt()} %"; 2 -> "done in ${j.took / 1000} s"; 4 -> "stopped"; else -> "failed: ${j.error}" }; col.addView(TextView(a).apply { text = (if (j.proxy) "Proxy · " else "") + j.clip.name + "\n" + t; textSize = Tok.LABEL; setTextColor(if (j.state == 3) 0xFFFF8A65.toInt() else Color.WHITE); setPadding(0, a.dp(10f).toInt(), 0, a.dp(4f).toInt()); if (j.state == 2 && j.files.isNotEmpty()) { text = "$text  ·  tap to share"; setOnClickListener { share(a, j) } } }); if (j.state == 1) col.addView(ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progress = (j.progress * 100).toInt(); progressTintList = android.content.res.ColorStateList.valueOf(Theme.accent) }, LinearLayout.LayoutParams(-1, a.dp(6f).toInt())) }
            val r = LinearLayout(a).apply { gravity = Gravity.END }; fun b(t: String, f: () -> Unit) = uiButton(a, t, Variant.GHOST) { f() }
                if (ExportService.busy) r.addView(b("Stop all") { ExportService.jobs.forEach { it.cancel.on = true } }); r.addView(b(if (ExportService.busy) "In the background" else "Close") { d.dismiss() }); col.addView(r) }
        fill(); val l = { fill() }; ExportService.listeners.add(l); d.setOnDismissListener { ExportService.listeners.remove(l) }; d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); d.setContentView(ScrollView(a).apply { addView(col) }); d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0)); d.window?.setLayout((a.resources.displayMetrics.widthPixels * .9f).toInt().coerceAtMost(a.dp(520f).toInt()), -2); d.show()
    }
    /** Hands a finished file to another app. */
    private fun share(a: Activity, j: Job) = runCatching { val u = j.files.first(); a.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(a.contentResolver.getType(u) ?: "*/*").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share")) }.onFailure { a.pill("No app can take this file") }
}
