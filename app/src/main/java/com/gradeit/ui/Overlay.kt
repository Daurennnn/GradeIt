package com.gradeit

import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Lies over the picture: handles of the power window, the crop frame, the picker, the comparison line. Two fingers zoom and move the picture; holding
 * one finger still shows the picture without the grade.
 */
class Overlay(ctx: Context) : View(ctx) {
    /** What touching the picture does. */
    enum class Mode { VIEW, WINDOW, DRAW, PICK, CROP, SPLIT }
    var mode = Mode.VIEW; set(v) { field = v; sub = 0; invalidate() }
    /** Part of the picture that is visible: x, y, w, h. */
    var view = floatArrayOf(0f, 0f, 1f, 1f); set(v) { field = v; invalidate() }
    var win: Win? = null; set(v) { field = v; invalidate() }
    /** The window as it stands at this moment, when it is tracked. */
    var shown: Win? = null
    var geo: Geo? = null; /** Shape for the crop, 0 = free */ var ratio = 0f; var split = .5f; var vertical = false; var hint: String? = null; set(v) { field = v; invalidate() }
    var onView: (() -> Unit)? = null; var onHold: ((Boolean) -> Unit)? = null; var onWin: (() -> Unit)? = null; var onDone: (() -> Unit)? = null; var onPick: ((Float, Float, Boolean) -> Unit)? = null; var onSplit: (() -> Unit)? = null; var onTap: (() -> Unit)? = null
    /** Points chosen on the picture, x and y in 0..1. */
    var marks: List<FloatArray> = emptyList(); set(v) { field = v; invalidate() }
    /** A tap asks for a point here; a long press on point number [Int] asks to remove it. */
    var onMark: ((Float, Float) -> Unit)? = null; var onUnmark: ((Int) -> Unit)? = null
    private var waitX = 0f; private var waitY = 0f; private var waits = false; private var removed = false
    /** A tap places its point only after a moment, so a double tap can still mean "magnify". */
    private val place = Runnable { if (waits) { waits = false; onMark?.invoke(waitX, waitY) } }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = dp(12f); textAlign = Paint.Align.CENTER; setShadowLayer(4f, 0f, 0f, Color.BLACK) }
    /** Place on the screen of a point of the picture (0..1). */
    private fun sx(x: Float) = (x - view[0]) / view[2] * width; private fun sy(y: Float) = (y - view[1]) / view[3] * height; private fun ux(x: Float) = view[0] + x / width * view[2]; private fun uy(y: Float) = view[1] + y / height * view[3]
    /** Pixels per unit of a window: shares of the picture's height. */
    private val unit get() = height / view[3]

    override fun onDraw(c: Canvas) {
        when (mode) { Mode.WINDOW, Mode.DRAW -> { val w = (shown ?: win) ?: return; if (sub != 0) window(c, win!!) else window(c, w) }; Mode.CROP -> crop(c); Mode.PICK -> if (lx >= 0) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.5f); p.color = Color.BLACK; c.drawCircle(lx, ly, dp(13f), p); p.color = Color.WHITE; c.drawCircle(lx, ly, dp(12f), p) }; else -> {} }
        if (mode != Mode.CROP) marks.forEachIndexed { i, m -> val x = sx(m[0]); val y = sy(m[1]); if (x >= 0 && x <= width && y >= 0 && y <= height) Marks.ring(c, x, y, i, dp(7f)) }
        hint?.let { c.drawText(it, width / 2f, height - dp(10f), t) }
    }
    /** Draws a line with a dark edge, visible on any picture. */
    private fun line(c: Canvas, q: Path, color: Int = Theme.accent) { p.style = Paint.Style.STROKE; p.strokeWidth = dp(2.6f); p.color = 0x80000000.toInt(); c.drawPath(q, p); p.strokeWidth = dp(1.4f); p.color = color; c.drawPath(q, p) }
    /** Draws a handle. */
    private fun dot(c: Canvas, x: Float, y: Float, on: Boolean = false) { p.style = Paint.Style.FILL; p.color = 0xFF101010.toInt(); c.drawCircle(x, y, dp(6.5f), p); p.color = if (on) Theme.accent else Color.WHITE; c.drawCircle(x, y, dp(5f), p) }
    /** Handles of a window on the screen: right, bottom, turn, softness. */
    private fun handles(w: Win): List<PointF> { val a = Math.toRadians(w.rot.toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat(); val x = sx(w.x); val y = sy(w.y); fun at(u: Float, v: Float) = PointF(x + (u * ca - v * sa) * unit, y + (u * sa + v * ca) * unit)
        return when (w.shape) { Shape.GRADIENT -> listOf(at(0f, 0f), at(0f, w.soft.coerceAtLeast(.03f)), at(.22f, 0f)); Shape.CIRCLE, Shape.BOX -> listOf(at(w.w, 0f), at(0f, w.h), at(w.w * .72f + .04f, -w.h * .72f - .04f), at(-(w.w + w.soft / 2 + .02f), 0f)); else -> w.pts.map { at(it[0], it[1]) } } }
    /** Draws a window: outline, soft edge, handles. */
    private fun window(c: Canvas, w: Win) { val x = sx(w.x); val y = sy(w.y); val q = Path(); c.save()
        when (w.shape) { Shape.CIRCLE, Shape.BOX -> { c.rotate(w.rot, x, y); for ((k, col) in listOf(0f to Theme.accent, w.soft / 2 to 0x80FFFFFF.toInt(), -w.soft / 2 to 0x80FFFFFF.toInt())) { val a = max(.002f, w.w + k) * unit; val b = max(.002f, w.h + k) * unit; q.reset(); val r = RectF(x - a, y - b, x + a, y + b); if (w.shape == Shape.CIRCLE) q.addOval(r, Path.Direction.CW) else q.addRect(r, Path.Direction.CW); line(c, q, col) }; c.restore() }
            Shape.GRADIENT -> { c.rotate(w.rot, x, y); val l = hypot(width.toFloat(), height.toFloat()) * 2; for ((k, col) in listOf(0f to Theme.accent, w.soft to 0x80FFFFFF.toInt(), -w.soft to 0x80FFFFFF.toInt())) { q.reset(); q.moveTo(x - l, y + k * unit); q.lineTo(x + l, y + k * unit); line(c, q, col) }; c.restore() }
            else -> { c.restore(); if (w.pts.size > 2) { val m = Matrix(); val s = Pipeline.path(w, width / view[2], height / view[3]); m.setTranslate(-view[0] / view[2] * width, -view[1] / view[3] * height); s.transform(m); line(c, s) } else { val h = handles(w); for (i in 1 until h.size) { q.moveTo(h[i - 1].x, h[i - 1].y); q.lineTo(h[i].x, h[i].y) }; line(c, q) } } }
        handles(w).forEachIndexed { i, h -> dot(c, h.x, h.y, i == sub - 10) }; if (w.shape != Shape.GRADIENT) { p.style = Paint.Style.FILL; p.color = Theme.accent; c.drawCircle(x, y, dp(3.5f), p) } }
    /** Draws the crop frame. */
    private fun crop(c: Canvas) { val g = geo ?: return; val r = RectF(sx(g.l), sy(g.t), sx(g.r), sy(g.b)); p.style = Paint.Style.FILL; p.color = 0xA0000000.toInt(); c.drawRect(0f, 0f, width.toFloat(), r.top, p); c.drawRect(0f, r.bottom, width.toFloat(), height.toFloat(), p); c.drawRect(0f, r.top, r.left, r.bottom, p); c.drawRect(r.right, r.top, width.toFloat(), r.bottom, p)
        p.style = Paint.Style.STROKE; p.color = 0x70FFFFFF; p.strokeWidth = 1f; for (i in 1..2) { c.drawLine(r.left + r.width() * i / 3, r.top, r.left + r.width() * i / 3, r.bottom, p); c.drawLine(r.left, r.top + r.height() * i / 3, r.right, r.top + r.height() * i / 3, p) }; val q = Path(); q.addRect(r, Path.Direction.CW); line(c, q); for (x in listOf(r.left, r.right)) for (y in listOf(r.top, r.bottom)) dot(c, x, y) }

    // ---------------- fingers ----------------
    private var sub = 0; private var lx = -1f; private var ly = -1f; private var dx = 0f; private var dy = 0f; private var two = false; private var dist = 0f; private var mx = 0f; private var my = 0f; private var moved = false; private var held = false; private val taps = Taps()
    /** The point under the finger, -1 = none. */
    private fun markAt(x: Float, y: Float) = marks.indices.filter { hypot(sx(marks[it][0]) - x, sy(marks[it][1]) - y) < dp(24f) }.minByOrNull { hypot(sx(marks[it][0]) - x, sy(marks[it][1]) - y) } ?: -1
    private val hold = Runnable { if (!moved && !two && (mode == Mode.VIEW || mode == Mode.SPLIT || mode == Mode.WINDOW && sub == 0)) { val i = markAt(dx, dy); buzz(HapticFeedbackConstants.LONG_PRESS); if (i >= 0) { removed = true; onUnmark?.invoke(i) } else { held = true; onHold?.invoke(true) } } }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.pointerCount >= 2) { removeCallbacks(hold); val a = hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)); val x = (e.getX(0) + e.getX(1)) / 2; val y = (e.getY(0) + e.getY(1)) / 2
            if (!two || e.actionMasked == MotionEvent.ACTION_POINTER_DOWN) { two = true; dist = a; mx = x; my = y; if (sub != 0) { sub = 0; onDone?.invoke() } } else if (e.actionMasked == MotionEvent.ACTION_MOVE) { val k = (dist / max(1f, a)); val w = (view[2] * k).coerceIn(.05f, 1f); val f = w / view[2]; val px = ux(x); val py = uy(y); val nx = px - (px - view[0]) * f - (x - mx) / width * w; val ny = py - (py - view[1]) * f - (y - my) / height * w; view = floatArrayOf(nx.coerceIn(0f, 1 - w), ny.coerceIn(0f, 1 - w), w, w); dist = a; mx = x; my = y; onView?.invoke() }; return true }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { two = false; moved = false; held = false; removed = false; dx = e.x; dy = e.y; lx = e.x; ly = e.y; sub = grab(e.x, e.y); postDelayed(hold, 380); if (mode == Mode.PICK) { removeCallbacks(hold); onPick?.invoke(ux(e.x), uy(e.y), false) }; parent.requestDisallowInterceptTouchEvent(true); invalidate() }
            MotionEvent.ACTION_MOVE -> { if (two) return true; if (!moved && hypot(e.x - dx, e.y - dy) > dp(6f)) { moved = true; removeCallbacks(hold); lx = e.x; ly = e.y }; if (moved && !held) { drag(e.x, e.y); lx = e.x; ly = e.y; invalidate() } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { removeCallbacks(hold); if (held) onHold?.invoke(false) else if (mode == Mode.PICK && !two) onPick?.invoke(ux(e.x), uy(e.y), true) else if (moved && !two) onDone?.invoke() else if (!removed && !two && e.actionMasked == MotionEvent.ACTION_UP) tap(e); sub = 0; two = false; held = false; if (mode == Mode.PICK) { lx = -1f }; invalidate() }
        }
        return true
    }
    /** A short touch. */
    private fun tap(e: MotionEvent) { val w = win; val twice = taps.up(e, dp(30f))
        if (mode == Mode.DRAW && w != null) { w.pts.add(floatArrayOf((ux(e.x) - w.x) * width / height * view[3] / view[2], uy(e.y) - w.y)); onWin?.invoke(); onDone?.invoke() }
        else if (mode == Mode.WINDOW && w != null && w.shape >= Shape.POLYGON && twice && w.pts.size > 3) { val i = handles(w).indices.minByOrNull { hypot(handles(w)[it].x - e.x, handles(w)[it].y - e.y) } ?: return; w.pts.removeAt(i); onWin?.invoke(); onDone?.invoke() }
        else if (twice) { waits = false; removeCallbacks(place); view = if (view[2] < 1f) floatArrayOf(0f, 0f, 1f, 1f) else { val x = ux(e.x); val y = uy(e.y); val k = .35f; floatArrayOf((x - k / 2).coerceIn(0f, 1 - k), (y - k / 2).coerceIn(0f, 1 - k), k, k) }; onView?.invoke() } else if (mode == Mode.VIEW || mode == Mode.SPLIT) { removeCallbacks(place); place.run(); waitX = ux(e.x); waitY = uy(e.y); waits = true; postDelayed(place, 330) } else onTap?.invoke() }
    /** What lies under the finger: 0 nothing, 1 the whole thing, 10 + n = handle n, 2.. = crop edges. */
    private fun grab(x: Float, y: Float): Int = when (mode) {
        Mode.WINDOW -> { val w = win; if (w == null) 0 else { val h = handles(shown ?: w); val i = h.indices.minByOrNull { hypot(h[it].x - x, h[it].y - y) }; if (i != null && hypot(h[i].x - x, h[i].y - y) < dp(24f)) 10 + i else { val r = if (w.shape >= Shape.POLYGON) (w.pts.maxOfOrNull { hypot(it[0], it[1]) } ?: 0f) else max(w.w, w.h); if (w.shape == Shape.GRADIENT || hypot(sx(w.x) - x, sy(w.y) - y) < max(dp(30f), r * unit)) 1 else 0 } } }
        Mode.CROP -> { val g = geo!!; val n = dp(26f); var k = 0; if (abs(sx(g.l) - x) < n) k = k or 1; if (abs(sx(g.r) - x) < n && k and 1 == 0) k = k or 2; if (abs(sy(g.t) - y) < n) k = k or 4; if (abs(sy(g.b) - y) < n && k and 4 == 0) k = k or 8; if (k == 0) 1 else 100 + k }
        else -> 0 }
    /** Moving a handle, a window or the crop frame. */
    private fun drag(x: Float, y: Float) {
        if (mode == Mode.SPLIT) { split = (if (vertical) y / height else x / width).coerceIn(0f, 1f); onSplit?.invoke(); return }
        if (mode == Mode.PICK) { onPick?.invoke(ux(x), uy(y), false); return }
        if (sub == 0 || mode == Mode.VIEW) { if (view[2] < 1f) { val w = view[2]; view = floatArrayOf((view[0] - (x - lx) / width * w).coerceIn(0f, 1 - w), (view[1] - (y - ly) / height * w).coerceIn(0f, 1 - w), w, w); onView?.invoke() }; return }
        val ex = (x - lx) / width * view[2]; val ey = (y - ly) / height * view[3]
        if (mode == Mode.CROP) { val g = geo!!; if (sub == 1) { val w = g.r - g.l; val h = g.b - g.t; g.l = (g.l + ex).coerceIn(0f, 1 - w); g.t = (g.t + ey).coerceIn(0f, 1 - h); g.r = g.l + w; g.b = g.t + h } else { val k = sub - 100; if (k and 1 != 0) g.l = (g.l + ex).coerceIn(0f, g.r - .05f); if (k and 2 != 0) g.r = (g.r + ex).coerceIn(g.l + .05f, 1f); if (k and 4 != 0) g.t = (g.t + ey).coerceIn(0f, g.b - .05f); if (k and 8 != 0) g.b = (g.b + ey).coerceIn(g.t + .05f, 1f); fit(k) }; onWin?.invoke(); return }
        val w = win ?: return; val a = Math.toRadians(-w.rot.toDouble()); fun local(px: Float, py: Float): PointF { val u = (px - sx(w.x)) / unit; val v = (py - sy(w.y)) / unit; return PointF((u * cos(a) - v * sin(a)).toFloat(), (u * sin(a) + v * cos(a)).toFloat()) }
        if (sub == 1 || w.shape == Shape.GRADIENT && sub == 10) { w.x = (w.x + ex).coerceIn(-.3f, 1.3f); w.y = (w.y + ey).coerceIn(-.3f, 1.3f) }
        else { val q = local(x, y); when { w.shape >= Shape.POLYGON -> w.pts[sub - 10] = floatArrayOf(q.x, q.y); w.shape == Shape.GRADIENT -> if (sub == 11) w.soft = abs(q.y).coerceIn(0f, .9f) else w.rot = Math.toDegrees(atan2((y - sy(w.y)).toDouble(), (x - sx(w.x)).toDouble())).toFloat()
            else -> when (sub) { 10 -> w.w = abs(q.x).coerceIn(.01f, 2f); 11 -> w.h = abs(q.y).coerceIn(.01f, 2f); 12 -> w.rot = (Math.toDegrees(atan2((y - sy(w.y)).toDouble(), (x - sx(w.x)).toDouble()) - atan2(-(w.h * .72 + .04), w.w * .72 + .04)).toFloat()).let { r -> val n = ((r + 540) % 360) - 180; if (abs(n) < 2) 0f else n }; 13 -> w.soft = ((-q.x - w.w - .02f) * 2).coerceIn(0f, 1f) } } }
        onWin?.invoke()
    }
    /** Keeps the chosen shape of the crop. */
    fun fit(k: Int = 2) { val g = geo ?: return; if (ratio <= 0f) return; val asp = width.toFloat() / height * view[2] / view[3]; val w = g.r - g.l; val h = g.b - g.t; val need = w * asp / ratio; if (need <= 1f && k and 3 != 0) { if (g.t + need <= 1f) g.b = g.t + need else { g.b = 1f; g.t = 1 - need } } else { val nw = min(1f, h * ratio / asp); if (g.l + nw <= 1f) g.r = g.l + nw else { g.r = 1f; g.l = 1 - nw }; val hh = (g.r - g.l) * asp / ratio; g.b = min(1f, g.t + hh) }; invalidate() }
}
