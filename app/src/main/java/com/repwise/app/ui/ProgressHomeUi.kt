package com.repwise.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.HistoryItem
import com.repwise.app.MainViewModel
import com.repwise.app.engine.BodyLog
import com.repwise.app.engine.BodyMetric
import com.repwise.app.engine.DatedRecord
import com.repwise.app.engine.E1rmPoint
import com.repwise.app.engine.PrKind
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Screens behind the Progress home tiles. */
object ProgressRoutes {
    const val STRENGTH = "progress/strength"
    const val MUSCLES = "progress/muscles"
    const val RECORDS = "progress/records"
    const val GOALS = "progress/goals"
    const val BADGES = "progress/badges"
    const val HISTORY = "progress/history"
}

private fun dayText(ms: Long): String =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale(com.repwise.app.engine.I18n.lang)).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ms))

private const val WEEK_MS = 7 * 24 * 3_600_000L

private fun pct(now: Double, before: Double): Int? = if (before <= 0) null else ((now - before) / before * 100).roundToInt()

/** Small header used by the Progress screens: back, title, account. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgressBar(title: String, onBack: (() -> Unit)?, onOpenAccount: (() -> Unit)? = null) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
        actions = { onOpenAccount?.let { AccountButton(it) } },
        windowInsets = WindowInsets(0, 0, 0, 0),
    )
}

/** A choice chip that's at least 44 dp tall. */
@Composable
internal fun PillChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Brand.Ink else Color.Transparent,
        border = if (selected) null else BorderStroke(1.dp, Brand.Line),
        modifier = Modifier.heightIn(min = 44.dp).semantics { this.selected = selected },
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Brand.Page else Brand.Muted)
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = modifier)
}

@Composable
private fun Sparkline(values: List<Double>, color: Color, modifier: Modifier) {
    if (values.size < 2) return
    Canvas(modifier) {
        val lo = values.min(); val hi = values.max(); val span = (hi - lo).takeIf { it > 0 } ?: 1.0
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = (size.height - (v - lo) / span * size.height).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun Tile(title: String, onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
        modifier = modifier.height(132.dp),
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            SectionLabel(title.uppercase())
            content()
        }
    }
}

@Composable
private fun BigNumber(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Muted, maxLines = 1)
    }
}

@Composable
private fun NavLine(title: String, sub: String?, locked: Boolean = false, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
            }
            if (locked) Icon(Icons.Filled.Lock, contentDescription = tr("Pro"), tint = Brand.Muted, modifier = Modifier.size(18.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Muted)
        }
    }
}

@Composable
private fun WorkoutLine(item: HistoryItem, onOpen: () -> Unit) {
    val date = Instant.ofEpochMilli(item.workout.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale(com.repwise.app.engine.I18n.lang)).uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(item.workout.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                tr("{0} min · {1} sets", item.durationMin, item.setCount) + (if (item.volumeKg > 0) " · " + Units.whole(item.volumeKg) else ""),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
            )
        }
    }
}

// ------------------------------------------------------------------ home

@Composable
fun ProgressHome(
    vm: MainViewModel,
    onOpen: (String) -> Unit,
    onOpenBody: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenAccount: () -> Unit,
) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val goal by vm.weekGoal.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val records by vm.recordHistory.collectAsStateWithLifecycle()
    val body by vm.bodyLog.collectAsStateWithLifecycle()
    val xp by vm.xpLevel.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("Progress"), onBack = null, onOpenAccount = onOpenAccount)
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "numbers") {
                // Three numbers first: workouts, weight lifted and new records this week.
                val now = System.currentTimeMillis()
                val monday = remember(now / 3_600_000L) {
                    java.time.LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }
                val week = history.filter { it.workout.startedAt >= monday }
                val lifted = week.sumOf { it.volumeKg }
                val newRecords = records.count { it.at >= monday && it.record.kind != PrKind.HEAVIEST }
                val perWeek = remember(history, monday) { (7 downTo 0).map { w -> val from = monday - w * WEEK_MS; history.count { it.workout.startedAt >= from && it.workout.startedAt < from + WEEK_MS } } }
                Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("This week"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            goal?.let { g -> Text(tr("{0} of {1}", g.workouts, g.target) + (streak?.takeIf { it.weeks > 0 }?.let { " · " + tr("{0} wk streak", it.weeks) } ?: ""),
                                style = MaterialTheme.typography.labelMedium, color = if (g.done) Brand.Up else Brand.Muted) }
                        }
                        Row {
                            BigNumber("${week.size}", tr("workouts"), Modifier.weight(1f))
                            BigNumber(Units.short(lifted), tr("{0} lifted", Units.label), Modifier.weight(1f))
                            BigNumber("$newRecords", tr("new records"), Modifier.weight(1f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionLabel(tr("WORKOUTS PER WEEK · 8 WEEKS"))
                            val top = (perWeek.maxOrNull() ?: 0).coerceAtLeast(goal?.target ?: 1).coerceAtLeast(1)
                            Row(Modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = tr("Workouts per week, last 8 weeks: {0}", perWeek.joinToString(", ")) },
                                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                                perWeek.forEachIndexed { i, n ->
                                    Box(Modifier.weight(1f).fillMaxHeight((n.toFloat() / top).coerceIn(0.06f, 1f)).clip(RoundedCornerShape(5.dp))
                                        .background(if (i == perWeek.lastIndex) Brand.Blue else Brand.BlueBorder))
                                }
                            }
                        }
                    }
                }
            }
            item(key = "rows") {
                val target = stats.weeklyTarget.coerceAtLeast(1)
                val behind = stats.weeklySets.filter { it.second < target * 0.5 }.minByOrNull { it.second }?.first
                val latestWeight = BodyLog.latest(body, BodyMetric.WEIGHT)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavLine(tr("Records wall"), records.firstOrNull()?.let { tr("{0} records · newest {1}", records.count { it.record.kind != PrKind.HEAVIEST }, it.record.name) } ?: tr("Your records show up here.")) { onOpen(ProgressRoutes.RECORDS) }
                    NavLine(tr("Muscle balance"), when {
                        stats.weeklySets.all { it.second == 0 } -> tr("No sets this week yet")
                        behind != null -> tr("{0} is behind this week", behind.label)
                        else -> tr("On target")
                    }) { onOpen(ProgressRoutes.MUSCLES) }
                    NavLine(tr("Strength"), stats.tracked.firstOrNull()?.let { tr("Estimated max for {0} and more", it.name) } ?: tr("Log a weighted exercise to see your strength trend.")) { onOpen(ProgressRoutes.STRENGTH) }
                    NavLine(tr("History"), tr("{0} workouts", history.size)) { onOpen(ProgressRoutes.HISTORY) }
                    NavLine(tr("Body"), latestWeight?.let { BodyLog.format(BodyMetric.WEIGHT, it.value) } ?: tr("Weight and measurements · only you see it"), onClick = onOpenBody)
                    NavLine(tr("Goals and monthly recap"), if (pro) tr("Your strength goals and your month in numbers") else tr("Part of Pro"), locked = !pro) { onOpen(ProgressRoutes.GOALS) }
                    NavLine(tr("Best lifts and badges"), if (xp.total > 0) tr("Level {0}", xp.level) else null) { onOpen(ProgressRoutes.BADGES) }
                }
            }
            item(key = "recent-head") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel(tr("RECENT WORKOUTS"), Modifier.weight(1f))
                    TextButton(onClick = { onOpen(ProgressRoutes.HISTORY) }) { Text(tr("All history")) }
                }
            }
            if (history.isEmpty()) item { Text(tr("Finished workouts will show up here."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
            items(history.take(3), key = { "w" + it.workout.id }) { h ->
                Column {
                    WorkoutLine(h) { onOpenWorkout(h.workout.id) }
                    HorizontalDivider(color = Brand.Divider)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ strength

@Composable
fun ProgressStrengthScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var range by rememberSaveable { mutableStateOf(1) }
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("Strength"), onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (stats.tracked.isEmpty()) {
                item { Text(tr("Log a weighted exercise to see your strength trend."), color = Brand.Muted) }
                return@LazyColumn
            }
            val sel = stats.tracked.firstOrNull { it.id == selected } ?: stats.tracked.first()
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    stats.tracked.forEach { ex -> PillChip(ex.name, ex.id == sel.id) { selected = ex.id } }
                }
            }
            val all = stats.e1rmSeries[sel.id].orEmpty()
            val weeks = listOf(4, 12, null)
            val cutoff = weeks[range]?.let { System.currentTimeMillis() - it * WEEK_MS }
            val points: List<E1rmPoint> = if (cutoff == null) all else all.filter { it.timestamp >= cutoff }.let { if (it.size < 2 && all.size >= 2) all.takeLast(2) else it }
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel(tr("ESTIMATED MAX"))
                        val last = points.lastOrNull()?.value
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(last?.let { Units.w(it) } ?: "–", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            val ch = if (points.size >= 2) pct(points.last().value, points.first().value) else null
                            ch?.let { Text(if (it >= 0) "+$it%" else "$it%", style = MaterialTheme.typography.titleSmall, color = if (it >= 0) Brand.Up else Brand.Muted) }
                        }
                        if (points.size < 2) Text(tr("Log one more session of this exercise to see a trend."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        else LineChart(points, Modifier.fillMaxWidth().height(160.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(tr("4 weeks"), tr("12 weeks"), tr("All")).forEachIndexed { i, l -> PillChip(l, range == i) { range = i } }
                        }
                    }
                }
            }
            item {
                val best = all.maxOfOrNull { it.value } ?: 0.0
                val latest = all.lastOrNull()?.value ?: 0.0
                Text(tr("Latest {0} · Best {1}", Units.w(latest), Units.w(best)), style = MaterialTheme.typography.labelLarge, color = Brand.Blue)
            }
            stats.forecasts[sel.id]?.let { f ->
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tr("Next milestone"), style = MaterialTheme.typography.titleSmall, color = Brand.BlueInk)
                            if (pro) ForecastText(f) else TextButton(onClick = onOpenPro, contentPadding = PaddingValues(0.dp)) { Text(tr("See when you'll hit your next milestone (Pro)")) }
                            Text(tr("An estimate from your logs, not a promise."), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
                        }
                    }
                }
            }
            if (pro) item { AdvancedChartsSection(vm, stats) }
            else item {
                LockedCard(
                    tr("Advanced charts"),
                    tr("Heaviest weight, most reps and volume for each lift, rep maxes, weekly sets per muscle and your training calendar."),
                    onOpenPro,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ muscles

@Composable
fun ProgressMusclesScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val logged by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("Muscle balance"), onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Sets per muscle, last 7 days"), style = MaterialTheme.typography.titleSmall)
                        Text(tr("Target ≈ {0} hard sets per muscle per week for your goal.", stats.weeklyTarget), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        val target = stats.weeklyTarget.coerceAtLeast(1)
                        val scale = maxOf(target * 1.5f, (stats.weeklySets.maxOfOrNull { it.second } ?: 0).toFloat())
                        stats.weeklySets.forEach { (m, n) ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                                Text(m.label, Modifier.width(92.dp), style = MaterialTheme.typography.bodyMedium)
                                Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(Brand.Line)) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth((n / scale).coerceIn(0f, 1f)).clip(RoundedCornerShape(6.dp)).background(if (n < target * 0.5) Brand.Warn else Brand.Blue))
                                    val tick = Brand.Ink.copy(alpha = 0.6f)
                                    Canvas(Modifier.fillMaxSize()) {
                                        val x = size.width * (target / scale)
                                        drawLine(tick, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                                    }
                                }
                                Text("$n", Modifier.width(36.dp).padding(start = 8.dp), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Legend(Brand.Blue, tr("On target"))
                            Legend(Brand.Warn, tr("Below target"))
                        }
                    }
                }
            }
            stats.review?.let { r -> item { WeeklyReviewCard(r) } }
            item { MuscleBalanceCard(logged, muscleOf, pro, onOpenPro) }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
    }
}

// ------------------------------------------------------------------ records

@Composable
fun ProgressRecordsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenWorkout: (Long) -> Unit, onOpenBadges: () -> Unit) {
    val records by vm.recordHistory.collectAsStateWithLifecycle()
    val best by vm.bestLifts.collectAsStateWithLifecycle()
    val logged by vm.loggedSets.collectAsStateWithLifecycle()
    // Lifts with weight first (heaviest estimated max first), then bodyweight ones.
    val lifts = remember(best) { best.sortedWith(compareBy<com.repwise.app.engine.BestLift> { it.bodyweightOnly }.thenByDescending { it.bestMaxKg }) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    val pick = lifts.firstOrNull { it.exerciseId == selected } ?: lifts.firstOrNull()
    val now = System.currentTimeMillis()
    val story = remember(logged, pick?.exerciseId) { pick?.let { com.repwise.app.engine.LiftStories.of(logged, it.exerciseId, now) } }
    val newIds = remember(records) { records.filter { now - it.at in 0..7 * 86_400_000L }.map { it.record.exerciseId }.toSet() }
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("Records wall"), onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (lifts.isEmpty()) {
                item { Text(tr("Your records show up here."), color = Brand.Muted) }
            } else {
                item(key = "sub") { Text(tr("Pick a lift to see how far you've come"), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted) }
                item(key = "chips") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        lifts.take(12).forEach { l -> PillChip(l.name, pick?.exerciseId == l.exerciseId) { selected = l.exerciseId } }
                    }
                }
                if (pick != null && story != null) item(key = "story") { LiftStoryCard(pick, story) }
                item(key = "all-head") {
                    Text(tr("ALL LIFTS"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                }
                // Plaques, two per row: tap one to see its story above.
                items(lifts.chunked(2), key = { row -> "p" + row.first().exerciseId }) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { l -> Plaque(l, isNew = l.exerciseId in newIds, selected = l.exerciseId == pick?.exerciseId, modifier = Modifier.weight(1f)) { selected = l.exerciseId } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item { TextButton(onClick = onOpenBadges) { Text(tr("Best lifts and badges")) } }
        }
    }
}

@Composable
private fun LiftStoryCard(lift: com.repwise.app.engine.BestLift, st: com.repwise.app.engine.LiftStory) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("BEST EVER"), style = MaterialTheme.typography.labelMedium, color = Color(0xFFF5B83D), fontWeight = FontWeight.ExtraBold)
            if (st.bestWeightKg != null && st.bestReps != null) {
                Text("${Units.w(st.bestWeightKg)} × ${st.bestReps}", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                Text(listOfNotNull(st.bestAt?.let { dayText(it) }, tr("estimated max {0}", Units.w(st.bestMaxKg))).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                val top = st.monthly.maxOrNull()?.takeIf { it > 0 } ?: 1.0
                Row(Modifier.fillMaxWidth().height(64.dp).padding(top = 6.dp).semantics { contentDescription = tr("Best estimated max each month, last 8 months") },
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    st.monthly.forEachIndexed { i, v ->
                        Box(Modifier.weight(1f).fillMaxHeight((v / top).toFloat().coerceIn(0.05f, 1f)).clip(RoundedCornerShape(4.dp))
                            .background(if (v <= 0) Brand.Line else if (i == st.monthly.lastIndex) Color(0xFFF5B83D) else Brand.Blue))
                    }
                }
                Text(tr("Best each month, last 8 months"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            } else {
                Text(tr("{0} reps", st.mostReps), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                st.mostRepsAt?.let { Text(dayText(it), style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
            }
            HorizontalDivider(color = Brand.Divider)
            StoryRow(tr("Most reps"), if (st.mostRepsWeightKg > 0) "${Units.w(st.mostRepsWeightKg)} × ${st.mostReps}" else tr("{0} reps", st.mostReps), st.mostRepsAt)
            if (st.bestMaxKg > 0) StoryRow(tr("Best estimated max"), Units.w(st.bestMaxKg), st.bestAt)
            if (st.bestWorkoutKg > 0) StoryRow(tr("Most in one workout"), Units.short(st.bestWorkoutKg) + " " + Units.label, st.bestWorkoutAt)
        }
    }
}

@Composable
private fun StoryRow(label: String, value: String, at: Long?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            at?.let { Text(dayText(it), style = MaterialTheme.typography.labelSmall, color = Brand.Muted) }
        }
    }
}

@Composable
private fun Plaque(l: com.repwise.app.engine.BestLift, isNew: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val gold = Color(0xFFF5B83D)
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = if (selected) Brand.BlueSoft else Brand.Card,
        border = BorderStroke(if (isNew || selected) 1.5.dp else 1.dp, when { selected -> Brand.Blue; isNew -> gold; else -> Brand.Line }),
        modifier = modifier.heightIn(min = 96.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (isNew) tr("NEW THIS WEEK") else dayText(l.at).uppercase(), style = MaterialTheme.typography.labelSmall, color = if (isNew) gold else Brand.Muted, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(l.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f, fill = false))
            Text(if (l.bodyweightOnly || l.weightKg <= 0) tr("{0} reps", l.reps) else Units.w(l.weightKg) + " × ${l.reps}",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
private fun RecordLine(r: DatedRecord, onOpen: () -> Unit) {
    val kind = when (r.record.kind) {
        PrKind.ESTIMATED_MAX -> tr("Estimated max")
        PrKind.HEAVIEST -> tr("Heaviest")
        PrKind.MOST_REPS -> tr("Most reps")
        PrKind.LONGEST_HOLD -> tr("Longest hold")
    }
    val value = when (r.record.kind) {
        PrKind.MOST_REPS -> tr("{0} reps", r.record.value.toInt())
        PrKind.LONGEST_HOLD -> tr("{0} s", r.record.value.toInt())
        else -> Units.w(r.record.value)
    }
    Column {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).heightIn(min = 56.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.record.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$kind · ${dayText(r.at)}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = Brand.Divider)
    }
}

// ------------------------------------------------------------------ goals, badges, history

@Composable
fun ProgressGoalsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val recap by vm.recap.collectAsStateWithLifecycle()
    var addGoal by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("Goals and monthly recap"), onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            recap?.takeIf { it.workouts > 0 }?.let { r -> item { HighlightsCard(r) } }
            if (pro) {
                item { GoalsCard(goals, onAdd = { addGoal = true }, onRemove = { vm.removeGoal(it) }) }
                recap?.let { r -> item { RecapCard(r) } }
            } else {
                val month = java.time.LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL, Locale(com.repwise.app.engine.I18n.lang))
                com.repwise.app.engine.ProTeasers.forecast(stats)?.let { t -> item { LockedCard(tr("Plateau forecast"), t, onOpenPro) } }
                item { LockedCard(tr("Strength goals"), tr("\"Bench 100 kg by June\" tracking, with a forecast of when you'll get there."), onOpenPro) }
                item { LockedCard(tr("Monthly recap"), com.repwise.app.engine.ProTeasers.recap(recap, month) ?: tr("Your month in numbers: volume, records, biggest gains."), onOpenPro) }
            }
        }
    }
    if (addGoal) AddGoalDialog(vm) { addGoal = false }
}

@Composable
fun ProgressBadgesScreen(vm: MainViewModel, onBack: () -> Unit) {
    val xp by vm.xpLevel.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("Best lifts and badges"), onBack)
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (xp.total > 0) LevelCard(xp)
            streak?.let { StreakCard(it) }
        }
        Box(Modifier.weight(1f)) { TrophiesScreen(vm, onBack = null) }
    }
}

@Composable
fun ProgressHistoryScreen(vm: MainViewModel, onBack: () -> Unit, onOpenWorkout: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("History"), onBack)
        HistoryScreen(vm, onOpenWorkout = onOpenWorkout, header = false)
    }
}
