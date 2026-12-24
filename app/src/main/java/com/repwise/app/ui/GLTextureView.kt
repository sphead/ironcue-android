package com.repwise.app.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.HandlerThread
import android.view.TextureView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import javax.microedition.khronos.opengles.GL10

/**
 * An OpenGL view drawn inside the normal view layers (a TextureView), so it is see-through, moves with the page,
 * and never shows a black box behind it during transitions or scrolling, which GLSurfaceView does.
 * It keeps the small part of GLSurfaceView's API that the 3D bodies use: setRenderer, requestRender (draws when
 * asked) and queueEvent. Everything GL runs on one thread per view.
 */
open class GLTextureView(context: Context, private val glVersion: Int = 2) : TextureView(context), TextureView.SurfaceTextureListener {
    private var renderer: GLSurfaceView.Renderer? = null
    private val thread = HandlerThread("ironcue-gl").apply { start() }
    private val gl = Handler(thread.looper)
    private var egl: EGL10? = null
    private var display: EGLDisplay? = null
    private var config: EGLConfig? = null
    private var ctx: EGLContext? = null
    private var surface: EGLSurface? = null
    @Volatile private var pending = false
    @Volatile private var shut = false

    /** Below 1 the picture is painted a little smaller and stretched, which is much lighter on very fine screens. */
    protected var scale = 1f

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    fun setRenderer(r: GLSurfaceView.Renderer) { renderer = r }

    fun queueEvent(r: Runnable) { if (!shut) gl.post(r) }
    fun queueEvent(r: () -> Unit) = queueEvent(Runnable(r))

    fun requestRender() {
        if (shut || pending) return
        pending = true
        gl.post { pending = false; drawFrame() }
    }

    /** Stops the GL thread for good (when the view is thrown away). */
    fun shutdown() {
        if (shut) return
        shut = true
        gl.post { destroySurface(); destroyContext(); thread.quitSafely() }
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        if (shut) return
        gl.post {
            val sw = (w * scale).toInt().coerceAtLeast(1); val sh = (h * scale).toInt().coerceAtLeast(1)
            if (scale < 1f) st.setDefaultBufferSize(sw, sh)
            if (!makeSurface(st)) return@post
            val g = ctx?.gl as? GL10
            renderer?.onSurfaceCreated(g, config)
            renderer?.onSurfaceChanged(g, sw, sh)
            drawFrame()
        }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
        gl.post {
            if (surface == null) return@post
            val sw = (w * scale).toInt().coerceAtLeast(1); val sh = (h * scale).toInt().coerceAtLeast(1)
            if (scale < 1f) st.setDefaultBufferSize(sw, sh)
            renderer?.onSurfaceChanged(ctx?.gl as? GL10, sw, sh); drawFrame()
        }
    }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        // The GL surface must let go of the texture before it is released.
        if (!shut && thread.isAlive) {
            val done = CountDownLatch(1)
            gl.post { destroySurface(); done.countDown() }
            done.await(500, TimeUnit.MILLISECONDS)
        }
        return true
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    private fun drawFrame() {
        val e = egl ?: return; val s = surface ?: return
        renderer?.onDrawFrame(ctx?.gl as? GL10)
        e.eglSwapBuffers(display, s)
    }

    private fun makeSurface(st: SurfaceTexture): Boolean {
        val e = egl ?: (EGLContext.getEGL() as EGL10).also { egl = it }
        if (display == null) {
            val d = e.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
            if (!e.eglInitialize(d, IntArray(2))) return false
            display = d
        }
        if (config == null) config = chooseConfig(e, display!!, 4) ?: chooseConfig(e, display!!, 0) ?: return false
        if (ctx == null) {
            ctx = e.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, intArrayOf(EGL_CONTEXT_CLIENT_VERSION, glVersion, EGL10.EGL_NONE))
            if (ctx == null || ctx == EGL10.EGL_NO_CONTEXT) { ctx = null; return false }
        }
        destroySurface()
        surface = e.eglCreateWindowSurface(display, config, st, null)
        if (surface == null || surface == EGL10.EGL_NO_SURFACE) { surface = null; return false }
        return e.eglMakeCurrent(display, surface, surface, ctx)
    }

    private fun chooseConfig(e: EGL10, d: EGLDisplay, samples: Int): EGLConfig? {
        val attrs = mutableListOf(
            EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, if (glVersion >= 3) 0x40 else EGL_OPENGL_ES2_BIT,
        )
        if (samples > 0) attrs += listOf(EGL10.EGL_SAMPLE_BUFFERS, 1, EGL10.EGL_SAMPLES, samples)
        attrs += EGL10.EGL_NONE
        val out = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
        return if (e.eglChooseConfig(d, attrs.toIntArray(), out, 1, n) && n[0] > 0) out[0] else null
    }

    private fun destroySurface() {
        val e = egl ?: return
        surface?.let {
            e.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
            e.eglDestroySurface(display, it)
        }
        surface = null
    }

    private fun destroyContext() {
        val e = egl ?: return
        ctx?.let { e.eglDestroyContext(display, it) }
        ctx = null
        display?.let { e.eglTerminate(it) }
        display = null
    }

    private companion object {
        const val EGL_CONTEXT_CLIENT_VERSION = 0x3098
        const val EGL_OPENGL_ES2_BIT = 4
    }
}
