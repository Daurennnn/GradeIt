package com.gradeit

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min

/** One to four scopes side by side. Tap a scope to choose another kind; the numbers are computed on a thread of their own, always from the newest picture. */
class ScopeView(ctx: Context) : View(ctx) {
    var kinds: List<Scope> = listOf(Scope.WAVE, Scope.VECTOR); set(v) { field = v; pics = arrayOfNulls(4); again() }
    var zoom = false; set(v) { field = v; again() }
    var onPick: ((Int) -> Unit)? = null
    /** The + at the right edge, there while fewer than four scopes are shown. */
    var onAdd: (() -> Unit)? = null
    /** Someone tapped one of the two triangles of the histogram: true = the dark one. */
    var onClip: ((Boolean) -> Unit)? = null
    /** Special view of the picture: 4 = both warnings, 5 = dark, 6 = bright. */
    var warn = 0; set(v) { if (field != v) { field = v; invalidate() } }
    /** Whether the last picture has at least one spot in a thousand without any detail: dark, bright. */
    private var lost = booleanArrayOf(false, false)
    /** Width of the strip at the right edge with + and Hide. */
    private val plus get() = dp(36f)
    private val adds get() = kinds.size < 4
    /** Hides all scopes at once; the same set comes back. */
    var onHide: (() -> Unit)? = null
    /** Counts of the last picture for the curve editor: red, green, blue, 64 steps each. */
    var onHist: ((IntArray) -> Unit)? = null
    private var pics = arrayOfNulls<Bitmap>(4); private val work = Executors.newSingleThreadExecutor { r -> Thread(r, "gradeit-scopes") }; private var last: Triple<IntArray, Int, Int>? = null; @Volatile private var waiting = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x90FFFFFF.toInt(); textSize = dp(8.5f) }; private val tc = Paint(t).apply { textAlign = Paint.Align.CENTER }
    /** Area of scope number [i]. */
    private fun box(i: Int): RectF { val g = dp(3f); val n = kinds.size; val cols = if (height > width * 1.1f && n > 1) 1 else if (n == 4 && height > width * .5f) 2 else n; val rows = (n + cols - 1) / cols; val w = (width - plus - g * (cols + 1)) / cols; val h = (height - g * (rows + 1)) / rows; val x = g + (i % cols) * (w + g); val y = g + (i / cols) * (h + g); return RectF(x, y, x + w, y + h) }

    /** The chosen points with their colours in the present picture. */
    var marks: List<Mark> = emptyList(); set(v) { field = v; invalidate() }
    /** Their places across the picture (0..1), for the waveforms. */
    var marksX: List<Float> = emptyList()
    /** Takes a new small copy of the picture. */
    fun feed(px: IntArray, w: Int, h: Int) { last = Triple(px, w, h); again() }
    /** Counts again on the background thread; skips pictures while it is still busy. */
    private fun again() { if (waiting || width == 0 || work.isShutdown) return; waiting = true; val ks = kinds; val sizes = ks.indices.map { box(it) }; val z = if (zoom) 2 else 1
        work.execute { waiting = false; val (px, w, h) = last ?: return@execute
            val r = ks.mapIndexed { i, k -> val b = sizes[i]; val bw = (b.width() / 2).toInt().coerceIn(16, 420); val bh = (b.height() / 2).toInt().coerceIn(16, 256); Bitmap.createBitmap(ScopeMath.make(k, px, w, h, bw, bh, z), bw, bh, Bitmap.Config.ARGB_8888) }
            val c = IntArray(192); for (q in px) { c[(q shr 18) and 63]++; c[64 + ((q shr 10) and 63)]++; c[128 + ((q shr 2) and 63)]++ }
            var lo = 0; var hi = 0; for (q in px) { val a = q shr 16 and 255; val g = q shr 8 and 255; val b = q and 255; if (max(a, max(g, b)) <= 1) lo++; if (max(a, max(g, b)) >= 254) hi++ }; val none = booleanArrayOf(lo * 1000L > px.size, hi * 1000L > px.size)
            post { lost = none; if (ks === kinds) { r.forEachIndexed { i, b -> pics[i] = b }; invalidate() }; onHist?.invoke(c) } } }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { post { again() } }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); work.shutdown() }

    override fun onDraw(c: Canvas) { for ((i, k) in kinds.withIndex()) { val b = box(i); p.style = Paint.Style.FILL; p.color = 0xFF0C0C0C.toInt(); c.drawRect(b, p); c.save(); c.clipRect(b); pics[i]?.let { p.color = Color.WHITE; p.isFilterBitmap = true; c.drawBitmap(it, null, b, p) }; scale(c, k, b); points(c, k, b, marksX); c.restore(); c.drawText(k.label + if (k == Scope.VECTOR && zoom) " 2×" else "", b.left + dp(if (k == Scope.HISTOGRAM) 24f else 4f), b.top + dp(10f), t); if (k == Scope.HISTOGRAM) for (d in listOf(true, false)) corner(c, b, d) }
        val x = width - plus / 2; if (adds) { val y = height * .3f; val s = dp(6f); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.8f); p.color = Theme.accent; c.drawLine(x - s, y, x + s, y, p); c.drawLine(x, y - s, x, y + s, p) }
        c.drawText("Hide", x, height * (if (adds) .78f else .5f) + dp(3.5f), Paint(tc).apply { textSize = dp(11f); color = Theme.accent }) }
    /** Triangle for clipping in a corner of the histogram: filled when something is clipped, framed while the picture shows where. */
    private fun corner(c: Canvas, b: RectF, dark: Boolean) { val x = if (dark) b.left + dp(12f) else b.right - dp(12f); val y = b.top + dp(12f); val s = dp(5f); val on = warn == 4 || warn == (if (dark) 5 else 6); val col = if (dark) 0xFF4F86FF.toInt() else 0xFFFF4A40.toInt()
        val q = Path(); q.moveTo(x, y - s); q.lineTo(x + s * 1.1f, y + s * .8f); q.lineTo(x - s * 1.1f, y + s * .8f); q.close(); if (on) { p.style = Paint.Style.FILL; p.color = 0x40FFFFFF; c.drawRect(x - dp(9f), y - dp(9f), x + dp(9f), y + dp(9f), p); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1.2f); p.color = Color.WHITE; c.drawRect(x - dp(9f), y - dp(9f), x + dp(9f), y + dp(9f), p) }
        val full = lost[if (dark) 0 else 1]; p.style = if (full) Paint.Style.FILL else Paint.Style.STROKE; p.strokeWidth = dp(1.2f); p.color = if (full) col else 0xFF8A8A8A.toInt(); c.drawPath(q, p) }
    /** Where the chosen points lie on scope [k] in [b]. */
    private fun points(c: Canvas, k: Scope, b: RectF, pointsX: List<Float>) {
        val rad = dp(3.5f); fun up(v: Float) = b.bottom - b.height() * v.coerceIn(0f, 1f)
        fun across(v: Float) = b.left + b.width() * v.coerceIn(0f, 1f)
        marks.forEachIndexed { j, m -> val x = pointsX.getOrElse(j) { .5f }; val luma = .2126f * m.r + .7152f * m.g + .0722f * m.b
            when (k) {
                Scope.WAVE -> Marks.ring(c, across(x), up(luma), m.n, rad)
                Scope.WAVE_RGB -> for (v in floatArrayOf(m.r, m.g, m.b)) Marks.ring(c, across(x), up(v), m.n, rad)
                Scope.PARADE, Scope.PARADE_YCC -> { val v = if (k == Scope.PARADE) floatArrayOf(m.r, m.g, m.b) else floatArrayOf(luma, .5f + (m.b - luma) / 1.8556f, .5f + (m.r - luma) / 1.5748f); for (i in 0..2) Marks.ring(c, across((i + x) / 3), up(v[i]), m.n, rad) }
                Scope.VECTOR -> { val s = min(b.width(), b.height()) * .5f * .9f * (if (zoom) 2 else 1); Marks.ring(c, b.centerX() + (m.b - luma) / 1.8556f * 2 * s, b.centerY() - (m.r - luma) / 1.5748f * 2 * s, m.n, rad) }
                Scope.HISTOGRAM -> for ((i, v) in floatArrayOf(m.r, m.g, m.b).withIndex()) { val at = across(v); p.style = Paint.Style.STROKE; p.strokeWidth = dp(1f); p.color = intArrayOf(0xFFFF6B6B.toInt(), 0xFF6BE07A.toInt(), 0xFF6F9BFF.toInt())[i]; c.drawLine(at, b.top + dp(14f), at, b.bottom, p); Marks.ring(c, at, b.top + dp(18f) + i * dp(10f), m.n, rad) }
                Scope.CIE -> { val lr = Curve.G24.decode(m.r.toDouble()); val lg = Curve.G24.decode(m.g.toDouble()); val lb = Curve.G24.decode(m.b.toDouble()); val t = Gamut.REC709.toXyz; val xyz = DoubleArray(3) { i -> t[3 * i] * lr + t[3 * i + 1] * lg + t[3 * i + 2] * lb }; val s = xyz[0] + xyz[1] + xyz[2]
                    if (s > 1e-5) { val (i, q) = ScopeMath.cie(xyz[0] / s, xyz[1] / s, 1000, (1000 * b.height() / b.width()).toInt()); Marks.ring(c, b.left + i / 1000f * b.width(), b.top + q / 1000f * b.width(), m.n, rad) } }
            } }
    }
    /** Lines and marks. */
    private fun scale(c: Canvas, k: Scope, b: RectF) { p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0x38FFFFFF
        when (k) {
            Scope.WAVE, Scope.WAVE_RGB, Scope.PARADE, Scope.PARADE_YCC -> { for (q in 0..4) { val y = b.bottom - b.height() * q / 4; c.drawLine(b.left, y, b.right, y, p); if (q in 1..3) c.drawText("${q * 25}", b.right - dp(14f), y - dp(1f), t) }; if (k == Scope.PARADE || k == Scope.PARADE_YCC) for (q in 1..2) c.drawLine(b.left + b.width() * q / 3, b.top, b.left + b.width() * q / 3, b.bottom, p) }
            Scope.HISTOGRAM -> for (q in 1..3) c.drawLine(b.left + b.width() * q / 4, b.top, b.left + b.width() * q / 4, b.bottom, p)
            Scope.VECTOR -> { val r = min(b.width(), b.height()) / 2 * .9f; val cx = b.centerX(); val cy = b.centerY(); val z = if (zoom) 2f else 1f; c.drawCircle(cx, cy, r, p); c.drawCircle(cx, cy, r / 2, p); c.drawLine(cx - r, cy, cx + r, cy, p); c.drawLine(cx, cy - r, cx, cy + r, p)
                for ((n, v) in listOf("R" to 0xFF0000, "Y" to 0xFFFF00, "G" to 0x00FF00, "C" to 0x00FFFF, "B" to 0x0000FF, "M" to 0xFF00FF)) { val rr = .75f * (v shr 16 and 255) / 255f; val g = .75f * (v shr 8 and 255) / 255f; val bl = .75f * (v and 255) / 255f; val l = .2126f * rr + .7152f * g + .0722f * bl; val x = cx + (bl - l) / 1.8556f * 2 * r * z; val y = cy - (rr - l) / 1.5748f * 2 * r * z; if (!b.contains(x, y)) continue; p.color = 0xFF000000.toInt() or v; val s = dp(3.5f); c.drawRect(x - s, y - s, x + s, y + s, p); c.drawText(n, x, y - dp(5f), tc) }
                p.color = 0x90FFD9B0.toInt(); c.drawLine(cx, cy, cx - .545f * r, cy - .839f * r, p) }
            Scope.CIE -> { fun at(x: Float, y: Float): PointF { val (i, j) = ScopeMath.cie(x.toDouble(), y.toDouble(), 1000, (1000 * b.height() / b.width()).toInt()); return PointF(b.left + i / 1000f * b.width(), b.top + j / 1000f * b.width()) }; val q = Path(); for (i in 0 until ScopeMath.LOCUS.size / 2) { val z = at(ScopeMath.LOCUS[2 * i], ScopeMath.LOCUS[2 * i + 1]); if (i == 0) q.moveTo(z.x, z.y) else q.lineTo(z.x, z.y) }; q.close(); p.color = 0x80FFFFFF.toInt(); c.drawPath(q, p)
                for ((g, co) in listOf(Gamut.REC709 to 0xFFFFD54F.toInt(), Gamut.REC2020 to 0x8080C0FF.toInt())) { val z = (0..2).map { at(g.xy[2 * it].toFloat(), g.xy[2 * it + 1].toFloat()) }; p.color = co; for (i in 0..2) c.drawLine(z[i].x, z[i].y, z[(i + 1) % 3].x, z[(i + 1) % 3].y, p) }; val w = at(.3127f, .329f); p.color = Color.WHITE; c.drawCircle(w.x, w.y, dp(2f), p) }
        } }
    private var hit = -1
    override fun onTouchEvent(e: MotionEvent): Boolean { when (e.actionMasked) { MotionEvent.ACTION_DOWN -> hit = kinds.indices.firstOrNull { box(it).contains(e.x, e.y) } ?: -1; MotionEvent.ACTION_UP -> if (hit < 0 && e.x > width - plus - dp(4f)) { if (adds && e.y < height * .55f) onAdd?.invoke() else onHide?.invoke() } else if (hit >= 0 && kinds[hit] == Scope.HISTOGRAM && box(hit).let { e.y < it.top + dp(32f) && (e.x < it.left + dp(28f) || e.x in it.right - dp(28f)..it.right) }) onClip?.invoke(e.x < box(hit).centerX()) else if (hit >= 0 && box(hit).contains(e.x, e.y)) onPick?.invoke(hit) }; return true }
}
