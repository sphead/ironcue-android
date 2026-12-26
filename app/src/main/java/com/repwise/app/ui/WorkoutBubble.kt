package com.repwise.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.numberStyle
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * The running workout on Home: a round bubble you tap to go back, and a bin you have to hold. Held long enough, the lid
 * opens, the workout is pulled in like liquid and the lid shuts; then the bin is a restore arrow for 24 hours.
 */

private val HOT = Color(0xFFF08A3C)
private enum class Bin { IDLE, DROP, SHUT, GONE }

@Composable
internal fun WorkoutBubbles(vm: com.repwise.app.MainViewModel, onOpen: () -> Unit) {
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val sets by vm.activeSets.collectAsStateWithLifecycle()
    val gone by vm.deletedWorkout.collectAsStateWithLifecycle()
    val end by vm.restEndsAt.collectAsStateWithLifecycle()
    val total by vm.restTotalMs.collectAsStateWithLifecycle()
    val off = motionOff()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(if (active == null) Bin.GONE else Bin.IDLE) }
    val held = remember { Animatable(0f) }
    val run = remember { Animatable(0f) }   // the drop, then the lid shutting
    var hint by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf(false) }
    // The words of the workout stay while it falls in, although it's already deleted.
    var title by remember { mutableStateOf("") }
    LaunchedEffect(active?.id) { active?.let { title = it.title; phase = Bin.IDLE; held.snapTo(0f) } ?: run { if (phase == Bin.IDLE) phase = Bin.GONE } }
    LaunchedEffect(hint) { if (hint != null) { delay(2600); hint = null } }
    if (active == null && gone == null && (phase == Bin.IDLE || phase == Bin.GONE)) return

    val throwAway: () -> Unit = {
        phase = if (off) Bin.GONE else Bin.DROP; hint = null
        vm.discardWorkout()
        if (!off) scope.launch { run.snapTo(0f); run.animateTo(1f, tween(550, easing = LinearEasing)); phase = Bin.SHUT; run.snapTo(0f); run.animateTo(1f, tween(1050, easing = LinearEasing)); phase = Bin.GONE }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active?.id, end) { while (active != null) { now = System.currentTimeMillis(); delay(1000 - now % 1000 + 5) } }
    val left = end?.let { (it - now).coerceAtLeast(0L) } ?: 0L
    val part = if (total > 0) (left.toFloat() / total).coerceIn(0f, 1f) else 0f
    // The liquid moves slowly, about 12 pictures a second and only while you rest: easy on the battery.
    var wave by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(left > 0 && phase == Bin.IDLE, off) { if (left > 0 && phase == Bin.IDLE && !off) while (true) { wave += .22f; delay(80) } }

    Row(Modifier.fillMaxWidth().height(88.dp).padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            val over = active == null && phase != Bin.DROP
            Text(if (over) tr("Workout deleted") else title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Brand.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                hint ?: if (over) tr("Restore for 24 hours")
                else if (left > 0) tr("Rest, {0} left", fmtDuration(left))
                else active?.let { (if (now > it.startedAt) fmtDuration(now - it.startedAt) + " · " else "") + tr("{0} of {1} sets", sets.count { s -> s.completed }, sets.size) }.orEmpty(),
                style = MaterialTheme.typography.bodySmall, color = if (hint != null) Brand.Link else Brand.Muted, maxLines = 2,
            )
        }
        Box(Modifier.size(158.dp, 88.dp)) {
            val grey = if (com.repwise.app.ui.theme.ThemePrefs.isDark) Color(0xFF45464F) else Color(0xFF6B6D77)
            val red = Brand.Blue
            val number = numberStyle(24, FontWeight.Bold)
            Canvas(Modifier.size(158.dp, 88.dp)) {
                val u = 1.dp.toPx(); val b = Offset(32 * u, 44 * u); val p = held.value.coerceIn(0f, 1f); val s = run.value
                var c = Offset(118 * u, 44 * u); var r = 34 * u; var lid = 0f; var puff = 1f; var back = if (phase == Bin.GONE) 1f else 0f
                when (phase) {
                    Bin.IDLE -> { if (!off) { c = Offset(c.x - 24 * u * p, c.y); r -= 4 * u * p }; lid = -48 * p; puff = 1 + .06f * p }
                    Bin.DROP -> { val e = s * s * (3 - 2 * s); c = Offset(94 * u - 62 * u * e, 44 * u - sin(min(1f, s * 1.15f) * PI.toFloat() * .9f) * 40 * u * (1 - s * .2f)); r = 30 * u * (1 - .85f * s); lid = -48 - 30 * sin(s * PI.toFloat()) }
                    Bin.SHUT -> { val t = s * 1.05f; r = 0f; lid = -48 * max(0f, 1 - t / .12f); puff = 1 + .2f * exp(-6 * t) * sin(t * 26); back = ((t - .75f) / .25f).coerceIn(0f, 1f) }
                    Bin.GONE -> r = 0f
                }
                drops(b, 26 * u * puff, grey, c, r, red)
                if (phase == Bin.SHUT) { val t = s * 1.05f; for (k in -1..1) { val q = 6 - 10 * t; if (q > 0) drawCircle(red, q * u, Offset(b.x + k * 62 * u * t, b.y - 18 * u - 96 * u * t * (if (k == 0) 1.3f else 1f) + 300 * u * t * t)) } }
                if (r > 0) bubble(c, r, part, wave, left)
                if (phase == Bin.IDLE && p > .01f) drawArc(Color(0xFFFF6B5E), -90f, 360 * p, false, b - Offset(30 * u, 30 * u), Size(60 * u, 60 * u), style = Stroke(4 * u, cap = StrokeCap.Round))
                bin(b, puff, lid, 1 - back)
                if (back > 0) arrow(b, back)
            }
            if (left > 0 && phase == Bin.IDLE) Box(Modifier.offset(x = 84.dp, y = 10.dp).size(68.dp), contentAlignment = Alignment.Center) { Text("${(left + 999) / 1000}", color = Color.White, style = number, maxLines = 1) }
            // The two places to touch, bigger than they look.
            val delete = tr("Delete workout")
            if (active != null && phase == Bin.IDLE) {
                Box(Modifier.offset(x = 0.dp, y = 12.dp).size(64.dp)
                    .semantics { role = Role.Button; contentDescription = delete; onClick(delete) { ask = true; true } }
                    .holdToDelete(held, true, { hint = tr("Not deleted. Hold until the ring is full.") }, { hint = tr("Keep holding to delete") }, throwAway))
                Box(Modifier.offset(x = 82.dp, y = 8.dp).size(72.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .onGloballyPositioned { val o = it.boundsInRoot(); Fluid.bubble = Rect(o.topLeft + view.origin(), o.size).deflate(2f) }
                    .clickable(remember { MutableInteractionSource() }, androidx.compose.material3.ripple(), role = Role.Button, onClickLabel = tr("Resume workout"), onClick = onOpen)
                    .semantics { contentDescription = tr("Resume workout") })
            } else if (gone != null && phase == Bin.GONE) Box(Modifier.offset(x = 0.dp, y = 12.dp).size(64.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .clickable(role = Role.Button) { vm.restoreWorkout() }.semantics { contentDescription = tr("Restore workout") })
        }
    }
    if (ask) SureQuestion({ ask = false }) { ask = false; throwAway() }
}

/** The workout: a play sign, or the rest running out as liquid. */
private fun DrawScope.bubble(c: Offset, r: Float, part: Float, wave: Float, left: Long) {
    if (left > 0) {
        val ball = Path().apply { addOval(Rect(c, r - 1)) }; val top = c.y + r - 2 * r * part; val step = r / 6
        clipPath(ball) {
            val p = Path().apply { moveTo(c.x - r, c.y + r); var x = c.x - r; while (x <= c.x + r) { lineTo(x, top + sin((x - c.x) / (r * .27f) + wave) * r * .075f); x += step }; lineTo(c.x + r, c.y + r); close() }
            drawPath(p, HOT)
        }
    } else {
        val k = r / 34.dp.toPx() * 1.dp.toPx()
        drawPath(Path().apply { moveTo(c.x - 7 * k, c.y - 11 * k); lineTo(c.x + 12 * k, c.y); lineTo(c.x - 7 * k, c.y + 11 * k); close() }, Color.White)
    }
}

private fun DrawScope.bin(c: Offset, puff: Float, lid: Float, alpha: Float) {
    if (alpha <= 0) return
    val u = 1.dp.toPx() * puff; val s = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val body = Path().apply {
        moveTo(c.x - 8 * u, c.y - 5 * u); lineTo(c.x - 6.5f * u, c.y + 11 * u); lineTo(c.x + 6.5f * u, c.y + 11 * u); lineTo(c.x + 8 * u, c.y - 5 * u)
        moveTo(c.x - 2.5f * u, c.y); lineTo(c.x - 2.5f * u, c.y + 6 * u); moveTo(c.x + 2.5f * u, c.y); lineTo(c.x + 2.5f * u, c.y + 6 * u)
    }
    drawPath(body, Color.White, alpha, s)
    rotate(lid, Offset(c.x - 11 * u, c.y - 5 * u)) {
        drawPath(Path().apply { moveTo(c.x - 11 * u, c.y - 5 * u); lineTo(c.x + 11 * u, c.y - 5 * u); moveTo(c.x - 4 * u, c.y - 5 * u); lineTo(c.x - 4 * u, c.y - 9 * u); lineTo(c.x + 4 * u, c.y - 9 * u); lineTo(c.x + 4 * u, c.y - 5 * u) }, Color.White, alpha, s)
    }
}

private fun DrawScope.arrow(c: Offset, alpha: Float) {
    val u = 1.dp.toPx()
    val p = Path().apply {
        moveTo(c.x - 9 * u, c.y - 3 * u); lineTo(c.x + 4 * u, c.y - 3 * u)
        cubicTo(c.x + 13 * u, c.y - 3 * u, c.x + 13 * u, c.y + 10 * u, c.x + 4 * u, c.y + 10 * u); lineTo(c.x - 3 * u, c.y + 10 * u)
        moveTo(c.x - 4 * u, c.y - 8 * u); lineTo(c.x - 9 * u, c.y - 3 * u); lineTo(c.x - 4 * u, c.y + 2 * u)
    }
    drawPath(p, Color.White, alpha, Stroke(2.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
