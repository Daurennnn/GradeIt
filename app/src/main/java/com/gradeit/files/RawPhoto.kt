package com.gradeit

import android.content.Context
import android.net.Uri
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** A picture made of light: linear Rec.2020, middle grey at 0.18, four 16-bit floats per pixel, upright. */
class Light(val w: Int, val h: Int, val px: ShortArray)

/**
 * Reads DNG photos: Bayer data and finished RGB ("linear DNG", as Expert RAW and ProRAW use), plain, packed with lossless JPEG or deflate, in strips or
 * tiles, 8 to 16 bits. What other makers write (CR3, NEF, ARW …) is closed; for those Android's own preview is used instead.
 */
class RawPhoto private constructor(private val ch: FileChannel) {
    private var bo: ByteOrder = ByteOrder.LITTLE_ENDIAN
    private inner class Tag(val type: Int, val n: Int, val at: ByteBuffer) {
        private val size = when (type) { 1, 2, 6, 7 -> 1; 3, 8 -> 2; 5, 10, 12 -> 8; else -> 4 }
        val data: ByteBuffer by lazy { if (size.toLong() * n <= 4) at else bytes(at.getInt(0).toLong() and 0xFFFFFFFFL, size * n) }
        fun num(i: Int = 0): Double = when (type) { 1, 7 -> (data.get(i).toInt() and 255).toDouble(); 3 -> (data.getShort(2 * i).toInt() and 0xFFFF).toDouble(); 8 -> data.getShort(2 * i).toDouble(); 4, 13 -> (data.getInt(4 * i).toLong() and 0xFFFFFFFFL).toDouble()
            5 -> (data.getInt(8 * i).toLong() and 0xFFFFFFFFL).toDouble() / max(1L, data.getInt(8 * i + 4).toLong() and 0xFFFFFFFFL); 10 -> data.getInt(8 * i).toDouble() / data.getInt(8 * i + 4).let { if (it == 0) 1 else it }; 11 -> data.getFloat(4 * i).toDouble(); 12 -> data.getDouble(8 * i); else -> data.getInt(4 * i).toDouble() }
        fun int(i: Int = 0) = num(i).toInt()
        fun all() = DoubleArray(n) { num(it) }
    }
    /** Reads a part of the file. */
    private fun bytes(off: Long, n: Int): ByteBuffer { require(n in 0..400_000_000) { "damaged file" }; val b = ByteBuffer.allocate(n); while (b.hasRemaining()) if (ch.read(b, off + b.position()) < 0) break; b.flip(); return b.order(bo) }
    /** Reads a directory: field number → content. */
    private fun ifd(off: Long): Map<Int, Tag> { val n = bytes(off, 2).getShort(0).toInt() and 0xFFFF; val b = bytes(off + 2, 12 * n)
        return (0 until n).associate { i -> val o = 12 * i; val v = ByteBuffer.wrap(ByteArray(4) { b.get(o + 8 + it) }).order(bo); (b.getShort(o).toInt() and 0xFFFF) to Tag(b.getShort(o + 2).toInt(), b.getInt(o + 4), v) } }

    private val main: Map<Int, Tag>; private val raw: Map<Int, Tag>
    /** Size as stored, EXIF orientation. */
    val w: Int; val h: Int; val turn: Int
    init {
        val hd = bytes(0, 8); bo = if (hd.get(0) == 'I'.code.toByte()) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN; hd.order(bo); require(hd.getShort(2).toInt() == 42) { "not a DNG file" }
        main = ifd(hd.getInt(4).toLong() and 0xFFFFFFFFL); require(50706 in main) { "not a DNG file" }
        val subs = main[330]?.let { t -> (0 until t.n).map { ifd(t.num(it).toLong()) } } ?: emptyList()
        // The real picture: colour filter or linear RGB, the largest one.
        raw = (listOf(main) + subs).filter { it[262]?.int() in listOf(32803, 34892) && (it[254]?.int() ?: 0) and 1 == 0 }.maxByOrNull { it[256]!!.num() * it[257]!!.num() } ?: throw IllegalArgumentException("no RAW picture in this file")
        w = raw[256]!!.int(); h = raw[257]!!.int(); turn = main[274]?.int() ?: 1
    }

    /** All samples as 16-bit values, [spp] per pixel. */
    private fun samples(spp: Int): ShortArray {
        val bits = raw[258]?.int() ?: 16; val comp = raw[259]?.int() ?: 1; val fmt = raw[339]?.int() ?: 1; val tiled = 322 in raw; val tw = if (tiled) raw[322]!!.int() else w; val th = if (tiled) raw[323]!!.int() else min(h, raw[278]?.int() ?: h)
        val off = (raw[324] ?: raw[273])!!.all(); val len = (raw[325] ?: raw[279])!!.all(); val across = (w + tw - 1) / tw; val out = ShortArray(w * h * spp)
        require(comp in listOf(1, 7, 8, 32946)) { if (comp == 52546) "this RAW is packed with JPEG XL, which isn't supported yet" else if (comp == 34892) "this RAW is packed with lossy JPEG, which isn't supported" else "unknown RAW packing ($comp)" }
        require(fmt == 1 && bits in 8..16) { "RAW with $bits bits per value isn't supported" }
        val predictor = raw[317]?.int() ?: 1
        Par.rows(off.size, 1) { a, b -> for (i in a until b) { val x0 = i % across * tw; val y0 = i / across * th; val cw = min(tw, w - x0); val rows = min(th, h - y0); if (rows <= 0) continue
            val d = bytes(off[i].toLong(), len[i].toInt()).array()
            if (comp == 7) { val j = Ljpg(d, 0, d.size); val v = j.decode(); val per = j.w * j.comps               // a tile may hide two Bayer columns or rows in its components
                val need = tw * spp; for (y in 0 until rows) for (x in 0 until cw * spp) { val k = y * need + x; if (k < v.size && (per == need || per * j.h >= need * rows)) out[((y0 + y) * w + x0) * spp + x] = v[k] }
            } else {
                val u = if (comp == 1) d else { val inf = java.util.zip.Inflater(); inf.setInput(d); val r = ByteArray((tw * spp * bits + 7) / 8 * th); var p = 0; while (p < r.size) { val q = inf.inflate(r, p, r.size - p); if (q <= 0) break; p += q }; inf.end(); r }
                val rowBytes = (tw * spp * bits + 7) / 8; val little = bo == ByteOrder.LITTLE_ENDIAN
                for (y in 0 until rows) { val o = ((y0 + y) * w + x0) * spp; val r = y * rowBytes; if (r + rowBytes > u.size + 1) break
                    when (bits) { 8 -> for (x in 0 until cw * spp) out[o + x] = (u[r + x].toInt() and 255).toShort()
                        16 -> for (x in 0 until cw * spp) { val q = r + 2 * x; val p = u[q].toInt() and 255; val s = u[q + 1].toInt() and 255; out[o + x] = (if (little) p or (s shl 8) else (p shl 8) or s).toShort() }
                        else -> { var acc = 0L; var nb = 0; var q = r; for (x in 0 until cw * spp) { while (nb < bits) { acc = (acc shl 8) or (u[q++].toLong() and 255); nb += 8 }; nb -= bits; out[o + x] = ((acc shr nb) and ((1L shl bits) - 1)).toShort() } } }
                    if (predictor == 2) for (x in spp until cw * spp) out[o + x] = (out[o + x] + out[o + x - spp]).toShort() } } } }
        return out
    }

    /** Lens shading tables (GainMap in OpcodeList2), one per Bayer position. */
    private class Shade(val rows: Int, val cols: Int, val v: FloatArray) { fun at(u: Float, t: Float): Float { val x = u * (cols - 1); val y = t * (rows - 1); val i = x.toInt().coerceIn(0, cols - 2); val j = y.toInt().coerceIn(0, rows - 2); val a = x - i; val b = y - j; val o = j * cols + i
        return (v[o] * (1 - a) + v[o + 1] * a) * (1 - b) + (v[o + cols] * (1 - a) + v[o + cols + 1] * a) * b } }
    /** Reads the lens shading tables. */
    private fun shading(): Array<Shade?> { val s = arrayOfNulls<Shade>(4); val g = raw[51009]?.data?.duplicate()?.order(ByteOrder.BIG_ENDIAN) ?: return s; runCatching { var o = 4
        repeat(g.getInt(0)) { val n = g.getInt(o + 12); if (g.getInt(o) == 9) { val q = o + 16; val top = g.getInt(q); val left = g.getInt(q + 4); val rp = g.getInt(q + 24); val cp = g.getInt(q + 28); val rows = g.getInt(q + 32); val cols = g.getInt(q + 36)
            if (rows > 1 && cols > 1) { val t = Shade(rows, cols, FloatArray(rows * cols) { g.getFloat(q + 76 + 4 * it) }); if (rp == 1 && cp == 1) for (k in 0..3) s[k] = t else s[(top and 1) * 2 + (left and 1)] = t } }; o += 16 + n } }; return s }

    /** Camera colours after white balance → linear Rec.2020, from the matrices in the file. */
    private fun matrix(neutral: DoubleArray): DoubleArray {
        val m = { t: Int -> main[t]?.all()?.takeIf { a -> a.size == 9 && a.any { it != 0.0 } } }; val c1 = m(50721); val c2 = m(50722); val f1 = m(50964); val f2 = m(50965)
        fun kelvin(i: Int) = when (i) { 17, 3 -> 2856.0; 24 -> 3200.0; 2, 14 -> 4200.0; 23 -> 5003.0; 20, 1, 4, 9 -> 5503.0; 22, 11 -> 7504.0; else -> 6504.0 }
        fun mix(a: DoubleArray?, b: DoubleArray?, t: Double) = if (a == null) b else if (b == null) a else DoubleArray(9) { a[it] * (1 - t) + b[it] * t }
        var t = 0.0; if (c1 != null && c2 != null) { val a = 1 / kelvin(main[50778]?.int() ?: 17); val b = 1 / kelvin(main[50779]?.int() ?: 21); if (a != b) { t = .5; repeat(6) { val v = Mat.inv(mix(c1, c2, t)!!); val q = DoubleArray(3) { r -> (0..2).sumOf { v[r * 3 + it] * neutral[it] } }; val s = q.sum(); val n = (q[0] / s - .3320) / (.1858 - q[1] / s); val k = (449 * n * n * n + 3525 * n * n + 6823.3 * n + 5520.33).coerceIn(2000.0, 12000.0); t = ((1 / k - a) / (b - a)).coerceIn(0.0, 1.0) } } }
        fun norm(q: DoubleArray) = DoubleArray(9) { val r = it / 3 * 3; q[it] / (q[r] + q[r + 1] + q[r + 2]) }
        val id = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0); val fm = mix(f1, f2, t); val cm = mix(c1, c2, t)
        // Forward matrices lead to XYZ under D50, colour matrices away from XYZ. Rows are scaled so grey stays grey.
        val r = runCatching { if (fm != null) Mat.mul(XYZ50_TO_2020, fm) else if (cm != null) Mat.inv(norm(Mat.mul(cm, Gamut.REC2020.toXyz))) else id }.getOrDefault(id)
        return if (r.all { it.isFinite() && kotlin.math.abs(it) < 10 }) norm(r) else id
    }

    /** Develops the photo. [maxSide] limits the longer side; half size and smaller are made from averaged pixels, which is fast and clean. */
    fun light(maxSide: Int): Light {
        val spp = raw[277]?.int() ?: 1; val cfaPic = raw[262]!!.int() == 32803; require(if (cfaPic) spp == 1 else spp == 3) { "unknown RAW layout" }; val s = samples(spp)
        val bl = raw[50714]?.all() ?: doubleArrayOf(0.0); val white = raw[50717]?.all() ?: doubleArrayOf(((1 shl (raw[258]?.int() ?: 16)) - 1).toDouble()); val lin = raw[50712]?.data?.let { d -> ShortArray(raw[50712]!!.n) { d.getShort(2 * it) } }
        val neutral = main[50728]?.all()?.takeIf { it.size == 3 && it.all { v -> v > 0 } } ?: main[50729]?.let { doubleArrayOf(.5, 1.0, .5) } ?: doubleArrayOf(1.0, 1.0, 1.0)
        val gm = neutral.max(); val wb = FloatArray(3) { (gm / neutral[it]).toFloat() }; val m = matrix(neutral).map { it.toFloat() }.toFloatArray(); val sh = shading()
        val cfa = (raw[33422]?.all() ?: doubleArrayOf(0.0, 1.0, 1.0, 2.0)).map { it.toInt() }.toIntArray(); val k0 = 2.0.pow((main[50730]?.num() ?: 0.0)).toFloat() * (if (cfaPic) BRIGHT else 1.6f)
        val crop = raw[50719]?.let { o -> raw[50720]?.let { z -> intArrayOf(o.int(0), o.int(1), z.int(0), z.int(1)) } }?.takeIf { it[2] in 1..w && it[3] in 1..h && it[0] + it[2] <= w && it[1] + it[3] <= h } ?: intArrayOf(0, 0, w, h)
        val x0 = crop[0] and 1.inv(); val y0 = crop[1] and 1.inv(); val cw = crop[2]; val chh = crop[3]
        var f = 1; while (max(cw, chh) / f > maxSide || cw.toLong() * chh / f / f > MAX_PIXELS) f++; if (cfaPic && f > 1 && f % 2 == 1) f++
        val ow = cw / f; val oh = chh / f; val side = turn in 5..8; val rw = if (side) oh else ow; val rh = if (side) ow else oh; val out = ShortArray(rw * rh * 4); val one = android.util.Half.toHalf(1f)
        fun put(x: Int, y: Int, r0: Float, g0: Float, b0: Float) {                      // white balance done, 0..1
            // Where a colour is burnt out, all three stop at the same height, or highlights would turn pink.
            val r = min(r0, 1f); val g = min(g0, 1f); val b = min(b0, 1f)
            val dx = when (turn) { 2, 3 -> ow - 1 - x; 6, 7 -> oh - 1 - y; 5, 8 -> y; else -> x }; val dy = when (turn) { 3, 4 -> oh - 1 - y; 6, 5 -> x; 7, 8 -> ow - 1 - x; else -> y }; val o = (dy * rw + dx) * 4
            out[o] = android.util.Half.toHalf((m[0] * r + m[1] * g + m[2] * b) * k0); out[o + 1] = android.util.Half.toHalf((m[3] * r + m[4] * g + m[5] * b) * k0); out[o + 2] = android.util.Half.toHalf((m[6] * r + m[7] * g + m[8] * b) * k0); out[o + 3] = one }
        if (!cfaPic) { val b0 = FloatArray(3) { bl.getOrElse(it) { bl[0] }.toFloat() }; val sc = FloatArray(3) { 1f / (white.getOrElse(it) { white[0] }.toFloat() - b0[it]) }
            Par.rows(oh, 16) { a, b -> for (y in a until b) for (x in 0 until ow) { var r = 0f; var g = 0f; var c = 0f; for (j in 0 until f) for (i in 0 until f) { val q = ((y0 + y * f + j) * w + x0 + x * f + i) * 3; fun v(k: Int): Float { var z = s[q + k].toInt() and 0xFFFF; if (lin != null) z = lin[min(z, lin.size - 1)].toInt() and 0xFFFF; return (z - b0[k]) * sc[k] * wb[k] }; r += v(0); g += v(1); c += v(2) }; val n = 1f / (f * f); put(x, y, r * n, g * n, c * n) } }
            return Light(rw, rh, out) }
        val black = FloatArray(4) { bl.getOrElse(it) { bl[0] }.toFloat() }; val wt = white[0].toFloat()
        /** One sensor value, ready for colour. */
        fun v(x: Int, y: Int): Float { val c = (y and 1) * 2 + (x and 1); var z = s[y * w + x].toInt() and 0xFFFF; if (lin != null) z = lin[min(z, lin.size - 1)].toInt() and 0xFFFF; var q = (z - black[c]) / (wt - black[c]) * wb[cfa[c]]; sh[c]?.let { q *= it.at(x / (w - 1f), y / (h - 1f)) }; return min(q, 1f) }
        if (f > 1) Par.rows(oh, 8) { a, b -> for (y in a until b) for (x in 0 until ow) { val t = FloatArray(3); val n = IntArray(3); for (j in 0 until f) for (i in 0 until f) { val xx = min(w - 1, x0 + x * f + i); val yy = min(h - 1, y0 + y * f + j); val c = cfa[(yy and 1) * 2 + (xx and 1)]; t[c] += v(xx, yy); n[c]++ }; put(x, y, t[0] / max(1, n[0]), t[1] / max(1, n[1]), t[2] / max(1, n[2])) } }
        else demosaic(::v, cfa, x0, y0, ow, oh, ::put)
        return Light(rw, rh, out)
    }

    /** Fills in the two missing colours of every pixel with the 5 × 5 filters of Malvar, He and Cutler, then calms coloured specks. */
    private fun demosaic(v: (Int, Int) -> Float, cfa: IntArray, x0: Int, y0: Int, ow: Int, oh: Int, put: (Int, Int, Float, Float, Float) -> Unit) {
        fun mir(a: Int, m: Int) = if (a < 0) -a else if (a >= m) 2 * m - 2 - a else a
        val np = (raw[51041] ?: main[51041])?.all(); val ns = np?.getOrNull(0)?.toFloat() ?: 1e-4f; val no = np?.getOrNull(1)?.toFloat() ?: 1e-6f
        Par.rows(oh, 32) { a, b -> val n = b - a + 4; val R = FloatArray(ow * n); val G = FloatArray(ow * n); val B = FloatArray(ow * n)
            val l = Array(5) { FloatArray(ow + 4) }; fun row(j: Int, o: FloatArray) { val yy = mir(j, h); for (x in -2 until ow + 2) o[x + 2] = v(mir(x0 + x, w), yy) }; for (i in 0..4) row(y0 + a - 2 + i - 2, l[i])
            for (j in 0 until n) { val yy = y0 + a - 2 + j; if (j > 0) { val t = l[0]; for (i in 0..3) l[i] = l[i + 1]; l[4] = t; row(yy + 2, t) }; val c = l[2]; val u = l[1]; val d = l[3]; val uu = l[0]; val dd = l[4]
                for (x in 0 until ow) { val q = x + 2; val o = j * ow + x; val p = c[q]; val ro = (mir(yy, h) and 1) * 2; val xi = (x0 + x) and 1; val col = cfa[ro + xi]; val cross = c[q - 2] + c[q + 2] + uu[q] + dd[q]; val dia = u[q - 1] + u[q + 1] + d[q - 1] + d[q + 1]
                    if (col == 1) { val hor = (5 * p + 4 * (c[q - 1] + c[q + 1]) - c[q - 2] - c[q + 2] - dia + .5f * (uu[q] + dd[q])) / 8; val ver = (5 * p + 4 * (u[q] + d[q]) - uu[q] - dd[q] - dia + .5f * (c[q - 2] + c[q + 2])) / 8; G[o] = p; if (cfa[ro + 1 - xi] == 0) { R[o] = hor; B[o] = ver } else { B[o] = hor; R[o] = ver } }
                    else { G[o] = (4 * p + 2 * (c[q - 1] + c[q + 1] + u[q] + d[q]) - cross) / 8; val e = (6 * p + 2 * dia - 1.5f * cross) / 8; if (col == 0) { R[o] = p; B[o] = e } else { B[o] = p; R[o] = e } } } }
            for (y in 2 until n - 2) for (x in 0 until ow) { val o = y * ow + x; val yc = (R[o] + 2 * G[o] + B[o]) / 4; val lim = 30 * (ns * max(0f, yc) + no) + .003f * yc * yc; var cr = 0f; var cb = 0f; var wt = 0f
                for (j in -2..2) for (i in -2..2) { val xx = (x + i).coerceIn(0, ow - 1); val q = (y + j) * ow + xx; val z = (R[q] + 2 * G[q] + B[q]) / 4; val e = (z - yc) * (z - yc); if (e < lim) { val g = 1 - e / lim; cr += g * (R[q] - z); cb += g * (B[q] - z); wt += g } }
                if (wt <= 0f) { cr = R[o] - yc; cb = B[o] - yc; wt = 1f }; val r = yc + cr / wt; val bb = yc + cb / wt; put(x, a + y - 2, r, 2 * yc - (r + bb) / 2, bb) } }
    }

    companion object {
        /** Phones expose RAW darker than their JPEGs, to keep highlights; this brings grey back to where it belongs. */
        private const val BRIGHT = 2.2f
        /** Largest picture made at once; above it four pixels become one. */
        private const val MAX_PIXELS = 26_000_000L
        private val XYZ50_TO_2020: DoubleArray by lazy { Mat.mul(Mat.inv(Gamut.REC2020.toXyz), doubleArrayOf(.9555766, -.0230393, .0631636, -.0282895, 1.0099416, .0210077, .0122982, -.0204830, 1.3299098)) }      // Bradford, D50 to D65
        /** Runs [f] with an opened DNG. */
        fun <T> open(ctx: Context, uri: Uri, f: (RawPhoto) -> T): T = ctx.contentResolver.openFileDescriptor(uri, "r")!!.use { p -> FileInputStream(p.fileDescriptor).channel.use { f(RawPhoto(it)) } }
        fun of(ch: FileChannel) = RawPhoto(ch)
    }
}
