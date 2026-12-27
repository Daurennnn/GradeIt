package com.gradeit

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.opengl.GLES30.*
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Surface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Follows what lies inside a power window through a video. Every frame is made small and grey; about sixty points inside the window are searched in the
 * next frame, and the shift, size and turn that most of them agree on moves the window.
 */
class Tracking(private val ctx: Context, private val clip: Clip, private val win: Win, private val fromMs: Long, private val back: Boolean) {
    val cancel = Cancel(); private val main = Handler(Looper.getMainLooper())
    /** Starts on its own thread; [done] gets null or what went wrong. */
    fun start(progress: (Float) -> Unit, done: (String?) -> Unit) { Thread({ var err: String? = null; try { run(progress) } catch (e: Cancel.Stopped) {} catch (t: Throwable) { Crash.note("tracking", t); err = "Tracking failed: ${t.message}" }; main.post { done(err) } }, "gradeit-track").start() }

    /** Goes from frame to frame and adds up the movement. */
    private fun run(progress: (Float) -> Unit) {
        val span = if (back) fromMs - clip.inUs / 1000 else clip.end / 1000 - fromMs; if (span <= 0) return; val g = FrameWalker(ctx, clip); val start = win.at(fromMs); val base = lerpOrZero(fromMs); var pose = Pose(base[0], base[1], base[2], base[3]); var prev: Grey? = null; val path = java.util.TreeMap<Long, FloatArray>(); path[fromMs] = pose.arr(); var lost = 0
        g.walk(fromMs, back, cancel) { f, ms -> val p = prev; prev = f; if (p != null) { val w = current(pose); val m = move(p, f, w); if (m == null) { if (++lost > 8) return@walk false } else { lost = 0; pose = Pose(pose.x + m[0], pose.y + m[1], (pose.s * m[2]).coerceIn(.2f, 5f), pose.r + m[3]) }; path[ms] = pose.arr() }; progress((abs(ms - fromMs) / span.toFloat()).coerceIn(0f, 1f)); true }
        if (path.size > 2) main.post { val keep = if (back) win.track.tailMap(fromMs, false) else win.track.headMap(fromMs, false); val all = java.util.TreeMap(keep); all.putAll(path); win.track.clear(); win.track.putAll(all) }; if (start === win) Unit
    }
    /** Where an earlier track has left the window. */
    private fun lerpOrZero(ms: Long) = if (win.track.isEmpty()) floatArrayOf(0f, 0f, 1f, 0f) else lerp(win.track, ms)
    /** Position, size and turning. */
    private class Pose(val x: Float, val y: Float, val s: Float, val r: Float) { fun arr() = floatArrayOf(x, y, s, r) }
    /** The window at a position. */
    private fun current(p: Pose): Win { val w = win.copy(); w.track.clear(); w.track[0] = p.arr(); return w.at(0) }

    companion object {
        /** Shift x, y (shares of width and height), size factor, turn in degrees between two frames; null when too few points agree. */
        fun move(a: Grey, b: Grey, w: Win): FloatArray? {
            val asp = a.w / a.h.toFloat(); val rw = if (w.shape >= Shape.POLYGON) (w.pts.maxOfOrNull { abs(it[0]) } ?: .1f) else if (w.shape == Shape.GRADIENT) .3f else w.w; val rh = if (w.shape >= Shape.POLYGON) (w.pts.maxOfOrNull { abs(it[1]) } ?: .1f) else if (w.shape == Shape.GRADIENT) .3f else w.h
            val cx = w.x * a.w; val cy = w.y * a.h; val hx = max(6f, rw * a.h); val hy = max(6f, rh * a.h); val pts = ArrayList<FloatArray>(); val ang = Math.toRadians(w.rot.toDouble()); val ca = cos(ang).toFloat(); val sa = sin(ang).toFloat()
            // Corners first: points where the brightness changes in both directions can be found again.
            for (j in -7..7) for (i in -7..7) { val u = i / 7.5f; val v = j / 7.5f; if (w.shape == Shape.CIRCLE && u * u + v * v > 1) continue; val x = (cx + (u * hx * ca - v * hy * sa)).toInt(); val y = (cy + (u * hx * sa + v * hy * ca)).toInt(); if (x < 8 || y < 8 || x >= a.w - 8 || y >= a.h - 8) continue; var xx = 0f; var yy = 0f; var xy = 0f
                for (q in -3..3) for (p in -3..3) { val gx = a[x + p + 1, y + q] - a[x + p - 1, y + q]; val gy = a[x + p, y + q + 1] - a[x + p, y + q - 1]; xx += gx * gx; yy += gy * gy; xy += gx * gy }; val e = (xx + yy) / 2 - sqrt((xx - yy) * (xx - yy) / 4 + xy * xy); pts.add(floatArrayOf(x.toFloat(), y.toFloat(), e)) }
            pts.sortByDescending { it[2] }; val best = pts.take(60).filter { it[2] > .002f }; if (best.size < 5) return null
            val sm = ArrayList<FloatArray>(); val a2 = a.half(); val a4 = a2.half(); val b2 = b.half(); val b4 = b2.half()
            for (p in best) { var dx = 0f; var dy = 0f; var ok = true; for ((k, l) in listOf(4f to (a4 to b4), 2f to (a2 to b2), 1f to (a to b))) { val r = flow(l.first, l.second, p[0] / k, p[1] / k, dx / k, dy / k); if (r == null) { ok = false; break }; dx = r[0] * k; dy = r[1] * k }; if (ok) { val c = flow(b, a, p[0] + dx, p[1] + dy, -dx, -dy); if (c != null && abs(c[0] + dx) + abs(c[1] + dy) < 1.2f) sm.add(floatArrayOf(p[0], p[1], dx, dy)) } }      // there and back must lead to the same place
            if (sm.size < 4) return null; var set: List<FloatArray> = sm; var t = floatArrayOf(0f, 0f, 1f, 0f)
            repeat(4) { t = similar(set); val err = sm.map { q -> val e = apply(t, q[0], q[1]); val ex = e[0] - q[0] - q[2]; val ey = e[1] - q[1] - q[3]; sqrt(ex * ex + ey * ey) }; val lim = max(.6f, err.sorted()[err.size / 2] * 2.2f); set = sm.filterIndexed { i, _ -> err[i] <= lim }; if (set.size < 4) return null }
            val c = apply(t, cx, cy); val s = sqrt(t[2] * t[2] + t[3] * t[3]); if (asp <= 0f) return null; return floatArrayOf((c[0] - cx) / a.w, (c[1] - cy) / a.h, s, Math.toDegrees(kotlin.math.atan2(t[3], t[2]).toDouble()).toFloat())
        }
        private fun apply(t: FloatArray, x: Float, y: Float) = floatArrayOf(t[2] * x - t[3] * y + t[0], t[3] * x + t[2] * y + t[1])
        /** Shift, size and turn that fit the point pairs best (least squares). */
        private fun similar(l: List<FloatArray>): FloatArray { var mx = 0f; var my = 0f; var nx = 0f; var ny = 0f; for (q in l) { mx += q[0]; my += q[1]; nx += q[0] + q[2]; ny += q[1] + q[3] }; val n = l.size; mx /= n; my /= n; nx /= n; ny /= n; var a = 0f; var b = 0f; var d = 0f; for (q in l) { val x = q[0] - mx; val y = q[1] - my; val u = q[0] + q[2] - nx; val v = q[1] + q[3] - ny; a += x * u + y * v; b += x * v - y * u; d += x * x + y * y }; val c = if (d > 0) a / d else 1f; val s = if (d > 0) b / d else 0f; return floatArrayOf(nx - c * mx + s * my, ny - s * mx - c * my, c, s) }
        /** Lucas and Kanade: where the 11 × 11 pixels around (x, y) of [a] lie in [b], starting from a guess. */
        private fun flow(a: Grey, b: Grey, x: Float, y: Float, gx: Float, gy: Float): FloatArray? { val r = 5; if (x < r + 2 || y < r + 2 || x > a.w - r - 3 || y > a.h - r - 3) return null; var xx = 0f; var yy = 0f; var xy = 0f; val n = 2 * r + 1; val ix = FloatArray(n * n); val iy = FloatArray(n * n); val v = FloatArray(n * n); var k = 0
            for (j in -r..r) for (i in -r..r) { val px = x + i; val py = y + j; val dx = (a.at(px + 1, py) - a.at(px - 1, py)) / 2; val dy = (a.at(px, py + 1) - a.at(px, py - 1)) / 2; ix[k] = dx; iy[k] = dy; v[k] = a.at(px, py); xx += dx * dx; yy += dy * dy; xy += dx * dy; k++ }; val det = xx * yy - xy * xy; if (det < 1e-7f) return null; var u = gx; var w = gy
            repeat(12) { var ex = 0f; var ey = 0f; k = 0; if (x + u < r + 1 || y + w < r + 1 || x + u > b.w - r - 2 || y + w > b.h - r - 2) return null; for (j in -r..r) for (i in -r..r) { val e = v[k] - b.at(x + i + u, y + j + w); ex += e * ix[k]; ey += e * iy[k]; k++ }; val du = (yy * ex - xy * ey) / det; val dw = (xx * ey - xy * ex) / det; u += du; w += dw; if (abs(du) + abs(dw) < .02f) return floatArrayOf(u, w) }; return floatArrayOf(u, w) }
    }
}

/** A small grey picture, 0..1. */
class Grey(val w: Int, val h: Int, val v: FloatArray) { operator fun get(x: Int, y: Int) = v[y * w + x]
    /** Brightness between four points. */
    fun at(x: Float, y: Float): Float { val i = x.toInt().coerceIn(0, w - 2); val j = y.toInt().coerceIn(0, h - 2); val a = x - i; val b = y - j; val o = j * w + i; return (v[o] * (1 - a) + v[o + 1] * a) * (1 - b) + (v[o + w] * (1 - a) + v[o + w + 1] * a) * b }
    /** The picture at half size. */
    fun half(): Grey { val a = w / 2; val b = h / 2; return Grey(a, b, FloatArray(a * b) { val x = it % a * 2; val y = it / a * 2; (v[y * w + x] + v[y * w + x + 1] + v[(y + 1) * w + x] + v[(y + 1) * w + x + 1]) / 4 }) } }

/** Goes through a video frame by frame without the screen, forwards or backwards, and hands out small grey pictures. */
class FrameWalker(private val ctx: Context, private val c: Clip) {
    /** [f] gets the picture and its time in ms; false stops. */
    fun walk(fromMs: Long, back: Boolean, cancel: Cancel, f: (Grey, Long) -> Boolean) {
        val uri = Proxy.uri(ctx, c) ?: c.uri; val fd = if (uri.scheme == "file") android.os.ParcelFileDescriptor.open(java.io.File(uri.path!!), android.os.ParcelFileDescriptor.MODE_READ_ONLY) else ctx.contentResolver.openFileDescriptor(uri, "r")!!; val ex = MediaExtractor(); val th = HandlerThread("gradeit-walk").apply { start() }; val egl = Egl(); val pipe = Pipeline(ctx); var dec: MediaCodec? = null; val tex = Tex.external(); val st = SurfaceTexture(tex); val sf = Surface(st)
        try { ex.setDataSource(fd.fileDescriptor); val t = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }; ex.selectTrack(t); val fmt = ex.getTrackFormat(t); val lock = Object(); var got = false; st.setOnFrameAvailableListener({ synchronized(lock) { got = true; lock.notifyAll() } }, Handler(th.looper))
            val d = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!); dec = d; d.configure(fmt, sf, null, 0); d.start(); val (gw, gh) = c.geo.size(c.w, c.h); val k = 420f / max(gw, gh); val w = max(32, (gw * k).toInt()); val h = max(32, (gh * k).toInt()); val geo = c.geo.matrix(c.w, c.h); val mat = FloatArray(16); val flip = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f)
            fun grab(): Grey { synchronized(lock) { val end = System.currentTimeMillis() + 3000; while (!got) { val l = end - System.currentTimeMillis(); if (l <= 0) throw IllegalStateException("the video decoder has stopped"); lock.wait(l) } }; st.updateTexImage(); st.getTransformMatrix(mat); val a = FloatArray(16); android.opengl.Matrix.multiplyMM(a, 0, mat, 0, flip, 0); val q = FloatArray(16); android.opengl.Matrix.multiplyMM(q, 0, a, 0, geo, 0)
                val o = pipe.pool.get(w, h, GL_RGBA8); pipe.render(Frame(tex, true, q, gw, gh), Grade(), Input(), Look2(dither = 0f), w, h, o.fbo, w, h, false); val b = pipe.read(o); pipe.pool.give(o); return Grey(w, h, FloatArray(w * h) { i -> ((b.get(i * 4).toInt() and 255) * .3f + (b.get(i * 4 + 1).toInt() and 255) * .59f + (b.get(i * 4 + 2).toInt() and 255) * .11f) / 255f }) }
            /** Decodes from the key frame before [a] and hands out everything from a to b (µs). */
            fun part(a: Long, b: Long, out: (Grey, Long) -> Boolean): Boolean { ex.seekTo(a, MediaExtractor.SEEK_TO_PREVIOUS_SYNC); d.flush(); var inEnd = false; val i = MediaCodec.BufferInfo(); var idle = 0; while (true) { cancel.check(); if (!inEnd) { val x = d.dequeueInputBuffer(1000); if (x >= 0) { val n = ex.readSampleData(d.getInputBuffer(x)!!, 0); val ts = ex.sampleTime; if (n < 0 || ts > b + 300_000) { d.queueInputBuffer(x, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inEnd = true } else { d.queueInputBuffer(x, 0, n, ts, 0); ex.advance() } } }
                val o = d.dequeueOutputBuffer(i, 2000); if (o >= 0) { idle = 0; val end = i.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0; val use = i.size > 0 && i.presentationTimeUs in a..b; if (use) synchronized(lock) { got = false }; d.releaseOutputBuffer(o, use); if (use && !out(grab(), i.presentationTimeUs / 1000)) return false; if (end || i.presentationTimeUs > b) return true } else if (++idle > 2500) return false } }
            if (!back) part(fromMs * 1000 - 2000, c.end, f)
            else { var hi = fromMs * 1000 + 2000; while (hi > c.inUs) { val lo = max(c.inUs, hi - 700_000); val l = ArrayList<Pair<Grey, Long>>(); part(lo, hi) { g, t2 -> l.add(g to t2); true }; for ((g, t2) in l.asReversed()) if (!f(g, t2)) return; if (l.isEmpty() && lo == c.inUs) return; hi = lo - 1 } }
        } finally { runCatching { dec?.stop() }; dec?.release(); pipe.close(); st.release(); sf.release(); egl.close(); ex.release(); fd.close(); th.quitSafely() }
    }
}
