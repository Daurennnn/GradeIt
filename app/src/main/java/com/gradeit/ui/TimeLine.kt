package com.gradeit

import android.content.Context
import android.graphics.*
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.OverScroller
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Time line of a video. The white line stays in the middle and the film moves under it: drag or throw it, pinch for the scale, from the whole clip down to
 * single frames, double tap for near and far. The yellow edges are the in and out point. All times inside are in milliseconds.
 */
class TimeLine(ctx: Context) : View(ctx) {
    var us = 1L; var inUs = 0L; var outUs = 0L; var fps = 30f
    /** The moment under the white line. While a finger moves the film, the finger decides. */
    var ms = 0L; set(v) { field = v; if (!busy && abs(mid - v) >= 1.0) { mid = v.toDouble(); invalidate() } }
    var keys: List<Long> = emptyList(); set(v) { field = v; invalidate() }
    var onSeek: ((Long) -> Unit)? = null; var onTrim: (() -> Unit)? = null
    /** The finger takes over: a playing video has to stop. */
    var onGrab: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8E8E8E.toInt(); textSize = dp(8.5f); textAlign = Paint.Align.CENTER }
    private var mid = 0.0; private var scale = 0.0; private var part = 0; private var touched = false; private val roll = OverScroller(ctx); private val busy get() = touched || !roll.isFinished
    private val len get() = us / 1000.0; private val end get() = (if (outUs > 0) outUs else us) / 1000.0
    /** Pixels per millisecond: the whole clip, and one frame as wide as a finger can still aim at. */
    private val far get() = (width - dp(110f)).coerceAtLeast(dp(80f)) / max(1.0, len); private val near get() = max(far, dp(22f) * fps / 1000.0)
    private val frame get() = 1000.0 / max(1f, fps)
    /** Where a time is on the screen, and the other way round. */
    private fun at(m: Double) = (width / 2 + (m - mid) * scale).toFloat()
    /** The time at a place on the screen. */
    private fun time(x: Float) = mid + (x - width / 2) / scale

    override fun onSizeChanged(w: Int, h: Int, a: Int, b: Int) { scale = if (scale == 0.0) max(far, min(near, dp(26f) / 1000.0)) else scale.coerceIn(far, near) }

    // ---- small pictures of the film

    private val pics = object : android.util.LruCache<Long, Bitmap>(160) {}; private var film: Uri? = null; private var work: java.util.concurrent.ExecutorService? = null; private var shape = 16f / 9; @Volatile private var want: List<Long> = emptyList(); @Volatile private var running = false
    /** Sets the video the small pictures come from, and its shape. */
    fun source(u: Uri, w: Int, h: Int) { film = u; shape = (w.toFloat() / max(1, h)).coerceIn(.45f, 2.4f) }
    /** Fetches missing pictures on a thread of its own, those needed now first. */
    private fun fetch() { val u = film ?: return; if (running || want.isEmpty() || !isAttachedToWindow) return; val ex = work ?: Executors.newSingleThreadExecutor { r -> Thread(r, "gradeit-film").apply { priority = Thread.MIN_PRIORITY } }.also { work = it }; running = true; val h = dp(30f).toInt(); val w = (h * shape).toInt().coerceAtLeast(8)
        ex.execute { val r = MediaMetadataRetriever(); try { r.setDataSource(context, u); while (!Thread.currentThread().isInterrupted) { val q = want.firstOrNull { pics.get(it) == null } ?: break; pics.put(q, r.getScaledFrameAtTime(q * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, w, h) ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)); postInvalidate() } } catch (e: Throwable) { film = null } finally { runCatching { r.release() }; running = false } } }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); want = emptyList(); work?.shutdownNow(); work = null }

    override fun onDraw(c: Canvas) { if (scale == 0.0) return; val top = dp(13f); val low = height - dp(5f); val h = low - top; val a = at(0.0); val z = at(len)
        p.style = Paint.Style.FILL; p.color = 0xFF1C1C1C.toInt(); c.drawRect(a, top, z, low, p)
        // Film: pictures at round times, so that they stay the same while the film moves.
        val tile = h * shape; var step = 500.0; while (step * scale < tile) step *= 2; val need = ArrayList<Long>(); c.save(); c.clipRect(max(0f, a), top, min(width.toFloat(), z), low)
        var q = floor(max(0.0, time(0f)) / step).toLong(); while (q * step < min(len, time(width.toFloat()))) { val key = (q * step).toLong(); val b = pics.get(key); if (b == null) need.add(key) else { p.color = Color.WHITE; var x = at(q * step); val to = at((q + 1) * step); c.save(); c.clipRect(x, top, to, low); while (x < to) { if (x + tile > 0 && x < width) c.drawBitmap(b, null, RectF(x, top, x + tile, low), p); x += tile }; c.restore() }; q++ }
        c.restore(); want = need.sortedBy { abs(it - mid) }; fetch()
        // What isn't exported is dark.
        val i = at(inUs / 1000.0); val o = at(end); p.color = 0xB0000000.toInt(); if (i > a) c.drawRect(a, top, i, low, p); if (o < z) c.drawRect(o, top, z, low, p)
        // Ruler: times, or single frames when they are wide enough.
        val f = frame * scale; if (f > dp(5f)) { p.color = 0xFF6A6A6A.toInt(); var n = max(0L, floor(time(0f) / frame).toLong()); while (n * frame <= min(len, time(width.toFloat()))) { val x = at(n * frame); c.drawRect(x, top - dp(3f), x + 1, top, p); n++ } }
        val s = STEPS.firstOrNull { it * scale >= dp(52f) } ?: STEPS.last(); var n = max(0L, floor(time(0f) / s).toLong()); while (n * s <= min(len, time(width.toFloat()))) { val x = at(n * s); val m = (n * s).toLong(); c.drawText(if (s < 1000) "%d:%02d.%d".format(m / 60000, m / 1000 % 60, m % 1000 / 100) else if (len >= 3_600_000) "%d:%02d:%02d".format(m / 3_600_000, m / 60000 % 60, m / 1000 % 60) else "%d:%02d".format(m / 60000, m / 1000 % 60), x, dp(8.5f), t); p.color = 0xFF8A8A8A.toInt(); c.drawRect(x, top - dp(4f), x + dp(1f), top, p); n++ }
        val cut = inUs > 0 || outUs in 1 until us; p.color = if (cut || part > 0) Theme.accent else 0xFF9A9A9A.toInt(); val g = dp(5f); c.drawRoundRect(i - g, top - dp(1f), i, low + dp(1f), dp(2f), dp(2f), p); c.drawRoundRect(o, top - dp(1f), o + g, low + dp(1f), dp(2f), dp(2f), p); if (cut) { c.drawRect(i, top - dp(1f), o, top, p); c.drawRect(i, low, o, low + dp(1f), p) }
        p.color = Theme.soft; for (k in keys) { val x = at(k.toDouble()); if (x < 0 || x > width) continue; c.save(); c.rotate(45f, x, low - dp(5f)); c.drawRect(x - dp(3f), low - dp(8f), x + dp(3f), low - dp(2f), p); c.restore() }
        // Where this part is in the whole clip, only when not all of it is visible.
        if (scale > far * 1.05) { p.color = 0xFF2C2C2C.toInt(); c.drawRect(0f, height - dp(2f), width.toFloat(), height.toFloat(), p); p.color = 0xFF9A9A9A.toInt(); val l = (time(0f) / len).coerceIn(0.0, 1.0) * width; val r = (time(width.toFloat()) / len).coerceIn(0.0, 1.0) * width; c.drawRect(l.toFloat(), height - dp(2f), max(r, l + dp(4f)).toFloat(), height.toFloat(), p) }
        p.color = 0x90000000.toInt(); val x = width / 2f; c.drawRect(x - dp(2f), dp(10f), x + dp(2f), low + dp(2f), p); p.color = Color.WHITE; c.drawRect(x - dp(1f), dp(10f), x + dp(1f), low + dp(2f), p) }

    // ---- fingers

    /** Moves to a time and tells the picture, with a click per frame when frames are wide. */
    private fun go(m: Double) { val was = floor(mid / frame); mid = m.coerceIn(0.0, len); val now = floor(mid / frame); invalidate(); if (mid.roundToLong() != ms) { ms = mid.roundToLong(); onSeek?.invoke(ms); if (now != was && frame * scale > dp(9f)) buzz(HapticFeedbackConstants.CLOCK_TICK) } }
    /** At rest the line stands on a whole frame, when frames can be told apart. */
    private fun rest() { if (frame * scale > dp(3f)) go((mid / frame).roundToLong() * frame) }
    private val pinch = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() { override fun onScale(d: ScaleGestureDetector): Boolean { scale = (scale * d.scaleFactor).coerceIn(far, near); invalidate(); return true } }).apply { isQuickScaleEnabled = false }
    private val taps = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(a: MotionEvent?, b: MotionEvent, dx: Float, dy: Float): Boolean { if (part == 0 && !pinch.isInProgress && b.pointerCount == 1) go(mid + dx / scale); return true }
        override fun onFling(a: MotionEvent?, b: MotionEvent, vx: Float, vy: Float): Boolean { if (part == 0 && b.pointerCount == 1) { val k = FAR / 2; from = mid; roll.fling(k, 0, -vx.toInt(), 0, max(0, k - (mid * scale).coerceAtMost(k.toDouble()).toInt()), min(FAR.toLong(), k + ((len - mid) * scale).toLong()).toInt(), 0, 0); postInvalidateOnAnimation() }; return true }
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean { glide(time(e.x)); return true }
        override fun onDoubleTap(e: MotionEvent): Boolean { val to = if (scale > far * 1.5) far else min(near, max(far * 4, dp(8f) * fps / 1000.0)); val s0 = scale; android.animation.ValueAnimator.ofFloat(0f, 1f).apply { duration = 220; addUpdateListener { val k = it.animatedValue as Float; scale = exp(ln(s0) + (ln(to) - ln(s0)) * k); invalidate() } }.start(); return true }
    })
    private var from = 0.0
    /** Moves smoothly to a time. */
    private fun glide(m: Double) { from = mid; val d = ((m.coerceIn(0.0, len) - mid) * scale).toInt(); roll.startScroll(FAR / 2, 0, d, 0, 260); postInvalidateOnAnimation() }
    override fun computeScroll() { if (roll.computeScrollOffset()) { go(from + (roll.currX - FAR / 2) / scale); if (roll.isFinished) rest() else postInvalidateOnAnimation() } }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent.requestDisallowInterceptTouchEvent(true); roll.forceFinished(true); touched = true; onGrab?.invoke(); val i = at(inUs / 1000.0) - dp(3f); val o = at(end) + dp(3f); part = if (abs(e.x - i) < dp(15f) && abs(e.x - i) <= abs(e.x - o)) 1 else if (abs(e.x - o) < dp(15f)) 2 else 0; invalidate() }
            MotionEvent.ACTION_MOVE -> if (part > 0 && e.pointerCount == 1 && abs(e.x - (downAt ?: e.x.also { downAt = it })) > dp(4f)) trim(e.x)
            MotionEvent.ACTION_POINTER_DOWN -> { if (part > 0 && trimmed) onTrim?.invoke(); part = 0; trimmed = false }
        }
        pinch.onTouchEvent(e); taps.onTouchEvent(e)
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) { touched = false; downAt = null; if (trimmed) { onTrim?.invoke(); glide(if (part == 1) inUs / 1000.0 else end) } else if (roll.isFinished) rest(); part = 0; trimmed = false; invalidate() }
        return true
    }
    private var downAt: Float? = null; private var trimmed = false
    /** Moves the in or out point under the finger. The film stands still meanwhile; the picture shows the new edge. */
    private fun trim(x: Float) { val u = ((time(x) / frame).roundToLong() * frame * 1000).toLong().coerceIn(0, us); trimmed = true; val least = min(100_000L, us / 2)
        if (part == 1) inUs = min(u, (end * 1000).toLong() - least).coerceAtLeast(0) else { outUs = max(u, inUs + least).coerceAtMost(us); if (outUs >= us) outUs = 0 }
        onSeek?.invoke(((if (part == 1) inUs else (end * 1000).toLong()) / 1000)); invalidate() }
    private companion object {
        /** Distances between the times of the ruler. */
        val STEPS = doubleArrayOf(100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10_000.0, 15_000.0, 30_000.0, 60_000.0, 120_000.0, 300_000.0, 600_000.0, 1_800_000.0, 3_600_000.0)
        /** Range of the scroller; it starts in the middle. */
        const val FAR = 2_000_000
    }
}
