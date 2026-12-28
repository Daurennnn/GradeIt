package com.gradeit

import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

// A thin layer over OpenGL ES 3: programs, textures and targets. Everything here runs on the thread that owns the GL context.

/**
 * Filling a texture binds it to the place that is active, and would push out another one that is already set up for the shader. So all filling is done in
 * a place no shader uses. (Up to version 0.3 the first picture after a change of a curve could be drawn with the wrong table.)
 */
fun spare() = glActiveTexture(GL_TEXTURE0 + 15)

/** A compiled shader pair with its uniforms, looked up by name once. */
class Prog(vert: String, frag: String, val name: String) {
    val id: Int = glCreateProgram(); private val at = HashMap<String, Int>()
    init {
        for ((t, s) in listOf(GL_VERTEX_SHADER to vert, GL_FRAGMENT_SHADER to frag)) { val h = glCreateShader(t); glShaderSource(h, s); glCompileShader(h)
            val ok = IntArray(1); glGetShaderiv(h, GL_COMPILE_STATUS, ok, 0); if (ok[0] == 0) throw IllegalStateException("shader $name: " + glGetShaderInfoLog(h))
            glAttachShader(id, h); glDeleteShader(h) }
        glLinkProgram(id); val ok = IntArray(1); glGetProgramiv(id, GL_LINK_STATUS, ok, 0); if (ok[0] == 0) throw IllegalStateException("shader $name: " + glGetProgramInfoLog(id))
    }
    /** Makes this program the active one. */
    fun use() = glUseProgram(id)
    operator fun get(n: String): Int = at.getOrPut(n) { glGetUniformLocation(id, n) }
    /** Sets a whole number of the shader. */
    fun i(n: String, v: Int) = glUniform1i(this[n], v)
    /** Sets a number of the shader. */
    fun f(n: String, v: Float) = glUniform1f(this[n], v)
    /** Sets two numbers. */
    fun f(n: String, a: Float, b: Float) = glUniform2f(this[n], a, b)
    /** Sets three numbers. */
    fun f(n: String, a: Float, b: Float, c: Float) = glUniform3f(this[n], a, b, c)
    /** Sets four numbers. */
    fun f(n: String, a: Float, b: Float, c: Float, d: Float) = glUniform4f(this[n], a, b, c, d)
    /** Binds a texture to unit [u] for sampler [n]. */
    fun tex(n: String, u: Int, t: Int, target: Int = GL_TEXTURE_2D) { glActiveTexture(GL_TEXTURE0 + u); glBindTexture(target, t); glUniform1i(this[n], u) }
}

/** A texture that can also be drawn into. 16-bit floats keep values above white and below black. */
class Tex(val w: Int, val h: Int, val format: Int = GL_RGBA16F, target: Boolean = true) {
    val id: Int; val fbo: Int
    init {
        val a = IntArray(1); glGenTextures(1, a, 0); id = a[0]; spare(); glBindTexture(GL_TEXTURE_2D, id); glTexStorage2D(GL_TEXTURE_2D, 1, format, w, h); params(GL_TEXTURE_2D)
        if (target) { glGenFramebuffers(1, a, 0); fbo = a[0]; glBindFramebuffer(GL_FRAMEBUFFER, fbo); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, id, 0)
            val s = glCheckFramebufferStatus(GL_FRAMEBUFFER); if (s != GL_FRAMEBUFFER_COMPLETE) throw IllegalStateException("This phone's graphics chip can't draw into this kind of picture ($s)") } else fbo = 0
    }
    val bytes: Long get() = w.toLong() * h * when (format) { GL_RGBA16F -> 8; GL_R8 -> 1; else -> 4 }
    /** Gives the memory back. */
    fun free() { glDeleteTextures(1, intArrayOf(id), 0); if (fbo != 0) glDeleteFramebuffers(1, intArrayOf(fbo), 0) }
    companion object {
        fun params(t: Int, wrap: Int = GL_CLAMP_TO_EDGE) { glTexParameteri(t, GL_TEXTURE_MIN_FILTER, GL_LINEAR); glTexParameteri(t, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(t, GL_TEXTURE_WRAP_S, wrap); glTexParameteri(t, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE) }
        /** Numbers to 16-bit floats, which every ES 3 chip can filter. */
        fun half(v: FloatArray): ByteBuffer { val b = ByteBuffer.allocateDirect(v.size * 2).order(ByteOrder.nativeOrder()); for (x in v) b.putShort(android.util.Half.toHalf(x)); b.rewind(); return b }
        /** The texture video frames arrive in. */
        fun external(): Int { val a = IntArray(1); glGenTextures(1, a, 0); spare(); glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, a[0]); params(GLES11Ext.GL_TEXTURE_EXTERNAL_OES); return a[0] }
        fun floats(v: FloatArray): FloatBuffer = ByteBuffer.allocateDirect(v.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(v).apply { rewind() }
    }
}

/** Reuses targets of the same size, so nothing is allocated while a video plays. */
class Pool {
    private val free = ArrayList<Tex>(); private val all = ArrayList<Tex>()
    /** A picture of this size, used before or new. */
    fun get(w: Int, h: Int, format: Int = GL_RGBA16F): Tex { val i = free.indexOfFirst { it.w == w && it.h == h && it.format == format }; if (i >= 0) return free.removeAt(i); return Tex(w, h, format).also { all.add(it) } }
    /** Gives a picture back for the next use. */
    fun give(t: Tex?) { if (t != null && t !in free) free.add(t) }
    /** Throws away what isn't in use, for example after the preview changed its size. */
    fun trim(w: Int, h: Int) { val old = free.filter { it.w > w || it.h > h || (it.w * 4 < w && it.w * 64 > w) }; old.forEach { it.free(); all.remove(it) }; free.removeAll(old.toSet()); if (free.size > 24) { free.take(free.size - 24).forEach { it.free(); all.remove(it); free.remove(it) } } }
    /** Frees all of them. */
    fun clear() { all.forEach { it.free() }; all.clear(); free.clear() }
}
