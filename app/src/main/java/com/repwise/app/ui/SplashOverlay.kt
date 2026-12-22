package com.repwise.app.ui

import android.graphics.Bitmap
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** The splash background: the same near-black as the app icon's shadow side. */
val SplashBlack = Color(0xFF0B0B0D)
private val SplashRose = Color(0xFFF0637A)

private const val FPS = 30f
private const val FRAMES = 55          // assets/splash/00.webp … 54.webp: 1.8 s of the 3D barbell
private const val WORD_IN = 1.7f
private const val WORD_OUT = 2.3f
private const val OPEN = 2.35f
private const val END = 2.85f
private const val LOGO = 0.5f          // the finished logo is this much smaller than the barbell picture

/**
 * Splash (approved Dec 21): the plates slide onto the barbell, it turns to face you and melts into the logo, the name
 * appears, then the app opens through the logo's hexagon. 2.85 s, same frames and timing as iOS.
 * The barbell is pre-rendered; frames are decoded a few at a time, and a slow phone skips frames instead of lagging.
 * With animations turned off in the system settings, it's the finished logo and a short fade.
 */
@Composable
fun SplashOverlay(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val noMotion = remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var t by remember { mutableFloatStateOf(0f) }
    var fade by remember { mutableFloatStateOf(0f) }
    var frame by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(Unit) {
        fun load(i: Int): ImageBitmap? = runCatching {
            ctx.assets.open("splash/%02d.webp".format(java.util.Locale.ROOT, i)).use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 })
            }?.asImageBitmap()
        }.getOrNull()

        if (noMotion) {
            frame = kotlinx.coroutines.withContext(Dispatchers.IO) { load(FRAMES - 1) }
            t = 2.1f
            delay(700)
            for (i in 1..12) { fade = i / 12f; delay(30) }
            onDone(); return@LaunchedEffect
        }
        coroutineScope {
            val wanted = AtomicInteger(0)
            val ready = Channel<Pair<Int, ImageBitmap>>(3)
            val decoder = launch(Dispatchers.IO) {
                var i = 0
                while (isActive && i < FRAMES) {
                    load(i)?.let { ready.send(i to it) }
                    // Behind the clock: jump ahead (but always show the finished logo).
                    i = maxOf(i + 1, min(wanted.get(), FRAMES - 1))
                }
                ready.close()
            }
            // The clock starts when the first picture is ready.
            var next = ready.receiveCatching().getOrNull()
            val start = withFrameNanos { it }
            while (t < END) {
                val now = withFrameNanos { it }
                t = min((now - start) / 1e9f, END)
                val want = min((t * FPS).toInt(), FRAMES - 1)
                wanted.set(want)
                while (true) {
                    val n = next ?: break
                    if (n.first > want) break
                    frame = n.second
                    next = ready.tryReceive().getOrNull()
                }
                if (next == null) next = ready.tryReceive().getOrNull()
            }
            decoder.cancel()
        }
        onDone()
    }

    val measurer = rememberTextMeasurer()
    val word = remember {
        measurer.measure(
            buildAnnotatedString { append("Iron"); withStyle(SpanStyle(color = SplashRose)) { append("cue") } },
            TextStyle(fontFamily = com.repwise.app.ui.theme.Jakarta, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.9).sp),
        )
    }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val a = 1f - fade
        if (a <= 0f) return@Canvas
        val c = Offset(size.width / 2, size.height / 2 - 45.dp.toPx())
        val open = seg(t, OPEN, END)
        val hole = Path().apply { if (open > 0f) hex(c, hypot(size.width, size.height) * open.pow(2.2f)) }
        val bg = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addPath(hole)
        }
        drawPath(bg, SplashBlack, alpha = a)
        // The barbell, then the logo (which grows and clears as the app opens through it).
        val fa = a * (1f - seg(open, .1f, .55f))
        // Full size while the bar is seen from the side (it runs off both edges); half size once it faces you.
        val shrink = seg(t, 1f, 1.6f).let { it * it * (3 - 2 * it) }
        val side = min(size.width, size.height) * (1f - LOGO * shrink + 3f * open)
        frame?.takeIf { fa > 0f }?.let { img ->
            clipPath(hole, ClipOp.Difference) {
                drawImage(
                    img, dstOffset = IntOffset((c.x - side / 2).toInt(), (c.y - side / 2).toInt()), dstSize = IntSize(side.toInt(), side.toInt()),
                    alpha = fa, filterQuality = FilterQuality.Medium,
                )
            }
        }
        val rise = 1f - (1f - seg(t, WORD_IN, WORD_IN + .35f)).pow(3)
        val wa = a * rise * (1f - seg(t, WORD_OUT, WORD_OUT + .15f))
        if (wa > 0f) drawText(word, topLeft = Offset(c.x - word.size.width / 2, c.y + min(size.width, size.height) * .24f + 14.dp.toPx() * (1f - rise)), alpha = wa)
    }
}

private fun seg(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)

private fun Path.hex(c: Offset, r: Float) {
    moveTo(c.x, c.y - r)
    for (i in 1..5) { val t = i * Math.PI / 3; lineTo((c.x + r * sin(t)).toFloat(), (c.y - r * cos(t)).toFloat()) }
    close()
}
