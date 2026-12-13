package com.repwise.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Midnight, the splash background (approved Dec 13). */
val SplashMidnight = Color(0xFF0B1220)

/**
 * Splash: the logo turns in and "Ir" / "ncue" glide in around it (the logo is the O); then the letters drift
 * away, the logo moves to the centre and the app opens out of the logo's hex. 2.5 s. Same as iOS.
 * With animations turned off in the system settings, it's a short fade.
 */
@Composable
fun SplashOverlay(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val noMotion = remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val logoIn = remember { Animatable(0f) }
    val lettersIn = remember { Animatable(0f) }
    val lettersOut = remember { Animatable(0f) }
    val centred = remember { Animatable(0f) }
    val open = remember { Animatable(0f) }
    val logoGone = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    val out = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val io = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
    LaunchedEffect(Unit) {
        if (noMotion) {
            logoIn.snapTo(1f); lettersIn.snapTo(1f)
            delay(700); fade.animateTo(1f, tween(400)); onDone(); return@LaunchedEffect
        }
        coroutineScope {
            launch { logoIn.animateTo(1f, tween(540, easing = out)) }
            launch { delay(250); lettersIn.animateTo(1f, tween(540, easing = out)) }
            launch { delay(1080); lettersOut.animateTo(1f, tween(420, easing = io)) }
            launch { delay(1080); centred.animateTo(1f, tween(540, easing = io)) }
            launch { delay(1580); open.animateTo(1f, tween(870, easing = io)) }
            launch { delay(1620); logoGone.animateTo(1f, tween(320)) }
        }
        onDone()
    }
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
    val ir = remember { measurer.measure("Ir", style) }
    val ncue = remember { measurer.measure("ncue", style) }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val a = 1f - fade.value
        if (a <= 0f) return@Canvas
        val c = Offset(size.width / 2, size.height / 2)
        val logo = 32.sp.toPx()
        val gap = 1.sp.toPx()
        // Word centred: "Ir" + logo + "ncue"; the logo then slides to the centre.
        val total = ir.size.width + gap + logo + gap + ncue.size.width
        val left = c.x - total / 2
        val logoCx0 = left + ir.size.width + gap + logo / 2
        val logoCx = logoCx0 + (c.x - logoCx0) * centred.value
        // Background with a hex hole growing out of the logo.
        val r = logo / 2 * 1.15f + (hypot(size.width, size.height) - logo / 2 * 1.15f) * open.value
        val bg = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
            if (open.value > 0f) hex(Offset(c.x, c.y), r)
        }
        drawPath(bg, SplashMidnight, alpha = a)
        // Letters
        val lv = lettersIn.value * (1f - lettersOut.value)
        if (lv > 0f) {
            val dxIn = 28.sp.toPx() * (1 - lettersIn.value) + 14.sp.toPx() * lettersOut.value
            drawText(ir, topLeft = Offset(left - dxIn, c.y - ir.size.height / 2), alpha = lv * a)
            drawText(ncue, topLeft = Offset(left + ir.size.width + gap + logo + gap + dxIn, c.y - ncue.size.height / 2), alpha = lv * a)
        }
        // Logo
        val la = logoIn.value * (1f - logoGone.value) * a
        if (la > 0f) {
            val s = (0.6f + 0.4f * logoIn.value) * (1f + 0.15f * centred.value)
            translate(logoCx, c.y + 3.sp.toPx()) {
                rotate(-45f * (1 - logoIn.value), Offset.Zero) { scale(s, Offset.Zero) { drawMark(logo, la) } }
            }
        }
    }
}

private fun Path.hex(c: Offset, r: Float) {
    moveTo(c.x, c.y - r)
    for (i in 1..5) { val t = i * Math.PI / 3; lineTo((c.x + r * sin(t)).toFloat(), (c.y - r * cos(t)).toFloat()) }
    close()
}

/** The Ironcue mark (white hex, pale and deep arrows), centred on the origin, [size] wide. */
private fun DrawScope.drawMark(size: Float, alpha: Float) {
    val k = size / 64f   // the mark spans 64 units of the 108-unit icon grid
    val hex = Path().apply { hex(Offset.Zero, 29f * k) }
    drawPath(hex, Color.White, alpha = alpha)
    drawPath(hex, Color.White, alpha = alpha, style = Stroke(6f * k, join = StrokeJoin.Round))
    fun chevron(y: Float, color: Color) = drawPath(Path().apply {
        moveTo(-12f * k, y + 6f * k); lineTo(0f, y - 6f * k); lineTo(12f * k, y + 6f * k)
    }, color, alpha = alpha, style = Stroke(8f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    chevron(-11f * k, Color(0xFF9DBBFA))
    chevron(3f * k, Color(0xFF1D4ED8))
}
