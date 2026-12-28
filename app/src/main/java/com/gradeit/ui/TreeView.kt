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
 * The node tree: the clip on the left, the output on the right, and every connection between them. Drag from a dot to another node to connect them, tap a
 * line or a mixing sign for its menu. The nodes arrange themselves, so there is nothing to tidy up.
 */
class TreeView(ctx: Context) : View(ctx) {
    var onSelect: ((Int) -> Unit)? = null; var onHold: ((Int) -> Unit)? = null
    /** A line was drawn from one node to another. */
    var onConnect: ((Int, Int) -> Unit)? = null; var onWire: ((Int, Int) -> Unit)? = null; var onMix: ((Int) -> Unit)? = null
    private var g = Grade(); private var sel = 0; private val at = LinkedHashMap<Int, RectF>()
    private var zoom = 1f; private var ox = 0f; private var oy = 0f; private var placed = false; private var full = RectF()
    private val bw = dp(82f); private val bh = dp(38f); private val gap = dp(40f); private val row = dp(54f)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Color.WHITE }; private val path = Path()

    /** Shows a grade; [selected] = number of the open node. */
    fun show(grade: Grade, selected: Int) { g = grade; sel = selected; arrange(); invalidate() }

    /** Gives every node its place: how far right depends on how many nodes come before it, how far down on where its pictures come from. */
    private fun arrange() {
        val col = HashMap<Int, Int>(); col[0] = 0; for (n in g.nodes) col[n.id] = 1 + ((n.src + n.keyFrom).maxOfOrNull { col[it] ?: 0 } ?: 0); val last = (g.nodes.maxOfOrNull { col[it.id]!! } ?: 0) + 1
        val y = HashMap<Int, Float>(); y[0] = 0f; at.clear(); at[0] = RectF(0f, -bh / 2, bw * .7f, bh / 2)
        for (c in 1..last) { val l = if (c == last) listOf(g.out) else g.nodes.filter { col[it.id] == c }; if (l.isEmpty()) continue
            fun wish(n: Node) = n.src.mapNotNull { y[it] }.let { q -> if (q.isEmpty()) row else q.average().toFloat() }
            val s = l.sortedBy { wish(it) }; var low = -1e9f; val put = s.map { n -> max(wish(n), low + row).also { low = it } }; val shift = s.indices.map { wish(s[it]) - put[it] }.average().toFloat()
            s.forEachIndexed { i, n -> val v = put[i] + shift; y[n.id] = v; val x = bw * .7f + gap + (c - 1) * (bw + gap); at[n.id] = RectF(x, v - bh / 2, x + if (n === g.out) bw * .7f else bw, v + bh / 2) } }
        val o = RectF(at[0]!!); at.values.forEach { o.union(it) }; if (o != full) placed = false; full = o
    }
    /** Shows the whole tree, but never too small to read. */
    private fun fit() { if (width == 0) return; placed = true; zoom = min((width - dp(28f)) / full.width(), (height - dp(20f)) / full.height()).coerceIn(.5f, 1.15f); ox = if (full.width() * zoom < width - dp(20f)) (width - full.width() * zoom) / 2 else { val q = at[sel] ?: full; (width / 2 - q.centerX() * zoom).coerceIn(width - dp(14f) - full.right * zoom, dp(14f)) }; oy = height / 2f - full.centerY() * zoom }
    override fun onSizeChanged(w: Int, h: Int, a: Int, b: Int) { placed = false }

    /** Draws a line that leaves to the right and arrives from the left. */
    private fun wire(c: Canvas, x: Float, y: Float, x2: Float, y2: Float) { val k = max(dp(18f), abs(x2 - x) * .5f); path.rewind(); path.moveTo(x, y); path.cubicTo(x + k, y, x2 - k, y2, x2, y2); c.drawPath(path, p) }
    /** Where the line from node [a] ends at node [n]: several lines arrive at different heights. */
    private fun inlet(n: Node, i: Int, of: Int): PointF { val r = at[n.id]!!; return PointF(r.left, r.centerY() + (i - (of - 1) / 2f) * min(dp(12f), bh * .8f / of)) }
    /** The connections of a node that can be drawn. */
    private fun lines(n: Node) = n.src.filter { it in at }

    override fun onDraw(c: Canvas) {
        if (!placed) fit(); c.drawColor(0xFF090909.toInt()); c.save(); c.translate(ox, oy); c.scale(zoom, zoom); val live = g.before(g.out)
        for (n in g.nodes + g.out) { val l = lines(n)
            l.forEachIndexed { i, s -> val a = at[s]!!; val e = inlet(n, i, l.size); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.8f); p.color = if (n.id == sel || s == sel) Theme.accent else if (n.id in live) 0xFFB0B0B0.toInt() else 0xFF555555.toInt(); wire(c, a.right, a.centerY(), e.x, e.y) }
            // The selection that is taken over from another node: a dashed line from below.
            at[n.keyFrom]?.takeIf { n.keyFrom > 0 }?.let { a -> val b = at[n.id]!!; p.color = 0xFF64B5F6.toInt(); p.pathEffect = DashPathEffect(floatArrayOf(dp(4f), dp(3f)), 0f); path.rewind(); path.moveTo(a.centerX(), a.bottom); path.cubicTo(a.centerX(), a.bottom + dp(20f), b.centerX(), b.bottom + dp(20f), b.centerX(), b.bottom); c.drawPath(path, p); p.pathEffect = null } }
        for ((id, r) in at) { val n = g.find(id); val end = id <= 0; p.style = Paint.Style.FILL; p.color = if (end) 0xFF23303A.toInt() else Theme.surface2; val q = dp(8f); val dim = n != null && !end && (!n.on || id !in live); p.alpha = if (dim) 110 else 255; c.drawRoundRect(r, q, q, p)
            if (id == sel) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(2f); p.color = Theme.accent; c.drawRoundRect(r, q, q, p) }
            t.alpha = if (dim) 120 else 255; t.textSize = dp(12f); val name = if (id == 0) "Clip" else if (id == OUT) "Output" else "%02d".format(g.nodes.indexOf(n) + 1) + (if (n!!.name.isEmpty()) "" else " " + n.name); val room = r.width() - dp(12f); val s = if (t.measureText(name) <= room) name else name.take(max(3, t.breakText(name, true, room - dp(8f), null))) + "…"
            val sub = if (n == null || end) "" else if (!n.on) "off" else listOfNotNull(if (!n.idle) "graded" else null, if (n.wins.isNotEmpty()) "mask" else null, if (n[P.Q_ON] > .5f) "colour" else null).take(2).joinToString(" + "); c.drawText(s, r.centerX(), r.centerY() + if (sub.isEmpty()) dp(4f) else -dp(1f), t); if (sub.isNotEmpty()) { t.textSize = dp(8.5f); t.alpha = if (dim) 90 else 170; c.drawText(sub, r.centerX(), r.centerY() + dp(11f), t) }
            // Dots: right = gives its picture, left = gets one.
            p.style = Paint.Style.FILL; if (id != OUT) { p.color = Theme.accent; c.drawCircle(r.right, r.centerY(), dp(5f), p) }
            if (n != null) { val l = lines(n); if (l.isEmpty()) { p.color = 0xFFFF8A65.toInt(); c.drawCircle(r.left, r.centerY(), dp(5f), p) } else for (i in l.indices) { val e = inlet(n, i, l.size); p.color = 0xFFDDDDDD.toInt(); c.drawCircle(e.x, e.y, dp(3.6f), p) }
                if (l.size > 1) { val m = badge(r); p.color = 0xFF37474F.toInt(); c.drawCircle(m.x, m.y, dp(9f), p); t.alpha = 255; t.textSize = dp(12f); c.drawText(if (n.join == Join.LAYER) "▤" else "+", m.x, m.y + dp(4.2f), t) } } }
        if (from != NONE) { val a = at[from]; if (a != null) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(2.4f); p.color = Theme.accent; if (back) wire(c, fx, fy, a.left, a.centerY()) else wire(c, a.right, a.centerY(), fx, fy); target()?.let { q -> val r = RectF(at[q]!!); r.inset(-dp(3f), -dp(3f)); p.color = if (fits(q)) 0xFF81C784.toInt() else 0xFFE57373.toInt(); c.drawRoundRect(r, dp(10f), dp(10f), p) } } }
        c.restore()
    }
    /** Place of the sign that says how several pictures are put together. */
    private fun badge(r: RectF) = PointF(r.left - dp(1f), r.top - dp(5f))

    // ---- fingers
    private var from = NONE; private var back = false; private var fx = 0f; private var fy = 0f; private var x0 = 0f; private var y0 = 0f; private var lx = 0f; private var ly = 0f; private var moved = false; private var held = false; private var down = NONE
    private val pinch = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() { override fun onScale(d: ScaleGestureDetector): Boolean { val z = (zoom * d.scaleFactor).coerceIn(.4f, 2.2f); ox = d.focusX - (d.focusX - ox) * z / zoom; oy = d.focusY - (d.focusY - oy) * z / zoom; zoom = z; moved = true; from = NONE; invalidate(); return true } })
    private val hold = Runnable { if (!moved && down > 0) { held = true; buzz(HapticFeedbackConstants.LONG_PRESS); onHold?.invoke(down) } }
    /** The node under the finger while a line is drawn. */
    private fun target(): Int? = at.entries.firstOrNull { (id, r) -> id != from && RectF(r).apply { inset(-dp(12f), -dp(8f)) }.contains(fx, fy) }?.key
    /** Whether the line may end there. */
    private fun fits(q: Int): Boolean = if (back) from != 0 && g.find(from)?.let { g.can(q, it) } == true else q != 0 && g.find(q)?.let { g.can(from, it) } == true
    /** The connection under the finger. */
    private fun near(x: Float, y: Float): Pair<Int, Int>? { var best = dp(14f) / zoom; var r: Pair<Int, Int>? = null; val m = PathMeasure(); val q = FloatArray(2)
        for (n in g.nodes + g.out) { val l = lines(n); l.forEachIndexed { i, s -> val a = at[s]!!; val e = inlet(n, i, l.size); val k = max(dp(18f), abs(e.x - a.right) * .5f); path.rewind(); path.moveTo(a.right, a.centerY()); path.cubicTo(a.right + k, a.centerY(), e.x - k, e.y, e.x, e.y); m.setPath(path, false); for (j in 1..15) { m.getPosTan(m.length * j / 16, q, null); val d = hypot(q[0] - x, q[1] - y); if (d < best) { best = d; r = s to n.id } } } }
        return r }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        pinch.onTouchEvent(e); val x = (e.x - ox) / zoom; val y = (e.y - oy) / zoom
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); x0 = e.x; y0 = e.y; lx = e.x; ly = e.y; moved = false; held = false; from = NONE; val reach = dp(20f) / zoom
                val o = at.entries.filter { it.key != OUT }.minByOrNull { hypot(it.value.right - x, it.value.centerY() - y) }; val i = at.entries.filter { it.key != 0 }.minByOrNull { hypot(it.value.left - x, it.value.centerY() - y) }; val od = o?.let { hypot(it.value.right - x, it.value.centerY() - y) } ?: 1e9f; val id = i?.let { hypot(it.value.left - x, it.value.centerY() - y) } ?: 1e9f
                down = at.entries.firstOrNull { it.value.contains(x, y) }?.key ?: NONE; fx = x; fy = y
                if (min(od, id) < reach) { back = id < od; port = if (back) i!!.key else o!!.key } else port = NONE
                postDelayed(hold, 420) }
            MotionEvent.ACTION_POINTER_DOWN -> { from = NONE; port = NONE; moved = true; removeCallbacks(hold) }
            MotionEvent.ACTION_MOVE -> { if (held || e.pointerCount > 1) return true; if (!moved && hypot(e.x - x0, e.y - y0) > dp(8f)) { moved = true; removeCallbacks(hold); from = port; lx = e.x; ly = e.y }
                if (moved) { if (from != NONE) { fx = x; fy = y; val q = target(); if (q != aim) { aim = q; if (q != null) buzz(HapticFeedbackConstants.CLOCK_TICK) } } else { ox += e.x - lx; oy += e.y - ly }; lx = e.x; ly = e.y; invalidate() } }
            MotionEvent.ACTION_UP -> { removeCallbacks(hold); if (from != NONE) { val q = target(); val f = from; from = NONE; aim = null; invalidate(); if (q != null) { if (back) onConnect?.invoke(q, f) else onConnect?.invoke(f, q) } }
                else if (!moved && !held) { val m = (g.nodes + g.out).firstOrNull { lines(it).size > 1 && at[it.id]!!.let { r -> val b = badge(r); hypot(b.x - x, b.y - y) < dp(15f) / zoom } }; if (m != null) onMix?.invoke(m.id) else if (down > 0) onSelect?.invoke(down) else if (down == NONE) near(x, y)?.let { onWire?.invoke(it.first, it.second) } } }
            MotionEvent.ACTION_CANCEL -> { removeCallbacks(hold); from = NONE; invalidate() }
        }
        return true
    }
    private var port = NONE; private var aim: Int? = null
    private companion object { const val NONE = -9 }
}

/** A small tree of three nodes, for the button that opens it. */
class TreeIcon(ctx: Context) : android.graphics.drawable.Drawable() {
    private val s = ctx.dp(20f); private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = ctx.dp(1.5f) }
    override fun getIntrinsicWidth() = s.toInt()
    override fun getIntrinsicHeight() = s.toInt()
    override fun draw(c: Canvas) { val x = bounds.left.toFloat(); val y = bounds.top.toFloat(); p.color = Theme.accent; p.style = Paint.Style.STROKE; for (q in listOf(.22f, .78f)) { val w = Path().apply { moveTo(x + s * .3f, y + s * .5f); cubicTo(x + s * .55f, y + s * .5f, x + s * .45f, y + s * q, x + s * .7f, y + s * q) }; c.drawPath(w, p) }
        p.style = Paint.Style.FILL; for ((a, b) in listOf(.2f to .5f, .82f to .22f, .82f to .78f)) c.drawCircle(x + s * a, y + s * b, s * .15f, p) }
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
