package com.gradeit

import android.graphics.Canvas
import android.graphics.Paint

/** A point chosen on the picture, as the graphs see it: its number and its colour (red, green, blue 0..1) at this moment. */
class Mark(val n: Int, val r: Float, val g: Float, val b: Float)

/** Drawing and reading of the chosen points, the same everywhere so a point is recognised by its colour and number. */
object Marks {
    /** Points that can be on one picture. */
    const val MAX = 4
    /** Ring colour of point 1 to 4. */
    val COLOURS = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFD54F.toInt(), 0xFF4DD0E1.toInt(), 0xFFFF6FD8.toInt())
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    /** A ring around a place, with the point's number beside it. [r] = radius in pixels. */
    fun ring(c: Canvas, x: Float, y: Float, n: Int, r: Float) {
        p.style = Paint.Style.STROKE; p.strokeWidth = r * .55f; p.color = 0xD0000000.toInt(); c.drawCircle(x, y, r, p); p.strokeWidth = r * .3f; p.color = COLOURS[n % MAX]; c.drawCircle(x, y, r, p)
        p.textSize = r * 1.9f; p.textAlign = Paint.Align.LEFT; p.style = Paint.Style.STROKE; p.strokeWidth = r * .5f; p.color = 0xD0000000.toInt(); c.drawText("${n + 1}", x + r * 1.2f, y - r * .5f, p)
        p.style = Paint.Style.FILL; p.color = COLOURS[n % MAX]; c.drawText("${n + 1}", x + r * 1.2f, y - r * .5f, p)
    }
    /** Mean colour of the 3 × 3 pixels around a point of a small ARGB copy of the picture. */
    fun read(n: Int, at: FloatArray, px: IntArray, w: Int, h: Int): Mark {
        var r = 0; var g = 0; var b = 0; var k = 0; val cx = (at[0] * w).toInt().coerceIn(0, w - 1); val cy = (at[1] * h).toInt().coerceIn(0, h - 1)
        for (y in maxOf(0, cy - 1)..minOf(h - 1, cy + 1)) for (x in maxOf(0, cx - 1)..minOf(w - 1, cx + 1)) { val q = px[y * w + x]; r += q shr 16 and 255; g += q shr 8 and 255; b += q and 255; k++ }
        return Mark(n, r / (255f * k), g / (255f * k), b / (255f * k))
    }
    /** The same for the numbers a node receives. */
    fun read(n: Int, at: FloatArray, s: Sample): Mark {
        val c = FloatArray(3); var k = 0; val cx = (at[0] * s.w).toInt().coerceIn(0, s.w - 1); val cy = (at[1] * s.h).toInt().coerceIn(0, s.h - 1)
        for (y in maxOf(0, cy - 1)..minOf(s.h - 1, cy + 1)) for (x in maxOf(0, cx - 1)..minOf(s.w - 1, cx + 1)) { for (i in 0..2) c[i] += s.rgb[(y * s.w + x) * 3 + i].coerceIn(0f, 1f); k++ }
        return Mark(n, c[0] / k, c[1] / k, c[2] / k)
    }
}
