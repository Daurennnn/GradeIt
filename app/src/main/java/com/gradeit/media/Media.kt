package com.gradeit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import kotlin.math.max
import kotlin.math.roundToInt

/** Facts about a video, read from its file. */
class VideoInfo(val w: Int, val h: Int, val turn: Int, val us: Long, val fps: Float, val mime: String, val tenBit: Boolean, val transfer: Int, val hasAudio: Boolean) {
    /** Upright size. */
    val uw get() = if (turn % 180 != 0) h else w
    val uh get() = if (turn % 180 != 0) w else h
}

/** Reading files the person has picked. */
object Media {
    /** Name of a file. */
    fun name(ctx: Context, u: Uri): String? = runCatching { ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull() ?: u.lastPathSegment?.substringAfterLast('/')
    /** Kind of a file. */
    fun mime(ctx: Context, u: Uri): String = ctx.contentResolver.getType(u) ?: ""
    private val RAW = Regex(".*\\.(dng|cr2|cr3|nef|arw|raf|rw2|orf|pef|srw)$", RegexOption.IGNORE_CASE)
    /** Whether this may be a RAW file. */
    fun isRaw(name: String, mime: String) = RAW.matches(name) || "dng" in mime || mime.startsWith("image/x-")

    /** Size, length, codec and colour of a video. Throws when Android can't read it. */
    fun video(ctx: Context, u: Uri): VideoInfo {
        val e = MediaExtractor()
        try {
            ctx.contentResolver.openFileDescriptor(u, "r")!!.use { e.setDataSource(it.fileDescriptor) }; var v: MediaFormat? = null; var audio = false; var at = -1
            for (i in 0 until e.trackCount) { val f = e.getTrackFormat(i); val m = f.getString(MediaFormat.KEY_MIME) ?: ""; if (m.startsWith("video/") && v == null) { v = f; at = i } else if (m.startsWith("audio/")) audio = true }
            val f = v ?: throw IllegalArgumentException("no video in this file"); fun int(k: String, d: Int) = if (f.containsKey(k)) runCatching { f.getInteger(k) }.getOrDefault(d) else d
            var fps = if (f.containsKey(MediaFormat.KEY_FRAME_RATE)) runCatching { f.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.recoverCatching { f.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrDefault(0f) else 0f
            // The time stamps of the first frames tell the real rate (23.976 and the like).
            e.selectTrack(at); val t = ArrayList<Long>(); while (t.size < 60) { val s = e.sampleTime; if (s < 0) break; t.add(s); if (!e.advance()) break }; t.sort(); while (t.size > 30) t.removeAt(t.size - 1); if (t.size > 2 && t.last() > t.first()) { val r = (t.size - 1) * 1e6f / (t.last() - t.first()); if (fps <= 0f || kotlin.math.abs(r - fps) < fps * .2f) fps = r }; listOf(23.976f, 24f, 25f, 29.97f, 30f, 50f, 59.94f, 60f, 120f, 240f).minByOrNull { kotlin.math.abs(it - fps) }?.let { if (kotlin.math.abs(it - fps) < it * .0006f) fps = it }
            val mime = f.getString(MediaFormat.KEY_MIME)!!; val prof = int(MediaFormat.KEY_PROFILE, 0); val tr = int(MediaFormat.KEY_COLOR_TRANSFER, 0)
            val ten = tr == MediaFormat.COLOR_TRANSFER_HLG || tr == MediaFormat.COLOR_TRANSFER_ST2084 || mime == "video/hevc" && prof in listOf(2, 4096, 8192) || mime == "video/avc" && prof == 16 || mime == "video/apv" || mime.contains("prores")
            return VideoInfo(int(MediaFormat.KEY_WIDTH, 0), int(MediaFormat.KEY_HEIGHT, 0), int(MediaFormat.KEY_ROTATION, 0), if (f.containsKey(MediaFormat.KEY_DURATION)) f.getLong(MediaFormat.KEY_DURATION) else 0L, if (fps > 0) fps else 30f, mime, ten, tr, audio)
        } finally { e.release() }
    }

    /** What the clip probably is, from its file and name. The person can change it. */
    fun guess(name: String, raw: Boolean, v: VideoInfo?): Source { val n = name.lowercase()
        if (raw) return Source.RAW; if (v == null) return Source.SDR
        if (v.transfer == MediaFormat.COLOR_TRANSFER_HLG) return Source.HLG; if (v.transfer == MediaFormat.COLOR_TRANSFER_ST2084) return Source.PQ
        return when { "applelog2" in n || "apple_log_2" in n -> Source.APPLE_LOG2; "applelog" in n || "apple_log" in n -> Source.APPLE_LOG; Regex("(^|[^a-z])s-?_?log3").containsMatchIn(n) -> Source.S_LOG3C; Regex("(^|[^a-z])v-?_?log").containsMatchIn(n) -> Source.V_LOG; Regex("(^|[^a-z])mi-?_?log").containsMatchIn(n) -> Source.MI_LOG
            Regex("(^|[^a-z])o-?_?log2").containsMatchIn(n) -> Source.O_LOG2; Regex("(^|[^a-z])o-?_?log").containsMatchIn(n) -> Source.O_LOG; else -> Source.SDR } }

    /** Whether a photo holds more colours than sRGB; it is then read as Display P3 (see [photo]). */
    fun wide(ctx: Context, u: Uri): Boolean { var r = false; runCatching { ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, u)) { d, i, _ -> r = i.colorSpace?.isWideGamut == true; d.setTargetSampleSize(max(1, max(i.size.width, i.size.height) / 32)); d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE } }; return r }

    /** A photo upright, at most [maxSide] long, in sRGB or Display P3. */
    fun photo(ctx: Context, u: Uri, maxSide: Int): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, u)) { d, i, _ ->
        val s = maxSide.toFloat() / max(i.size.width, i.size.height); if (s < 1f) d.setTargetSize(max(1, (i.size.width * s).roundToInt()), max(1, (i.size.height * s).roundToInt()))
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE; d.setTargetColorSpace(ColorSpace.get(if (i.colorSpace?.isWideGamut == true) ColorSpace.Named.DISPLAY_P3 else ColorSpace.Named.SRGB)); d.isMutableRequired = false }
    /** Upright size of a photo. */
    fun photoSize(ctx: Context, u: Uri): Pair<Int, Int> { var r = 0 to 0; ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, u)) { d, i, _ -> r = i.size.width to i.size.height; d.setTargetSampleSize(max(1, max(i.size.width, i.size.height) / 64)); d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }; return r }
}
