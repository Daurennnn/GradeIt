package com.gradeit

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// What the person has set, without any Android or graphics code: nodes, windows, curves, keyframes. All of it is kept as JSON.

/** A power window. Positions are shares of the picture, sizes shares of its height; [pts] = corners of a polygon or curve, relative to the middle. */
class Win(var shape: Shape = Shape.CIRCLE, var x: Float = .5f, var y: Float = .5f, var w: Float = .25f, var h: Float = .25f, var rot: Float = 0f, var soft: Float = .15f,
          var invert: Boolean = false, var subtract: Boolean = false, var opacity: Float = 1f, var on: Boolean = true, val pts: ArrayList<FloatArray> = ArrayList(),
          /** Path of the tracker: time in ms → shift x, y, size factor, turn in degrees, against the window as drawn. */
          val track: java.util.TreeMap<Long, FloatArray> = java.util.TreeMap()) {
    /** A copy that can be changed on its own. */
    fun copy() = Win(shape, x, y, w, h, rot, soft, invert, subtract, opacity, on, ArrayList(pts.map { it.copyOf() }), java.util.TreeMap(track))
    /** The window at a time of the clip, moved by its tracked path. */
    fun at(ms: Long): Win { if (track.isEmpty()) return this; val t = lerp(track, ms); return copy().also { it.x = x + t[0]; it.y = y + t[1]; it.w = w * t[2]; it.h = h * t[2]; it.rot = rot + t[3]
        if (t[2] != 1f || t[3] != 0f) it.pts.forEachIndexed { i, p -> val a = Math.toRadians(t[3].toDouble()); val c = Math.cos(a).toFloat(); val s = Math.sin(a).toFloat(); it.pts[i] = floatArrayOf((p[0] * c - p[1] * s) * t[2], (p[0] * s + p[1] * c) * t[2]) } } }
    /** As text for the file. */
    fun toJson() = JSONObject().put("s", shape.name).put("x", x.toDouble()).put("y", y.toDouble()).put("w", w.toDouble()).put("h", h.toDouble()).put("r", rot.toDouble()).put("f", soft.toDouble())
        .put("i", invert).put("m", subtract).put("o", opacity.toDouble()).put("on", on).put("p", points(pts)).put("t", JSONArray().apply { track.forEach { (k, v) -> put(JSONArray().put(k).apply { v.forEach { put(it.toDouble()) } }) } })
    companion object {
        fun from(o: JSONObject) = Win(Shape.valueOf(o.getString("s")), o.f("x"), o.f("y"), o.f("w"), o.f("h"), o.f("r"), o.f("f"), o.optBoolean("i"), o.optBoolean("m"), o.f("o", 1f), o.optBoolean("on", true), points(o.optJSONArray("p")),
            java.util.TreeMap<Long, FloatArray>().apply { o.optJSONArray("t")?.let { a -> for (i in 0 until a.length()) { val r = a.getJSONArray(i); put(r.getLong(0), FloatArray(4) { r.getDouble(it + 1).toFloat() }) } } })
    }
}

/** One node: a set of corrections with its own selection. */
class Node(var name: String = "", var on: Boolean = true, var join: Join = Join.SERIAL, var mix: Mix = Mix.NORMAL, val v: FloatArray = defaults(), var lut: String = "",
           val curves: Array<ArrayList<FloatArray>> = Array(Cv.ALL.size) { ArrayList() },
           /** Colour warper: moved points as hue (0..1), saturation (0..1), new hue shift, saturation factor, brightness shift. */
           val warp: ArrayList<FloatArray> = ArrayList(), val wins: ArrayList<Win> = ArrayList(),
           /** Keyframes: control → time in ms → value. Between two keyframes the value changes evenly. */
           val keys: java.util.TreeMap<P, java.util.TreeMap<Long, FloatArray>> = java.util.TreeMap(), var kind: Kind = Kind.NODE) {
    /** Only for a matte: its picture ([Mattes]). Only for a key mixer: how. */
    var matte = ""; var keyMix = KeyMix.ADD
    /** Where the person has put the node in the tree, in dp; NaN = it finds its own place. */
    var x = Float.NaN; var y = 0f
    /** Number of the node, never used twice in a grade; where its picture comes from (0 = the clip); the node whose selection it takes over (0 = none), and whether the opposite of it. See Graph.kt. */
    var id = 0; val src = ArrayList<Int>(); var keyFrom = 0; var keyInv = true
    /** Takes over the connections of [o], but not its number. */
    fun wired(o: Node): Node { val l = o.src.toList(); src.clear(); src.addAll(l); join = o.join; mix = o.mix; keyFrom = o.keyFrom; keyInv = o.keyInv; x = o.x; y = o.y; return this }
    operator fun get(p: P) = v[p.ordinal]
    operator fun set(p: P, x: Float) { v[p.ordinal] = x.coerceIn(p.min, p.max) }
    /** Whether one of these controls does something. */
    fun has(vararg p: P) = p.any { v[it.ordinal] != it.def || it in keys }
    /** All values at a time of the clip. */
    fun at(ms: Long): FloatArray { if (keys.isEmpty()) return v; val o = v.copyOf(); keys.forEach { (p, m) -> if (m.isNotEmpty()) o[p.ordinal] = lerp(m, ms)[0] }; return o }
    /** Changes nothing: the engine skips it. */
    val idle: Boolean get() = lut.isEmpty() && curves.all { it.isEmpty() } && warp.isEmpty() && P.ALL.all { p -> v[p.ordinal] == p.def && p !in keys || p.name.startsWith("Q_") || p == P.LUT_MIX || p == P.KEY_GAIN }
    val selects: Boolean get() = v[P.Q_ON.ordinal] > .5f || wins.any { it.on }
    /** A copy the graphics thread can read while the person goes on changing this one. */
    fun copy() = Node(name, on, join, mix, v.copyOf(), lut, Array(curves.size) { c -> ArrayList(curves[c].map { it.copyOf() }) }, ArrayList(warp.map { it.copyOf() }), ArrayList(wins.map { it.copy() }), java.util.TreeMap<P, java.util.TreeMap<Long, FloatArray>>().apply { this@Node.keys.forEach { (k, m) -> put(k, java.util.TreeMap(m)) } }, kind).also { it.wired(this); it.id = id; it.matte = matte; it.keyMix = keyMix }
    /** As text for the file; only what differs from the start. */
    fun toJson(): JSONObject {
        val vals = JSONObject(); for (p in P.ALL) if (v[p.ordinal] != p.def) vals.put(p.name, v[p.ordinal].toDouble())
        val cs = JSONObject(); for (c in Cv.ALL) if (curves[c.ordinal].isNotEmpty()) cs.put(c.name, points(curves[c.ordinal]))
        val ks = JSONObject(); keys.forEach { (p, m) -> ks.put(p.name, JSONArray().apply { m.forEach { (t, x) -> put(JSONArray().put(t).put(x[0].toDouble())) } }) }
        return JSONObject().put("n", name).put("on", on).put("j", join.name).put("b", mix.name).put("v", vals).put("l", lut).put("c", cs).put("w", points(warp)).put("win", JSONArray().apply { wins.forEach { put(it.toJson()) } }).put("k", ks).put("id", id).put("in", JSONArray(src)).put("kf", keyFrom).put("ki", keyInv).apply { if (kind != Kind.NODE) put("kd", kind.name); if (matte.isNotEmpty()) put("mt", matte); if (keyMix != KeyMix.ADD) put("km", keyMix.name); if (!x.isNaN()) put("x", x.toDouble()).put("y", y.toDouble()) }
    }
    companion object {
        fun defaults() = FloatArray(P.ALL.size) { P.ALL[it].def }
        /** Unknown names (from a newer version) are left out instead of failing. */
        fun from(o: JSONObject): Node {
            val n = Node(o.optString("n"), o.optBoolean("on", true), pick(o.optString("j"), Join.SERIAL), pick(o.optString("b"), Mix.NORMAL), lut = o.optString("l"))
            o.optJSONObject("v")?.let { j -> for (k in j.keys()) P.ALL.firstOrNull { it.name == k }?.let { n[it] = j.getDouble(k).toFloat() } }
            o.optJSONObject("c")?.let { j -> for (k in j.keys()) Cv.ALL.firstOrNull { it.name == k }?.let { n.curves[it.ordinal].addAll(points(j.getJSONArray(k))) } }
            n.warp.addAll(points(o.optJSONArray("w"))); o.optJSONArray("win")?.let { a -> for (i in 0 until a.length()) n.wins.add(Win.from(a.getJSONObject(i))) }
            o.optJSONObject("k")?.let { j -> for (k in j.keys()) P.ALL.firstOrNull { it.name == k }?.let { p -> val a = j.getJSONArray(k); n.keys[p] = java.util.TreeMap<Long, FloatArray>().apply { for (i in 0 until a.length()) { val r = a.getJSONArray(i); put(r.getLong(0), floatArrayOf(r.getDouble(1).toFloat())) } } } }
            n.id = o.optInt("id"); o.optJSONArray("in")?.let { a -> for (i in 0 until a.length()) n.src.add(a.getInt(i)) }; n.keyFrom = o.optInt("kf"); n.keyInv = o.optBoolean("ki", true); n.kind = pick(o.optString("kd"), Kind.NODE); n.matte = o.optString("mt"); n.keyMix = pick(o.optString("km"), KeyMix.ADD); if (o.has("x")) { n.x = o.f("x"); n.y = o.f("y") }
            return n
        }
    }
}

/** A whole grade: the nodes in the order they are calculated, and [out], the end where their pictures come together. */
class Grade(val nodes: ArrayList<Node> = arrayListOf(Node()), val out: Node = Node("Output")) {
    init { if (nodes.all { it.id == 0 }) chain() else tidy() }
    /** A copy that can be changed on its own. */
    fun copy() = Grade(ArrayList(nodes.map { it.copy() }), out.copy())
    val touched: Boolean get() = nodes.any { !it.idle || it.selects || it.kind != Kind.NODE }
    /** As text for the file. */
    fun toJson() = JSONObject().put("nodes", JSONArray().apply { nodes.forEach { put(it.toJson()) } }).put("out", out.toJson())
    companion object {
        fun from(o: JSONObject): Grade { val a = o.optJSONArray("nodes") ?: JSONArray(); return Grade(ArrayList((0 until a.length()).map { Node.from(a.getJSONObject(it)) }).apply { if (isEmpty()) add(Node()) }, o.optJSONObject("out")?.let { Node.from(it) } ?: Node("Output")) }
    }
}

/** How the clip comes in, before the first node. */
class Input(var source: Source = Source.SDR, /** true: made normal before the first node; false: graded as log and transformed at the end */ var first: Boolean = false, var tone: Boolean = true,
            var target: Target = Target.REC709, /** Stops, applied to light */ var exposure: Float = 0f, var temp: Float = 0f, var tint: Float = 0f,
            /** A camera maker's LUT used instead of the formula. */ var lut: String = "") {
    fun copy() = Input(source, first, tone, target, exposure, temp, tint, lut)
    /** As text for the file. */
    fun toJson() = JSONObject().put("s", source.name).put("f", first).put("t", tone).put("o", target.name).put("e", exposure.toDouble()).put("tp", temp.toDouble()).put("ti", tint.toDouble()).put("l", lut)
    companion object { fun from(o: JSONObject) = Input(pick(o.optString("s"), Source.SDR), o.optBoolean("f"), o.optBoolean("t", true), pick(o.optString("o"), Target.REC709), o.f("e"), o.f("tp"), o.f("ti"), o.optString("l")) }
}

/** Points as lists of numbers. */
fun points(l: List<FloatArray>) = JSONArray().apply { l.forEach { p -> put(JSONArray().apply { p.forEach { put(it.toDouble()) } }) } }
/** Reads a list of points. */
fun points(a: JSONArray?): ArrayList<FloatArray> = ArrayList<FloatArray>().apply { if (a != null) for (i in 0 until a.length()) { val r = a.getJSONArray(i); add(FloatArray(r.length()) { r.getDouble(it).toFloat() }) } }
/** A number from JSON. */
fun JSONObject.f(k: String, d: Float = 0f) = optDouble(k, d.toDouble()).toFloat()
/** An enum value by name, or [d]. */
inline fun <reified E : Enum<E>> pick(name: String, d: E): E = enumValues<E>().firstOrNull { it.name == name } ?: d

/** Value between two keyframes; before the first and after the last one it stays. */
fun lerp(m: java.util.TreeMap<Long, FloatArray>, t: Long): FloatArray {
    val a = m.floorEntry(t); val b = m.ceilingEntry(t)
    if (a == null) return b!!.value; if (b == null || a.key == b.key) return a.value
    val k = (t - a.key).toFloat() / (b.key - a.key); return FloatArray(a.value.size) { a.value[it] + (b.value[it] - a.value[it]) * k }
}

/** Smooth line through points that never overshoots between them (monotone cubic, Fritsch and Carlson). */
class Spline(pts: List<FloatArray>, cyclic: Boolean = false) {
    private val x: FloatArray; private val y: FloatArray; private val m: FloatArray
    init {
        var p = pts.sortedBy { it[0] }.fold(ArrayList<FloatArray>()) { a, q -> if (a.isEmpty() || q[0] - a.last()[0] > 1e-4f) a.add(q); a } as List<FloatArray>
        // A hue circle: the last points come again before the first ones.
        if (cyclic && p.isNotEmpty()) p = p.map { floatArrayOf(it[0] - 1, it[1]) } + p + p.map { floatArrayOf(it[0] + 1, it[1]) }
        x = FloatArray(p.size) { p[it][0] }; y = FloatArray(p.size) { p[it][1] }; val n = x.size; m = FloatArray(n)
        if (n > 1) { val d = FloatArray(n - 1) { (y[it + 1] - y[it]) / (x[it + 1] - x[it]) }
            m[0] = d[0]; m[n - 1] = d[n - 2]; for (i in 1 until n - 1) m[i] = if (d[i - 1] * d[i] <= 0) 0f else { val a = x[i + 1] - x[i]; val b = x[i] - x[i - 1]; 3 * (a + b) / ((2 * a + b) / d[i - 1] + (a + 2 * b) / d[i]) } }
    }
    /** Height of the curve at [t]. */
    fun at(t: Float): Float {
        val n = x.size; if (n == 0) return t; if (n == 1) return y[0]; if (t <= x[0]) return y[0]; if (t >= x[n - 1]) return y[n - 1]
        var i = 0; while (x[i + 1] < t) i++; val h = x[i + 1] - x[i]; val s = (t - x[i]) / h; val s2 = s * s; val s3 = s2 * s
        return (2 * s3 - 3 * s2 + 1) * y[i] + (s3 - 2 * s2 + s) * h * m[i] + (3 * s2 - 2 * s3) * y[i + 1] + (s3 - s2) * h * m[i + 1]
    }
}

/** Tables for the shader, made from what the person has drawn. */
object Tables {
    const val CURVE_N = 1024; const val WARP_N = 64
    /** Row 0: luma, red, green, blue. Row 1: hue against hue, saturation, luminance, and luminance against saturation. Row 2: saturation against saturation and luminance. */
    fun curves(n: Node): FloatArray {
        val o = FloatArray(CURVE_N * 3 * 4); val s = Cv.ALL.map { c -> n.curves[c.ordinal].takeIf { it.isNotEmpty() }?.let { Spline(it, c.cyclic) } }
        for (i in 0 until CURVE_N) { val t = i / (CURVE_N - 1f); for (c in Cv.ALL) { val k = c.ordinal; val u = if (c.cyclic) (i + .5f) / CURVE_N else t; o[(k / 4 * CURVE_N + i) * 4 + k % 4] = s[k]?.at(u) ?: if (c.flat) .5f else t } }
        return o
    }
    /** Which curves are in use, as bits. */
    fun curveBits(n: Node) = Cv.ALL.sumOf { c -> if (n.curves[c.ordinal].isNotEmpty()) 1 shl c.ordinal else 0 }
    /**
     * The warper's points spread over all colours: each point pulls its neighbourhood, fading out with distance on the colour disc. The middle (grey) stays.
     * Red = hue shift + 0.5, green = saturation factor / 2, blue = brightness shift + 0.5; across: hue, down: saturation.
     */
    fun warp(n: Node): FloatArray { val o = FloatArray(WARP_N * WARP_N * 4)
        for (j in 0 until WARP_N) for (i in 0 until WARP_N) { val h = i / WARP_N.toFloat(); val s = j / (WARP_N - 1f); var a = 0f; var b = 0f; var c = 0f; var w = 0f
            for (p in n.warp) { var d = abs(h - p[0]); d = min(d, 1 - d) * 6.2832f * max(.25f, (s + p[1]) / 2); val e = s - p[1]; val g = Math.exp(-((d * d + e * e) / .06).toDouble()).toFloat(); a += g * p[2]; b += g * (p[3] - 1); c += g * p[4]; w += g }
            val k = 1 / max(1f, w); val edge = min(1f, s * 6); val q = (j * WARP_N + i) * 4; o[q] = a * k * edge + .5f; o[q + 1] = (1 + b * k * edge) / 2; o[q + 2] = c * k * edge + .5f; o[q + 3] = 1f }
        return o }
}
