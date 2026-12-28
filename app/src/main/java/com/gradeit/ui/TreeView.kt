package com.gradeit

import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * The node tree, laid out like the node editor of DaVinci Resolve: clip on the left, output on the right, a small picture in every node. Green = pictures,
 * blue = selections ("keys"); a triangle takes something in, a square gives it out. Everything is done by dragging: from a square or triangle for a new
 * line, a line itself to lead it elsewhere or, dropped on an empty place, to cut it, and a node to move it or to drop it into a line.
 */
class TreeView(ctx: Context) : View(ctx) {
    /** What the tree asks its owner to do. */
    interface Host {
        fun select(id: Int); fun menu(id: Int)
        /** A line was tapped. */ fun line(from: Int, to: Int, key: Boolean)
        /** The connections were changed; [say] = something worth a message. */ fun changed(say: String?)
        /** A line was dropped onto another line: a mixer can go there. */ /** [first] = to be done before, if it is done. */ fun merge(from: Int, to: Int, other: Int, first: () -> Unit)
        fun message(s: String)
        /** Other nodes were picked. */ fun picked()
    }
    var host: Host? = null
    /** What a finger does: everything, only move nodes, or draw a frame that picks nodes. */
    enum class Hand(val label: String, val hint: String) { LINES("Connect", "Drag from a square to a triangle. Drag a line away to disconnect."), GRAB("Grab", "Drag nodes to move them. Tap to pick one or more."), BOX("Select", "Draw a frame around nodes, or tap them.") }
    var hand = Hand.LINES
    /** Numbers of the nodes picked together. */
    val picked = LinkedHashSet<Int>(); private var frame: RectF? = null
    /** Which part of the tree is seen, to keep it when the panel is built again. */
    var camera: FloatArray? get() = if (placed) floatArrayOf(zoom, ox, oy, width.toFloat(), height.toFloat()) else null; set(v) { want = v }
    private var want: FloatArray? = null
    /** Small pictures: what each node gives out. */
    var shots: Map<Int, Bitmap> = emptyMap(); set(v) { field = v; invalidate() }
    private var g = Grade(); private var sel = 0; private val at = LinkedHashMap<Int, RectF>()
    private var zoom = 1f; private var ox = 0f; private var oy = 0f; private var placed = false; private var full = RectF()
    private val bw = dp(94f); private val bh = dp(72f); private val gap = dp(46f); private val row = dp(104f); private val mw = dp(40f); private val ew = dp(15f); private val eh = dp(26f)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC9C9CB.toInt() }; private val path = Path()

    /** Shows a grade; [selected] = number of the open node. */
    fun show(grade: Grade, selected: Int) { g = grade; sel = selected; arrange(); invalidate() }

    /** Size of a node: mixers grow with their connections. */
    private fun size(n: Node): Pair<Float, Float> = if (n === g.out) ew to eh else if (n.kind.many) mw to max(bh * .8f, dp(17f) * (n.src.size + 1) + dp(8f)) else if (n.kind == Kind.MATTE) bw * .8f to bh else bw to bh
    /** Gives every node without a place of its own one: how far right depends on how many nodes come before it, how far down on where its pictures come from. */
    private fun arrange() {
        val col = HashMap<Int, Int>(); col[0] = 0; for (n in g.nodes) col[n.id] = 1 + ((n.src + n.keyFrom).maxOfOrNull { col[it] ?: 0 } ?: 0); val last = (g.nodes.maxOfOrNull { col[it.id]!! } ?: 0) + 1
        for (n in g.nodes) if (n.kind == Kind.MATTE) g.nodes.filter { it.keyFrom == n.id || n.id in it.src }.minOfOrNull { col[it.id]!! }?.let { col[n.id] = max(1, it - 1) }
        val y = HashMap<Int, Float>(); y[0] = 0f; at.clear(); at[0] = RectF(0f, -eh / 2, ew, eh / 2)
        for (c in 1..last) { val l = if (c == last) listOf(g.out) else g.nodes.filter { col[it.id] == c }; if (l.isEmpty()) continue
            fun wish(n: Node) = n.src.mapNotNull { y[it] }.let { q -> if (q.isEmpty()) row else q.average().toFloat() }
            val s = l.sortedBy { wish(it) + if (it.kind == Kind.MATTE) row * 3 else 0f }; var low = -1e9f; val put = s.map { n -> max(wish(n), low + row).also { low = it } }; val shift = if (c == last) 0f else s.indices.map { wish(s[it]) - put[it] }.average().toFloat()
            s.forEachIndexed { i, n -> val v = put[i] + shift; y[n.id] = v; val (w, h) = size(n); val x = ew + gap + (c - 1) * (bw + gap) + if (n.kind.many) (bw - mw) / 2 else 0f; at[n.id] = RectF(x, v - h / 2, x + w, v + h / 2) } }
        // Places chosen by hand; the output keeps to the right of everything.
        for (n in g.nodes) if (!n.x.isNaN()) at[n.id]!!.offsetTo(dp(n.x), dp(n.y))
        // A new node among nodes placed by hand: right of what it gets its picture from, then down until it covers nothing.
        val fixed = g.nodes.filter { !it.x.isNaN() }.map { it.id }.toMutableSet(); if (fixed.isNotEmpty()) for (n in g.nodes) if (n.x.isNaN()) { val q = at[n.id]!!; val s = n.src.mapNotNull { at[it] }; if (s.isNotEmpty()) q.offsetTo(s.maxOf { it.right } + gap, s.map { it.centerY() }.average().toFloat() - q.height() / 2)
            else g.nodes.firstOrNull { it.keyFrom == n.id }?.let { at[it.id] }?.let { u -> q.offsetTo(u.left - gap - q.width(), u.top + dp(10f)) }          // a matte: left of the node it is for
            var k = 0; while (k++ < 60 && fixed.any { f -> val o = RectF(at[f]!!); o.inset(-dp(8f), -dp(20f)); RectF.intersects(o, q) }) q.offset(0f, dp(16f)); fixed.add(n.id) }
        val r = g.nodes.maxOf { at[it.id]!!.right }; val o = at[OUT]!!; if (g.nodes.any { !it.x.isNaN() }) o.offsetTo(max(r + gap, o.left), o.top)
        val a = RectF(at[0]!!); at.values.forEach { a.union(it) }; a.top -= dp(18f); full = a
    }
    /** Remembers where every node is now, so that moving one doesn't rearrange the others. */
    private fun pin() { val d = dp(1f); for (n in g.nodes) { val r = at[n.id] ?: continue; n.x = r.left / d; n.y = r.top / d } }
    /** Shows the whole tree, but never too small to read. */
    private fun fit() { if (width == 0) return; placed = true; zoom = min((width - dp(28f)) / full.width(), (height - dp(22f)) / full.height()).coerceIn(.42f, 1.15f); ox = if (full.width() * zoom < width - dp(20f)) (width - full.width() * zoom) / 2 - full.left * zoom else { val q = at[sel] ?: full; val lo = width - dp(14f) - full.right * zoom; val hi = dp(14f) - full.left * zoom; (width / 2 - q.centerX() * zoom).coerceIn(min(lo, hi), max(lo, hi)) }; oy = height / 2f - full.centerY() * zoom }
    /** Shows everything again. */
    fun whole() { fit(); invalidate() }
    override fun onSizeChanged(w: Int, h: Int, a: Int, b: Int) { placed = false }

    // ---- places where lines begin and end

    /** One triangle or square: of which node, taking in or giving out, picture or key, and which place in a mixer. */
    private class Port(val id: Int, val into: Boolean, val key: Boolean, val slot: Int, val x: Float, val y: Float)
    /** All of them. A mixer always has a free one more than it uses. */
    private fun ports(): List<Port> { val l = ArrayList<Port>(); val e = dp(6f)
        for ((id, r) in at) { val n = g.find(id); if (id == 0) { l.add(Port(0, false, false, 0, r.centerX(), r.centerY())); continue }; if (id == OUT) { l.add(Port(OUT, true, false, 0, r.centerX(), r.centerY())); continue }; n!!
            if (n.kind.many) { val k = n.kind == Kind.KEYS; for (i in 0..n.src.size) l.add(Port(id, true, k, i, r.left - e, r.top + dp(13f) + i * dp(17f))); l.add(Port(id, false, k, 0, r.right + e, r.centerY())) }
            else { val pic = r.top + bh * .29f; val key = r.top + bh * .72f; if (n.kind == Kind.NODE) { l.add(Port(id, true, false, 0, r.left - e, pic)); l.add(Port(id, true, true, 0, r.left - e, key)); l.add(Port(id, false, false, 0, r.right + e, pic)) }; l.add(Port(id, false, true, 0, r.right + e, key)) } }
        return l }
    /** One line. */
    private class Line(val from: Int, val to: Int, val key: Boolean, val a: Port, val b: Port)
    /** All lines. */
    private fun lines(ps: List<Port> = ports()): List<Line> { val l = ArrayList<Line>(); fun add(f: Int, n: Node, key: Boolean, slot: Int) { val a = ps.firstOrNull { it.id == f && !it.into && it.key == key } ?: return; val b = ps.firstOrNull { it.id == n.id && it.into && it.key == key && it.slot == slot } ?: return; l.add(Line(f, n.id, key, a, b)) }
        for (n in g.nodes + g.out) { n.src.forEachIndexed { i, f -> add(f, n, n.kind == Kind.KEYS, i) }; if (n.keyFrom > 0) add(n.keyFrom, n, true, 0) }
        return l }

    // ---- drawing

    private val green = 0xFF9ACD32.toInt(); private val blue = 0xFF42A5E8.toInt()
    /** A triangle or square. */
    private fun mark(c: Canvas, q: Port, big: Boolean, used: Boolean) { p.style = Paint.Style.FILL; p.color = if (q.key) blue else green; if (!used && q.slot > 0) p.alpha = 90; val s = dp(if (big) 6.5f else 4.2f)
        if (q.id == 0 || q.id == OUT) c.drawCircle(q.x, q.y, s, p) else if (q.into) { path.rewind(); path.moveTo(q.x - s, q.y - s); path.lineTo(q.x + s, q.y); path.lineTo(q.x - s, q.y + s); path.close(); c.drawPath(path, p) } else c.drawRect(q.x - s * .85f, q.y - s * .85f, q.x + s * .85f, q.y + s * .85f, p) }
    /** A name, shortened to fit. */
    private fun fitted(s: String, w: Float): String = if (t.measureText(s) <= w) s else s.take(max(2, t.breakText(s, true, w - dp(7f), null))) + "…"

    override fun onDraw(c: Canvas) {
        if (!placed) { val w = want; want = null; if (w != null && w[3] == width.toFloat() && w[4] == height.toFloat()) { zoom = w[0]; ox = w[1]; oy = w[2]; placed = true } else fit() }; c.drawColor(0xFF26272B.toInt())
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0xFF1F2024.toInt(); val cell = dp(62f) * zoom; var gx = ((ox % cell) + cell) % cell; while (gx < width) { c.drawLine(gx, 0f, gx, height.toFloat(), p); gx += cell }; var gy = ((oy % cell) + cell) % cell; while (gy < height) { c.drawLine(0f, gy, width.toFloat(), gy, p); gy += cell }
        c.save(); c.translate(ox, oy); c.scale(zoom, zoom); val live = g.before(g.out); val ps = ports(); val ls = lines(ps)
        p.strokeWidth = dp(1.7f); for (l in ls) { val h = held; if (h?.old?.let { it.from == l.from && it.to == l.to && it.key == l.key } == true) continue; val hot = moving && over?.let { it.from == l.from && it.to == l.to } == true || h != null && merge?.let { it.from == l.from && it.to == l.to } == true; p.style = Paint.Style.STROKE; p.strokeWidth = dp(if (hot) 3.4f else 1.7f); p.color = if (hot) Theme.accent else if (h == null && line?.let { it.from == l.from && it.to == l.to && it.key == l.key } == true) Color.WHITE else if (l.key) blue else if (l.to in live) 0xFF8D8E92.toInt() else 0xFF55565A.toInt(); c.drawLine(l.a.x, l.a.y, l.b.x, l.b.y, p) }
        for ((id, r) in at) node(c, id, r, id == 0 || id in live)
        val fit = held?.let { h -> ps.filter { ok(h, it) } } ?: emptyList(); for (q in ps) mark(c, q, q in fit, ls.any { it.a === q || it.b === q })
        held?.let { h -> p.style = Paint.Style.STROKE; p.strokeWidth = dp(2.2f); p.color = if (h.fixed.key) blue else green; c.drawLine(h.fixed.x, h.fixed.y, fx, fy, p); aim?.let { q -> p.color = Color.WHITE; c.drawCircle(q.x, q.y, dp(10f), p) } }
        for (id in picked) at[id]?.let { r -> p.style = Paint.Style.STROKE; p.strokeWidth = dp(2f); p.color = Color.WHITE; val o = dp(3f); c.drawRoundRect(r.left - o, r.top - o, r.right + o, r.bottom + o, o * 2, o * 2, p) }
        // What the finger is on lights up at once, before anything is moved.
        port?.let { q -> p.style = Paint.Style.FILL; p.color = Color.WHITE; p.alpha = 60; c.drawCircle(q.x, q.y, dp(15f), p); p.alpha = 255; p.style = Paint.Style.STROKE; p.strokeWidth = dp(2f); c.drawCircle(q.x, q.y, dp(9f), p) }
        if (port == null && down > 0) at[down]?.let { r -> p.style = Paint.Style.FILL; p.color = 0x24FFFFFF; c.drawRoundRect(r, dp(4f), dp(4f), p) }
        frame?.let { f -> p.style = Paint.Style.FILL; p.color = 0x28FFFFFF; c.drawRect(f, p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.3f) / zoom; p.color = Color.WHITE; c.drawRect(f, p) }
        c.restore()
        if (held?.old != null && aim == null && merge == null) { t.textAlign = Paint.Align.CENTER; t.textSize = dp(12f); t.color = Color.WHITE; c.drawText("Let go here to disconnect", width / 2f, height - dp(10f), t); t.color = 0xFFC9C9CB.toInt() }
    }
    /** Draws one node. */
    private fun node(c: Canvas, id: Int, r: RectF, live: Boolean) {
        val n = g.find(id); val dim = !live || n != null && !n.on; val q = dp(4f); p.style = Paint.Style.FILL; p.color = 0x50000000; c.drawRoundRect(r.left, r.top + dp(2f), r.right + dp(1f), r.bottom + dp(3f), q, q, p); p.color = 0xFF343538.toInt(); c.drawRoundRect(r, q, q, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1f); p.color = 0xFF1B1B1D.toInt(); c.drawRoundRect(r, q, q, p); if (n == null || id == OUT) return
        t.textAlign = Paint.Align.LEFT; t.alpha = if (dim) 120 else 255; t.textSize = dp(10.5f); val name = if (n.kind == Kind.NODE || n.kind == Kind.MATTE && n.name.isNotEmpty()) n.name else if (n.kind.many) n.kind.label.substringBefore(' ') else "Matte"; val room = if (n.kind.many) bw else r.width(); c.drawText(fitted(name, room), r.left + dp(4f), r.top - dp(6f), t)
        if (n.kind.many) { icon(c, n, r); return }
        val m = dp(5f); val box = RectF(r.left + m, r.top + m, r.right - m, r.top + bh * .62f); p.style = Paint.Style.FILL; p.color = Color.BLACK; c.drawRect(box, p)
        val b = shots[id]; if (b != null) { val k = min(box.width() / b.width, box.height() / b.height); val w = b.width * k; val h = b.height * k; p.color = Color.WHITE; p.alpha = if (dim) 90 else 255; c.drawBitmap(b, null, RectF(box.centerX() - w / 2, box.centerY() - h / 2, box.centerX() + w / 2, box.centerY() + h / 2), p); p.alpha = 255 }
        p.color = if (n.selects || n.keyFrom > 0 || n.kind == Kind.MATTE) blue else 0xFF6F87A0.toInt(); c.drawRect(box.left, box.bottom + dp(3f), box.right, box.bottom + dp(4.6f), p)
        val y = r.bottom - dp(6f); t.textSize = dp(10.5f); if (n.kind == Kind.NODE) c.drawText("%02d".format(g.no(n)), box.left + dp(2f), y, t); var x = box.left + dp(21f)
        // What the node does: bars = colours, ring = mask, drop = qualifier, dot in a ring = tracked.
        if (n.kind == Kind.NODE) { p.color = t.color; p.alpha = t.alpha; if (!n.idle) { for ((i, h) in listOf(.55f, .8f, 1f).withIndex()) c.drawRect(x + i * dp(3.2f), y - dp(8f) * h, x + i * dp(3.2f) + dp(2.3f), y, p); x += dp(14f) }
            if (n.wins.isNotEmpty()) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.4f); c.drawCircle(x + dp(4f), y - dp(4f), dp(3.6f), p); p.style = Paint.Style.FILL; if (n.wins.any { it.track.isNotEmpty() }) c.drawCircle(x + dp(4f), y - dp(4f), dp(1.5f), p); x += dp(13f) }
            if (n[P.Q_ON] > .5f) { path.rewind(); path.moveTo(x + dp(4f), y - dp(9f)); path.quadTo(x + dp(10f), y, x + dp(4f), y); path.quadTo(x - dp(2f), y, x + dp(4f), y - dp(9f)); c.drawPath(path, p); x += dp(12f) }; if (!n.on) c.drawText("off", x, y, t) } else if (!n.keyInv) c.drawText("inverted", box.left + dp(2f), y, t)
        if (id == sel) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.8f); p.color = 0xFFC9473F.toInt(); c.drawRoundRect(r, q, q, p) }
    }
    /** Sign of a mixer: two lines side by side (parallel), sheets (layers), two rings (keys). */
    private fun icon(c: Canvas, n: Node, r: RectF) { val x = r.centerX(); val y = r.centerY(); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.7f); p.color = 0xFFC9C9CB.toInt(); val s = dp(7f)
        when (n.kind) { Kind.PARALLEL -> { c.drawLine(x - s, y - dp(3.5f), x + s, y - dp(3.5f), p); c.drawLine(x - s, y + dp(3.5f), x + s, y + dp(3.5f), p) }; Kind.LAYER -> for (i in 0..2) { val d = (i - 1) * dp(4.5f); path.rewind(); path.moveTo(x - s, y + d); path.lineTo(x, y + d - dp(4f)); path.lineTo(x + s, y + d); path.lineTo(x, y + d + dp(4f)); path.close(); c.drawPath(path, p) }; else -> { c.drawCircle(x - dp(3f), y, dp(5.5f), p); c.drawCircle(x + dp(3f), y, dp(5.5f), p) } } }

    // ---- fingers

    /** A line in the hand: its fixed end, and the connection it was before (null = a new one). */
    private class Held(val fixed: Port, val old: Line?)
    private var held: Held? = null; private var aim: Port? = null; private var merge: Line? = null
    private var moving = false; private var over: Line? = null; private var fx = 0f; private var fy = 0f; private var x0 = 0f; private var y0 = 0f; private var lx = 0f; private var ly = 0f; private var moved = false; private var done = false; private var down = NONE; private var port: Port? = null; private var line: Line? = null
    private val pinch = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() { override fun onScale(d: ScaleGestureDetector): Boolean { val z = (zoom * d.scaleFactor).coerceIn(.3f, 2.4f); ox = d.focusX - (d.focusX - ox) * z / zoom; oy = d.focusY - (d.focusY - oy) * z / zoom; zoom = z; invalidate(); return true } })
    private val long = Runnable { if (!moved && down > 0) { done = true; buzz(HapticFeedbackConstants.LONG_PRESS); host?.menu(down) } }
    /** Whether the line in the hand may end at [q]. */
    private fun ok(h: Held, q: Port): Boolean { val f = h.fixed; if (q.into == f.into || q.key != f.key || q.id == f.id) return false; val from = if (f.into) q.id else f.id; val to = g.find(if (f.into) f.id else q.id) ?: return false; if (h.old != null && h.old.from == from && h.old.to == to.id && (!to.kind.many || h.old.b.slot == q.slot)) return true
        // The old line counts as cut already, or it could seem to go round in a circle.
        return g.can(from, to, f.key) }
    /** The nearest line to a point. */
    private fun near(x: Float, y: Float, reach: Float): Line? = lines().map { l -> val dx = l.b.x - l.a.x; val dy = l.b.y - l.a.y; val k = (((x - l.a.x) * dx + (y - l.a.y) * dy) / max(1f, dx * dx + dy * dy)).coerceIn(0f, 1f); l to hypot(l.a.x + dx * k - x, l.a.y + dy * k - y) }.minByOrNull { it.second }?.takeIf { it.second < reach / zoom }?.first

    override fun onTouchEvent(e: MotionEvent): Boolean {
        pinch.onTouchEvent(e); val x = (e.x - ox) / zoom; val y = (e.y - oy) / zoom
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); x0 = e.x; y0 = e.y; lx = e.x; ly = e.y; moved = false; done = false; held = null; moving = false; over = null; aim = null; merge = null; fx = x; fy = y
                val ps = ports(); down = at.entries.lastOrNull { it.value.contains(x, y) }?.key ?: NONE; val d = if (hand != Hand.LINES) null else ps.minByOrNull { hypot(it.x - x, it.y - y) }; val reach = (if (down > 0) dp(13f) else dp(24f)) / zoom.coerceAtMost(1.3f)
                port = d?.takeIf { hypot(it.x - x, it.y - y) < reach }; line = if (hand == Hand.LINES && port == null && down <= 0) near(x, y, dp(18f)) else null; postDelayed(long, 430); if (port != null) buzz(HapticFeedbackConstants.KEYBOARD_TAP); invalidate() }
            MotionEvent.ACTION_POINTER_DOWN -> { held = null; port = null; line = null; if (moving) { moving = false; over = null; host?.changed(null) }; frame = null; done = true; removeCallbacks(long); invalidate() }
            MotionEvent.ACTION_MOVE -> { if (e.pointerCount > 1 || done) return true
                if (!moved && hypot(e.x - x0, e.y - y0) > dp(7f)) { moved = true; removeCallbacks(long); val q = port; val l = line
                    if (q != null) { val old = if (q.into) lines().firstOrNull { it.b.id == q.id && it.b.key == q.key && it.b.slot == q.slot } else null; held = if (old != null) Held(old.a, old) else Held(q, null) }
                    else if (l != null) held = if (hypot(l.a.x - x, l.a.y - y) < hypot(l.b.x - x, l.b.y - y)) Held(l.b, l) else Held(l.a, l)          // the nearer end comes off
                    else if (down > 0) { pin(); moving = true } else if (hand == Hand.BOX) frame = RectF(); lx = e.x; ly = e.y; if (held != null) buzz(HapticFeedbackConstants.CLOCK_TICK) }
                if (moved) { fx = x; fy = y; val h = held
                    if (h != null) { val ps = ports().filter { ok(h, it) }; val was = aim; aim = ps.minByOrNull { hypot(it.x - x, it.y - y) }?.takeIf { hypot(it.x - x, it.y - y) < dp(26f) / zoom.coerceAtMost(1.3f) } ?: at.entries.firstOrNull { it.value.contains(x, y) }?.let { b -> ps.lastOrNull { it.id == b.key } }; if (aim != null && was?.id != aim?.id) buzz(HapticFeedbackConstants.CLOCK_TICK)
                        merge = if (aim == null && !h.fixed.into && !h.fixed.key) near(x, y, dp(14f))?.takeIf { l -> !l.key && l.from != h.fixed.id && !(h.old != null && l.from == h.old.from && l.to == h.old.to) && g.find(l.to)?.let { g.can(h.fixed.id, it) } == true } else null }
                    else if (moving) { val n = g.find(down)!!; val all = if (down in picked) picked.mapNotNull { g.find(it) } else listOf(n); for (q in all) { q.x += (e.x - lx) / zoom / dp(1f); q.y += (e.y - ly) / zoom / dp(1f) }; arrange(); over = if (hand == Hand.LINES && all.size == 1 && n.kind == Kind.NODE) at[down]?.let { r -> near(r.centerX(), r.centerY(), dp(22f)) }?.takeIf { l -> !l.key && l.from != down && l.to != down && fits(n, l) } else null }
                    else if (frame != null) { val sx = (x0 - ox) / zoom; val sy = (y0 - oy) / zoom; val f = RectF(min(sx, x), min(sy, y), max(sx, x), max(sy, y)); frame = f; picked.clear(); for ((id, q) in at) if (id > 0 && RectF.intersects(f, q)) picked.add(id) }
                    else { ox += e.x - lx; oy += e.y - ly }
                    lx = e.x; ly = e.y; edge(e.x, e.y); invalidate() } }
            MotionEvent.ACTION_UP -> { removeCallbacks(long); if (!done) { if (held != null) drop() else if (frame != null) { frame = null; host?.picked() } else if (moving) { val l = over; moving = false; over = null; if (l != null) { g.insert(l.from, g.find(l.to)!!, g.find(down)!!); host?.changed("Put into the line") } else host?.changed(null) }
                else if (!moved && hand != Hand.LINES) { if (down > 0) { if (!picked.remove(down)) picked.add(down) } else picked.clear(); host?.picked() }
                else if (!moved) { val l = line; if (down > 0) { if (g.find(down)?.kind == Kind.NODE && down != sel) host?.select(down) else host?.menu(down) } else if (l != null) host?.line(l.from, l.to, l.key) } }; rest() }
            MotionEvent.ACTION_CANCEL -> { removeCallbacks(long); frame = null; rest() }
        }
        return true
    }
    /** Nothing is held any more. */
    private fun rest() { held = null; aim = null; merge = null; moving = false; over = null; port = null; line = null; down = NONE; invalidate() }
    /** While something is carried to the border, the tree slides along. */
    private fun edge(x: Float, y: Float) { if (held == null && !moving) return; val m = dp(22f); val s = dp(5f); if (x < m) ox += s else if (x > width - m) ox -= s; if (y < m) oy += s else if (y > height - m) oy -= s }
    /** Whether a node can go into a line without a circle, once it is taken out of its old place. */
    private fun fits(n: Node, l: Line): Boolean { val c = g.copy(); val m = c.find(n.id)!!; val to = c.find(l.to)!!; c.insert(l.from, to, m); return m.src == listOf(l.from) && m.id in to.src }
    /** The line was let go: connect it, lead it elsewhere, or cut it. */
    private fun drop() { val h = held ?: return; pin(); val q = aim; val old = h.old; val m = merge
        if (q == null && m != null) { val other = h.fixed.id; host?.merge(m.from, m.to, other) { if (old != null) cut(old) }; return }
        if (q == null) { if (old != null) { cut(old); host?.changed(if (old.to == OUT) "The output isn't connected: you see the clip without the nodes" else "Disconnected") } else if (hypot(fx - h.fixed.x, fy - h.fixed.y) > dp(40f)) host?.message("Drop it on a ${if (h.fixed.into) "square" else "triangle"} of the same colour"); return }
        val f = h.fixed; val from = if (f.into) q.id else f.id; val to = if (f.into) f else q; val n = g.find(to.id)!!; if (old != null && old.from == from && old.to == to.id && old.b.slot == to.slot) return; val inv = g.find(old?.to ?: NONE)?.keyInv ?: false
        if (old != null && (old.to != to.id || old.from != from)) cut(old); val slot = if (old != null && f.into) old.b.slot else to.slot; if (f.key && n.kind == Kind.NODE) g.connectKey(from, n, old != null && inv) else g.connect(from, n, slot); host?.changed(null) }
    /** Takes a line away. */
    private fun cut(l: Line) { val n = g.find(l.to) ?: return; if (l.key && n.kind == Kind.NODE) { n.keyFrom = 0; g.tidy() } else g.cut(l.from, n) }
    private companion object { const val NONE = -9 }
}

/** Line pictures for the groups of tools: a colour wheel, a mask, sparks, a small tree, two pictures, a crop frame. */
class GroupIcon(ctx: Context, private val g: Group, col: Int) : android.graphics.drawable.Drawable() {
    private val s = ctx.dp(22f); private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = ctx.dp(1.6f); color = col; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    override fun getIntrinsicWidth() = s.toInt()
    override fun getIntrinsicHeight() = s.toInt()
    override fun draw(c: Canvas) { c.save(); c.translate(bounds.exactCenterX() - s / 2, bounds.exactCenterY() - s / 2)
        fun f(x: Float) = s * x
        fun dot(x: Float, y: Float, r: Float) { p.style = Paint.Style.FILL; c.drawCircle(f(x), f(y), f(r), p); p.style = Paint.Style.STROKE }
        when (g) {
            Group.COLOUR -> { c.drawCircle(f(.5f), f(.5f), f(.38f), p); dot(.62f, .38f, .1f) }
            Group.SELECT -> { p.pathEffect = DashPathEffect(floatArrayOf(f(.13f), f(.12f)), 0f); c.drawCircle(f(.5f), f(.5f), f(.38f), p); p.pathEffect = null; dot(.5f, .5f, .17f) }
            Group.EFFECTS -> for ((x, y, r) in listOf(Triple(.42f, .56f, .32f), Triple(.8f, .24f, .15f))) { val q = Path(); q.moveTo(f(x), f(y - r)); q.quadTo(f(x), f(y), f(x + r), f(y)); q.quadTo(f(x), f(y), f(x), f(y + r)); q.quadTo(f(x), f(y), f(x - r), f(y)); q.quadTo(f(x), f(y), f(x), f(y - r)); c.drawPath(q, p) }
            Group.NODES -> { for (y in listOf(.24f, .76f)) c.drawLine(f(.2f), f(.5f), f(.8f), f(y), p); dot(.18f, .5f, .13f); dot(.82f, .24f, .13f); dot(.82f, .76f, .13f) }
            Group.LOOKS -> { c.drawRoundRect(f(.1f), f(.32f), f(.72f), f(.9f), f(.08f), f(.08f), p); val q = Path(); q.moveTo(f(.3f), f(.12f)); q.lineTo(f(.82f), f(.12f)); q.quadTo(f(.92f), f(.12f), f(.92f), f(.22f)); q.lineTo(f(.92f), f(.68f)); c.drawPath(q, p); dot(.41f, .61f, .11f) }
            Group.CLIP -> { c.drawLine(f(.28f), f(.1f), f(.28f), f(.72f), p); c.drawLine(f(.28f), f(.72f), f(.9f), f(.72f), p); c.drawLine(f(.1f), f(.28f), f(.72f), f(.28f), p); c.drawLine(f(.72f), f(.28f), f(.72f), f(.9f), p) }
        }; c.restore() }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** A question mark in a circle: tap for an explanation. */
class RoundHelp(ctx: Context) : android.graphics.drawable.Drawable() {
    private val s = ctx.dp(17f); private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ctx.dp(1.2f); color = Theme.accent }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Theme.accent; textSize = ctx.dp(11f); textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    override fun getIntrinsicWidth() = s.toInt()
    override fun getIntrinsicHeight() = s.toInt()
    override fun draw(c: Canvas) { val x = bounds.exactCenterX(); val y = bounds.exactCenterY(); c.drawCircle(x, y, s / 2 - ring.strokeWidth, ring); c.drawText("?", x, y - (t.ascent() + t.descent()) / 2, t) }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
