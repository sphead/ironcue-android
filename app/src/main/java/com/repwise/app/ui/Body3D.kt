package com.repwise.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.view.Choreographer
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import com.repwise.app.engine.MuscleWeek
import com.repwise.app.engine.tr
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The approved 3D muscle bodies (man and woman side by side). Drag left or right to turn them; up and down still
 * scrolls the page. Each muscle group is coloured by this week: done = your colour, started = pale, not yet = grey.
 * Bodies: MakeHuman (CC0). Muscle outlines: BodyParts3D (CC BY 4.0, credited in About). Same as iOS.
 */
@Composable
fun Body3D(levels: Map<String, MuscleWeek.Level>, back: Boolean, accent: Color, dark: Boolean, modifier: Modifier = Modifier) {
    val label = tr("Muscles this week")
    AndroidView(
        factory = { Body3DView(it) },
        update = { it.set(levels, back, accent.toArgb(), dark) },
        modifier = modifier.semantics { contentDescription = label },
    )
}

@SuppressLint("ViewConstructor")
private class Body3DView(context: Context) : GLSurfaceView(context) {
    private val r = Renderer(context)
    private var lastX = 0f; private var lastY = 0f; private var downX = 0f; private var downY = 0f
    private var dir = 0   // 0 undecided, 1 horizontal (ours), 2 vertical (the page's)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var lastT = 0L
    private var looping = false
    private var facingBack = false

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 4)
        holder.setFormat(android.graphics.PixelFormat.TRANSLUCENT)
        setZOrderOnTop(false)
        setRenderer(r)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun set(levels: Map<String, MuscleWeek.Level>, back: Boolean, accent: Int, dark: Boolean) {
        r.setColours(levels, accent, dark)
        if (back != facingBack) { facingBack = back; r.turn(back); loop() }
        requestRender()
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(t: Long) {
            if (r.step()) { requestRender(); Choreographer.getInstance().postFrameCallback(this) } else { looping = false; requestRender() }
        }
    }
    private fun loop() { if (!looping) { looping = true; Choreographer.getInstance().postFrameCallback(frame) } }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; lastX = e.x; lastY = e.y; dir = 0; lastT = e.eventTime; r.grab() }
            MotionEvent.ACTION_MOVE -> {
                if (dir == 0 && (abs(e.x - downX) > slop || abs(e.y - downY) > slop)) {
                    dir = if (abs(e.x - downX) > abs(e.y - downY)) 1 else 2
                    parent?.requestDisallowInterceptTouchEvent(dir == 1)
                    if (dir == 2) return false
                }
                if (dir == 1) {
                    val dx = e.x - lastX; val dt = (e.eventTime - lastT).coerceAtLeast(1)
                    r.drag(dx * 0.012f, dx * 0.012f * 16f / dt)
                    lastX = e.x; lastT = e.eventTime; requestRender()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { r.release(); parent?.requestDisallowInterceptTouchEvent(false); loop() }
        }
        return dir != 2
    }

    override fun onDetachedFromWindow() { Choreographer.getInstance().removeFrameCallback(frame); looping = false; super.onDetachedFromWindow() }

    private class Mesh(val pos: FloatBuffer, val nrm: FloatBuffer, val uv: FloatBuffer, val grown: FloatBuffer, val idx: ShortBuffer, val count: Int,
                       val regions: ByteArray, val lines: ByteArray, val size: Int) { var tex = 0; var dirty = true; var pixels: IntArray? = null }

    private class Renderer(val ctx: Context) : GLSurfaceView.Renderer {
        @Volatile private var angle = 0f
        @Volatile private var velocity = 0f
        @Volatile private var target: Float? = null
        @Volatile private var dragging = false
        private val meshes = ArrayList<Mesh>()
        private var prog = 0; private var ink = 0
        private val proj = FloatArray(16); private val view = FloatArray(16)
        private var colourKey = ""

        fun grab() { dragging = true; target = null; velocity = 0f }
        fun drag(d: Float, v: Float) { angle += d; velocity = v }
        fun release() { dragging = false }
        fun turn(back: Boolean) {
            val full = (2 * Math.PI).toFloat()
            target = if (back) ((angle - Math.PI.toFloat()) / full).roundToInt() * full + Math.PI.toFloat() else (angle / full).roundToInt() * full
            velocity = 0f
        }
        /** One animation step; false when it has settled. */
        fun step(): Boolean {
            if (dragging) return true
            target?.let { t ->
                angle += (t - angle) * 0.12f
                if (abs(t - angle) < 0.001f) { angle = t; target = null }
                return target != null
            }
            if (abs(velocity) > 0.0005f) { angle += velocity; velocity *= 0.94f; return true }
            return false
        }

        fun setColours(levels: Map<String, MuscleWeek.Level>, accent: Int, dark: Boolean) {
            val key = levels.toSortedMap().entries.joinToString("") { "${it.key}${it.value.ordinal}" } + accent + dark
            if (key == colourKey) return
            colourKey = key
            val grey = if (dark) 0xFF6B6B6B.toInt() else 0xFF8A8F99.toInt()
            val skin = if (dark) 0xFF4D4D4D.toInt() else 0xFF61666E.toInt()
            fun mix(a: Int, b: Int, sh: Int) = minOf(255, (((a shr sh) and 255) * 45 + ((b shr sh) and 255) * 55) / 100 + 40)
            val some = (0xFF shl 24) or (mix(accent, grey, 16) shl 16) or (mix(accent, grey, 8) shl 8) or mix(accent, grey, 0)
            val table = IntArray(NAMES.size) { i ->
                if (i < 3) skin else when (levels[NAMES[i]] ?: MuscleWeek.Level.NONE) {
                    MuscleWeek.Level.DONE -> accent or (0xFF shl 24); MuscleWeek.Level.SOME -> some; MuscleWeek.Level.NONE -> grey
                }
            }
            val line = 0xFF202226.toInt()
            synchronized(meshes) {
                for (m in meshes) {
                    val px = IntArray(m.size * m.size) { if (m.lines[it].toInt() == 1) line else table[m.regions[it].toInt().coerceIn(0, NAMES.size - 1)] }
                    m.pixels = px; m.dirty = true
                }
            }
            pending = Triple(levels, accent, dark)
        }
        private var pending: Triple<Map<String, MuscleWeek.Level>, Int, Boolean>? = null

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            prog = program(VS, FS); ink = program(VS, FS_INK)
            synchronized(meshes) {
                meshes.clear()
                for (n in listOf("male", "female")) runCatching { meshes.add(load(n)) }
            }
            // Colours computed before the meshes existed: compute again now.
            pending?.let { (l, a, d) -> colourKey = ""; setColours(l, a, d) }
        }

        override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
            GLES20.glViewport(0, 0, w, h)
            Matrix.perspectiveM(proj, 0, 24f, w.toFloat() / h.coerceAtLeast(1), 0.1f, 50f)
            // Fit both bodies across narrow cards too.
            val aspect = w.toFloat() / h.coerceAtLeast(1)
            val t = Math.tan(Math.toRadians(12.0)).toFloat()
            val d = maxOf(1.95f / 2 / t, 1.5f / 2 / (t * aspect))
            Matrix.setLookAtM(view, 0, 0f, 0.86f, d, 0f, 0.84f, 0f, 0f, 1f, 0f)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            val list = synchronized(meshes) { meshes.toList() }
            list.forEachIndexed { i, m ->
                if (m.dirty) upload(m)
                val model = FloatArray(16); Matrix.setIdentityM(model, 0)
                Matrix.rotateM(model, 0, Math.toDegrees(angle.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.translateM(model, 0, if (i == 0) -0.36f else 0.36f, 0f, 0f)
                val mv = FloatArray(16); val mvp = FloatArray(16)
                Matrix.multiplyMM(mv, 0, view, 0, model, 0); Matrix.multiplyMM(mvp, 0, proj, 0, mv, 0)
                // Outline: the dark shell, back faces only.
                GLES20.glCullFace(GLES20.GL_FRONT); draw(ink, m, mvp, model, true)
                GLES20.glCullFace(GLES20.GL_BACK); draw(prog, m, mvp, model, false)
            }
        }

        private fun draw(p: Int, m: Mesh, mvp: FloatArray, model: FloatArray, shell: Boolean) {
            GLES20.glUseProgram(p)
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(p, "uMvp"), 1, false, mvp, 0)
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(p, "uModel"), 1, false, model, 0)
            fun attr(name: String, buf: FloatBuffer, n: Int) {
                val loc = GLES20.glGetAttribLocation(p, name); if (loc < 0) return
                buf.position(0); GLES20.glEnableVertexAttribArray(loc); GLES20.glVertexAttribPointer(loc, n, GLES20.GL_FLOAT, false, 0, buf)
            }
            attr("aPos", if (shell) m.grown else m.pos, 3); attr("aNrm", m.nrm, 3); attr("aUv", m.uv, 2)
            if (!shell) { GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, m.tex); GLES20.glUniform1i(GLES20.glGetUniformLocation(p, "uTex"), 0) }
            m.idx.position(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, m.count, GLES20.GL_UNSIGNED_SHORT, m.idx)
        }

        private fun upload(m: Mesh) {
            val px = m.pixels ?: return
            if (m.tex == 0) { val t = IntArray(1); GLES20.glGenTextures(1, t, 0); m.tex = t[0] }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, m.tex)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            val bmp = Bitmap.createBitmap(px, m.size, m.size, Bitmap.Config.ARGB_8888)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0); bmp.recycle()
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            m.dirty = false
        }

        private fun load(name: String): Mesh {
            val bytes = ctx.assets.open("body3d/$name.bin").use { it.readBytes() }
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(bytes.size > 12 && String(bytes, 0, 4) == "ICB1")
            val n = bb.getInt(4); val c = bb.getInt(8)
            require(n in 1..65535 && c > 0 && c % 3 == 0 && bytes.size >= 12 + n * 32 + c * 2)
            fun floats(off: Int, count: Int): FloatBuffer {
                val out = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                for (i in 0 until count) out.put(bb.getFloat(off + i * 4)); out.position(0); return out
            }
            val pos = floats(12, n * 3); val nrm = floats(12 + n * 12, n * 3); val uv = floats(12 + n * 24, n * 2)
            val grown = ByteBuffer.allocateDirect(n * 12).order(ByteOrder.nativeOrder()).asFloatBuffer()
            for (i in 0 until n * 3) grown.put(pos.get(i) + nrm.get(i) * 0.0055f); grown.position(0)
            val idx = ByteBuffer.allocateDirect(c * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
            val io = 12 + n * 32
            for (i in 0 until c) idx.put(bb.getShort(io + i * 2)); idx.position(0)
            val bmp = ctx.assets.open("body3d/${name}_regions.png").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false }) }!!
            val size = bmp.width; require(bmp.height == size)
            val argb = IntArray(size * size); bmp.getPixels(argb, 0, size, 0, 0, size, size); bmp.recycle()
            val regions = ByteArray(size * size) { (((argb[it] shr 16) and 255) + 9).div(18).coerceIn(0, NAMES.size - 1).toByte() }
            val lines = ByteArray(size * size) { if (((argb[it] shr 8) and 255) > 127) 1 else 0 }
            return Mesh(pos, nrm, uv, grown, idx, c, regions, lines, size)
        }

        companion object {
            val NAMES = listOf("empty", "skin", "other", "chest", "core", "shoulders", "upperback", "back", "arms", "armsback", "legs", "legsback", "glutes", "calves")
            const val VS = """
                uniform mat4 uMvp; uniform mat4 uModel;
                attribute vec3 aPos; attribute vec3 aNrm; attribute vec2 aUv;
                varying vec2 vUv; varying vec3 vN;
                void main() { vUv = aUv; vN = mat3(uModel) * aNrm; gl_Position = uMvp * vec4(aPos, 1.0); }"""
            const val FS = """
                precision mediump float;
                uniform sampler2D uTex; varying vec2 vUv; varying vec3 vN;
                void main() {
                    vec3 n = normalize(vN);
                    float key = max(dot(n, normalize(vec3(0.35, 0.6, 0.8))), 0.0);
                    float back = max(dot(n, normalize(vec3(-0.4, 0.4, -0.8))), 0.0);
                    float light = 0.62 + 0.38 * key + 0.18 * back;
                    vec3 c = texture2D(uTex, vUv).rgb * light;
                    gl_FragColor = vec4(min(c, vec3(1.0)), 1.0);
                }"""
            const val FS_INK = """
                precision mediump float;
                void main() { gl_FragColor = vec4(0.13, 0.13, 0.14, 1.0); }"""

            fun program(vs: String, fs: String): Int {
                fun shader(type: Int, src: String) = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }
                return GLES20.glCreateProgram().also {
                    GLES20.glAttachShader(it, shader(GLES20.GL_VERTEX_SHADER, vs)); GLES20.glAttachShader(it, shader(GLES20.GL_FRAGMENT_SHADER, fs)); GLES20.glLinkProgram(it)
                }
            }
        }
    }
}
