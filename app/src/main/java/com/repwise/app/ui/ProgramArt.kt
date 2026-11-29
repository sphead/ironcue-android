package com.repwise.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.repwise.app.engine.ProgramArt

/** Card colors per program: background, ink, accent. Original illustrations, drawn in code. Same as iOS ProgramArt.swift. */
data class ArtColors(val bg: Color, val ink: Color, val accent: Color)

fun artColors(a: ProgramArt): ArtColors = when (a) {
    ProgramArt.FIRST_STEPS -> ArtColors(Color(0xFFC0DD97), Color(0xFF27500A), Color(0xFF3B6D11))
    ProgramArt.STRENGTH -> ArtColors(Color(0xFFB5D4F4), Color(0xFF0C447C), Color(0xFF185FA5))
    ProgramArt.PUSH_PULL_LEGS -> ArtColors(Color(0xFFCECBF6), Color(0xFF3C3489), Color(0xFF534AB7))
    ProgramArt.UPPER_LOWER -> ArtColors(Color(0xFFD3D1C7), Color(0xFF444441), Color(0xFF5F5E5A))
    ProgramArt.GLUTES -> ArtColors(Color(0xFFF4C0D1), Color(0xFF72243E), Color(0xFFED93B1))
    ProgramArt.LEAN -> ArtColors(Color(0xFFF5C4B3), Color(0xFF712B13), Color(0xFFD85A30))
    ProgramArt.DUMBBELLS -> ArtColors(Color(0xFF9FE1CB), Color(0xFF085041), Color(0xFF0F6E56))
    ProgramArt.BUSY -> ArtColors(Color(0xFFFAC775), Color(0xFF633806), Color(0xFF854F0B))
    ProgramArt.ARMS -> ArtColors(Color(0xFFF7C1C1), Color(0xFF791F1F), Color(0xFFA32D2D))
    ProgramArt.COMEBACK -> ArtColors(Color(0xFFFAEEDA), Color(0xFF633806), Color(0xFFEF9F27))
}

/** The drawing only (transparent background), on a 140 × 80 grid scaled to fit. */
@Composable
fun ProgramArtwork(art: ProgramArt, modifier: Modifier = Modifier) {
    val c = artColors(art)
    Canvas(modifier.aspectRatio(140f / 80f)) {
        val k = size.width / 140f
        val g = Grid(this, k, c.ink)
        when (art) {
            ProgramArt.FIRST_STEPS -> {
                g.oval(22f, 62f, 6f, 9f); g.oval(38f, 48f, 6f, 9f)
                g.oval(54f, 58f, 6f, 9f, alpha = 0.5f); g.oval(70f, 42f, 6f, 9f, alpha = 0.5f)
                g.line(92f, 30f, 128f, 30f); g.rect(88f, 20f, 8f, 20f); g.rect(124f, 20f, 8f, 20f)
            }
            ProgramArt.STRENGTH -> {
                g.line(10f, 44f, 130f, 44f)
                g.rect(22f, 18f, 10f, 52f); g.rect(34f, 26f, 8f, 36f); g.rect(108f, 18f, 10f, 52f); g.rect(98f, 26f, 8f, 36f)
            }
            ProgramArt.PUSH_PULL_LEGS -> {
                val w = 5f
                g.line(18f, 40f, 42f, 40f, w); g.poly(listOf(34f to 30f, 44f to 40f, 34f to 50f), w)
                g.line(82f, 40f, 58f, 40f, w); g.poly(listOf(66f to 30f, 56f to 40f, 66f to 50f), w)
                g.line(110f, 18f, 110f, 58f, w); g.poly(listOf(100f to 48f, 110f to 58f, 120f to 48f), w)
            }
            ProgramArt.UPPER_LOWER -> {
                g.rect(20f, 8f, 70f, 30f, r = 5f)
                g.rectStroke(20f, 42f, 70f, 30f, r = 5f)
                g.circle(114f, 40f, 17f)
                g.text("12", 114f, 45.5f, 15f, Color(0xFFF1EFE8))
            }
            ProgramArt.GLUTES -> {
                g.rect(22f, 52f, 96f, 8f, r = 3f); g.line(34f, 60f, 34f, 74f); g.line(106f, 60f, 106f, 74f)
                g.line(14f, 32f, 126f, 32f)
                g.circle(26f, 32f, 13f, c.accent); g.circle(114f, 32f, 13f, c.accent)
                g.circle(26f, 32f, 3f); g.circle(114f, 32f, 3f)
            }
            ProgramArt.LEAN -> {
                g.arc(56f, 30f, 84f, 30f)
                val bell = Path().apply {
                    moveTo(48f * k, 40f * k)
                    cubicTo(48f * k, 32f * k, 56f * k, 28f * k, 70f * k, 28f * k)
                    cubicTo(84f * k, 28f * k, 92f * k, 32f * k, 92f * k, 40f * k)
                    lineTo(92f * k, 62f * k)
                    cubicTo(92f * k, 68f * k, 88f * k, 72f * k, 82f * k, 72f * k)
                    lineTo(58f * k, 72f * k)
                    cubicTo(52f * k, 72f * k, 48f * k, 68f * k, 48f * k, 62f * k)
                    close()
                }
                drawPath(bell, c.ink)
                val flame = Path().apply {
                    moveTo(104f * k, 52f * k)
                    cubicTo(96f * k, 46f * k, 98f * k, 36f * k, 104f * k, 28f * k)
                    cubicTo(106f * k, 34f * k, 110f * k, 34f * k, 110f * k, 40f * k)
                    cubicTo(114f * k, 38f * k, 114f * k, 34f * k, 114f * k, 32f * k)
                    cubicTo(120f * k, 40f * k, 118f * k, 52f * k, 110f * k, 54f * k)
                }
                drawPath(flame, c.accent, style = Stroke(3f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            ProgramArt.DUMBBELLS -> {
                g.line(22f, 34f, 58f, 34f); g.rect(14f, 24f, 10f, 20f); g.rect(56f, 24f, 10f, 20f)
                g.line(22f, 60f, 58f, 60f); g.rect(14f, 50f, 10f, 20f); g.rect(56f, 50f, 10f, 20f)
                g.poly(listOf(90f to 44f, 108f to 28f, 126f to 44f, 126f to 68f, 90f to 68f), close = true)
                g.rect(102f, 54f, 12f, 14f, r = 1f)
            }
            ProgramArt.BUSY -> {
                g.line(70f, 6f, 70f, 14f); g.line(62f, 6f, 78f, 6f); g.line(94f, 20f, 100f, 14f)
                g.ring(70f, 46f, 30f)
                g.text("45", 70f, 53f, 20f, c.ink)
            }
            ProgramArt.ARMS -> {
                g.poly(listOf(12f to 50f, 24f to 42f, 34f to 50f, 44f to 42f, 54f to 50f, 66f to 42f))
                g.rect(4f, 38f, 8f, 24f); g.rect(66f, 34f, 8f, 24f)
                g.line(108f, 6f, 108f, 22f); g.ring(108f, 26f, 5f); g.line(108f, 31f, 108f, 58f)
                g.rect(96f, 58f, 24f, 16f)
            }
            ProgramArt.COMEBACK -> {
                drawArc(c.accent, 180f, 180f, true, Offset(34f * k, 22f * k), Size(72f * k, 72f * k))
                val sun = Color(0xFFBA7517)
                g.line(70f, 6f, 70f, 14f, color = sun); g.line(36f, 20f, 42f, 26f, color = sun); g.line(104f, 20f, 98f, 26f, color = sun)
                g.line(20f, 44f, 28f, 44f, color = sun); g.line(112f, 44f, 120f, 44f, color = sun)
                g.line(46f, 62f, 94f, 62f); g.rect(38f, 52f, 10f, 20f); g.rect(92f, 52f, 10f, 20f)
            }
        }
    }
}

/** Small drawing helpers in grid units. */
private class Grid(val d: DrawScope, val k: Float, val ink: Color) {
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = 3f, color: Color = ink) =
        d.drawLine(color, Offset(x1 * k, y1 * k), Offset(x2 * k, y2 * k), w * k, StrokeCap.Round)
    fun rect(x: Float, y: Float, w: Float, h: Float, r: Float = 2f, color: Color = ink) =
        d.drawRoundRect(color, Offset(x * k, y * k), Size(w * k, h * k), CornerRadius(r * k))
    fun rectStroke(x: Float, y: Float, w: Float, h: Float, r: Float = 2f) =
        d.drawRoundRect(ink, Offset(x * k, y * k), Size(w * k, h * k), CornerRadius(r * k), style = Stroke(3f * k))
    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float = 1f) =
        d.drawOval(ink, Offset((cx - rx) * k, (cy - ry) * k), Size(2 * rx * k, 2 * ry * k), alpha = alpha)
    fun circle(cx: Float, cy: Float, r: Float, color: Color = ink) = d.drawCircle(color, r * k, Offset(cx * k, cy * k))
    fun ring(cx: Float, cy: Float, r: Float) = d.drawCircle(ink, r * k, Offset(cx * k, cy * k), style = Stroke(3f * k))
    fun poly(pts: List<Pair<Float, Float>>, w: Float = 3f, close: Boolean = false) {
        val p = Path().apply {
            moveTo(pts[0].first * k, pts[0].second * k)
            pts.drop(1).forEach { lineTo(it.first * k, it.second * k) }
            if (close) close()
        }
        d.drawPath(p, ink, style = Stroke(w * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    fun arc(x1: Float, y: Float, x2: Float, y2: Float) {
        val p = Path().apply { moveTo(x1 * k, y * k); cubicTo(x1 * k, (y - 12) * k, x2 * k, (y2 - 12) * k, x2 * k, y2 * k) }
        d.drawPath(p, ink, style = Stroke(3f * k, cap = StrokeCap.Round))
    }
    fun text(s: String, cx: Float, baseline: Float, size: Float, color: Color) {
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = size * k
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            this.color = android.graphics.Color.argb((color.alpha * 255).toInt(), (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt())
        }
        d.drawContext.canvas.nativeCanvas.drawText(s, cx * k, baseline * k, paint)
    }
}
