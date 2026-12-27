package com.gradeit

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** A small sample of a picture as a node receives it: red, green, blue one after the other, w × h. */
class Sample(val rgb: FloatArray, val w: Int, val h: Int)

/** Automatic corrections: they only move the ordinary controls, so everything stays visible and can be changed. */
object Auto {
    /** All values of one colour, sorted. */
    private fun parts(s: Sample, c: Int): FloatArray = FloatArray(s.rgb.size / 3) { s.rgb[it * 3 + c] }.also { it.sort() }
    /** The value below which the share [q] lies. */
    private fun at(a: FloatArray, q: Float) = a[(q * (a.size - 1)).toInt()]

    /** Whether a picture looks like untreated log: no real black, no real white, weak colours. Fog looks the same, so it is only a hint. */
    fun looksLog(s: Sample): Boolean { val g = parts(s, 1); var sat = 0f; val n = s.rgb.size / 3; for (i in 0 until n) { val a = s.rgb[i * 3]; val b = s.rgb[i * 3 + 1]; val c = s.rgb[i * 3 + 2]; val m = max(a, max(b, c)); if (m > 0) sat += (m - min(a, min(b, c))) / m }; return at(g, .01f) > .07f && at(g, .995f) < .84f && at(g, .995f) > .3f && sat / n < .42f }

    /**
     * Which values in the nodes become a good black and a good white in the finished picture. For log clips that are transformed last, this is far from
     * 0 and 1: in Apple Log, screen white already lies near 0.75, and stretching the picture to 1 would burn it out.
     */
    fun ends(i: Input, lut: CubeLut?): Pair<Float, Float> {
        val raw = i.source == Source.RAW; if (i.first || !i.source.flat) return .02f to .93f
        val c = if (raw) Curve.DI else i.source.curve; val e = if (raw) 1.0 else 2.0.pow(i.exposure.toDouble()); val g = Curve.G24
        fun out(x: Float): Float = if (lut != null) lut.data[(x * (lut.n - 1) + .5f).toInt().coerceIn(0, lut.n - 1) * (lut.n * lut.n + lut.n + 1) * 3 + 1] else if (i.source == Source.SAMSUNG_LOG) x else { val l = c.decode(x.toDouble()) * e; g.encode(if (i.tone) Cst.tone(l) else l).toFloat() }
        val t = FloatArray(256) { out(it / 255f) }; val lo = t.indices.lastOrNull { t[it] <= .02f } ?: 0; val hi = t.indices.firstOrNull { t[it] >= .93f } ?: 255; return if (hi - lo < 30) .02f to .93f else lo / 255f to hi / 255f
    }

    /** Black, white and a neutral middle: lift, gain and gamma from the darkest, brightest and middle values. */
    fun balance(s: Sample, n: Node, dark: Float = .02f, bright: Float = .93f) {
        val lo = FloatArray(3); val hi = FloatArray(3); val mid = FloatArray(3); for (c in 0..2) { val a = parts(s, c); lo[c] = at(a, .004f); hi[c] = at(a, .996f); mid[c] = at(a, .5f) }
        val span = hi.max() - lo.min(); if (span < .02f) return
        // Half way towards the full range keeps foggy and dark scenes what they are.
        val black = lo.min() + (dark - lo.min()) * .65f; val white = min(1f, hi.max() + (bright - hi.max()) * .75f)
        val gains = FloatArray(3); val lifts = FloatArray(3); for (c in 0..2) { val r = max(.05f, hi[c] - lo[c]); val k = ((white - black) / r).coerceIn(.6f, 1.9f); gains[c] = 1 + (k - 1); lifts[c] = black - lo[c] * k }
        // lift l and gain g give  x·g + l·(1 − x), so g − l = k.
        val names = listOf(Triple(P.LIFT_R, P.GAIN_R, P.GAMMA_R), Triple(P.LIFT_G, P.GAIN_G, P.GAMMA_G), Triple(P.LIFT_B, P.GAIN_B, P.GAMMA_B)); for (c in 0..2) { n[names[c].first] = lifts[c]; n[names[c].second] = gains[c] + lifts[c] }
        val m = FloatArray(3) { (mid[it] * gains[it] + lifts[it]).coerceIn(.02f, .98f) }; val y = .2126f * m[0] + .7152f * m[1] + .0722f * m[2]; for (c in 0..2) { val g = (Math.log(y.toDouble()) / Math.log(m[c].toDouble())).toFloat(); if (m[c] in .06f.. .94f && kotlin.math.abs(m[c] - y) < .12f) n[names[c].third] = (-Math.log(g.toDouble()) / Math.log(2.0) / 1.6).toFloat().coerceIn(-.25f, .25f) * .7f }
        n[P.LUMMIX] = 0f
    }
    /** Makes [p] (a point that should be grey) grey with temperature and tint. */
    fun white(p: FloatArray, n: Node, log: Boolean) { val y = .2126f * p[0] + .7152f * p[1] + .0722f * p[2]; if (y < .01f) return; val r = if (log) (p[0] - y) / .25f else (p[0] / y - 1) / .8f; val b = if (log) (p[2] - y) / .25f else (p[2] / y - 1) / .8f; val g = if (log) (p[1] - y) / .25f else (p[1] / y - 1) / .8f
        // Shader: red +.35 T +.12 M, green −.24 M, blue −.35 T +.12 M; the opposite of what the point shows.
        n[P.TINT] = n[P.TINT] + g / .24f * .9f; n[P.TEMP] = n[P.TEMP] - (r - b) / .7f }
    /** Brightness, contrast and colours of [s] brought towards those of [ref]. */
    fun match(s: Sample, ref: Sample, n: Node) { val names = listOf(P.LIFT_R to P.GAIN_R, P.LIFT_G to P.GAIN_G, P.LIFT_B to P.GAIN_B); for (c in 0..2) { val a = parts(s, c); val b = parts(ref, c); val a1 = at(a, .1f); val a2 = at(a, .9f); val b1 = at(b, .1f); val b2 = at(b, .9f); val k = ((b2 - b1) / max(.04f, a2 - a1)).coerceIn(.4f, 2.4f); val o = (b1 + b2) / 2 - (a1 + a2) / 2 * k; n[names[c].first] = o; n[names[c].second] = k + o }; n[P.LUMMIX] = 0f }
}
