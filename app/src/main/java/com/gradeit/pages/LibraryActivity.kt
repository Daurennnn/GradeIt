package com.gradeit

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.util.Locale

/** First screen: all clips. Tap opens one, holding selects several, for exporting or for giving all of them the same grade. */
class LibraryActivity : Activity() {
    private lateinit var grid: GridView; private lateinit var empty: View; private lateinit var bar: LinearLayout; private lateinit var title: TextView; private lateinit var count: TextView; private val picked = LinkedHashSet<String>()
    private val clips get() = Library.all(this); private val tell = { queue() }; private lateinit var work: TextView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Crash.install(this); Theme.load(this); look = Theme.stamp; Haptics.on = Prefs(this).haptics; val dp = { v: Float -> dp(v).toInt() }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF0B0B0B.toInt()); fitsSystemWindows = true }
        fun t(s: String, z: Float, c: Int = Color.WHITE, f: (() -> Unit)? = null) = TextView(this).apply { text = s; textSize = z; setTextColor(c); gravity = Gravity.CENTER; setPadding(dp(12f), dp(9f), dp(12f), dp(9f)); if (f != null) { setOnClickListener { f() }; squishy() } }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14f), dp(16f), dp(8f), dp(8f)) }; title = t("GradeIt", 25f).apply { setPadding(0, 0, 0, 0); typeface = android.graphics.Typeface.create("sans-serif-medium", 0) }; top.addView(title); count = t("", 12.5f, 0xFF8A8A8A.toInt()); top.addView(count, LinearLayout.LayoutParams(0, -2, 1f)); count.gravity = Gravity.START; top.addView(t("⚙", 20f) { startActivity(Intent(this, SettingsActivity::class.java)) }.apply { contentDescription = "Settings" }); top.addView(t("+ Add", 14.5f, Theme.accent) { add() }.apply { background = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.surface2); cornerRadius = Theme.r(dp(12f).toFloat()) } }); root.addView(top)
        work = t("", 13f, Theme.accent) { QueueSheet.show(this) }.apply { visibility = View.GONE; setBackgroundColor(Theme.surface) }; root.addView(work, LinearLayout.LayoutParams(-1, -2))
        val mid = FrameLayout(this); grid = GridView(this).apply { numColumns = GridView.AUTO_FIT; columnWidth = dp(150f); verticalSpacing = dp(8f); horizontalSpacing = dp(8f); setPadding(dp(12f), dp(6f), dp(12f), dp(90f)); clipToPadding = false; stretchMode = GridView.STRETCH_COLUMN_WIDTH; selector = android.graphics.drawable.ColorDrawable(0)
            setOnItemClickListener { _, _, i, _ -> val c = clips[i]; if (picked.isNotEmpty()) toggle(c) else open(c) }; setOnItemLongClickListener { v, _, i, _ -> v.buzz(android.view.HapticFeedbackConstants.LONG_PRESS); toggle(clips[i]); true } }; mid.addView(grid)
        empty = t("Add videos, photos or RAW files to start.\n\nYour files are never changed: every grade is kept as settings, and an export makes a new file.", 14f, 0xFF9A9A9A.toInt()) { add() }.apply { setPadding(dp(40f), 0, dp(40f), 0) }; mid.addView(empty, FrameLayout.LayoutParams(-1, -1)); root.addView(mid, LinearLayout.LayoutParams(-1, 0, 1f))
        bar = LinearLayout(this).apply { setBackgroundColor(Theme.surface); visibility = View.GONE }; for ((n, f) in listOf<Pair<String, () -> Unit>>("Export" to { ExportSheet.show(this, chosen()) }, "Paste grade" to { paste() }, "Proxies" to { proxies() }, "Remove" to { remove() })) bar.addView(t(n, 13.5f, if (n == "Remove") 0xFFFF6E6E.toInt() else Color.WHITE, f).apply { setPadding(0, dp(16f), 0, dp(16f)) }, LinearLayout.LayoutParams(0, -2, 1f)); root.addView(bar)
        setContentView(root); grid.adapter = adapter; if (b == null) receive(intent)
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); receive(i) }
    private var look = 0
    /** Back in front, e.g. from the settings: a new style shows at once. */
    override fun onResume() { super.onResume(); Theme.load(this); if (look != Theme.stamp) { recreate(); return }; refresh(); ExportService.listeners.add(tell); queue() }
    override fun onPause() { super.onPause(); ExportService.listeners.remove(tell) }
    @Deprecated("Deprecated in Java") override fun onBackPressed() { if (picked.isNotEmpty()) { picked.clear(); refresh() } else @Suppress("DEPRECATION") super.onBackPressed() }

    /** The selected clips. */
    private fun chosen() = clips.filter { it.id in picked }
    /** Selects a clip or takes it out. */
    private fun toggle(c: Clip) { if (!picked.remove(c.id)) picked.add(c.id); refresh() }
    /** Opens the editor, or says that the file is gone. */
    private fun open(c: Clip) { if (!canRead(c)) { themedDialog(this, "File not found", "“${c.name}” was moved or deleted, or this app may no longer read it. Remove it from the list?", ok = "Remove", danger = true) { Library.remove(this, c); refresh() }; return }; startActivity(Intent(this, EditorActivity::class.java).putExtra("id", c.id)) }
    /** Whether the file is still there and may be read. */
    private fun canRead(c: Clip) = runCatching { contentResolver.openFileDescriptor(c.uri, "r")!!.close() }.isSuccess
    /** Shows the present list and selection. */
    private fun refresh() { val n = clips.size; empty.visibility = if (n == 0) View.VISIBLE else View.GONE; count.text = if (picked.isNotEmpty()) "${picked.size} selected" else if (n == 0) "" else "$n clip" + if (n == 1) "" else "s"; bar.visibility = if (picked.isEmpty()) View.GONE else View.VISIBLE; adapter.notifyDataSetChanged() }
    /** Shows running and failed exports above the list. */
    private fun queue() { val b = ExportService.busy; val j = ExportService.jobs.firstOrNull { it.state == 1 }; val f = ExportService.jobs.count { it.state == 3 }; work.visibility = if (b || f > 0) View.VISIBLE else View.GONE; work.text = if (b) "${if (j?.proxy == true) "Making a proxy" else "Exporting"}: ${j?.clip?.name ?: ""} ${((j?.progress ?: 0f) * 100).toInt()} %" else "$f export${if (f == 1) "" else "s"} failed. Tap for details"; if (!b) adapter.notifyDataSetChanged() }

    /** Opens the phone's file picker. */
    private fun add() = startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("video/*", "image/*", "application/octet-stream")).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true).addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION), 1)
    @Deprecated("Deprecated in Java") override fun onActivityResult(q: Int, r: Int, i: Intent?) { if (ExportSheet.result(this, q, r, i)) return; if (q == 1 && r == RESULT_OK && i != null) take(i.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(i.data), true) }
    /** Files sent from other apps ("Share", "Open with"). */
    private fun receive(i: Intent?) { @Suppress("DEPRECATION") val l = when (i?.action) { Intent.ACTION_SEND -> listOfNotNull(i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)); Intent.ACTION_SEND_MULTIPLE -> i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM) ?: emptyList(); Intent.ACTION_VIEW, Intent.ACTION_EDIT -> listOfNotNull(i.data); else -> emptyList() }; if (l.isNotEmpty()) take(l, false) }
    /** Adds files. [keep] = Android can remember the permission to read them. */
    private fun take(l: List<Uri>, keep: Boolean) { count.text = "Reading …"; Thread { val fresh = ArrayList<Clip>(); var bad: String? = null
        for (u in l) try { val held = keep && runCatching { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
            // Without a lasting permission (shared files) the app keeps a copy of its own, or the clip would be gone tomorrow.
            val own = if (held) u else { val n = (Media.name(this, u) ?: "clip").replace(Regex("[^A-Za-z0-9 ._-]"), "_"); val f = java.io.File(java.io.File(getExternalFilesDir("shared") ?: filesDir, "${System.currentTimeMillis()}").apply { mkdirs() }, n); contentResolver.openInputStream(u)!!.use { a -> f.outputStream().use { a.copyTo(it, 1 shl 18) } }; Uri.fromFile(f) }
            fresh.add(Clip.open(this, own)) } catch (e: Throwable) { Crash.note("add ${Media.name(this, u)}", e); bad = if (e is SecurityException) "The other app didn't allow reading this file. Add it with + instead" else "${Media.name(this, u) ?: "File"}: ${e.message}" }
        runOnUiThread { if (isDestroyed) return@runOnUiThread; clips.addAll(0, fresh); Library.save(this); refresh(); bad?.let { pill(it, true) }; val big = Prefs(this).autoProxy; if (big > 0) fresh.filter { it.video && minOf(it.w, it.h) > big }.takeIf { it.isNotEmpty() }?.let { ExportService.add(this, it, Prefs(this).spec(), true) }; if (fresh.size == 1 && bad == null) open(fresh[0]) } }.start() }
    /** Gives the copied grade to the selected clips. */
    private fun paste() { val g = EditorActivity.heldGrade; if (g == null) { pill("First open a clip and choose ⋮ → Copy the whole grade", true); return }; val l = chosen(); for (c in l) { c.grade = g.copy(); Thumbs.file(this, c).delete() }; Library.save(this); picked.clear(); refresh(); pill("Grade given to ${l.size} clip" + if (l.size == 1) "" else "s") }
    /** Makes proxies for the selected videos. */
    private fun proxies() { val l = chosen().filter { it.video && Proxy.uri(this, it) == null }; if (l.isEmpty()) pill("These clips need no proxy or have one") else { ExportService.add(this, l, Prefs(this).spec(), true); picked.clear(); refresh() } }
    /** Takes the selected clips out of the list; the files stay. */
    private fun remove() { val l = chosen(); themedDialog(this, "Remove ${l.size} clip${if (l.size == 1) "" else "s"}?", "The files stay on the phone. The grades are lost.", ok = "Remove", danger = true) { l.forEach { Library.remove(this, it) }; picked.clear(); refresh() } }

    private val adapter = object : BaseAdapter() {
        override fun getCount() = clips.size; override fun getItem(i: Int) = clips[i]; override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, old: View?, p: ViewGroup?): View { val c = clips[i]; val v = old as? FrameLayout ?: FrameLayout(this@LibraryActivity).apply { clipToOutline = true; outlineProvider = object : android.view.ViewOutlineProvider() { override fun getOutline(q: View, o: android.graphics.Outline) = o.setRoundRect(0, 0, q.width, q.height, Theme.r(context.dp(12f))) }; addView(ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }, FrameLayout.LayoutParams(-1, dp(112f).toInt())); addView(TextView(context).apply { textSize = 11.5f; setTextColor(Color.WHITE); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE; setPadding(dp(6f).toInt(), dp(4f).toInt(), dp(6f).toInt(), dp(4f).toInt()); setBackgroundColor(0xB0000000.toInt()) }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)); addView(TextView(context).apply { textSize = 10.5f; setTextColor(Color.WHITE); setPadding(dp(5f).toInt(), dp(2f).toInt(), dp(5f).toInt(), dp(2f).toInt()); setBackgroundColor(0x90000000.toInt()) }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END)) }
            val im = v.getChildAt(0) as ImageView; im.tag = c.id; im.setBackgroundColor(Theme.surface); im.setImageBitmap(null); Thumbs.get(this@LibraryActivity, c) { b -> runOnUiThread { if (im.tag == c.id && b != null) im.setImageBitmap(b) } }?.let { im.setImageBitmap(it) }; (v.getChildAt(1) as TextView).text = c.name; val s = c.us / 1_000_000; (v.getChildAt(2) as TextView).text = (if (c.video) String.format(Locale.US, "▶ %d:%02d", s / 60, s % 60) else if (c.raw) "RAW" else "Photo") + (if (c.grade.touched) "  ●" else "") + (if (c.video && Proxy.uri(this@LibraryActivity, c) != null) "  P" else "")
            v.foreground = if (c.id in picked) android.graphics.drawable.GradientDrawable().apply { setColor(Theme.a(0x30)); setStroke(dp(3f).toInt(), Theme.accent) } else null; v.contentDescription = c.name; return v }
    }
}
