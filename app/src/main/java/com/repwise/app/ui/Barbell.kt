package com.repwise.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The 3D barbell, pre-rendered (assets/bar): l00…l36 slide four plates on, sPNN turn P plates by a third. */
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

/** One still picture of the barbell. */
@Composable
fun BarbellPicture(name: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var img by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(name) { img = withContext(Dispatchers.IO) { BarbellArt.load(ctx, name) } }
    img?.let { Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, colorFilter = BarbellArt.filter) }
        ?: androidx.compose.foundation.layout.Box(modifier)
}

/** Home: each workout this week slides a plate onto the bar; a met goal fills it. Tap to spin the plates. */
@Composable
fun BarbellHero(done: Int, target: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val off = motionOff()
    val plates = PlateCount.on(done, target)
    var img by remember { mutableStateOf<ImageBitmap?>(null) }
    var spin by remember { mutableIntStateOf(0) }

    suspend fun show(name: String) { withContext(Dispatchers.IO) { BarbellArt.load(ctx, name) }?.let { img = it } }
    /** Plays pictures at about 30 a second; a slow phone skips some instead of lagging. */
    suspend fun play(names: List<String>, stepMs: (Int) -> Long = { 33L }) {
        var due = System.currentTimeMillis(); var i = 0
        while (i < names.size) {
            show(names[i])
            due += stepMs(i)
            val wait = due - System.currentTimeMillis()
            if (wait > 0) delay(wait) else while (due < System.currentTimeMillis() && i < names.size - 2) { i++; due += stepMs(i) }
            i++
        }
    }
    fun rest(p: Int) = "l%02d".format(java.util.Locale.ROOT, p * 9)

    LaunchedEffect(plates) {
        val from = BarbellArt.shown
        if (off || from >= plates) show(rest(plates)) else play((from * 9..plates * 9).map { "l%02d".format(java.util.Locale.ROOT, it) })
        BarbellArt.shown = plates
    }
    LaunchedEffect(spin) {
        if (spin == 0 || plates == 0 || off) return@LaunchedEffect
        // Four thirds of a turn, slowing down.
        play((0..48).map { "s$plates%02d".format(java.util.Locale.ROOT, it % 12) }) { 22L + it * it / 28L }
        show(rest(plates))
    }
    val label = tr("Barbell with {0} of 4 plates: {1} of {2} workouts this week", plates, done, target)
    val m = modifier
        .clickable(remember { MutableInteractionSource() }, indication = null) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); spin++ }
        .semantics { contentDescription = label }
    img?.let { Image(it, contentDescription = null, modifier = m, contentScale = ContentScale.FillWidth, colorFilter = BarbellArt.filter) }
        ?: androidx.compose.foundation.layout.Box(m)
}
