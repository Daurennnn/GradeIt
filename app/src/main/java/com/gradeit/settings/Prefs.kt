package com.gradeit

import android.content.Context
import android.content.SharedPreferences

/** Where the settings are kept. */
fun settingsFile(ctx: Context): SharedPreferences = ctx.getSharedPreferences("gradeit", Context.MODE_PRIVATE)

/** All settings of the app. */
class Prefs(ctx: Context) {
    private val sp = settingsFile(ctx)
    /** Reads a whole number. */
    private fun gi(k: String, d: Int) = sp.getInt(k, d); private fun si(k: String, v: Int) = sp.edit().putInt(k, v).apply()
    /** Reads yes or no. */
    private fun gb(k: String, d: Boolean) = sp.getBoolean(k, d); private fun sb(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()
    /** Reads a text. */
    private fun gs(k: String, d: String?) = sp.getString(k, d); private fun ss(k: String, v: String?) = sp.edit().putString(k, v).apply()
    /** Reads a number. */
    private fun gf(k: String, d: Float) = sp.getFloat(k, d); private fun sf(k: String, v: Float) = sp.edit().putFloat(k, v).apply()

    // Look of the app
    var themeColor: Int get() = gi("themeColor", 0); set(v) = si("themeColor", v)
    var corners: Int get() = gi("corners", Theme.CORNER_DEFAULT); set(v) = si("corners", v)
    var haptics: Boolean get() = gb("haptics", true); set(v) = sb("haptics", v)
    // Preview
    /** 0 automatic, 1 full, 2 half, 4 quarter. */
    var quality: Int get() = gi("quality", 0); set(v) = si("quality", v)
    var useProxy: Boolean get() = gb("useProxy", true); set(v) = sb("useProxy", v)
    /** Lines of a proxy. */
    var proxySize: Int get() = gi("proxySize", 720); set(v) = si("proxySize", v)
    /** Videos with more lines than this get a proxy by themselves; 0 = never. */
    var autoProxy: Int get() = gi("autoProxy", 0); set(v) = si("autoProxy", v)
    /** How far up (dp) the top edge of the editor's controls was pulled; below 0 = pushed down. */
    var lift: Float get() = gf("lift", 0f); set(v) = sf("lift", v)
    // Scopes: which ones are open, by number, and how
    var scopes: String get() = gs("scopes", "0,4")!!; set(v) = ss("scopes", v)
    var scopesOn: Boolean get() = gb("scopesOn", true); set(v) = sb("scopesOn", v)
    /** Playing starts again at the in point. */
    var loop: Boolean get() = gb("loop", false); set(v) = sb("loop", v)
    var vectorZoom: Boolean get() = gb("vectorZoom", false); set(v) = sb("vectorZoom", v)
    var bars: Boolean get() = gb("bars", false); set(v) = sb("bars", v)
    // Export
    var outTree: String? get() = gs("outTree", null); set(v) = ss("outTree", v)
    var folder: String get() = gs("folder", "GradeIt")!!.ifBlank { "GradeIt" }; set(v) = ss("folder", v.replace(Regex("[^A-Za-z0-9 _-]"), "").trim())
    var suffix: String get() = gs("suffix", "_graded")!!; set(v) = ss("suffix", v.replace(Regex("[^A-Za-z0-9 ._-]"), ""))
    var codec: Int get() = gi("codec", 0); set(v) = si("codec", v)
    var short: Int get() = gi("short", 0); set(v) = si("short", v)
    var fps: Float get() = gf("fps", 0f); set(v) = sf("fps", v)
    var vQuality: Int get() = gi("vQuality", 2); set(v) = si("vQuality", v)
    var mbit: Float get() = gf("mbit", 0f); set(v) = sf("mbit", v)
    var sound: Boolean get() = gb("sound", true); set(v) = sb("sound", v)
    var photo: Int get() = gi("photo", 0); set(v) = si("photo", v)
    var jpeg: Int get() = gi("jpeg", 95); set(v) = si("jpeg", v)
    var long: Int get() = gi("long", 0); set(v) = si("long", v)
    var keepExif: Boolean get() = gb("keepExif", true); set(v) = sb("keepExif", v)
    var seenHelp: Boolean get() = gb("seenHelp", false); set(v) = sb("seenHelp", v)

    /** The export settings used last. */
    fun spec() = Spec(VCodec.values().getOrElse(codec) { VCodec.H264 }, short, fps, mbit, vQuality, sound = sound, photo = PFormat.values().getOrElse(photo) { PFormat.JPG }, jpeg = jpeg, long = long, suffix = suffix, keepDate = keepExif)
}
