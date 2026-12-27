package com.gradeit
import kotlin.math.*

/** Prints what the checks in run.py need: curve values, matrices and the shader header. */
fun main(a: Array<String>) {
    val o = StringBuilder("{")
    o.append("\"curves\":{" + Curve.values().joinToString(",") { c -> "\"${c.name}\":[" + (0..100).joinToString(",") { val v = it / 100.0; val x = c.decode(v); if (x.isFinite()) "%.8g".format(x) else "null" } + "]" } + "},")
    o.append("\"back\":{" + Curve.values().joinToString(",") { c -> "\"${c.name}\":" + (5..95).maxOf { val v = it / 100.0; val e = abs(c.encode(c.decode(v)) - v); if (e.isNaN() || v < c.encode(0.0) - .02) 0.0 else e } } + "},")
    o.append("\"gamuts\":{" + Gamut.values().joinToString(",") { g -> "\"${g.name}\":[" + g.to(Gamut.REC709).joinToString(",") + "]" } + "},")
    o.append("\"k\":{" + Curve.values().joinToString(",") { "\"${it.name}\":{\"kind\":${it.kind},\"low\":${if (it.isLog) it.decode(it.k[4]) else 0.0},\"k\":[${it.k.joinToString(",")}]}" } + "},")
    o.append("\"tone\":[${Cst.TONE_S},${Cst.TONE_P},${Cst.TONE_K},${Cst.tone(.18)}],\"p\":{" + P.ALL.joinToString(",") { "\"${it.name}\":[${it.ordinal},${it.min},${it.max},${it.def}]" } + "},")
    o.append("\"header\":\"" + P.header().replace("\n", "\\n") + "\"}")
    java.io.File(a[0]).writeText(o.toString())
}
