package com.gradeit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/** Mattes: black and white pictures that say where a node works. Kept as small grey pictures in the app, so the original isn't needed any more. */
object Mattes {
    /** Where they are. */
    private fun dir(ctx: Context) = File(ctx.filesDir, "mattes").apply { mkdirs() }
    /** Brings a picture in and returns its file name. Transparent parts count as black. */
    fun add(ctx: Context, u: Uri): String {
        val b = Media.photo(ctx, u, 2048).copy(Bitmap.Config.ARGB_8888, false); val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        for (i in px.indices) { val c = px[i]; val y = ((c shr 16 and 255) * .2126f + (c shr 8 and 255) * .7152f + (c and 255) * .0722f) * (c ushr 24) / 255f; val v = (y + .5f).toInt().coerceIn(0, 255); px[i] = (0xFF shl 24) or (v * 0x010101) }
        val name = "${System.currentTimeMillis()}.png"; val o = Bitmap.createBitmap(px, b.width, b.height, Bitmap.Config.ARGB_8888); File(dir(ctx), name).outputStream().use { o.compress(Bitmap.CompressFormat.PNG, 100, it) }; return name
    }
    /** The picture, or null when it is missing. */
    fun load(ctx: Context, name: String): Bitmap? = if (name.isEmpty() || '/' in name) null else runCatching { BitmapFactory.decodeFile(File(dir(ctx), name).path) }.getOrNull()
}
