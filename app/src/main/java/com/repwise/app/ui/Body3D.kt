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
fun Body3D(
    heat: Map<String, Double>, back: Boolean, accent: Color, dark: Boolean, modifier: Modifier = Modifier,
    pulse: Set<String> = emptySet(), replay: Int = 0, onTap: (String?) -> Unit = {},
) {
    val label = tr("Muscles this week")
    val still = androidx.compose.ui.platform.LocalContext.current.let {
        android.provider.Settings.Global.getFloat(it.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    AndroidView(
        factory = { Body3DView(it) },
        update = { it.set(heat, pulse, replay, back, accent.toArgb(), dark, still, onTap) },
        onRelease = { it.release() },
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

    private var onTap: (String?) -> Unit = {}
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? android.hardware.SensorManager
    private val tiltListener = object : android.hardware.SensorEventListener {
        override fun onSensorChanged(e: android.hardware.SensorEvent) {
            // Tilt for depth: up to about 7 degrees, eased.
            r.tiltTo((-e.values[0] / 9.81f).coerceIn(-1f, 1f) * 0.12f); loop()
        }
        override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
    }
    private var tilting = false

    fun set(heat: Map<String, Double>, pulse: Set<String>, replay: Int, back: Boolean, accent: Int, dark: Boolean, still: Boolean, onTap: (String?) -> Unit) {
        this.onTap = onTap
        r.setColours(heat, pulse, replay, accent, dark, still)
        if (back != facingBack) { facingBack = back; r.turn(back) }
        if (!still && !tilting) {
            sensors?.getDefaultSensor(android.hardware.Sensor.TYPE_GRAVITY)?.let { sensors.registerListener(tiltListener, it, android.hardware.SensorManager.SENSOR_DELAY_UI); tilting = true }
        }
        loop(); requestRender()
    }

    fun release() { if (tilting) { sensors?.unregisterListener(tiltListener); tilting = false } }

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
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                r.release(); parent?.requestDisallowInterceptTouchEvent(false); loop()
                // A tap (no drag): name the muscle under the finger.
                if (e.actionMasked == MotionEvent.ACTION_UP && dir == 0) {
                    val x = e.x / width.coerceAtLeast(1); val y = e.y / height.coerceAtLeast(1)
                    queueEvent { val g = r.pick(x, y); post { onTap(g) } }
                }
            }
        }
        return dir != 2
    }

    override fun onDetachedFromWindow() { Choreographer.getInstance().removeFrameCallback(frame); looping = false; release(); super.onDetachedFromWindow() }

    private class Mesh(val pos: FloatBuffer, val nrm: FloatBuffer, val uv: FloatBuffer, val grown: FloatBuffer, val idx: ShortBuffer, val count: Int,
                       val region: Bitmap, val posA: FloatArray, val uvA: FloatArray, val idxA: ShortArray) { var tex = 0 }

    private class Renderer(val ctx: Context) : GLSurfaceView.Renderer {
        @Volatile private var angle = 0f
        @Volatile private var velocity = 0f
        @Volatile private var target: Float? = null
        @Volatile private var dragging = false
        @Volatile private var tilt = 0f
        @Volatile private var tiltWant = 0f
        private val meshes = ArrayList<Mesh>()
        private var prog = 0; private var ink = 0; private var palTex = 0
        private val proj = FloatArray(16); private val view = FloatArray(16)
        // Colours: how deep each group is (0..1), which pulse, the fill-in start, your colour, dark mode, motion off.
        @Volatile private var heat: Map<String, Double> = emptyMap()
        @Volatile private var pulse: Set<String> = emptySet()
        @Volatile private var replay = -1
        @Volatile private var revealStart = 0L
        @Volatile private var accent = 0xFF2563EB.toInt()
        @Volatile private var dark = false
        @Volatile private var still = false

        fun grab() { dragging = true; target = null; velocity = 0f }
        fun drag(d: Float, v: Float) { angle += d; velocity = v }
        fun release() { dragging = false }
        fun tiltTo(t: Float) { tiltWant = t }
        fun turn(back: Boolean) {
            val full = (2 * Math.PI).toFloat()
            target = if (back) ((angle - Math.PI.toFloat()) / full).roundToInt() * full + Math.PI.toFloat() else (angle / full).roundToInt() * full
            velocity = 0f
        }
        private fun revealing() = !still && System.nanoTime() - revealStart < ORDER.size * 110_000_000L
        /** One animation step; false when everything has settled. */
        fun step(): Boolean {
            tilt += (tiltWant - tilt) * 0.15f
            var moving = abs(tiltWant - tilt) > 0.0005f || revealing() || (!still && pulse.isNotEmpty())
            if (dragging) return true
            target?.let { t ->
                angle += (t - angle) * 0.12f
                if (abs(t - angle) < 0.001f) { angle = t; target = null }
                if (target != null) moving = true
            }
            if (target == null && abs(velocity) > 0.0005f) { angle += velocity; velocity *= 0.94f; moving = true }
            return moving
        }

        fun setColours(heat: Map<String, Double>, pulse: Set<String>, replay: Int, accent: Int, dark: Boolean, still: Boolean) {
            this.heat = heat; this.pulse = pulse; this.accent = accent; this.dark = dark; this.still = still
            if (replay != this.replay) { this.replay = replay; revealStart = System.nanoTime() }
        }

        /** The 16-colour palette the shader looks regions up in, for this frame. */
        private fun palette(): ByteArray {
            val t = (System.nanoTime() - revealStart) / 1e9
            val shown = if (still) ORDER.size else (t / 0.11).toInt().coerceIn(0, ORDER.size)
            val phase = if (still || pulse.isEmpty()) 0.0 else (kotlin.math.sin(System.nanoTime() / 1e9 * 2 * Math.PI / 1.8) + 1) / 2
            fun c(v: Int, sh: Int) = ((v shr sh) and 255) / 255.0
            val grey = if (dark) doubleArrayOf(0.42, 0.42, 0.42) else doubleArrayOf(0.54, 0.56, 0.60)
            val skin = if (dark) doubleArrayOf(0.30, 0.30, 0.30) else doubleArrayOf(0.38, 0.40, 0.43)
            val full = doubleArrayOf(c(accent, 16), c(accent, 8), c(accent, 0))
            fun mix(a: DoubleArray, b: DoubleArray, k: Double) = DoubleArray(3) { a[it] + (b[it] - a[it]) * k }
            val pale = mix(grey, full, 0.45)
            val out = ByteArray(16 * 4)
            for (i in 0 until 16) {
                val n = NAMES.getOrNull(i)
                val col = when {
                    n == null || i < 3 -> skin
                    else -> {
                        val h = if (ORDER.indexOf(n) in 0 until shown) heat[n] ?: 0.0 else 0.0
                        // Heat build-up: pale for a set or two, full colour at the weekly target.
                        if (h > 0) mix(pale, full, ((h - 0.1) / 0.9).coerceIn(0.0, 1.0))
                        else if (n in pulse) mix(grey, pale, phase * 0.7) else grey
                    }
                }
                for (k in 0..2) out[i * 4 + k] = (col[k] * 255).roundToInt().coerceIn(0, 255).toByte()
                out[i * 4 + 3] = 255.toByte()
            }
            return out
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            prog = program(VS, FS); ink = program(VS, FS_INK)
            val t = IntArray(1); GLES20.glGenTextures(1, t, 0); palTex = t[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, palTex)
            nearest()
            synchronized(meshes) {
                meshes.clear()
                for (n in listOf("male", "female")) runCatching { meshes.add(load(n)) }
                for (m in meshes) {
                    val tt = IntArray(1); GLES20.glGenTextures(1, tt, 0); m.tex = tt[0]
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, m.tex); nearest()
                    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, m.region, 0)
                }
            }
        }

        private fun nearest() {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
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

        private fun model(i: Int): FloatArray {
            val model = FloatArray(16); Matrix.setIdentityM(model, 0)
            Matrix.rotateM(model, 0, Math.toDegrees((angle + tilt).toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.translateM(model, 0, if (i == 0) -0.36f else 0.36f, 0f, 0f)
            return model
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            val pal = palette()
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, palTex)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 16, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE,
                ByteBuffer.allocateDirect(pal.size).put(pal).apply { position(0) })
            val list = synchronized(meshes) { meshes.toList() }
            list.forEachIndexed { i, m ->
                val model = model(i)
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
            if (!shell) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, m.tex); GLES20.glUniform1i(GLES20.glGetUniformLocation(p, "uTex"), 0)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, palTex); GLES20.glUniform1i(GLES20.glGetUniformLocation(p, "uPal"), 1)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            }
            m.idx.position(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, m.count, GLES20.GL_UNSIGNED_SHORT, m.idx)
        }

        /** Tap a muscle: cast a ray from the screen point (0..1) into each body; the closest hit's region. */
        fun pick(sx: Float, sy: Float): String? {
            var best = Float.MAX_VALUE; var found: String? = null
            val list = synchronized(meshes) { meshes.toList() }
            list.forEachIndexed { i, m ->
                val mvp = FloatArray(16); val mv = FloatArray(16); val inv = FloatArray(16)
                Matrix.multiplyMM(mv, 0, view, 0, model(i), 0); Matrix.multiplyMM(mvp, 0, proj, 0, mv, 0)
                if (!Matrix.invertM(inv, 0, mvp, 0)) return@forEachIndexed
                val nx = sx * 2 - 1; val ny = 1 - sy * 2
                fun un(z: Float): FloatArray { val o = FloatArray(4); Matrix.multiplyMV(o, 0, inv, 0, floatArrayOf(nx, ny, z, 1f), 0); return floatArrayOf(o[0] / o[3], o[1] / o[3], o[2] / o[3]) }
                val o = un(-1f); val f = un(1f); val d = floatArrayOf(f[0] - o[0], f[1] - o[1], f[2] - o[2])
                val p = m.posA; val ix = m.idxA
                var k = 0
                while (k < ix.size) {
                    val a = (ix[k].toInt() and 0xFFFF) * 3; val b = (ix[k + 1].toInt() and 0xFFFF) * 3; val c = (ix[k + 2].toInt() and 0xFFFF) * 3
                    val e1x = p[b] - p[a]; val e1y = p[b + 1] - p[a + 1]; val e1z = p[b + 2] - p[a + 2]
                    val e2x = p[c] - p[a]; val e2y = p[c + 1] - p[a + 1]; val e2z = p[c + 2] - p[a + 2]
                    val hx = d[1] * e2z - d[2] * e2y; val hy = d[2] * e2x - d[0] * e2z; val hz = d[0] * e2y - d[1] * e2x
                    val det = e1x * hx + e1y * hy + e1z * hz
                    if (abs(det) > 1e-9f) {
                        val fi = 1f / det
                        val tx = o[0] - p[a]; val ty = o[1] - p[a + 1]; val tz = o[2] - p[a + 2]
                        val u = fi * (tx * hx + ty * hy + tz * hz)
                        if (u in 0f..1f) {
                            val qx = ty * e1z - tz * e1y; val qy = tz * e1x - tx * e1z; val qz = tx * e1y - ty * e1x
                            val v = fi * (d[0] * qx + d[1] * qy + d[2] * qz)
                            if (v >= 0f && u + v <= 1f) {
                                val t = fi * (e2x * qx + e2y * qy + e2z * qz)
                                if (t > 0f && t < best) {
                                    best = t
                                    val ia = a / 3 * 2; val ib = b / 3 * 2; val ic = c / 3 * 2; val w = 1 - u - v
                                    val tu = m.uvA[ia] * w + m.uvA[ib] * u + m.uvA[ic] * v
                                    val tv = m.uvA[ia + 1] * w + m.uvA[ib + 1] * u + m.uvA[ic + 1] * v
                                    val px = (tu * m.region.width).toInt().coerceIn(0, m.region.width - 1)
                                    val py = (tv * m.region.height).toInt().coerceIn(0, m.region.height - 1)
                                    val id = (((m.region.getPixel(px, py) shr 16) and 255) + 9) / 18
                                    found = NAMES.getOrNull(id)?.takeIf { id >= 3 }
                                }
                            }
                        }
                    }
                    k += 3
                }
            }
            return found
        }

        private fun load(name: String): Mesh {
            val bytes = ctx.assets.open("body3d/$name.bin").use { it.readBytes() }
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(bytes.size > 12 && String(bytes, 0, 4) == "ICB1")
            val n = bb.getInt(4); val c = bb.getInt(8)
            require(n in 1..65535 && c > 0 && c % 3 == 0 && bytes.size >= 12 + n * 32 + c * 2)
            fun arr(off: Int, count: Int) = FloatArray(count) { bb.getFloat(off + it * 4) }
            fun buf(a: FloatArray): FloatBuffer = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }
            val posA = arr(12, n * 3); val nrmA = arr(12 + n * 12, n * 3); val uvA = arr(12 + n * 24, n * 2)
            val grownA = FloatArray(n * 3) { posA[it] + nrmA[it] * 0.0055f }
            val io = 12 + n * 32
            val idxA = ShortArray(c) { bb.getShort(io + it * 2) }
            val idx = ByteBuffer.allocateDirect(c * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(idxA); position(0) }
            val bmp = ctx.assets.open("body3d/${name}_regions.png").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false }) }!!
            require(bmp.width == bmp.height)
            return Mesh(buf(posA), buf(nrmA), buf(uvA), buf(grownA), idx, c, bmp, posA, uvA, idxA)
        }

        companion object {
            val NAMES = listOf("empty", "skin", "other", "chest", "core", "shoulders", "upperback", "back", "arms", "armsback", "legs", "legsback", "glutes", "calves")
            /** The order the groups fill in. */
            val ORDER = listOf("chest", "shoulders", "arms", "core", "legs", "calves", "armsback", "upperback", "back", "glutes", "legsback")
            const val VS = """
                uniform mat4 uMvp; uniform mat4 uModel;
                attribute vec3 aPos; attribute vec3 aNrm; attribute vec2 aUv;
                varying vec2 vUv; varying vec3 vN;
                void main() { vUv = aUv; vN = mat3(uModel) * aNrm; gl_Position = uMvp * vec4(aPos, 1.0); }"""
            // Region map: R = group index x 18, G = muscle outline. The palette (16 x 1) holds this frame's colours.
            const val FS = """
                precision mediump float;
                uniform sampler2D uTex; uniform sampler2D uPal; varying vec2 vUv; varying vec3 vN;
                void main() {
                    vec4 r = texture2D(uTex, vUv);
                    float id = floor(r.r * 255.0 / 18.0 + 0.5);
                    vec3 base = r.g > 0.5 ? vec3(0.125, 0.133, 0.149) : texture2D(uPal, vec2((id + 0.5) / 16.0, 0.5)).rgb;
                    vec3 n = normalize(vN);
                    float key = max(dot(n, normalize(vec3(0.35, 0.6, 0.8))), 0.0);
                    float back = max(dot(n, normalize(vec3(-0.4, 0.4, -0.8))), 0.0);
                    float light = 0.62 + 0.38 * key + 0.18 * back;
                    gl_FragColor = vec4(min(base * light, vec3(1.0)), 1.0);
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
