package com.repwise.app.ui

import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * The fluid touches (approved Dec 25): one thing changes into the next, only where it shows what happened. Everything is
 * drawn by the phone, lasts about half a second and never blocks the next tap. With animations off, all of it is still.
 * Same as iOS Fluid.swift.
 */

internal val FluidEase = CubicBezierEasing(.3f, .9f, .3f, 1f)

/** Where the last touch was and where things are, in screen pixels: pages grow out of that spot. */
internal object Fluid {
    var tap: Offset? = null
    private var tapAt = 0L
    /** The button that opens the workout, and the bubble it shrinks into. */
    var bubble: Rect? = null

    fun touched(at: Offset) { tap = at; tapAt = System.currentTimeMillis() }
    /** The spot you just touched as a small square, if it was a moment ago. */
    fun spot(side: Float): Rect? = tap?.takeIf { System.currentTimeMillis() - tapAt < 1500 }?.let { Rect(it - Offset(side / 2, side / 2), Size(side, side)) }
}

internal fun View.origin(): Offset { val p = IntArray(2); getLocationOnScreen(p); return Offset(p[0].toFloat(), p[1].toFloat()) }

/** Remembers where the finger went down (never takes the touch away from anything). */
@Composable
internal fun Modifier.noteTouches(): Modifier {
    val view = LocalView.current
    return pointerInput(view) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (e.type == PointerEventType.Press) e.changes.firstOrNull()?.let { Fluid.touched(it.position + view.origin()) }
            }
        }
    }
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun lerpRect(a: Rect, b: Rect, t: Float) = Rect(lerp(a.left, b.left, t), lerp(a.top, b.top, t), lerp(a.right, b.right, t), lerp(a.bottom, b.bottom, t))

/** Shows only what's inside a rounded shape that grows from [from] (0) to the whole page (1). */
private fun Modifier.growFrom(from: () -> Rect?, view: View, wash: Color, part: () -> Float): Modifier = composed {
    var me by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { me = it.boundsInRoot().topLeft }.drawWithContent {
        val t = part()
        val f = from()
        if (t >= .999f || f == null) { drawContent(); return@drawWithContent }
        val r = lerpRect(f.translate(-(view.origin() + me)), Rect(Offset.Zero, size), t)
        val round = lerp(min(r.width, r.height) / 2, 28.dp.toPx(), t)
        val p = Path().apply { addRoundRect(RoundRect(r, CornerRadius(round))) }
        clipPath(p) { this@drawWithContent.drawContent(); drawRect(wash, alpha = ((1 - t) * 1.6f).coerceIn(0f, 1f)) }
    }
}

/** The workout opens out of the button you tapped, and shrinks into its bubble when you leave it running. */
@Composable
internal fun AnimatedVisibilityScope.OutOfButton(running: Boolean, content: @Composable () -> Unit) {
    val off = motionOff()
    val view = LocalView.current
    val t by transition.animateFloat({ if (off) snap() else tween(430, easing = FluidEase) }, label = "workout") { if (it == EnterExitState.Visible) 1f else 0f }
    val from = remember { val d = view.resources.displayMetrics; Fluid.spot(0f)?.center?.let { c -> val w = d.widthPixels * .4f; val h = 28 * d.density; Rect(c.x - w, c.y - h, c.x + w, c.y + h).let { r -> val m = d.density * 18; Rect(maxOf(m, r.left), r.top, minOf(d.widthPixels - m, r.right), r.bottom) } } }
    val leaving = transition.targetState == EnterExitState.PostExit
    // Finished or deleted: there is no bubble to go to, so it simply fades.
    val fade = leaving && !running
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = if (fade) t else 1f }
            .growFrom({ if (fade) null else if (leaving) Fluid.bubble else from }, view, Brand.Blue) { t },
    ) { content() }
}

/** For a page in its own window: no system animation or dimming, so ours is the only one. */
@Composable
internal fun PlainWindow() {
    val view = LocalView.current
    LaunchedEffect(view) { (view.parent as? DialogWindowProvider)?.window?.let { it.setWindowAnimations(0); it.setDimAmount(0f) } }
}

/** Pages that fill the screen don't darken the strips behind the clock and the home line. */
@Composable
internal fun NoDim() {
    val view = LocalView.current
    LaunchedEffect(view) { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f) }
}

/** A page that grows out of the spot you touched and goes back there. [close] plays it backwards, then [onDismiss]. */
@Composable
internal fun FromTouch(onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val off = motionOff()
    val view = LocalView.current
    val from = remember { Fluid.spot(48 * view.resources.displayMetrics.density) }
    val a = remember { Animatable(if (off || from == null) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDismiss)
    if (!off && from != null) PlainWindow()
    LaunchedEffect(Unit) { a.animateTo(1f, tween(400, easing = FluidEase)) }
    var going by remember { mutableStateOf(false) }
    val close: () -> Unit = { if (!going) { going = true; scope.launch { if (!off && from != null) a.animateTo(0f, tween(260, easing = FluidEase)); done() } } }
    Box(Modifier.fillMaxSize().growFrom({ from }, view, Brand.Card) { a.value }) { content(close) }
}

/** A number that rolls up when it grows and down when it shrinks. */
@Composable
internal fun Rolling(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val off = motionOff()
    AnimatedContent(text, modifier, contentAlignment = Alignment.Center, label = "roll", transitionSpec = {
        val up = (targetState.replace(',', '.').toDoubleOrNull() ?: 0.0) >= (initialState.replace(',', '.').toDoubleOrNull() ?: 0.0)
        if (off) fadeIn(snap()) togetherWith fadeOut(snap())
        else (slideInVertically(spring(.72f, 700f, IntOffset.VisibilityThreshold)) { if (up) it else -it } + fadeIn(tween(120))) togetherWith (slideOutVertically(tween(160)) { if (up) -it else it } + fadeOut(tween(120)))
    }) { Text(it, color = color, style = style, maxLines = 1, softWrap = false) }
}

/** "Set done": the button melts into a check mark, then opens up again. The set is already saved when this starts. */
@Composable
internal fun MeltKey(fill: Color, then: Color, onEnd: () -> Unit) {
    val a = remember { Animatable(0f) }
    val end by rememberUpdatedState(onEnd)
    LaunchedEffect(Unit) { a.animateTo(1f, tween(620, easing = LinearEasing)); end() }
    val good = Color(0xFF2F8F5B)
    Canvas(Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
        val t = a.value
        val shut = FluidEase.transform((t / .38f).coerceIn(0f, 1f)); val open = FluidEase.transform(((t - .7f) / .3f).coerceIn(0f, 1f))
        val k = shut - open
        val w = lerp(size.width, size.height, k); val round = lerp(17.dp.toPx(), size.height / 2, k)
        val c = if (open > 0) androidx.compose.ui.graphics.lerp(good, then, open) else androidx.compose.ui.graphics.lerp(fill, good, shut)
        drawRoundRect(c, Offset((size.width - w) / 2, 0f), Size(w, size.height), CornerRadius(round))
        val tick = ((t - .26f) / .2f).coerceIn(0f, 1f) * (1 - open)
        if (tick > 0) {
            val m = Offset(size.width / 2, size.height / 2); val u = 9.dp.toPx() * tick
            drawPath(Path().apply { moveTo(m.x - u, m.y); lineTo(m.x - u * .25f, m.y + u * .75f); lineTo(m.x + u * 1.1f, m.y - u * .8f) }, Color.White, alpha = tick, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** A card that folds shut or opens to its new size. */
@Composable
internal fun Folding(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Box(modifier.fillMaxWidth().then(if (motionOff()) Modifier else Modifier.animateContentSize(spring(.9f, 420f)))) { content() }

/** Glides to its new place when the order changes. */
@Composable
internal fun Modifier.glides(): Modifier {
    if (motionOff()) return this
    val scope = rememberCoroutineScope()
    var at by remember { mutableStateOf<Offset?>(null) }
    val move = remember { Animatable(0f) }
    return this.onPlaced { c ->
        val p = c.positionInParent(); val was = at; at = p
        if (was != null && abs(was.y - p.y) > 1f && move.value == 0f) scope.launch { move.snapTo(was.y - p.y); move.animateTo(0f, spring(.8f, 420f)) }
    }.graphicsLayer { translationY = move.value }
}

/** Turns over when what it shows changes (a swapped exercise). */
@Composable
internal fun <T> TurnsOver(value: T, content: @Composable (T) -> Unit) {
    val off = motionOff()
    var shown by remember { mutableStateOf(value) }
    val a = remember { Animatable(0f) }
    LaunchedEffect(value) { if (value != shown) { if (off) shown = value else { a.animateTo(90f, tween(150)); shown = value; a.snapTo(-90f); a.animateTo(0f, tween(220, easing = FluidEase)) } } }
    Box(Modifier.graphicsLayer { rotationY = a.value; cameraDistance = 14 * density }) { content(shown) }
}

/** Drops that fly out when you cheer. [part] runs from 0 to 1. */
internal fun DrawScope.splash(part: Float, color: Color) {
    if (part >= 1f) return
    val c = Offset(size.width / 2, size.height / 2)
    repeat(9) { i -> val g = i * .7f; val d = 34.dp.toPx() * (1 - (1 - part) * (1 - part)); drawCircle(color, 4.dp.toPx() * (1 - part), c + Offset(cos(g) * d * 1.3f, sin(g) * d), alpha = 1 - part) }
}

// ---------------------------------------------------------------- drops that stick together

private fun polar(a: Float, r: Float) = Offset(cos(a) * r, sin(a) * r)

/** Two round drops, joined by a neck while they're close (like liquid). */
internal fun DrawScope.drops(c1: Offset, r1: Float, k1: Color, c2: Offset, r2: Float, k2: Color) {
    val gap = 26.dp.toPx(); val dx = c2.x - c1.x; val dy = c2.y - c1.y; val d = hypot(dx, dy)
    if (r1 > 1 && r2 > 1 && d < r1 + r2 + gap && d > abs(r1 - r2) + 1) {
        val v = .55f * (1 - ((d - r1 - r2).coerceAtLeast(0f) / gap)); val pi = PI.toFloat()
        val u1 = if (d < r1 + r2) acos(((r1 * r1 + d * d - r2 * r2) / (2 * r1 * d)).coerceIn(-1f, 1f)) else 0f
        val u2 = if (d < r1 + r2) acos(((r2 * r2 + d * d - r1 * r1) / (2 * r2 * d)).coerceIn(-1f, 1f)) else 0f
        val a = atan2(dy, dx); val b = acos(((r1 - r2) / d).coerceIn(-1f, 1f))
        val a1 = a + u1 + (b - u1) * v; val b1 = a - u1 - (b - u1) * v; val a2 = a + pi - u2 - (pi - u2 - b) * v; val b2 = a - pi + u2 + (pi - u2 - b) * v
        val p1 = c1 + polar(a1, r1); val q1 = c1 + polar(b1, r1); val p2 = c2 + polar(a2, r2); val q2 = c2 + polar(b2, r2)
        val h = min(v * 2.4f, (p1 - p2).getDistance() / (r1 + r2)) * min(1f, d * 2 / (r1 + r2)); val half = pi / 2
        fun Path.curve(s: Offset, e: Offset, f: Offset) = cubicTo(s.x, s.y, e.x, e.y, f.x, f.y)
        val path = Path().apply {
            moveTo(p1.x, p1.y); curve(p1 + polar(a1 - half, r1 * h), p2 + polar(a2 + half, r2 * h), p2)
            lineTo(q2.x, q2.y); curve(q2 + polar(b2 - half, r2 * h), q1 + polar(b1 + half, r1 * h), q1); close()
        }
        drawPath(path, Brush.linearGradient(listOf(k1, k2), c1 + polar(a, r1 * .7f), c2 - polar(a, r2 * .7f)))
    }
    if (r1 > 0) drawCircle(k1, r1, c1)
    if (r2 > 0) drawCircle(k2, r2, c2)
}

// ---------------------------------------------------------------- hold to delete

private const val HOLD_MS = 1500

/** Runs [onHeld] only after the finger stayed down long enough. Letting go early springs back; a tap never does anything but [onEarly]. */
@Composable
internal fun Modifier.holdToDelete(part: Animatable<Float, *>, enabled: Boolean, onEarly: () -> Unit, onDown: () -> Unit, onHeld: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val held by rememberUpdatedState(onHeld); val early by rememberUpdatedState(onEarly); val downNow by rememberUpdatedState(onDown)
    @Suppress("UNCHECKED_CAST") val p = part as Animatable<Float, androidx.compose.animation.core.AnimationVector1D>
    return if (!enabled) this else pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown().consume()
            var done = false
            downNow()
            val job: Job = scope.launch {
                // Counted by the clock, not by the animation: with animations off it still takes the full time.
                val fill = launch { p.animateTo(1f, tween((HOLD_MS * (1 - p.value)).toInt().coerceAtLeast(1), easing = LinearEasing)) }
                delay(HOLD_MS.toLong()); fill.cancel(); p.snapTo(1f); done = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress); held()
            }
            waitForUpOrCancellation()
            if (!done) { job.cancel(); early(); scope.launch { p.animateTo(0f, spring(.7f, 300f)) } }
        }
    }
}

/** A full-width "Hold to delete" that fills up. Screen readers and switches get a normal question instead. */
@Composable
internal fun HoldButton(text: String, onHeld: () -> Unit) {
    val part = remember { Animatable(0f) }
    var ask by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(17.dp)).background(Brand.Down.copy(alpha = .16f))
            .semantics(mergeDescendants = true) { role = Role.Button; onClick(text) { ask = true; true } }
            .holdToDelete(part, true, {}, {}, onHeld),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.matchParentSize()) { Box(Modifier.fillMaxHeight().fillMaxWidth(part.value.coerceIn(0f, 1f)).background(Brand.Down)) }
        Text(text, color = if (part.value > .5f) Color.White else Brand.Down, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
    if (ask) SureQuestion({ ask = false }) { ask = false; onHeld() }
}

/** The plain question, for people who can't hold a button. */
@Composable
internal fun SureQuestion(onDismiss: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, title = { Text(tr("Delete this workout?")) }, text = { Text(tr("You can restore it for 24 hours.")) },
    confirmButton = { Button(onClick = onYes) { Text(tr("Delete")) } }, dismissButton = { OutlinedButton(onClick = onDismiss) { Text(tr("Keep it")) } },
)

/** A page in its own window that grows out of what you touched. Back plays it backwards. */
@Composable
internal fun FluidDialog(onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val back = remember { arrayOfNulls<() -> Unit>(1) }
    androidx.compose.ui.window.Dialog(onDismissRequest = { (back[0] ?: onDismiss)() }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        FromTouch(onDismiss) { close -> androidx.compose.runtime.SideEffect { back[0] = close }; content(close) }
    }
}

/** The tapped picture on its way to its place at the top of the exercise page (and back). */
@Composable
internal fun FlyingPicture(name: String, from: Rect?, to: Rect?, part: () -> Float) {
    if (from == null || to == null) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val dark = com.repwise.app.ui.theme.ThemePrefs.isDark
    val view = LocalView.current
    val img = remember(name, dark) { ExerciseMedia.thumb(context, name, dark) } ?: return
    Canvas(Modifier.fillMaxSize()) {
        val t = part()
        if (t >= 1f) return@Canvas
        val r = lerpRect(from.translate(-view.origin()), to, t)
        clipPath(Path().apply { addRoundRect(RoundRect(r, CornerRadius(lerp(13.dp.toPx(), 16.dp.toPx(), t)))) }) {
            drawRect(if (dark) Color(0xFF202126) else Color(0xFFEEEEF1), r.topLeft, r.size)
            drawImage(img, dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()), dstSize = androidx.compose.ui.unit.IntSize(r.width.roundToInt(), r.height.roundToInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
        }
    }
}
