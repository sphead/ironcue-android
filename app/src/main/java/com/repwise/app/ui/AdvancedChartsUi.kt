package com.repwise.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.AdvancedCharts
import com.repwise.app.engine.ChartMetric
import com.repwise.app.engine.ChartPoint
import com.repwise.app.engine.ChartRange
import com.repwise.app.engine.StatsState
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.model.Muscle
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.numberStyle
import kotlin.math.roundToInt

/** Pro "Advanced charts" on the Progress tab. Same sections as iOS AdvancedChartsCard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedChartsSection(vm: MainViewModel, stats: StatsState) {
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    var exerciseId by remember { mutableStateOf<Long?>(null) }
    var metric by remember { mutableStateOf(ChartMetric.HEAVIEST) }
    var range by remember { mutableStateOf(ChartRange.QUARTER) }
    var muscle by remember { mutableStateOf(Muscle.CHEST) }
    var liftMenu by remember { mutableStateOf(false) }
    var muscleMenu by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    fun text(v: Double, m: ChartMetric) = when (m) {
        ChartMetric.MOST_REPS -> tr("{0} reps", v.roundToInt())
        ChartMetric.VOLUME -> Units.whole(v)
        else -> Units.w(v)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val ex = stats.tracked.firstOrNull { it.id == exerciseId } ?: stats.tracked.firstOrNull()
        if (ex != null) {
            // ---- chart picker
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Advanced charts"), style = MaterialTheme.typography.titleMedium)
                        ProTag()
                    }
                    Box {
                        OutlinedButton(onClick = { liftMenu = true }) {
                            Text(ex.name)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = liftMenu, onDismissRequest = { liftMenu = false }) {
                            stats.tracked.forEach { e ->
                                DropdownMenuItem(text = { Text(e.name) }, onClick = { exerciseId = e.id; liftMenu = false })
                            }
                        }
                    }
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        ChartMetric.entries.forEachIndexed { i, m ->
                            SegmentedButton(
                                selected = metric == m, onClick = { metric = m },
                                shape = SegmentedButtonDefaults.itemShape(i, ChartMetric.entries.size),
                                icon = {},
                            ) { Text(m.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                        }
                    }
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        ChartRange.entries.forEachIndexed { i, r ->
                            SegmentedButton(
                                selected = range == r, onClick = { range = r },
                                shape = SegmentedButtonDefaults.itemShape(i, ChartRange.entries.size),
                                icon = {},
                            ) { Text(r.label, style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                    val pts = AdvancedCharts.series(sets, ex.id, metric, range, now)
                    if (pts.size < 2) {
                        Text(tr("Not enough sessions in this range yet. Try a longer range."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    } else {
                        val shown = pts.map { if (metric.isWeight) it.copy(value = Units.toDisplay(it.value)) else it }
                        ValueChart(shown, bars = metric == ChartMetric.VOLUME, target = null,
                            modifier = Modifier.fillMaxWidth().height(180.dp))
                        val first = pts.first().value
                        val last = pts.last().value
                        val pct = if (first > 0) ((last - first) / first * 100).roundToInt() else 0
                        Text(
                            tr("In this range: {0} → {1} ({2}{3}%)", text(first, metric), text(last, metric), if (pct >= 0) "+" else "", pct),
                            style = MaterialTheme.typography.bodySmall, color = if (pct >= 0) Brand.Up else Brand.Down,
                        )
                    }
                }
            }

            // ---- rep maxes
            val rm = AdvancedCharts.repMaxes(sets, ex.id, now)
            if (rm.isNotEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Your rep maxes"), style = MaterialTheme.typography.titleMedium)
                        Text(tr("Estimated from your best set in the last 90 days."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        Row(Modifier.fillMaxWidth()) {
                            rm.forEach { r ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(tr("{0} RM", r.reps), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                                    Text(Units.num(r.kg), style = numberStyle(24))
                                }
                            }
                        }
                        Text(Units.label, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.align(Alignment.End))
                    }
                }
            }
        }

        // ---- weekly sets per muscle
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Weekly sets per muscle"), style = MaterialTheme.typography.titleMedium)
                Box {
                    OutlinedButton(onClick = { muscleMenu = true }) {
                        Text(muscle.label)
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = muscleMenu, onDismissRequest = { muscleMenu = false }) {
                        Muscle.entries.forEach { m -> DropdownMenuItem(text = { Text(m.label) }, onClick = { muscle = m; muscleMenu = false }) }
                    }
                }
                val weekly = AdvancedCharts.weeklySets(sets, exercises, muscle, now = now)
                ValueChart(weekly, bars = true, target = stats.weeklyTarget.toDouble(), fromZero = true,
                    modifier = Modifier.fillMaxWidth().height(150.dp))
                Text(tr("Last 12 weeks. Dashed line: your target of about {0} sets a week.", stats.weeklyTarget),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }

        // ---- training calendar
        val cal = AdvancedCharts.calendar(sets, now = now)
        val weeks = cal.days.size / 7
        val total = cal.days.count { it > 0 }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Training calendar"), style = MaterialTheme.typography.titleMedium)
                Text(tr("{0} training days in the last {1} weeks", total, weeks), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                val empty = Brand.Divider
                val on = Brand.Blue
                Row(
                    Modifier.fillMaxWidth().semantics { contentDescription = tr("{0} training days in the last {1} weeks", total, weeks) },
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    for (w in 0 until weeks) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (d in 0 until 7) {
                                val v = cal.days[w * 7 + d]
                                Box(
                                    Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(3.dp))
                                        .background(if (v < 0) Color.Transparent else if (v == 0) empty else on.copy(alpha = if (v > 1) 1f else 0.75f)),
                                )
                            }
                        }
                    }
                }
                Text(tr("Columns are weeks, Monday at the top."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
    }
}

@Composable
private fun ProTag() {
    Surface(shape = RoundedCornerShape(50), color = Brand.BlueSoft) {
        Text("PRO", style = MaterialTheme.typography.labelSmall, color = Brand.BlueInk, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/** Line or bar chart for a few dozen points, with an optional dashed target line. */
@Composable
internal fun ValueChart(points: List<ChartPoint>, bars: Boolean, target: Double?, modifier: Modifier = Modifier, fromZero: Boolean = bars) {
    val line = Brand.Blue
    val good = Brand.Up
    val grid = Brand.Divider
    val muted = Brand.Muted
    Canvas(modifier) {
        if (points.isEmpty()) return@Canvas
        val maxV = maxOf(points.maxOf { it.value }, target ?: 0.0).takeIf { it > 0 } ?: 1.0
        val minV = if (fromZero) 0.0 else points.minOf { it.value }
        val span = (maxV - minV).takeIf { it > 0 } ?: 1.0
        fun y(v: Double) = size.height - ((v - minV) / span * size.height * 0.85 + size.height * 0.05).toFloat()
        listOf(0.05f, 0.5f, 0.95f).forEach { f -> drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1.dp.toPx()) }
        if (bars) {
            val slot = size.width / points.size
            val w = slot * 0.6f
            points.forEachIndexed { i, p ->
                val top = y(p.value)
                val color = if (target != null && p.value >= target) good else line
                drawRoundRect(color, Offset(i * slot + (slot - w) / 2, top), Size(w, size.height - top), CornerRadius(3.dp.toPx()))
            }
        } else {
            val stepX = size.width / (points.size - 1)
            val path = Path()
            points.forEachIndexed { i, p -> if (i == 0) path.moveTo(0f, y(p.value)) else path.lineTo(i * stepX, y(p.value)) }
            drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            points.forEachIndexed { i, p -> drawCircle(line, 4.dp.toPx(), Offset(i * stepX, y(p.value))) }
        }
        target?.let { t ->
            drawLine(muted, Offset(0f, y(t)), Offset(size.width, y(t)), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        }
    }
}
