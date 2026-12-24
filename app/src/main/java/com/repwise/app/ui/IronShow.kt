package com.repwise.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// The moving iron (approved Dec 23): real turning pictures, unpacked in the background just before they're needed.
// Nothing here is painted in 3D on the phone. It moves only while it's on screen. Same on iOS (IronShow.swift).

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
    private val last = HashMap<String, ImageBitmap>()

    fun play(a: IronAct) {
        val p = now.act
        if (a == p) return
        // The same barbell or the same iron carries on; only its numbers change.
        if ((a is IronAct.Bar && p is IronAct.Bar) || (a is IronAct.Yours && p is IronAct.Yours && a.piece == p.piece)) { now = Playing(a, now.t); return }
        was = if (still) null else now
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
        // Nothing starts before its first picture is here.
        if (now.t > 0 || ready(now.act)) now.t += d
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
        embers.forEach { it.x += it.u * f; it.y += it.v * f; it.v += (if (it.floats) -.01f else .28f) * f; it.life -= (if (it.floats) .014f else .032f) * f }
        embers.removeAll { it.life <= 0 }
    }

    private fun ready(a: IronAct) = when (a) {
        IronAct.Rock, IronAct.Cycle -> get("t", turnOf(96).first) != null
        is IronAct.Shape -> get("m" + a.piece.key, 0) != null
        is IronAct.Bar -> get("br", 0) != null
        is IronAct.Hot -> get("x" + a.piece.key, 0) != null
        is IronAct.Yours -> true
    }

    private fun name(set: String, i: Int) = set + "%02d".format(java.util.Locale.ROOT, i)
    private fun get(set: String, i: Int) = read(name(set, i))
    private fun read(n: String) = if (still) IronFrames.now(ctx, n) else IronFrames.get(ctx, n)
    private fun want(n: String) { if (!still) IronFrames.want(ctx, n) }
    private fun turnOf(n: Int): Pair<Int, Float> { val p = angle / 360 * n; val i = floor(p).toInt(); return i % n to p - i }

    fun draw(s: DrawScope, px: Float): Unit = with(s) {
        if (this@IronStage.size <= 0f) return@with
        val h = if (still) 0f else exp(-hit * 1.4f)
        val kick = if (still) 0f else exp(-hit * 9)
        val side = this@IronStage.size * (1 - .05f * kick)
        val at = Offset(this.size.width / 2 / px, this.size.height / 2 / px + 4 * kick)
        if (h > .02f) halo(h * .42f, at, side, px)
        val al = if (was != null) cl(now.t / .35f) else 1f
        was?.let { scene(it, 1 - al, side, at, h, px) }
        scene(now, al, side, at, h, px)
        embers.forEach { e ->
            val c = Color(1f, (120 + e.life * 110) / 255f, 60 / 255f, cl(e.life))
            val p = Offset((at.x + e.x) * px, (at.y + e.y) * px)
            drawLine(c, p, Offset(p.x - e.u * 2 * px, p.y - e.v * 2 * px), 2 * px, StrokeCap.Round)
        }
    }

    private fun DrawScope.one(b: ImageBitmap?, al: Float, side: Float, at: Offset, px: Float) {
        if (b == null || al <= .01f) return
        val w = (side * px).roundToInt()
        drawImage(b, IntOffset.Zero, IntSize(b.width, b.height), IntOffset((at.x * px - w / 2f).roundToInt(), (at.y * px - w / 2f).roundToInt()), IntSize(w, w), cl(al), filterQuality = FilterQuality.Medium)
    }

    private fun DrawScope.halo(o: Float, at: Offset, side: Float, px: Float) {
        val c = Offset(at.x * px, at.y * px); val r = side * .62f * px
        // Before the first step the iron has no size yet, and a glow of no size isn't allowed.
        if (o < .01f || r < 1f) return
        drawCircle(Brush.radialGradient(listOf(Color(0xFFE2452C).copy(alpha = cl(o)), Color(0x00E2452C)), c, r), r, c)
    }

    /** Two neighbouring pictures over each other, so the steps between them don't show. */
    private fun DrawScope.pair(set: String, i: Int, next: Int, part: Float, al: Float, side: Float, at: Offset, px: Float) {
        val a = get(set, i) ?: last[set]
        if (a != null) { if (last.size > 5) last.clear(); last[set] = a }
        one(a, al, side, at, px)
        if (part > .03f) one(get(set, next), al * part, side, at, px)
    }

    private fun DrawScope.turn(set: String, n: Int, al: Float, side: Float, at: Offset, px: Float) {
        val (i, part) = turnOf(n)
        val back = speed < 0
        want(name(set, (i + (if (back) n - 1 else 2)) % n))
        pair(set, i, (i + 1) % n, part, al, side, at, px)
    }

    private fun DrawScope.morph(p: IronPiece, u: Float, al: Float, side: Float, at: Offset, px: Float) {
        val f = cl(u) * 23; val i = f.toInt()
        halo(sin(PI.toFloat() * cl(u)) * .4f * al, at, side, px)
        for (k in 2..4) want(name("m" + p.key, min(23, i + k)))
        pair("m" + p.key, i, min(23, i + 1), f - i, al, side, at, px)
    }

    /** The finished piece rocks from side to side. Pictures that look the same are stored once. */
    private fun swayOf(i: Int): Int { val n = i % 24; return if (n in 7..11) 12 - n else if (n > 18) 36 - n else n }
    private fun DrawScope.sway(set: String, t: Float, al: Float, side: Float, at: Offset, px: Float) {
        val f = (t * 5.2f) % 24; val i = f.toInt()
        want(name(set, swayOf(i + 2)))
        pair(set, swayOf(i), swayOf(i + 1), f - i, al, side, at, px)
    }

    private fun DrawScope.scene(p: Playing, al: Float, side: Float, at: Offset, h: Float, px: Float) {
        val t = p.t
        when (val a = p.act) {
            IronAct.Rock -> { turn("t", 96, al, side, at, px); if (h > .02f) turn("h", 48, h * .95f * al, side, at, px) }
            IronAct.Cycle -> {
                val c = t - 1.6f
                if (still || c < 0) { turn("t", 96, al, side, at, px); if (c > -.6f) for (k in 0..2) want(name("mkb", k)) }
                else {
                    val n = floor(c / 3.9f).toInt(); val u = c - n * 3.9f; val k = cycle[n % 3]
                    when {
                        u < 1.2f -> morph(k, sm(u / 1.2f), al, side, at, px)
                        u < 2.8f -> sway("s" + k.key, u - 1.2f, al, side, at, px)
                        u < 3.4f -> { val v = 1 - sm((u - 2.8f) / .6f); val i = (v * 23).toInt(); for (b in 1..3) want(name("m" + k.key, maxOf(0, i - b))); morph(k, v, al, side, at, px) }
                        else -> { one(get("m" + k.key, 0) ?: last["m" + k.key], al, side, at, px); for (b in 0..2) want(name("m" + cycle[(n + 1) % 3].key, b)) }
                    }
                }
            }
            is IronAct.Shape -> if (t <= 0) turn("t", 96, al, side, at, px) else if (t < 1) morph(a.piece, sm(t), al, side, at, px) else sway("s" + a.piece.key, if (still) 0f else t - 1, al, side, at, px)
            is IronAct.Bar -> { val i = (plates * 6).roundToInt().coerceIn(0, 36); want(name("br", min(36, i + 2))); pair("br", i, i, 0f, al, min(size2(px), side * 1.9f), at, px) }
            is IronAct.Hot -> {
                val g = if (still) 1f else sm(cl((t - 1.1f) / .9f)); val breath = .5f - .5f * cos((t - 1.1f) * 1.7f); val q = if (still) 0f else t; val k = a.piece.key
                if (g < 1) halo(.28f * (1 - g) * al, at, side * 1.08f, px)
                val i = swayOf((q * 5.2f).roundToInt() % 24)
                val glow = get("b$k", i) ?: last["b$k"]; if (glow != null) last["b$k"] = glow
                one(glow, al * g * (if (still) .9f else .78f + .22f * breath), side * 1.6f, at, px)
                // The finished handle has no cold pictures of its own: it's only ever shown finished.
                if (g < 1 && a.piece != IronPiece.HANDLE) sway("s$k", q, al, side, at, px)
                sway("x$k", q, if (a.piece == IronPiece.HANDLE) al else al * g, side, at, px)
            }
            is IronAct.Yours -> {
                val k = a.piece.key
                if (a.stage >= Forge.STAGES) {
                    one(get("b$k", swayOf((t * 5.2f).roundToInt() % 24)) ?: last["b$k"], al * .85f, side * 1.6f, at, px)
                    sway("x$k", if (still) 0f else t, al, side, at, px)
                } else {
                    one(get("r", k), al * (if (still) .72f else .62f + .2f * sin(t * 1.6f)), side * 1.08f, at, px)
                    val s = side * (.64f + .2f * a.stage / Forge.STAGES); val c = Offset(at.x, at.y + side * .05f)
                    val old = from
                    val fade = if (old != null && !still) cl((t - .5f) / .9f) else 1f
                    if (old != null && fade < 1) iron(k, old, al * (1 - fade), s, c, px)
                    iron(k, Forge.turning(a.stage), al * fade, s, c, px)
                    if (fade >= 1) from = null
                }
            }
        }
    }
    private fun get(set: String, key: String) = read(set + key)
    private fun DrawScope.iron(k: String, shape: Int, al: Float, s: Float, at: Offset, px: Float) =
        if (shape == 0) turn("t", 96, al, s, at, px) else turn(name("v$k", shape), 48, al, s, at, px)
    private fun DrawScope.size2(px: Float) = this.size.width / px
}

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
    LaunchedEffect(s, act) { s.play(act); if (still) { s.step(0f, target); tick.intValue++ } }
    LaunchedEffect(s, strikes) { if (strikes > 0) s.strike() }
    LaunchedEffect(s) {
        if (still) { s.step(0f, target); tick.intValue++; return@LaunchedEffect }
        var before = 0L; var drawn = 0L; var frames = 0; var late = 0
        while (true) {
            // The slow turn needs 30 pictures a second, so the phone rests in between.
            if (!s.quick) kotlinx.coroutines.delay(18)
            withFrameNanos { n ->
            // Under the splash nobody would see it move, so it starts when the splash has gone.
            if (splashUp) { before = 0; drawn = n; return@withFrameNanos }
            if (before > 0 && frames in 0..400) { frames++; if (n - before > 66_000_000) late++; if (frames > 45 && late > frames / 4) IronStage.slow = true }
            before = n
            val d = (n - drawn) / 1e9f
            if (drawn == 0L || s.quick || d > .030f) { s.step(if (drawn == 0L) 0f else min(.05f, d), target); drawn = n; tick.intValue++ }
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
    Canvas(modifier.then(drag).clearAndSetSemantics { contentDescription = label }) {
        tick.intValue
        s.draw(this, density)
    }
}
