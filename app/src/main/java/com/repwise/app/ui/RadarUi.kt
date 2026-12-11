package com.repwise.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.repwise.app.engine.Radar
import com.repwise.app.ui.theme.Brand
import kotlin.math.cos
import kotlin.math.sin

/** One shape on a radar chart. [dashed] = a target outline. */
data class RadarSeries(val values: List<Float>, val color: Color, val dashed: Boolean = false, val filled: Boolean = true)

/**
 * A spider chart over the six muscle groups. Labels around the edge when [labels] is on.
 * [description] is read by screen readers (the chart itself is a picture).
 */
@Composable
fun RadarChart(series: List<RadarSeries>, size: Dp, description: String, modifier: Modifier = Modifier, labels: Boolean = true) {
    val names = Radar.axes.map { it.label }
    val grid = Brand.Divider
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.size(size).semantics { contentDescription = description }) {
        val n = Radar.axes.size
        val c = Offset(this.size.width / 2, this.size.height / 2)
        val r = this.size.minDimension / 2 - if (labels) 26.dp.toPx() else 4.dp.toPx()
        fun pt(i: Int, v: Float): Offset {
            val a = -Math.PI / 2 + i * 2 * Math.PI / n
            return Offset(c.x + (r * v * cos(a)).toFloat(), c.y + (r * v * sin(a)).toFloat())
        }
        fun poly(vs: List<Float>) = Path().apply {
            vs.forEachIndexed { i, v -> val p = pt(i, v.coerceIn(0f, 1f)); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        listOf(0.33f, 0.66f, 1f).forEach { k -> drawPath(poly(List(n) { k }), grid, style = Stroke(1.dp.toPx())) }
        for (i in 0 until n) drawLine(grid, c, pt(i, 1f), 1.dp.toPx())
        for (s in series) {
            val p = poly(s.values)
            if (s.filled && !s.dashed) drawPath(p, s.color.copy(alpha = 0.22f), style = Fill)
            drawPath(
                p, s.color,
                style = Stroke(
                    width = (if (s.dashed) 1.5f else 2.2f).dp.toPx(),
                    pathEffect = if (s.dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) else null,
                ),
            )
        }
        if (labels) {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = labelColor.toArgb(); textSize = 11.dp.toPx(); isFakeBoldText = true
            }
            names.forEachIndexed { i, name ->
                val p = pt(i, 1.18f)
                paint.textAlign = when {
                    kotlin.math.abs(p.x - c.x) < 4 -> android.graphics.Paint.Align.CENTER
                    p.x > c.x -> android.graphics.Paint.Align.LEFT
                    else -> android.graphics.Paint.Align.RIGHT
                }
                drawContext.canvas.nativeCanvas.drawText(name, p.x, p.y + paint.textSize / 3, paint)
            }
        }
    }
}

/** A small key under a radar: colour dot + name. */
@Composable
fun RadarKey(items: List<Pair<Color, String>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        items.forEach { (c, t) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).background(c, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(t, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
