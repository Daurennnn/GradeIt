package com.gradeit

import android.graphics.Color
import android.graphics.PointF
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

/** Tools of the editor, in the order of the tabs. */
enum class Tool(val label: String, val help: String) {
    WHEELS("Wheels", "The basic correction. Lift moves the dark parts, Gamma the middle, Gain the bright parts, Offset everything.\n\n• Drag the ball towards a colour to tint that range.\n• Drag the dial below a wheel: darker or brighter.\n• Double tap: back to the start.\n\nAuto sets black, white and a neutral middle by itself. The pipette takes something grey or white in the picture and makes it neutral.\n\nKeep brightness: a colour change doesn't make the picture brighter or darker."),
    CURVES("Curves", "Tap the line for a new point and drag it. Double tap a point, or drag it far out, to remove it.\n\nLuma, Red, Green, Blue: input from left (dark) to right (bright), output upwards.\n\nHue vs hue turns one colour into another, hue vs saturation and luminance make one colour stronger, weaker, darker or brighter. The pipette marks a colour of the picture on the curve.\n\nSoft clip rounds off the ends, so nothing breaks off hard."),
    WINDOWS("Masks", "Selects a part of the picture by place (DaVinci Resolve calls this Power Windows). Add a circle, rectangle, gradient, polygon or curve and drag its handles in the picture.\n\nEverything this node does then works only inside. Several masks add up; Subtract cuts one out of the others. Invert: everything outside.\n\nTo let a mask follow something in a video, open Tracking. To select by colour, open Qualifier. If a node has both, only what both select is changed."),
    TRACK("Tracking", "Lets a mask follow a person or thing through a video.\n\n1. Go to a moment where it is easy to see.\n2. Add a mask and put it around it. It needs visible structure, not a plain area.\n3. Tap Track forward, and Track back for the part before.\n\nIt follows position, size and turning. Where the thing is hidden or leaves the picture, the track ends: go to where it is visible again and go on from there."),
    QUALIFIER("Qualifier", "Selects a part of the picture by colour, as a mask does by place. Tap the pipette, then the colour in the picture; everything this node does now applies only there.\n\nRefine with hue, saturation and luminance. Clean black removes specks outside, clean white fills holes inside, blur softens the edge. Show selection: the rest of the picture turns grey."),
    NODE("Nodes", "All steps as a tree. The picture runs along the lines from the clip on the left to the output on the right. It works like the node editor of DaVinci Resolve.\n\nGreen is the picture, blue is a selection (a key). A triangle takes something in, a square gives it out.\n\n• New line: drag from a square to a triangle of the same colour, or the other way round.\n• Disconnect: drag a line away and let it go on an empty place.\n• Lead it elsewhere: drag the line, or its triangle, to another triangle.\n• Drop a new green line onto another line: a mixer is put there.\n• Connect, Grab and Select at the top: Connect does everything, Grab only moves nodes, Select draws a frame around nodes to move them together, turn them off or delete them.\n• Move a node by dragging it. Drop it onto a line to put it in between.\n• Tap a node to open it, tap a line, a mixer or a matte for its menu, hold a node for more.\n\nParallel mixer: the changes of all branches are added. Layer mixer: each branch lies on top of the one above it, with a blend mode, where its node has selected something. Key mixer: puts selections together.\n\nBlue into a node: it works only where the other node has selected something, or where a matte is white. A matte is a black and white picture from a file.\n\nSigns in a node: bars = colours changed, ring = mask, dot in the ring = tracked, drop = qualifier.\n\nPinch to zoom, drag an empty place to move."),
    STILLS("Looks", "Save a grade as a look and use it on other clips, or start with a ready-made one: it is added as an ordinary node that you can open and change. Versions: several grades for the same clip, switched here. Everything stays changeable."),
    LOG("Log", "Like the wheels, but each one touches only its own range. Low range and High range move the borders. Good for warm highlights with cool shadows, because the middle, where skin lies, stays free."),
    HDR("HDR", "Six ranges, measured in stops of light from middle grey: Black, Dark, Shadow, Light, Highlight, Specular. The dial changes the exposure of a range, the ball its colour. Neighbouring ranges overlap softly."),
    WARPER("Warper", "All colours on a disc, turned like the vectorscope, with a net of handles. Outwards is stronger, around is another hue. The small dots are the colours of your picture. Move: pull a handle, the colours around it follow; double tap it to set it back; Rotate turns handles around the centre. Select: tap handles or drag a box, then move them together. Push: a soft brush that drags the handles under it, those in the middle fully, those at the edge less."),
    MIXER("Mixer", "Builds each output colour from the three input colours. For strong looks, for repairing a weak channel, and for black and white: there the red line says how much of each colour counts."),
    LUT("LUT", "A LUT is a ready-made colour recipe in a file. Tap one to use it in this node, and set its strength. Add your own: .cube, .3dl, a .zip of them, or HaldCLUT pictures.\n\nMost creative LUTs expect a normal picture. For log footage, set the input transform to happen first, or use a LUT made for that log."),
    BLUR("Blur", "Blur, sharpen and mist, and noise reduction. Luma noise reduction smooths grain, chroma removes coloured specks; colour can usually take more. Judge both at 100 %: pinch the picture. Radius says how fine the sharpened details are."),
    EFFECTS("Film & lens", "Film grain, halation (a red glow around lamps), glow, vignette, colour fringing and dehaze. They belong into a node after the correction."),
    INPUT("Input", "What the clip was recorded as, and what the result is made for.\n\nLog footage looks grey until it is transformed. Transform last: you grade the log picture and it is made normal at the end, as colourists do. Transform first: you grade a normal picture, which suits LUTs.\n\nExposure here works on the light itself, like in the camera."),
    CROP("Crop", "Shape, turning, mirroring and straightening. Drag the corners and edges in the picture.")
}

/** The groups at the bottom of the screen, each with its tools. The first ones work on the open node, the others ([whole]) on the whole clip. */
enum class Group(val label: String, val whole: Boolean, val tools: List<Tool>) {
    COLOUR("Colour", false, listOf(Tool.WHEELS, Tool.CURVES, Tool.LOG, Tool.HDR, Tool.WARPER, Tool.MIXER)), SELECT("Select", false, listOf(Tool.WINDOWS, Tool.TRACK, Tool.QUALIFIER)), EFFECTS("Effects", false, listOf(Tool.LUT, Tool.BLUR, Tool.EFFECTS)),
    NODES("Nodes", true, listOf(Tool.NODE)), LOOKS("Looks", true, listOf(Tool.STILLS)), CLIP("Clip", true, listOf(Tool.INPUT, Tool.CROP));
    companion object { fun of(t: Tool) = values().first { t in it.tools } }
}

/** What the panels need from the editor. */
interface Desk {
    val act: android.app.Activity; val clip: Clip; val node: Node; val index: Int; val stage: Stage; val over: Overlay
    /** Something was changed: draw again. */ fun touch()
    /** A change is finished: remember it for undo. */ fun done()
    /** Builds the panel again. */ fun again()
    /** The next tap in the picture picks a colour. */ fun pick(hint: String, live: Boolean = false, f: (FloatArray, Float, Float) -> Unit)
    fun sample(node: Int, f: (Sample) -> Unit); fun setView(v: Int); val viewKind: Int; fun nowMs(): Long; fun addLut(); fun track(back: Boolean); fun addNode(j: Join); fun addMatte(); /** What a finger does in the tree. */ var hand: TreeView.Hand; /** Height of the panel, in pixels. */ val room: Int; fun nodeMenu(v: View, i: Int); fun openNode(i: Int); fun openTool(t: Tool);
    /** Starts the undo steps anew, after something that can't be undone. */ fun forget(); fun undoReset(label: String)
    var hist: ((IntArray) -> Unit)?; /** Gets the colours of the chosen points, as the open node receives them. */ var spots: ((List<Mark>) -> Unit)?; var chan: Int; var winAt: Int; var page: Int
}

/** Builds the controls below the picture, one function per tool. */
class Panels(private val d: Desk) {
    private val c get() = d.act; private fun px(v: Float) = c.dp(v).toInt()
    private val col = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12f), px(4f), px(12f), px(14f)) }

    /** The panel of a tool, built new each time. */
    fun build(t: Tool): View { (col.parent as? android.view.ViewGroup)?.removeView(col); col.removeAllViews(); when (t) { Tool.WHEELS -> wheels(); Tool.LOG -> log(); Tool.HDR -> hdr(); Tool.CURVES -> curves(); Tool.WARPER -> warper(); Tool.MIXER -> mixer(); Tool.QUALIFIER -> qualifier(); Tool.WINDOWS -> windows(); Tool.TRACK -> tracking(); Tool.BLUR -> blur(); Tool.EFFECTS -> effects(); Tool.LUT -> lut(); Tool.NODE -> nodes(); Tool.INPUT -> input(); Tool.CROP -> crop(); Tool.STILLS -> stills() }
        return ScrollView(c).apply { isVerticalScrollBarEnabled = false; addView(col, FrameLayout.LayoutParams(-1, -2)) } }

    // ---- building blocks
    /** Puts a view below the others. */
    private fun add(v: View, h: Int = -2, top: Float = 0f) { col.addView(v, LinearLayout.LayoutParams(-1, h).apply { topMargin = px(top) }) }
    /** A button; [on] = highlighted. */
    private fun button(t: String, on: Boolean = false, f: (View) -> Unit) = uiButton(c, t, Variant.SECONDARY, on, f)
    /** Several views side by side; can be scrolled when they don't fit. */
    private fun row(vararg v: View, even: Boolean = false, top: Float = 0f) { val l = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }; v.forEachIndexed { i, x -> l.addView(x, LinearLayout.LayoutParams(if (even) 0 else -2, -2, if (even) 1f else 0f).apply { if (i > 0) leftMargin = px(6f) }) }; if (even) add(l, top = top) else add(HorizontalScrollView(c).apply { isHorizontalScrollBarEnabled = false; addView(l) }, top = top) }
    /** One small picture of the row: name, chosen or not, and the grade it shows. */
    private class Tile(val name: String, val on: Boolean, val grade: Grade)
    /** A row of small pictures: this clip with different grades. */
    private fun tiles(l: List<Tile>, tap: (Int, View) -> Unit, hold: ((Int) -> Unit)? = null) { if (l.isEmpty()) return; val r = LinearLayout(c); l.forEachIndexed { i, t -> val im = ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(Theme.surface2); if (t.on) { val p = px(2f); setPadding(p, p, p, p); setBackgroundColor(Theme.accent) } }
            val cell = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; addView(im, LinearLayout.LayoutParams(px(96f), px(68f))); addView(TextView(c).apply { text = t.name; textSize = Tok.CAPTION; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = Gravity.CENTER; setTextColor(if (t.on) Theme.accent else Color.WHITE); setPadding(0, px(4f), 0, 0) }, LinearLayout.LayoutParams(px(96f), -2)); setOnClickListener { tap(i, it) }; if (hold != null) setOnLongClickListener { hold(i); true }; squishy() }
            r.addView(cell, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = px(8f) }); if (i < 60) d.stage.small(t.grade, 200) { im.setImageBitmap(it) } }
        add(HorizontalScrollView(c).apply { isHorizontalScrollBarEnabled = false; addView(r) }, top = 6f) }
    /** Small explaining text. */
    private fun note(t: String) = add(TextView(c).apply { text = t; textSize = Tok.CAPTION; setTextColor(Tok.FAINT) }, top = 6f)
    /** Small heading. */
    private fun head(t: String) = add(TextView(c).apply { text = t; textSize = Tok.CAPTION; setTextColor(Theme.soft); letterSpacing = .06f }, top = 10f)
    /** A slider for a control of the node, with a keyframe mark for videos. */
    private fun slide(p: P, label: String = p.label, scale: Float = 100f, tint: Int? = null, fmt: ((Float) -> String)? = null) { val n = d.node
        val s = Slide(c, label, p.min, p.max, p.def, { n.at(d.nowMs())[p.ordinal] }, fmt ?: { v -> val x = (v - (if (p.def == 1f && scale == 100f) 0f else 0f)) * scale; if (scale >= 50) "%.0f".format(Locale.US, x) else "%.2f".format(Locale.US, x) }, tint) { v -> put(n, p, v) }; s.onDone = { d.done() }; s.onHold = { type(label, p, scale) }
        if (d.clip.video) { s.key = { val m = n.keys[p]; if (m == null) 0 else if (m.keys.any { kotlin.math.abs(it - d.nowMs()) < 25 }) 2 else 1 }; s.onKey = { keyframe(n, p) } }; add(s) }
    /** Changes a value; on a control with keyframes this sets one at the current moment. */
    private fun put(n: Node, p: P, v: Float) { val m = n.keys[p]; if (m != null) m[near(m, d.nowMs())] = floatArrayOf(v.coerceIn(p.min, p.max)) else n[p] = v; d.touch() }
    /** The keyframe at this moment, if there is one, otherwise the moment itself. */
    private fun near(m: java.util.TreeMap<Long, FloatArray>, t: Long) = m.keys.firstOrNull { kotlin.math.abs(it - t) < 25 } ?: t
    /** Sets or removes a keyframe. */
    private fun keyframe(n: Node, p: P) { val t = d.nowMs(); val m = n.keys[p]; if (m == null) { n.keys[p] = java.util.TreeMap<Long, FloatArray>().apply { put(t, floatArrayOf(n[p])) }; c.pill("Keyframe set. Move to another moment and change the value: the app changes it evenly in between") } else { val k = near(m, t); if (k in m) { m.remove(k); if (m.isEmpty()) n.keys.remove(p) } else m[t] = floatArrayOf(lerp(m, t)[0]) }; d.touch(); d.done() }
    /** Typing a value by hand. */
    private fun type(label: String, p: P, scale: Float) { val e = themedEdit(c, "%.2f".format(Locale.US, d.node.at(d.nowMs())[p.ordinal] * scale)).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED; check = { q -> if (q.replace(',', '.').toFloatOrNull() == null) "Type a number" else null } }; themedDialog(c, label, "From ${"%.0f".format(p.min * scale)} to ${"%.0f".format(p.max * scale)}", e) { e.text.toString().replace(',', '.').toFloatOrNull()?.let { put(d.node, p, it / scale); d.done(); d.again() } } }

    // ---- wheels
    /** A wheel for four controls: red, green, blue and all together. [k] = how far the rim is. */
    private fun wheel(name: String, r: P, g: P, b: P, y: P, k: Float): Wheel { val n = d.node; val def = r.def
        fun v(p: P) = n.at(d.nowMs())[p.ordinal]
        val w = Wheel(c, name, { val a = v(r) - def; val e = v(g) - def; val f = v(b) - def; val l = .2126f * a + .7152f * e + .0722f * f; PointF((f - l) / k, (a - l) / k) },
            { x, q -> val l0 = .2126f * (v(r) - def) + .7152f * (v(g) - def) + .0722f * (v(b) - def); put(n, r, def + l0 + q * k); put(n, b, def + l0 + x * k); put(n, g, def + l0 - (.2126f * q + .0722f * x) / .7152f * k) },
            { v(y) }, { put(n, y, it) }, y.min, y.max, y.def) { if (def == 1f) "%.2f".format(Locale.US, v(y)) else "%+.2f".format(Locale.US, v(y)) }
        w.onDone = { d.done() }; return w }
    /** Wheels side by side. */
    private fun wheelRow(vararg w: Wheel) { val l = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }; val wide = c.resources.displayMetrics.widthPixels; val h = px(142f).coerceAtMost(wide / 2); w.forEach { l.addView(it, LinearLayout.LayoutParams(0, h, 1f)) }; add(l, h, 2f) }
    /** The same four controls as sliders. */
    private fun bars(name: String, r: P, g: P, b: P, y: P) { head(name); slide(y, "All"); slide(r, "Red", tint = 0xFFFF6B6B.toInt()); slide(g, "Green", tint = 0xFF6BE07A.toInt()); slide(b, "Blue", tint = 0xFF6F9BFF.toInt()) }

    /** Panel of the primaries. */
    private fun wheels() { val pf = Prefs(c); val n = d.node
        row(button("Auto") { d.sample(d.index) { s -> val i = d.clip.input; val (lo, hi) = Auto.ends(i, if (i.lut.isEmpty()) null else Luts.load(c, i.lut)); Auto.balance(s, n, lo, hi); d.touch(); d.done(); d.again() } }, button("⌖ White point") { d.pick("Tap something grey or white") { rgb, _, _ -> Auto.white(rgb, n, d.clip.input.source.curve.isLog && !d.clip.input.first || d.clip.raw && !d.clip.input.first); d.touch(); d.done(); d.again() } }, button(if (pf.bars) "Show wheels" else "Show bars") { pf.bars = !pf.bars; d.again() }, button("Reset") { reset("Wheels", P.LIFT_R, P.EXPOSURE) })
        if (pf.bars) { bars("Lift", P.LIFT_R, P.LIFT_G, P.LIFT_B, P.LIFT_Y); bars("Gamma", P.GAMMA_R, P.GAMMA_G, P.GAMMA_B, P.GAMMA_Y); bars("Gain", P.GAIN_R, P.GAIN_G, P.GAIN_B, P.GAIN_Y); bars("Offset", P.OFF_R, P.OFF_G, P.OFF_B, P.OFF_Y); head("Adjust") }
        else wheelRow(wheel("Lift", P.LIFT_R, P.LIFT_G, P.LIFT_B, P.LIFT_Y, .22f), wheel("Gamma", P.GAMMA_R, P.GAMMA_G, P.GAMMA_B, P.GAMMA_Y, .35f), wheel("Gain", P.GAIN_R, P.GAIN_G, P.GAIN_B, P.GAIN_Y, .5f), wheel("Offset", P.OFF_R, P.OFF_G, P.OFF_B, P.OFF_Y, .22f))
        slide(P.EXPOSURE, scale = 1f); slide(P.CONTRAST); slide(P.PIVOT, scale = 1f); slide(P.TEMP); slide(P.TINT); slide(P.SAT); slide(P.BOOST); slide(P.SHADOWS); slide(P.HIGHLIGHTS); slide(P.DETAIL); slide(P.HUE, scale = 1f, fmt = { "%.0f°".format(it) }); slide(P.LUMMIX) }
    /** Puts a group of controls back. */
    private fun reset(name: String, from: P, to: P) { val n = d.node; for (i in from.ordinal..to.ordinal) { n[P.ALL[i]] = P.ALL[i].def; n.keys.remove(P.ALL[i]) }; d.touch(); d.done(); d.again(); d.undoReset(name) }

    /** Panel of the log wheels. */
    private fun log() { wheelRow(wheel("Shadow", P.LS_R, P.LS_G, P.LS_B, P.LS_Y, .18f), wheel("Midtone", P.LM_R, P.LM_G, P.LM_B, P.LM_Y, .18f), wheel("Highlight", P.LH_R, P.LH_G, P.LH_B, P.LH_Y, .18f)); slide(P.LOW_RANGE, scale = 1f); slide(P.HIGH_RANGE, scale = 1f); row(button("Reset") { reset("Log wheels", P.LS_R, P.HIGH_RANGE) }) }

    /** Panel of the HDR wheels. */
    private fun hdr() { val z = listOf("Black" to P.BLACK_E, "Dark" to P.DARK_E, "Shadow" to P.SHADOW_E, "Light" to P.LIGHT_E, "Highlight" to P.HIGH_E, "Specular" to P.SPEC_E); val n = d.node; fun q(p: P, i: Int) = P.ALL[p.ordinal + i]
        fun w(a: Pair<String, P>): Wheel { val e = a.second; fun v(p: P) = n.at(d.nowMs())[p.ordinal]
            return Wheel(c, a.first, { PointF(v(q(e, 1)), v(q(e, 2))) }, { x, y -> put(n, q(e, 1), x); put(n, q(e, 2), y) }, { v(e) }, { put(n, e, it) }, e.min, e.max, 0f) { "%+.2f stops".format(Locale.US, v(e)) }.apply { onDone = { d.done() } } }
        wheelRow(w(z[0]), w(z[1]), w(z[2])); wheelRow(w(z[3]), w(z[4]), w(z[5])); head("Saturation"); z.forEach { slide(q(it.second, 3), it.first) }; row(button("Reset") { reset("HDR wheels", P.BLACK_E, P.SPEC_S) }) }

    // ---- curves
    /** Panel of the curves. */
    private fun curves() { val n = d.node; val v = CurveView(c); val k = Cv.ALL[d.chan]; v.show(k, n.curves[k.ordinal]); v.onChange = { d.touch() }; v.onDone = { d.done() }; d.hist = { h -> v.hist = h }; d.spots = { m -> v.marks = m }
        row(*Cv.ALL.map { q -> button(listOf("Luma", "Red", "Green", "Blue", "Hue–hue", "Hue–sat", "Hue–lum", "Lum–sat", "Sat–sat", "Sat–lum")[q.ordinal] + if (n.curves[q.ordinal].isNotEmpty()) " •" else "", q == k) { d.chan = q.ordinal; d.again() } }.toTypedArray()); add(v, px(210f), 6f)
        val b = ArrayList<View>(); if (k.cyclic) b.add(button("⌖ Mark a colour") { d.pick("Tap a colour") { rgb, _, _ -> val h = FloatArray(3); Color.RGBToHSV((rgb[0].coerceIn(0f, 1f) * 255).toInt(), (rgb[1].coerceIn(0f, 1f) * 255).toInt(), (rgb[2].coerceIn(0f, 1f) * 255).toInt(), h); val l = n.curves[k.ordinal]; if (l.isEmpty()) for (i in 0..5) l.add(floatArrayOf(i / 6f, .5f)); val s = Spline(l, true); val x = h[0] / 360f; for (o in listOf(-.07f, 0f, .07f)) { val t = (x + o + 1) % 1; if (l.none { kotlin.math.abs(it[0] - t) < .03f }) l.add(floatArrayOf(t, s.at(t))) }; l.sortBy { it[0] }; d.touch(); d.done(); d.again() } })
        if (!k.flat) b.add(button("S-curve") { val l = n.curves[k.ordinal]; l.clear(); l.addAll(listOf(floatArrayOf(0f, 0f), floatArrayOf(.25f, .19f), floatArrayOf(.5f, .5f), floatArrayOf(.75f, .81f), floatArrayOf(1f, 1f))); d.touch(); d.done(); d.again() })
        b.add(button("Reset curve") { n.curves[k.ordinal].clear(); d.touch(); d.done(); d.again() }); b.add(button("Reset all") { n.curves.forEach { it.clear() }; d.touch(); d.done(); d.again() }); row(*b.toTypedArray()); slide(P.CLIP_LOW); slide(P.CLIP_HIGH) }
    /** Panel of the colour warper. */
    private fun warper() { val v = WarpView(c); d.spots = { m -> v.marks = m }; v.show(d.node.warp); v.onChange = { d.touch() }; v.onDone = { d.done() }
        // The buttons of the tools change the view in place, so chosen handles stay chosen.
        val tools = WarpView.Tool.values().map { t -> button(t.label, WarpView.tool == t) {} }
        val turn = button("Rotate around the centre", WarpView.rotate) {}; val none = button("Select none") { v.unselect() }
        val size = Slide(c, "Brush size", .1f, 1f, .4f, { WarpView.brush }, { "%.0f".format(Locale.US, it * 100) }, null) { WarpView.brush = it; v.invalidate() }
        fun sync() { tools.forEachIndexed { i, b -> b.isSelected = WarpView.tool.ordinal == i }; turn.isSelected = WarpView.rotate
            turn.visibility = if (WarpView.tool == WarpView.Tool.MOVE) View.VISIBLE else View.GONE; size.visibility = if (WarpView.tool == WarpView.Tool.PUSH) View.VISIBLE else View.GONE; none.visibility = if (WarpView.tool == WarpView.Tool.SELECT) View.VISIBLE else View.GONE }
        tools.forEachIndexed { i, b -> b.setOnClickListener { v.setTool(WarpView.Tool.values()[i]); sync() } }; turn.setOnClickListener { WarpView.rotate = !WarpView.rotate; sync() }
        row(*tools.toTypedArray(), even = true); add(turn, top = 6f); add(none, top = 6f); add(size, top = 6f); sync()
        add(v, px(260f), 6f); row(button("Reset") { d.node.warp.clear(); d.touch(); d.done(); d.again() })
        d.sample(d.index) { s -> val h = FloatArray(3); val n = s.rgb.size / 3; val st = maxOf(1, n / 900); v.cloud = FloatArray(n / st * 2) { i -> val q = i / 2 * st * 3; Color.RGBToHSV((s.rgb[q].coerceIn(0f, 1f) * 255).toInt(), (s.rgb[q + 1].coerceIn(0f, 1f) * 255).toInt(), (s.rgb[q + 2].coerceIn(0f, 1f) * 255).toInt(), h); if (i % 2 == 0) h[0] / 360 else h[1] } } }
    /** Panel of the channel mixer. */
    private fun mixer() { val bw = d.node[P.MONO] > 0; row(button("Colour", !bw) { d.node[P.MONO] = 0f; d.touch(); d.done(); d.again() }, button("Black and white", bw) { d.node[P.MONO] = 1f; if (d.node[P.MIX_RR] == 1f && d.node[P.MIX_RG] == 0f) { d.node[P.MIX_RR] = .3f; d.node[P.MIX_RG] = .59f; d.node[P.MIX_RB] = .11f }; d.touch(); d.done(); d.again() }, button("Reset") { reset("Mixer", P.MIX_RR, P.MIX_KEEP) })
        if (bw) { head("How much each colour counts"); slide(P.MIX_RR, "Red", tint = 0xFFFF6B6B.toInt()); slide(P.MIX_RG, "Green", tint = 0xFF6BE07A.toInt()); slide(P.MIX_RB, "Blue", tint = 0xFF6F9BFF.toInt()); slide(P.MONO, "Strength") }
        else for ((t, a) in listOf("Red output" to P.MIX_RR, "Green output" to P.MIX_GR, "Blue output" to P.MIX_BR)) { head(t); for (i in 0..2) slide(P.ALL[a.ordinal + i], listOf("Red", "Green", "Blue")[i], tint = listOf(0xFFFF6B6B, 0xFF6BE07A, 0xFF6F9BFF)[i].toInt()) }; if (!bw) { head("Overall"); slide(P.MIX_KEEP) } }

    // ---- selections
    /** Button that shows what is selected. */
    private fun showKey() = button(listOf("Show selection", "Selection: on grey", "Selection: black / white")[if (d.viewKind in 1..2) d.viewKind else 0], d.viewKind in 1..2) { d.setView(when (d.viewKind) { 1 -> 2; 2 -> 0; else -> 1 }); d.again() }
    /** Panel of the selection by colour. */
    private fun qualifier() { val n = d.node; val on = n[P.Q_ON] > .5f
        row(button("⌖ Pick colour") { d.pick("Tap the colour, or drag over several") { rgb, _, _ -> learn(n, rgb); d.touch(); d.done(); d.again() } }, button("⌖ Add") { d.pick("Tap a colour to add") { rgb, _, _ -> learn(n, rgb, 1); d.touch(); d.done(); d.again() } }, button("⌖ Take away") { d.pick("Tap a colour that shouldn't be selected") { rgb, _, _ -> learn(n, rgb, -1); d.touch(); d.done(); d.again() } }, button(if (on) "On" else "Off", on) { n[P.Q_ON] = if (on) 0f else 1f; d.touch(); d.done(); d.again() })
        row(showKey(), button("Invert", n[P.Q_INV] > .5f) { n[P.Q_INV] = 1 - n[P.Q_INV]; d.touch(); d.done(); d.again() }, button("Skin") { n[P.Q_ON] = 1f; n[P.Q_HUE] = 22f; n[P.Q_HUEW] = 34f; n[P.Q_HUES] = 12f; n[P.Q_SATL] = .15f; n[P.Q_SATH] = .75f; n[P.Q_SATS] = .1f; d.touch(); d.done(); d.again() }, button("Sky") { n[P.Q_ON] = 1f; n[P.Q_HUE] = 210f; n[P.Q_HUEW] = 60f; n[P.Q_HUES] = 15f; n[P.Q_SATL] = .1f; n[P.Q_SATH] = 1f; n[P.Q_LUML] = .25f; d.touch(); d.done(); d.again() }, button("Reset") { reset("Qualifier", P.Q_ON, P.Q_INV) })
        if (!on) { note("Pick a colour to start."); return }
        head("Hue"); slide(P.Q_HUE, "Centre", 1f, fmt = { "%.0f°".format(it) }); slide(P.Q_HUEW, "Width", 1f, fmt = { "%.0f°".format(it) }); slide(P.Q_HUES, "Softness", 1f, fmt = { "%.0f°".format(it) }); head("Saturation"); slide(P.Q_SATL, "Low"); slide(P.Q_SATH, "High"); slide(P.Q_SATS, "Softness"); head("Luminance"); slide(P.Q_LUML, "Low"); slide(P.Q_LUMH, "High"); slide(P.Q_LUMS, "Softness"); head("Refine"); slide(P.Q_BLACK); slide(P.Q_WHITE); slide(P.Q_BLUR) }
    /** Sets the selection around a colour ([how] 0), widens it (1) or keeps the colour out (−1). */
    private fun learn(n: Node, c: FloatArray, how: Int = 0) { val h = FloatArray(3); Color.RGBToHSV((c[0].coerceIn(0f, 1f) * 255).toInt(), (c[1].coerceIn(0f, 1f) * 255).toInt(), (c[2].coerceIn(0f, 1f) * 255).toInt(), h); val y = .2126f * c[0] + .7152f * c[1] + .0722f * c[2]; val grey = h[1] < .08f
        if (how == 0) { n[P.Q_ON] = 1f; n[P.Q_HUE] = h[0]; n[P.Q_HUEW] = if (grey) 360f else 24f; n[P.Q_HUES] = 12f; n[P.Q_SATL] = (h[1] - .2f).coerceAtLeast(0f); n[P.Q_SATH] = (h[1] + .25f).coerceAtMost(1f); n[P.Q_SATS] = .1f; n[P.Q_LUML] = (y - .22f).coerceAtLeast(0f); n[P.Q_LUMH] = (y + .25f).coerceAtMost(1f); n[P.Q_LUMS] = .1f; return }
        var e = h[0] - n[P.Q_HUE]; if (e > 180) e -= 360; if (e < -180) e += 360; val half = n[P.Q_HUEW] / 2
        if (how > 0) { if (!grey && kotlin.math.abs(e) > half - 4) { val lo = minOf(-half, e - 5); val hi = maxOf(half, e + 5); n[P.Q_HUEW] = hi - lo; n[P.Q_HUE] = (n[P.Q_HUE] + (hi + lo) / 2 + 360) % 360 }; n[P.Q_SATL] = minOf(n[P.Q_SATL], (h[1] - .05f).coerceAtLeast(0f)); n[P.Q_SATH] = maxOf(n[P.Q_SATH], (h[1] + .05f).coerceAtMost(1f)); n[P.Q_LUML] = minOf(n[P.Q_LUML], (y - .05f).coerceAtLeast(0f)); n[P.Q_LUMH] = maxOf(n[P.Q_LUMH], (y + .05f).coerceAtMost(1f)) }
        else { // The limit that is closest to the colour moves past it.
            val o = listOf(kotlin.math.abs(half - kotlin.math.abs(e)) / 90 to 0, (h[1] - n[P.Q_SATL]) to 1, (n[P.Q_SATH] - h[1]) to 2, (y - n[P.Q_LUML]) to 3, (n[P.Q_LUMH] - y) to 4).filter { it.first >= 0 }.minByOrNull { it.first } ?: return
            when (o.second) { 0 -> { val b = kotlin.math.abs(e) - n[P.Q_HUES]; val s = if (e > 0) -1 else 1; val cut = (half - b).coerceAtLeast(2f); n[P.Q_HUEW] = (n[P.Q_HUEW] - cut).coerceAtLeast(4f); n[P.Q_HUE] = (n[P.Q_HUE] + s * cut / 2 + 360) % 360 }; 1 -> n[P.Q_SATL] = h[1] + n[P.Q_SATS]; 2 -> n[P.Q_SATH] = h[1] - n[P.Q_SATS]; 3 -> n[P.Q_LUML] = y + n[P.Q_LUMS]; else -> n[P.Q_LUMH] = y - n[P.Q_LUMS] } } }

    /** Panel of the masks. */
    private fun windows() { val n = d.node; d.winAt = d.winAt.coerceIn(0, maxOf(0, n.wins.size - 1)); val w = n.wins.getOrNull(d.winAt); d.over.win = w; d.over.mode = if (w == null) Overlay.Mode.VIEW else if (w.shape >= Shape.POLYGON && w.pts.size < 3) Overlay.Mode.DRAW else Overlay.Mode.WINDOW; d.over.hint = if (d.over.mode == Overlay.Mode.DRAW) "Tap the corners one after the other" else null
        fun change() { d.over.invalidate(); d.touch(); d.done(); d.again() }
        row(*Shape.values().map { s -> button("+ " + s.label) { if (n.wins.size >= 8) c.pill("Eight masks per node at most") else { n.wins.add(when (s) { Shape.GRADIENT -> Win(s, soft = .2f); Shape.BOX -> Win(s, w = .3f, h = .2f, soft = .05f); Shape.POLYGON, Shape.CURVE -> Win(s, soft = .04f); else -> Win(s) }); d.winAt = n.wins.size - 1; change() } } }.toTypedArray())
        if (w == null) { note("Add a mask: this node then works only inside it."); return }
        if (n.wins.size > 1) row(*n.wins.mapIndexed { i, q -> button("${i + 1} ${q.shape.label}", i == d.winAt) { d.winAt = i; d.again() } }.toTypedArray())
        row(button(if (w.on) "On" else "Off", w.on) { w.on = !w.on; change() }, button("Invert", w.invert) { w.invert = !w.invert; change() }, button("Subtract", w.subtract) { w.subtract = !w.subtract; change() }, showKey(), button("Copy") { if (n.wins.size < 8) { n.wins.add(w.copy().also { it.x += .06f; it.y += .06f }); d.winAt = n.wins.size - 1; change() } }, button("Delete") { n.wins.remove(w); change() })
        if (d.clip.video) row(button("Track forward ▸") { d.track(false) }, button("◂ Track back") { d.track(true) }, button("More about tracking") { d.openTool(Tool.TRACK) })
        fun s(l: String, a: Float, b: Float, e: Float, get: () -> Float, f: (Float) -> String = { "%.0f".format(it * 100) }, set: (Float) -> Unit) = add(Slide(c, l, a, b, e, get, f) { set(it); d.over.invalidate(); d.touch() }.apply { onDone = { d.done() } })
        s("Softness", 0f, 1f, .15f, { w.soft }) { w.soft = it }; s("Opacity", 0f, 1f, 1f, { w.opacity }) { w.opacity = it }; if (w.shape < Shape.POLYGON) { s("Turn", -180f, 180f, 0f, { w.rot }, { "%.0f°".format(it) }) { w.rot = it } }; if (w.shape == Shape.CIRCLE || w.shape == Shape.BOX) { s("Width", .01f, 1.5f, .25f, { w.w }) { w.w = it }; s("Height", .01f, 1.5f, .25f, { w.h }) { w.h = it } } }

    /** Panel for letting a mask follow something. */
    private fun tracking() { val n = d.node
        if (!d.clip.video) { note("Tracking follows something through a video. In a photo, a mask stays where you put it."); row(button("Open Masks") { d.openTool(Tool.WINDOWS) }); return }
        if (n.wins.isEmpty()) { note("Tracking needs a mask in this node. Add one and put it around what it should follow."); row(button("+ Circle") { n.wins.add(Win(Shape.CIRCLE)); d.winAt = 0; d.touch(); d.done(); d.again() }, button("+ Rectangle") { n.wins.add(Win(Shape.BOX, w = .3f, h = .2f, soft = .05f)); d.winAt = 0; d.touch(); d.done(); d.again() }, button("All shapes") { d.openTool(Tool.WINDOWS) }); return }
        d.winAt = d.winAt.coerceIn(0, n.wins.size - 1); val w = n.wins[d.winAt]; d.over.win = w; d.over.mode = Overlay.Mode.WINDOW; if (n.wins.size > 1) row(*n.wins.mapIndexed { i, q -> button("${i + 1} ${q.shape.label}", i == d.winAt) { d.winAt = i; d.again() } }.toTypedArray())
        row(button("◂ Track back") { d.track(true) }, button("Track forward ▸") { d.track(false) }); fun t(ms: Long) = String.format(Locale.US, "%d:%02d.%d", ms / 60000, ms / 1000 % 60, ms % 1000 / 100)
        if (w.track.isEmpty()) note("Put the mask around what it should follow, at a moment where it is easy to see. Then track forward, and back for the part before.")
        else { note("Follows from ${t(w.track.firstKey())} to ${t(w.track.lastKey())}. Before and after, the mask stays where the track ends."); row(button("Forget the track") { w.track.clear(); d.over.invalidate(); d.touch(); d.done(); d.again() }, button("Forget from here on") { w.track.tailMap(d.nowMs(), false).clear(); d.touch(); d.done(); d.again() }, button("Forget up to here") { w.track.headMap(d.nowMs(), false).clear(); d.touch(); d.done(); d.again() }) }
        row(showKey(), button("Shape and softness") { d.openTool(Tool.WINDOWS) }) }

    // ---- the rest
    /** Panel for blur, sharpening and noise. */
    private fun blur() { head("Blur and sharpen"); slide(P.BLUR); slide(P.SHARPEN); slide(P.SHARP_R); slide(P.MIST); head("Noise reduction"); slide(P.NR_LUM, "Luma"); slide(P.NR_CHROMA, "Chroma"); slide(P.NR_RADIUS); row(button("Reset") { reset("Blur and noise", P.BLUR, P.NR_RADIUS) }) }
    /** Panel of the effects. */
    private fun effects() { slide(P.GRAIN); slide(P.GRAIN_SIZE); slide(P.HALATION); slide(P.GLOW); slide(P.VIG); slide(P.VIG_SIZE); slide(P.VIG_SOFT); slide(P.DEHAZE); slide(P.FRINGE); row(button("Reset") { reset("Effects", P.GRAIN, P.DEHAZE) }) }
    /** Panel of the LUTs. */
    private fun lut() { val n = d.node; row(button("+ Add LUT") { d.addLut() }, button("None", n.lut.isEmpty()) { n.lut = ""; d.touch(); d.done(); d.again() }); if (n.lut.isNotEmpty()) slide(P.LUT_MIX); val l = Luts.names(c); if (l.isEmpty()) note("No LUTs yet. Add .cube, .3dl or HaldCLUT files, or a .zip with them; you can pick several at once.")
        tiles(l.map { x -> Tile(x, n.lut == x, d.clip.grade.copy().also { g -> g.nodes[d.index].lut = x }) }, { i, _ -> n.lut = l[i]; d.touch(); d.done(); d.again() }) { i -> val x = l[i]; themedDialog(c, "Delete “$x”?", "Nodes that use it lose its effect.", ok = "Delete", danger = true) { Luts.delete(c, x); if (n.lut == x) n.lut = ""; d.touch(); d.again() } } }
    private var tall = false; private val picked = LinkedHashSet<Int>(); private var tree: TreeView? = null; private var seen: Set<Int> = emptySet(); private val shots = HashMap<Int, android.graphics.Bitmap>()
    /** Makes the small pictures in the tree: what each node gives out. */
    private fun shoot(v: TreeView, g: Grade) { v.shots = shots; for (n in g.nodes) if (n.kind == Kind.NODE) { val q = g.copy(); q.out.src.clear(); q.out.src.add(n.id); q.tidy(); d.stage.small(q, 180) { shots[n.id] = it; v.shots = shots } }
        else if (n.kind == Kind.MATTE) { val f = n.matte; val id = n.id; Thread { Mattes.load(c, f)?.let { b -> val k = 180f / maxOf(b.width, b.height); val m = android.graphics.Bitmap.createScaledBitmap(b, maxOf(1, (b.width * k).toInt()), maxOf(1, (b.height * k).toInt()), true); v.post { shots[id] = m; v.shots = shots } } }.start() } }
    /** Panel of the node tree, and of what belongs to the open node as a whole. */
    private fun nodes() { val g = d.clip.grade; val n = d.node; val v = TreeView(c); fun ch(f: () -> Unit) { f(); d.touch(); d.done(); d.again() }
        fun into(open: Node, f: () -> Unit) = ch { f(); d.openNode(g.nodes.indexOf(open).coerceAtLeast(0)) }
        picked.retainAll(g.nodes.map { it.id }.toSet()); v.hand = d.hand; v.picked.addAll(picked); if (seen == g.nodes.map { it.id }.toSet()) v.camera = tree?.camera; seen = g.nodes.map { it.id }.toSet(); tree = v; v.show(g, n.id); shoot(v, g)
        // As tall as fits, so that the first row of buttons below it can still be seen; more on demand.
        if (d.hand == TreeView.Hand.LINES) picked.clear(); add(v, if (tall) px(460f) else maxOf(px(190f), d.room - px(96f)))
        val acts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }; add(acts, top = 6f)
        // What can be done with the picked nodes, below the tree.
        fun fill() { acts.removeAllViews(); val l = g.nodes.filter { it.id in picked }; if (l.isEmpty()) { acts.addView(TextView(c).apply { text = d.hand.hint; textSize = Tok.CAPTION; setTextColor(Tok.FAINT) }); return }
            val can = l.filter { it.kind == Kind.NODE }; val on = can.any { it.on }; val b = LinearLayout(c); acts.setPadding(0, 0, 0, 0); fun put(x: View) = b.addView(x, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = px(6f) })
            if (can.isNotEmpty()) put(button(if (on) "Turn off (${can.size})" else "Turn on (${can.size})") { into(n) { can.forEach { it.on = !on } } })
            put(button("Delete (${l.size})") { val before = g.nodes.count { it.kind == Kind.NODE }; into(n) { l.sortedBy { it.kind == Kind.NODE }.forEach { if (it in g.nodes) g.drop(it) }; picked.clear() }; c.pill(if (can.size >= before) "Deleted. One node always stays. Undo brings the others back" else "Deleted. Undo brings them back") })
            put(button("Pick none") { picked.clear(); v.picked.clear(); v.invalidate(); fill() }); acts.addView(b) }
        fill()
        v.host = object : TreeView.Host {
            override fun select(id: Int) = d.openNode(g.nodes.indexOfFirst { it.id == id })
            override fun menu(id: Int) = g.nodes.indexOfFirst { it.id == id }.let { i -> if (g.nodes[i].kind == Kind.NODE) d.nodeMenu(v, i) else partMenu(v, g.nodes[i]) }
            override fun changed(say: String?) { into(n) {}; say?.let { c.pill(it) } }
            override fun message(s: String) = c.pill(s)
            override fun picked() { this@Panels.picked.clear(); this@Panels.picked.addAll(v.picked); fill() }
            override fun merge(from: Int, to: Int, other: Int, first: () -> Unit) { v.invalidate(); if (!full()) { changed(null); return }; val q = g.find(to)!!; d.touch(); fun f(k: Kind) = { into(n) { first(); if (!g.merge(from, q, other, k)) c.pill("That doesn't work here") } }
                themedMenu(v, listOf(Mi("Parallel mixer: add the changes", onPick = f(Kind.PARALLEL)), Mi("Layer mixer: lay it on top", onPick = f(Kind.LAYER)), Mi("Use it instead") { into(n) { first(); g.connect(other, q, q.src.indexOf(from)); if (q.kind.many) g.cut(from, q) } }), "${g.title(other)} meets ${g.title(from)}") }
            override fun line(from: Int, to: Int, key: Boolean) { val q = g.find(to)!!
                themedMenu(v, if (key) listOfNotNull(if (q.kind == Kind.NODE) Mi("The opposite of the selection", q.keyInv) { into(n) { q.keyInv = !q.keyInv } } else null, Mi("Disconnect") { into(n) { if (q.kind == Kind.NODE) { q.keyFrom = 0; g.tidy() } else g.cut(from, q) } })
                    else listOf(Mi("Put a new node here") { if (full()) { val x = Node(); into(x) { g.insert(from, q, x) } } }, Mi("Disconnect") { into(n) { g.cut(from, q) } }), "${g.title(from)} → ${g.title(to)}") }
        }
        row(button("+ Serial") { d.addNode(Join.SERIAL) }, button("+ Parallel") { d.addNode(Join.PARALLEL) }, button("+ Layer") { d.addNode(Join.LAYER) }, button("+ Outside") { d.addNode(Join.OUTSIDE) }, button("+ Matte") { if (full()) d.addMatte() }, button("+ Key mixer") { if (full()) ch { val x = Node(kind = Kind.KEYS); x.id = g.free(); if (n.keyFrom > 0) { x.src.add(n.keyFrom); g.nodes.add(x); g.tidy(); g.connectKey(x.id, n, n.keyInv) } else { g.nodes.add(x); g.tidy(); g.connectKey(x.id, n) } } })
        row(button("Tidy up") { ch { g.nodes.forEach { it.x = Float.NaN } } }, button("Show all") { v.whole() }, button(if (tall) "Smaller" else "Larger") { tall = !tall; d.again() })
        if (g.out.src.isEmpty()) note("The output isn't connected, so you see the clip without the nodes. Drag a line to it."); val lost = g.nodes.count { it.kind == Kind.NODE && it.id !in g.before(g.out) }; if (lost > 0 && g.out.src.isNotEmpty()) note(if (lost == 1) "One node (dark) isn't connected to the output, so it does nothing." else "$lost nodes (dark) aren't connected to the output, so they do nothing.")
        head("Node " + g.title(n.id)); row(button(if (n.on) "On" else "Off", n.on) { ch { n.on = !n.on } }, button("Rename") { val e = themedEdit(c, n.name, "Name"); themedDialog(c, "Name of the node", content = e) { ch { n.name = e.text.toString().trim().take(16) } } }, button("Reset node") { ch { g.replace(d.index, Node(n.name)) }; d.undoReset("Node") }, button("More …") { d.nodeMenu(it, d.index) })
        if (n.keyFrom > 0) { note("Works where ${g.title(n.keyFrom)} has ${if (n.keyInv) "not " else ""}selected something."); row(button("Selected", !n.keyInv) { ch { n.keyInv = false } }, button("Not selected", n.keyInv) { ch { n.keyInv = true } }, button("Disconnect") { ch { n.keyFrom = 0; g.tidy() } }, showKey()) }
        slide(P.KEY_GAIN, "Strength") }
    /** False, with a message, when no more nodes fit. */
    private fun full(): Boolean = (d.clip.grade.nodes.size < MAX_NODES).also { if (!it) c.pill("$MAX_NODES nodes at most") }
    /** Menu of a mixer or matte. */
    private fun partMenu(v: View, n: Node) { val g = d.clip.grade; val open = d.node; fun ch(f: () -> Unit) { f(); d.touch(); d.done(); d.openNode(g.nodes.indexOf(open).coerceAtLeast(0)) }
        val l = when (n.kind) {
            Kind.PARALLEL -> listOf(Mi("Turn into a layer mixer") { ch { n.kind = Kind.LAYER; g.tidy() } })
            Kind.LAYER -> listOf(Mi("Blend mode", sub = Mix.values().map { m -> Mi(m.label, n.mix == m) { ch { n.mix = m } } }), Mi("Turn the order round") { ch { n.src.reverse(); g.tidy() } }, Mi("Turn into a parallel mixer") { ch { n.kind = Kind.PARALLEL; g.tidy() } })
            Kind.KEYS -> KeyMix.values().map { m -> Mi(m.label, n.keyMix == m) { ch { n.keyMix = m } } }
            else -> listOf(Mi("White is selected", n.keyInv) { ch { n.keyInv = true } }, Mi("Black is selected", !n.keyInv) { ch { n.keyInv = false } }, Mi("Rename") { val e = themedEdit(c, n.name, "Name"); themedDialog(c, "Name of the matte", content = e) { ch { n.name = e.text.toString().trim().take(16) } } })
        }
        themedMenu(v, l + Mi("Delete", divider = true) { ch { g.drop(n); shots.remove(n.id) } }, n.name.ifEmpty { n.kind.label }) }

    /** Panel for what a clip was recorded as. */
    private fun input() { val i = d.clip.input; fun ch(f: () -> Unit) { f(); d.touch(); d.done(); d.again() }
        head("Recorded as"); row(button(i.source.label + "  ▾") { v -> dropdown(v, Source.values().filter { (it == Source.RAW) == d.clip.raw }.map { it.label }, -1) { q -> val s = Source.values().filter { (it == Source.RAW) == d.clip.raw }[q]; ch { i.source = s; if (s != Source.SAMSUNG_LOG) i.lut = "" else i.lut = Luts.names(c).firstOrNull { x -> "samsung" in x.lowercase() && "709" in x } ?: "" }; if (s == Source.SAMSUNG_LOG && i.lut.isEmpty()) samsung() } })
        if (i.source == Source.SAMSUNG_LOG) { note(if (i.lut.isEmpty()) "Samsung's LUT is missing: the picture stays flat." else "Uses the LUT “${i.lut}”."); row(button("Get it from Samsung ↗") { web(SAMSUNG) }, button("+ Add LUT") { d.addLut() }, button("How to get it") { samsung() }, button("Choose LUT  ▾") { v -> val l = Luts.names(c); if (l.isEmpty()) d.addLut() else dropdown(v, l, l.indexOf(i.lut)) { ch { i.lut = l[it] } } }) }
        if (i.source.flat) { head("Transform"); row(button("Last", !i.first) { ch { i.first = false } }, button("First", i.first) { ch { i.first = true } }); note(if (i.first) "The clip becomes a normal picture before the first node." else "You grade the ${if (d.clip.raw) "photo as a log picture" else "log picture"}; it becomes normal after the last node."); if (i.lut.isEmpty() && i.source != Source.SAMSUNG_LOG) row(button(if (i.tone) "Tone curve: on" else "Tone curve: off", i.tone) { ch { i.tone = !i.tone } }) }
        head("Made for"); row(button(i.target.label + "  ▾") { v -> dropdown(v, Target.values().map { it.label }, i.target.ordinal) { ch { i.target = Target.values()[it] }; if (Target.values()[it].hdr) c.pill("The preview shows HDR as a flat picture. Judge it by the scopes, or on an HDR screen after the export", long = true) } })
        head("Light"); add(Slide(c, "Exposure", -4f, 4f, 0f, { i.exposure }, { "%+.2f".format(Locale.US, it) }) { i.exposure = it; d.touch() }.apply { onDone = { d.done() } }) }
    /** Explains where Samsung's LUT comes from. */
    private fun samsung() = themedDialog(c, "Samsung Log", "Samsung gives away the right LUT for free, but doesn't publish the formula in a way this app may use.\n\n1. Open Samsung's page with the button below.\n2. Download “Samsung Log to Rec709 3DLUT”.\n3. Come back and add the file here (.cube, or the .zip as it is).", button("Open developer.samsung.com ↗") { web(SAMSUNG) }, ok = "Add file") { d.addLut() }
    private val SAMSUNG = "https://developer.samsung.com/mobile/samsung-log-video.html"
    /** Opens a page in the browser. The app itself has no internet access. */
    private fun web(u: String) { runCatching { c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u))) }.onFailure { c.pill("No browser found. The address is $u", true) } }

    /** Panel for cropping and turning. */
    private fun crop() { val g = d.clip.geo; d.over.geo = g; d.over.mode = Overlay.Mode.CROP; fun ch(f: () -> Unit) { f(); d.over.invalidate(); d.touch(); d.done(); d.again() }
        row(*listOf("Free" to 0f, "Original" to -1f, "16:9" to 16 / 9f, "9:16" to 9 / 16f, "4:3" to 4 / 3f, "3:4" to .75f, "1:1" to 1f, "4:5" to .8f, "2.39:1" to 2.39f, "1.85:1" to 1.85f).map { (n, r) -> button(n, d.over.ratio == r) { ch { if (r < 0) { g.l = 0f; g.t = 0f; g.r = 1f; g.b = 1f; d.over.ratio = 0f } else { d.over.ratio = r; if (r > 0) { g.l = 0f; g.r = 1f; g.t = 0f; g.b = 1f; d.over.fit(); val h = g.b - g.t; g.t = (1 - h) / 2; g.b = g.t + h; val w = g.r - g.l; g.l = (1 - w) / 2; g.r = g.l + w } } } } }.toTypedArray())
        row(button("⟲ Left") { ch { g.turn = (g.turn + 270) % 360 } }, button("⟳ Right") { ch { g.turn = (g.turn + 90) % 360 } }, button("Mirror", g.mirror) { ch { g.mirror = !g.mirror } }, button("Reset") { ch { d.clip.geo = Geo(); d.over.ratio = 0f } })
        add(Slide(c, "Straighten", -20f, 20f, 0f, { g.angle }, { "%+.1f°".format(Locale.US, it) }) { g.angle = it; d.touch() }.apply { onDone = { d.done() } }, top = 6f) }

    /** Panel of versions and saved looks. */
    private fun stills() { val k = d.clip; head("Versions of this clip"); row(*(k.versions.indices.map { i -> button("${i + 1}", i == k.use) { k.use = i; d.touch(); d.done(); d.again() } } + button("+ New from this") { k.versions.add(k.use + 1, k.grade.copy()); k.use++; d.touch(); d.done(); d.again() } + button("Delete version") { if (k.versions.size > 1) themedDialog(c, "Delete version ${k.use + 1}?", "Its grade is lost, also for undo.", ok = "Delete", danger = true) { k.versions.removeAt(k.use); k.use = k.use.coerceAtMost(k.versions.size - 1); d.forget(); d.touch(); d.again() } else c.pill("This is the only version") }).toTypedArray())
        head("Saved looks"); row(button("Save this grade") { val e = themedEdit(c, "", "Name"); themedDialog(c, "Save the look", "All nodes, without tracked paths and keyframes.", e, "Save") { val g = k.grade.copy(); g.nodes.forEach { n -> n.keys.clear(); n.wins.forEach { it.track.clear() } }; Library.put(c, e.text.toString().trim().ifEmpty { "Look ${Library.stills(c).size + 1}" }.take(30), g); d.again() } }); val l = Library.stills(c); if (l.isEmpty()) note("Nothing saved yet.")
        tiles(l.map { s -> Tile(s.name, false, s.grade) }, { i, v -> val s = l[i]; themedMenu(v, listOf(Mi("Replace this grade") { k.grade = s.grade.copy(); d.touch(); d.done(); d.again() }, Mi("Add its nodes at the end") { if (k.grade.nodes.size + s.grade.nodes.size > MAX_NODES) c.pill("$MAX_NODES nodes at most") else k.grade.append(s.grade.copy()); d.touch(); d.done(); d.again() }, Mi("Delete look", divider = true) { themedDialog(c, "Delete “${s.name}”?", "Clips that use this look keep their colours.", ok = "Delete", danger = true) { Library.put(c, s.name, null); d.again() } })) })
        // One ready-made look at a time: another one takes its place, a second tap removes it.
        val at = k.grade.nodes.indexOfLast { n -> Looks.ALL.any { it.name == n.name } }
        /** The grade with look [q]. */
        fun with(g: Grade, q: Node): Grade { if (at >= 0) g.replace(at, q.copy()) else g.append(q.copy())
            return g }
        head("Ready-made: added as a new node"); tiles(Looks.ALL.map { q -> Tile(q.name, at >= 0 && k.grade.nodes[at].name == q.name, with(k.grade.copy(), q)) }, { i, _ -> val g = k.grade; val q = Looks.ALL[i]
            if (at >= 0 && g.nodes[at].name == q.name) { if (g.nodes.size > 1) g.drop(g.nodes[at]) else g.replace(at, Node()) } else if (at >= 0 || full()) with(g, q)
            d.touch(); d.done(); d.again() }) }
}
