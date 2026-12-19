package com.repwise.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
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
import com.repwise.app.engine.BodyMaps
import com.repwise.app.engine.tr
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.roundToInt

/** One body in a [Body3D]: the man or the woman, from the front or the back, with its own colours if given. */
data class BodySlot(val female: Boolean, val back: Boolean = false, val heat: Map<String, Double>? = null)

/** Lets a screen grab a picture of the bodies (share image). */
class Body3DCapture { internal var view: Body3DView? = null
    fun capture(done: (Bitmap?) -> Unit) { view?.capture(done) ?: done(null) }
}

/**
 * The 3D muscle bodies (Meshy man and woman, faces smoothed; approved Dec 13). Drag left or right to turn them; up and
 * down still scrolls the page. Worked muscles take your colour in three shades by sets; `fixed` colours a group outright
 * (recovery, "behind"). Each group has a thin line cut along its border. Bodies and muscle map are Ironcue's own (new
 * Meshy bodies Dec 19, map made from body landmarks). Same as iOS Body3DView.
 */
@Composable
fun Body3D(
    slots: List<BodySlot>, accent: Color, modifier: Modifier = Modifier,
    heat: Map<String, Double> = emptyMap(), fixed: Map<String, Color> = emptyMap(), pulse: Set<String> = emptySet(),
    replay: Int = 0, back: Boolean = false, highlight: String? = null, label: String = tr("Muscles this week"),
    capture: Body3DCapture? = null, fillOnOpen: Boolean = false, focus: String? = null, onTap: (String?) -> Unit = {},
) {
    val still = androidx.compose.ui.platform.LocalContext.current.let {
        android.provider.Settings.Global.getFloat(it.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    AndroidView(
        factory = { Body3DView(it) },
        update = {
            capture?.view = it
            it.set(slots, heat, fixed.mapValues { (_, c) -> BodyMaps.RGB.of(c.toArgb()) }, pulse, replay, back, highlight,
                BodyMaps.RGB.of(accent.toArgb()), still, fillOnOpen, focus, onTap)
        },
        onRelease = { it.release(); it.shutdown(); if (capture?.view === it) capture.view = null },
        modifier = modifier.semantics { contentDescription = label },
    )
}

@SuppressLint("ViewConstructor")
class Body3DView(context: Context) : GLTextureView(context) {
    private val r = Renderer(context)
    private var lastX = 0f; private var downX = 0f; private var downY = 0f
    private var dir = 0   // 0 undecided, 1 horizontal (ours), 2 vertical (the page's)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var lastT = 0L
    private var looping = false
    private var facingBack = false
    private var lastFocus: String? = null

    init {
        // Drawn inside the view layers (TextureView), so there is never a black box behind the bodies.
        setRenderer(r)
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

    fun set(slots: List<BodySlot>, heat: Map<String, Double>, fixed: Map<String, BodyMaps.RGB>, pulse: Set<String>, replay: Int, back: Boolean,
            highlight: String?, accent: BodyMaps.RGB, still: Boolean, fillOnOpen: Boolean, focus: String?, onTap: (String?) -> Unit) {
        this.onTap = onTap
        r.setState(slots, heat, fixed, pulse, replay, highlight, accent, still, fillOnOpen)
        if (focus == null && lastFocus != null && slots.size == 1) r.turn(facingBack)
        lastFocus = focus
        r.setFocus(focus)
        if (back != facingBack) { facingBack = back; r.turn(back) }
        if (!still && !tilting) {
            sensors?.getDefaultSensor(android.hardware.Sensor.TYPE_GRAVITY)?.let { sensors.registerListener(tiltListener, it, android.hardware.SensorManager.SENSOR_DELAY_UI); tilting = true }
        }
        loop(); requestRender()
    }

    fun release() { if (tilting) { sensors?.unregisterListener(tiltListener); tilting = false } }

    /** A picture of what's on screen now (transparent where there's no body). */
    fun capture(done: (Bitmap?) -> Unit) {
        if (width <= 0 || height <= 0) { done(null); return }
        done(runCatching { bitmap }.getOrNull())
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
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; lastX = e.x; dir = 0; lastT = e.eventTime; r.grab() }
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

    /** A body file (ICB2), loaded once and shared by every view. */
    /** Loads both bodies once (call early, off the main thread), so colours show at once later. */
    companion object { fun preload(ctx: Context) { Mesh.get(ctx, false); Mesh.get(ctx, true) } }

    private class Mesh(val pos: FloatBuffer, val nrm: FloatBuffer, val uv: FloatBuffer, val idx: ShortBuffer, val count: Int,
                       val posA: FloatArray, val region: ByteArray, val idxA: ShortArray) {
        /** Centre of each muscle group (by slot), where the camera goes when it is tapped. */
        val centre: Array<FloatArray?> by lazy {
            val sum = Array(16) { DoubleArray(4) }
            for (v in region.indices) { val r = region[v].toInt(); val k = sum[r]; k[0] += posA[v * 3]; k[1] += posA[v * 3 + 1]; k[2] += posA[v * 3 + 2]; k[3] += 1.0 }
            Array(16) { r -> sum[r].takeIf { it[3] > 0 }?.let { floatArrayOf((it[0] / it[3]).toFloat(), (it[1] / it[3]).toFloat(), (it[2] / it[3]).toFloat()) } }
        }
        companion object {
            private val cache = HashMap<Boolean, Mesh>()
            @Synchronized fun get(ctx: Context, female: Boolean): Mesh? = cache[female] ?: runCatching { load(ctx, if (female) "female" else "male") }.getOrNull()?.also { cache[female] = it }

            private fun load(ctx: Context, name: String): Mesh {
                val bytes = ctx.assets.open("body3d/$name.bin").use { it.readBytes() }
                val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                require(bytes.size > 12 && String(bytes, 0, 4) == "ICB2")
                val n = bb.getInt(4); val c = bb.getInt(8)
                require(n in 1..65536 && c > 0 && c % 3 == 0 && bytes.size >= 12 + n * 32 + c * 2)
                fun arr(off: Int, count: Int) = FloatArray(count) { bb.getFloat(off + it * 4) }
                fun buf(a: FloatArray): FloatBuffer = ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }
                val posA = arr(12, n * 3); val nrmA = arr(12 + n * 12, n * 3); val uvA = arr(12 + n * 24, n * 2)
                val io = 12 + n * 32
                val idxA = ShortArray(c) { bb.getShort(io + it * 2) }
                val idx = ByteBuffer.allocateDirect(c * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply { put(idxA); position(0) }
                val region = ByteArray(n) { (uvA[it * 2] * 16).toInt().coerceIn(0, 15).toByte() }
                return Mesh(buf(posA), buf(nrmA), buf(uvA), idx, c, posA, region, idxA)
            }
        }
    }

    private class Renderer(val ctx: Context) : GLSurfaceView.Renderer {
        @Volatile private var angle = 0f
        @Volatile private var velocity = 0f
        @Volatile private var target: Float? = null
        @Volatile private var dragging = false
        @Volatile private var tilt = 0f
        @Volatile private var tiltWant = 0f
        @Volatile private var slots: List<BodySlot> = emptyList()
        private var meshes: List<Mesh?> = emptyList()
        private var meshKey: List<Boolean> = emptyList()
        private var prog = 0
        private var palTex = IntArray(0)
        private val proj = FloatArray(16); private val view = FloatArray(16)
        private var aspect = 1f
        @Volatile private var heat: Map<String, Double> = emptyMap()
        @Volatile private var fixed: Map<String, BodyMaps.RGB> = emptyMap()
        @Volatile private var pulse: Set<String> = emptySet()
        @Volatile private var highlight: String? = null
        @Volatile private var replay = -1
        @Volatile private var revealStart = 0L
        @Volatile private var accent = BodyMaps.RGB(0.23, 0.51, 0.96)
        @Volatile private var still = false

        @Volatile private var focus: String? = null
        private var zoom = 0f
        private var focusPt = floatArrayOf(0f, 0.9f, 0f)
        private var baseD = 4f

        /** Tap zoom: ease the camera to a muscle group; the others dim. null goes back. */
        fun setFocus(g: String?) {
            if (g == focus) return
            focus = g
            if (g != null && slots.size == 1) turn(g in BACK_GROUPS)
            if (still) zoom = if (g != null) 1f else 0f
        }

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
            val zw = if (focus != null) 1f else 0f
            zoom = if (still) zw else zoom + (zw - zoom) * 0.14f
            var moving = abs(tiltWant - tilt) > 0.0005f || revealing() || (!still && pulse.isNotEmpty()) || abs(zw - zoom) > 0.002f
            if (dragging) return true
            target?.let { t ->
                angle += (t - angle) * 0.12f
                if (abs(t - angle) < 0.001f) { angle = t; target = null }
                if (target != null) moving = true
            }
            if (target == null && abs(velocity) > 0.0005f) { angle += velocity; velocity *= 0.94f; moving = true }
            return moving
        }

        fun setState(slots: List<BodySlot>, heat: Map<String, Double>, fixed: Map<String, BodyMaps.RGB>, pulse: Set<String>, replay: Int,
                     highlight: String?, accent: BodyMaps.RGB, still: Boolean, fillOnOpen: Boolean) {
            this.slots = slots; this.heat = heat; this.fixed = fixed; this.pulse = pulse; this.highlight = highlight; this.accent = accent; this.still = still
            // Colours show at once when a screen opens; only a later change of `replay` (or the screen after a workout) fills them in.
            if (replay != this.replay) { val first = this.replay == -1; this.replay = replay; if (!first || fillOnOpen) revealStart = System.nanoTime() }
        }

        /** This frame's 16 × 2 palette for one body (row 0 = fill, row 1 = outline). */
        private fun palette(s: BodySlot): ByteBuffer {
            val t = (System.nanoTime() - revealStart) / 1e9
            val shown = if (still) null else (t / 0.11).toInt().coerceIn(0, ORDER.size).let { if (it >= ORDER.size) null else ORDER.take(it).toSet() }
            val phase = if (still || pulse.isEmpty()) 0.0 else (kotlin.math.sin(System.nanoTime() / 1e9 * 2 * Math.PI / 1.8) + 1) / 2
            val p0 = BodyMaps.palette(s.heat ?: heat, fixed, accent, shown, pulse, phase, highlight)
            val f = focus; val dim = (zoom * 0.6).toDouble()
            val p = if (f == null && zoom < 0.01f) p0 else p0.mapIndexed { row, cs -> cs.mapIndexed { i, c ->
                if (i >= 3 && BodyMaps.slots.getOrNull(i) != f && row % 2 == 0) c.mix(DIM, dim) else c } }
            val out = ByteBuffer.allocateDirect(16 * 4 * 4)
            for (row in 0..3) for (c in p[row]) {
                out.put((c.r * 255).roundToInt().coerceIn(0, 255).toByte()); out.put((c.g * 255).roundToInt().coerceIn(0, 255).toByte())
                out.put((c.b * 255).roundToInt().coerceIn(0, 255).toByte()); out.put(255.toByte())
            }
            out.position(0); return out
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glCullFace(GLES20.GL_BACK)
            prog = program(VS, FS)
            palTex = IntArray(0); meshKey = emptyList()
        }

        /** Bodies and their palette textures follow the slots (loaded on the GL thread). */
        private fun ensure() {
            val key = slots.map { it.female }
            if (key == meshKey && palTex.size == key.size) return
            if (palTex.isNotEmpty()) GLES20.glDeleteTextures(palTex.size, palTex, 0)
            palTex = IntArray(key.size)
            if (key.isNotEmpty()) GLES20.glGenTextures(key.size, palTex, 0)
            for (t in palTex) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            }
            meshes = key.map { Mesh.get(ctx, it) }
            meshKey = key
            fitCamera()
        }

        override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
            GLES20.glViewport(0, 0, w, h)
            aspect = w.toFloat() / h.coerceAtLeast(1)
            Matrix.perspectiveM(proj, 0, 22f, aspect, 0.1f, 50f)
            fitCamera()
        }

        private fun fitCamera() {
            val t = Math.tan(Math.toRadians(11.0)).toFloat()
            val width = maxOf(1, slots.size) * GAP; val height = 1.9f
            val d = maxOf(height / 2 / t, width / 2 / (t * aspect))
            baseD = d
            Matrix.setLookAtM(view, 0, 0f, 0.9f, d, 0f, 0.88f, 0f, 0f, 1f, 0f)
        }

        /** Each body turns on its own spot (back views start half a turn round). */
        private fun model(i: Int, n: Int, back: Boolean): FloatArray {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, (i - (n - 1) / 2f) * GAP, 0f, 0f)
            Matrix.rotateM(m, 0, Math.toDegrees((angle + tilt + if (back) Math.PI.toFloat() else 0f).toDouble()).toFloat(), 0f, 1f, 0f)
            return m
        }

        /** The camera this frame: the whole bodies, or eased in on the tapped group. */
        private fun camera() {
            val g = focus
            if (g != null) {
                val list = slots
                val want = g in BACK_GROUPS
                val i = list.indexOfFirst { it.back == want }.takeIf { it >= 0 } ?: 0
                val c = meshes.getOrNull(i)?.centre?.getOrNull(BodyMaps.slots.indexOf(g))
                if (c != null) { val o = FloatArray(4); Matrix.multiplyMV(o, 0, model(i, list.size, list[i].back), 0, floatArrayOf(c[0], c[1], c[2], 1f), 0); focusPt = floatArrayOf(o[0], o[1], o[2]) }
            }
            val z = zoom * zoom * (3 - 2 * zoom)
            val cx = focusPt[0] * z; val cy = 0.88f + (focusPt[1] - 0.88f) * z
            val ez = baseD + (focusPt[2] + baseD * 0.34f - baseD) * z
            Matrix.setLookAtM(view, 0, cx, cy + 0.02f * (1 - z), ez, cx, cy, focusPt[2] * z, 0f, 1f, 0f)
        }

        override fun onDrawFrame(gl: GL10?) {
            ensure()
            camera()
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            val list = slots
            GLES20.glUseProgram(prog)
            list.forEachIndexed { i, s ->
                val m = meshes.getOrNull(i) ?: return@forEachIndexed
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, palTex[i])
                GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 16, 4, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, palette(s))
                val model = model(i, list.size, s.back)
                val mv = FloatArray(16); val mvp = FloatArray(16)
                Matrix.multiplyMM(mv, 0, view, 0, model, 0); Matrix.multiplyMM(mvp, 0, proj, 0, mv, 0)
                GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uMvp"), 1, false, mvp, 0)
                GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(prog, "uModel"), 1, false, model, 0)
                GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "uPal"), 0)
                fun attr(name: String, buf: FloatBuffer, n: Int) {
                    val loc = GLES20.glGetAttribLocation(prog, name); if (loc < 0) return
                    buf.position(0); GLES20.glEnableVertexAttribArray(loc); GLES20.glVertexAttribPointer(loc, n, GLES20.GL_FLOAT, false, 0, buf)
                }
                attr("aPos", m.pos, 3); attr("aNrm", m.nrm, 3); attr("aUv", m.uv, 2)
                m.idx.position(0)
                GLES20.glDrawElements(GLES20.GL_TRIANGLES, m.count, GLES20.GL_UNSIGNED_SHORT, m.idx)
            }
        }

        /** Tap a muscle: cast a ray from the screen point (0..1) into each body; the closest triangle's group. */
        fun pick(sx: Float, sy: Float): String? {
            var best = Float.MAX_VALUE; var found: String? = null
            val list = slots
            list.forEachIndexed { i, s ->
                val m = meshes.getOrNull(i) ?: return@forEachIndexed
                val mvp = FloatArray(16); val mv = FloatArray(16); val inv = FloatArray(16)
                Matrix.multiplyMM(mv, 0, view, 0, model(i, list.size, s.back), 0); Matrix.multiplyMM(mvp, 0, proj, 0, mv, 0)
                if (!Matrix.invertM(inv, 0, mvp, 0)) return@forEachIndexed
                val nx = sx * 2 - 1; val ny = 1 - sy * 2
                fun un(z: Float): FloatArray { val o = FloatArray(4); Matrix.multiplyMV(o, 0, inv, 0, floatArrayOf(nx, ny, z, 1f), 0); return floatArrayOf(o[0] / o[3], o[1] / o[3], o[2] / o[3]) }
                val o = un(-1f); val f = un(1f); val d = floatArrayOf(f[0] - o[0], f[1] - o[1], f[2] - o[2])
                val p = m.posA; val ix = m.idxA
                var k = 0
                while (k < ix.size) {
                    val ia = ix[k].toInt() and 0xFFFF
                    val a = ia * 3; val b = (ix[k + 1].toInt() and 0xFFFF) * 3; val c = (ix[k + 2].toInt() and 0xFFFF) * 3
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
                                    val id = m.region[ia].toInt()
                                    found = BodyMaps.slots.getOrNull(id)?.takeIf { id >= 3 }
                                }
                            }
                        }
                    }
                    k += 3
                }
            }
            return found
        }

        companion object {
            const val GAP = 0.95f
            val BACK_GROUPS = setOf("upperback", "back", "glutes", "legsback", "armsback", "calves")
            val DIM = BodyMaps.RGB(0.12, 0.13, 0.16)
            /** The order the groups fill in. */
            val ORDER = listOf("chest", "shoulders", "arms", "core", "legs", "calves", "armsback", "upperback", "back", "glutes", "legsback")
            const val VS = """
                uniform mat4 uMvp; uniform mat4 uModel;
                attribute vec3 aPos; attribute vec3 aNrm; attribute vec2 aUv;
                varying vec2 vUv; varying vec3 vN;
                void main() { vUv = aUv; vN = mat3(uModel) * aNrm; gl_Position = uMvp * vec4(aPos, 1.0); }"""
            // u = the muscle group's slot, v = row: skin, line on skin, clothing, line on clothing (this frame's palette).
            const val FS = """
                precision mediump float;
                uniform sampler2D uPal; varying vec2 vUv; varying vec3 vN;
                void main() {
                    vec3 base = texture2D(uPal, vUv).rgb;
                    vec3 n = normalize(vN);
                    float key = max(dot(n, normalize(vec3(0.45, 0.55, 0.75))), 0.0);
                    float fill = max(dot(n, normalize(vec3(-0.6, 0.3, 0.6))), 0.0);
                    float back = max(dot(n, normalize(vec3(-0.4, 0.4, -0.8))), 0.0);
                    float light = 0.50 + 0.42 * key + 0.14 * fill + 0.16 * back;
                    gl_FragColor = vec4(min(base * light, vec3(1.0)), 1.0);
                }"""

            fun program(vs: String, fs: String): Int {
                fun shader(type: Int, src: String) = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }
                return GLES20.glCreateProgram().also {
                    GLES20.glAttachShader(it, shader(GLES20.GL_VERTEX_SHADER, vs)); GLES20.glAttachShader(it, shader(GLES20.GL_FRAGMENT_SHADER, fs)); GLES20.glLinkProgram(it)
                }
            }
        }
    }
}
