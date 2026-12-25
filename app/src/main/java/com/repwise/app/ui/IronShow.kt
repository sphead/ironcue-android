package com.repwise.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.repwise.app.engine.Forge
import com.repwise.app.engine.IronPiece
import com.repwise.app.engine.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// The moving iron (3D approved Dec 24): this file decides what it does, IronGL.kt paints it. Only the barbell with its
// plates is still made of pictures. It moves only while it's on screen. Same on iOS (IronShow.swift).

/** What the iron is doing. */
sealed interface IronAct {
    /** Raw iron, turning. */
    data object Rock : IronAct
    /** Raw iron that becomes a kettlebell, a dumbbell and a plate, one after another. */
    data object Cycle : IronAct
    /** Raw iron that becomes this piece and stays. */
    data class Shape(val piece: IronPiece) : IronAct
    /** A barbell with this many plates on each side. */
    data class Bar(val plates: Int) : IronAct
    /** The finished piece: one last hit, then the metal glows red hot. */
    data class Hot(val piece: IronPiece) : IronAct
    /** Home: your iron as far as it is, inside the outline of what it will be. */
    data class Yours(val piece: IronPiece, val stage: Int) : IronAct
}

/** Keeps a handful of pictures unpacked, never a whole set. */
private object IronFrames {
    private val cache = LruCache<String, ImageBitmap>(18)
    private val wanted = ArrayDeque<String>()
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "iron").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }

    fun get(ctx: Context, name: String): ImageBitmap? = cache.get(name) ?: run { want(ctx.applicationContext, name); null }

    private fun load(ctx: Context, n: String) = runCatching { ctx.assets.open("iron/turn/$n.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()

    /** Read at once, for a still picture: there's nothing to wait for and it must never be missing. */
    fun now(ctx: Context, name: String): ImageBitmap? = cache.get(name) ?: load(ctx, name)?.also { cache.put(name, it) }

    fun want(ctx: Context, name: String) {
        if (cache.get(name) != null) return
        synchronized(wanted) {
            if (name in wanted) return
            wanted.addLast(name)
            while (wanted.size > 8) wanted.removeFirst()
        }
        worker.execute {
            val n = synchronized(wanted) { wanted.lastOrNull() } ?: return@execute
            val b = load(ctx, n)
            b?.prepareToDraw()
            if (b != null) cache.put(n, b)
            synchronized(wanted) { wanted.remove(n) }
        }
    }
}

private class Ember(var x: Float, var y: Float, var u: Float, var v: Float, val floats: Boolean) { var life = 1f }
private fun cl(n: Float) = n.coerceIn(0f, 1f)
private fun sm(n: Float) = n * n * (3 - 2 * n)

private class Playing(val act: IronAct, var t: Float = 0f) { var struck = false }

private class IronStage(val ctx: Context, var still: Boolean, first: IronAct) {
    companion object {
        /** The turn goes on from one page to the next. */
        var angle = 0f
        var lastSize = 0f
        /** This phone drops pictures: keep the iron still until the app starts again. */
        var slow by mutableStateOf(false)
        val cycle = listOf(IronPiece.KETTLEBELL, IronPiece.DUMBBELL, IronPiece.PLATE)
    }

    var now = Playing(first, if (still) 99f else 0f)
    var was: Playing? = null
    var hit = 9f
    var speed = 28f
    var dragging = false
    var plates = 0f
    var size = 0f
    var from: Int? = null
    val embers = ArrayList<Ember>()
    private var lastBar: ImageBitmap? = null
    /** How far your iron looks, easing to where it is. */
    private var shown = -1f
    /** Where the turn was when the finished piece came, so it doesn't jump to its pose. */
    private var turnedTo = 0f

    fun play(a: IronAct) {
        val p = now.act
        if (a == p) return
        // The same barbell or the same iron carries on; only its numbers change.
        if ((a is IronAct.Bar && p is IronAct.Bar) || (a is IronAct.Yours && p is IronAct.Yours && a.piece == p.piece)) { now = Playing(a, now.t); return }
        // The same metal goes on being worked: raw iron into a piece, a piece into the fire. Anything else fades over.
        val goesOn = (p is IronAct.Rock && a !is IronAct.Bar && a !is IronAct.Hot && a !is IronAct.Yours) || (p is IronAct.Shape && a is IronAct.Hot && p.piece == a.piece)
        was = if (still || goesOn) null else now
        turnedTo = angle
        if (a is IronAct.Yours) shown = -1f
        now = Playing(a, if (still) 99f else 0f)
    }

    fun strike() {
        hit = 0f
        if (still) return
        repeat(34) {
            val g = -PI.toFloat() * Random.nextFloat(); val s = 2.5f + Random.nextFloat() * 7
            embers += Ember((Random.nextFloat() - .5f) * 20, -size * .2f, cos(g) * s, sin(g) * s, false)
        }
    }

    /** True while something quick happens, which needs every frame. The slow turn is fine at 30 a second. */
    val quick get() = dragging || abs(speed) > 60 || embers.isNotEmpty() || hit < 1.2f || was != null || (now.act is IronAct.Shape && now.t < 1.1f)

    fun step(d: Float, target: Float) {
        val f = min(3f, d * 60)
        if (size == 0f) size = if (lastSize > 0 && !still) lastSize else target
        size += (target - size) * (if (still) 1f else min(1f, d * 6)); lastSize = size
        if (!dragging) { speed += (28 - speed) * min(1f, d * 1.3f); angle += speed * d }
        angle = ((angle % 360) + 360) % 360
        now.t += d
        was?.let { it.t += d; if (now.t >= .35f) was = null }
        hit += d
        (now.act as? IronAct.Bar)?.let { b ->
            val n = b.plates.coerceIn(0, 6).toFloat()
            plates = if (still) n else plates + (n - plates).coerceIn(-d * 4.2f, d * 4.2f)
        }
        if (now.act is IronAct.Hot && !still) {
            if (now.t > 1.05f && !now.struck) { now.struck = true; strike() }
            if (now.t > 2f && Random.nextFloat() < .09f * f) embers += Ember((Random.nextFloat() - .5f) * size * .7f, (Random.nextFloat() - .6f) * size * .4f, (Random.nextFloat() - .5f) * .4f, -.9f - Random.nextFloat(), true)
        }
        (now.act as? IronAct.Yours)?.let { y ->
            val want = y.stage.coerceIn(0, 12).toFloat()
            if (shown < 0) shown = if (still) want else (from ?: y.stage).toFloat().coerceIn(0f, 12f)
            shown = if (still) want else if (now.t < .5f) shown else shown + (want - shown) * min(1f, d * 3)
        }
        embers.forEach { it.x += it.u * f; it.y += it.v * f; it.v += (if (it.floats) -.01f else .28f) * f; it.life -= (if (it.floats) .014f else .032f) * f }
        embers.removeAll { it.life <= 0 }
    }

    private fun name(i: Int) = "br%02d".format(java.util.Locale.ROOT, i)

    /** The 3D of this frame, around the middle [at] (dp). */
    fun scene3D(at: Offset): List<IronDraw> {
        if (size <= 0f) return emptyList()
        val out = ArrayList<IronDraw>(6)
        val kick = if (still) 0f else exp(-hit * 9); val side = size * (1 - .05f * kick)
        val c = Offset(at.x, at.y + 4 * kick)
        val al = if (was != null) cl(now.t / .35f) else 1f
        was?.let { solids(out, it, 1 - al, side, c) }
        solids(out, now, al, side, c)
        return out
    }

    private fun solids(out: MutableList<IronDraw>, p: Playing, al: Float, side: Float, at: Offset) {
        val t = p.t; val a = angle * PI.toFloat() / 180
        val h = if (still) 0f else exp(-hit * 1.4f) * .7f
        fun piece(k: String, shape: Float, ang: Float, heat: Float, glow: Float, s: Float = side, y: Float = at.y) {
            if (glow > .02f) out += IronDraw.Glow(k, shape, ang, glow * al, at.x, y, s)
            out += IronDraw.Solid(k, shape, ang, heat, al, at.x, y, s)
        }
        /** Being shaped: it heats up half way and cools again. */
        fun worked(k: String, u: Float) {
            val x = cl(u); val e = maxOf(.85f * max(0f, sin(PI.toFloat() * x)).pow(1.2f), h)
            piece(k, x * 12, a, 1 + e, e * .75f)
        }
        when (val act = p.act) {
            IronAct.Rock -> piece("kb", 0f, a, 1 + h, h)
            IronAct.Cycle -> {
                val c = t - 1.6f; val n = floor(max(0f, c) / 3.9f).toInt(); val u = c - n * 3.9f
                worked(cycle[n % 3].key, if (still || c < 0) 0f else if (u < 1.2f) sm(u / 1.2f) else if (u < 2.8f) 1f else if (u < 3.4f) 1 - sm((u - 2.8f) / .6f) else 0f)
            }
            is IronAct.Shape -> worked(act.piece.key, if (still || t >= 1) 1f else sm(t))
            is IronAct.Bar -> {}
            is IronAct.Hot -> {
                val k = act.piece.key; val g = if (still) 1f else sm(cl((t - 1.1f) / .9f)); val breath = .5f - .5f * cos((t - 1.1f) * 1.7f)
                val pose = ironPose(k); val full = 2 * PI.toFloat()
                // The shortest way round from where it was.
                var far = (turnedTo * PI.toFloat() / 180 - pose) % full; if (far > PI) far -= full; if (far < -PI) far += full
                val ang = if (still) pose else pose + far * (1 - sm(cl(t / .9f))) + .55f * sin(t * 1.36f) * sm(cl(t / .9f))
                piece(k, 12f, ang, 1 + max(.72f * g, h * (1 - g)), if (still) .85f else max(g * (.74f + .22f * breath), h * .8f * (1 - g)))
            }
            is IronAct.Yours -> {
                val k = act.piece.key; val s = max(0f, shown)
                if (act.stage >= Forge.STAGES && s > 11.9f) piece(k, 12f, a, 1.72f, .8f, side * .98f)
                else {
                    out += IronDraw.Outline(k, al * (if (still) .72f else .72f + .18f * sin(t * 1.6f)), at.x, at.y, side * 1.08f)
                    piece(k, s, a, 1 + h, h, side * 1.05f * (.66f + .24f * s / 12), at.y + side * .03f)
                }
            }
        }
    }

    /** Sparks, and the barbell. */
    fun draw(s: DrawScope, px: Float): Unit = with(s) {
        if (this@IronStage.size <= 0f) return@with
        val at = Offset(this.size.width / 2 / px, this.size.height / 2 / px)
        val al = if (was != null) cl(now.t / .35f) else 1f
        if (was?.act is IronAct.Bar) bar(1 - al, at, px)
        if (now.act is IronAct.Bar) bar(al, at, px)
        embers.forEach { e ->
            val c = Color(1f, (120 + e.life * 110) / 255f, 60 / 255f, cl(e.life))
            val p = Offset((at.x + e.x) * px, (at.y + e.y) * px)
            drawLine(c, p, Offset(p.x - e.u * 2 * px, p.y - e.v * 2 * px), 2 * px, StrokeCap.Round)
        }
    }

    private fun DrawScope.bar(al: Float, at: Offset, px: Float) {
        val i = (plates * 6).roundToInt().coerceIn(0, 36)
        if (!still) IronFrames.want(ctx, name(min(36, i + 2)))
        val b = (if (still) IronFrames.now(ctx, name(i)) else IronFrames.get(ctx, name(i))) ?: lastBar ?: return
        lastBar = b
        if (al <= .01f) return
        val w = (min(size.width / px, this@IronStage.size * 1.9f) * px).roundToInt()
        drawImage(b, IntOffset.Zero, IntSize(b.width, b.height), IntOffset((at.x * px - w / 2f).roundToInt(), (at.y * px - w / 2f).roundToInt()), IntSize(w, w), cl(al), filterQuality = FilterQuality.Medium)
    }
}

/** How far the glow may reach past the iron's own space, above and below. */
private const val ROOM = 56

/** The moving iron. `iron` is its size; `strikes` hits it with the hammer each time it goes up. */
@Composable
fun IronShow(act: IronAct, iron: Dp, modifier: Modifier = Modifier, strikes: Int = 0, spin: Boolean = false, from: Int? = null) {
    val ctx = LocalContext.current
    val saving = ironStill()
    val weak = remember { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice == true }
    val still = saving || weak || IronStage.slow
    val s = remember(still) { IronStage(ctx.applicationContext, still, act).also { it.from = from } }
    val tick = remember { mutableIntStateOf(0) }
    val splashUp by rememberUpdatedState(LocalSplashUp.current)
    val target by rememberUpdatedState(iron.value)
    var view by remember { mutableStateOf<IronGLView?>(null) }
    var room by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    fun paint() { view?.show(s.scene3D(Offset(room.width / 2, room.height / 2 + ROOM))) }
    LaunchedEffect(view, room) { if (room.width > 0) paint() }
    LaunchedEffect(s, act) { s.play(act); if (still) { s.step(0f, target); tick.intValue++; paint() } }
    // The next pieces are read ahead of time, so the change from one to the next never waits.
    LaunchedEffect(act is IronAct.Cycle, still) {
        if (act is IronAct.Cycle && !still) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { IronGLView.preload(ctx, *IronStage.cycle.map { it.key }.toTypedArray()) }
    }
    LaunchedEffect(s, strikes) { if (strikes > 0) s.strike() }
    LaunchedEffect(s) {
        if (still) { s.step(0f, target); tick.intValue++; paint(); return@LaunchedEffect }
        var before = 0L; var drawn = 0L; var frames = 0; var late = 0
        while (true) {
            // The slow turn needs 30 pictures a second, so the phone rests in between.
            if (!s.quick) kotlinx.coroutines.delay(18)
            withFrameNanos { n ->
            // Under the splash nobody would see it move, so it starts when the splash has gone.
            if (splashUp) { before = 0; drawn = n; return@withFrameNanos }
            if (before > 0 && frames in 0..400) {
                frames++; if (n - before > 66_000_000) late++
                if (frames > 45 && late > frames / 4) IronStage.slow = true
                // The painting has its own thread: fewer than half of the pictures ready means this phone can't keep up.
                val v = view; if (v != null && v.asked in 60..200 && v.painted in 1 until v.asked / 2) IronStage.slow = true
            }
            before = n
            val d = (n - drawn) / 1e9f
            if (drawn == 0L || s.quick || d > .030f) { s.step(if (drawn == 0L) 0f else min(.05f, d), target); drawn = n; tick.intValue++; paint() }
            }
        }
    }
    val label = when (act) {
        IronAct.Rock, IronAct.Cycle -> tr("Raw iron, not shaped yet")
        is IronAct.Shape, is IronAct.Hot -> tr("Your finished piece")
        is IronAct.Bar -> tr("Training days per week: {0}", act.plates)
        is IronAct.Yours -> if (act.stage >= Forge.STAGES) tr("Your finished piece") else if (act.stage == 0) tr("Raw iron, not shaped yet") else tr("Your iron, {0}% shaped", act.stage * 100 / Forge.STAGES)
    }
    val drag = if (!spin || still) Modifier else Modifier.pointerInput(s) {
        detectHorizontalDragGestures(
            onDragStart = { s.dragging = true; s.speed = 0f },
            onDragEnd = { s.dragging = false; s.speed = s.speed.coerceIn(-900f, 900f) }, onDragCancel = { s.dragging = false },
        ) { ch, dx -> ch.consume(); val g = dx / density * .9f; IronStage.angle -= g; s.speed = s.speed * .6f - g * 24 }
    }
    // Behind its neighbours: the glow reaches a little past its own space and must not cover a button there.
    BoxWithConstraints(Modifier.zIndex(-1f).then(modifier).then(drag).clearAndSetSemantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        val w = maxWidth; val h = if (constraints.hasBoundedHeight) maxHeight else iron
        room = androidx.compose.ui.geometry.Size(w.value, h.value)
        AndroidView(
            factory = { c -> IronGLView(c).also { view = it } }, onRelease = { it.shutdown(); if (view === it) view = null },
            modifier = Modifier.requiredSize(w, h + (ROOM * 2).dp),
        )
        Canvas(Modifier.size(w, h)) {
            tick.intValue
            s.draw(this, density)
        }
    }
}
