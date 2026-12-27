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
    override lateinit var clip: Clip; override var index = 0; override val node: Node get() = clip.grade.nodes[index.coerceIn(0, clip.grade.nodes.size - 1).also { index = it }]
    override lateinit var stage: Stage; override lateinit var over: Overlay; override var hist: ((IntArray) -> Unit)? = null; override var chan = 0; override var winAt = 0; override var page = 0; override var viewKind = 0
    private lateinit var prefs: Prefs; private lateinit var tex: TextureView; private lateinit var box: FrameLayout; private lateinit var scope: ScopeView; private lateinit var nodes: LinearLayout; private lateinit var tabs: LinearLayout; private lateinit var body: FrameLayout; private lateinit var title: TextView; private lateinit var info: TextView
    private var time: TimeBar? = null; private var clock: TextView? = null; private var playBtn: TextView? = null; private lateinit var undoBtn: TextView; private lateinit var redoBtn: TextView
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
    override fun onPause() { super.onPause(); if (stage.playing) stage.play(false); Library.save(this); if (ready) stage.snapshot(720) { Thumbs.save(this, clip, it) } }
    override fun onDestroy() { super.onDestroy(); if (::stage.isInitialized) stage.close() }
    @Deprecated("Deprecated in Java") override fun onBackPressed() { if (picking != null) { endPick() } else @Suppress("DEPRECATION") super.onBackPressed() }

    // ---------------- layout ----------------

    /** A text button or label of the editor. */
    private fun txt(t: String, s: Float, f: ((View) -> Unit)? = null) = TextView(this).apply { text = t; textSize = s; setTextColor(Color.WHITE); gravity = Gravity.CENTER; maxLines = 1; val p = dp(9f).toInt(); setPadding(p, dp(6f).toInt(), p, dp(6f).toInt()); if (f != null) { setOnClickListener(f); squishy() } }
    private val wide get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** Builds the screen for the way the phone is held. */
    private fun build() {
        val root = LinearLayout(this).apply { orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }; val left = if (wide) LinearLayout(this).apply { orientation = LinearLayout.VERTICAL } else root; val right = if (wide) LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF0E0E0E.toInt()) } else root
        // Bar
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }; bar.addView(txt("‹", 24f) { finish() }.apply { contentDescription = "Back" }); val names = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; title = txt(clip.name, 13.5f).apply { gravity = Gravity.START; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE; setPadding(0, 0, 0, 0) }; info = txt("", 10f).apply { gravity = Gravity.START; setTextColor(0xFF8A8A8A.toInt()); setPadding(0, 0, 0, 0) }; names.addView(title); names.addView(info); bar.addView(names, LinearLayout.LayoutParams(0, -2, 1f))
        undoBtn = txt("↶", 20f) { undo() }.apply { contentDescription = "Undo" }; redoBtn = txt("↷", 20f) { redo() }.apply { contentDescription = "Redo" }; bar.addView(undoBtn); bar.addView(redoBtn); bar.addView(txt("◧", 17f) { v -> compareMenu(v) }.apply { contentDescription = "Compare and view" }); bar.addView(txt("⋮", 20f) { v -> more(v) }.apply { contentDescription = "More" }); bar.addView(txt("Export", 13.5f) { ExportSheet.show(this, listOf(clip), stage.position()) }.apply { setTextColor(Theme.accent) }); left.addView(bar, LinearLayout.LayoutParams(-1, dp(42f).toInt()))
        // Picture
        tex = TextureView(this).apply { isOpaque = false; surfaceTextureListener = object : TextureView.SurfaceTextureListener { override fun onSurfaceTextureAvailable(s: SurfaceTexture, w: Int, h: Int) { stage.surface(s, w, h) }; override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) { stage.surface(s, w, h) }; override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean { stage.surfaceGone(); return true }; override fun onSurfaceTextureUpdated(s: SurfaceTexture) {} } }
        val old = if (::over.isInitialized) over else null; over = Overlay(this).apply { old?.let { view = it.view; ratio = it.ratio; split = it.split } }; wire(); box = FrameLayout(this).apply { setBackgroundColor(Color.BLACK); addView(tex, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); addView(over, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)); addOnLayoutChangeListener { _, l, t, r, bt, ol, ot, or, ob -> if (r - l != or - ol || bt - t != ob - ot) post { fit() } } }
        val hPic = min(resources.displayMetrics.heightPixels * .4f, resources.displayMetrics.widthPixels * min(1f, ph.toFloat() / pw).coerceAtLeast(.5625f)).toInt(); left.addView(box, if (wide) LinearLayout.LayoutParams(-1, 0, 1f) else LinearLayout.LayoutParams(-1, hPic))
        // Time line
        time = null; if (clip.video) { val l = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }; playBtn = txt("▶", 15f) { if (!stage.playing && posMs * 1000 >= clip.end - 60_000) stage.seek(clip.inUs / 1000); stage.play(!stage.playing); playBtn?.text = if (!stage.playing) "❚❚" else "▶" }.apply { contentDescription = "Play or pause" }; l.addView(playBtn, LinearLayout.LayoutParams(dp(40f).toInt(), -1)); time = TimeBar(this).apply { us = clip.us; inUs = clip.inUs; outUs = clip.outUs; onSeek = { posMs = it; stage.seek(it); tick(); refreshKeys() }; onTrim = { clip.inUs = inUs; clip.outUs = outUs; Library.save(this@EditorActivity) } }; l.addView(time, LinearLayout.LayoutParams(0, -1, 1f)); clock = txt("0:00", 10.5f) { v -> frameMenu(v) }.apply { fontFeatureSettings = "tnum" }; l.addView(clock, LinearLayout.LayoutParams(dp(62f).toInt(), -1)); left.addView(l, LinearLayout.LayoutParams(-1, dp(38f).toInt())) }
        // Scopes
        scope = ScopeView(this).apply { kinds = kinds(); zoom = prefs.vectorZoom; visibility = if (prefs.scopesOn) View.VISIBLE else View.GONE; onPick = { i -> scopeMenu(this, i) }; onHist = { h -> hist?.invoke(h) } }; stage.scopes = true; (if (wide) left else right).addView(scope, LinearLayout.LayoutParams(-1, dp(if (wide) 96f else 88f).toInt()))
        // Nodes, tools, controls
        nodes = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8f).toInt(), 0, dp(8f).toInt(), 0) }; right.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(nodes, FrameLayout.LayoutParams(-2, -1)) }, LinearLayout.LayoutParams(-1, dp(42f).toInt()))
        tabs = LinearLayout(this); right.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; tag = "tabs"; addView(tabs, FrameLayout.LayoutParams(-2, -1)); setBackgroundColor(Theme.surface) }, LinearLayout.LayoutParams(-1, dp(36f).toInt())); body = FrameLayout(this).apply { setBackgroundColor(0xFF0E0E0E.toInt()) }; right.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        if (wide) { root.addView(left, LinearLayout.LayoutParams(0, -1, 1.25f)); root.addView(right, LinearLayout.LayoutParams(0, -1, 1f)) }
        root.fitsSystemWindows = true; setContentView(root); fillNodes(); fillTabs(); again(); marks(); info.text = if (ready) facts() else "Reading …"
    }
    /** The scopes that are shown, from the settings. */
    private fun kinds() = prefs.scopes.split(',').mapNotNull { it.toIntOrNull()?.let { i -> Scope.values().getOrNull(i) } }.ifEmpty { listOf(Scope.WAVE) }.take(4)
    /** Gives the picture the largest area with the right shape. */
    private fun fit() { val (gw, gh) = if (tool == Tool.CROP) cropFull() else clip.geo.size(clip.w, clip.h); pw = gw; ph = gh; val w = box.width; val h = box.height; if (w == 0 || h == 0) return; val k = min(w.toFloat() / pw, h.toFloat() / ph); val lw = max(2, (pw * k).roundToInt()); val lh = max(2, (ph * k).roundToInt()); for (v in listOf<View>(tex, over)) if (v.layoutParams.width != lw || v.layoutParams.height != lh) v.layoutParams = FrameLayout.LayoutParams(lw, lh, Gravity.CENTER) }
    /** While cropping, the whole turned picture is shown. */
    private fun cropFull(): Pair<Int, Int> = if (clip.geo.turn % 180 != 0) clip.h to clip.w else clip.w to clip.h

    /** Connects gestures on the picture with what they do. */
    private fun wire() { over.onView = { push() }; over.onHold = { on -> hold = on; push() }; over.onDone = { done() }; over.onWin = { touch(); if (tool == Tool.CROP) Unit }; over.onSplit = { push() }
        over.onPick = { x, y, end -> stage.pick(x, y, index) { rgb -> if (end) { val f = picking; endPick(); f?.invoke(rgb, x, y) } } } }
    private var hold = false
    /** How the picture is shown now: view, comparison, magnified part. */
    private fun look(): Look2 = Look2(viewKind, split, over0()?.split ?: .5f, crop = over0()?.view ?: floatArrayOf(0f, 0f, 1f, 1f), node = if (viewKind in 1..2) index else -1, bypass = hold, ref = other)
    /** The overlay, or null while the screen is being built. */
    private fun over0() = if (::over.isInitialized) over else null
    /** While cropping, the whole picture is shown; otherwise the cropped one. */
    private fun shownGeo(): Geo = if (tool == Tool.CROP) Geo(clip.geo.turn, clip.geo.mirror, clip.geo.angle) else clip.geo

    // ---------------- Desk: what the panels use ----------------

    /** Hands the present settings to the preview. */
    private fun push() = stage.show(clip.grade, clip.input, shownGeo(), look())
    /** Writes the grade a moment after the last change, so nothing is lost if Android ends the app. */
    private val saver = Runnable { Thread { runCatching { Library.save(this) } }.start() }
    override fun touch() { push(); if (clip.video) refreshKeys() }
    override fun done() { box.removeCallbacks(saver); box.postDelayed(saver, 1200); remember(); fillNodes(); if (tool == Tool.CROP) fit(); refreshKeys() }
    override fun again() { hist = null; over.mode = if (split > 0) Overlay.Mode.SPLIT else Overlay.Mode.VIEW; over.vertical = split == 2; over.hint = null; over.win = null; val s = (body.getChildAt(0) as? ScrollView)?.scrollY ?: 0; val same = body.tag == tool; val across = rows().map { it.scrollX }; body.removeAllViews(); body.addView(panels.build(tool)); body.tag = tool
        if (same) { (body.getChildAt(0) as? ScrollView)?.let { v -> v.post { v.scrollTo(0, s) } }; rows().forEachIndexed { i, v -> val x = across.getOrElse(i) { 0 }; if (x > 0) v.post { v.scrollTo(x, 0) } } }
        fit(); push(); track() }
    /** Rows of buttons in the panel that can be scrolled sideways. */
    private fun rows(): List<HorizontalScrollView> = ((body.getChildAt(0) as? ScrollView)?.getChildAt(0) as? LinearLayout)?.let { l -> (0 until l.childCount).mapNotNull { l.getChildAt(it) as? HorizontalScrollView } } ?: emptyList()
    override fun pick(hint: String, live: Boolean, f: (FloatArray, Float, Float) -> Unit) { picking = f; over.mode = Overlay.Mode.PICK; over.hint = hint }
    /** Ends picking a colour. */
    private fun endPick() { picking = null; again() }
    override fun sample(node: Int, f: (Sample) -> Unit) { stage.sample(node, done = f) }
    override fun setView(v: Int) { viewKind = v; push() }
    override fun nowMs() = if (clip.video) posMs else 0L
    override fun undoReset(label: String) = pill("$label reset")
    override fun addLut() { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 7) }
    @Deprecated("Deprecated in Java") override fun onActivityResult(q: Int, r: Int, i: Intent?) {
        if (ExportSheet.result(this, q, r, i)) return; if (q != 7 || r != RESULT_OK || i == null) return; val l = i.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(i.data)
        Thread { var last: String? = null; var bad: String? = null; for (u in l) try { val x = Luts.open(this, u); Luts.save(this, x); last = x.name } catch (e: Throwable) { bad = "${Media.name(this, u)}: ${e.message}" }; runOnUiThread { if (last != null) { if (clip.input.source == Source.SAMSUNG_LOG && tool == Tool.INPUT) clip.input.lut = last!! else if (l.size == 1) node.lut = last!!; touch(); done(); again() }; pill(bad ?: if (l.size == 1) "Added: $last" else "${l.size} LUTs added", bad != null) } }.start() }
    override fun track(back: Boolean) { val w = node.wins.getOrNull(winAt) ?: return; if (stage.playing) stage.play(false); val t = Tracking(this, clip, w, posMs, back); val d = progress("Tracking") { t.cancel.on = true }
        t.start({ p -> d.second(p) }) { err -> d.first.dismiss(); if (err != null) pill(err, true) else pill(if (w.track.isEmpty()) "Nothing to follow in this window" else "Tracked. Move through the clip to check it"); touch(); done(); again() } }
    /** Small window with progress and a stop button. */
    private fun progress(t: String, stop: () -> Unit): Pair<android.app.Dialog, (Float) -> Unit> { val d = android.app.Dialog(this); val v = txt("$t …", 15f); val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.surface); cornerRadius = Theme.r(dp(18f)); setStroke(dp(1f).toInt(), Theme.a(0x40)) }; val p = dp(20f).toInt(); setPadding(p, p, p, p); addView(v); addView(txt("Stop", 14f) { stop() }.apply { setTextColor(Theme.accent) }) }; d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE); d.setContentView(l); d.setCancelable(false); d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0)); d.show(); return d to { p -> runOnUiThread { v.text = "$t … ${(p * 100).toInt()} %" } } }

    /** The window's outline follows its track. */
    private fun track() { over.shown = over.win?.takeIf { it.track.isNotEmpty() }?.at(posMs); over.invalidate() }

    // ---------------- nodes and tools ----------------

    /** Draws the row of nodes. */
    private fun fillNodes() { nodes.removeAllViews(); clip.grade.nodes.forEachIndexed { i, n -> if (i > 0) nodes.addView(txt(when (n.join) { Join.SERIAL -> "→"; Join.PARALLEL -> "∥"; Join.LAYER -> "▤"; Join.OUTSIDE -> "◌" }, 11f).apply { setPadding(dp(4f).toInt(), 0, dp(4f).toInt(), 0); setTextColor(0xFF8A8A8A.toInt()) })
            nodes.addView(txt(("%02d".format(i + 1)) + (if (n.name.isEmpty()) "" else " " + n.name) + (if (!n.idle || n.selects) " •" else ""), 12f) { index = i; winAt = 0; fillNodes(); again() }.apply { alpha = if (n.on) 1f else .4f; background = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.surface2); cornerRadius = Theme.r(dp(8f)); if (i == index) setStroke(dp(1.6f).toInt(), Theme.accent) }; setPadding(dp(12f).toInt(), dp(7f).toInt(), dp(12f).toInt(), dp(7f).toInt()); setOnLongClickListener { v -> buzz(android.view.HapticFeedbackConstants.LONG_PRESS); nodeMenu(v, i); true } }) }
        nodes.addView(txt("+", 18f) { v -> themedMenu(v, listOf(Mi("Serial node") { addNode(Join.SERIAL) }, Mi("Parallel node") { addNode(Join.PARALLEL) }, Mi("Layer node") { addNode(Join.LAYER) }, Mi("Outside node") { addNode(Join.OUTSIDE) }), "Add after ${"%02d".format(index + 1)}") }.apply { setTextColor(Theme.accent); contentDescription = "Add a node" }) }
    /** Adds a node after the open one. */
    private fun addNode(j: Join) { val l = clip.grade.nodes; if (l.size >= 16) { pill("16 nodes at most"); return }; index++; l.add(index, Node(join = j)); winAt = 0; touch(); done(); again() }
    /** Menu of a node: on and off, copy, move, delete. */
    private fun nodeMenu(v: View, i: Int) { val l = clip.grade.nodes; val n = l[i]; fun f(g: () -> Unit) = { g(); index = index.coerceIn(0, l.size - 1); touch(); done(); again() }
        themedMenu(v, listOf(Mi(if (n.on) "Switch off" else "Switch on", onPick = f { n.on = !n.on }), Mi("Duplicate", onPick = f { if (l.size < 16) l.add(i + 1, n.copy()) }), Mi("Copy", divider = true) { held = n.copy(); pill("Node copied. Hold another node to paste, also in other clips") }) + (if (held != null) listOf(Mi("Paste over this node", onPick = f { l[i] = held!!.copy().also { it.join = n.join } }), Mi("Paste as a new node", onPick = f { if (l.size < 16) l.add(i + 1, held!!.copy()) })) else emptyList()) +
            listOfNotNull(if (i > 0) Mi("Move left", divider = true, onPick = f { l.removeAt(i); l.add(i - 1, n); index = i - 1; l[0].join = Join.SERIAL }) else null, if (i < l.size - 1) Mi("Move right", onPick = f { l.removeAt(i); l.add(i + 1, n); index = i + 1; l[0].join = Join.SERIAL }) else null, if (l.size > 1) Mi("Delete", divider = true, onPick = f { l.removeAt(i); l[0].join = Join.SERIAL; if (index >= i) index-- }) else null), "Node ${"%02d".format(i + 1)}") }
    /** Moves the row of tools so that the open one is in the middle. */
    private fun toTab() = (tabs.parent as HorizontalScrollView).let { s -> s.post { tabs.getChildAt(tool.ordinal)?.let { x -> s.smoothScrollTo(x.left - s.width / 2 + x.width / 2, 0) } } }
    /** Draws the row of tools. */
    private fun fillTabs() { tabs.removeAllViews(); for (t in Tool.values()) tabs.addView(txt(t.label, 12.5f) { v -> if (tool == t) helpDialog(this, t.label, t.help) else { tool = t; fillTabs(); again() } }.apply { setTextColor(if (t == tool) Theme.accent else 0xFFBDBDBD.toInt()); setPadding(dp(12f).toInt(), 0, dp(12f).toInt(), 0); if (t == tool) text = t.label + "  ?" }, LinearLayout.LayoutParams(-2, -1)); toTab() }

    // ---------------- undo ----------------

    private val steps = ArrayList<String>(); private var step = -1
    /** Everything undo can bring back, as text. */
    private fun state() = JSONObject().put("g", clip.grade.toJson()).put("i", clip.input.toJson()).put("q", clip.geo.toJson()).put("u", clip.use).toString()
    /** Adds an undo step if something has changed. */
    private fun remember() { val s = state(); if (step >= 0 && steps[step] == s) return; while (steps.size > step + 1) steps.removeAt(steps.size - 1); steps.add(s); if (steps.size > 80) steps.removeAt(0); step = steps.size - 1; marks() }
    /** Greys undo and redo when there is nothing to do. */
    private fun marks() { if (::undoBtn.isInitialized) { undoBtn.alpha = if (step > 0) 1f else .3f; redoBtn.alpha = if (step < steps.size - 1) 1f else .3f } }
    /** One step back. */
    private fun undo() { if (step > 0) { step--; apply() } }
    /** One step forward again. */
    private fun redo() { if (step < steps.size - 1) { step++; apply() } }
    /** Puts the state of the present undo step back. */
    private fun apply() { val o = JSONObject(steps[step]); val u = o.getInt("u"); if (u < clip.versions.size) { clip.use = u; clip.grade = Grade.from(o.getJSONObject("g")) }; val i = Input.from(o.getJSONObject("i")); clip.input.apply { source = i.source; first = i.first; tone = i.tone; target = i.target; exposure = i.exposure; temp = i.temp; tint = i.tint; lut = i.lut }; clip.geo = Geo.from(o.getJSONObject("q")); index = index.coerceIn(0, clip.grade.nodes.size - 1); fillNodes(); again(); marks(); refreshKeys() }

    // ---------------- menus ----------------

    /** Menu for comparing and for the view aids. */
    private fun compareMenu(v: View) = themedMenu(v, listOf(Mi("Before | after", split == 1 && !other) { split = if (split == 1 && !other) 0 else 1; other = false; again() }, Mi("Before above after", split == 2) { split = if (split == 2) 0 else 2; other = false; again() }, Mi("Another clip | this one", other) { if (other) { other = false; split = 0; again() } else refMenu(v) }, Mi("False colour", viewKind == 3, divider = true) { setView(if (viewKind == 3) 0 else 3) }, Mi("Clipping warning", viewKind == 4) { setView(if (viewKind == 4) 0 else 4) }, Mi("Scopes", prefs.scopesOn, divider = true) { prefs.scopesOn = !prefs.scopesOn; scope.visibility = if (prefs.scopesOn) View.VISIBLE else View.GONE }), "View  ·  hold the picture: before")
    /** The left side shows another clip. */
    private var other = false
    /** Chooses the clip to compare with. */
    private fun refMenu(v: View) { val l = Library.all(this).filter { it !== clip }.take(20); if (l.isEmpty()) { pill("There is no other clip"); return }; fun use(b: android.graphics.Bitmap) { stage.reference(b); other = true; split = 1; again() }
        themedMenu(v, l.map { o -> Mi(o.name.take(34)) { Thumbs.get(this, o) { b -> b?.let { x -> runOnUiThread { use(x) } } }?.let { use(it) } } }, "Compare with") }
    /** Menu of a scope. */
    private fun scopeMenu(v: View, i: Int) { val k = scope.kinds; fun set(l: List<Scope>) { prefs.scopes = l.joinToString(",") { it.ordinal.toString() }; scope.kinds = l }
        themedMenu(v, Scope.values().map { s -> Mi(s.label, k[i] == s) { set(k.toMutableList().also { it[i] = s }); pill(s.hint) } } + listOfNotNull(if (k[i] == Scope.VECTOR) Mi(if (scope.zoom) "Vectorscope: normal size" else "Vectorscope: 2× closer", divider = true) { prefs.vectorZoom = !prefs.vectorZoom; scope.zoom = prefs.vectorZoom } else null, if (k.size < 4) Mi("Add a scope", divider = true) { set(k + (Scope.values().firstOrNull { it !in k } ?: Scope.WAVE)) } else null, if (k.size > 1) Mi("Remove this one") { set(k.filterIndexed { j, _ -> j != i }) } else null, Mi("Larger / smaller") { val p = scope.layoutParams; p.height = if (p.height > dp(120f)) dp(88f).toInt() else dp(190f).toInt(); scope.layoutParams = p })) }
    /** The menu behind the three dots. */
    private fun more(v: View) { val q = listOf(0 to "Automatic", 1 to "Full", 2 to "Half", 4 to "Quarter"); val has = clip.video && Proxy.uri(this, clip) != null
        themedMenu(v, listOf(Mi("Preview quality", sub = q.map { (k, n) -> Mi(n, prefs.quality == k) { prefs.quality = k; stage.quality = k; push() } })) + (if (clip.video) listOf(Mi(if (has) "Use the proxy" else "Make a proxy", has && prefs.useProxy) { if (has) { prefs.useProxy = !prefs.useProxy; reopen() } else { ExportService.add(this, listOf(clip), prefs.spec(), true); pill("The proxy is being made. You can go on; it is used the next time the clip is opened", true) } }, Mi("Save this frame as a photo") { ExportSheet.show(this, listOf(clip), stage.position(), true) }) else emptyList()) +
            listOf(Mi("Copy the whole grade", divider = true) { heldGrade = clip.grade.copy(); pill("Grade copied") }, Mi("Match another clip …") { matchMenu(v) }) + (if (heldGrade != null) listOf(Mi("Paste the grade") { clip.grade = heldGrade!!.copy(); index = 0; touch(); done(); again() }) else emptyList()) + listOf(Mi("Reset the whole grade") { clip.grade = Grade(); index = 0; touch(); done(); again() }, Mi("Settings", divider = true) { startActivity(Intent(this, SettingsActivity::class.java)) })) }
    /** List of clips whose colours can be taken over. */
    private fun matchMenu(v: View) { val l = Library.all(this).filter { it !== clip }.take(20); if (l.isEmpty()) { pill("There is no other clip"); return }; themedMenu(v, l.map { o -> Mi(o.name.take(34)) { Thumbs.get(this, o) { b -> b?.let { x -> runOnUiThread { match(x) } } }?.let { match(it) } } }, "Take the colours of") }
    /** Brings the colours of this clip near those of another one, in the node that is open. */
    private fun match(b: android.graphics.Bitmap) { val x = android.graphics.Bitmap.createScaledBitmap(b.copy(android.graphics.Bitmap.Config.ARGB_8888, false), 96, 96, true); val px = IntArray(96 * 96); x.getPixels(px, 0, 96, 0, 0, 96, 96); val ref = Sample(FloatArray(px.size * 3) { (px[it / 3] shr (16 - 8 * (it % 3)) and 255) / 255f }, 96, 96); if (clip.input.source.flat && !clip.input.first) { pill("For log clips, set Input → Transform: First before matching", true); return }; stage.sample(index) { s -> Auto.match(s, ref, node); touch(); done(); again(); pill("Matched. Fine-tune it with the wheels") } }
    /** Menu of the time: single frames, in and out point, keyframes. */
    private fun frameMenu(v: View) { val f = 1000 / clip.fps; fun go(d: Float) { posMs = (posMs + d).toLong().coerceIn(0, clip.us / 1000); stage.seek(posMs); tick(); refreshKeys() }; themedMenu(v, listOf(Mi("One frame back") { go(-f) }, Mi("One frame forward") { go(f + 1) }, Mi("In point here", divider = true) { clip.inUs = min(posMs * 1000, clip.end - 100_000).coerceAtLeast(0); time?.inUs = clip.inUs; time?.invalidate() }, Mi("Out point here") { clip.outUs = max(posMs * 1000, clip.inUs + 100_000); time?.outUs = clip.outUs; time?.invalidate() }, Mi("Whole clip") { clip.inUs = 0; clip.outUs = 0; time?.inUs = 0; time?.outUs = 0; time?.invalidate() }, Mi("Repeat between in and out", prefs.loop) { prefs.loop = !prefs.loop }, Mi("Next keyframe", divider = true) { keys().firstOrNull { it > posMs + 20 }?.let { go((it - posMs).toFloat()) } }, Mi("Previous keyframe") { keys().lastOrNull { it < posMs - 20 }?.let { go((it - posMs).toFloat()) } })) }
    /** Times of all keyframes of the open node. */
    private fun keys(): List<Long> = node.keys.values.flatMap { it.keys }.distinct().sorted()
    /** Shows the keyframes in the time line. */
    private fun refreshKeys() { time?.keys = keys(); track() }
    /** Opens the clip again, with or without its proxy. */
    private fun reopen() { stage.open(clip, if (prefs.useProxy) Proxy.uri(this, clip) else null); stage.seek(posMs) }

    // ---------------- Stage.Listener ----------------

    override fun onScope(px: IntArray, w: Int, h: Int) { if (::scope.isInitialized && (prefs.scopesOn || hist != null)) scope.feed(px, w, h) }
    override fun onReady(w: Int, h: Int) { ready = true; info.text = facts(); fit(); if (clip.video && clip.input.source == Source.SDR && !clip.grade.touched) box.postDelayed({ if (!isDestroyed) stage.sample(0) { if (Auto.looksLog(it) && clip.input.source == Source.SDR) pill("This clip looks like log. Open Input and choose what it was recorded as", true) } }, 900) }
    /** Size, frame rate and kind of the clip in one line. */
    private fun facts() = "${clip.w} × ${clip.h}" + (if (clip.video) String.format(Locale.US, " · %.4g fps", clip.fps) + (if (clip.tenBit) " · 10 bit" else "") else if (clip.raw) " · RAW" else "") + (if (clip.video && prefs.useProxy && Proxy.uri(this, clip) != null) " · proxy" else "")
    private var ran = false
    override fun onTime(ms: Long, playing: Boolean) { if (!playing && ran && prefs.loop && ms == clip.us / 1000) { stage.seek(clip.inUs / 1000); stage.play(true); return }; ran = playing; posMs = ms; time?.ms = ms; playBtn?.text = if (playing) "❚❚" else "▶"; tick(); if (over.win?.track?.isNotEmpty() == true) track(); if (!playing) refreshSlides() else if (clip.outUs > 0 && ms * 1000 >= clip.outUs) { if (prefs.loop) stage.seek(clip.inUs / 1000) else stage.play(false) } }
    /** Shows the present moment. */
    private fun tick() { time?.ms = posMs; val s = posMs / 1000; clock?.text = String.format(Locale.US, "%d:%02d.%02d", s / 60, s % 60, (posMs % 1000 * clip.fps / 1000).toInt()) }
    /** Sliders with keyframes show the value of the new moment. */
    private fun refreshSlides() { if (node.keys.isNotEmpty()) { fun all(v: View) { if (v is Slide || v is Wheel) v.invalidate() else if (v is android.view.ViewGroup) for (i in 0 until v.childCount) all(v.getChildAt(i)) }; all(body) } }
    override fun onError(msg: String) { info.text = msg; pill(msg, true) }
    private var lastInfo = 0L
    override fun onSpeed(ms: Float, w: Int, h: Int) { val n = System.currentTimeMillis(); if (stage.playing && n - lastInfo > 500) { lastInfo = n; info.text = facts() + String.format(Locale.US, " · preview %d × %d, %.0f ms", w, h, ms) } }

    companion object { var held: Node? = null; var heldGrade: Grade? = null
        const val HELP = "1. Input: say what the clip was recorded as. Log clips turn normal, everything else can stay.\n2. Wheels: Auto, or set black (Lift), white (Gain) and the middle (Gamma) with the scopes in view.\n3. Add nodes with +. One task per node: first the correction, then the look, then details like a sky or a face.\n4. Export.\n\nHold the picture to see it before the grade. Tap a tool a second time for its explanation. Everything can be undone, and your files are never changed." }
}
