package com.gradeit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Video formats offered. */
enum class VCodec(val label: String, val mime: String, val ten: Boolean = false) { H264("H.264 (plays everywhere)", "video/avc"), HEVC("H.265 / HEVC (smaller)", "video/hevc"), HEVC10("H.265 10-bit (smooth skies, needed for HDR)", "video/hevc", true), AV1("AV1 (smallest, new phones)", "video/av01") }
/** Photo formats offered. */
enum class PFormat(val label: String, val ext: String, val mime: String) { JPG("JPEG", "jpg", "image/jpeg"), PNG("PNG (8 bit, lossless)", "png", "image/png"), TIFF("TIFF (16 bit, for further editing)", "tif", "image/tiff"), WEBP("WebP", "webp", "image/webp") }

/** Everything the export window decides. 0 = as the original or automatic. */
class Spec(var codec: VCodec = VCodec.H264, /** Shorter side in pixels */ var short: Int = 0, var fps: Float = 0f, /** Mbit/s */ var mbit: Float = 0f, var quality: Int = 1, var keySec: Float = 1f, var sound: Boolean = true, var trim: Boolean = true,
           var photo: PFormat = PFormat.JPG, var jpeg: Int = 95, /** Longer side */ var long: Int = 0, var lut: Boolean = false, var frame: Boolean = false, var suffix: String = "_graded", var keepDate: Boolean = true, var hdr: Boolean = false,
           /** A DaVinci Resolve package of all the clips in [group] instead of finished files */ var resolve: Boolean = false, var group: List<Clip> = emptyList())

/** Stops a running export. */
class Cancel { @Volatile var on = false; class Stopped : RuntimeException("stopped") ; fun check() { if (on) throw Stopped() } }

/**
 * Writes graded files. Videos run decoder → graphics chip → encoder without touching the processor's memory; sound is copied unchanged when the MP4 can
 * hold it and turned into AAC otherwise. Slow: call off the screen thread.
 */
object Exporter {
    /** The encoder that will be used, or null when the phone has none for this. Hardware first. */
    fun encoder(c: VCodec, w: Int, h: Int): MediaCodecInfo? = if (c == VCodec.AV1 && android.os.Build.VERSION.SDK_INT < 34) null /* MP4 files with AV1 can be written from Android 14 */ else MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder && it.supportedTypes.any { t -> t.equals(c.mime, true) } }.filter { i -> runCatching { val k = i.getCapabilitiesForType(c.mime)
        k.colorFormats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface) && (w == 0 || k.videoCapabilities.isSizeSupported(w, h)) && (!c.ten || k.profileLevels.any { it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 || it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10 }) }.getOrDefault(false) }.minByOrNull { if (it.isHardwareAccelerated) 0 else 1 }

    /** Size of the finished video: even numbers, never larger than asked. */
    fun videoSize(c: Clip, s: Spec): Pair<Int, Int> { val (w, h) = c.geo.size(c.w, c.h); val k = if (s.short == 0) 1f else min(1f, s.short.toFloat() / min(w, h)); fun e(v: Float) = max(16, (v / 2).roundToInt() * 2)
        return e(w * k) to e(h * k) }
    /** Bit rate for size, frame rate, format and quality. */
    fun mbit(w: Int, h: Int, fps: Float, s: Spec): Float { if (s.mbit > 0) return s.mbit; val bpp = when (s.quality) { 0 -> .07f; 1 -> .13f; 2 -> .24f; else -> .45f } * when (s.codec) { VCodec.H264 -> 1.15f; VCodec.AV1 -> .6f; else -> .75f }; return (w.toLong() * h * min(fps, 60f) * bpp / 1e6f).coerceIn(1f, 400f) }

    /** Exports one clip. [progress] 0..1. Returns the files. */
    fun run(ctx: Context, c: Clip, s: Spec, cancel: Cancel, progress: (Float) -> Unit): List<Uri> {
        val prefs = Prefs(ctx); val out = Output(ctx, prefs); val base = c.name.substringBeforeLast('.') + s.suffix + (if (c.versions.size > 1) "_v${c.use + 1}" else ""); val files = ArrayList<Uri>()
        if (s.resolve) return listOf(Resolve.run(ctx, s.group.ifEmpty { listOf(c) }, out, cancel, progress))
        if (s.lut) { val n = 33; val t = lut(ctx, c, n); files.add(out.file("$base.cube", "application/octet-stream") { FileOutputStream(it.fileDescriptor).use { o -> o.write(Luts.text(base, n, t).toByteArray()) } }.first); progress(1f); return files }
        if (c.video && !s.frame) files.add(out.file("$base.mp4", "video/mp4") { video(ctx, c, c.uri, s, { MediaMuxer(it.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) }, cancel, progress) }.first)
        else files.add(photo(ctx, c, s, base, out, progress))
        return files
    }

    /** The grade of a clip as a table, for .cube files. */
    fun lut(ctx: Context, c: Clip, n: Int): FloatArray { val e = Egl(); val p = Pipeline(ctx); try { return p.bake(c.grade, c.input, n) } finally { p.close(); e.close() } }

    // ---------------- photos ----------------

    /** Writes a photo, or one frame of a video, in strips. */
    private fun photo(ctx: Context, c: Clip, s: Spec, base: String, out: Output, progress: (Float) -> Unit): Uri {
        val e = Egl(); val p = Pipeline(ctx)
        try {
            val a = IntArray(1); glGetIntegerv(GL_MAX_TEXTURE_SIZE, a, 0); val lim = min(a[0], 12000); val ten = s.photo == PFormat.TIFF; progress(.05f)
            var id: Int; val sw: Int; val sh: Int; val m = c.geo; glGenTextures(1, a, 0); id = a[0]; glBindTexture(GL_TEXTURE_2D, id)
            if (c.raw) { val l = RawPhoto.open(ctx, c.uri) { it.light(lim) }; sw = l.w; sh = l.h; val b = ByteBuffer.allocateDirect(l.px.size * 2).order(ByteOrder.nativeOrder()); b.asShortBuffer().put(l.px); glPixelStorei(GL_UNPACK_ALIGNMENT, 2); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, sw, sh, 0, GL_RGBA, GL_HALF_FLOAT, b) }
            else if (c.video) { val x = try { grab(ctx, c, frameMs, p) } catch (q: Exception) { Crash.note("frame", q); null }
                if (x != null) { id = x.id; sw = x.w; sh = x.h; glBindTexture(GL_TEXTURE_2D, id) } else { val b = frameAt(ctx, c, frameMs); sw = b.width; sh = b.height; GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); b.recycle() } }
            else { val b = Media.photo(ctx, c.uri, lim); sw = b.width; sh = b.height; GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); b.recycle() }
            Tex.params(GL_TEXTURE_2D); progress(.35f)
            val (gw, gh) = m.size(sw, sh); val k = if (s.long == 0) 1f else min(1f, s.long.toFloat() / max(gw, gh)); val w = max(2, (gw * k).roundToInt()); val h = max(2, (gh * k).roundToInt()); val f = Frame(id, false, m.matrix(sw, sh), gw, gh, if (c.video) frameMs else 0, 1)
            // Large photos are made in strips, or the graphics memory would not suffice. Strips overlap, so blurs have no seams.
            val strip = Strips(p, f, c.grade, c.input, w, h, ten); progress(.4f)
            return out.file("$base.${s.photo.ext}", s.photo.mime) { fd -> val o = java.io.BufferedOutputStream(FileOutputStream(fd.fileDescriptor), 1 shl 18)
                if (ten) Tiff.write(o, w, h) { y, r -> strip.row16(y, r); if (y % 64 == 0) progress(.4f + .6f * y / h) }
                else { val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888, false, android.graphics.ColorSpace.get(if (c.input.target == Target.P3) android.graphics.ColorSpace.Named.DISPLAY_P3 else android.graphics.ColorSpace.Named.SRGB)); val r = IntArray(w); for (y in 0 until h) { strip.row8(y, r); b.setPixels(r, 0, w, 0, y, w, 1); if (y % 64 == 0) progress(.4f + .45f * y / h) }
                    @Suppress("DEPRECATION") b.compress(when (s.photo) { PFormat.PNG -> Bitmap.CompressFormat.PNG; PFormat.WEBP -> Bitmap.CompressFormat.WEBP; else -> Bitmap.CompressFormat.JPEG }, s.jpeg, o); b.recycle() }
                o.flush() }.first.also { if (s.photo == PFormat.JPG && s.keepDate) copyExif(ctx, c.uri, it); progress(1f) }
        } finally { p.close(); e.close() }
    }
    /** Moment of a video that is saved as a photo, in ms. Set by the editor. */
    @Volatile var frameMs = 0L
    private fun frameAt(ctx: Context, c: Clip, ms: Long): Bitmap { val r = android.media.MediaMetadataRetriever(); try { ctx.contentResolver.openFileDescriptor(c.uri, "r")!!.use { r.setDataSource(it.fileDescriptor) }; return (r.getFrameAtTime(ms * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST) ?: throw IllegalStateException("this frame can't be read")).copy(Bitmap.Config.ARGB_8888, false) } finally { r.release() } }

    /** A running decoder that puts its frames on [to]. */
    private fun decoder(f: MediaFormat, to: Surface): MediaCodec { val k = f.getString(MediaFormat.KEY_MIME)!!; var d: MediaCodec? = null; return try { MediaCodec.createDecoderByType(k).also { d = it; it.configure(f, to, null, 0); it.start() } } catch (e: Exception) { runCatching { d?.release() }; throw IllegalStateException("This phone can't read videos of the kind ${k.substringAfter('/')}" + if (f.containsKey(MediaFormat.KEY_PROFILE)) ", profile ${f.getInteger(MediaFormat.KEY_PROFILE)}" else "", e) } }

    /**
     * One frame of a video in full quality, upright, as a texture. The decoder's own frame is used, as in the preview; Android's ready-made way to get a
     * frame would change the colours of HDR and log videos.
     */
    private fun grab(ctx: Context, c: Clip, ms: Long, p: Pipeline): Tex {
        val ex = MediaExtractor(); val fd = if (c.uri.scheme == "file") android.os.ParcelFileDescriptor.open(File(c.uri.path!!), android.os.ParcelFileDescriptor.MODE_READ_ONLY) else ctx.contentResolver.openFileDescriptor(c.uri, "r")!!; val cb = HandlerThread("gradeit-frame").apply { start() }; val ext = Tex.external(); val st = SurfaceTexture(ext); val sf = Surface(st); var d: MediaCodec? = null
        try { ex.setDataSource(fd.fileDescriptor); val t = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }; ex.selectTrack(t); ex.seekTo(ms * 1000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC); val got = java.util.concurrent.Semaphore(0); st.setOnFrameAvailableListener({ got.release() }, Handler(cb.looper))
            val dec = decoder(ex.getTrackFormat(t), sf); d = dec; val i = MediaCodec.BufferInfo(); var end = false; var hits = 0; val until = System.currentTimeMillis() + 20_000
            while (System.currentTimeMillis() < until) { if (!end) { val b = dec.dequeueInputBuffer(2000); if (b >= 0) { val n = ex.readSampleData(dec.getInputBuffer(b)!!, 0); if (n < 0) { dec.queueInputBuffer(b, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); end = true } else { dec.queueInputBuffer(b, 0, n, ex.sampleTime, 0); ex.advance() } } }
                val o = dec.dequeueOutputBuffer(i, 2000); if (o < 0) continue; val last = i.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0; val near = i.size > 0 && i.presentationTimeUs >= ms * 1000 - 400_000                    // near the end the wished frame may never come, so earlier ones are kept
                dec.releaseOutputBuffer(o, near); if (near && got.tryAcquire(3, java.util.concurrent.TimeUnit.SECONDS)) { st.updateTexImage(); hits++ }; if (last || i.presentationTimeUs >= ms * 1000 - 500_000 / max(1f, c.fps)) break }
            check(hits > 0) { "this frame can't be read" }; val m = FloatArray(16); st.getTransformMatrix(m); val flip = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f); val a = FloatArray(16); android.opengl.Matrix.multiplyMM(a, 0, m, 0, flip, 0)
            return p.input(Frame(ext, true, a, c.w, c.h, ms), Input(), c.w, c.h)
        } finally { runCatching { d?.stop() }; d?.release(); sf.release(); st.release(); ex.release(); fd.close(); cb.quitSafely() }
    }

    /** Date, camera and place of the original photo go into the new file. */
    private fun copyExif(ctx: Context, from: Uri, to: Uri) = runCatching {
        val a = ctx.contentResolver.openInputStream(from)!!.use { android.media.ExifInterface(it) }; ctx.contentResolver.openFileDescriptor(to, "rw")!!.use { val b = android.media.ExifInterface(it.fileDescriptor)
            for (t in listOf("DateTime", "DateTimeOriginal", "DateTimeDigitized", "OffsetTimeOriginal", "Make", "Model", "ExposureTime", "FNumber", "PhotographicSensitivity", "ISOSpeedRatings", "FocalLength", "FocalLengthIn35mmFilm", "LensModel", "Artist", "Copyright", "GPSLatitude", "GPSLatitudeRef", "GPSLongitude", "GPSLongitudeRef", "GPSAltitude", "GPSAltitudeRef")) a.getAttribute(t)?.let { v -> b.setAttribute(t, v) }
            b.setAttribute("Software", "GradeIt"); b.setAttribute("Orientation", "1"); b.saveAttributes() } }

    /** Renders a large picture strip by strip and hands out its rows. */
    private class Strips(val p: Pipeline, val f: Frame, val g: Grade, val i: Input, val w: Int, val h: Int, val ten: Boolean) {
        private val rows = if (w.toLong() * h <= 14_000_000) h else max(256, (9_000_000 / w)); private var from = -1; private var b8: ByteBuffer? = null; private var bf: java.nio.FloatBuffer? = null
        /** Whole picture in one go when it fits; otherwise [f] is shown through a window and the shaders are told where they are. */
        private fun load(y: Int) { val a = y / rows * rows; if (a == from) return; from = a; val n = min(rows, h - a)
            val t = p.pool.get(w, n, if (ten) GL_RGBA16F else GL_RGBA8)
            if (n == h) p.render(f, g, i, Look2(dither = if (ten) 0f else 1f / 255), w, h, t.fbo, w, h, false) else p.strip(f, g, i, w, h, a, n, t, if (ten) 0f else 1f / 255)
            glBindFramebuffer(GL_FRAMEBUFFER, t.fbo); glPixelStorei(GL_PACK_ALIGNMENT, 4)
            if (ten) { val b = ByteBuffer.allocateDirect(w * n * 16).order(ByteOrder.nativeOrder()); glReadPixels(0, 0, w, n, GL_RGBA, GL_FLOAT, b); bf = b.asFloatBuffer() } else { val b = ByteBuffer.allocateDirect(w * n * 4).order(ByteOrder.nativeOrder()); glReadPixels(0, 0, w, n, GL_RGBA, GL_UNSIGNED_BYTE, b); b8 = b }
            p.pool.give(t) }
        fun row8(y: Int, o: IntArray) { load(y); val b = b8!!; var q = (y - from) * w * 4; for (x in 0 until w) { o[x] = (0xFF shl 24) or ((b.get(q).toInt() and 255) shl 16) or ((b.get(q + 1).toInt() and 255) shl 8) or (b.get(q + 2).toInt() and 255); q += 4 } }
        fun row16(y: Int, o: ShortArray) { load(y); val b = bf!!; val q = (y - from) * w * 4; for (x in 0 until w) for (c in 0..2) o[x * 3 + c] = (b.get(q + x * 4 + c).coerceIn(0f, 1f) * 65535 + .5f).toInt().toShort() }
    }

    // ---------------- video ----------------

    /** Decodes [uri], grades every frame and encodes it. Also makes proxies: then [c] has no grade and [s] asks for a small file. */
    fun video(ctx: Context, c: Clip, uri: Uri, s: Spec, mux: () -> MediaMuxer, cancel: Cancel, progress: (Float) -> Unit) {
        val (w, h) = videoSize(c, s); val i = c.input.copy(); if (s.hdr && !i.target.hdr) i.target = Target.HLG; val hdr = i.target.hdr; val codec = if (hdr) VCodec.HEVC10 else s.codec
        val enc = encoder(codec, w, h) ?: throw IllegalStateException("This phone can't encode ${codec.label.substringBefore(" (")} at $w × $h. Choose another format or a smaller size")
        val fps = if (s.fps > 0) min(s.fps, c.fps) else c.fps; val from = if (s.trim) c.inUs else 0L; val to = if (s.trim) c.end else c.us
        val f = MediaFormat.createVideoFormat(codec.mime, w, h).apply { setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface); setInteger(MediaFormat.KEY_BIT_RATE, enc.getCapabilitiesForType(codec.mime).videoCapabilities.bitrateRange.clamp((mbit(w, h, fps, s) * 1e6f).toInt())); setFloat(MediaFormat.KEY_FRAME_RATE, fps); setFloat(MediaFormat.KEY_I_FRAME_INTERVAL, s.keySec)
            setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED); setInteger(MediaFormat.KEY_COLOR_STANDARD, if (hdr) MediaFormat.COLOR_STANDARD_BT2020 else MediaFormat.COLOR_STANDARD_BT709); setInteger(MediaFormat.KEY_COLOR_TRANSFER, if (i.target == Target.HLG) MediaFormat.COLOR_TRANSFER_HLG else if (i.target == Target.PQ) MediaFormat.COLOR_TRANSFER_ST2084 else MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
            if (codec.ten) setInteger(MediaFormat.KEY_PROFILE, if (i.target == Target.PQ) MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10 else MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10); if (i.target == Target.PQ) setByteBuffer(MediaFormat.KEY_HDR_STATIC_INFO, hdr10()) }
        val ex = MediaExtractor(); val fd = if (uri.scheme == "file") android.os.ParcelFileDescriptor.open(File(uri.path!!), android.os.ParcelFileDescriptor.MODE_READ_ONLY) else ctx.contentResolver.openFileDescriptor(uri, "r")!!
        var egl: Egl? = null; var pipe: Pipeline? = null; var ec: MediaCodec? = null; var dc: MediaCodec? = null; var st: SurfaceTexture? = null; var sf: Surface? = null; var es: Surface? = null; var m: MediaMuxer? = null; val cb = HandlerThread("gradeit-frames").apply { start() }
        try {
            ex.setDataSource(fd.fileDescriptor); val vt = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }; ex.selectTrack(vt); val inf = ex.getTrackFormat(vt)
            val e1 = MediaCodec.createByCodecName(enc.name); ec = e1; runCatching { e1.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE) }.onFailure { f.removeKey(MediaFormat.KEY_PROFILE); if (codec.ten) throw IllegalStateException("This phone's encoder refuses 10 bits at $w × $h"); e1.reset(); e1.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE) }
            es = e1.createInputSurface(); val g = Egl(codec.ten); egl = g; if (codec.ten && !g.tenBit) throw IllegalStateException("This phone's graphics chip can't deliver 10 bits to the encoder"); val win = g.window(es, if (i.target == Target.HLG) 1 else if (i.target == Target.PQ) 2 else 0); g.use(win); val p = Pipeline(ctx); pipe = p; e1.start()
            val tex = Tex.external(); val t = SurfaceTexture(tex); st = t; val lock = Object(); var got = false; t.setOnFrameAvailableListener({ synchronized(lock) { got = true; lock.notifyAll() } }, Handler(cb.looper)); sf = Surface(t)
            val d1 = decoder(inf, sf!!); dc = d1; ex.seekTo(from, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val mx = mux(); m = mx; val sound = if (s.sound && c.audio) Sound.open(ctx, uri, from, to) else null; var vOut = -1; var aOut = -1; var inEnd = false; var outEnd = false; var asked = false; val di = MediaCodec.BufferInfo(); val ei = MediaCodec.BufferInfo(); var n = 0; var next = from.toDouble(); val step = 1e6 / fps; val mat = FloatArray(16); val flip = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f); val geo = c.geo.matrix(c.w, c.h); val (gw, gh) = c.geo.size(c.w, c.h); val copy = c.grade.copy(); var idle = 0
            try { while (!outEnd) {
                cancel.check(); var moved = false
                if (!inEnd) { val b = d1.dequeueInputBuffer(0); if (b >= 0) { moved = true; val k = ex.readSampleData(d1.getInputBuffer(b)!!, 0); val ts = ex.sampleTime; if (k < 0 || ts > to + 200_000) { d1.queueInputBuffer(b, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inEnd = true } else { d1.queueInputBuffer(b, 0, k, ts, 0); ex.advance() } } }
                if (!asked) { val o = d1.dequeueOutputBuffer(di, 2000); if (o >= 0) { moved = true; val end = di.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || di.presentationTimeUs >= to; val ts = di.presentationTimeUs
                    // Frames before the start are only decoded; with a lower frame rate some are left out.
                    val use = di.size > 0 && ts >= from && ts < to && (s.fps <= 0 || s.fps >= c.fps * .99f || ts + step / 4 >= next); if (use) synchronized(lock) { got = false }; d1.releaseOutputBuffer(o, use)
                    if (use) { next = max(next + step, ts.toDouble()); synchronized(lock) { val until = System.currentTimeMillis() + 3000; while (!got) { val left = until - System.currentTimeMillis(); if (left <= 0) throw IllegalStateException("the video decoder has stopped"); lock.wait(left) } }
                        t.updateTexImage(); t.getTransformMatrix(mat); val a = FloatArray(16); android.opengl.Matrix.multiplyMM(a, 0, mat, 0, flip, 0); val q = FloatArray(16); android.opengl.Matrix.multiplyMM(q, 0, a, 0, geo, 0)
                        p.render(Frame(tex, true, q, gw, gh, ts / 1000, n), copy, i, Look2(dither = if (codec.ten) 1f / 1023 else 1f / 255), w, h, 0, w, h, true); g.time(win, (ts - from) * 1000); g.show(win); n++; progress(((ts - from).toFloat() / max(1, to - from)).coerceIn(0f, .99f)) }
                    if (end) { e1.signalEndOfInputStream(); asked = true } } }
                while (true) { val o = e1.dequeueOutputBuffer(ei, if (asked) 5000 else 0)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { vOut = mx.addTrack(e1.outputFormat); if (sound != null) aOut = mx.addTrack(sound.format); mx.start(); continue }
                    if (o < 0) break; moved = true; if (ei.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && ei.size > 0 && vOut >= 0) { mx.writeSampleData(vOut, e1.getOutputBuffer(o)!!, ei); sound?.until(ei.presentationTimeUs) { b, x -> mx.writeSampleData(aOut, b, x) } }
                    e1.releaseOutputBuffer(o, false); if (ei.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) { outEnd = true; break } }
                idle = if (moved) 0 else idle + 1; if (idle > 4000) throw IllegalStateException("the video codec has stopped")
            }
            sound?.until(Long.MAX_VALUE) { b, x -> if (aOut >= 0) mx.writeSampleData(aOut, b, x) }; if (n == 0) throw IllegalStateException("no frames in the chosen part"); mx.stop() } finally { sound?.close() }
            progress(1f)
        } finally { runCatching { dc?.stop() }; dc?.release(); runCatching { ec?.stop() }; ec?.release(); pipe?.close(); st?.release(); sf?.release(); egl?.close(); es?.release(); runCatching { m?.release() }; ex.release(); fd.close(); cb.quitSafely() }
    }
    /** HDR10 facts: Rec.2020 colours, 1000 nits. */
    private fun hdr10(): ByteBuffer { val b = ByteBuffer.allocateDirect(25).order(ByteOrder.LITTLE_ENDIAN); b.put(0); for (v in listOf(.708, .292, .17, .797, .131, .046, .3127, .329)) b.putShort((v * 50000).roundToInt().toShort()); b.putShort(1000).putShort(1).putShort(1000).putShort(200); b.rewind(); return b }
}

/** The sound track of an export, as AAC packets in time order. */
class Sound private constructor(private val ex: MediaExtractor, private val fd: android.os.ParcelFileDescriptor, private val from: Long, private val to: Long, val format: MediaFormat, private val packets: ArrayDeque<Pair<ByteArray, Long>>?) {
    private val buf = ByteBuffer.allocateDirect(1 shl 18)
    /** Hands out everything up to [us]. */
    fun until(us: Long, out: (ByteBuffer, MediaCodec.BufferInfo) -> Unit) { val i = MediaCodec.BufferInfo()
        if (packets != null) { while (packets.isNotEmpty() && packets.first().second <= us) { val (b, t) = packets.removeFirst(); i.set(0, b.size, t, MediaCodec.BUFFER_FLAG_KEY_FRAME); out(ByteBuffer.wrap(b).let { w -> val d = ByteBuffer.allocateDirect(b.size); d.put(w); d.flip(); d }, i) }; return }
        while (true) { val t = ex.sampleTime; if (t < 0 || t >= to) return; if (t < from) { ex.advance(); continue }; if (t - from > us) return; buf.clear(); val n = ex.readSampleData(buf, 0); if (n < 0) return; i.set(0, n, t - from, MediaCodec.BUFFER_FLAG_KEY_FRAME); out(buf, i); ex.advance() } }
    /** Frees the decoders. */
    fun close() { ex.release(); fd.close() }
    companion object {
        fun open(ctx: Context, uri: Uri, from: Long, to: Long): Sound? { val fd = if (uri.scheme == "file") android.os.ParcelFileDescriptor.open(File(uri.path!!), android.os.ParcelFileDescriptor.MODE_READ_ONLY) else ctx.contentResolver.openFileDescriptor(uri, "r")!!; val ex = MediaExtractor(); ex.setDataSource(fd.fileDescriptor)
            val t = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/") }; if (t == null) { ex.release(); fd.close(); return null }
            ex.selectTrack(t); ex.seekTo(from, MediaExtractor.SEEK_TO_CLOSEST_SYNC); val f = ex.getTrackFormat(t)
            if (f.getString(MediaFormat.KEY_MIME) == "audio/mp4a-latm") return Sound(ex, fd, from, to, f, null)
            return runCatching { val (nf, p) = toAac(ex, f, from, to); Sound(ex, fd, from, to, nf, p) }.getOrElse { Crash.note("sound", it); ex.release(); fd.close(); null } }

        /** Other sound (PCM from cameras, Opus …) → AAC. Kept in memory: about 2 MB per minute. */
        private fun toAac(ex: MediaExtractor, f: MediaFormat, from: Long, to: Long): Pair<MediaFormat, ArrayDeque<Pair<ByteArray, Long>>> {
            val rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE); val ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtMost(2); val src = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT); val mime = f.getString(MediaFormat.KEY_MIME)!!; val dec = if (mime == "audio/raw") null else MediaCodec.createDecoderByType(mime).apply { configure(f, null, null, 0); start() }
            val enc = MediaCodec.createEncoderByType("audio/mp4a-latm"); enc.configure(MediaFormat.createAudioFormat("audio/mp4a-latm", rate, ch).apply { setInteger(MediaFormat.KEY_AAC_PROFILE, 2); setInteger(MediaFormat.KEY_BIT_RATE, 192_000) }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); enc.start()
            val out = ArrayDeque<Pair<ByteArray, Long>>(); var nf: MediaFormat? = null; val i = MediaCodec.BufferInfo(); var sent = 0L; val raw = ByteBuffer.allocateDirect(1 shl 18).order(ByteOrder.LITTLE_ENDIAN)
            val enco = if (f.containsKey(MediaFormat.KEY_PCM_ENCODING)) f.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
            fun drain(end: Boolean) { while (true) { val o = enc.dequeueOutputBuffer(i, if (end) 10_000 else 0); if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { nf = enc.outputFormat; continue }; if (o < 0) { if (end) continue; return }; if (i.size > 0 && i.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) { val b = ByteArray(i.size); enc.getOutputBuffer(o)!!.apply { position(i.offset) }.get(b); out.addLast(b to i.presentationTimeUs) }; val e = i.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0; enc.releaseOutputBuffer(o, false); if (e) return } }
            /** 16-bit samples, only the first two channels. */
            fun feed(b: ByteBuffer, n: Int) { b.order(ByteOrder.LITTLE_ENDIAN); val bytes = when (enco) { AudioFormat.ENCODING_PCM_FLOAT, 22 /* 32 bit */ -> 4; 21 /* 24 bit */ -> 3; AudioFormat.ENCODING_PCM_8BIT -> 1; else -> 2 }; val frames = n / (bytes * src); var k = 0
                while (k < frames) { val x = enc.dequeueInputBuffer(10_000); if (x < 0) { drain(false); continue }; val d = enc.getInputBuffer(x)!!.order(ByteOrder.LITTLE_ENDIAN); d.clear(); val m = min(frames - k, d.capacity() / (2 * ch)); for (q in 0 until m) for (c in 0 until ch) { val at = b.position() + ((k + q) * src + c) * bytes
                    d.putShort(when (bytes) { 4 -> if (enco == 22) (b.getInt(at) shr 16).toShort() else (b.getFloat(at).coerceIn(-1f, 1f) * 32767).toInt().toShort(); 3 -> b.getShort(at + 1); 1 -> (((b.get(at).toInt() and 255) - 128) shl 8).toShort(); else -> b.getShort(at) }) }
                    enc.queueInputBuffer(x, 0, m * 2 * ch, sent * 1_000_000 / rate, 0); sent += m; k += m; drain(false) } }
            try { if (dec == null) while (true) { val t = ex.sampleTime; if (t < 0 || t >= to) break; if (t >= from - 20_000) { raw.clear(); val n = ex.readSampleData(raw, 0); if (n < 0) break; raw.position(0); feed(raw, n) }; ex.advance() }
                else { var end = false; val di = MediaCodec.BufferInfo(); while (true) { if (!end) { val b = dec.dequeueInputBuffer(2000); if (b >= 0) { val t = ex.sampleTime; val n = if (t < 0 || t >= to) -1 else ex.readSampleData(dec.getInputBuffer(b)!!, 0); if (n < 0) { dec.queueInputBuffer(b, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); end = true } else { dec.queueInputBuffer(b, 0, n, t, 0); ex.advance() } } }
                    val o = dec.dequeueOutputBuffer(di, 2000); if (o >= 0) { if (di.size > 0 && di.presentationTimeUs >= from - 20_000) { val b = dec.getOutputBuffer(o)!!; b.position(di.offset); feed(b.slice().order(ByteOrder.LITTLE_ENDIAN), di.size) }; dec.releaseOutputBuffer(o, false); if (di.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break } } }
                while (true) { val x = enc.dequeueInputBuffer(10_000); if (x >= 0) { enc.queueInputBuffer(x, 0, 0, sent * 1_000_000 / rate, MediaCodec.BUFFER_FLAG_END_OF_STREAM); break }; drain(false) }; drain(true)
            } finally { runCatching { dec?.stop() }; dec?.release(); runCatching { enc.stop() }; enc.release() }
            return (nf ?: throw IllegalStateException("no sound")) to out }
    }
}

/**
 * Proxies: small stand-ins for large videos, made once. Every frame is a key frame, so jumping to any moment is instant; the colours (log included) are
 * the original's. They are only for looking: exports always use the original.
 */
object Proxy {
    /** Where the proxy of a clip is. */
    fun file(ctx: Context, c: Clip) = File(ctx.getExternalFilesDir("proxies") ?: ctx.filesDir, "${c.id}.mp4")
    /** The finished proxy, or null. */
    fun uri(ctx: Context, c: Clip): Uri? = file(ctx, c).takeIf { it.exists() && it.length() > 1000 }?.let { Uri.fromFile(it) }
    /** 720 lines are enough for a phone screen. */
    fun make(ctx: Context, c: Clip, short: Int, cancel: Cancel, progress: (Float) -> Unit) { val f = file(ctx, c); val t = File(f.path + ".part")
        val plain = Clip(c.id, c.uri, c.name, true, false, c.w, c.h, c.us, c.fps, c.tenBit, c.audio); val ten = c.tenBit && encoder10(short, c)
        fun go(k: VCodec) = Exporter.video(ctx, plain, c.uri, Spec(k, short, quality = 3, keySec = 0f, trim = false), { MediaMuxer(t.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) }, cancel, progress)
        try { if (ten) try { go(VCodec.HEVC10) } catch (e: IllegalStateException) { cancel.check(); go(VCodec.H264) } else go(VCodec.H264); if (!t.renameTo(f)) throw IllegalStateException("the proxy can't be saved") } finally { t.delete() } }
    /** Whether the phone can write 10-bit proxies. */
    private fun encoder10(short: Int, c: Clip): Boolean { val (w, h) = Exporter.videoSize(c, Spec(short = short)); return Exporter.encoder(VCodec.HEVC10, w, h) != null }
    /** Bytes used by all proxies. */
    fun size(ctx: Context): Long = (ctx.getExternalFilesDir("proxies")?.listFiles() ?: emptyArray()).sumOf { it.length() }
    /** Deletes all proxies. */
    fun clear(ctx: Context) { ctx.getExternalFilesDir("proxies")?.listFiles()?.forEach { it.delete() } }
}
