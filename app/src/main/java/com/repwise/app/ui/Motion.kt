package com.repwise.app.ui

import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.repwise.app.ui.theme.Brand
import kotlin.random.Random

// The approved motion ideas (Dec 13). Everything here stays still when animations are off in the system settings.

/** True when the phone's animations are turned off (Settings → Accessibility / Developer options). */
@Composable
fun motionOff(): Boolean {
    val ctx = LocalContext.current
    return remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** Buttons and tiles: a slight squish while pressed. */
@Composable
fun Modifier.squish(interaction: InteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val off = motionOff()
    val s by animateFloatAsState(if (pressed && !off) 0.96f else 1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "squish")
    return this.graphicsLayer { scaleX = s; scaleY = s }
}

/** A number that counts up from zero when it appears. */
@Composable
fun countUp(target: Float): Float {
    val off = motionOff()
    val a = remember { Animatable(if (off) target else 0f) }
    LaunchedEffect(target) { if (off) a.snapTo(target) else a.animateTo(target, tween(1200, easing = FastOutSlowInEasing)) }
    return a.value
}

/** Confetti in your colour: a short burst from the middle. [trigger] > 0 fires it. */
@Composable
fun ConfettiBurst(trigger: Int, modifier: Modifier = Modifier) {
    if (trigger <= 0 || motionOff()) return
    val t = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) { t.animateTo(2f, tween(2000, easing = LinearEasing)) }
    val bits = remember(trigger) { List(90) { floatArrayOf(Random.nextFloat() * 10 - 5, -3f - Random.nextFloat() * 8, 3f + Random.nextFloat() * 3, Random.nextFloat() * 2 - 1, (it % 4).toFloat()) } }
    val colours = listOf(Brand.Blue, Brand.Blue.copy(alpha = 0.6f), Brand.BlueSoft, Color(0xFFF59E0B))
    Canvas(modifier.fillMaxSize()) {
        val s = t.value; if (s >= 2f) return@Canvas
        for (b in bits) {
            val x = size.width / 2 + b[0] * s * 60.dp.toPx() / 60f * 60
            val y = size.height * 0.45f + (b[1] * s + 9 * s * s) * 60.dp.toPx() / 60f * 60
            rotate(b[3] * s * 340f, Offset(x, y)) {
                drawRect(colours[b[4].toInt()], Offset(x - b[2].dp.toPx(), y - b[2].dp.toPx() / 2), Size(b[2].dp.toPx() * 2, b[2].dp.toPx()), alpha = (1 - s / 2).coerceIn(0f, 1f))
            }
        }
    }
}

/** A badge or record that drops in with a little bounce. */
@Composable
fun Modifier.dropIn(): Modifier {
    val off = motionOff()
    val a = remember { Animatable(if (off) 1f else 0f) }
    LaunchedEffect(Unit) { if (!off) { kotlinx.coroutines.delay(150); a.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) } }
    return this.graphicsLayer { val v = a.value; scaleX = 0.6f + 0.4f * v; scaleY = 0.6f + 0.4f * v; translationY = -30.dp.toPx() * (1 - v); alpha = v.coerceIn(0f, 1f) }
}

/** Pulsing green dot: someone is training right now. */
@Composable
fun LiveDot(size: Dp = 11.dp, modifier: Modifier = Modifier) {
    val off = motionOff()
    val inf = rememberInfiniteTransition(label = "live")
    val p by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Restart), label = "p")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (!off) Box(Modifier.size(size).graphicsLayer { scaleX = 1 + 1.6f * p; scaleY = 1 + 1.6f * p; alpha = 0.8f * (1 - p) }.clip(CircleShape).background(Brand.Up.copy(alpha = 0.5f)))
        Box(Modifier.size(size).clip(CircleShape).background(Brand.Up).border(2.dp, Brand.Card, CircleShape))
    }
}

/** The streak flame: a little bigger for every week in a row (up to 8). */
@Composable
fun StreakFlame(weeks: Int, base: Dp = 18.dp) {
    val s by animateFloatAsState(0.8f + 0.06f * weeks.coerceIn(0, 8), spring(dampingRatio = 0.4f), label = "flame")
    androidx.compose.material3.Icon(
        androidx.compose.material.icons.Icons.Filled.LocalFireDepartment, contentDescription = null,
        tint = if (weeks > 0) Color(0xFFF97316) else Brand.Muted,
        modifier = Modifier.size(base).graphicsLayer { scaleX = s; scaleY = s },
    )
}
