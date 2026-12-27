package com.gradeit

/** Reads lossless JPEG (ITU T.81, process 14), the packing used inside most DNG files: 1 to 4 components, all seven predictors, 2 to 16 bits. */
class Ljpg(private val d: ByteArray, private val from: Int, private val end: Int) {
    var w = 0; private set; var h = 0; private set; var comps = 0; private set
    private var bits = 0; private var pred = 1; private var pt = 0; private var restart = 0; private var o = from; private var at = 0
    private val tables = arrayOfNulls<ShortArray>(4); private val use = IntArray(4); private val ids = IntArray(4)
    /** A 16-bit number of the header. */
    private fun u16(i: Int) = ((d[i].toInt() and 255) shl 8) or (d[i + 1].toInt() and 255)

    init {
        require(u16(o) == 0xFFD8) { "damaged RAW data" }; o += 2
        while (true) {
            while (d[o].toInt() and 255 == 0xFF && d[o + 1].toInt() and 255 == 0xFF) o++
            val m = u16(o); val n = u16(o + 2); val p = o + 4
            when (m) {
                0xFFC4 -> { var q = p; while (q < o + 2 + n) { val t = d[q].toInt() and 3; val look = ShortArray(65536); var c = 0; var s = q + 17; for (l in 1..16) repeat(d[q + l].toInt() and 255) { val e = (((d[s++].toInt() and 255) shl 5) or l).toShort(); val k = 1 shl (16 - l); java.util.Arrays.fill(look, c, min(65536, c + k), e); c += k }; tables[t] = look; q = s } }
                0xFFC3 -> { bits = d[p].toInt() and 255; h = u16(p + 1); w = u16(p + 3); comps = d[p + 5].toInt() and 255; for (i in 0 until comps) ids[i] = d[p + 6 + 3 * i].toInt() and 255 }
                0xFFDD -> restart = u16(p)
                0xFFDA -> { val c = d[p].toInt() and 255; for (i in 0 until c) { val id = d[p + 1 + 2 * i].toInt() and 255; val k = ids.indexOf(id).coerceAtLeast(0); use[k] = (d[p + 2 + 2 * i].toInt() and 255) shr 4 }; pred = d[p + 1 + 2 * c].toInt() and 255; pt = d[p + 3 + 2 * c].toInt() and 15 }
                0xFFC0, 0xFFC1, 0xFFC2 -> throw IllegalArgumentException("this RAW is packed with lossy JPEG, which isn't supported")
            }
            o += 2 + n; if (m == 0xFFDA) break
        }
        require(comps in 1..4 && w > 0 && h > 0) { "damaged RAW data" }; at = o
    }
    /** The smaller of two. */
    private fun min(a: Int, b: Int) = if (a < b) a else b

    private var acc = 0L; private var nb = 0
    /** Fetches more bits; a stuffed zero after FF is dropped. */
    private fun fill() { while (nb <= 40) { var v = 0; if (at < end) { v = d[at].toInt() and 255; if (v == 0xFF) { val n = if (at + 1 < end) d[at + 1].toInt() and 255 else 1; if (n == 0) at += 2 else v = 0 } else at++ }; acc = (acc shl 8) or v.toLong(); nb += 8 } }
    /** Reads one difference. */
    private fun diff(t: ShortArray): Int { if (nb < 32) fill(); val e = t[((acc shr (nb - 16)) and 0xFFFF).toInt()].toInt() and 0xFFFF; nb -= e and 31; val s = e shr 5; if (s == 0) return 0; if (s == 16) return 32768; if (nb < 16) fill(); nb -= s; val v = ((acc shr nb) and ((1L shl s) - 1)).toInt(); return if (v < (1 shl (s - 1))) v - (1 shl s) + 1 else v }

    /** All values, row by row, components side by side: w · comps values per row. */
    fun decode(): ShortArray {
        val row = w * comps; val out = ShortArray(row * h); val t = Array(comps) { tables[use[it]] ?: throw IllegalArgumentException("damaged RAW data") }; val first = 1 shl (bits - pt - 1); var left = restart
        for (y in 0 until h) { val r = y * row; var fresh = y == 0
            if (restart > 0 && left == 0) { nb = 0; acc = 0; while (at + 1 < end && !((d[at].toInt() and 255) == 0xFF && (d[at + 1].toInt() and 255) in 0xD0..0xD7)) at++; at += 2; left = restart; fresh = true }
            for (x in 0 until w) for (c in 0 until comps) { val i = r + x * comps + c
                val p = if (x == 0) (if (fresh) first else out[i - row].toInt() and 0xFFFF) else { val a = out[i - comps].toInt() and 0xFFFF
                    if (fresh || pred == 1) a else { val b = out[i - row].toInt() and 0xFFFF; val e = out[i - row - comps].toInt() and 0xFFFF; when (pred) { 2 -> b; 3 -> e; 4 -> a + b - e; 5 -> a + ((b - e) shr 1); 6 -> b + ((a - e) shr 1); else -> (a + b) shr 1 } } }
                out[i] = (p + diff(t[c])).toShort() }
            if (restart > 0) left -= w }
        if (pt > 0) for (i in out.indices) out[i] = ((out[i].toInt() and 0xFFFF) shl pt).toShort()
        return out
    }
}
