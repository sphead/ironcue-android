package com.repwise.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.PowerManager
import android.util.LruCache
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.repwise.app.engine.I18n
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.ThemePrefs

/**
 * Our own exercise pictures and videos (assets/exercise, one dark and one light version of each):
 * ex_barbell_bench_press_d.mp4 / _l.mp4 (one rep, loops, no sound) and _d.webp / _l.webp (small still for lists).
 */
internal object ExerciseMedia {
    private val thumbs = LruCache<String, ImageBitmap>(160)

    private fun file(name: String, dark: Boolean, ext: String) =
        "exercise/${exerciseClipName(I18n.english(name))}_${if (dark) "d" else "l"}.$ext"

    fun thumb(context: Context, name: String, dark: Boolean): ImageBitmap? {
        val f = file(name, dark, "webp")
        thumbs.get(f)?.let { return it }
        val bmp = runCatching { context.assets.open(f).use { BitmapFactory.decodeStream(it) } }.getOrNull()?.asImageBitmap() ?: return null
        thumbs.put(f, bmp)
        return bmp
    }

    /** The video's place in the app, or null for exercises people added themselves. */
    fun video(context: Context, name: String, dark: Boolean): String? =
        file(name, dark, "mp4").takeIf { f -> runCatching { context.assets.openFd(f).close() }.isSuccess }
}

/** Small picture of the exercise; your own exercises get their first letter instead. */
@Composable
fun ExerciseThumb(name: String, size: Dp = 44.dp, dark: Boolean = ThemePrefs.isDark) {
    val context = LocalContext.current
    val img = remember(name, dark) { ExerciseMedia.thumb(context, name, dark) }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.25f)).background(if (dark) Color(0xFF202126) else Color(0xFFEEEEF1)),
        contentAlignment = Alignment.Center,
    ) {
        if (img != null) Image(img, contentDescription = null, modifier = Modifier.fillMaxSize())
        else Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = Brand.Muted)
    }
}

/** True when this exercise has one of our videos. */
@Composable
fun hasExerciseVideo(name: String): Boolean {
    val context = LocalContext.current
    return remember(name) { ExerciseMedia.video(context, name, true) != null }
}

/**
 * The exercise's video: one rep that loops, no sound. It plays only while it is on screen and the app is open;
 * with reduced motion or Battery Saver it is a still picture of the movement. Shows nothing for your own exercises.
 */
@Composable
fun ExerciseVideo(name: String, modifier: Modifier = Modifier, dark: Boolean = ThemePrefs.isDark) {
    val context = LocalContext.current
    val file = remember(name, dark) { ExerciseMedia.video(context, name, dark) } ?: return
    val still = motionOff() || remember { (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true }
    val label = tr("Demonstration of {0}", name)
    var seen by remember(file) { mutableStateOf(false) }
    Box(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(if (dark) Color(0xFF101216) else Color(0xFFF3F4F6))
            .onGloballyPositioned { c -> val b = c.boundsInWindow(); seen = b.height > c.size.height * 0.15f && b.width > 0f }
            .semantics { contentDescription = label },
    ) {
        key(file, still) {
            val player = remember { LoopPlayer(context.applicationContext, file, still) }
            val owner = LocalLifecycleOwner.current
            DisposableEffect(owner) {
                val o = LifecycleEventObserver { _, e ->
                    if (e == Lifecycle.Event.ON_RESUME) player.open(true) else if (e == Lifecycle.Event.ON_PAUSE) player.open(false)
                }
                owner.lifecycle.addObserver(o)
                onDispose { owner.lifecycle.removeObserver(o); player.close() }
            }
            AndroidView(
                factory = { TextureView(it).apply { isOpaque = false; surfaceTextureListener = player } },
                update = { player.visible(seen) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Plays one file from the app on a TextureView. Everything runs on the main thread; every failure leaves the plain tile. */
private class LoopPlayer(private val context: Context, private val file: String, private val still: Boolean) : TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var ready = false
    private var seen = false
    private var resumed = true

    fun visible(v: Boolean) { if (seen != v) { seen = v; sync() } }
    fun open(v: Boolean) { if (resumed != v) { resumed = v; sync() } }

    private fun sync() {
        val p = player ?: return
        if (!ready || still) return
        runCatching { if (seen && resumed) { if (!p.isPlaying) p.start() } else if (p.isPlaying) p.pause() }
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
        close()
        val s = Surface(st); surface = s
        val p = MediaPlayer(); player = p
        runCatching {
            context.assets.openFd(file).use { p.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            p.setSurface(s)
            p.setVolume(0f, 0f)
            p.isLooping = !still
            p.setOnErrorListener { _, _, _ -> close(); true }
            p.setOnPreparedListener {
                if (player !== p) return@setOnPreparedListener
                ready = true
                if (still) runCatching { p.seekTo((p.duration / 2).toLong(), MediaPlayer.SEEK_CLOSEST) } else sync()
            }
            p.prepareAsync()
        }.onFailure { close() }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { close(); return true }

    fun close() {
        ready = false
        player?.let { p -> runCatching { p.setSurface(null) }; runCatching { p.release() } }
        player = null
        surface?.release(); surface = null
    }
}
