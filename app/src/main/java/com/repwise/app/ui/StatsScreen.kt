package com.repwise.app.ui

import com.repwise.app.engine.tr

import com.repwise.app.engine.Units
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.E1rmPoint
import com.repwise.app.engine.Forecast
import com.repwise.app.engine.WeeklyReview
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(vm: MainViewModel, onOpenPro: () -> Unit = {}, onOpenBody: () -> Unit = {}, header: Boolean = true) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val recap by vm.recap.collectAsStateWithLifecycle()
    val loggedForBalance by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    val blockStatus by vm.blockStatus.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val xpLevel by vm.xpLevel.collectAsStateWithLifecycle()
    var addGoal by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        if (header) TopAppBar(title = { Text(tr("Your progress")) }, windowInsets = WindowInsets(0, 0, 0, 0))
        // Short tabs instead of one long page (records and badges included).
        val tabs = listOf(tr("Overview"), tr("Strength"), tr("Muscles"), tr("Body"), tr("Goals"), tr("Badges"))
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
            tabs.forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, maxLines = 1) })
            }
        }
        if (tab == 5) { TrophiesScreen(vm, onBack = null); return@Column }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (tab) {
                0 -> {
                    if (xpLevel.total > 0) item { LevelCard(xpLevel) }
                    recap?.takeIf { it.workouts > 0 }?.let { r -> item { HighlightsCard(r) } }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(tr("Workouts"), stats.totalWorkouts.toString(), Modifier.weight(1f))
                            StatTile(tr("This week"), stats.workoutsThisWeek.toString(), Modifier.weight(1f))
                            StatTile(tr("Week volume"), Units.whole(stats.volumeThisWeekKg), Modifier.weight(1f))
                        }
                    }


                    streak?.let { st -> item { StreakCard(st) } }
                    stats.review?.let { review -> item { WeeklyReviewCard(review) } }
                    item { TrophiesCard(vm) { tab = 5 } }
                }
                1 -> {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Strength trend (estimated max)"), style = MaterialTheme.typography.titleMedium)
                                if (stats.tracked.isEmpty()) {
                                    Text(
                                        tr("Log a weighted exercise to see your strength trend."),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    val sel = stats.tracked.firstOrNull { it.id == selectedId } ?: stats.tracked.first()
                                    Box {
                                        OutlinedButton(onClick = { menuOpen = true }) {
                                            Text(sel.name)
                                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                                        }
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            stats.tracked.forEach { ex ->
                                                DropdownMenuItem(
                                                    text = { Text(ex.name) },
                                                    onClick = {
                                                        selectedId = ex.id
                                                        menuOpen = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    val points = stats.e1rmSeries[sel.id].orEmpty()
                                    if (points.size < 2) {
                                        Text(
                                            tr("Log one more session of this exercise to see a trend."),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        LineChart(points, Modifier.fillMaxWidth().height(160.dp))
                                    }
                                    if (pro) {
                                        stats.forecasts[sel.id]?.let { ForecastText(it) }
                                    } else if (stats.forecasts[sel.id] != null) {
                                        TextButton(onClick = onOpenPro) { Text(tr("See when you'll hit your next milestone (Pro)")) }
                                    }
                                    val best = points.maxOfOrNull { it.value } ?: 0.0
                                    val latest = points.lastOrNull()?.value ?: 0.0
                                    Text(
                                        tr("Latest {0} · Best {1}", Units.w(latest), Units.w(best)),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    if (pro) {
                        item { AdvancedChartsSection(vm, stats) }
                    } else if (stats.tracked.isNotEmpty()) {
                        item {
                            LockedCard(
                                tr("Advanced charts"),
                                tr("Heaviest weight, most reps and volume for each lift, rep maxes, weekly sets per muscle and your training calendar."),
                                onOpenPro,
                            )
                        }
                    }

                }
                2 -> {
                    item { MuscleBalanceCard(loggedForBalance, muscleOf, pro, onOpenPro) }
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Sets per muscle, last 7 days"), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    tr("Target ≈ {0} hard sets per muscle per week for your goal.", stats.weeklyTarget),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                stats.weeklySets.forEach { (muscle, count) ->
                                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                        Text(muscle.label, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium)
                                        LinearProgressIndicator(
                                            progress = { (count.toFloat() / stats.weeklyTarget).coerceIn(0f, 1f) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            "$count",
                                            Modifier
                                                .width(36.dp)
                                                .padding(start = 8.dp),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                    }


                }
                3 -> {
                    item { BodyCard(vm, onOpenBody) }
                }
                else -> {
                    if (pro) {
                        item { GoalsCard(goals, onAdd = { addGoal = true }, onRemove = { vm.removeGoal(it) }) }
                        recap?.let { r -> item { RecapCard(r) } }
                    } else {
                        // What Pro would show, using their own numbers where we have them.
                        val month = java.time.LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
                        com.repwise.app.engine.ProTeasers.forecast(stats)?.let { t -> item { LockedCard(tr("Plateau forecast"), t, onOpenPro) } }
                        item { LockedCard(tr("Strength goals"), tr("\"Bench 100 kg by June\" tracking, with a forecast of when you'll get there."), onOpenPro) }
                        item {
                            LockedCard(
                                tr("Monthly recap"),
                                com.repwise.app.engine.ProTeasers.recap(recap, month) ?: tr("Your month in numbers: volume, records, biggest gains."),
                                onOpenPro,
                            )
                        }
                    }

                }
            }
        }
    }
    if (addGoal) AddGoalDialog(vm) { addGoal = false }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun LineChart(points: List<E1rmPoint>, modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val minV = points.minOf { it.value }
        val maxV = points.maxOf { it.value }
        val range = (maxV - minV).takeIf { it > 0 } ?: 1.0
        val stepX = size.width / (points.size - 1)
        fun y(v: Double) = size.height - ((v - minV) / range * size.height * 0.8 + size.height * 0.1).toFloat()

        listOf(0.1f, 0.5f, 0.9f).forEach { f ->
            val gy = size.height * f
            drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
        }
        val path = Path()
        points.forEachIndexed { i, p ->
            val x = i * stepX
            if (i == 0) path.moveTo(x, y(p.value)) else path.lineTo(x, y(p.value))
        }
        drawPath(path, line, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        points.forEachIndexed { i, p -> drawCircle(line, 4.dp.toPx(), Offset(i * stepX, y(p.value))) }
    }
}

private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()).withZone(ZoneId.systemDefault())

private fun pctChange(now: Double, before: Double): String {
    if (before <= 0) return ""
    val pct = ((now - before) / before * 100).roundToInt()
    return if (pct >= 0) "+$pct%" else "$pct%"
}

@Composable
internal fun WeeklyReviewCard(r: WeeklyReview) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("Your week in review"), style = MaterialTheme.typography.titleMedium)
            Text(
                tr("{0}/{1} sessions · {2} volume", r.sessions, r.targetSessions, Units.whole(r.volumeKg)) +
                    (if (r.prevVolumeKg > 0) tr(" ({0} vs last week)", pctChange(r.volumeKg, r.prevVolumeKg)) else ""),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (r.liftChanges.isNotEmpty()) {
                Text(tr("Strength changes (estimated max)"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                r.liftChanges.forEach { c ->
                    val up = c.now >= c.before
                    Text(
                        "${if (up) "▲" else "▼"} ${c.name}: ${Units.num(c.before)} → " +
                            "${Units.w(c.now)} (${pctChange(c.now, c.before)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (up) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (r.bestSessionTitle != null && r.bestSessionAt != null) {
                Text(
                    tr("Best session: {0} on {1}", r.bestSessionTitle, shortDate.format(Instant.ofEpochMilli(r.bestSessionAt))),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (r.undertrained.isNotEmpty()) {
                Text(
                    tr("Under target: {0}", r.undertrained.joinToString { it.label }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(tr("Focus for next week"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
            r.focus.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
internal fun ForecastText(f: Forecast) {
    val rate = String.format(Locale.US, "%+.1f", Units.toDisplay(f.kgPerWeek)) + " " + Units.label
    val text = when {
        f.flat -> tr("Trend is flat. If it stays this way the coach will deload; you can also swap to a variation for a few weeks.")
        f.milestone != null && f.etaMillis != null ->
            tr("At this pace ({0}/week): {1} estimated max around {2}.", rate, Units.w(f.milestone), shortDate.format(Instant.ofEpochMilli(f.etaMillis)))
        f.milestone != null -> tr("At this pace ({0}/week), {1} is more than a year away.", rate, Units.w(f.milestone))
        else -> tr("Trend: {0}/week.", rate)
    }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (f.flat) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
