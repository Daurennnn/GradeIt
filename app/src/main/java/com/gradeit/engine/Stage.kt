package com.gradeit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The live preview. Owns the graphics thread, shows a photo or plays a video through the [Pipeline], and hands small copies of the result to the scopes.
 *
 * The screen thread only leaves copies of the settings here ([show]); drawing happens on the graphics thread, at most once per change, so dragging a
 * wheel never waits for the picture.
 */
class Stage(private val ctx: Context, private val l: Listener) {
    /** What the editor is told. */
    interface Listener {
        /** A small copy of the finished picture, for the scopes: ARGB. */
        fun onScope(px: IntArray, w: Int, h: Int)
        fun onReady(w: Int, h: Int); fun onTime(ms: Long, playing: Boolean); /** [lost] = there is no picture to show. */ fun onError(msg: String, lost: Boolean = false)
        /** How long a picture took and at which size it was made. */
        fun onSpeed(ms: Float, w: Int, h: Int)
    }
    private val thread = Crash.thread("gradeit-gl"); private val gl = Handler(thread.looper); private val main = Handler(Looper.getMainLooper())
    private var egl: Egl? = null; private var pipe: Pipeline? = null; private var win: EGLSurface? = null; private var winW = 0; private var winH = 0
    private var still = 0; private var ext = 0; private var st: SurfaceTexture? = null; private var surf: Surface? = null; private var player: MediaPlayer? = null; private var hasFrame = false
    private var clip: Clip? = null; private var srcW = 0; private var srcH = 0; private var stamp = 0

    // Copies of the settings, replaced as a whole.
    @Volatile private var grade = Grade(); @Volatile private var input = Input(); @Volatile private var geo = Geo(); @Volatile var look = Look2(); private set
    /** 0 automatic, 1 full, 2 half, 4 quarter of the preview's size. */
    @Volatile var quality = 0
    private var auto = 1; private var slow = 0; private var quick = 0
    @Volatile var scopes = true
    @Volatile var playing = false; private set
    @Volatile private var posMs = 0L
    private var frameNo = 0

    /** Runs something on the graphics thread; an error is shown, not fatal. */
    private fun run(f: () -> Unit) = gl.post { try { f() } catch (t: Throwable) { Crash.note("preview", t); main.post { l.onError(t.message ?: "the preview has failed") } } }
    /** Makes the graphics context when it is first needed. */
    private fun ready(): Pipeline { if (egl == null) { egl = Egl(); pipe = Pipeline(ctx) }; return pipe!! }

    // ---------------- from the screen ----------------

    /** The place on the screen to draw to, or null. */
    fun surface(s: SurfaceTexture?, w: Int, h: Int) = run { ready(); val e = egl!!; win?.let { e.drop(it) }; win = null; if (s != null) { win = e.window(Surface(s)); winW = w; winH = h; draw() } }
    /** The surface is about to go: waits until nothing draws to it any more. */
    fun surfaceGone() { val c = java.util.concurrent.CountDownLatch(1); gl.postAtFrontOfQueue { win?.let { e -> runCatching { egl!!.drop(e) } }; win = null; c.countDown() }; c.await(800, java.util.concurrent.TimeUnit.MILLISECONDS) }

    /** New settings: draws again as soon as the graphics thread is free, once for several changes in a row. */
    fun show(g: Grade, i: Input, q: Geo, k: Look2 = look) { grade = g.copy(); input = i.copy(); geo = q; look = k; request() }
    /** Another view of the same picture. */
    fun show(k: Look2) { look = k; request() }
    @Volatile private var asked = false
    /** Asks for one drawing, however many changes there were. */
    private fun request() { if (!asked) { asked = true; run { asked = false; draw() } } }

    /** Opens a clip. [proxy] = smaller stand-in for a video, used only for looking. */
    fun open(c: Clip, proxy: Uri?) { val my = ++stamp; run { closeSource(); clip = c; ready() }
        if (c.video) run { if (my == stamp) openVideo(c, proxy ?: c.uri, my) }
        else Thread { try {
            if (c.raw) { val p = RawPhoto.open(ctx, c.uri) { it.light(RAW) }; run { if (my == stamp) { upload(p); opened(p.w, p.h) } } }
            else { val b = Media.photo(ctx, c.uri, STILL); run { if (my == stamp) { still = tex(); GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); Tex.params(GL_TEXTURE_2D); opened(b.width, b.height) }; b.recycle() } }
        } catch (t: Throwable) { Crash.note("open ${c.name}", t); main.post { if (my == stamp) l.onError("Can't open ${c.name}: ${if (t is OutOfMemoryError) "not enough memory" else t.message}", true) } } }.start() }
    /** A new texture. */
    private fun tex(): Int { val a = IntArray(1); glGenTextures(1, a, 0); glBindTexture(GL_TEXTURE_2D, a[0]); return a[0] }
    /** Puts a developed RAW photo on the graphics chip. */
    private fun upload(p: Light) { still = tex(); val b = java.nio.ByteBuffer.allocateDirect(p.px.size * 2).order(java.nio.ByteOrder.nativeOrder()); b.asShortBuffer().put(p.px); glPixelStorei(GL_UNPACK_ALIGNMENT, 2); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, p.w, p.h, 0, GL_RGBA, GL_HALF_FLOAT, b); Tex.params(GL_TEXTURE_2D) }
    /** The first picture is there. */
    private fun opened(w: Int, h: Int) { srcW = w; srcH = h; hasFrame = true; main.post { l.onReady(w, h) }; draw() }

    /** Starts the player that puts video frames into a texture. */
    private fun openVideo(c: Clip, uri: Uri, my: Int) {
        ext = Tex.external(); val t = SurfaceTexture(ext); st = t; t.setOnFrameAvailableListener({ if (my == stamp) { hasFrame = true; frame() } }, gl); val s = Surface(t); surf = s; srcW = c.w; srcH = c.h
        val p = MediaPlayer(); player = p; p.setSurface(s)
        val cant = "This phone can't play this video" + if (c.tenBit) ": it has 10 bits per colour, which some phones only record" else ""
        p.setOnErrorListener { _, a, b -> main.post { l.onError("$cant ($a, $b)", true) }; true }
        p.setOnInfoListener { _, a, _ -> if (a == 805) main.post { l.onError(cant, true) }; false }          // 805 = the sound plays, the picture doesn't
        p.setOnSeekCompleteListener { run { seeking = false; val n = nextSeek; if (n >= 0) { nextSeek = -1; seekNow(n) } } }
        p.setOnCompletionListener { playing = false; main.post { l.onTime(c.us / 1000, false) } }
        p.setOnPreparedListener { run { if (my == stamp) { p.isLooping = false; seekNow(posMs); main.post { l.onReady(c.w, c.h) } } } }
        if (uri.scheme == "file") p.setDataSource(uri.path) else ctx.contentResolver.openFileDescriptor(uri, "r")!!.use { p.setDataSource(it.fileDescriptor) }
        p.prepareAsync()
    }
    /** Frees everything of the last clip. */
    private fun closeSource() { playing = false; hasFrame = false; seeking = false; nextSeek = -1; posMs = 0; player?.let { p -> runCatching { p.setSurface(null) }; p.release() }; player = null; surf?.release(); surf = null; st?.release(); st = null
        if (still != 0) glDeleteTextures(1, intArrayOf(still), 0); if (ext != 0) glDeleteTextures(1, intArrayOf(ext), 0); still = 0; ext = 0 }

    // ---- moving through a video: one seek at a time, always the newest wish
    private var seeking = false; private var nextSeek = -1L
    /** Goes to a moment. */
    fun seek(ms: Long) = run { posMs = ms; if (seeking) nextSeek = ms else seekNow(ms) }
    /** Tells the player; answers come in setOnSeekCompleteListener. */
    private fun seekNow(ms: Long) { val p = player ?: return; seeking = true; runCatching { p.seekTo(ms, MediaPlayer.SEEK_CLOSEST) }.onFailure { seeking = false } }
    /** Plays or stops. */
    fun play(on: Boolean) = run { val p = player ?: return@run; runCatching { if (on) { p.start(); playing = true } else { p.pause(); playing = false; posMs = p.currentPosition.toLong(); main.post { l.onTime(posMs, false) }; draw() } } }
    /** A new video frame has arrived. */
    private fun frame() { val t = st ?: return; t.updateTexImage(); val p = player; if (p != null && playing) { posMs = runCatching { p.currentPosition.toLong() }.getOrDefault(posMs); main.post { l.onTime(posMs, true) } }
        frameNo++; if (playing || !asked) draw() }

    // ---------------- drawing ----------------

    /** Size the nodes work at: as large as the preview needs, times the chosen quality. */
    private fun workSize(w: Int, h: Int): Pair<Int, Int> { val q = if (quality == 0) auto else quality; val zoom = 1 / min(look.crop[2], look.crop[3]); val need = max(winW, winH) * zoom / q; val k = min(1f, min(need, STILL.toFloat()) / max(w, h)); return max(2, (w * k).roundToInt()) to max(2, (h * k).roundToInt()) }

    /** The present picture with its turning and cropping. */
    private fun source(): Frame? { val c = clip ?: return null; if (!hasFrame) return null; val (w, h) = geo.size(srcW, srcH); val m = geo.matrix(srcW, srcH)
        if (!c.video) return Frame(still, false, m, w, h, 0, 1)
        val s = FloatArray(16); st!!.getTransformMatrix(s); val flip = FloatArray(16); android.opengl.Matrix.setIdentityM(flip, 0); flip[5] = -1f; flip[13] = 1f          // video textures count rows from the bottom
        val a = FloatArray(16); android.opengl.Matrix.multiplyMM(a, 0, s, 0, flip, 0); val b = FloatArray(16); android.opengl.Matrix.multiplyMM(b, 0, a, 0, m, 0); return Frame(ext, true, b, w, h, posMs, frameNo) }

    private var lastScope = 0L
    /** Draws the picture and, not too often, the scopes. */
    private fun draw() {
        val e = egl ?: return; val p = pipe ?: return; val f = source() ?: return; val s = win ?: return; val t0 = SystemClock.elapsedRealtimeNanos(); e.use(s); val (w, h) = workSize(f.w, f.h); val g = grade; val i = input; val k = look
        val src = p.input(f, i, w, h); val (pic, key) = if (k.bypass) src to null else p.nodes(src, g, i, f.ms, f.number, k.node)
        p.finish(pic, src, key, i, k, 0, winW, winH, true, ref); e.show(s)
        val now = SystemClock.elapsedRealtime(); if (scopes && now - lastScope > (if (playing) 110 else 45)) { lastScope = now; scope(p, pic, i, f) } else if (scopes && !playing) { gl.removeCallbacks(late); gl.postDelayed(late, 60) }
        if (pic !== src) p.pool.give(pic); p.pool.give(key); p.pool.give(src); p.pool.trim(max(w, winW), max(h, winH))
        val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6f; if (quality == 0 && playing) adapt(ms); main.post { l.onSpeed(ms, w, h) }
    }
    private val late = Runnable { runCatching { lastScope = 0; draw() } }
    /** Automatic quality: smaller when frames come too late, larger again when there is time to spare. */
    private fun adapt(ms: Float) { val budget = 1000f / (clip?.fps ?: 30f).coerceIn(15f, 60f); if (ms > budget * .95f) { quick = 0; if (++slow > 5 && auto < 4) { auto *= 2; slow = 0 } } else { slow = 0; if (ms < budget * .3f) { if (++quick > 90 && auto > 1) { auto /= 2; quick = 0 } } else quick = 0 } }

    /** The finished picture, small, without view aids, as numbers. */
    private fun scope(p: Pipeline, pic: Tex, i: Input, f: Frame) { val k = 256f / max(f.w, f.h); val w = max(8, (f.w * k).roundToInt()); val h = max(8, (f.h * k).roundToInt()); val t = p.pool.get(w, h, GL_RGBA8)
        p.finish(pic, null, null, i, Look2(dither = 0f), t.fbo, w, h, false); val b = p.read(t); p.pool.give(t); val px = IntArray(w * h); for (j in px.indices) px[j] = (0xFF shl 24) or ((b.get(j * 4).toInt() and 255) shl 16) or ((b.get(j * 4 + 1).toInt() and 255) shl 8) or (b.get(j * 4 + 2).toInt() and 255); l.onScope(px, w, h) }

    /** The picture as node [node] receives it, small, as numbers; the answer comes on the screen thread. */
    fun sample(node: Int, side: Int = 160, done: (Sample) -> Unit) = run { val p = pipe ?: return@run; val f = source() ?: return@run; win?.let { egl!!.use(it) }; val k = side.toFloat() / max(f.w, f.h); val w = max(8, (f.w * k).roundToInt()); val h = max(8, (f.h * k).roundToInt()); val src = p.input(f, input, w, h)
        val (pic, q) = p.nodes(src, grade, input, f.ms, 0, into = node); glBindFramebuffer(GL_FRAMEBUFFER, pic.fbo); val b = java.nio.ByteBuffer.allocateDirect(w * h * 16).order(java.nio.ByteOrder.nativeOrder()); glReadPixels(0, 0, w, h, GL_RGBA, GL_FLOAT, b); val a = b.asFloatBuffer()
        val s = Sample(FloatArray(w * h * 3) { a.get(it / 3 * 4 + it % 3) }, w, h); if (pic !== src) p.pool.give(pic); p.pool.give(q); p.pool.give(src); main.post { done(s) } }
    /** Colour around a point (0..1) as node [node] receives it. */
    fun pick(x: Float, y: Float, node: Int, done: (FloatArray) -> Unit) = sample(node, 512) { s -> val r = FloatArray(3); var n = 0; val cx = (x * s.w).toInt(); val cy = (y * s.h).toInt(); for (j in cy - 2..cy + 2) for (i in cx - 2..cx + 2) if (i in 0 until s.w && j in 0 until s.h) { for (c in 0..2) r[c] += s.rgb[(j * s.w + i) * 3 + c]; n++ }; if (n > 0) for (c in 0..2) r[c] /= n; done(r) }

    /** The graded picture as a bitmap at most [side] long, for thumbnails, stills and matching. */
    fun snapshot(side: Int, graded: Boolean = true, done: (Bitmap) -> Unit) = run { val p = pipe ?: return@run; val f = source() ?: return@run; if (win == null) egl!!.idle() else egl!!.use(win!!); val b = Shots.make(p, f, if (graded) grade else Grade(), input, side); main.post { done(b) } }
    private var ref: Tex? = null
    /** Picture of another clip to compare with, or null. */
    fun reference(b: Bitmap?) = run { ready(); ref?.free(); ref = null; if (b != null) { val c = b.copy(Bitmap.Config.ARGB_8888, false); ref = Tex(c.width, c.height, GL_RGBA8, false).also { glBindTexture(GL_TEXTURE_2D, it.id); GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, 0, c) } }; draw() }
    /** The present picture with another grade, small: for choosing looks and LUTs. */
    fun small(g: Grade, side: Int, done: (Bitmap) -> Unit) { val my = stamp; run { val p = pipe ?: return@run; if (my != stamp) return@run; val f = source() ?: return@run; if (win == null) egl!!.idle() else egl!!.use(win!!); val b = Shots.make(p, f, g, input, side); main.post { done(b) } } }
    /** Runs something that needs the pipeline, on the graphics thread. */
    fun withPipe(f: (Pipeline) -> Unit) = run { val p = ready(); if (win == null) egl!!.idle() else egl!!.use(win!!); f(p) }

    /** The present moment in ms. */
    fun position() = posMs
    /** Ends the thread and frees everything. */
    fun close() { stamp++; gl.post { runCatching { closeSource(); pipe?.close(); win?.let { egl?.drop(it) }; win = null; egl?.close() }; egl = null; pipe = null; thread.quitSafely() } }

    companion object { /** Longest side of a photo in the preview. The export always uses the full file. */ const val STILL = 4096; /** The same for RAW, which is slower to develop */ const val RAW = 2560 }
}

/** Graded pictures as bitmaps. */
object Shots {
    /** Draws a frame and reads it back as a bitmap. */
    fun make(p: Pipeline, f: Frame, g: Grade, i: Input, side: Int): Bitmap { val k = min(1f, side.toFloat() / max(f.w, f.h)); val w = max(2, (f.w * k).roundToInt()); val h = max(2, (f.h * k).roundToInt()); val t = p.pool.get(w, h, GL_RGBA8)
        p.render(f, g, i, Look2(), w, h, t.fbo, w, h, false); val b = p.read(t); p.pool.give(t); return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(b) } }
}
