package com.repwise.app.ui

import android.graphics.RectF
import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.repwise.app.R
import com.repwise.app.engine.BestLift
import com.repwise.app.engine.EarnedBadge
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin

/** Medal colours by tier: bronze, silver, gold, blue, purple, black, emerald. */
val BADGE_TIERS = longArrayOf(0xFFC2742F, 0xFF8A94A6, 0xFFD4A20B, 0xFF2563EB, 0xFF7C3AED, 0xFF1F2937, 0xFF059669)

fun tierColor(tier: Int): Int = BADGE_TIERS[tier.coerceIn(0, BADGE_TIERS.size - 1)].toInt()

/** Pointy-top hexagon, the shape of the Ironcue mark. */
fun hexPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
    for (i in 0 until 6) {
        val a = Math.toRadians(60.0 * i)
        val x = cx + r * sin(a).toFloat()
        val y = cy - r * cos(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

const val SHARE_URL = "https://ironcue.app"

/** A small QR code to ironcue.app on a white rounded tile (for share images). */
fun drawShareQr(c: Canvas, left: Float, top: Float, size: Int) {
    runCatching {
        val pad = size * 0.08f
        val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        c.drawRoundRect(android.graphics.RectF(left, top, left + size, top + size), size * 0.12f, size * 0.12f, tile)
        val inner = (size - 2 * pad).toInt()
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(SHARE_URL, com.google.zxing.BarcodeFormat.QR_CODE, inner, inner,
            mapOf(com.google.zxing.EncodeHintType.MARGIN to 0))
        val dot = Paint().apply { color = 0xFF0F172A.toInt() }
        val sx = inner.toFloat() / m.width
        val sy = inner.toFloat() / m.height
        for (y in 0 until m.height) for (x in 0 until m.width) {
            if (m.get(x, y)) c.drawRect(left + pad + x * sx, top + pad + y * sy, left + pad + (x + 1) * sx, top + pad + (y + 1) * sy, dot)
        }
    }
}

/**
 * Story-sized (1080 × 1920) cards for a badge or a personal record. They go through the normal share
 * sheet, so people can post them to Instagram, Facebook, WhatsApp, X or anywhere else.
 */
object ShareCards {
    private const val W = 1080
    private const val H = 1920

    private class Kit(val canvas: Canvas, val bmp: Bitmap, val heavy: Typeface, val regular: Typeface, val numbers: Typeface)

    private fun begin(context: Context, from: Int = 0xFFE5405A.toInt(), to: Int = 0xFF9A1A30.toInt()): Kit {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint().apply { shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), from, to, Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bg)
        fun font(id: Int) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val kit = Kit(c, bmp, font(R.font.jakarta_800), font(R.font.jakarta_400), font(R.font.barlow_condensed_700))
        // Header: mark + wordmark.
        ContextCompat.getDrawable(context, R.drawable.ic_mark)?.let { d -> d.setBounds(80, 110, 200, 230); d.draw(c) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; typeface = kit.heavy; textSize = 58f }
        c.drawText("Iron", 222f, 192f, p)
        val iron = p.measureText("Iron")
        p.color = 0xFFFFD5DB.toInt()
        c.drawText("cue", 222f + iron, 192f, p)
        return kit
    }

    private fun centered(k: Kit, text: String, y: Float, size: Float, face: Typeface, color: Int = android.graphics.Color.WHITE, maxWidth: Float = W - 160f) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; typeface = face; textSize = size; textAlign = Paint.Align.CENTER }
        while (p.measureText(text) > maxWidth && p.textSize > 24f) p.textSize -= 2f
        k.canvas.drawText(text, W / 2f, y, p)
    }

    /** Word-wraps [text] centred, at most [lines] lines. Returns the y after the last line. */
    private fun paragraph(k: Kit, text: String, top: Float, size: Float, color: Int, lines: Int = 3): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; typeface = k.regular; textSize = size; textAlign = Paint.Align.CENTER }
        val out = mutableListOf<String>()
        var line = ""
        for (word in text.split(" ")) {
            val next = if (line.isEmpty()) word else "$line $word"
            if (p.measureText(next) > W - 200f && line.isNotEmpty()) { out += line; line = word } else line = next
        }
        if (line.isNotEmpty()) out += line
        var y = top
        out.take(lines).forEach { k.canvas.drawText(it, W / 2f, y, p); y += size * 1.35f }
        return y
    }

    private fun footer(k: Kit) {
        centered(k, "ironcue.app", H - 120f, 40f, k.heavy, 0xFFFFE3E8.toInt())
        drawShareQr(k.canvas, W - 80f - 170f, H - 80f - 170f, 170)
    }

    private fun dateText(ms: Long) = DateFormat.getDateInstance(DateFormat.LONG).format(Date(ms))

    fun badge(context: Context, b: EarnedBadge): Bitmap {
        val k = begin(context)
        val c = k.canvas
        val cx = W / 2f
        val cy = 760f
        // Soft halo, then the plate.
        c.drawCircle(cx, cy, 340f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF })
        BarbellArt.load(context, "med")?.asAndroidBitmap()?.let { m ->
            val w = m.width / 5; val x = w * b.def.tier.coerceIn(0, 4)
            c.drawBitmap(m, android.graphics.Rect(x, 0, x + w, m.height), RectF(cx - 330f, cy - 330f, cx + 330f, cy + 330f), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        centered(k, b.def.medal(), cy + 45f, 150f, k.numbers, maxWidth = 210f)
        centered(k, tr("BADGE EARNED"), 1180f, 40f, k.heavy, 0xFFFFD5DB.toInt())
        centered(k, b.def.title(), 1290f, 92f, k.heavy)
        val y = paragraph(k, b.def.description(), 1390f, 46f, 0xFFFFECEF.toInt())
        centered(k, dateText(b.earnedAt), y + 40f, 40f, k.regular, 0xFFFFD5DB.toInt())
        footer(k)
        return k.bmp
    }

    /** Your lifter card, to share. */
    fun lifter(context: Context, name: String, username: String, level: Int, program: String?, lifts: List<Pair<String, String>>): Bitmap {
        val k = begin(context, 0xFF5A1626.toInt(), 0xFF16090D.toInt())
        BarbellArt.load(context, "face")?.asAndroidBitmap()?.let { m ->
            k.canvas.drawBitmap(m, null, RectF(300f, 300f, 300f + 1180f, 300f + 1180f * m.height / m.width), Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 150 })
        }
        centered(k, tr("Level {0}", level), 560f, 64f, k.heavy, 0xFFFFD5DB.toInt())
        centered(k, name, 740f, 130f, k.heavy)
        centered(k, "@$username" + (program?.let { " · $it" } ?: ""), 830f, 46f, k.regular, 0xFFFFECEF.toInt())
        var y = 1080f
        lifts.take(3).forEach { (n, w) -> centered(k, n, y, 46f, k.regular, 0xFFFFECEF.toInt()); centered(k, w, y + 100f, 110f, k.numbers); y += 210f }
        footer(k)
        return k.bmp
    }

    fun record(context: Context, r: BestLift): Bitmap {
        val k = begin(context, 0xFF5A1626.toInt(), 0xFF16090D.toInt())
        BarbellArt.load(context, "face")?.asAndroidBitmap()?.let { m -> k.canvas.drawBitmap(m, null, RectF(-60f, 190f, 1140f, 190f + 1200f * m.height / m.width), Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 110 }) }
        centered(k, tr("PERSONAL RECORD"), 520f, 46f, k.heavy, 0xFFFFD5DB.toInt())
        centered(k, r.name, 650f, 96f, k.heavy)
        val main = if (r.bodyweightOnly) tr("{0} reps", r.reps) else "${Units.num(r.weightKg)} ${Units.label} × ${r.reps}"
        centered(k, main, 960f, 230f, k.numbers, maxWidth = W - 120f)
        if (!r.bodyweightOnly && r.reps > 1) {
            centered(k, tr("Estimated max {0}", Units.w(r.bestMaxKg)), 1100f, 56f, k.regular, 0xFFFFECEF.toInt())
        }
        centered(k, dateText(r.at), 1220f, 40f, k.regular, 0xFFFFD5DB.toInt())
        centered(k, tr("Planned by my coach in Ironcue"), 1500f, 44f, k.regular, 0xFFFFE3E8.toInt())
        footer(k)
        return k.bmp
    }

    /** "My week": this week's muscle shape over last week and the target (the Sunday recap). */
    fun week(context: Context, now: List<Float>, last: List<Float>, target: List<Float>, sets: Int): Bitmap {
        val k = begin(context)
        val c = k.canvas
        centered(k, tr("MY WEEK"), 470f, 46f, k.heavy, 0xFFFFD5DB.toInt())
        centered(k, tr("{0} sets", sets), 590f, 110f, k.numbers)
        val cx = W / 2f; val cy = 1030f; val r = 330f
        val n = com.repwise.app.engine.Radar.axes.size
        fun pt(i: Int, v: Float): Pair<Float, Float> {
            val a = -Math.PI / 2 + i * 2 * Math.PI / n
            return (cx + r * v * kotlin.math.cos(a)).toFloat() to (cy + r * v * kotlin.math.sin(a)).toFloat()
        }
        fun path(vs: List<Float>) = android.graphics.Path().apply {
            vs.forEachIndexed { i, v -> val (x, y) = pt(i, v.coerceIn(0f, 1f)); if (i == 0) moveTo(x, y) else lineTo(x, y) }; close()
        }
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF; style = Paint.Style.STROKE; strokeWidth = 3f }
        listOf(0.33f, 0.66f, 1f).forEach { c.drawPath(path(List(n) { _ -> it }), grid) }
        for (i in 0 until n) { val (x, y) = pt(i, 1f); c.drawLine(cx, cy, x, y, grid) }
        c.drawPath(path(target), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt(); style = Paint.Style.STROKE; strokeWidth = 4f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(18f, 14f), 0f)
        })
        c.drawPath(path(last), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF9A8D4.toInt(); style = Paint.Style.STROKE; strokeWidth = 6f })
        c.drawPath(path(now), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF; style = Paint.Style.FILL })
        c.drawPath(path(now), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 8f; strokeJoin = Paint.Join.ROUND })
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; typeface = k.heavy; textSize = 40f }
        com.repwise.app.engine.Radar.axes.forEachIndexed { i, g ->
            val (x, y) = pt(i, 1.2f)
            lp.textAlign = when { kotlin.math.abs(x - cx) < 4 -> Paint.Align.CENTER; x > cx -> Paint.Align.LEFT; else -> Paint.Align.RIGHT }
            c.drawText(g.label, x, y + 14f, lp)
        }
        centered(k, tr("White: this week · pink: last week · dashed: target"), 1530f, 38f, k.regular, 0xFFFFE3E8.toInt())
        footer(k)
        return k.bmp
    }

    /** Opens the share sheet with the card. */
    fun share(context: Context, bmp: Bitmap, fileName: String, chooserTitle: String) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, tr("Tracked with Ironcue · ironcue.app"))
            // Lets the app picked in the chooser (Instagram, WhatsApp…) read the picture.
            clipData = android.content.ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    /**
     * "Share your week" (3D-8): the week's numbers on the dark card with your body (a picture of the 3D view) and,
     * for "Body + lifts" / "Just numbers", the week's best lifts.
     */
    fun week(context: Context, body: Bitmap?, dateLine: String, workouts: Int, workoutsLabel: String, lifted: String, liftedLabel: String,
             lifts: List<String>, showBody: Boolean): Bitmap {
        val k = begin(context, 0xFF1D2027.toInt(), 0xFF0E0F11.toInt())
        val grey = 0xFFA3A7AF.toInt()
        centered(k, dateLine, 380f, 42f, k.heavy, grey)
        val big = if (showBody) 150f else 230f
        centered(k, "$workouts", 380f + big + 20f, big, k.numbers)
        centered(k, workoutsLabel, 380f + big + 90f, 44f, k.regular, grey)
        centered(k, lifted, 380f + big * 2 + 120f, big * 0.8f, k.numbers)
        centered(k, liftedLabel, 380f + big * 2 + 185f, 44f, k.regular, grey)
        var y = 380f + big * 2 + 270f
        if (!showBody || lifts.isNotEmpty()) lifts.take(3).forEach { centered(k, "★ $it", y, 46f, k.regular); y += 70f }
        if (showBody && body != null) {
            // Fit the body into the space left above the footer, keeping its shape.
            val top = y + 10f; val bottom = H - 200f
            val h = (bottom - top).coerceAtLeast(200f); val scale = minOf(h / body.height, (W - 160f) / body.width)
            val w = body.width * scale; val left = (W - w) / 2f
            k.canvas.drawBitmap(body, null, android.graphics.RectF(left, top, left + w, top + body.height * scale), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        footer(k)
        return k.bmp
    }

    /** "Trained together": who you trained with live, and the workout. */
    fun together(context: Context, names: List<String>, title: String, subtitle: String): Bitmap {
        val k = begin(context)
        centered(k, tr("TRAINED TOGETHER"), 620f, 46f, k.heavy, 0xFFFFD5DB.toInt())
        centered(k, (listOf(tr("Me")) + names.take(5)).joinToString(" + "), 760f, 84f, k.heavy)
        centered(k, title.take(40), 880f, 56f, k.regular)
        centered(k, subtitle, 970f, 50f, k.numbers, 0xFFFFE3E8.toInt())
        paragraph(k, tr("Training live with friends on Ironcue, wherever we are."), 1150f, 40f, 0xFFFFE3E8.toInt())
        footer(k)
        return k.bmp
    }

    fun shareTogether(context: Context, names: List<String>, title: String, subtitle: String) =
        share(context, together(context, names, title, subtitle), "ironcue-together.png", tr("Share"))

    fun shareBadge(context: Context, b: EarnedBadge) = share(context, badge(context, b), "ironcue-badge.png", tr("Share badge"))
    fun shareLifter(context: Context, name: String, username: String, level: Int, program: String?, lifts: List<Pair<String, String>>) =
        share(context, lifter(context, name, username, level, program, lifts), "ironcue-card.png", tr("Share card"))
    fun shareRecord(context: Context, r: BestLift) = share(context, record(context, r), "ironcue-record.png", tr("Share record"))
}
