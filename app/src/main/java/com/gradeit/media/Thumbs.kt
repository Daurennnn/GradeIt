package com.gradeit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import java.io.File
import java.util.concurrent.Executors

/** Small pictures for the library: made once, replaced by the graded picture when the editor is closed. */
object Thumbs {
    private val mem = LruCache<String, Bitmap>(120); private val pool = Executors.newFixedThreadPool(2) { r -> Thread(r, "gradeit-thumbs").apply { priority = Thread.MIN_PRIORITY } }
    /** Where the small picture of a clip is. */
    fun file(ctx: Context, c: Clip) = File(File(ctx.filesDir, "thumbs").apply { mkdirs() }, "${c.id}.jpg")
    /** Keeps the graded picture from the editor. */
    fun save(ctx: Context, c: Clip, b: Bitmap) { mem.put(c.id, b); pool.execute { runCatching { file(ctx, c).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 86, it) } } } }
    /** The picture at once if it is known, otherwise later through [done] on a background thread. */
    fun get(ctx: Context, c: Clip, done: (Bitmap?) -> Unit): Bitmap? { mem.get(c.id)?.let { return it }
        pool.execute { val f = file(ctx, c); val b = (if (f.exists()) BitmapFactory.decodeFile(f.path) else null) ?: runCatching { make(ctx, c) }.getOrNull()?.also { x -> save(ctx, c, x) }; if (b != null) mem.put(c.id, b); done(b) }; return null }
    /** Makes one from the original. */
    private fun make(ctx: Context, c: Clip): Bitmap? = if (c.video) { val r = MediaMetadataRetriever(); try { ctx.contentResolver.openFileDescriptor(c.uri, "r")!!.use { r.setDataSource(it.fileDescriptor) }; r.getScaledFrameAtTime(minOf(1_000_000L, c.us / 4), MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 360 * c.w / maxOf(c.w, c.h), 360 * c.h / maxOf(c.w, c.h)) } finally { r.release() } }
        else if (c.raw) { val p = RawPhoto.open(ctx, c.uri) { it.light(360) }; val t = IntArray(p.w * p.h) { i -> var v = 0xFF; for (k in 0..2) v = (v shl 8) or (Curve.SRGB.encode(Cst.tone(android.util.Half.toFloat(p.px[i * 4 + k]).toDouble())) * 255).toInt().coerceIn(0, 255); v }; Bitmap.createBitmap(t, p.w, p.h, Bitmap.Config.ARGB_8888) }
        else Media.photo(ctx, c.uri, 360)
}
