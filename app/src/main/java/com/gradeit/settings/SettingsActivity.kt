package com.gradeit

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*

/** Settings and explanations. */
class SettingsActivity : Activity() {
    private lateinit var col: LinearLayout; private val p by lazy { Prefs(this) }
    override fun onCreate(b: Bundle?) { super.onCreate(b); build() }
    override fun onResume() { super.onResume(); if (::col.isInitialized) build() }

    /** Builds the list of settings. */
    private fun build() {
        Theme.load(this); col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14f).toInt(), 0, dp(14f).toInt(), dp(40f).toInt()) }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Tok.BG); fitsSystemWindows = true; addView(screenHeader("Settings")); addView(ScrollView(this@SettingsActivity).apply { addView(col); isVerticalScrollBarEnabled = false }, LinearLayout.LayoutParams(-1, 0, 1f)) }
        section("Preview")
        choice("Preview quality", "Automatic lowers it only while a video plays too slowly. Exports always have full quality", listOf("Automatic", "Full", "Half", "Quarter"), listOf(0, 1, 2, 4).indexOf(p.quality)) { p.quality = listOf(0, 1, 2, 4)[it] }
        toggle("Use proxies", "Small stand-ins for large videos, for smooth scrubbing. Only for looking; exports use the original", p.useProxy) { p.useProxy = it }
        choice("Proxy size", "Shorter side in pixels. Counts for new proxies", listOf("540", "720", "1080"), listOf(540, 720, 1080).indexOf(p.proxySize)) { p.proxySize = listOf(540, 720, 1080)[it] }
        choice("Make proxies by itself", "For newly added videos larger than this", listOf("Never", "Above 1080p", "Above 4K"), listOf(0, 1080, 2160).indexOf(p.autoProxy)) { p.autoProxy = listOf(0, 1080, 2160)[it] }
        action("Delete all proxies", "${Proxy.size(this) / 1_000_000} MB in use") { Proxy.clear(this); build() }
        section("Export")
        action("Output folder", Output(this, p).label()) { ExportFolder.pick(this) }; if (p.outTree != null) action("Use the gallery folders again", "Movies and Pictures / ${p.folder}") { p.outTree = null; build() }
        action("Name of the gallery folder", p.folder) { val e = themedEdit(this, p.folder); e.check = { q -> if (q.isBlank()) "Type a name" else if (q.any { it in "/\\:*?\"<>|" }) "A folder name can't contain / \\ : * ? \" < > |" else null }; themedDialog(this, "Folder", content = e) { p.folder = e.text.toString(); build() } }
        toggle("Keep photo details", "Date, camera and place of the original go into exported JPEGs", p.keepExif) { p.keepExif = it }
        section("Look and feel")
        choice("Theme colour", null, Theme.NAMES, p.themeColor) { p.themeColor = it; recreate() }; choice("App style", "Corners of buttons, menus and windows. Nodes and controls stay as they are", Theme.CORNER_NAMES, p.corners) { p.corners = it; recreate() }; toggle("Vibration", null, p.haptics) { p.haptics = it; Haptics.on = it }
        section("Help"); for (t in Tool.values()) action(t.label, t.help.substringBefore('\n').take(90)) { helpDialog(this, t.label, t.help) }; action("Reading the scopes", "Waveform, parade, vectorscope, histogram, CIE") { helpDialog(this, "Scopes", Scope.values().joinToString("\n\n") { "${it.label}: ${it.hint}." }) }; action("How grading works here", "The four steps") { helpDialog(this, "How grading works here", EditorActivity.HELP) }
        section("App"); action("Error log", Crash.history(this).size.let { if (it == 0) "No errors so far" else "$it reports" }) { startActivity(Intent(this, ErrorLogActivity::class.java)) }; action("What this phone can encode", "Video formats and sizes") { helpDialog(this, "Encoders", VCodec.values().joinToString("\n") { c -> c.label.substringBefore(" (") + ": " + (listOf(4320, 2160, 1440, 1080, 720).firstOrNull { Exporter.encoder(c, it * 16 / 9 / 2 * 2, it) != null }?.let { "up to ${it}p" } ?: "no") }) }
        action("GradeIt ${packageManager.getPackageInfo(packageName, 0).versionName}", "Open source, MIT licence. No ads, no internet permission") {}
        setContentView(root)
    }
    /** Heading of a group. */
    private fun section(t: String) = col.addView(TextView(this).apply { text = t; textSize = Tok.BODY; setTextColor(Theme.accent); setPadding(dp(4f).toInt(), dp(20f).toInt(), 0, dp(6f).toInt()) })
    /** One line of the settings; [end] = what stands on the right. */
    private fun card(t: String, sub: String?, end: View?, f: () -> Unit) { val l = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14f).toInt(), dp(12f).toInt(), dp(14f).toInt(), dp(12f).toInt()); minimumHeight = dp(56f).toInt(); look(Variant.CARD); setOnClickListener { f() } }; val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; v.addView(TextView(this).apply { text = t; textSize = Tok.ACTION; setTextColor(Color.WHITE) }); sub?.let { s -> v.addView(TextView(this).apply { text = s; textSize = Tok.CAPTION; setTextColor(Tok.FAINT) }) }; l.addView(v, LinearLayout.LayoutParams(0, -2, 1f)); end?.let { l.addView(it) }; col.addView(l, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(Tok.XS).toInt() }) }
    /** A line that does something. */
    private fun action(t: String, sub: String?, f: () -> Unit) = card(t, sub, null, f)
    /** A line with a switch. */
    private fun toggle(t: String, sub: String?, on: Boolean, f: (Boolean) -> Unit) { val s = Switch(this).apply { isChecked = on; thumbTintList = android.content.res.ColorStateList.valueOf(if (on) Theme.accent else 0xFFBBBBBB.toInt()); trackTintList = android.content.res.ColorStateList.valueOf(Theme.a(0x60)); isClickable = false; isFocusable = false; contentDescription = t }; card(t, sub, s) { f(!on); val y = (col.parent as ScrollView).scrollY; build(); (col.parent as ScrollView).let { v -> v.post { v.scrollTo(0, y) } } } }
    /** A line with a choice of several. */
    private fun choice(t: String, sub: String?, l: List<String>, cur: Int, f: (Int) -> Unit) { val v = TextView(this).apply { text = l.getOrElse(cur) { l[0] }; textSize = Tok.LABEL; setTextColor(Theme.accent); setPadding(dp(10f).toInt(), dp(6f).toInt(), 0, dp(6f).toInt()) }; card(t, sub, v) { dropdown(v, l, cur) { val y = (col.parent as ScrollView).scrollY; f(it); if (!isFinishing) { build(); (col.parent as ScrollView).let { s -> s.post { s.scrollTo(0, y) } } } } } }
    @Deprecated("Deprecated in Java") override fun onActivityResult(q: Int, r: Int, i: Intent?) { ExportFolder.result(this, q, r, i) }
}

/** The folder picker, outside the export window. */
object ExportFolder { private const val Q = 41
    /** Opens the picker. */
    fun pick(a: Activity) { runCatching { a.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), Q) }.onFailure { a.pill("This phone has no folder picker") } }
    /** Remembers the folder that was picked. */
    fun result(a: Activity, q: Int, r: Int, i: Intent?) { val u: Uri = i?.data ?: return; if (q == Q && r == Activity.RESULT_OK) { runCatching { a.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }; Prefs(a).outTree = u.toString() } } }
