package com.gradeit

import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A paint for text. */
private fun ink(c: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c; textSize = size; textAlign = align; typeface = Typeface.create("sans-serif-medium", if (bold) Typeface.BOLD else Typeface.NORMAL); fontFeatureSettings = "tnum" }

/** Tells double taps from drags for all controls. */
class Taps { private var t = 0L; private var x = 0f; private var y = 0f
    /** Call when a finger is lifted without having moved; true for the second tap in a row at the same place. */
    fun up(e: MotionEvent, near: Float): Boolean { val now = e.eventTime; val r = now - t < 320 && hypot(e.x - x, e.y - y) < near; t = if (r) 0 else now; x = e.x; y = e.y; return r } }

/**
 * One line with a name, a track and a number. Drag anywhere on it, sideways: the value moves with the finger from where it was, so nothing jumps.
 * Two fingers' width above or below the line it moves ten times finer. Double tap: back to the start. Hold: type a number.
 */
class Slide(ctx: Context, val label: String, private val min: Float, private val max: Float, private val def: Float, private val get: () -> Float, private val fmt: (Float) -> String = { String.format(Locale.US, "%.2f", it) }, private val tint: Int? = null, private val set: (Float) -> Unit) : View(ctx) {
    /** Called at the start and the end of a change, for undo. */
    var onDone: (() -> Unit)? = null
    /** Keyframe mark at the right: null = the clip can't have any. */
    var key: (() -> Int)? = null; var onKey: (() -> Unit)? = null; var onHold: (() -> Unit)? = null
    private val tl = ink(Tok.MUTED, dp(12f)); private val tv = ink(Color.WHITE, dp(12f), align = Paint.Align.RIGHT); private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val taps = Taps()
    private var lx = 0f; private var dx = 0f; private var dy = 0f; private var drag = false; private var away = false; private var value = 0f; private val hold = Runnable { if (!drag) { away = true; buzz(HapticFeedbackConstants.LONG_PRESS); onHold?.invoke() } }
    private val left get() = min(dp(118f), width * .34f); private val right get() = width - dp(if (key != null) 78f else 52f)
    init { contentDescription = label; isFocusable = true; foreground = Skin(ctx, Variant.ICON) }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), dp(40f).toInt())
    /** Arrow keys left and right change the value, as with any slider. */
    override fun onKeyDown(k: Int, e: android.view.KeyEvent): Boolean = if (k == android.view.KeyEvent.KEYCODE_DPAD_LEFT || k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) performAccessibilityAction(if (k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null) else super.onKeyDown(k, e)
    override fun onDraw(c: Canvas) {
        val y = height / 2f; val v = get(); val on = abs(v - def) > 1e-4f; tl.color = if (on) Color.WHITE else Tok.MUTED; c.drawText(fitText(label, tl, left - dp(6f)), 0f, y + dp(4f), tl); fun x(q: Float) = left + (right - left) * ((q - min) / (max - min)).coerceIn(0f, 1f)
        p.color = 0xFF3A3A3A.toInt(); p.strokeWidth = dp(2f); c.drawLine(left, y, right, y, p); p.color = 0xFF6A6A6A.toInt(); c.drawLine(x(def), y - dp(5f), x(def), y + dp(5f), p.apply { strokeWidth = dp(1.2f) })
        p.color = tint ?: Theme.accent; p.strokeWidth = dp(2.4f); c.drawLine(x(def), y, x(v), y, p); c.drawCircle(x(v), y, dp(if (drag) 8f else 6f), p); tv.color = if (on) Theme.accent else 0xFF9A9A9A.toInt(); c.drawText(fmt(v), width - dp(if (key != null) 28f else 2f), y + dp(4f), tv)
        key?.let { k -> val s = k(); val cx = width - dp(10f); val r = dp(5.5f); val q = Path().apply { moveTo(cx, y - r); lineTo(cx + r, y); lineTo(cx, y + r); lineTo(cx - r, y); close() }; p.style = if (s == 2) Paint.Style.FILL else Paint.Style.STROKE; p.strokeWidth = dp(1.3f); p.color = if (s > 0) Theme.accent else 0xFF6A6A6A.toInt(); c.drawPath(q, p); p.style = Paint.Style.FILL }
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lx = e.x; dx = e.x; dy = e.y; drag = false; away = false; value = get(); postDelayed(hold, 520) }
            MotionEvent.ACTION_MOVE -> { if (!drag && !away) { if (abs(e.x - dx) > dp(7f)) { drag = true; lx = dx + (if (e.x > dx) dp(7f) else -dp(7f)); removeCallbacks(hold); parent.requestDisallowInterceptTouchEvent(true) } else if (abs(e.y - dy) > dp(9f)) { away = true; removeCallbacks(hold) } }
                if (drag) { val fine = if (abs(e.y - height / 2f) > dp(70f)) .1f else 1f; value = (value + (e.x - lx) / (right - left) * (max - min) * fine).coerceIn(min, max); lx = e.x; val near = abs(value - def) < (max - min) * .008f; val old = get(); val n = if (near) def else value; if (near && old != def) buzz(HapticFeedbackConstants.CLOCK_TICK); set(n); invalidate() } }
            MotionEvent.ACTION_UP -> { removeCallbacks(hold); if (drag) onDone?.invoke() else if (!away) { if (key != null && e.x > width - dp(40f)) { onKey?.invoke(); invalidate() } else if (taps.up(e, dp(40f))) { set(def); buzz(HapticFeedbackConstants.CONFIRM); invalidate(); onDone?.invoke() } }; drag = false; invalidate() }
            MotionEvent.ACTION_CANCEL -> { removeCallbacks(hold); if (drag) onDone?.invoke(); drag = false; invalidate() }
        }
        return true
    }
    override fun onInitializeAccessibilityNodeInfo(n: android.view.accessibility.AccessibilityNodeInfo) { super.onInitializeAccessibilityNodeInfo(n); n.className = "android.widget.SeekBar"; n.contentDescription = "$label, ${fmt(get())}"; n.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); n.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD) }
    override fun performAccessibilityAction(a: Int, b: android.os.Bundle?): Boolean { val s = when (a) { android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> 1; android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> -1; else -> return super.performAccessibilityAction(a, b) }; set((get() + s * (max - min) / 40).coerceIn(min, max)); invalidate(); onDone?.invoke(); return true }
}

/**
 * A colour wheel. The ball gives a tint (right = blue, up = red, as on the vectorscope), the dial below makes the range darker or brighter.
 * Drags are relative and slow, like a trackball. Double tap on the wheel or the dial: back to the start.
 */
class Wheel(ctx: Context, private val title: String, /** Colour as blue and red difference, -1..1 */ private val getBall: () -> PointF, private val setBall: (Float, Float) -> Unit, private val level: () -> Float, private val setLevel: (Float) -> Unit, private val minY: Float, private val maxY: Float, private val defY: Float, private val text: () -> String) : View(ctx) {
    var onDone: (() -> Unit)? = null
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }; private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val tt = ink(0xFFC8C8C8.toInt(), dp(11f), align = Paint.Align.CENTER); private val tv = ink(0xFF9A9A9A.toInt(), dp(9.5f), align = Paint.Align.CENTER); private val taps = Taps()
    private var cx = 0f; private var cy = 0f; private var r = 0f; private var dialY = 0f; private var part = 0; private var lx = 0f; private var ly = 0f; private var dx = 0f; private var dy = 0f; private var moved = false; private var b = PointF(); private var v = 0f
    init { contentDescription = title }
    override fun onMeasure(w: Int, h: Int) { val x = MeasureSpec.getSize(w); val hh = MeasureSpec.getSize(h); setMeasuredDimension(x, if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) hh else min(x + dp(46f).toInt(), if (hh > 0) hh else Int.MAX_VALUE)) }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { val top = dp(15f); val low = dp(34f); r = min(w - dp(10f), h - top - low) / 2f; cx = w / 2f; cy = top + r + dp(1f); dialY = cy + r + dp(12f); ring.strokeWidth = dp(3.5f)
        val c = IntArray(37) { val a = it / 36.0 * 2 * Math.PI; col(Math.cos(a).toFloat(), -Math.sin(a).toFloat()) }; ring.shader = SweepGradient(cx, cy, c, null) }
    /** Colour of the ring at a direction. */
    private fun col(x: Float, y: Float): Int { fun q(d: Float) = ((.55f + d * .45f) * 255).toInt().coerceIn(0, 255)
        return Color.rgb(q(y), q(-(.2126f * y + .0722f * x) / .7152f * 2.4f), q(x)) }
    override fun onDraw(c: Canvas) {
        c.drawText(title, cx, dp(11f), tt); p.style = Paint.Style.FILL; p.color = 0xFF1A1A1A.toInt(); c.drawCircle(cx, cy, r, p); c.drawCircle(cx, cy, r - ring.strokeWidth / 2, ring); p.color = 0x30FFFFFF; p.strokeWidth = dp(1f); c.drawLine(cx - r * .8f, cy, cx + r * .8f, cy, p); c.drawLine(cx, cy - r * .8f, cx, cy + r * .8f, p)
        val q = getBall(); val l = hypot(q.x, q.y); val k = if (l > 1) 1 / l else 1f; val rr = r - dp(8f); val x = cx + q.x * k * rr; val y = cy - q.y * k * rr; p.color = if (l > .002f) Theme.accent else 0xFFE0E0E0.toInt(); p.style = Paint.Style.STROKE; p.strokeWidth = dp(2f); c.drawCircle(x, y, dp(if (part == 1) 8f else 6f), p); p.style = Paint.Style.FILL
        // The dial: notches that move under a fixed mark.
        val w = min(width - dp(8f), r * 2.1f); val t = (level() - defY) / (maxY - minY); val gap = dp(6f); c.save(); c.clipRect(cx - w / 2, dialY - dp(6f), cx + w / 2, dialY + dp(6f)); val off = (t * w * 3) % gap; var i = -((w / 2 / gap).toInt() + 1)
        while (i * gap < w / 2 + gap) { val nx = cx + i * gap + off; val a = 1 - abs(nx - cx) / (w / 2); p.color = Theme.alpha(Color.WHITE, (150 * a).toInt().coerceIn(0, 255)); c.drawRect(nx - dp(.6f), dialY - dp(4f), nx + dp(.6f), dialY + dp(4f), p); i++ }; c.restore()
        p.color = if (abs(level() - defY) > 1e-4f) Theme.accent else 0xFFE0E0E0.toInt(); c.drawRect(cx - dp(1f), dialY - dp(7f), cx + dp(1f), dialY + dp(7f), p); c.drawText(fitText(text(), tv, width.toFloat()), cx, dialY + dp(18f), tv)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { part = if (e.y > cy + r + dp(1f)) 2 else 1; lx = e.x; ly = e.y; dx = e.x; dy = e.y; moved = false; b = getBall(); v = level(); parent.requestDisallowInterceptTouchEvent(true); invalidate() }
            MotionEvent.ACTION_MOVE -> { if (!moved && hypot(e.x - dx, e.y - dy) > dp(5f)) { moved = true; val q = dp(5f) / hypot(e.x - dx, e.y - dy); lx = dx + (e.x - dx) * q; ly = dy + (e.y - dy) * q }; if (moved) { if (part == 1) { val s = .55f / (r - dp(8f)); b = PointF(b.x + (e.x - lx) * s, b.y - (e.y - ly) * s); val l = hypot(b.x, b.y); if (l > 1) b = PointF(b.x / l, b.y / l); setBall(b.x, b.y) } else { v = (v + (e.x - lx) / (width * 3f) * (maxY - minY)).coerceIn(minY, maxY); setLevel(v) }; lx = e.x; ly = e.y; invalidate() } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { if (!moved && e.actionMasked == MotionEvent.ACTION_UP) { if (taps.up(e, dp(40f))) { if (part == 1) setBall(0f, 0f) else setLevel(defY); buzz(HapticFeedbackConstants.CONFIRM); onDone?.invoke() } } else if (moved) onDone?.invoke(); part = 0; invalidate() }
        }
        return true
    }
}

/**
 * Draws a curve and lets the person bend it. Tap: new point; drag: move; drag far out or double tap: remove. [flat] curves start as a line in the middle,
 * the others as a diagonal. The picture's histogram lies behind the tone curves, the colours behind the hue curves.
 */
class CurveView(ctx: Context) : View(ctx) {
    /** The chosen points of the picture, with their colours as this node receives them. */
    var marks: List<Mark> = emptyList(); set(v) { field = v; invalidate() }
    /** Where a colour lies along the bottom of the present curve. */
    private fun along(q: Mark): Float { val luma = .2126f * q.r + .7152f * q.g + .0722f * q.b; return when (kind) { Cv.Y, Cv.LUM_SAT -> luma; Cv.R -> q.r; Cv.G -> q.g; Cv.B -> q.b
        else -> { val hsv = FloatArray(3); Color.RGBToHSV((q.r * 255).toInt(), (q.g * 255).toInt(), (q.b * 255).toInt(), hsv); if (kind == Cv.SAT_SAT || kind == Cv.SAT_LUM) hsv[1] else hsv[0] / 360f } } }
    var kind = Cv.Y; var pts: ArrayList<FloatArray> = ArrayList(); var hist: IntArray? = null; set(v) { field = v; if (!kind.flat) invalidate() }
    var onChange: (() -> Unit)? = null; var onDone: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private var at = -1; private val taps = Taps(); private var moved = false; private var dx = 0f; private var dy = 0f; private var fresh = false
    /** Shows another curve. */
    fun show(k: Cv, l: ArrayList<FloatArray>) { kind = k; pts = l; at = -1; invalidate() }
    private val m get() = dp(10f); private fun sx(x: Float) = m + x * (width - 2 * m); private fun sy(y: Float) = height - m - y * (height - 2 * m); private fun ux(x: Float) = ((x - m) / (width - 2 * m)).coerceIn(0f, 1f); private fun uy(y: Float) = ((height - m - y) / (height - 2 * m)).coerceIn(0f, 1f)
    /** Colour of the line. */
    private fun colour() = when (kind) { Cv.R -> 0xFFFF6B6B.toInt(); Cv.G -> 0xFF6BE07A.toInt(); Cv.B -> 0xFF6F9BFF.toInt(); else -> 0xFFF0F0F0.toInt() }
    override fun onDraw(c: Canvas) {
        p.style = Paint.Style.FILL; p.shader = null; p.color = 0xFF161616.toInt(); c.drawRect(m, m, width - m, height - m, p)
        if (kind.cyclic) { p.shader = LinearGradient(m, 0f, width - m, 0f, IntArray(13) { Color.HSVToColor(110, floatArrayOf(it * 30f % 360, .85f, .75f)) }, null, Shader.TileMode.CLAMP); c.drawRect(m, m, width - m, height - m, p); p.shader = null }
        else if (kind == Cv.LUM_SAT) { p.shader = LinearGradient(m, 0f, width - m, 0f, 0xFF050505.toInt(), 0xFF909090.toInt(), Shader.TileMode.CLAMP); c.drawRect(m, m, width - m, height - m, p); p.shader = null } else if (kind.flat) { p.shader = LinearGradient(m, 0f, width - m, 0f, 0xFF404040.toInt(), 0xFF904040.toInt(), Shader.TileMode.CLAMP); c.drawRect(m, m, width - m, height - m, p); p.shader = null }
        hist?.let { h -> if (!kind.flat) { val n = h.size / 3; val k = when (kind) { Cv.G -> 1; Cv.B -> 2; else -> 0 }; val g = (0 until n).map { i -> if (kind == Cv.Y) (h[i] + h[n + i] + h[2 * n + i]) / 3 else h[k * n + i] }; val t = max(1, g.drop(1).dropLast(1).maxOrNull() ?: 1).toFloat(); p.color = Theme.alpha(colour(), 40); for (i in 0 until n) { val y = min(1f, Math.sqrt((g[i] / t).toDouble()).toFloat()) * .85f; c.drawRect(sx(i / n.toFloat()), sy(y), sx((i + 1f) / n), sy(0f), p) } } }
        p.color = 0x28FFFFFF; p.strokeWidth = 1f; for (i in 1..3) { c.drawLine(sx(i / 4f), m, sx(i / 4f), height - m, p); c.drawLine(m, sy(i / 4f), width - m, sy(i / 4f), p) }
        val s = if (pts.isEmpty()) null else Spline(pts, kind.cyclic); val path = Path(); val n = 120; for (i in 0..n) { val x = i / n.toFloat(); val y = (s?.at(x) ?: if (kind.flat) .5f else x).coerceIn(0f, 1f); if (i == 0) path.moveTo(sx(x), sy(y)) else path.lineTo(sx(x), sy(y)) }
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(2f); p.color = colour(); c.drawPath(path, p)
        for (q in marks) { val x = along(q).coerceIn(0f, 1f); val y = (s?.at(x) ?: if (kind.flat) .5f else x).coerceIn(0f, 1f); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1f); p.color = Theme.alpha(Marks.COLOURS[q.n % Marks.MAX], 150); c.drawLine(sx(x), m, sx(x), height - m, p); Marks.ring(c, sx(x), sy(y), q.n, dp(5f)) }
        p.style = Paint.Style.FILL; pts.forEachIndexed { i, q -> p.color = if (i == at) Theme.accent else Color.WHITE; c.drawCircle(sx(q[0]), sy(q[1]), dp(if (i == at) 7f else 5f), p); p.color = 0xFF161616.toInt(); c.drawCircle(sx(q[0]), sy(q[1]), dp(2.2f), p) }
    }
    /** A tone curve needs its ends before the first own point. */
    private fun ends() { if (pts.isEmpty() && !kind.flat) { pts.add(floatArrayOf(0f, 0f)); pts.add(floatArrayOf(1f, 1f)) } else if (pts.isEmpty() && !kind.cyclic) { pts.add(floatArrayOf(0f, .5f)); pts.add(floatArrayOf(1f, .5f)) } else if (pts.isEmpty()) for (i in 0..5) pts.add(floatArrayOf(i / 6f, .5f)) }
    /** Removes all points when the curve changes nothing. */
    private fun clean() { val d = Spline(pts, kind.cyclic); if ((0..20).all { val x = it / 20f; abs(d.at(x) - if (kind.flat) .5f else x) < 1e-3f }) pts.clear() }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent.requestDisallowInterceptTouchEvent(true); dx = e.x; dy = e.y; moved = false; fresh = false; at = pts.indices.filter { hypot(sx(pts[it][0]) - e.x, sy(pts[it][1]) - e.y) < dp(26f) }.minByOrNull { hypot(sx(pts[it][0]) - e.x, sy(pts[it][1]) - e.y) } ?: -1
                if (at < 0) { ends(); val x = ux(e.x); val near = pts.indices.firstOrNull { abs(pts[it][0] - x) < .035f }; if (near != null) at = near else { val y = Spline(pts, kind.cyclic).at(x); val q = floatArrayOf(x, y); pts.add(q); pts.sortBy { it[0] }; at = pts.indexOf(q); fresh = true } }; invalidate() }
            MotionEvent.ACTION_MOVE -> { if (!moved && hypot(e.x - dx, e.y - dy) > dp(5f)) moved = true; if (moved && at in pts.indices) { val end = !kind.cyclic && (at == 0 || at == pts.size - 1); val lo = if (at > 0) pts[at - 1][0] + .01f else 0f; val hi = if (at < pts.size - 1) pts[at + 1][0] - .01f else 1f; pts[at][0] = if (end && kind.flat) pts[at][0] else ux(e.x).coerceIn(lo, max(lo, hi)); pts[at][1] = uy(e.y); onChange?.invoke(); invalidate() } }
            MotionEvent.ACTION_UP -> { val inner = kind.cyclic || at in 1 until pts.size - 1; if (moved && inner && (e.y < -dp(30f) || e.y > height + dp(30f))) { pts.removeAt(at); at = -1; onChange?.invoke() } else if (!moved && taps.up(e, dp(30f)) && at >= 0) { if (inner) pts.removeAt(at) else pts[at][1] = if (kind.flat) .5f else pts[at][0]; at = -1; buzz(HapticFeedbackConstants.CONFIRM); onChange?.invoke() }; clean(); onChange?.invoke(); onDone?.invoke(); invalidate() }
            MotionEvent.ACTION_CANCEL -> { onDone?.invoke(); invalidate() }
        }
        return true
    }
}

/**
 * The colour warper: all colours on a disc with a net of handles, turned like the vectorscope (a hue sits at the same angle on both;
 * saturation goes outwards). Moving a handle moves the colours around it; colours further away follow less.
 * Tools: choose several handles, move or rotate them, or push them with a soft brush.
 */
class WarpView(ctx: Context) : View(ctx) {
    /** What the finger does on the disc. */
    enum class Tool(val label: String) { SELECT("Select"), MOVE("Move"), PUSH("Push") }
    companion object {
        /** Chosen tool, "rotate around the centre" and brush size (share of the disc's radius), kept while the app runs. */
        var tool = Tool.MOVE; var rotate = false; var brush = .4f
        private const val N = 720; private const val TURN = 2 * Math.PI
        /** Angle on the vectorscope of each hue, counter-clockwise from the right, growing steadily. */
        private val angles: DoubleArray by lazy {
            val a = DoubleArray(N + 1); val hsv = floatArrayOf(0f, 1f, 1f)
            for (i in 0..N) { hsv[0] = 360f * (i % N) / N; val c = Color.HSVToColor(hsv); val r = Color.red(c) / 255.0; val g = Color.green(c) / 255.0; val b = Color.blue(c) / 255.0; val l = .2126 * r + .7152 * g + .0722 * b
                var v = Math.atan2((r - l) / 1.5748, (b - l) / 1.8556); if (i > 0) while (v < a[i - 1] - Math.PI) v += TURN; a[i] = v }
            a
        }
        /** Angle on the disc of a hue (0..1). */
        fun angle(h: Float): Double { val x = (h - kotlin.math.floor(h)) * N.toDouble(); val i = x.toInt().coerceIn(0, N - 1); return angles[i] + (angles[i + 1] - angles[i]) * (x - i) }
        /** Hue (0..1) at an angle of the disc. */
        fun hue(angle: Double): Float { var v = angle; while (v < angles[0]) v += TURN; while (v >= angles[0] + TURN) v -= TURN; var lo = 0; var hi = N
            while (hi - lo > 1) { val m = (lo + hi) / 2; if (angles[m] <= v) lo = m else hi = m }
            val span = angles[hi] - angles[lo]; return ((lo + if (span > 1e-9) (v - angles[lo]) / span else 0.0) / N).toFloat() }
    }
    var warp: ArrayList<FloatArray> = ArrayList(); var onChange: (() -> Unit)? = null; var onDone: (() -> Unit)? = null; /** The chosen points of the picture. */
    var marks: List<Mark> = emptyList(); set(v) { field = v; invalidate() }
    /** Colours of the picture, as hue and saturation */ var cloud: FloatArray? = null; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private var disc: Bitmap? = null; private var r = 0f; private var cx = 0f; private var cy = 0f
    private val handles = (0 until 12).flatMap { h -> listOf(.4f, .8f).map { floatArrayOf(h / 12f, it) } }
    private val chosen = HashSet<FloatArray>()
    private var at: FloatArray? = null; private var dx = 0f; private var dy = 0f; private var fx = 0f; private var fy = 0f; private var moved = false; private var down = false; private val taps = Taps()
    /** The handles being moved, where they were when the finger came down (disc units, y up) and how strongly they follow. */
    private var held: List<Triple<FloatArray, FloatArray, Float>> = emptyList()
    /** Shows the handles of a node. */
    fun show(l: ArrayList<FloatArray>) { warp = l; at = null; chosen.clear(); invalidate() }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { r = min(w, h) / 2f - dp(10f); cx = w / 2f; cy = h / 2f; val n = 160; val px = IntArray(n * n); for (y in 0 until n) for (x in 0 until n) { val a = (x - n / 2f) / (n / 2f); val b = (n / 2f - y) / (n / 2f); val s = hypot(a, b); if (s <= 1f) px[y * n + x] = Color.HSVToColor(150, floatArrayOf(hue(Math.atan2(b.toDouble(), a.toDouble())) * 360f % 360f, s, .72f)) }; disc = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888) }
    /** Place of a colour on the disc. */
    private fun pos(h: Float, s: Float): PointF { val a = angle(h); return PointF(cx + (Math.cos(a) * s * r).toFloat(), cy - (Math.sin(a) * s * r).toFloat()) }
    private fun entry(h: FloatArray) = warp.firstOrNull { it[0] == h[0] && it[1] == h[1] }
    /** Where a handle is now. */
    private fun now(h: FloatArray): PointF { val w = entry(h) ?: return pos(h[0], h[1]); return pos(h[0] + w[2], (h[1] * w[3]).coerceIn(0f, 1.15f)) }
    /** Puts a handle at a place given in disc units. */
    private fun place(h: FloatArray, x: Float, y: Float) {
        val s = hypot(x, y).coerceIn(.02f, 1.1f); var d = hue(Math.atan2(y.toDouble(), x.toDouble())) - h[0]; while (d > .5f) d -= 1; while (d < -.5f) d += 1
        val w = entry(h) ?: floatArrayOf(h[0], h[1], 0f, 1f, 0f).also { warp.add(it) }; w[2] = d.coerceIn(-.45f, .45f); w[3] = (s / h[1]).coerceIn(0f, 2f)
    }
    override fun onDraw(c: Canvas) {
        disc?.let { c.drawBitmap(it, null, RectF(cx - r, cy - r, cx + r, cy + r), p.apply { style = Paint.Style.FILL; color = Color.WHITE; isFilterBitmap = true }) }; cloud?.let { q -> p.color = 0x50FFFFFF; var i = 0; while (i + 1 < q.size) { val z = pos(q[i], q[i + 1]); c.drawCircle(z.x, z.y, dp(.9f), p); i += 2 } }
        p.strokeWidth = dp(1f); p.color = 0x70FFFFFF; val n = handles.map { now(it) }; for (k in 0 until 12) { val a = n[k * 2]; val b = n[k * 2 + 1]; val a2 = n[(k + 1) % 12 * 2]; val b2 = n[(k + 1) % 12 * 2 + 1]; c.drawLine(cx, cy, a.x, a.y, p); c.drawLine(a.x, a.y, b.x, b.y, p); c.drawLine(a.x, a.y, a2.x, a2.y, p); c.drawLine(b.x, b.y, b2.x, b2.y, p) }
        handles.forEachIndexed { i, h -> val z = n[i]; val on = entry(h) != null
            if (h in chosen) { p.color = Color.WHITE; c.drawCircle(z.x, z.y, dp(8.5f), p) }
            p.color = 0xFF101010.toInt(); c.drawCircle(z.x, z.y, dp(5.5f), p); p.color = if (h === at || on || h in chosen) Theme.accent else Color.WHITE; c.drawCircle(z.x, z.y, dp(4f), p) }
        for (q in marks) { val hsv = FloatArray(3); Color.RGBToHSV((q.r * 255).toInt(), (q.g * 255).toInt(), (q.b * 255).toInt(), hsv); val z = pos(hsv[0] / 360f, hsv[1]); Marks.ring(c, z.x, z.y, q.n, dp(5f)) }
        p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.5f); p.color = 0xE0FFFFFF.toInt()
        if (tool == Tool.PUSH) { val x = if (down) fx else cx; val y = if (down) fy else cy; c.drawCircle(x, y, brush * r, p); p.color = 0x70FFFFFF; c.drawCircle(x, y, brush * r * CORE, p) }
        if (tool == Tool.SELECT && down && moved) c.drawRect(min(dx, fx), min(dy, fy), maxOf(dx, fx), maxOf(dy, fy), p)
        p.style = Paint.Style.FILL
    }
    /** Share of the brush in which handles follow the finger fully. */
    private val CORE = .35f
    private fun nearest(x: Float, y: Float) = handles.minByOrNull { val z = now(it); hypot(z.x - x, z.y - y) }?.takeIf { val z = now(it); hypot(z.x - x, z.y - y) < dp(30f) }
    private fun unit(h: FloatArray): FloatArray { val z = now(h); return floatArrayOf((z.x - cx) / r, (cy - z.y) / r) }
    /** Which handles a drag takes along. */
    private fun grab(x: Float, y: Float) {
        held = when (tool) {
            Tool.SELECT -> emptyList()
            Tool.MOVE -> { val g = at
                val set: Collection<FloatArray> = if (g != null) { if (g in chosen) chosen else if (rotate && chosen.isNotEmpty()) chosen else listOf(g) } else if (chosen.isNotEmpty()) chosen else if (rotate) handles else emptyList()
                set.map { Triple(it, unit(it), 1f) } }
            Tool.PUSH -> handles.mapNotNull { h -> val z = now(h); val d = hypot(z.x - x, z.y - y) / (brush * r); if (d >= 1f) null else { val t = ((d - CORE) / (1 - CORE)).coerceIn(0f, 1f); Triple(h, unit(h), 1 - t * t * (3 - 2 * t)) } }
        }
    }
    /** Moves the held handles to follow the finger. */
    private fun drag(x: Float, y: Float) {
        val mx = (x - dx) / r; val my = (dy - y) / r
        if (held.isEmpty()) return
        if (tool == Tool.MOVE && rotate) { val turn = Math.atan2((cy - y).toDouble(), (x - cx).toDouble()) - Math.atan2((cy - dy).toDouble(), (dx - cx).toDouble())
            for ((h, v, _) in held) { val a = Math.atan2(v[1].toDouble(), v[0].toDouble()) + turn; val s = hypot(v[0], v[1]); place(h, (Math.cos(a) * s).toFloat(), (Math.sin(a) * s).toFloat()) } }
        else if (tool == Tool.MOVE && held.size == 1 && held[0].first === at) place(held[0].first, (x - cx) / r, (cy - y) / r)
        else for ((h, v, k) in held) place(h, v[0] + mx * k, v[1] + my * k)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                at = nearest(e.x, e.y); if (at == null && hypot(e.x - cx, e.y - cy) > r + dp(8f)) return false
                dx = e.x; dy = e.y; fx = e.x; fy = e.y; moved = false; down = true; grab(e.x, e.y); parent.requestDisallowInterceptTouchEvent(true); invalidate() }
            MotionEvent.ACTION_MOVE -> { fx = e.x; fy = e.y; if (!moved && hypot(e.x - dx, e.y - dy) > dp(5f)) moved = true
                if (moved && held.isNotEmpty()) { drag(e.x, e.y); onChange?.invoke() }; invalidate() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { val h = at; val up = e.actionMasked == MotionEvent.ACTION_UP; down = false
                if (tool == Tool.SELECT && up) { if (moved) handles.filter { val z = now(it); z.x >= min(dx, fx) && z.x <= maxOf(dx, fx) && z.y >= min(dy, fy) && z.y <= maxOf(dy, fy) }.forEach { chosen.add(it) } else if (h == null) chosen.clear() else if (!chosen.remove(h)) chosen.add(h) }
                else if (tool == Tool.MOVE && up && !moved && h != null && taps.up(e, dp(30f))) { warp.removeAll { it[0] == h[0] && it[1] == h[1] }; onChange?.invoke(); onDone?.invoke() }
                else if (moved && held.isNotEmpty()) { warp.removeAll { kotlin.math.abs(it[2]) < 1e-4f && kotlin.math.abs(it[3] - 1) < 1e-3f && it[4] == 0f }; onDone?.invoke() }
                at = null; held = emptyList(); invalidate() }
        }
        return true
    }
    /** Lets go of the chosen handles. */
    fun unselect() { chosen.clear(); invalidate() }
    /** The chosen handles are kept when the tool changes. */
    fun setTool(t: Tool) { tool = t; invalidate() }
}
