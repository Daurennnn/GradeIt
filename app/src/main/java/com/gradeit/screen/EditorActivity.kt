package com.gradeit

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.os.Bundle
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.widget.*
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The grading desk. From top to bottom: bar, picture, time line (videos), scopes, nodes, tools, controls. Held sideways, the picture is on the left and
 * the controls on the right. This class holds the clip and the undo steps; pictures come from [Stage], controls from [Panels].
 */
class EditorActivity : Activity(), Stage.Listener, Desk {
    override val act: Activity get() = this
    override lateinit var clip: Clip; override var index = 0; /** The open node. Mixers and mattes can't be opened; then the nearest ordinary node is. */
    override val node: Node get() { val l = clip.grade.nodes; val i = index.coerceIn(0, l.size - 1); index = if (l[i].kind == Kind.NODE) i else l.indices.filter { l[it].kind == Kind.NODE }.minByOrNull { kotlin.math.abs(it - i) } ?: 0; return l[index] }
    override lateinit var stage: Stage; override lateinit var over: Overlay; override var hist: ((IntArray) -> Unit)? = null; override var spots: ((List<Mark>) -> Unit)? = null; /** The last small copy of the picture. */ @Volatile private var small: Triple<IntArray, Int, Int>? = null; override var chan = 0; override var winAt = 0; override var page = 0; override var viewKind = 0
    private lateinit var prefs: Prefs; private lateinit var tex: TextureView; private lateinit var box: FrameLayout; private lateinit var scope: ScopeView; private lateinit var nodes: LinearLayout; private lateinit var tabs: LinearLayout; private lateinit var groups: LinearLayout; private var strip: View? = null; private lateinit var body: FrameLayout; private lateinit var title: TextView; private lateinit var info: TextView
    private var time: TimeLine? = null; private var clock: TextView? = null; private var playBtn: TextView? = null; private lateinit var undoBtn: TextView; private lateinit var redoBtn: TextView
    private var tool = Tool.WHEELS; private val panels by lazy { Panels(this) }; private var pw = 16; private var ph = 9; private var posMs = 0L; private var split = 0; private var picking: ((FloatArray, Float, Float) -> Unit)? = null; private var ready = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); Theme.load(this); prefs = Prefs(this); Haptics.on = prefs.haptics; window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        clip = Library.find(this, intent.getStringExtra("id")) ?: run { finish(); return }
        stage = Stage(this, this); stage.quality = prefs.quality; b?.let { tool = pick(it.getString("tool") ?: "", Tool.WHEELS); index = it.getInt("node"); posMs = it.getLong("ms") }
        val (w, h) = clip.geo.size(clip.w, clip.h); pw = w; ph = h; remember(); build()
        stage.show(clip.grade, clip.input, clip.geo, look()); stage.open(clip, if (prefs.useProxy) Proxy.uri(this, clip) else null); if (posMs > 0) stage.seek(posMs)
        if (!prefs.seenHelp) { prefs.seenHelp = true; helpDialog(this, "How grading works here", HELP) }
    }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("tool", tool.name); o.putInt("node", index); o.putLong("ms", posMs) }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); stage.surfaceGone(); build() }
    private var style = -1
    /** Back from the settings: a new app style shows at once. */
    override fun onResume() { super.onResume(); Theme.load(this); if (style >= 0 && style != Theme.stamp) recreate(); style = Theme.stamp }
    override fun onPause() { super.onPause(); if (stage.playing) stage.play(false); Library.save(this); if (ready) stage.snapshot(720) { Thumbs.save(this, clip, it) } }
    override fun onDestroy() { super.onDestroy(); if (::stage.isInitialized) stage.close() }
    @Deprecated("Deprecated in Java") override fun onBackPressed() { if (full) { setFull(false) } else if (picking != null) { endPick() } else @Suppress("DEPRECATION") super.onBackPressed() }

    // ---------------- layout ----------------

    /** A text button or label of the editor. */
    private fun txt(t: String, s: Float, f: ((View) -> Unit)? = null) = TextView(this).apply { text = t; textSize = s; setTextColor(Tok.TEXT); gravity = Gravity.CENTER; maxLines = 1; val p = dp(9f).toInt(); setPadding(p, dp(6f).toInt(), p, dp(6f).toInt()); if (f != null) { look(Variant.ICON); setOnClickListener(f) } }
    /** Signs of the bar at the top: five of them have to leave room for the name. */
    private fun sign(t: String, s: Float, what: String, f: (View) -> Unit) = txt(t, s, f).apply { contentDescription = what; minWidth = dp(42f).toInt(); minimumWidth = minWidth }
    private val wide get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** Builds the screen for the way the phone is held. */
    private fun build() {
        val root = LinearLayout(this).apply { orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }; val sheet = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK); isClickable = true }
        // Upright, everything below the picture is one sheet lying over it; its top edge can be pulled. Held sideways: two columns.
        val left = if (wide) LinearLayout(this).apply { orientation = LinearLayout.VERTICAL } else sheet; val right = if (wide) LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Tok.PANEL) } else sheet
        // Bar
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }; bar.addView(sign("‹", 24f, "Back") { finish() }); val names = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; title = txt(clip.name, 13.5f).apply { gravity = Gravity.START; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE; setPadding(0, 0, 0, 0) }; info = txt("", 10f).apply { gravity = Gravity.START; setTextColor(Tok.FAINT); setPadding(0, 0, 0, 0) }; names.addView(title); names.addView(info); bar.addView(names, LinearLayout.LayoutParams(0, -2, 1f))
        undoBtn = sign("↶", 20f, "Undo") { undo() }; redoBtn = sign("↷", 20f, "Redo") { redo() }; bar.addView(undoBtn); bar.addView(redoBtn); bar.addView(sign("◧", 17f, "Compare and view") { v -> compareMenu(v) }); bar.addView(sign("⋮", 20f, "More") { v -> more(v) }); bar.addView(uiButton(this, "Export", Variant.SECONDARY) { ExportSheet.show(this, listOf(clip), stage.position()) }.apply { setTextColor(Tok.accent) }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(Tok.XS).toInt(); rightMargin = dp(Tok.S).toInt() }); (if (wide) left else root).addView(bar, LinearLayout.LayoutParams(-1, dp(Tok.TOUCH).toInt()))
        // Picture
        tex = TextureView(this).apply { isOpaque = false; surfaceTextureListener = object : TextureView.SurfaceTextureListener { override fun onSurfaceTextureAvailable(s: SurfaceTexture, w: Int, h: Int) { stage.surface(s, w, h) }; override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) { stage.surface(s, w, h) }; override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean { stage.surfaceGone(); return true }; override fun onSurfaceTextureUpdated(s: SurfaceTexture) {} } }
        val old = if (::over.isInitialized) over else null; over = Overlay(this).apply { old?.let { like(it); ratio = it.ratio; split = it.split } }; wire(); state = ScreenState(this); box = FrameLayout(this).apply { setBackgroundColor(Color.BLACK); addView(tex, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); addView(over, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); chip = txt("", Tok.LABEL) { plain() }.apply { visibility = View.GONE; background = android.graphics.drawable.GradientDrawable().apply { setColor(0xC0101010.toInt()); cornerRadius = Theme.r(dp(8f)); setStroke(dp(1f).toInt(), Theme.accent) }; foreground = Skin(context, Variant.ICON); setPadding(dp(Tok.M).toInt(), 0, dp(Tok.M).toInt(), 0) }; addView(state, FrameLayout.LayoutParams(-1, -1)); addView(chip, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { val m = dp(6f).toInt(); setMargins(m, m, m, m) }); addOnLayoutChangeListener { _, l, t, r, bt, ol, ot, or, ob -> if (r - l != or - ol || bt - t != ob - ot) post { fit(); stage.show(look()) /* the visible part changes with the room */ } } }
        val hPic = min(resources.displayMetrics.heightPixels * .4f, resources.displayMetrics.widthPixels * min(1f, ph.toFloat() / pw).coerceAtLeast(.5625f)).toInt(); if (wide) left.addView(box, LinearLayout.LayoutParams(-1, 0, 1f)) else sheet.addView(grip(sheet, hPic), LinearLayout.LayoutParams(-1, dp(20f).toInt()))
        // Time line
        time = null; if (clip.video) { val l = FrameLayout(this); val dark = { left: Boolean -> android.graphics.drawable.GradientDrawable(if (left) android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT else android.graphics.drawable.GradientDrawable.Orientation.RIGHT_LEFT, intArrayOf(0xFF000000.toInt(), 0xE0000000.toInt(), 0)) }
            time = timeLine(); l.addView(time, FrameLayout.LayoutParams(-1, -1))
            playBtn = txt("▶", 15f) { playPause() }.apply { contentDescription = "Play or pause"; background = dark(true); foreground = Skin(context, Variant.ICON) }; l.addView(playBtn, FrameLayout.LayoutParams(dp(48f).toInt(), -1, Gravity.START))
            clock = txt("0:00", 11f) { v -> frameMenu(v) }.apply { fontFeatureSettings = "tnum"; background = dark(false); foreground = Skin(context, Variant.ICON) }; l.addView(clock, FrameLayout.LayoutParams(dp(64f).toInt(), -1, Gravity.END)); left.addView(l, LinearLayout.LayoutParams(-1, dp(48f).toInt())) }
        // Scopes
        scope = ScopeView(this).apply { kinds = kinds(); zoom = prefs.vectorZoom; onPick = { i -> scopeMenu(this, i) }; onAdd = { addScope(this) }; onHide = { showScopes(false) }; onHist = { h -> hist?.invoke(h) }; warn = viewKind; onClip = { dark -> val d = (viewKind == 4 || viewKind == 5) != dark; val w = (viewKind == 4 || viewKind == 6) == dark; viewKind = if (d && w) 4 else if (d) 5 else if (w) 6 else 0; push() } }; stage.scopes = true; (if (wide) left else right).let { q -> q.addView(scope, LinearLayout.LayoutParams(-1, dp(if (wide) 96f else 88f).toInt())); noScope = txt("Show scopes", Tok.CAPTION) { showScopes(true) }.apply { setTextColor(Tok.FAINT) }; q.addView(noScope, LinearLayout.LayoutParams(-1, dp(40f).toInt())) }; showScopes(prefs.scopesOn)
        // Nodes, tools, controls
        nodes = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, dp(8f).toInt(), 0) }; strip = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(nodes, FrameLayout.LayoutParams(-2, -1)); setPadding(dp(8f).toInt(), 0, 0, 0) }; right.addView(strip, LinearLayout.LayoutParams(-1, dp(Tok.TOUCH).toInt()))
        tabs = LinearLayout(this).apply { setBackgroundColor(Theme.surface) }; right.addView(tabs, LinearLayout.LayoutParams(-1, dp(Tok.TOUCH).toInt())); groups = LinearLayout(this).apply { setBackgroundColor(Theme.surface) }; body = FrameLayout(this).apply { setBackgroundColor(Tok.PANEL) }; right.addView(body, LinearLayout.LayoutParams(-1, 0, 1f)); right.addView(groups, LinearLayout.LayoutParams(-1, dp(68f).toInt()))
        if (wide) { root.addView(left, LinearLayout.LayoutParams(0, -1, 1.25f)); root.addView(right, LinearLayout.LayoutParams(0, -1, 1f)) }
        else { val area = FrameLayout(this); home = hPic; val top = max(0, hPic - dp(prefs.lift).toInt()); area.addView(box, FrameLayout.LayoutParams(-1, max(dp(40f).toInt(), top), Gravity.TOP)); area.addView(sheet, FrameLayout.LayoutParams(-1, -1).apply { topMargin = top }); root.addView(area, LinearLayout.LayoutParams(-1, 0, 1f)) }
        root.fitsSystemWindows = true; setContentView(root); fillNodes(); fillTabs(); again(); marks(); info.text = if (ready) facts() else "Reading …"; tell()
        screen = root; hidden.clear(); fullBar = null; if (full) setFull(true)          // turning the phone keeps full screen
    }

    // ---------------- full screen ----------------

    private var full = false; private var screen: View? = null; private var fullBar: FrameLayout? = null; private var fullPlay: TextView? = null; private var boxHeight = 0
    private val hidden = ArrayList<Pair<View, Int>>()
    /** Only the picture, on the whole screen: everything else and the system bars are hidden. A tap shows or hides the two buttons, Back returns. */
    private fun setFull(on: Boolean) {
        val root = screen ?: return; full = on
        if (on) {
            if (picking != null) endPick()
            var v: View = box; while (v !== root) { val p = v.parent as android.view.ViewGroup; for (i in 0 until p.childCount) p.getChildAt(i).let { if (it !== v) { hidden.add(it to it.visibility); it.visibility = View.GONE } }; v = p }
            boxHeight = box.layoutParams.height; box.layoutParams = box.layoutParams.apply { height = -1 }; root.fitsSystemWindows = false; root.setPadding(0, 0, 0, 0)
            val bar = FrameLayout(this); fun button(t: String, what: String, g: Int, f: () -> Unit) = txt(t, 18f) { f() }.apply { contentDescription = what; minWidth = dp(52f).toInt(); minHeight = dp(52f).toInt(); background = android.graphics.drawable.GradientDrawable().apply { setColor(0x90101010.toInt()); cornerRadius = Theme.r(dp(14f)) }; bar.addView(this, FrameLayout.LayoutParams(-2, -2, g).apply { val m = dp(24f).toInt(); setMargins(m, m + dp(16f).toInt(), m, m) }) }
            button("✕", "Leave full screen", Gravity.TOP or Gravity.START) { setFull(false) }
            if (clip.video) fullStrip(bar)
            box.addView(bar, FrameLayout.LayoutParams(-1, -1)); fullBar = bar; showControls()
            if (over.mode != Overlay.Mode.SPLIT) over.mode = Overlay.Mode.VIEW; over.win = null; over.marks = emptyList()
        } else {
            fullBar?.let { box.removeView(it) }; fullBar = null; fullPlay = null; fullTime = null; fullClock = null
            hidden.forEach { it.first.visibility = it.second }; hidden.clear(); box.layoutParams = box.layoutParams.apply { height = boxHeight }; root.fitsSystemWindows = true; root.requestApplyInsets()
            again(); marks()
        }
        systemBars(!on); box.post { fit(); push() }
    }
    /** Shows or hides the status and navigation bars; a swipe from the edge brings hidden ones back for a moment. */
    @Suppress("DEPRECATION") private fun systemBars(show: Boolean) {
        if (android.os.Build.VERSION.SDK_INT >= 30) window.insetsController?.let { c -> val all = android.view.WindowInsets.Type.systemBars(); if (show) c.show(all) else { c.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; c.hide(all) } }
        else window.decorView.systemUiVisibility = if (show) 0 else View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
    /** A time line of this clip that moves the video and sets the In and Out points. */
    private fun timeLine() = TimeLine(this).apply { us = clip.us; inUs = clip.inUs; outUs = clip.outUs; fps = clip.fps; val pr = if (prefs.useProxy) Proxy.uri(this@EditorActivity, clip) else null; source(pr ?: clip.uri, clip.w, clip.h); keys = this@EditorActivity.keys(); ms = posMs
        onGrab = { if (stage.playing) stage.play(false) }; onSeek = { posMs = it; stage.seek(it); tick(); refreshKeys() }; onTrim = { clip.inUs = inUs; clip.outUs = outUs; time?.let { t -> t.inUs = inUs; t.outUs = outUs; t.invalidate() }; Library.save(this@EditorActivity) } }

    private var fullTime: TimeLine? = null; private var fullClock: TextView? = null
    private val hideControls = Runnable { if (!clip.video || stage.playing) fullBar?.let { b -> b.animate().alpha(0f).setDuration(250).withEndAction { b.visibility = View.GONE }.start() } }
    /** Shows the full screen controls. Like in video players they fade away after a few seconds, but stay while a video is paused. */
    private fun showControls(playing: Boolean = stage.playing) { val b = fullBar ?: return; b.animate().withEndAction(null).cancel(); b.alpha = 1f; b.visibility = View.VISIBLE; b.removeCallbacks(hideControls); if (!clip.video || playing) b.postDelayed(hideControls, 3000) }
    /** Play, time line and time along the lower edge. */
    private fun fullStrip(bar: FrameLayout) {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8f).toInt(), dp(6f).toInt(), dp(8f).toInt(), dp(6f).toInt()); background = android.graphics.drawable.GradientDrawable().apply { setColor(0xB0000000.toInt()); cornerRadius = Theme.r(dp(14f)) }; isClickable = true }
        fullPlay = txt(if (stage.playing) "❚❚" else "▶", 18f) { playPause() }.apply { contentDescription = "Play or pause"; gravity = Gravity.CENTER }; row.addView(fullPlay, LinearLayout.LayoutParams(dp(48f).toInt(), dp(48f).toInt()))
        fullTime = timeLine(); row.addView(fullTime, LinearLayout.LayoutParams(0, dp(56f).toInt(), 1f))
        fullClock = txt("", 12f).apply { gravity = Gravity.CENTER; minWidth = dp(56f).toInt() }; row.addView(fullClock, LinearLayout.LayoutParams(-2, -2))
        bar.addView(row, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { val m = dp(12f).toInt(); setMargins(m, 0, m, dp(28f).toInt()) }); tick()
    }

    /** Starts or stops the video; at the end it starts again from the In point. */
    private fun playPause() { if (!stage.playing && posMs * 1000 >= clip.end - 60_000) stage.seek(clip.inUs / 1000); val start = !stage.playing; stage.play(start); val t = if (start) "❚❚" else "▶"; playBtn?.text = t; fullPlay?.text = t; if (full) showControls(start) }
    /** Height the picture is fitted to when the phone is upright; its size stays when the sheet moves. */
    private var home = 0
    /** The handle on the top edge of the sheet: drag it to make the controls taller or lower (the picture stays as it is), double tap to set it back. */
    private fun grip(sheet: View, home: Int): View = object : View(this) {
        private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); private var from = 0f; private var start = 0; private var moved = false; private val taps = Taps()
        override fun onDraw(c: android.graphics.Canvas) { p.color = Tok.FAINT; c.drawRoundRect(width / 2f - dp(22f), height / 2f - dp(2f), width / 2f + dp(22f), height / 2f + dp(2f), dp(2f), dp(2f), p) }
        private fun to(top: Int) { val l = sheet.layoutParams as FrameLayout.LayoutParams; val whole = (sheet.parent as View).height; l.topMargin = top.coerceIn(0, max(home, whole - dp(220f).toInt())); sheet.layoutParams = l; box.layoutParams = box.layoutParams.apply { height = max(dp(40f).toInt(), l.topMargin) }        // the picture's room ends at the sheet
            prefs.lift = (home - l.topMargin) / resources.displayMetrics.density }
        override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> { from = e.rawY; start = (sheet.layoutParams as FrameLayout.LayoutParams).topMargin; moved = false }
                android.view.MotionEvent.ACTION_MOVE -> { if (kotlin.math.abs(e.rawY - from) > dp(4f)) moved = true; if (moved) to(start + (e.rawY - from).toInt()) }
                android.view.MotionEvent.ACTION_UP -> if (!moved && taps.up(e, dp(30f))) to(home)
            }
            return true
        }
    }.apply { setBackgroundColor(Tok.PANEL); contentDescription = "Drag to resize the controls" }
    /** Lies over the picture while there is none: reading the clip, or why it can't be shown. */
    private var state: ScreenState? = null; private var failed: String? = null
    /** Shows loading only when it takes longer than a blink; errors at once, with the way back. */
    private fun tell() { val s = state ?: return; val why = failed; if (why != null) s.error("This clip can't be shown", why, "Back to the clips") { finish() } else if (ready) s.hide() else s.postDelayed({ if (!ready && failed == null && state === s) s.loading("Opening ${clip.name}") }, 350) }
    /** The scopes that are shown, from the settings. */
    private fun kinds() = prefs.scopes.split(',').mapNotNull { it.toIntOrNull()?.let { i -> Scope.values().getOrNull(i) } }.ifEmpty { listOf(Scope.WAVE) }.take(4)
    /** Gives the picture the largest area with the right shape. */
    private fun fit() { val (gw, gh) = if (tool == Tool.CROP) cropFull() else clip.geo.size(clip.w, clip.h); pw = gw; ph = gh; val w = box.width; val h = box.height; if (w == 0 || h == 0) return; val k = min(w.toFloat() / pw, (if (wide || full || home == 0) h else home).toFloat() / ph); over.room(max(2, (pw * k).roundToInt()), max(2, (ph * k).roundToInt()), w, h); val (lw, lh) = over.size(); for (v in listOf<View>(tex, over)) if (v.layoutParams.width != lw || v.layoutParams.height != lh) v.layoutParams = FrameLayout.LayoutParams(lw, lh, Gravity.CENTER) }
    /** While cropping, the whole turned picture is shown. */
    private fun cropFull(): Pair<Int, Int> = if (clip.geo.turn % 180 != 0) clip.h to clip.w else clip.w to clip.h

    /** Connects gestures on the picture with what they do. */
    private fun wire() { over.onView = { fit(); push() }; over.onHold = { on -> hold = on; push() }; over.onDone = { done() }; over.onWin = { touch(); if (tool == Tool.CROP) Unit }; over.onSplit = { push() }
        over.onMark = { x, y -> if (full) fullBar?.let { b -> if (b.visibility == View.VISIBLE) { b.removeCallbacks(hideControls); b.visibility = View.GONE } else showControls() } else addMark(x, y) }; over.onUnmark = { i -> if (i in clip.marks.indices) { clip.marks.removeAt(i); marked() } }
        over.onPick = { x, y, end -> stage.pick(x, y, index) { rgb -> if (end) { val f = picking; endPick(); f?.invoke(rgb, x, y) } } } }
    private var hold = false
    /** How the picture is shown now: view, comparison, magnified part. */
    private fun look(): Look2 = Look2(viewKind, split, over0()?.split ?: .5f, crop = over0()?.view ?: floatArrayOf(0f, 0f, 1f, 1f), node = if (viewKind in 1..2) index else -1, bypass = hold, ref = other)
    /** The overlay, or null while the screen is being built. */
    private fun over0() = if (::over.isInitialized) over else null
    /** While cropping, the whole picture is shown; otherwise the cropped one. */
    private fun shownGeo(): Geo = if (tool == Tool.CROP) Geo(clip.geo.turn, clip.geo.mirror, clip.geo.angle) else clip.geo

    // ---------------- Desk: what the panels use ----------------

    private var chip: TextView? = null
    /** Says what is special about the picture that is shown, so nobody wonders about odd colours; a tap goes back to normal. */
    private fun sign() { if (::scope.isInitialized) scope.warn = viewKind; val s = if (picking != null) "Cancel picking" else if (viewKind == 3) "False colour" else if (viewKind == 4) "Clipping: dark and bright" else if (viewKind == 5) "Clipping: dark" else if (viewKind == 6) "Clipping: bright" else if (viewKind in 1..2) "Selection shown" else if (other) "Other clip | this one" else if (split > 0) "Before and after" else null; chip?.visibility = if (s == null) View.GONE else View.VISIBLE; if (s != null) chip?.text = "$s  ✕" }
    /** Back to the normal view, one thing at a time. */
    private fun plain() { if (picking != null) { endPick(); return }; if (viewKind != 0) viewKind = 0 else { split = 0; other = false }; again() }
    /** Hands the present settings to the preview. */
    private fun push() { stage.show(clip.grade, clip.input, shownGeo(), look()); sign() }
    /** Writes the grade a moment after the last change, so nothing is lost if Android ends the app. */
    private val saver = Runnable { Thread { runCatching { Library.save(this) } }.start() }
    override fun touch() { push(); if (clip.video) refreshKeys() }
    override fun done() { box.removeCallbacks(saver); box.postDelayed(saver, 1200); remember(); fillNodes(); if (tool == Tool.CROP) fit(); refreshKeys(); showMarks() }
    override fun again() { hist = null; spots = null; over.mode = if (split > 0) Overlay.Mode.SPLIT else Overlay.Mode.VIEW; over.vertical = split == 2; over.hint = null; over.win = null; val s = (body.getChildAt(0) as? ScrollView)?.scrollY ?: 0; val same = body.tag == tool; val across = rows().map { it.scrollX }; body.removeAllViews(); body.addView(panels.build(tool)); body.tag = tool
        if (same) { (body.getChildAt(0) as? ScrollView)?.let { v -> v.post { v.scrollTo(0, s) } }; rows().forEachIndexed { i, v -> val x = across.getOrElse(i) { 0 }; if (x > 0) v.post { v.scrollTo(x, 0) } } }
        fit(); push(); track(); showMarks() }
    /** A new point on the picture. */
    private fun addMark(x: Float, y: Float) {
        if (x !in 0f..1f || y !in 0f..1f) return
        if (clip.marks.size >= Marks.MAX) { pill("${Marks.MAX} points at most. Hold one to remove it"); return }
        clip.marks.add(floatArrayOf(x, y)); clip.markGeo = clip.geo.toJson().toString(); if (clip.marks.size == 1) pill("Point added. Hold it to remove it"); marked()
    }
    /** The points changed: show and keep them. */
    private fun marked() { showMarks(); box.removeCallbacks(saver); box.postDelayed(saver, 1200) }
    /** Gives the picture and the graphs the chosen points with their present colours. */
    private fun showMarks() {
        if (!::over.isInitialized || !::scope.isInitialized) return
        if (clip.marks.isNotEmpty() && clip.markGeo != clip.geo.toJson().toString() && tool != Tool.CROP) clip.marks.clear()
        over.marks = if (full) emptyList() else clip.marks.toList()
        val at = if (tool == Tool.CROP) emptyList() else clip.marks.toList(); val s = small
        scope.marksX = at.map { it[0] }; scope.marks = if (s == null) emptyList() else at.mapIndexed { i, m -> Marks.read(i, m, s.first, s.second, s.third) }
        val graph = spots ?: return
        if (at.isEmpty()) graph(emptyList()) else stage.sample(index) { n -> if (spots === graph) graph(at.mapIndexed { i, m -> Marks.read(i, m, n) }) }
    }
    /** Rows of buttons in the panel that can be scrolled sideways. */
    private fun rows(): List<HorizontalScrollView> = ((body.getChildAt(0) as? ScrollView)?.getChildAt(0) as? LinearLayout)?.let { l -> (0 until l.childCount).mapNotNull { l.getChildAt(it) as? HorizontalScrollView } } ?: emptyList()
    override fun pick(hint: String, live: Boolean, f: (FloatArray, Float, Float) -> Unit) { picking = f; over.mode = Overlay.Mode.PICK; over.hint = hint; sign() }
    /** Ends picking a colour. */
    private fun endPick() { picking = null; again() }
    override fun sample(node: Int, f: (Sample) -> Unit) { stage.sample(node, done = f) }
    override fun setView(v: Int) { viewKind = v; push() }
    override fun nowMs() = if (clip.video) posMs else 0L
    override fun undoReset(label: String) = pill("$label reset")
    override fun addLut() { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 7) }
    @Deprecated("Deprecated in Java") override fun onActivityResult(q: Int, r: Int, i: Intent?) {
        if (ExportSheet.result(this, q, r, i)) return; if (q == 8) { if (r == RESULT_OK) i?.data?.let { putMatte(it) }; return }; if (q != 7 || r != RESULT_OK || i == null) return; val l = i.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(i.data)
        Thread { val got = ArrayList<String>(); var bad: String? = null; for (u in l) try { for (x in Luts.open(this, u)) { Luts.save(this, x); got.add(x.name) } } catch (e: Throwable) { bad = "${Media.name(this, u)}: ${e.message}" }; runOnUiThread { if (got.isNotEmpty()) { if (clip.input.source == Source.SAMSUNG_LOG && tool == Tool.INPUT) clip.input.lut = got.firstOrNull { "709" in it } ?: got[0] else if (got.size == 1) node.lut = got[0]; touch(); done(); again() }; pill(bad ?: if (got.size == 1) "Added: ${got[0]}" else "${got.size} LUTs added", bad != null) } }.start() }
    override fun track(back: Boolean) { val w = node.wins.getOrNull(winAt) ?: return; if (stage.playing) stage.play(false); val t = Tracking(this, clip, w, posMs, back); val d = progress("Tracking") { t.cancel.on = true }
        t.start({ p -> d.second(p) }) { err -> d.first.dismiss(); if (err != null) pill(err, true) else pill(if (w.track.isEmpty()) "Nothing to follow inside this mask" else "Tracked. Move through the clip to check it"); touch(); done(); again() } }
    /** Small window with progress and a stop button. */
    private fun progress(t: String, stop: () -> Unit): Pair<android.app.Dialog, (Float) -> Unit> { val d = android.app.Dialog(this); val v = txt("$t …", 15f); val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.surface); cornerRadius = Theme.r(dp(18f)); setStroke(dp(1f).toInt(), Theme.a(0x40)) }; val p = dp(20f).toInt(); setPadding(p, p, p, p); addView(v); addView(txt("Stop", 14f) { stop() }.apply { setTextColor(Theme.accent) }) }; d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); d.setContentView(l); d.setCancelable(false); d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0)); d.show(); return d to { p -> runOnUiThread { v.text = "$t … ${(p * 100).toInt()} %" } } }

    /** The window's outline follows its track. */
    private fun track() { over.shown = over.win?.takeIf { it.track.isNotEmpty() }?.at(posMs); over.invalidate() }

    // ---------------- nodes and tools ----------------

    /** Draws the row of nodes. */
    private fun fillNodes() { nodes.removeAllViews(); if (groups.childCount > 0) fillTabs(); val g = clip.grade; val open = node; val inside = HashMap<Int, Node>()
        // Only the outermost mixer makes a stack; smaller ones inside belong to it.
        val stacks = HashMap<Node, List<List<Node>>>(); for (m in g.nodes.reversed()) if (m.kind.many && m.kind.picture && m.id !in inside) { val b = g.branches(m); if (b.size > 1) { stacks[m] = b; b.flatten().forEach { inside[it.id] = m }; for (q in g.nodes) if (q.kind.many && q !== m && q.id in g.before(m) && g.branches(q).flatten().all { inside[it.id] === m }) inside[q.id] = m } }
        var last = 0; val shown = HashSet<Node>()
        for (n in g.nodes) { if (n.kind != Kind.NODE) continue; val m = inside[n.id]; val first = nodes.childCount == 0
            if (m == null) { if (!first) nodes.addView(sign(if (n.keyFrom > 0 && n.keyInv) "◌" else if (n.src == listOf(last)) "→" else "·")); nodes.addView(chip(g, n, open)); last = n.id }
            else if (shown.add(m)) { if (!first) nodes.addView(sign("→")); nodes.addView(if (m.id in unwrapped) opened(g, m, stacks[m]!!, open) else stack(g, m, stacks[m]!!.flatten(), open)); last = m.id } }
        nodes.addView(txt("+", 18f) { v -> themedMenu(v, listOf(Mi("Serial node") { addNode(Join.SERIAL) }, Mi("Parallel node") { addNode(Join.PARALLEL) }, Mi("Layer node") { addNode(Join.LAYER) }, Mi("Outside node") { addNode(Join.OUTSIDE) }), "Add after ${g.title(open.id)}") }.apply { setTextColor(Theme.accent); contentDescription = "Add a node" }) }
    /** Mixers whose stack of nodes is spread out in the row. */
    private val unwrapped = HashSet<Int>()
    /** Small sign between two nodes of the row. */
    private fun sign(t: String) = txt(t, 11f).apply { setPadding(dp(4f).toInt(), 0, dp(4f).toInt(), 0); setTextColor(Tok.FAINT) }
    /** Opens a node by the row. */
    private fun choose(g: Grade, n: Node) { index = g.nodes.indexOf(n); winAt = 0; fillNodes(); again() }
    /** Background of a node in the row. Nodes always look the same, whatever the app style. */
    private fun card(on: Boolean, col: Int = Theme.surface2) = android.graphics.drawable.GradientDrawable().apply { setColor(col); cornerRadius = dp(4f); if (on) setStroke(dp(1.6f).toInt(), Theme.accent) }
    /** One node of the row. */
    private fun chip(g: Grade, n: Node, open: Node) = txt(g.title(n.id) + (if (!n.idle || n.selects) " •" else ""), 12f) { choose(g, n) }.apply { look(Variant.SECONDARY, n === open, 34f); (background as Skin).corner = dp(4f); alpha = if (n.on) 1f else .55f; contentDescription = "Node ${g.title(n.id)}" + (if (n.on) "" else ", switched off"); setOnLongClickListener { v -> buzz(android.view.HapticFeedbackConstants.LONG_PRESS); nodeMenu(v, g.nodes.indexOf(n)); true } }
    /** Nodes side by side as a stack of cards: the open one on top, or how many there are. A tap spreads them out, holding shows them as a list. */
    private fun stack(g: Grade, m: Node, l: List<Node>, open: Node): View { val top = l.firstOrNull { it === open }; val s = if (m.kind == Kind.LAYER) "▤" else "∥"
        return txt(if (top != null) "${g.title(top.id)}   $s ${l.size}" else "$s ${l.size} ${if (m.kind == Kind.LAYER) "layers" else "parallel"}", 12f) { unwrapped.add(m.id); fillNodes() }.apply { val d = dp(3.5f).toInt(); val u = dp(Tok.XS).toInt(); setPadding(dp(12f).toInt(), 0, dp(12f).toInt() + 2 * d, 2 * d); foreground = Skin(context, Variant.ICON); contentDescription = "${l.size} nodes side by side, tap to spread out"
            background = android.graphics.drawable.LayerDrawable(arrayOf(card(false, 0xFF1D1C18.toInt()), card(false, 0xFF2A2820.toInt()), card(top != null))).apply { for (i in 0..2) setLayerInset(i, (2 - i) * d, u + (2 - i) * d, i * d, u + i * d); for (i in 0..1) (getDrawable(i) as android.graphics.drawable.GradientDrawable).setStroke(dp(1f).toInt(), 0xFF5A5647.toInt()) }
            setOnLongClickListener { v -> buzz(android.view.HapticFeedbackConstants.LONG_PRESS); themedMenu(v, l.map { n -> Mi(g.title(n.id), n === open) { choose(g, n) } }, if (m.kind == Kind.LAYER) "Layers" else "Parallel"); true } } }
    /** The same nodes spread out in a frame, branch by branch, with a button to stack them again. */
    private fun opened(g: Grade, m: Node, b: List<List<Node>>, open: Node) = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; val p = dp(4f).toInt(); setPadding(p, 0, p, 0); background = android.graphics.drawable.GradientDrawable().apply { setColor(0xFF161511.toInt()); cornerRadius = dp(6f); setStroke(dp(1f).toInt(), 0xFF5A5647.toInt()) }
        b.forEachIndexed { i, l -> if (i > 0) addView(sign(if (m.kind == Kind.LAYER) "▤" else "∥")); l.forEachIndexed { k, n -> if (k > 0) addView(sign("→")); addView(chip(g, n, open)) } }
        addView(txt("›‹", 15f) { unwrapped.remove(m.id); fillNodes() }.apply { setTextColor(Theme.accent); contentDescription = "Stack these nodes" }) }
    /** Adds a node after the open one. */
    override fun addNode(j: Join) { val g = clip.grade; if (g.nodes.size >= MAX_NODES) { pill("$MAX_NODES nodes at most"); return }; val x = Node(); val n = node; when (j) { Join.SERIAL -> g.addAfter(n, x); Join.OUTSIDE -> g.addAfter(n, x, true); else -> g.addBeside(n, x, if (j == Join.LAYER) Kind.LAYER else Kind.PARALLEL) }
        index = g.nodes.indexOf(x); winAt = 0; touch(); done(); again(); if (j == Join.OUTSIDE && !n.selects) pill("Outside works where node ${g.title(n.id)} has selected nothing. Give that node a mask or a qualifier first", true) }
    override fun addMatte() { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 8) }
    /** Puts a picture in as a matte and connects it with the open node. */
    private fun putMatte(u: android.net.Uri) { Thread { val r = runCatching { Mattes.add(this, u) }; val name = Media.name(this, u)?.substringBeforeLast('.')?.take(16) ?: ""
            runOnUiThread { if (isDestroyed) return@runOnUiThread; r.onFailure { pill("This picture can't be read: ${it.message}", true) }.onSuccess { f -> val g = clip.grade; val n = node; val x = Node(name, kind = Kind.MATTE); x.matte = f; x.id = g.free(); g.nodes.add(x); g.tidy(); val free = n.keyFrom == 0; if (free) g.connectKey(x.id, n); index = g.nodes.indexOf(n); touch(); done(); again()
                pill(if (free) "Node ${g.title(n.id)} works where the matte is white" else "Matte added. Drag its blue square to a blue triangle", true) } } }.start() }
    /** Menu of a node: on and off, copy, move, delete. */
    override fun nodeMenu(v: View, i: Int) { val g = clip.grade; val n = g.nodes.getOrNull(i) ?: return; val open = node; fun f(g2: () -> Unit) = { g2(); index = g.nodes.indexOf(open).let { if (it < 0) (i - 1).coerceAtLeast(0) else it }; touch(); done(); again() }
        fun paste(): Node { val x = held!!.copy(); x.keyFrom = 0; return x }; val room = g.nodes.size < MAX_NODES
        themedMenu(v, listOfNotNull(Mi(if (n.on) "Switch off" else "Switch on", onPick = f { n.on = !n.on }), if (room) Mi("Duplicate", onPick = f { g.addAfter(n, n.copy()) }) else null, Mi("Copy", divider = true) { held = n.copy(); pill("Node copied. Hold another node to paste, also in other clips") }) + (if (held != null) listOfNotNull(Mi("Paste over this node", onPick = f { g.replace(i, paste()) }), if (room) Mi("Paste as a new node", onPick = f { g.addAfter(n, paste()) }) else null) else emptyList()) +
            listOfNotNull(Mi("One step earlier", divider = true, onPick = f { if (!g.move(n, true)) pill("Not possible here. Change the connections in the node tree") }), Mi("One step later", onPick = f { if (!g.move(n, false)) pill("Not possible here. Change the connections in the node tree") }), if (g.nodes.count { it.kind == Kind.NODE } > 1) Mi("Delete", divider = true, onPick = f { g.drop(n) }) else null), "Node ${g.title(n.id)}") }
    override fun openTool(t: Tool) { val crop = tool == Tool.CROP || t == Tool.CROP; tool = t; fillTabs(); again(); if (crop) fit() }
    override fun openNode(i: Int) { index = i.coerceIn(0, clip.grade.nodes.size - 1); winAt = 0; fillNodes(); again() }
    override fun forget() { steps.clear(); step = -1; done() }
    private val lastIn = HashMap<Group, Tool>()
    override var hand = TreeView.Hand.LINES; override val room get() = body.height
    /** One word in the bar of tools; the open one is underlined. */
    private fun tab(name: String, on: Boolean, f: () -> Unit) = uiButton(this, name, Variant.TAB, on) { f() }
    /** Draws the bar of groups at the bottom and, above the controls, the tools of the open group. */
    private fun fillTabs() { val now = Group.of(tool); lastIn[now] = tool; tabs.removeAllViews(); groups.removeAllViews()
        // The tree has only one tool; its place in the bar goes to what a finger does there.
        if (now == Group.NODES) for (h in TreeView.Hand.values()) tabs.addView(tab(h.label, h == hand) { hand = h; fillTabs(); again() }, LinearLayout.LayoutParams(0, -1, 1f))
        else for (t in now.tools) tabs.addView(tab(t.label, t == tool) { openTool(t) }, LinearLayout.LayoutParams(0, -1, 1f))
        tabs.addView(ImageView(this).apply { setImageDrawable(RoundHelp(context)); scaleType = ImageView.ScaleType.CENTER; contentDescription = "What is ${tool.label}?"; look(Variant.ICON); setOnClickListener { helpDialog(this@EditorActivity, tool.label, tool.help) } }, LinearLayout.LayoutParams(dp(Tok.TOUCH).toInt(), -1))
        // Two halves with a caption each: what changes only the open node, and what belongs to the whole clip.
        for (whole in listOf(false, true)) { val half = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; val r = LinearLayout(this); val here = now.whole == whole
            half.addView(txt(if (whole) "Whole clip" else "Node " + clip.grade.title(node.id), 11f).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(dp(6f).toInt(), dp(4f).toInt(), dp(6f).toInt(), 0); setTextColor(if (here) Tok.TEXT else Tok.FAINT) }, LinearLayout.LayoutParams(-1, dp(18f).toInt()))
            for (q in Group.values()) if (q.whole == whole) r.addView(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; look(Variant.NAV, q == now); contentDescription = q.label; val col = if (q == now) Theme.accent else Tok.MUTED; addView(ImageView(context).apply { setImageDrawable(GroupIcon(context, q, col)) }, LinearLayout.LayoutParams(dp(22f).toInt(), dp(22f).toInt())); addView(txt(q.label, 11f).apply { setTextColor(col); setPadding(0, dp(1f).toInt(), 0, 0); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }); setOnClickListener { if (q != Group.of(tool)) openTool(lastIn[q] ?: q.tools[0]) } }, LinearLayout.LayoutParams(0, -1, 1f))
            half.addView(r, LinearLayout.LayoutParams(-1, 0, 1f)); half.background = android.graphics.drawable.GradientDrawable().apply { setColor(if (here) Theme.surface2 else Theme.surface); cornerRadius = Theme.r(dp(10f)) }
            groups.addView(half, LinearLayout.LayoutParams(0, -1, 1f).apply { if (whole) leftMargin = dp(4f).toInt() }) }
        strip?.visibility = if (now.whole) View.GONE else View.VISIBLE }

    // ---------------- undo ----------------

    private val steps = ArrayList<String>(); private var step = -1
    /** Everything undo can bring back, as text. */
    private fun state() = JSONObject().put("g", clip.grade.toJson()).put("i", clip.input.toJson()).put("q", clip.geo.toJson()).put("u", clip.use).toString()
    /** Adds an undo step if something has changed. */
    private fun remember() { val s = state(); if (step >= 0 && steps[step] == s) return; while (steps.size > step + 1) steps.removeAt(steps.size - 1); steps.add(s); if (steps.size > 80) steps.removeAt(0); step = steps.size - 1; marks() }
    /** Greys undo and redo when there is nothing to do. */
    private fun marks() { if (::undoBtn.isInitialized) { undoBtn.isEnabled = step > 0; redoBtn.isEnabled = step < steps.size - 1 } }
    /** One step back. */
    private fun undo() { if (step > 0) { step--; apply() } }
    /** One step forward again. */
    private fun redo() { if (step < steps.size - 1) { step++; apply() } }
    /** Puts the state of the present undo step back. */
    private fun apply() { val o = JSONObject(steps[step]); val u = o.getInt("u"); if (u < clip.versions.size) { clip.use = u; clip.grade = Grade.from(o.getJSONObject("g")) }; val i = Input.from(o.getJSONObject("i")); clip.input.apply { source = i.source; first = i.first; tone = i.tone; target = i.target; exposure = i.exposure; temp = i.temp; tint = i.tint; lut = i.lut }; clip.geo = Geo.from(o.getJSONObject("q")); index = index.coerceIn(0, clip.grade.nodes.size - 1); fillNodes(); again(); marks(); refreshKeys() }

    // ---------------- menus ----------------

    /** Menu for comparing and for the view aids. */
    private fun compareMenu(v: View) = themedMenu(v, listOf(Mi("Before | after", split == 1 && !other) { split = if (split == 1 && !other) 0 else 1; other = false; again() }, Mi("Before above after", split == 2) { split = if (split == 2) 0 else 2; other = false; again() }, Mi("Another clip | this one", other) { if (other) { other = false; split = 0; again() } else refMenu(v) }, Mi("False colour", viewKind == 3, divider = true) { setView(if (viewKind == 3) 0 else 3) }, Mi("Clipping warning", viewKind == 4) { setView(if (viewKind == 4) 0 else 4) }, Mi("Scopes", prefs.scopesOn, divider = true) { showScopes(!prefs.scopesOn) }), "View  ·  hold the picture: before")
    /** The left side shows another clip. */
    private var other = false
    /** Chooses the clip to compare with. */
    private fun refMenu(v: View) { val l = Library.all(this).filter { it !== clip }.take(20); if (l.isEmpty()) { pill("There is no other clip"); return }; fun use(b: android.graphics.Bitmap) { stage.reference(b); other = true; split = 1; again() }
        themedMenu(v, l.map { o -> Mi(o.name.take(34)) { Thumbs.get(this, o) { b -> b?.let { x -> runOnUiThread { use(x) } } }?.let { use(it) } } }, "Compare with") }
    private var noScope: View? = null
    /** Shows the scopes, or in their place a line that brings them back. */
    private fun showScopes(on: Boolean) { prefs.scopesOn = on; scope.visibility = if (on) View.VISIBLE else View.GONE; noScope?.visibility = if (on) View.GONE else View.VISIBLE }
    /** Another set of scopes, remembered. */
    private fun setScopes(l: List<Scope>) { prefs.scopes = l.joinToString(",") { it.ordinal.toString() }; scope.kinds = l }
    /** Chooses a scope to add. */
    private fun addScope(v: View) = themedMenu(v, Scope.values().map { q -> Mi(q.label, q in scope.kinds) { setScopes(scope.kinds + q) } }, "Add a scope")
    /** Menu of a scope. */
    private fun scopeMenu(v: View, i: Int) { val k = scope.kinds; fun set(l: List<Scope>) = setScopes(l)
        themedMenu(v, Scope.values().map { s -> Mi(s.label, k[i] == s) { set(k.toMutableList().also { it[i] = s }); pill(s.hint) } } + listOfNotNull(if (k[i] == Scope.VECTOR) Mi(if (scope.zoom) "Vectorscope: normal size" else "Vectorscope: 2× closer", divider = true) { prefs.vectorZoom = !prefs.vectorZoom; scope.zoom = prefs.vectorZoom } else null, if (k.size < 4) Mi("Add a scope …", divider = true) { addScope(v) } else null, Mi(if (k.size > 1) "Remove this one" else "Hide the scopes") { if (k.size > 1) { set(k.filterIndexed { j, _ -> j != i }); pill("Removed. The + on the right adds a scope again") } else showScopes(false) }, Mi("Larger / smaller") { val p = scope.layoutParams; p.height = if (p.height > dp(120f)) dp(88f).toInt() else dp(190f).toInt(); scope.layoutParams = p })) }
    /** The menu behind the three dots. */
    private fun more(v: View) { val q = listOf(0 to "Automatic", 1 to "Full", 2 to "Half", 4 to "Quarter"); val has = clip.video && Proxy.uri(this, clip) != null
        themedMenu(v, listOf(Mi("Open in full screen") { setFull(true) }, Mi("Preview quality", sub = q.map { (k, n) -> Mi(n, prefs.quality == k) { prefs.quality = k; stage.quality = k; push() } })) + (if (clip.video) listOf(Mi(if (has) "Use the proxy" else "Make a proxy", has && prefs.useProxy) { if (has) { prefs.useProxy = !prefs.useProxy; reopen() } else { ExportService.add(this, listOf(clip), prefs.spec(), true); pill("The proxy is being made. You can go on; it is used the next time the clip is opened", true) } }, Mi("Save this frame as a photo") { ExportSheet.show(this, listOf(clip), stage.position(), true) }) else emptyList()) +
            listOf(Mi("Copy the whole grade", divider = true) { heldGrade = clip.grade.copy(); pill("Grade copied") }, Mi("Match another clip …") { matchMenu(v) }) + (if (heldGrade != null) listOf(Mi("Paste the grade") { clip.grade = heldGrade!!.copy(); index = 0; touch(); done(); again() }) else emptyList()) + listOf(Mi("Reset the whole grade") { clip.grade = Grade(); index = 0; touch(); done(); again() }, Mi("Settings", divider = true) { startActivity(Intent(this, SettingsActivity::class.java)) })) }
    /** List of clips whose colours can be taken over. */
    private fun matchMenu(v: View) { val l = Library.all(this).filter { it !== clip }.take(20); if (l.isEmpty()) { pill("There is no other clip"); return }; themedMenu(v, l.map { o -> Mi(o.name.take(34)) { Thumbs.get(this, o) { b -> b?.let { x -> runOnUiThread { match(x) } } }?.let { match(it) } } }, "Take the colours of") }
    /** Brings the colours of this clip near those of another one, in the node that is open. */
    private fun match(b: android.graphics.Bitmap) { val x = android.graphics.Bitmap.createScaledBitmap(b.copy(android.graphics.Bitmap.Config.ARGB_8888, false), 96, 96, true); val px = IntArray(96 * 96); x.getPixels(px, 0, 96, 0, 0, 96, 96); val ref = Sample(FloatArray(px.size * 3) { (px[it / 3] shr (16 - 8 * (it % 3)) and 255) / 255f }, 96, 96); if (clip.input.source.flat && !clip.input.first) { pill("For log clips, set Input → Transform: First before matching", true); return }; stage.sample(index) { s -> Auto.match(s, ref, node); touch(); done(); again(); pill("Matched. Fine-tune it with the wheels") } }
    /** Menu of the time: single frames, in and out point, keyframes. */
    private fun frameMenu(v: View) { val f = 1000 / clip.fps; fun go(d: Float) { posMs = (posMs + d).toLong().coerceIn(0, clip.us / 1000); stage.seek(posMs); tick(); refreshKeys() }; themedMenu(v, listOf(Mi("One frame back") { go(-f) }, Mi("One frame forward") { go(f + 1) }, Mi("In point here", divider = true) { clip.inUs = min(posMs * 1000, clip.end - 100_000).coerceAtLeast(0); time?.inUs = clip.inUs; time?.invalidate() }, Mi("Out point here") { clip.outUs = max(posMs * 1000, clip.inUs + 100_000); time?.outUs = clip.outUs; time?.invalidate() }, Mi("Whole clip") { clip.inUs = 0; clip.outUs = 0; time?.inUs = 0; time?.outUs = 0; time?.invalidate() }, Mi("Repeat between in and out", prefs.loop) { prefs.loop = !prefs.loop }, Mi("Next keyframe", divider = true) { keys().firstOrNull { it > posMs + 20 }?.let { go((it - posMs).toFloat()) } }, Mi("Remove all keyframes of this node") { if (node.keys.isEmpty()) pill("This node has no keyframes") else { val now = node.at(posMs); node.keys.keys.toList().forEach { q -> node.keys.remove(q); node[q] = now[q.ordinal] }; touch(); done(); again(); pill("Removed. The values of this moment stay") } }, Mi("Previous keyframe") { keys().lastOrNull { it < posMs - 20 }?.let { go((it - posMs).toFloat()) } })) }
    /** Times of all keyframes of the open node. */
    private fun keys(): List<Long> = node.keys.values.flatMap { it.keys }.distinct().sorted()
    /** Shows the keyframes in the time line. */
    private fun refreshKeys() { time?.keys = keys(); track() }
    /** Opens the clip again, with or without its proxy. */
    private fun reopen() { failed = null; tell(); stage.open(clip, if (prefs.useProxy) Proxy.uri(this, clip) else null); stage.seek(posMs) }

    // ---------------- Stage.Listener ----------------

    override fun onScope(px: IntArray, w: Int, h: Int) { small = Triple(px, w, h); if (::clip.isInitialized && clip.marks.isNotEmpty()) runOnUiThread { if (!isDestroyed) showMarks() }; if (::scope.isInitialized && (prefs.scopesOn || hist != null)) scope.feed(px, w, h) }
    override fun onReady(w: Int, h: Int) { ready = true; tell(); info.text = facts(); fit(); if (clip.video && clip.input.source == Source.SDR && !clip.grade.touched) box.postDelayed({ if (!isDestroyed) stage.sample(0) { if (Auto.looksLog(it) && clip.input.source == Source.SDR) pill("This clip looks like log. Open Input and choose what it was recorded as", true) } }, 900) }
    /** Size, frame rate and kind of the clip in one line. */
    private fun facts() = "${clip.w} × ${clip.h}" + (if (clip.video) String.format(Locale.US, " · %.4g fps", clip.fps) + (if (clip.tenBit) " · 10 bit" else "") else if (clip.raw) " · RAW" else "") + (if (clip.video && prefs.useProxy && Proxy.uri(this, clip) != null) " · proxy" else "")
    private var ran = false
    override fun onTime(ms: Long, playing: Boolean) { if (!playing && ran && prefs.loop && ms == clip.us / 1000) { stage.seek(clip.inUs / 1000); stage.play(true); return }; if (full && ran && !playing) showControls(false); ran = playing; posMs = ms; fullTime?.ms = ms; time?.ms = ms; playBtn?.text = if (playing) "❚❚" else "▶"; fullPlay?.text = playBtn?.text; tick(); if (over.win?.track?.isNotEmpty() == true) track(); if (!playing) refreshSlides() else if (clip.outUs > 0 && ms * 1000 >= clip.outUs) { if (prefs.loop) stage.seek(clip.inUs / 1000) else stage.play(false) } }
    /** Shows the present moment. */
    private fun tick() { time?.ms = posMs; fullTime?.ms = posMs; val s = posMs / 1000; clock?.text = String.format(Locale.US, "%d:%02d.%02d", s / 60, s % 60, (posMs % 1000 * clip.fps / 1000).toInt()); fullClock?.text = clock?.text }
    /** Sliders with keyframes show the value of the new moment. */
    private fun refreshSlides() { if (node.keys.isNotEmpty()) { fun all(v: View) { if (v is Slide || v is Wheel) v.invalidate() else if (v is android.view.ViewGroup) for (i in 0 until v.childCount) all(v.getChildAt(i)) }; all(body) } }
    override fun onError(msg: String, lost: Boolean) { if (lost) { failed = msg; tell() } else { info.text = msg; pill(msg, true) } }
    private var lastInfo = 0L
    override fun onSpeed(ms: Float, w: Int, h: Int) { val n = System.currentTimeMillis(); if (stage.playing && n - lastInfo > 500) { lastInfo = n; info.text = facts() + String.format(Locale.US, " · preview %d × %d, %.0f ms", w, h, ms) } }

    companion object { var held: Node? = null; var heldGrade: Grade? = null
        const val HELP = "1. Input: say what the clip was recorded as. Log clips turn normal, everything else can stay.\n2. Wheels: Auto, or set black (Lift), white (Gain) and the middle (Gamma) with the scopes in view.\n3. Add nodes with +. One task per node: first the correction, then the look, then details like a sky or a face.\n4. Export.\n\nHold the picture to see it before the grade. Tap the picture to mark a spot and see it in the scopes and curves; hold the point to remove it. Tap a tool a second time for its explanation. Everything can be undone, and your files are never changed." }
}
