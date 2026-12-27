package com.gradeit

import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Writes 16-bit RGB TIFF files, plain, for further editing on a computer. */
object Tiff {
    /** [row] fills one line: three 16-bit values per pixel. */
    fun write(o: OutputStream, w: Int, h: Int, row: (Int, ShortArray) -> Unit) {
        val e = listOf(intArrayOf(256, 4, 1, w), intArrayOf(257, 4, 1, h), intArrayOf(258, 3, 3, 0), intArrayOf(259, 3, 1, 1), intArrayOf(262, 3, 1, 2), intArrayOf(273, 4, 1, 0), intArrayOf(277, 3, 1, 3), intArrayOf(278, 4, 1, h), intArrayOf(279, 4, 1, w * h * 6), intArrayOf(284, 3, 1, 1), intArrayOf(339, 3, 3, 0))
        val ifd = 8 + 2 + 12 * e.size + 4; val data = ifd + 12; val b = ByteBuffer.allocate(data).order(ByteOrder.LITTLE_ENDIAN); b.put('I'.code.toByte()).put('I'.code.toByte()).putShort(42).putInt(8).putShort(e.size.toShort())
        for (t in e) { b.putShort(t[0].toShort()).putShort(t[1].toShort()).putInt(t[2]); when (t[0]) { 258 -> b.putInt(ifd); 339 -> b.putInt(ifd + 6); 273 -> b.putInt(data); else -> if (t[1] == 3) b.putShort(t[3].toShort()).putShort(0) else b.putInt(t[3]) } }
        b.putInt(0); repeat(3) { b.putShort(16) }; repeat(3) { b.putShort(1) }; o.write(b.array())
        val s = ShortArray(w * 3); val r = ByteBuffer.allocate(w * 6).order(ByteOrder.LITTLE_ENDIAN); for (y in 0 until h) { row(y, s); r.clear(); r.asShortBuffer().put(s); o.write(r.array()) }
    }
}
