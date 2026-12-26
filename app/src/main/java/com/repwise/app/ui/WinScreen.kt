package com.repwise.app.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.repwise.app.engine.Win
import com.repwise.app.engine.WinKind
import com.repwise.app.engine.WinRecord
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.ThemePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * What you just earned, one full screen each: pour the metal (your week), crack the crust (a strength goal) or polish
 * the steel (a badge). The finished slab is the picture you share. [startAt]: pictures for checking the look only.
 */
@Composable
internal fun WinScreen(wins: List<Win>, badges: List<Pair<Int, String>>, records: List<WinRecord>, onFeed: (() -> Unit)?, startAt: Float? = null, share: Boolean = false, onDone: () -> Unit) {
    var at by remember { mutableIntStateOf(0) }
    val win = wins.getOrNull(at) ?: return
    key(at) { OneWin(win, badges, records, last = at == wins.lastIndex, onFeed, startAt, share) { if (at == wins.lastIndex) onDone() else at++ } }
}

@Composable
private fun OneWin(win: Win, badges: List<Pair<Int, String>>, records: List<WinRecord>, last: Boolean, onFeed: (() -> Unit)?, startAt: Float?, startShare: Boolean, onNext: () -> Unit) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val still = motionOff()
    val scope = rememberCoroutineScope()
    val pages = remember(badges, records) { listOfNotNull(SlabPage.WIN, SlabPage.BADGES.takeIf { badges.isNotEmpty() }, SlabPage.RECORDS.takeIf { records.isNotEmpty() }) }
    var page by remember { mutableIntStateOf(0) }
    var hide by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(startShare) }
    var done by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    var making by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var art by remember { mutableStateOf<SlabArt?>(null) }
    var frame by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    val fx = remember { SlabFx(win.kind, still) }
    fx.onDone = { done = true }
    fx.onBuzz = { big -> haptic.performHapticFeedback(if (big) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove) }
    val content = remember(page, hide) { SlabContent(win, pages[page], hide, badges.take(6), records) }
    val hold = when (win.kind) { WinKind.WEEK -> tr("Hold to pour"); WinKind.STRENGTH -> tr("Tap to crack it open"); WinKind.BADGE -> tr("Rub to polish") }
    BackHandler { if (sharing) sharing = false else if (done) onNext() else fx.finish().also { running = true } }
    LightBarIcons()

    BoxWithConstraints(Modifier.fillMaxSize().background(Brand.Page)) {
        val d = LocalDensity.current
        val w = maxWidth.value; val h = maxHeight.value
        val insetTop = with(d) { WindowInsets.systemBars.getTop(d).toDp().value }; val insetBottom = with(d) { WindowInsets.systemBars.getBottom(d).toDp().value }
        LaunchedEffect(content, sharing, w, h) {
            val fresh = art == null
            val a = withContext(Dispatchers.Default) { Slab.build(ctx, content, w, h, minOf(2f, d.density), insetTop + 10f, if (sharing) 70f else insetBottom + 190f) }
            art = a
            if (fresh && startAt != null) { fx.play(a); var t = 0f; while (t < startAt) { fx.step(.02f, a); t += .02f }; if (startAt < 9f) { fx.auto = false } }
            frame++
        }
        LaunchedEffect(running) {
            var before = 0L
            while (running) withFrameNanos { now ->
                val a = art
                if (a != null) fx.step(if (before == 0L) .016f else ((now - before) / 1e9f).coerceIn(0f, .04f), a)
                before = now; frame++
                if (!fx.moving) running = false
            }
        }
        fun swipe(by: Int) { if (pages.size < 2) return; page = (page + by + pages.size) % pages.size; art?.let { fx.swap(it) }; running = true }

        val small by animateFloatAsState(if (sharing) 1f else 0f, if (still) snap() else tween(420), label = "share")
        val words = (if (hide) win.hiddenLines + win.hiddenSub else win.lines + win.sub).plus(win.top).joinToString(", ")
        Canvas(
            Modifier.fillMaxSize().graphicsLayer {
                val s = 1f - small * .34f; scaleX = s; scaleY = s; transformOrigin = TransformOrigin(.5f, 0f); translationY = small * (insetTop + 14f) * density
                shape = RoundedCornerShape((small * 34).dp); clip = small > 0f
            }.semantics { contentDescription = words; if (!done) onClick(tr("Show it")) { art?.let { fx.play(it); touched = true; running = true }; true } }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val a = art ?: return@awaitEachGesture
                        if (fx.done) {
                            if (sharing) return@awaitEachGesture
                            var dx = 0f
                            while (true) { val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break; dx = c.position.x - down.position.x; if (!c.pressed) break }
                            if (abs(dx) > 40.dp.toPx()) swipe(if (dx < 0) 1 else -1)
                            return@awaitEachGesture
                        }
                        touched = true; running = true
                        fx.press(down.position.x / density, down.position.y / density, a)
                        hint = when (win.kind) { WinKind.WEEK -> tr("Keep pouring"); WinKind.STRENGTH -> if (fx.taps == 1) tr("Two more") else tr("One more"); WinKind.BADGE -> null }
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            fx.move(c.position.x / density, c.position.y / density, a); c.consume()
                        }
                        fx.lift()
                        if (!fx.done && win.kind == WinKind.WEEK) { hint = tr("Hold again to keep pouring"); touched = false }
                        if (!fx.done && win.kind == WinKind.BADGE) hint = tr("Keep rubbing")
                    }
                },
        ) {
            frame
            val a = art
            if (a == null) drawRect(Color(0xFF1B1417)) else drawIntoCanvas { c -> c.nativeCanvas.save(); val k = size.width / (a.w * a.scale); c.nativeCanvas.scale(k, k); fx.draw(c.nativeCanvas, a); c.nativeCanvas.restore() }
        }

        if (!done) {
            // Not everyone can hold or rub: this shows it at once.
            TextButton(onClick = { fx.finish(); running = true }, modifier = Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(6.dp)) { Text(tr("Skip"), color = Color(0xFFE9DFE1)) }
            if (!touched && art != null) TouchHere(win.kind, still, Modifier.align(if (win.kind == WinKind.WEEK) Alignment.BottomCenter else Alignment.Center).navigationBarsPadding().padding(bottom = if (win.kind == WinKind.WEEK) 56.dp else 0.dp))
            Text(hint ?: hold, color = Color.White, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 22.dp))
        } else if (!sharing) Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (pages.size > 1) Row {
                pages.forEachIndexed { i, p ->
                    val name = when (p) { SlabPage.WIN -> win.top; SlabPage.BADGES -> tr("My badges"); SlabPage.RECORDS -> tr("My records") }
                    Box(Modifier.size(44.dp, 40.dp).clickable { if (i != page) swipe(i - page) }.semantics { contentDescription = name; selected = i == page }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(if (i == page) 24.dp else 8.dp, 8.dp).clip(CircleShape).background(if (i == page) Color(0xFFFF9F45) else Color(0x80FFFFFF)))
                    }
                }
            }
            BigButton(tr("Share")) { sharing = true }
            TextButton(onClick = onNext, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (last) tr("Done") else tr("Next"), color = Color(0xFFF1E9EB), fontWeight = FontWeight.Bold) }
        } else Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            note?.let { Text(it, color = Brand.Muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareWay(tr("Picture"), true, Modifier.weight(1f)) {
                    scope.launch { val b = withContext(Dispatchers.Default) { runCatching { Slab.picture(ctx, content) }.getOrNull() }; if (b != null) ShareCards.share(ctx, b, "ironcue-win.png", tr("Share")) else note = tr("Couldn't make the picture. Try again.") }
                }
                ShareWay(tr("Video"), false, Modifier.weight(1f)) {
                    if (!making) { making = true; note = tr("Making your video…"); scope.launch { val f = ShareVideo.slab(ctx, content); making = false; if (f != null) { note = null; ShareVideo.share(ctx, f) } else note = tr("Couldn't make the video. Try again, or share the image.") } }
                }
                if (onFeed != null) ShareWay(tr("My feed"), false, Modifier.weight(1f), onFeed)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val weights = pages[page] == SlabPage.RECORDS || (pages[page] == SlabPage.WIN && win.kind == WinKind.STRENGTH)
                if (weights) TextButton(onClick = { hide = !hide }) { Text(if (hide) tr("Show weights") else tr("Hide weights"), color = Brand.Link, fontWeight = FontWeight.Bold) } else Spacer(Modifier.width(1.dp))
                TextButton(onClick = { sharing = false; note = null }) { Text(tr("Go back"), color = Brand.Link, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun ShareWay(text: String, main: Boolean, modifier: Modifier, onClick: () -> Unit) =
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = if (main) Brand.Blue else Brand.Card, contentColor = if (main) Color.White else Brand.Ink, border = if (main) null else BorderStroke(1.dp, Brand.Line), modifier = modifier) {
        Box(Modifier.heightIn(min = 52.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { Text(text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
    }

/** A soft glowing ring where your thumb goes. */
@Composable
private fun TouchHere(kind: WinKind, still: Boolean, modifier: Modifier) {
    var up by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!still) while (true) { up = !up; kotlinx.coroutines.delay(850) } }
    val t by animateFloatAsState(if (up) 1f else 0f, tween(850), label = "ring")
    Box(modifier.graphicsLayer { val s = 1f + t * .14f; scaleX = s; scaleY = s; if (kind == WinKind.BADGE) translationX = (t - .5f) * 180.dp.toPx() }.size(112.dp)
        .background(Brush.radialGradient(listOf(Color(0x66FF7A3A), Color(0x00FF7A3A))), CircleShape), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(62.dp)) { drawCircle(Color(0xFFFFB27A), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx())) }
    }
}

/** White clock and battery over the dark iron, also in the light theme. */
@Composable
private fun LightBarIcons() {
    val view = androidx.compose.ui.platform.LocalView.current
    val dark = ThemePrefs.isDark
    DisposableEffect(dark) {
        val window = generateSequence(view.context) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()?.window
        val bars = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = false; bars?.isAppearanceLightNavigationBars = false
        onDispose { bars?.isAppearanceLightStatusBars = !dark; bars?.isAppearanceLightNavigationBars = !dark }
    }
}
