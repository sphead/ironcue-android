package com.repwise.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.repwise.app.engine.BodyMaps
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Flat pictures of our own two bodies (front and back), a base and one layer per muscle group that takes your colour. */
private object ThumbArt {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()
    fun cached(name: String) = cache[name]
    fun load(ctx: Context, name: String): ImageBitmap? = cache[name] ?: runCatching { ctx.assets.open("bodythumb/$name.webp").use { BitmapFactory.decodeStream(it).asImageBitmap() } }.getOrNull()?.also { cache[name] = it }
}

/** Front and back side by side with muscles coloured in: light = helps or a few sets, full = the main muscles. */
@Composable
fun BodyThumb(heat: Map<String, Double>, female: Boolean, modifier: Modifier = Modifier, fixed: Map<String, Color> = emptyMap(), label: String = tr("Muscles worked")) {
    val ctx = LocalContext.current
    val x = if (female) "f" else "m"
    val names = remember(heat, fixed, female) { listOf("${x}_base") + (heat.filterValues { it > 0 }.keys + fixed.keys).filter { it in BodyMaps.groups }.map { "${x}_$it" } }
    var ready by remember(names) { mutableStateOf(names.all { ThumbArt.cached(it) != null }) }
    LaunchedEffect(names) { if (!ready) { withContext(Dispatchers.IO) { names.forEach { ThumbArt.load(ctx, it) } }; ready = true } }
    val accent = BodyMaps.RGB.of(Brand.Blue.toArgb())
    Canvas(modifier.aspectRatio(500f / 454f, matchHeightConstraintsFirst = false).semantics { contentDescription = label }) {
        if (!ready) return@Canvas
        val dst = IntSize(size.width.toInt(), size.height.toInt())
        names.forEach { n ->
            val img = ThumbArt.cached(n) ?: return@forEach
            val g = n.substring(2)
            val tint = if (g == "base") null else {
                val c = fixed[g] ?: BodyMaps.shade(accent, heat[g] ?: 0.0).let { Color(it.r.toFloat(), it.g.toFloat(), it.b.toFloat()) }
                ColorFilter.tint(c, BlendMode.Modulate)
            }
            drawImage(img, dstOffset = IntOffset.Zero, dstSize = dst, colorFilter = tint, filterQuality = FilterQuality.Medium)
        }
    }
}

/** Colours for a list of exercises: main muscles full, helpers light. */
fun heatOf(exercises: List<com.repwise.app.engine.ExerciseInfo>): Map<String, Double> {
    val m = HashMap<String, Double>()
    exercises.forEach { ex -> val (main, help) = BodyMaps.works(ex); main.forEach { m[it] = 1.0 }; help.forEach { m[it] = maxOf(m[it] ?: 0.0, 0.3) } }
    return m
}

/** Colours for a post's "sets per muscle" (keys like "chest", "biceps"). */
fun heatOfMuscles(muscles: List<Pair<String, Int>>): Map<String, Double> {
    val top = muscles.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: return emptyMap()
    val m = HashMap<String, Double>()
    muscles.forEach { (k, n) ->
        val groups = runCatching { com.repwise.app.engine.MuscleWeek.bodyGroups(com.repwise.app.model.Muscle.valueOf(k.uppercase())) }.getOrNull() ?: when (k.lowercase()) {
            "legs" -> listOf("legs", "legsback"); "arms" -> listOf("arms", "armsback"); "back" -> listOf("back", "upperback"); else -> listOf(k.lowercase())
        }
        groups.filter { it in BodyMaps.groups }.forEach { g -> m[g] = maxOf(m[g] ?: 0.0, 0.35 + 0.65 * n / top) }
    }
    return m
}
