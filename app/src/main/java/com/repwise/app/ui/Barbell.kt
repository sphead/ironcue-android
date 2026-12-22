package com.repwise.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.repwise.app.engine.PlateCount
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.ThemePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The 3D barbell, pre-rendered (assets/bar): l00…l36 slide four plates on; tPNN (and tcrew, tlow, tface) turn the plates by a third. */
object BarbellArt {
    fun load(ctx: Context, name: String): ImageBitmap? = runCatching {
        ctx.assets.open("bar/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    }.getOrNull()

    /** On the light theme the metal is a little darker, so it stands out from the page. */
    val filter: ColorFilter? get() = if (ThemePrefs.isDark) null else {
        val c = 1.12f * 0.86f; val o = (0.5f - 0.5f * 1.12f) * 255f
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, o, 0f, c, 0f, 0f, o, 0f, 0f, c, 0f, o, 0f, 0f, 0f, 1f, 0f)))
    }

    /** Plates shown last time (this app run), so they only slide on when something changed. */
    var shown = 0
}

/** The plates turning slowly: two pictures at a time, the next one fading in over the last. */
private class BarbellTurn(private val ctx: Context) {
    var img by mutableStateOf<ImageBitmap?>(null)
    private var next by mutableStateOf<ImageBitmap?>(null)
    private var fade by mutableFloatStateOf(0f)
    /** Where the plates are in the third of a turn, so a tap carries on from there. */
    var at = 0

    suspend fun load(name: String): ImageBitmap? = withContext(Dispatchers.IO) { BarbellArt.load(ctx, name) }

    suspend fun show(name: String) { val i = load(name) ?: return; next = null; fade = 0f; img = i }

    /** Runs until the screen goes away. Frame-driven, so it also stops while the app is in the background. */
    suspend fun turn(key: String) = coroutineScope {
        fun name(i: Int) = "t$key%02d".format(java.util.Locale.ROOT, i % STEPS)
        img = load(name(at)) ?: return@coroutineScope
        var coming = load(name(at + 1)) ?: return@coroutineScope
        var start = withFrameNanos { it }
        while (true) {
            val after = async { load(name(at + 2)) }
            fade = 0f; next = coming
            do { val now = withFrameNanos { it }; if (now - start > 2 * STEP_NS) start = now - STEP_NS; fade = ((now - start).toFloat() / STEP_NS).coerceIn(0f, 1f) } while (fade < 1f)
            start += STEP_NS
            img = coming; at = (at + 1) % STEPS
            coming = after.await() ?: return@coroutineScope
        }
    }

    @Composable
    fun Draw(modifier: Modifier, scale: ContentScale) {
        val i = img
        if (i == null) Box(modifier) else Box(modifier, propagateMinConstraints = true) {
            Image(i, contentDescription = null, contentScale = scale, colorFilter = BarbellArt.filter)
            next?.let { Image(it, contentDescription = null, modifier = Modifier.matchParentSize().graphicsLayer { alpha = fade }, contentScale = scale, colorFilter = BarbellArt.filter) }
        }
    }

    companion object { const val STEPS = 24; const val STEP_NS = 5_000_000_000L / STEPS }
}

/** Still pictures when animations are off or the phone is saving battery. */
@Composable
private fun barbellStill(): Boolean {
    val ctx = LocalContext.current
    val saving = remember { (ctx.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)?.isPowerSaveMode == true }
    return motionOff() || saving
}

/** The barbell with its plates slowly turning. An empty bar has nothing to turn. */
@Composable
fun BarbellPicture(name: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val still = barbellStill()
    val bar = remember { BarbellTurn(ctx) }
    LaunchedEffect(name, still) {
        bar.at = 0
        bar.show(name)
        val key = if (name.startsWith("l") && name.length == 3 && name != "low") ((name.drop(1).toIntOrNull() ?: 0) / 9).takeIf { it in 1..4 }?.toString() else name.takeIf { it in setOf("crew", "low", "face") }
        if (!still && key != null) bar.turn(key)
    }
    bar.Draw(modifier, ContentScale.Fit)
}

/** Home: each workout this week slides a plate onto the bar; a met goal fills it. The plates turn slowly; tap to spin them. */
@Composable
fun BarbellHero(done: Int, target: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val still = barbellStill()
    val plates = PlateCount.on(done, target)
    val bar = remember { BarbellTurn(ctx) }
    var spin by remember { mutableIntStateOf(0) }
    val spun = remember { intArrayOf(0) }

    /** Plays pictures at about 30 a second; a slow phone skips some instead of lagging. */
    suspend fun play(names: List<String>, stepMs: (Int) -> Long = { 33L }) {
        var due = System.currentTimeMillis(); var i = 0
        while (i < names.size) {
            bar.show(names[i])
            due += stepMs(i)
            val wait = due - System.currentTimeMillis()
            if (wait > 0) delay(wait) else while (due < System.currentTimeMillis() && i < names.size - 2) { i++; due += stepMs(i) }
            i++
        }
    }
    fun slide(i: Int) = "l%02d".format(java.util.Locale.ROOT, i)

    LaunchedEffect(plates, spin, still) {
        val from = BarbellArt.shown
        BarbellArt.shown = plates
        if (spin != spun[0]) {
            spun[0] = spin
            // Four thirds of a turn from where the plates are, slowing down.
            if (!still && plates > 0) { val at = bar.at; play((0..48).map { "t$plates%02d".format(java.util.Locale.ROOT, (at + it * 2) % BarbellTurn.STEPS) }) { 22L + it * it / 28L } }
        } else {
            bar.at = 0
            if (still || from >= plates) bar.show(slide(plates * 9)) else play((from * 9..plates * 9).map { slide(it) })
        }
        if (!still && plates > 0) bar.turn("$plates")
    }
    val label = tr("Barbell with {0} of 4 plates: {1} of {2} workouts this week", plates, done, target)
    val m = modifier
        .clickable(remember { MutableInteractionSource() }, indication = null) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); spin++ }
        .semantics { contentDescription = label }
    bar.Draw(m, ContentScale.FillWidth)
}
