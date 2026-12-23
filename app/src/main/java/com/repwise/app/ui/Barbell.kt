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

/** The loaded bar (assets/bar): empty, or 1 to 4 plates a side. Still pictures; used by the plate calculator. */
object BarbellArt {
    fun load(ctx: Context, name: String): ImageBitmap? = runCatching {
        ctx.assets.open("bar/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    }.getOrNull()

    /** On the light theme the metal is a little darker, so it stands out from the page. */
    val filter: ColorFilter? get() = if (ThemePrefs.isDark) null else {
        val c = 1.12f * 0.86f; val o = (0.5f - 0.5f * 1.12f) * 255f
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, o, 0f, c, 0f, 0f, o, 0f, 0f, c, 0f, o, 0f, 0f, 0f, 1f, 0f)))
    }
}

/** The bar loaded with plates. */
@Composable
fun BarbellPicture(name: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var img by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(name) { withContext(Dispatchers.IO) { BarbellArt.load(ctx, name) }?.let { img = it } }
    img?.let { Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, colorFilter = BarbellArt.filter) } ?: Box(modifier)
}
