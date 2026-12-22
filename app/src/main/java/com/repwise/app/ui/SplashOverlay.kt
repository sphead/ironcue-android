package com.repwise.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** The splash background: the same near-black as the app icon's shadow side. */
val SplashBlack = Color(0xFF0B0B0D)
private val SplashRose = Color(0xFFF0637A)

private val HITS = floatArrayOf(.42f, .92f, 1.42f)
private val SHAPES = floatArrayOf(.3f, .62f, 1f)
private const val WORD_IN = 2.05f
private const val OPEN = 2.6f
private const val END = 3.1f
private const val BIG = .60f
private const val SMALL = .42f

private class Spark(val u: Float, val v: Float, val life: Float, val w: Float)

/** The same handful of sparks for every hit. */
private val SPARKS = Dice(9).let { d -> List(56) { val a = -Math.PI.toFloat() * (.04f + .92f * d.next()); val s = .35f + d.next() * 1.25f; Spark(cos(a) * s, sin(a) * s, .25f + d.next() * .5f, 1 + d.next() * 1.6f) } }

/**
 * Splash (approved Dec 22): three hammer hits turn raw iron into the logo, the name appears, then the app opens through
 * the logo's hexagon. 3.1 s, same pictures and timing as iOS. Pictures are decoded on a background thread; a slow phone
 * shows the closest one it has instead of waiting. With animations off it's the finished logo and a short fade.
 */
@Composable
fun SplashOverlay(at: Float? = null, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val noMotion = remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var t by remember { mutableFloatStateOf(0f) }
    var fade by remember { mutableFloatStateOf(0f) }
    var ready by remember { mutableStateOf(false) }
    val pics = remember { ConcurrentHashMap<String, ImageBitmap>() }

    LaunchedEffect(Unit) {
        fun one(n: String) = runCatching { ctx.assets.open("iron/s_$n.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()?.let { pics[n] = it }
        if (noMotion) {
            withContext(Dispatchers.IO) { one("end") }
            t = OPEN - .01f; ready = true
            delay(700)
            for (i in 1..12) { fade = i / 12f; delay(30) }
            onDone(); return@LaunchedEffect
        }
        withContext(Dispatchers.IO) { one("l"); one("h") }
        val rest = launch(Dispatchers.IO) {
            for (i in 0..23) { if (!isActive) return@launch; one("m%02d".format(java.util.Locale.ROOT, i)) }
            one("end")
            for (i in 0..11) { if (!isActive) return@launch; one("c%02d".format(java.util.Locale.ROOT, i)) }
        }
        ready = true
        if (at != null) { rest.join(); t = at; ready = false; ready = true; return@LaunchedEffect }   // one still moment, for checking the look
        val start = withFrameNanos { it }
        var hit = 0
        while (t < END) {
            t = min((withFrameNanos { it } - start) / 1e9f, END)
            if (hit < 3 && t >= HITS[hit]) { hit++; view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY) }
        }
        rest.cancel()
        onDone()
    }

    /** This picture, or the closest earlier one. */
    fun pic(g: String, i: Int): ImageBitmap? { for (k in i downTo 0) pics[g + "%02d".format(java.util.Locale.ROOT, k)]?.let { return it }; return if (g == "m") pics["l"] else pics["m23"] }

    val measurer = rememberTextMeasurer()
    val k = .55f + .9f * SMALL
    val word = remember {
        measurer.measure(
            buildAnnotatedString { append("Iron"); withStyle(SpanStyle(color = SplashRose)) { append("cue") } },
            TextStyle(fontFamily = com.repwise.app.ui.theme.Jakarta, color = Color.White, fontSize = (32 * k).sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp),
        )
    }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val a = 1f - fade
        if (a <= 0f) return@Canvas
        val c = Offset(size.width / 2, size.height / 2 - 45.dp.toPx())
        val open = seg(t, OPEN, END)
        val hole = Path().apply { if (open > 0f) hex(c, hypot(size.width, size.height) * open.pow(2.2f)) }
        drawPath(Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(0f, 0f, size.width, size.height)); addPath(hole) }, SplashBlack, alpha = a)
        if (!ready) return@Canvas
        val short = min(size.width, size.height); val zoom = BIG / .88f
        clipPath(hole, ClipOp.Difference) { hammering(c, short, zoom, open, a, t, noMotion, ::pic) { pics[it] } }
        val rise = smooth(seg(t, WORD_IN, WORD_IN + .25f)); val wa = a * rise * (1f - seg(open, 0f, .3f))
        if (wa > 0f) drawText(word, topLeft = Offset(c.x - word.size.width / 2, c.y + short * SMALL * .5f + (24 * k + 10 * (1 - rise)).dp.toPx() - word.size.height / 2), alpha = wa)
    }
}

private fun smooth(v: Float) = v * v * (3 - 2 * v)

private fun DrawScope.hammering(c: Offset, short: Float, zoom: Float, open: Float, a: Float, t: Float, still: Boolean, group: (String, Int) -> ImageBitmap?, one: (String) -> ImageBitmap?) {
    val k = smooth(seg(t, 1.5f, 2f)); val side = short * (BIG - (BIG - SMALL) * k + 3 * open); val out = a * (1 - seg(open, .1f, .55f)); val d = density
    fun put(i: ImageBitmap?, x: Float, y: Float, s: Float, al: Float, sx: Float = 1f, sy: Float = 1f) {
        if (i == null || al <= .003f) return
        drawImage(i, dstOffset = IntOffset((x - s * sx / 2).toInt(), (y - s * sy / 2).toInt()), dstSize = IntSize((s * sx).toInt(), (s * sy).toInt()), alpha = al.coerceIn(0f, 1f), filterQuality = FilterQuality.Medium)
    }
    if (still) { put(one("end"), c.x, c.y, side, out); return }
    val last = HITS.lastOrNull { t >= it }; val cool = seg(t, 1.75f, 2.2f)
    val q0 = last?.let { t - it } ?: 9f; val shake = 7 * zoom * exp(-q0 * 16) * d
    translate(shake * sin(q0 * 95), shake * cos(q0 * 80)) {
        // Glow behind the hot iron.
        if (last != null) {
            val heat = smooth(seg(t, HITS[0], HITS[0] + .1f)) * (1 - cool * .85f) * (1 - open)
            if (heat > .01f) drawCircle(Brush.radialGradient(listOf(Color(0xFFE25224).copy(alpha = .42f * heat), Color.Transparent), c, side * .75f), side * .75f, c)
        }
        val squash = if (last == null) 0f else exp(-q0 * 13) * cos(q0 * 34) * .13f
        val y = c.y + side * .06f * (1 - k)
        var shape = 0f
        HITS.forEachIndexed { i, h -> if (t >= h) { val from = if (i == 0) 0f else SHAPES[i - 1]; shape = from + (SHAPES[i] - from) * (1 - (1 - seg(t, h, h + .3f)).pow(2.4f)) } }
        if (shape <= 0f) put(one("l"), c.x, y, side, smooth(seg(t, 0f, .22f)))
        else if (shape < .995f) {
            put(group("m", (shape * 23).toInt()), c.x, y + side * squash * .12f, side, 1f, 1 + squash * .7f, 1 - squash)
            if (t - HITS[0] < .12f) put(one("l"), c.x, y, side, 1 - (t - HITS[0]) / .12f, 1 + squash * .7f, 1 - squash)
        } else {
            if (cool < 1f) { val f = cool * 11; val n = f.toInt(); put(group("c", n), c.x, y, side, out); if (n < 11) put(group("c", n + 1), c.x, y, side, out * (f - n)) }
            if (cool > .6f) put(one("end"), c.x, c.y, side, out * seg(cool, .6f, 1f))
        }
        // Sparks and a small glow under the hammer; never a flash of the whole screen.
        for (h in HITS) {
            val q = t - h
            if (q < 0f || q >= .8f) continue
            val z = short * .95f * zoom; val p = Offset(c.x, c.y - side * .12f)
            for (s in SPARKS) if (q <= s.life) {
                val x = p.x + s.u * q * z; val yy = p.y + (s.v * q + 1.15f * q * q) * z; val v = 1 - q / s.life
                drawLine(Color(1f, .67f + .27f * v, .27f + .35f * v, v), Offset(x, yy), Offset(x - s.u * .035f * z, yy - (s.v + 2.3f * q) * .035f * z), s.w * d, StrokeCap.Round)
            }
            if (q < .16f) { val r = short * .3f * zoom; val v = 1 - q / .16f; drawCircle(Brush.radialGradient(0f to Color(0xFFFFE8BE).copy(alpha = .85f * v), .35f to Color(0xFFFFA050).copy(alpha = .35f * v), 1f to Color.Transparent, center = p, radius = r), r, p) }
        }
        // The hammer turns around the hand, just off the right edge.
        val end = HITS[2]; val hammer = one("h")
        if (t >= end + .42f || hammer == null) return@translate
        val hs = short * 1.02f * zoom; val arm = hs * 2.46f / 2.95f; val rise = 62f
        var angle: Float; var up = 0f
        val i = HITS.indexOfFirst { t < it }
        if (i == 0) {
            val n = HITS[0]
            angle = if (t > n - .17f) -rise * (1 - seg(t, n - .17f, n).pow(2.2f)) else -rise
            up = 1 - smooth(seg(t, 0f, n - .17f))
        } else if (i > 0) {
            val n = HITS[i]; val b = HITS[i - 1]; val mid = b + (n - b) * .55f
            angle = if (t < mid) -rise * .86f * smooth(seg(t, b + .03f, mid)) else -rise * .86f * (1 - seg(t, n - .17f, n).pow(2.2f))
        } else { val q = t - end; angle = -rise * smooth(seg(q, .04f, .36f)); up = smooth(seg(q, .12f, .42f)) }
        val o = Offset(c.x + arm * .93f + up * size.width * .55f, c.y - side * .13f - hs * .6f / 2.95f + 4 * zoom * d - up * short * .35f * zoom)
        withTransform({ translate(o.x, o.y); rotate(-90f - angle, Offset.Zero) }) {
            drawImage(hammer, dstOffset = IntOffset((-hs / 2).toInt(), (-hs * (.5f + 1.44f / 2.95f)).toInt()), dstSize = IntSize(hs.toInt(), hs.toInt()), alpha = 1 - up * .5f, filterQuality = FilterQuality.Medium)
        }
    }
}

private fun seg(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)

private fun Path.hex(c: Offset, r: Float) {
    moveTo(c.x, c.y - r)
    for (i in 1..5) { val t = i * Math.PI / 3; lineTo((c.x + r * sin(t)).toFloat(), (c.y - r * cos(t)).toFloat()) }
    close()
}
