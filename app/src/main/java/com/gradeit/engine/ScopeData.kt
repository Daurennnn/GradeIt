package com.gradeit

import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The measuring pictures. */
enum class Scope(val label: String, val hint: String) {
    WAVE("Waveform", "Brightness from left to right as in the picture: black at the bottom, white at the top"),
    WAVE_RGB("Waveform RGB", "Red, green and blue on top of each other; white where all three agree"),
    PARADE("Parade RGB", "Red, green and blue side by side. A grey thing has three equal heights"),
    PARADE_YCC("Parade Y CB CR", "Brightness and the two colour differences side by side"),
    VECTOR("Vectorscope", "Colour only: direction is the hue, distance the strength. Skin lies along the line"),
    HISTOGRAM("Histogram", "How much of the picture has each brightness, for red, green and blue"),
    CIE("CIE chromaticity", "All visible colours, with the triangle a Rec.709 screen can show")
}

/** Counts of a scope as a picture of [w] × [h] points, ready to be drawn. */
object ScopeMath {
    /** Brightness of a dot that was hit [n] times. */
    private fun heat(n: Int, gain: Float) = min(255, (sqrt(n * gain) * 34).toInt())

    /** [px] = ARGB sample of w0 × h0. [zoom] = 2 magnifies the middle of the vectorscope. */
    fun make(kind: Scope, px: IntArray, w0: Int, h0: Int, w: Int, h: Int, zoom: Int = 1): IntArray {
        val o = IntArray(w * h); val g = 20000f / (w0 * h0) * 1.2f
        fun col(n: Int, r: Int, gg: Int, b: Int): Int { val a = heat(n, g); return if (a == 0) 0 else (0xFF shl 24) or (r * a / 255 shl 16) or (gg * a / 255 shl 8) or (b * a / 255) }
        when (kind) {
            Scope.WAVE, Scope.PARADE, Scope.PARADE_YCC, Scope.WAVE_RGB -> { val parts = if (kind == Scope.WAVE) 1 else 3; val pw = if (kind == Scope.WAVE_RGB) w else w / parts; val c = Array(parts) { IntArray(pw * h) }
                for (y in 0 until h0) for (x in 0 until w0) { val p = px[y * w0 + x]; val r = p shr 16 and 255; val gg = p shr 8 and 255; val b = p and 255; val lx = x * pw / w0; val l = (54 * r + 183 * gg + 19 * b) shr 8
                    for (k in 0 until parts) { val v = when (kind) { Scope.WAVE -> l; Scope.PARADE_YCC -> when (k) { 0 -> l; 1 -> (128 + (b - l) / 1.8556f).toInt(); else -> (128 + (r - l) / 1.5748f).toInt() }; else -> when (k) { 0 -> r; 1 -> gg; else -> b } }.coerceIn(0, 255); c[k][(h - 1 - v * (h - 1) / 255) * pw + lx]++ } }
                for (y in 0 until h) for (x in 0 until w) o[y * w + x] = when (kind) { Scope.WAVE -> col(c[0][y * pw + x], 210, 235, 215)
                    Scope.WAVE_RGB -> { val a = heat(c[0][y * pw + x], g); val b = heat(c[1][y * pw + x], g); val d = heat(c[2][y * pw + x], g); if (a + b + d == 0) 0 else (0xFF shl 24) or (a shl 16) or (b shl 8) or d }
                    else -> { val k = min(parts - 1, x / pw); val lx = x - k * pw; if (lx >= pw - 1) 0 else { val n = c[k][y * pw + lx]; if (kind == Scope.PARADE) when (k) { 0 -> col(n, 255, 70, 70); 1 -> col(n, 80, 235, 100); else -> col(n, 90, 130, 255) } else when (k) { 0 -> col(n, 220, 230, 220); 1 -> col(n, 100, 140, 255); else -> col(n, 255, 110, 110) } } } } }
            Scope.VECTOR -> { val n = IntArray(w * h); val s = min(w, h) * .5f * .9f * zoom; for (p in px) { val r = (p shr 16 and 255) / 255f; val gg = (p shr 8 and 255) / 255f; val b = (p and 255) / 255f; val l = .2126f * r + .7152f * gg + .0722f * b
                    val x = (w / 2f + (b - l) / 1.8556f * 2 * s).toInt(); val y = (h / 2f - (r - l) / 1.5748f * 2 * s).toInt(); if (x in 0 until w && y in 0 until h) n[y * w + x]++ }
                for (y in 0 until h) for (x in 0 until w) { val k = n[y * w + x]; if (k > 0) { val cb = (x - w / 2f) / (2 * s) * 1.8556f; val cr = (h / 2f - y) / (2 * s) * 1.5748f; fun q(v: Float) = ((.62f + v * 1.6f) * 255).toInt().coerceIn(40, 255)
                    o[y * w + x] = col(k, q(cr), q(-.468f * cr - .187f * cb), q(cb)) } } }
            Scope.HISTOGRAM -> { val c = Array(3) { FloatArray(w) }; for (p in px) for (k in 0..2) c[k][(p shr (16 - 8 * k) and 255) * (w - 1) / 255]++
                val m = max(1f, c.maxOf { a -> a.drop(1).dropLast(1).sortedDescending().getOrElse(w / 40) { 1f } }); for (x in 0 until w) for (y in 0 until h) { var v = 0; for (k in 0..2) if (sqrt(c[k][x] / m) * h * .92f >= h - y) v = v or (0xD0 shl (16 - 8 * k)); if (v != 0) o[y * w + x] = (0xE0 shl 24) or v } }
            Scope.CIE -> { val n = IntArray(w * h); val m = Gamut.REC709.toXyz; val e = Curve.G24; val lin = FloatArray(256) { e.decode(it / 255.0).toFloat() }
                for (p in px) { val r = lin[p shr 16 and 255]; val gg = lin[p shr 8 and 255]; val b = lin[p and 255]; val x = m[0] * r + m[1] * gg + m[2] * b; val y = m[3] * r + m[4] * gg + m[5] * b; val z = m[6] * r + m[7] * gg + m[8] * b; val s = x + y + z; if (s < .003) continue; val (i, j) = cie(x / s, y / s, w, h); if (i in 0 until w && j in 0 until h) n[j * w + i]++ }
                for (i in n.indices) if (n[i] > 0) o[i] = col(n[i], 235, 235, 235) }
        }
        return o
    }
    /** Place of a chromaticity in the CIE picture. */
    fun cie(x: Double, y: Double, w: Int, h: Int): Pair<Int, Int> { val s = min(w / .82, h / .92); return ((w - .74 * s) / 2 + x * s).toInt() to (h - .03 * s - y * s).toInt() }
    /** Edge of all visible colours, CIE 1931, 400 to 700 nm. */
    val LOCUS = floatArrayOf(.1733f, .0048f, .1714f, .0051f, .1644f, .0109f, .1566f, .0177f, .1440f, .0297f, .1241f, .0578f, .0913f, .1327f, .0454f, .2950f, .0082f, .5384f, .0139f, .7502f, .0743f, .8338f, .1547f, .8059f, .2296f, .7543f, .3016f, .6923f, .3731f, .6245f, .4441f, .5547f, .5125f, .4866f, .5752f, .4242f, .6270f, .3725f, .6658f, .3340f, .6915f, .3083f, .7079f, .2920f, .7190f, .2809f, .7260f, .2740f, .7347f, .2653f)
}
