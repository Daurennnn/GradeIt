package com.gradeit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** A picture for the pipeline: a texture, how to find a point of the upright picture in it, and its upright size. */
class Frame(val tex: Int, val external: Boolean, val matrix: FloatArray, val w: Int, val h: Int, /** Time in the clip, for keyframes and tracked windows. */ val ms: Long = 0, val number: Int = 0)

/** What to show besides the finished picture. */
class Look2(val view: Int = 0, val split: Int = 0, val at: Float = .5f, val dither: Float = 1f / 255, val crop: FloatArray = floatArrayOf(0f, 0f, 1f, 1f), val node: Int = -1, /** Without any grade, only with the input transform */ val bypass: Boolean = false, /** Compare with the picture of another clip instead of the ungraded one */ val ref: Boolean = false)

/**
 * Turns a photo or video frame into the graded picture on the graphics chip. The preview, video export, photo export and LUT export all use this one
 * class, so they can't differ.
 *
 *     source → input.glsl → node.glsl (once per node, with key, blur and noise passes when needed) → final.glsl → screen, encoder or file
 *
 * Between the steps the picture is kept in 16-bit floats. All calls on the thread that owns the GL context.
 */
class Pipeline(private val ctx: Context) {
    private val quad: String; private val progs = HashMap<String, Prog>(); val pool = Pool()
    /** Reads a shader file. */
    private fun asset(n: String) = ctx.assets.open("shaders/$n").bufferedReader().use { it.readText() }
    private val head = "precision highp float; precision highp int; precision highp sampler2D;\n"
    init { quad = asset("quad.vert") }

    /** A shader program, made when it is first needed. [external] = reads video frames. */
    private fun prog(name: String, external: Boolean = false): Prog = progs.getOrPut(if (external) "$name+" else name) {
        val body = asset("$name.glsl"); val cst = if (name == "input" || name == "final") asset("cst.glsl") else ""
        val p = if (name in listOf("node", "key", "nr")) P.header() else ""
        val src = "#version 300 es\n" + (if (external) "#extension GL_OES_EGL_image_external_essl3 : require\n#define SRC samplerExternalOES\n" else "#define SRC sampler2D\n") + head + (if (external) "precision highp samplerExternalOES;\n" else "") + p + cst + body
        Prog(quad, src, name)
    }

    private val vao: Int by lazy { val a = IntArray(1); glGenVertexArrays(1, a, 0); a[0] }
    /** Fills a target. */
    private fun draw(w: Int, h: Int, fbo: Int) { glBindFramebuffer(GL_FRAMEBUFFER, fbo); glViewport(0, 0, w, h); glDisable(GL_BLEND); glBindVertexArray(vao); glDrawArrays(GL_TRIANGLE_STRIP, 0, 4) }
    /** Fills a picture. */
    private fun draw(t: Tex) = draw(t.w, t.h, t.fbo)

    // ---------------- LUTs and tables, kept on the chip while they don't change ----------------

    /** A small texture and what it was made from. */
    private class Small(val id: Int, var stamp: Any?)
    private val luts = HashMap<String, Pair<Int, Any>>()
    /** 3D texture of a LUT; 0 when it is missing. */
    private fun lut(name: String): Int {
        if (name.isEmpty()) return 0; val l = Luts.load(ctx, name) ?: return 0; luts[name]?.let { if (it.second === l) return it.first else glDeleteTextures(1, intArrayOf(it.first), 0) }
        val a = IntArray(1); glGenTextures(1, a, 0); spare(); glBindTexture(GL_TEXTURE_3D, a[0]); val v = FloatArray(l.n * l.n * l.n * 4) { if (it % 4 == 3) 1f else l.data[it / 4 * 3 + it % 4] }
        glPixelStorei(GL_UNPACK_ALIGNMENT, 2); glTexImage3D(GL_TEXTURE_3D, 0, GL_RGBA16F, l.n, l.n, l.n, 0, GL_RGBA, GL_HALF_FLOAT, Tex.half(v)); Tex.params(GL_TEXTURE_3D); glTexParameteri(GL_TEXTURE_3D, GL_TEXTURE_WRAP_R, GL_CLAMP_TO_EDGE)
        luts[name] = a[0] to l; return a[0]
    }
    private val tables = HashMap<String, Small>()
    /** A table as a texture; made again only when [stamp] has changed. */
    private fun table(key: String, w: Int, h: Int, stamp: Any, wrap: Int, make: () -> FloatArray): Int {
        val t = tables.getOrPut(key) { val a = IntArray(1); glGenTextures(1, a, 0); Small(a[0], null) }
        if (t.stamp != stamp) { t.stamp = stamp; spare(); glBindTexture(GL_TEXTURE_2D, t.id); glPixelStorei(GL_UNPACK_ALIGNMENT, 2); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, w, h, 0, GL_RGBA, GL_HALF_FLOAT, Tex.half(make())); Tex.params(GL_TEXTURE_2D, wrap) }
        return t.id
    }
    private val mattes = HashMap<String, Int>()
    /** The picture of a matte as a texture; 0 when it is missing. */
    private fun matte(name: String): Int = mattes.getOrPut(name) { val b = Mattes.load(ctx, name) ?: return 0; val a = IntArray(1); glGenTextures(1, a, 0); spare(); glBindTexture(GL_TEXTURE_2D, a[0]); GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0); Tex.params(GL_TEXTURE_2D); b.recycle(); a[0] }
    private val masks = HashMap<Int, Small>()
    /** Polygons and drawn curves become a small picture, one colour channel each, softened like the other windows. */
    private fun mask(slot: Int, wins: List<Win>, w: Int, h: Int): Int {
        val t = masks.getOrPut(slot) { val a = IntArray(1); glGenTextures(1, a, 0); Small(a[0], null) }
        val stamp = wins.joinToString("|") { it.toJson().toString() } + "$w×$h"; if (t.stamp == stamp) return t.id; t.stamp = stamp
        val k = 512f / max(w, h); val mw = max(8, (w * k).roundToInt()); val mh = max(8, (h * k).roundToInt()); val px = IntArray(mw * mh)
        wins.take(4).forEachIndexed { c, win -> val b = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888); val cv = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; if (win.soft > .003f) maskFilter = android.graphics.BlurMaskFilter(max(.5f, win.soft * mh * .5f), android.graphics.BlurMaskFilter.Blur.NORMAL) }
            cv.drawPath(path(win, mw.toFloat(), mh.toFloat()), p); val q = IntArray(mw * mh); b.getPixels(q, 0, mw, 0, 0, mw, mh); b.recycle(); val s = intArrayOf(16, 8, 0, 24)[c]; for (i in q.indices) px[i] = px[i] or ((q[i] ushr 24) shl s) }
        val b = ByteBuffer.allocateDirect(px.size * 4).order(ByteOrder.nativeOrder()); for (v in px) { b.put((v shr 16).toByte()); b.put((v shr 8).toByte()); b.put(v.toByte()); b.put((v ushr 24).toByte()) }; b.rewind()
        spare(); glBindTexture(GL_TEXTURE_2D, t.id); glPixelStorei(GL_UNPACK_ALIGNMENT, 4); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, mw, mh, 0, GL_RGBA, GL_UNSIGNED_BYTE, b); Tex.params(GL_TEXTURE_2D); return t.id
    }

    // ---------------- the steps ----------------

    /** While a strip of a large photo is made: its top and height in the whole picture (0..1), and the size of the whole picture. */
    private var tile: FloatArray? = null
    /** Size of the whole picture, also while only a strip of it is made. */
    private fun full(t: Tex) = tile?.let { floatArrayOf(it[2], it[3]) } ?: floatArrayOf(t.w.toFloat(), t.h.toFloat())

    /** Hands a colour space transform to the shader. */
    private fun cst(p: Prog, c: Cst) {
        fun set(n: String, v: Curve) { p.i("c$n", v.kind); val k = v.k; p.f("c${n}A", k[0].toFloat(), k[1].toFloat(), k[2].toFloat(), k[3].toFloat()); p.f("c${n}B", k[4].toFloat(), k[5].toFloat(), k[6].toFloat(), k[7].toFloat()) }
        set("In", c.inCurve); set("Out", c.outCurve); p.f("cOutLow", if (c.outCurve.isLog) c.outCurve.decode(c.outCurve.k[4]).toFloat() else 0f)
        glUniformMatrix3fv(p["cMat"], 1, true, FloatArray(9) { c.matrix[it].toFloat() }, 0); p.f("cExp", c.exposure.toFloat()); p.i("cTone", c.tone); p.f("cToneK", Cst.TONE_S.toFloat(), Cst.TONE_P.toFloat(), Cst.TONE_K.toFloat())
    }

    /** Blurred copy; [sigma] in pixels of [t]. Large blurs run on a smaller copy, which looks the same and is much faster. */
    private fun blur(t: Tex, sigma: Float): Tex {
        var k = 1; while (sigma / k > 7f && min(t.w, t.h) / (k * 2) > 16) k *= 2
        val w = max(1, t.w / k); val h = max(1, t.h / k); var src = t; val p = prog("blur")
        // Halving step by step keeps small bright points from flickering.
        val steps = ArrayList<Tex>(); var q = 2; while (q <= k) { val s = pool.get(max(1, t.w / q), max(1, t.h / q)); p.use(); p.tex("uIn", 0, src.id); p.f("uStep", .5f / src.w, .5f / src.h); p.f("uSigma", .4f); draw(s); steps.add(s); src = s; q *= 2 }
        val a = pool.get(w, h); val b = pool.get(w, h); p.use(); p.f("uSigma", max(.3f, sigma / k)); p.tex("uIn", 0, src.id); p.f("uStep", 1f / w, 0f); draw(a); p.tex("uIn", 0, a.id); p.f("uStep", 0f, 1f / h); draw(b); pool.give(a); steps.forEach { pool.give(it) }; return b
    }

    /** Selection of a node, or null when it works on everything. */
    private fun key(n: Node, v: FloatArray, src: Tex, slot: Int, ms: Long): Tex? {
        val wins = n.wins.filter { it.on }.take(8).map { it.at(ms) }; if (v[P.Q_ON.ordinal] < .5f && wins.isEmpty()) return null
        val t = pool.get(src.w, src.h); val p = prog("key"); val drawn = wins.filter { it.shape == Shape.POLYGON || it.shape == Shape.CURVE }
        val m = if (drawn.isEmpty()) blank() else mask(slot, drawn, full(src)[0].toInt(), full(src)[1].toInt())
        p.use(); glUniform1fv(p["uP"], v.size, v, 0); p.tex("uIn", 0, src.id); p.tex("uMask", 1, m); p.f("uSize", full(src)[0], full(src)[1]); p.f("uTile", tile?.get(0) ?: 0f, tile?.get(1) ?: 1f); p.i("uWins", wins.size)
        val a = FloatArray(32); val b = FloatArray(32); val c = IntArray(32)
        wins.forEachIndexed { i, w -> a[i * 4] = w.x; a[i * 4 + 1] = w.y; a[i * 4 + 2] = w.w; a[i * 4 + 3] = w.h; b[i * 4] = w.rot; b[i * 4 + 1] = w.soft; b[i * 4 + 2] = w.opacity; b[i * 4 + 3] = min(3, w.shape.ordinal).toFloat()
            c[i * 4] = if (w.invert) 1 else 0; c[i * 4 + 1] = if (w.subtract) 1 else 0; c[i * 4 + 2] = max(0, drawn.indexOf(w)).coerceAtMost(3) }
        glUniform4fv(p["uWinA"], 8, a, 0); glUniform4fv(p["uWinB"], 8, b, 0); glUniform4iv(p["uWinC"], 8, c, 0); draw(t)
        val r = v[P.Q_BLUR.ordinal]; if (r <= 0f) return t; val s = blur(t, r * r * full(src)[1] * .05f + .5f); pool.give(t); return s
    }
    private var blankId = 0
    /** An empty picture, for steps that aren't used. */
    private fun blank(): Int { if (blankId == 0) { val a = IntArray(1); glGenTextures(1, a, 0); blankId = a[0]; spare(); glBindTexture(GL_TEXTURE_2D, blankId); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4)); Tex.params(GL_TEXTURE_2D) }; return blankId }
    private var blank3 = 0
    /** An empty LUT, for nodes without one. */
    private fun blankLut(): Int { if (blank3 == 0) { val a = IntArray(1); glGenTextures(1, a, 0); blank3 = a[0]; spare(); glBindTexture(GL_TEXTURE_3D, blank3); glTexImage3D(GL_TEXTURE_3D, 0, GL_RGBA, 1, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4)); Tex.params(GL_TEXTURE_3D) }; return blank3 }

    /** The curve the nodes see, which decides how much the signal changes per stop. */
    private fun working(i: Input): Curve = if (i.source == Source.RAW) (if (i.first) i.target.curve else Curve.DI) else if (i.first && i.source.flat) i.target.curve else i.source.curve
    /** How much the signal changes when the light doubles; 0 for normal pictures. */
    private fun perStop(c: Curve): Float = if (c.isLog) (c.encode(.36) - c.encode(.18)).toFloat() else if (c == Curve.PQ || c == Curve.HLG) .08f else 0f

    /** First step: the clip as the nodes get it, w × h. */
    fun input(f: Frame, i: Input, w: Int, h: Int): Tex {
        val t = pool.get(w, h); val p = prog("input", f.external); p.use(); p.tex("uIn", 0, f.tex, if (f.external) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GL_TEXTURE_2D); glUniformMatrix4fv(p["uTex"], 1, false, f.matrix, 0)
        val e = 2.0.pow(i.exposure.toDouble()); val l = if (i.first) lut(i.lut) else 0; p.tex("uLut", 1, if (l != 0) l else blankLut(), GL_TEXTURE_3D); p.i("uHasLut", if (l != 0) 1 else 0); p.i("uCst", 0); p.f("uGain", 1f, 1f, 1f)
        if (l == 0) { if (i.source == Source.RAW) { p.i("uCst", 1); val g = if (i.first) Cst.of(Source.RAW, i.target, e, i.tone) else Cst.rawToLog(e); cst(p, g) }
            else if (i.first && i.source.flat && i.lut.isEmpty()) { p.i("uCst", 1); cst(p, Cst.of(i.source, i.target, e, i.tone)) }
            else { val s = perStop(i.source.curve); val k = 2f.pow(i.exposure / 2.4f); if (s == 0f) p.f("uGain", k, k, k) } }
        draw(t); return t
    }

    /**
     * All nodes, following their connections (see Graph.kt). Returns the graded picture and, when asked for, the selection of node [show]. With [into], only
     * the picture that goes into that node is made. The caller gives both back to [pool].
     */
    fun nodes(src: Tex, g: Grade, i: Input, ms: Long, number: Int, show: Int = -1, into: Int = -1): Pair<Tex, Tex?> {
        var shown: Tex? = null; val stop = perStop(working(i)); val base = max(full(src)[0], full(src)[1]); val end = g.nodes.getOrNull(into) ?: g.out; val need = g.before(end)
        // A picture is given back as soon as nothing needs it any more. A node that changes nothing hands on the picture it got, so pictures are counted, not nodes.
        val made = HashMap<Int, Tex>(); made[0] = src; val held = java.util.IdentityHashMap<Tex, Int>(); fun hold(t: Tex): Tex { if (t !== src) held[t] = (held[t] ?: 0) + 1; return t }
        fun drop(t: Tex) { if (t === src) return; val c = (held[t] ?: 1) - 1; if (c <= 0) { held.remove(t); pool.give(t) } else held[t] = c }
        val list = g.nodes.filter { it.id in need && it !== end } + end; val left = HashMap<Int, Int>(); fun refs(n: Node): List<Int> { val l = n.src.filter { it in need || it == 0 }; return l + (if (n.keyFrom > 0) listOf(n.keyFrom) else emptyList()) + (if (l.size > 1 && n.kind == Kind.PARALLEL || n.kind == Kind.LAYER) listOf(g.common(l)) else emptyList()) }
        for (n in list) for (r in refs(n)) left[r] = (left[r] ?: 0) + 1
        /** Whether a node is only used as an upper layer: then its picture stays unmixed, and its selection is applied when the layers are put together. */
        fun raw(n: Node): Boolean { val u = g.users(n.id).filter { it.id in need || it === end }; return u.isNotEmpty() && u.all { it.kind == Kind.LAYER && it.src[0] != n.id } && !g.keyUsed(n.id) }
        /** Draws two pictures into a new one: 1 parallel, 2 layer, 3 to 5 keys (see [KeyMix]), 6 the selection of a node together with the key it gets. */
        fun two(a: Tex, b: Tex, c: Tex, how: Int, mix: Int = 0, inv: Boolean = false): Tex { val r = pool.get(src.w, src.h); val p = prog("mix"); p.use(); p.tex("uA", 0, a.id); p.tex("uB", 1, b.id); p.tex("uC", 2, c.id); p.i("uJoin", how); p.i("uMix", mix); p.i("uInv", if (inv) 1 else 0); draw(r); return r }
        /** The picture that goes into a node; in a mixer, all of them put together. */
        fun gather(n: Node): Tex {
            if (n.kind == Kind.MATTE) { val t = matte(n.matte); if (t == 0) return src; val r = hold(pool.get(src.w, src.h)); val p = prog("matte"); p.use(); p.tex("uIn", 0, t); p.i("uInv", if (n.keyInv) 0 else 1); p.f("uTile", tile?.get(0) ?: 0f, tile?.get(1) ?: 1f); draw(r); return r }
            val l = n.src.filter { it in made }; if (l.isEmpty()) return src; var cur = hold(made[l[0]]!!); if (l.size == 1) return cur; val com = made[g.common(l)] ?: src
            for (q in l.drop(1)) { val o = g.find(q); val t = made[q]!!; if (n.kind == Kind.LAYER && o != null && (!o.on || t === com && n.mix == Mix.NORMAL)) continue
                val x = hold(two(cur, t, com, when (n.kind) { Kind.LAYER -> 2; Kind.KEYS -> 3 + n.keyMix.ordinal; else -> 1 }, n.mix.ordinal)); drop(cur); cur = x }
            return cur }
        var result: Tex = src
        for (n in list) { val got = gather(n); val k = g.nodes.indexOf(n)
            if (n === end) result = got else if (n.kind != Kind.NODE || !n.on || n.idle && k != show && !n.selects && !g.keyUsed(n.id)) made[n.id] = got else {
            val v = n.at(ms); var inp = got
        // Noise first, so nothing after it makes the noise stronger.
        var clean: Tex? = null; if (v[P.NR_LUM.ordinal] > 0 || v[P.NR_CHROMA.ordinal] > 0) { val t = pool.get(src.w, src.h); val p = prog("nr"); p.use(); glUniform1fv(p["uP"], v.size, v, 0); p.tex("uIn", 0, inp.id); p.f("uPix", 1f / src.w, 1f / src.h); draw(t); clean = t; inp = t }
        val key = key(n, v, inp, k, ms)
        fun x(q: P) = v[q.ordinal]
        val r = if (x(P.BLUR) > 0) x(P.BLUR) * x(P.BLUR) * base * .04f + .5f else if (x(P.SHARPEN) > 0) (.5f + 3f * x(P.SHARP_R)) * base / 2000f else 0f
        val small = if (r > 0) blur(inp, max(.35f, r)) else null
        val wide = if (listOf(P.DETAIL, P.DEHAZE, P.GLOW, P.HALATION, P.MIST, P.SHADOWS, P.HIGHLIGHTS).any { x(it) != 0f }) blur(inp, base * (if (x(P.GLOW) > 0 || x(P.MIST) > 0) .018f else if (x(P.HALATION) > 0) .009f else .012f)) else null
        val out = pool.get(src.w, src.h); val p = prog("node"); p.use(); glUniform1fv(p["uP"], v.size, v, 0)
        p.tex("uIn", 0, inp.id); p.tex("uUnder", 1, (if (n.keyFrom > 0) made[n.keyFrom] ?: src else inp).id); p.tex("uSmall", 2, (small ?: inp).id); p.tex("uWide", 3, (wide ?: inp).id); p.tex("uKey", 4, key?.id ?: blank())
        val bits = Tables.curveBits(n); p.tex("uCurves", 5, table("c$k", Tables.CURVE_N, 3, n.curves.joinToString("|") { c -> c.joinToString { it.joinToString(",") } }, GL_CLAMP_TO_EDGE) { Tables.curves(n) })
        p.tex("uWarp", 6, table("w$k", Tables.WARP_N, Tables.WARP_N, n.warp.joinToString("|") { it.joinToString(",") }, GL_REPEAT) { Tables.warp(n) })
        val l = lut(n.lut); p.tex("uLut", 7, if (l != 0) l else blankLut(), GL_TEXTURE_3D)
        p.i("uCurveBits", bits); val giver = g.find(n.keyFrom)?.takeIf { it.on && (it.kind != Kind.KEYS || it.src.isNotEmpty()) }; p.i("uFrom", if (giver == null) 0 else if (n.keyInv) 2 else 1); p.i("uRaw", if (raw(n)) 1 else 0); p.i("uHasKey", if (key != null) 1 else 0); p.i("uHasLut", if (l != 0) 1 else 0); p.i("uHasWarp", if (n.warp.isNotEmpty()) 1 else 0)
        p.i("uFrame", number); p.f("uStop", stop); p.f("uSize", full(src)[0], full(src)[1]); p.f("uTile", tile?.get(0) ?: 0f, tile?.get(1) ?: 1f); draw(out)
        pool.give(small); pool.give(wide); if (k == show && giver != null) { shown = two(key ?: src, made[n.keyFrom] ?: src, src, if (key != null) 6 else 7, inv = n.keyInv); pool.give(key) } else if (k == show && key != null) shown = key else pool.give(key); pool.give(clean); drop(got); made[n.id] = hold(out) }
            for (r in refs(n)) { val c = (left[r] ?: 1) - 1; left[r] = c; if (c == 0 && r != 0) made.remove(r)?.let { drop(it) } }
            if (n !== end && (left[n.id] ?: 0) == 0) made.remove(n.id)?.let { drop(it) } }
        return result to shown
    }

    /** Draws the finished picture into the target that is bound as [fbo]. */
    fun finish(pic: Tex, before: Tex?, key: Tex?, i: Input, look: Look2, fbo: Int, w: Int, h: Int, flip: Boolean, ref: Tex? = null) {
        val p = prog("final"); p.use(); val other = look.ref && ref != null; p.i("uRef", if (other) 1 else 0)
        if (other) { val a = ref!!.w / ref.h.toFloat(); val b = pic.w / pic.h.toFloat(); p.f("uRefFit", if (a > b) b / a else 1f, if (a > b) 1f else a / b) }
        p.tex("uIn", 0, pic.id); p.tex("uBefore", 1, (if (other) ref!! else before ?: pic).id); p.tex("uKey", 2, key?.id ?: blank())
        val last = i.source == Source.RAW && !i.first || !i.first && i.source.flat; val l = if (last) lut(i.lut) else 0; p.tex("uLut", 3, if (l != 0) l else blankLut(), GL_TEXTURE_3D); p.i("uHasLut", if (l != 0) 1 else 0)
        val e = if (i.source == Source.RAW) 1.0 else 2.0.pow(i.exposure.toDouble()); p.i("uCst", 0)
        if (last && l == 0 && i.source != Source.SAMSUNG_LOG) { p.i("uCst", 1); cst(p, if (i.source == Source.RAW) Cst(Curve.DI, i.target.curve, Gamut.REC2020.to(i.target.gamut), if (!i.tone) 0 else when (i.target) { Target.HLG -> 2; Target.PQ -> 3; else -> 1 }) else Cst.of(i.source, i.target, e, i.tone)) }
        // A normal clip for a target of another kind (sRGB file, HDR video): the same light, written differently.
        else if (!i.source.flat && (i.source.gamut != i.target.gamut || i.target.hdr)) { p.i("uCst", 1); cst(p, Cst(if (i.source == Source.SDR && !i.target.hdr) i.target.curve else i.source.curve, i.target.curve, i.source.gamut.to(i.target.gamut), if (i.target == Target.HLG) 2 else if (i.target == Target.PQ) 3 else 0)) }
        p.i("uView", if (look.view in 1..2 && key == null) 0 else look.view); p.i("uSplit", if (before != null) look.split else 0); p.f("uAt", look.at); p.f("uDither", look.dither); p.f("uSize", w.toFloat(), h.toFloat())
        val c = look.crop; p.f("uCrop", c[0], c[1], c[2], c[3]); p.i("uFlip", if (flip) 1 else 0); draw(w, h, fbo)
    }

    /** Everything at once: from the source to the target. */
    fun render(f: Frame, g: Grade, i: Input, look: Look2, workW: Int, workH: Int, fbo: Int, w: Int, h: Int, flip: Boolean) {
        val src = input(f, i, workW, workH); val (pic, key) = if (look.bypass) src to null else nodes(src, g, i, f.ms, f.number, look.node)
        finish(pic, src, key, i, look, fbo, w, h, flip); if (pic !== src) pool.give(pic); pool.give(key); pool.give(src)
    }

    /** Rows [from] to [from] + [n] of a picture of w × h, into [out] (w × n). Made with a margin above and below, so blurs have no seams. */
    fun strip(f: Frame, g: Grade, i: Input, w: Int, h: Int, from: Int, n: Int, out: Tex, dither: Float) {
        val m = max(w, h) / 9; val a = max(0, from - m); val b = min(h, from + n + m); val y = a / h.toFloat(); val s = (b - a) / h.toFloat(); val q = f.matrix.copyOf(); android.opengl.Matrix.translateM(q, 0, 0f, y, 0f); android.opengl.Matrix.scaleM(q, 0, 1f, s, 1f)
        tile = floatArrayOf(y, s, w.toFloat(), h.toFloat())
        try { val src = input(Frame(f.tex, f.external, q, f.w, f.h, f.ms, f.number), i, w, b - a); val (pic, k) = nodes(src, g, i, f.ms, f.number); finish(pic, null, null, i, Look2(dither = dither, crop = floatArrayOf(0f, (from - a) / (b - a).toFloat(), 1f, n / (b - a).toFloat())), out.fbo, w, n, false); if (pic !== src) pool.give(pic); pool.give(k); pool.give(src) } finally { tile = null }
    }

    /** Reads a target back. Row 0 is the top of the picture. */
    fun read(t: Tex): ByteBuffer { val b = ByteBuffer.allocateDirect(t.w * t.h * 4).order(ByteOrder.nativeOrder()); glBindFramebuffer(GL_FRAMEBUFFER, t.fbo); glPixelStorei(GL_PACK_ALIGNMENT, 4); glReadPixels(0, 0, t.w, t.h, GL_RGBA, GL_UNSIGNED_BYTE, b); b.rewind(); return b }

    /**
     * The whole grade as a LUT with [n] points per side: every colour once through the pipeline. Windows, blur, grain and other effects that depend
     * on the place in the picture can't be part of a LUT and are left out.
     */
    fun bake(g: Grade, i: Input, n: Int, ms: Long = 0): FloatArray {
        val v = FloatArray(n * n * n * 4); for (b in 0 until n) for (gg in 0 until n) for (r in 0 until n) { val o = ((b * n) + gg) * n + r; v[o * 4] = r / (n - 1f); v[o * 4 + 1] = gg / (n - 1f); v[o * 4 + 2] = b / (n - 1f); v[o * 4 + 3] = 1f }
        val id = table("bake", n * n, n, n, GL_CLAMP_TO_EDGE) { FloatArray(v.size) { q -> val c = q % 4; val x = q / 4 % (n * n); val y = q / 4 / (n * n); if (c == 3) 1f else if (c == 0) x % n / (n - 1f) else if (c == 1) x / n / (n - 1f) else y / (n - 1f) } }
        val clean = g.copy(); clean.nodes.removeAll { it.kind == Kind.MATTE }; clean.tidy(); clean.nodes.forEach { m -> m.wins.clear(); for (q in LOCAL) m.v[q.ordinal] = q.def; LOCAL.forEach { m.keys.remove(it) } }
        val f = Frame(id, false, IDENTITY, n * n, n, ms); val src = input(f, i, n * n, n); val (pic, k) = nodes(src, clean, i, ms, 0); val out = pool.get(n * n, n); finish(pic, null, null, i, Look2(dither = 0f), out.fbo, n * n, n, false)
        val fb = ByteBuffer.allocateDirect(n * n * n * 16).order(ByteOrder.nativeOrder()); glBindFramebuffer(GL_FRAMEBUFFER, out.fbo); glReadPixels(0, 0, n * n, n, GL_RGBA, GL_FLOAT, fb); fb.rewind(); val a = fb.asFloatBuffer(); val r = FloatArray(n * n * n * 3) { a.get(it / 3 * 4 + it % 3) }
        if (pic !== src) pool.give(pic); pool.give(k); pool.give(src); pool.give(out); return r
    }

    /** Frees everything on the chip. */
    fun close() { pool.clear(); progs.values.forEach { glDeleteProgram(it.id) }; progs.clear(); luts.values.forEach { glDeleteTextures(1, intArrayOf(it.first), 0) }; luts.clear(); (tables.values + masks.values).forEach { glDeleteTextures(1, intArrayOf(it.id), 0) }; tables.clear(); masks.clear() }

    companion object {
        val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)
        /** Controls that need neighbouring pixels or the place in the picture. */
        val LOCAL = listOf(P.DETAIL, P.DEHAZE, P.BLUR, P.SHARPEN, P.MIST, P.NR_LUM, P.NR_CHROMA, P.GRAIN, P.HALATION, P.GLOW, P.VIG, P.FRINGE, P.Q_BLUR)
        /** Outline of a drawn window in a picture of w × h pixels. */
        fun path(win: Win, w: Float, h: Float): Path { val p = Path(); val n = win.pts.size; if (n < 3) return p; val a = Math.toRadians(win.rot.toDouble()); val c = Math.cos(a).toFloat(); val s = Math.sin(a).toFloat()
            val q = win.pts.map { floatArrayOf(win.x * w + (it[0] * c - it[1] * s) * h, win.y * h + (it[0] * s + it[1] * c) * h) }
            if (win.shape == Shape.POLYGON) { p.moveTo(q[0][0], q[0][1]); for (i in 1 until n) p.lineTo(q[i][0], q[i][1]) }
            else { p.moveTo(q[0][0], q[0][1]); for (i in 0 until n) { val p0 = q[(i + n - 1) % n]; val p1 = q[i]; val p2 = q[(i + 1) % n]; val p3 = q[(i + 2) % n]; p.cubicTo(p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6, p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6, p2[0], p2[1]) } }
            p.close(); return p }
    }
}
