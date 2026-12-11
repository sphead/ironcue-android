package com.repwise.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.repwise.app.engine.LoggedSet
import com.repwise.app.engine.MuscleBalance
import com.repwise.app.engine.MuscleGroup
import com.repwise.app.engine.tr
import com.repwise.app.model.Muscle
import com.repwise.app.ui.theme.Brand

/** One colour per muscle group, readable on light and dark cards. */
fun MuscleGroup.color(): Color = when (this) {
    MuscleGroup.CHEST -> Color(0xFF2563EB)
    MuscleGroup.BACK -> Color(0xFF0EA5E9)
    MuscleGroup.SHOULDERS -> Color(0xFF8B5CF6)
    MuscleGroup.ARMS -> Color(0xFFF59E0B)
    MuscleGroup.LEGS -> Color(0xFF10B981)
    MuscleGroup.CORE -> Color(0xFFF43F5E)
}

/** Donut chart: slices are (fraction, colour); small gaps between slices keep them readable. */
@Composable
fun Donut(slices: List<Pair<Float, Color>>, size: Dp, thickness: Dp, track: Color, modifier: Modifier = Modifier, center: @Composable () -> Unit = {}) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = thickness.toPx()
            val inset = w / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            val gap = if (slices.size > 1) 2.5f else 0f
            var start = -90f
            slices.forEach { (f, c) ->
                val sweep = 360f * f
                if (sweep > gap) drawArc(c, start + gap / 2, sweep - gap, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        center()
    }
}

/** Progress ring with a rounded end, used for the weekly goal. */
@Composable
fun GoalRing(progress: Float, size: Dp, thickness: Dp, track: Color, color: Color, center: @Composable () -> Unit = {}) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = thickness.toPx()
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
            val topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            if (progress > 0f) drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        center()
    }
}

/** Stats card: share of sets per muscle group. Last 7 days is free; 30 and 90 days are Pro. */
@Composable
fun MuscleBalanceCard(sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, pro: Boolean, onOpenPro: () -> Unit, daysPerWeek: Int = 3) {
    var days by rememberSaveable { mutableIntStateOf(7) }
    val now = remember(sets) { System.currentTimeMillis() }
    val b = remember(sets, muscleOf, days) { MuscleBalance.compute(sets, muscleOf, days, now) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Muscle balance"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7 to tr("7 days"), 30 to tr("30 days"), 90 to tr("90 days")).forEach { (d, label) ->
                    val locked = d != 7 && !pro
                    FilterChip(
                        selected = days == d,
                        onClick = { if (locked) onOpenPro() else days = d },
                        label = { Text(if (locked) "$label · Pro" else label) },
                    )
                }
            }
            if (b.total == 0) {
                Text(tr("Log a workout to see how your sets are spread across muscles."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Donut(
                        slices = b.slices.map { it.share.toFloat() to it.group.color() },
                        size = 132.dp, thickness = 22.dp, track = Brand.Divider,
                        modifier = Modifier.semantics {
                            contentDescription = b.slices.joinToString { "${it.group.label} ${Math.round(it.share * 100)}%" }
                        },
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${b.total}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            Text(tr("sets"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        b.slices.forEach { s ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(s.group.color(), CircleShape))
                                Spacer(Modifier.width(8.dp))
                                Text(s.group.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text("${Math.round(s.share * 100)}%", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                b.headline?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = if (b.lagging != null) Brand.BlueInk else Brand.Muted)
                }
            }
            WeekRadar(sets, muscleOf, daysPerWeek, now)
        }
    }
}

/** This week's shape against your target and last week, with a share button (the Sunday recap). */
@Composable
fun WeekRadar(sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, daysPerWeek: Int, now: Long) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val weekStart = remember(now) { com.repwise.app.engine.Radar.mondayOf(now) }
    val thisWeek = remember(sets, muscleOf, weekStart) { com.repwise.app.engine.Radar.counts(sets, muscleOf, weekStart, weekStart + 7 * 86_400_000L) }
    val lastWeek = remember(sets, muscleOf, weekStart) { com.repwise.app.engine.Radar.counts(sets, muscleOf, weekStart - 7 * 86_400_000L, weekStart) }
    val target = remember(daysPerWeek) { com.repwise.app.engine.Radar.target(daysPerWeek) }
    if (thisWeek.values.sum() + lastWeek.values.sum() == 0) return
    val (now0, last0, tgt) = com.repwise.app.engine.Radar.scaled(thisWeek, lastWeek, target)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("This week's shape"), style = MaterialTheme.typography.titleSmall)
        RadarChart(
            listOf(
                RadarSeries(tgt, Brand.Muted, dashed = true),
                RadarSeries(last0, Color(0xFFF472B6), filled = false),
                RadarSeries(now0, Brand.Blue),
            ),
            size = 220.dp,
            description = com.repwise.app.engine.Radar.axes.joinToString { "${it.label} ${thisWeek[it] ?: 0} / ${target[it] ?: 0}" },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        RadarKey(listOf(Brand.Blue to tr("This week"), Color(0xFFF472B6) to tr("Last week"), Brand.Muted to tr("Target")))
        Text(com.repwise.app.engine.Radar.compareLine(thisWeek, lastWeek), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        androidx.compose.material3.TextButton(onClick = {
            ShareCards.share(ctx, ShareCards.week(ctx, now0, last0, tgt, thisWeek.values.sum()), "ironcue-week.png", tr("Share my week"))
        }) { Text(tr("Share my week")) }
    }
}
