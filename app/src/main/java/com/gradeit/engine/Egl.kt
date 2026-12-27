package com.gradeit

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.view.Surface

/** An OpenGL ES 3 context without a screen, plus the surfaces it draws to: the preview or a video encoder. [ten] = 10 bits per colour. */
class Egl(ten: Boolean = false, share: EGLContext = EGL14.EGL_NO_CONTEXT) {
    val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); private val config: EGLConfig; val context: EGLContext; private val none: EGLSurface; val tenBit: Boolean
    init {
        val v = IntArray(2); check(EGL14.eglInitialize(display, v, 0, v, 1)) { "no graphics" }
        fun pick(b: Int, a: Int, record: Int = 1): EGLConfig? { val l = intArrayOf(EGL14.EGL_RED_SIZE, b, EGL14.EGL_GREEN_SIZE, b, EGL14.EGL_BLUE_SIZE, b, EGL14.EGL_ALPHA_SIZE, a, EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT, 0x3142 /* for encoders */, record, EGL14.EGL_NONE)
            val c = arrayOfNulls<EGLConfig>(1); val n = IntArray(1); return if (EGL14.eglChooseConfig(display, l, 0, c, 0, 1, n, 0) && n[0] > 0) c[0] else null }
        val c10 = if (ten) pick(10, 2) ?: pick(10, 2, -1) else null;          // some chips don't name their 10-bit surfaces as recordable, though they are
         tenBit = c10 != null; config = c10 ?: pick(8, 8) ?: throw IllegalStateException("This phone has no OpenGL ES 3")
        context = EGL14.eglCreateContext(display, config, share, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0); check(context != EGL14.EGL_NO_CONTEXT) { "This phone has no OpenGL ES 3" }
        none = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0); idle()
    }
    /** A target on a screen surface or encoder. [hdr] = 0 normal, 1 HLG, 2 PQ: tells the receiver what the numbers mean, where the phone knows how to. */
    fun window(s: Surface, hdr: Int = 0): EGLSurface { val names = EGL14.eglQueryString(display, EGL14.EGL_EXTENSIONS) ?: ""
        val space = if (hdr == 1 && "EGL_EXT_gl_colorspace_bt2020_hlg" in names) 0x3540 else if (hdr == 2 && "EGL_EXT_gl_colorspace_bt2020_pq" in names) 0x3340 else 0
        if (space != 0) { val w = EGL14.eglCreateWindowSurface(display, config, s, intArrayOf(0x309D, space, EGL14.EGL_NONE), 0); if (w != null && w != EGL14.EGL_NO_SURFACE) return w; EGL14.eglGetError() }
        return plain(s) }
    /** The same without saying what the numbers mean. */
    private fun plain(s: Surface): EGLSurface = EGL14.eglCreateWindowSurface(display, config, s, intArrayOf(EGL14.EGL_NONE), 0).also { check(it != EGL14.EGL_NO_SURFACE) { "can't draw to this surface" } }
    /** Draws to this target from now on. */
    fun use(s: EGLSurface) = EGL14.eglMakeCurrent(display, s, s, context)
    /** Keeps the context alive without a surface. */
    fun idle() { check(EGL14.eglMakeCurrent(display, none, none, context)) { "graphics lost" } }
    /** Time stamp of the next frame, for encoders. */
    fun time(s: EGLSurface, ns: Long) = EGLExt.eglPresentationTimeANDROID(display, s, ns)
    /** Shows what was drawn, or hands it to the encoder. */
    fun show(s: EGLSurface) = EGL14.eglSwapBuffers(display, s)
    /** Gives a target up. */
    fun drop(s: EGLSurface) { idle(); EGL14.eglDestroySurface(display, s) }
    /** Ends the context. */
    fun close() { EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); EGL14.eglDestroySurface(display, none); EGL14.eglDestroyContext(display, context); EGL14.eglReleaseThread() }
}
