package com.gradeit

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Turning, mirroring, straightening and cropping. Crop values are shares of the turned picture. */
class Geo(var turn: Int = 0, var mirror: Boolean = false, var angle: Float = 0f, var l: Float = 0f, var t: Float = 0f, var r: Float = 1f, var b: Float = 1f) {
    val plain get() = turn == 0 && !mirror && angle == 0f && l == 0f && t == 0f && r == 1f && b == 1f
    /** As text for the file. */
    fun toJson() = JSONObject().put("t", turn).put("m", mirror).put("a", angle.toDouble()).put("c", JSONArray(listOf(l.toDouble(), t.toDouble(), r.toDouble(), b.toDouble())))
    /** Size of the result for a picture of w × h. */
    fun size(w: Int, h: Int): Pair<Int, Int> { val a = if (turn % 180 != 0) h else w; val c = if (turn % 180 != 0) w else h; return maxOf(2, Math.round(a * (r - l))) to maxOf(2, Math.round(c * (b - t))) }
    /** Matrix from the result (0..1, y down) to the upright source (0..1, y down). */
    fun matrix(w: Int, h: Int): FloatArray {
        val m = FloatArray(16); android.opengl.Matrix.setIdentityM(m, 0); val a = if (turn % 180 != 0) h.toFloat() / w else w.toFloat() / h
        android.opengl.Matrix.translateM(m, 0, .5f, .5f, 0f); android.opengl.Matrix.rotateM(m, 0, -turn.toFloat(), 0f, 0f, 1f); if (mirror) android.opengl.Matrix.scaleM(m, 0, -1f, 1f, 1f)
        // Straightening turns in real proportions and enlarges just enough that no empty corners show.
        if (angle != 0f) { val q = Math.toRadians(Math.abs(angle.toDouble())); val k = (1 / (Math.cos(q) + Math.sin(q) * maxOf(a, 1 / a))).toFloat(); android.opengl.Matrix.scaleM(m, 0, 1 / a, 1f, 1f); android.opengl.Matrix.rotateM(m, 0, -angle, 0f, 0f, 1f); android.opengl.Matrix.scaleM(m, 0, a * k, k, 1f) }
        android.opengl.Matrix.translateM(m, 0, -.5f, -.5f, 0f); android.opengl.Matrix.translateM(m, 0, l, t, 0f); android.opengl.Matrix.scaleM(m, 0, r - l, b - t, 1f); return m }
    companion object { fun from(o: JSONObject?): Geo { if (o == null) return Geo(); val c = o.optJSONArray("c"); fun q(i: Int, d: Float) = c?.optDouble(i, d.toDouble())?.toFloat() ?: d
        return Geo(o.optInt("t"), o.optBoolean("m"), o.f("a"), q(0, 0f), q(1, 0f), q(2, 1f), q(3, 1f)) } }
}

/** A photo or video in the library, with everything done to it. The file itself is never changed. */
class Clip(val id: String, val uri: Uri, val name: String, val video: Boolean, val raw: Boolean, var w: Int, var h: Int, val us: Long, val fps: Float, val tenBit: Boolean, val audio: Boolean,
           val input: Input = Input(), var geo: Geo = Geo(), /** All versions of the grade; one is in use */ val versions: ArrayList<Grade> = arrayListOf(Grade()), var use: Int = 0,
           /** Part of the video that is exported, in µs; out 0 = the end */ var inUs: Long = 0, var outUs: Long = 0) {
    /** Points chosen on the picture (x, y in 0..1 of the framed picture) whose colours the graphs show. */
    val marks = ArrayList<FloatArray>()
    /** The framing the points were placed with: they are dropped when it changes, as they would sit on other things. */
    var markGeo = ""
    var grade: Grade get() = versions[use.coerceIn(0, versions.size - 1)]; set(g) { versions[use.coerceIn(0, versions.size - 1)] = g }
    val end: Long get() = if (outUs > 0) outUs else us
    /** As text for the file. */
    fun toJson() = JSONObject().put("id", id).put("u", uri.toString()).put("n", name).put("v", video).put("raw", raw).put("w", w).put("h", h).put("us", us).put("fps", fps.toDouble()).put("ten", tenBit).put("au", audio).put("in", input.toJson()).put("geo", geo.toJson())
        .put("vers", JSONArray().apply { versions.forEach { put(it.toJson()) } }).put("use", use).put("i", inUs).put("o", outUs)
        .put("mk", JSONArray().apply { marks.forEach { put(JSONArray(listOf(it[0].toDouble(), it[1].toDouble()))) } }).put("mkg", markGeo)
    companion object {
        fun from(o: JSONObject): Clip { val vs = o.getJSONArray("vers"); return Clip(o.getString("id"), Uri.parse(o.getString("u")), o.optString("n"), o.optBoolean("v"), o.optBoolean("raw"), o.optInt("w"), o.optInt("h"), o.optLong("us"), o.f("fps", 30f), o.optBoolean("ten"), o.optBoolean("au"),
            Input.from(o.optJSONObject("in") ?: JSONObject()), Geo.from(o.optJSONObject("geo")), ArrayList((0 until vs.length()).map { Grade.from(vs.getJSONObject(it)) }).apply { if (isEmpty()) add(Grade()) }, o.optInt("use"), o.optLong("i"), o.optLong("o")).also { c -> o.optJSONArray("mk")?.let { a -> for (i in 0 until a.length()) a.optJSONArray(i)?.let { c.marks.add(floatArrayOf(it.optDouble(0, .5).toFloat(), it.optDouble(1, .5).toFloat())) } }; c.markGeo = o.optString("mkg") } }
        /** Looks at a picked file. Slow; throws with a readable reason. */
        fun open(ctx: Context, u: Uri): Clip {
            val name = Media.name(ctx, u) ?: "clip"; val mime = Media.mime(ctx, u); val id = java.util.UUID.randomUUID().toString().take(8)
            val vid = mime.startsWith("video/") || !mime.startsWith("image/") && Regex(".*\\.(mp4|mov|mkv|webm|m4v|3gp|apv)$", RegexOption.IGNORE_CASE).matches(name)
            if (vid) { val v = Media.video(ctx, u); val c = Clip(id, u, name, true, false, v.uw, v.uh, v.us, v.fps, v.tenBit, v.hasAudio); c.input.source = Media.guess(name, false, v); return c }
            if (Media.isRaw(name, mime)) { val r = runCatching { RawPhoto.open(ctx, u) { p -> if (p.turn in 5..8) p.h to p.w else p.w to p.h } }.getOrNull(); if (r != null) { val c = Clip(id, u, name, false, true, r.first, r.second, 0, 0f, false, false); c.input.source = Source.RAW; c.input.target = Target.SRGB; return c } }
            val (w, h) = Media.photoSize(ctx, u); val c = Clip(id, u, name, false, false, w, h, 0, 0f, false, false); c.input.target = Target.SRGB; c.input.source = if (Media.wide(ctx, u)) Source.P3_PHOTO else Source.SDR; return c
        }
    }
}

/** All clips and saved looks, in files inside the app. Written to a new file first, so nothing is lost when the phone dies while saving. */
object Library {
    private var clips: ArrayList<Clip>? = null
    /** Writes under another name first and keeps the last good copy, so a crash can't destroy the list. */
    private fun safe(f: File, text: String) { val t = File(f.path + ".new"); java.io.FileOutputStream(t).use { it.write(text.toByteArray()); it.fd.sync() }; if (f.exists()) f.renameTo(File(f.path + ".bak")); t.renameTo(f) }
    /** Reads the file, or the last good copy if it is damaged. */
    private fun load(f: File): String? = listOf(f, File(f.path + ".bak")).firstNotNullOfOrNull { x -> if (!x.exists()) null else runCatching { x.readText().also { JSONArray(it) } }.getOrNull() }
    /** Where the list of clips is. */
    private fun file(ctx: Context) = File(ctx.filesDir, "clips.json")
    /** All clips, read once. */
    @Synchronized fun all(ctx: Context): ArrayList<Clip> = clips ?: ArrayList<Clip>().also { l -> load(file(ctx))?.let { s -> val a = JSONArray(s); for (i in 0 until a.length()) runCatching { l.add(Clip.from(a.getJSONObject(i))) }.onFailure { Crash.note("clip", it) } }; clips = l }
    /** Writes the list. */
    @Synchronized fun save(ctx: Context) { val l = clips ?: return; safe(file(ctx), JSONArray().apply { l.forEach { put(it.toJson()) } }.toString()) }
    /** The clip with this id. */
    fun find(ctx: Context, id: String?) = all(ctx).firstOrNull { it.id == id }
    /** Takes a clip out, with its small picture and proxy. */
    @Synchronized fun remove(ctx: Context, c: Clip) { all(ctx).remove(c); save(ctx); Thumbs.file(ctx, c).delete(); Proxy.file(ctx, c).delete() }

    // ---- saved looks ("stills" in Resolve): a grade with a name and a small picture
    /** A saved look. */
    class Still(val name: String, val grade: Grade)
    /** Where the saved looks are. */
    private fun looks(ctx: Context) = File(ctx.filesDir, "looks.json")
    /** All saved looks. */
    @Synchronized fun stills(ctx: Context): List<Still> = load(looks(ctx))?.let { s -> val a = JSONArray(s); (0 until a.length()).map { val o = a.getJSONObject(it); Still(o.getString("n"), Grade.from(o.getJSONObject("g"))) } } ?: emptyList()
    /** Saves a look, or deletes it when [g] is null. */
    @Synchronized fun put(ctx: Context, name: String, g: Grade?) { val l = stills(ctx).filter { it.name != name }.toMutableList(); if (g != null) l.add(0, Still(name, g.copy())); safe(looks(ctx), JSONArray().apply { l.forEach { put(JSONObject().put("n", it.name).put("g", it.grade.toJson())) } }.toString()) }
}
