package com.repwise.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.repwise.app.Celebration
import com.repwise.app.R
import com.repwise.app.engine.PersonalRecord
import com.repwise.app.engine.RealThing
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** What the plate says: grooves per muscle, the total, and that total as a real thing ("About one elephant"). */
data class PlateInfo(val grooves: List<Int>, val big: String, val unit: String, val thing: String?) {
    companion object {
        fun of(grooves: List<Int>, volumeKg: Double, sets: Int): PlateInfo {
            val lifted = volumeKg > 0
            return PlateInfo(grooves, if (lifted) java.text.NumberFormat.getIntegerInstance(java.util.Locale(com.repwise.app.engine.I18n.lang)).format(Math.round(Units.toDisplay(volumeKg))) else "$sets",
                if (lifted) Units.label else tr("sets"), if (lifted) RealThing.text(volumeKg) else null)
        }
    }
}

private fun picture(side: Int, draw: DrawScope.() -> Unit): Bitmap {
    val b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(b.asImageBitmap()), Size(side.toFloat(), side.toFloat()), draw)
    return b
}

private fun font(ctx: Context, id: Int): Typeface = runCatching { ResourcesCompat.getFont(ctx, id) }.getOrNull() ?: Typeface.DEFAULT_BOLD

private fun centre(c: Canvas, ctx: Context, p: PlateInfo, cx: Float, cy: Float, side: Float) {
    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER; typeface = font(ctx, R.font.barlow_condensed_700); textSize = side * .165f }
    while (t.measureText(p.big) > side * .36f && t.textSize > 8f) t.textSize *= .94f
    c.drawText(p.big, cx, cy + t.textSize * .28f, t)
    t.typeface = font(ctx, R.font.jakarta_700); t.textSize = side * .052f
    c.drawText(p.unit, cx, cy + side * .12f, t)
}

/** The whole plate on a share picture. */
internal fun drawPlate(c: Canvas, ctx: Context, p: PlateInfo, cx: Float, cy: Float, side: Float) {
    val b = picture(side.toInt()) { plateFace(p.grooves, null); plateRim() }
    c.drawBitmap(b, cx - side / 2, cy - side / 2, Paint(Paint.FILTER_BITMAP_FLAG))
    centre(c, ctx, p, cx, cy, side)
}

/** The plate as a small picture (widget, notification). */
fun plateBitmap(ctx: Context, grooves: List<Int>, big: String, small: String, side: Int): Bitmap =
    Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also { drawPlate(Canvas(it), ctx, PlateInfo(grooves, big, small, null), side / 2f, side / 2f, side.toFloat()) }

/**
 * A short moving card for Stories and Reels: your plate turns into place, or the old number breaks for a record.
 * Made on the phone; nothing is uploaded. No sound. Same card on iOS (ShareVideo.swift).
 */
object ShareVideo {
    private const val W = 1080
    private const val H = 1920
    private const val FPS = 24
    private const val FRAMES = 132

    private class Parts(val back: Bitmap, val face: Bitmap?, val top: Bitmap?, val old: Bitmap?, val new: Bitmap?)

    suspend fun make(ctx: Context, title: String, big: String, unit: String, line: String, user: String?, plate: PlateInfo, record: PersonalRecord?): File? = withContext(Dispatchers.Default) {
        val back = backdrop(ctx, title, big, unit, line, user)
        val parts = if (record != null) {
            fun num(t: String, colors: IntArray, stops: FloatArray?) = Bitmap.createBitmap(900, 780, Bitmap.Config.ARGB_8888).also { b ->
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font(ctx, R.font.barlow_condensed_700); textAlign = Paint.Align.CENTER; textSize = 570f }
                while (p.measureText(t) > 880f) p.textSize *= .94f
                val base = 390f + p.textSize * .35f
                p.shader = LinearGradient(0f, base - p.textSize * .75f, 0f, base, colors, stops, Shader.TileMode.CLAMP)
                Canvas(b).drawText(t, 450f, base, p)
            }
            Parts(back, null, null, num(Units.num(record.previous), intArrayOf(0xFFC9C9D2.toInt(), 0xFF777883.toInt(), 0xFFBCBCC6.toInt(), 0xFF50515B.toInt()), floatArrayOf(0f, .45f, .55f, 1f)),
                num(Units.num(record.value), intArrayOf(0xFFF79A45.toInt(), 0xFFE2452C.toInt(), 0xFFAA3847.toInt()), null))
        } else Parts(back, picture(870) { plateFace(plate.grooves, null) }, picture(870) { plateRim() }.also { centre(Canvas(it), ctx, plate, 435f, 435f, 870f) }, null, null)
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "ironcue.mp4")
        runCatching { write(f, FRAMES) { c, i -> c.drawBitmap(parts.back, 0f, 0f, null); draw(c, parts, i.toFloat() / FPS) } }.fold({ f }, { f.delete(); null })
    }

    /** The slab of iron playing by itself: the metal runs in, the crust breaks, or the steel is polished. */
    internal suspend fun slab(ctx: Context, content: SlabContent): File? = withContext(Dispatchers.Default) {
        val f = File(File(ctx.cacheDir, "share").apply { mkdirs() }, "ironcue.mp4")
        runCatching {
            val art = Slab.build(ctx, content, 360f, 640f, 3f, 24f, 48f)
            val fx = SlabFx(content.win.kind, false).apply { play(art) }
            write(f, FRAMES) { c, _ -> fx.step(1f / FPS, art); fx.draw(c, art) }
        }.fold({ f }, { f.delete(); null })
    }

    private fun write(f: File, frames: Int, paint: (Canvas, Int) -> Unit) {
        val format = MediaFormat.createVideoFormat("video/avc", W, H).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 8_000_000); setInteger(MediaFormat.KEY_FRAME_RATE, FPS); setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType("video/avc")
        var muxer: MediaMuxer? = null
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = codec.createInputSurface()
            codec.start()
            val mux = MediaMuxer(f.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).also { muxer = it }
            val info = MediaCodec.BufferInfo()
            var track = -1; var out = 0L; var last = false
            fun drain(end: Boolean) {
                var idle = 0
                while (!last) {
                    val i = codec.dequeueOutputBuffer(info, if (end) 100_000L else 0L)
                    if (i == MediaCodec.INFO_TRY_AGAIN_LATER) { if (!end) return; check(++idle < 50) { "encoder stopped" }; continue }
                    if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = mux.addTrack(codec.outputFormat); mux.start(); continue }
                    if (i < 0) continue
                    val b = codec.getOutputBuffer(i)
                    if (b != null && info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && track >= 0) {
                        // The surface stamps real time; the clip needs an even beat.
                        info.presentationTimeUs = out * 1_000_000L / FPS; out++
                        b.position(info.offset); b.limit(info.offset + info.size)
                        mux.writeSampleData(track, b, info)
                    }
                    last = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    codec.releaseOutputBuffer(i, false)
                }
            }
            for (i in 0 until frames) {
                val c = surface.lockHardwareCanvas()
                try { paint(c, i) } finally { surface.unlockCanvasAndPost(c) }
                drain(false)
            }
            codec.signalEndOfInputStream()
            drain(true)
            surface.release()
            check(out > frames / 2) { "no picture" }
            mux.stop()
        } finally {
            runCatching { codec.stop() }; codec.release(); runCatching { muxer?.release() }
        }
    }

    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    private fun draw(c: Canvas, p: Parts, t: Float) {
        if (p.face != null && p.top != null) {
            val left = (1 - min(1f, t / 3)).pow(3)
            c.save(); c.translate(W / 2f, 850f)
            c.save(); c.rotate(-left * 900f); c.drawBitmap(p.face, -435f, -435f, smooth); c.restore()
            c.drawBitmap(p.top, -435f, -435f, smooth)
            c.restore()
            return
        }
        val old = p.old ?: return; val new = p.new ?: return
        val x = W / 2f - 450; val y = 460f; val hit = 1.1f
        if (t < hit) { c.drawBitmap(old, x + if (t > hit - .2f) sin(t * 90) * 10 else 0f, y, smooth); return }
        val drop = min(1f, (t - hit - .4f) / .5f)
        if (drop > 0) c.drawBitmap(new, x, y - (1 - drop * drop) * 1250f, smooth)
        if (t >= hit + 1.6f) return
        val dice = Dice(77); val w = 900f / 7; val h = 780f / 4
        for (r in 0 until 4) for (k in 0 until 7) for (half in 0 until 2) {
            val ax = x + w * k; val ay = y + h * r
            val dx = (dice.next() - .5f) * 520; val spin = (dice.next() - .5f) * 195; val u = max(0f, t - hit - dice.next() * .12f)
            c.save()
            c.translate(dx * u, -180 * u + 1900 * u * u); c.rotate(spin * u, ax + w / 2, ay + h / 2)
            c.clipPath(Path().apply { if (half == 0) { moveTo(ax, ay); lineTo(ax + w, ay); lineTo(ax, ay + h) } else { moveTo(ax + w, ay); lineTo(ax + w, ay + h); lineTo(ax, ay + h) }; close() })
            c.drawBitmap(old, x, y, smooth)
            c.restore()
        }
    }

    /** Everything that doesn't move. */
    private fun backdrop(ctx: Context, title: String, big: String, unit: String, line: String, user: String?): Bitmap {
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(0xFF1D090E.toInt())
        c.drawPaint(Paint().apply { shader = RadialGradient(W / 2f, H * .42f, 990f, intArrayOf(0xFF8C2435.toInt(), 0xBF3A0F1A.toInt(), 0x003A0F1A), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP) })
        val heavy = font(ctx, R.font.jakarta_800); val bold = font(ctx, R.font.jakarta_700); val num = font(ctx, R.font.barlow_condensed_700)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        fun fit(t: String, width: Float): String { var s = t; while (s.length > 1 && p.measureText(s) > width) s = s.dropLast(2).trimEnd() + "…"; return s }
        p.typeface = heavy; p.textSize = 57f; c.drawText("Ironcue", 84f, 230f, p)
        if (user != null) { p.typeface = bold; p.textSize = 42f; val t = fit("@$user", 480f); c.drawText(t, W - 84f - p.measureText(t), 230f, p) }
        p.typeface = bold; p.textSize = 60f; c.drawText(fit(title, W - 168f), 84f, 1450f, p)
        p.typeface = num; p.textSize = 240f; while (p.measureText(big) > W - 330f) p.textSize *= .94f
        c.drawText(big, 84f, 1650f, p); val x = 84f + p.measureText(big) + 24f
        p.textSize = 90f; c.drawText(unit, x, 1650f, p)
        p.typeface = bold; p.textSize = 42f; c.drawText(fit(line, W - 168f), 84f, 1730f, p)
        p.typeface = font(ctx, R.font.jakarta_400); p.textSize = 39f; p.color = 0xFFF0CDD3.toInt(); c.drawText("ironcue.app", 84f, 1786f, p)
        return b
    }

    fun share(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, tr("Share video")))
    }
}

/** "Share video": makes the clip, then opens the share sheet. */
@Composable
fun ShareVideoButton(c: Celebration, plate: PlateInfo, record: PersonalRecord?, user: String?) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    androidx.compose.material3.Button(
        onClick = {
            if (!busy) {
                busy = true
                scope.launch {
                    val f = ShareVideo.make(ctx, record?.name ?: c.share.title, record?.let { Units.num(it.value) } ?: plate.big, if (record == null) plate.unit else Units.label,
                        record?.let { tr("{0} more than your best", Units.w(it.value - it.previous)) } ?: listOfNotNull(plate.thing, c.share.subtitle).joinToString(" · "), user, plate, record)
                    busy = false
                    if (f != null) ShareVideo.share(ctx, f) else failed = true
                }
            }
        },
        shape = RoundedCornerShape(18.dp), colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Brand.Line, contentColor = Brand.Ink), modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Brand.Ink, strokeWidth = 2.dp)
            Text(if (busy) tr("Making your video…") else tr("Share video"), fontWeight = FontWeight.Bold)
        }
    }
    if (failed) AlertDialog(onDismissRequest = { failed = false }, title = null, text = { Text(tr("Couldn't make the video. Try again, or share the image.")) }, confirmButton = { TextButton(onClick = { failed = false }) { Text(tr("OK")) } })
}
