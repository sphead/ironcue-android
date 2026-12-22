package com.repwise.app.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.draw.alpha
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
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
    const val MUSCLE_DETAILS = "progress/muscles/details"
    const val RECORDS = "progress/records"
    const val GOALS = "progress/goals"
    const val BADGES = "progress/badges"
    const val HISTORY = "progress/history"
    // 3D body screens (approved Dec 13).
    const val EXPLORE = "progress/explore?g={g}"
    fun explore(g: String?) = "progress/explore?g=" + (g ?: "")
    const val RECOVERY = "progress/recovery"
    const val MONTH = "progress/month"
    const val SHARE_WEEK = "progress/share"
}

private fun dayText(ms: Long): String =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale(com.repwise.app.engine.I18n.lang)).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ms))

private const val WEEK_MS = 7 * 24 * 3_600_000L

private fun pct(now: Double, before: Double): Int? = if (before <= 0) null else ((now - before) / before * 100).roundToInt()

/** Small header used by the Progress screens: back, title, account. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProgressBar(title: String, onBack: (() -> Unit)?, onOpenAccount: (() -> Unit)? = null) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.ExtraBold, style = if (onBack == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge) },
        navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
        actions = { onOpenAccount?.let { BellButton(); AccountButton(it) } },
        windowInsets = WindowInsets(0, 0, 0, 0),
    )
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = modifier)
}

@Composable
internal fun Sparkline(values: List<Double>, color: Color, modifier: Modifier) {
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

// ------------------------------------------------------------------ home

/**
 * Progress in three tabs: This week (two numbers and the muscles you trained), Lifts (each lift with its trend,
 * then records and badges), and History (by month, with exercise pictures). Same layout as iOS ProgressTabs.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ProgressHome(
    vm: MainViewModel,
    onOpen: (String) -> Unit,
    onOpenBody: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onOpenAccount: () -> Unit,
    onStart: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var lift by remember { mutableStateOf<Long?>(null) }
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ProgressBar(tr("Progress"), onBack = null, onOpenAccount = onOpenAccount)
        Segments(listOf(0 to tr("This week"), 1 to tr("Lifts"), 2 to tr("History")), tab, Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) { tab = it }
        when (tab) {
            0 -> WeekTab(vm, onOpen, onOpenBody, onStart)
            1 -> LiftsTab(vm, onOpen) { lift = it }
            else -> HistoryTab(vm, onOpenWorkout)
        }
    }
    lift?.let { id -> exercises.firstOrNull { it.id == id }?.let { ExercisePage(vm, it) { lift = null } } }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun WeekTab(vm: MainViewModel, onOpen: (String) -> Unit, onOpenBody: () -> Unit, onStart: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val goal by vm.weekGoal.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val body by vm.bodyLog.collectAsStateWithLifecycle()
    var back by rememberSaveable { mutableStateOf(false) }
    var lastWeek by rememberSaveable { mutableStateOf(false) }
    var tapped by remember { mutableStateOf<String?>(null) }
    val now = System.currentTimeMillis()
    val w = remember(history, now / 60_000L) { com.repwise.app.engine.ProgressWeek.compute(history.map { it.workout.startedAt to it.volumeKg }, now) }
    val levels = remember(stats) { com.repwise.app.engine.MuscleWeek.levels(stats.weeklySets, stats.weeklyTarget) }
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "bar") { BarThenAndNow(vm) }
        item(key = "muscles") {
            // Big: the picture across the card (front or back), the line under it.
            val line = com.repwise.app.engine.MuscleWeek.line(levels)
            Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = false) { contentDescription = tr("Muscles this week") + ". " + (line ?: "") }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("This week"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (w.liftedKg > 0) Text(Units.short(w.liftedKg) + " " + tr("{0} lifted", Units.label) + (w.changePct?.let { " · " + (if (it >= 0) "+" else "−") + tr("{0}% vs last week", kotlin.math.abs(it)) } ?: ""),
                                style = MaterialTheme.typography.bodySmall, color = if ((w.changePct ?: -1) >= 0) Brand.Up else Brand.Muted)
                        }
                        Text("${w.workouts}", style = com.repwise.app.ui.theme.numberStyle(44))
                        goal?.let { Text(" " + tr("of {0}", it.target), color = Brand.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp)) }
                    }
                    // Your body (Meshy man or woman, approved Dec 13), front and back: drag sideways to turn; tap a muscle for its sets.
                    val week = if (lastWeek) stats.lastWeekSets else stats.weeklySets
                    val heat = com.repwise.app.engine.MuscleWeek.bodyHeat(week, stats.weeklyTarget)
                    val female by vm.bodyFemale.collectAsStateWithLifecycle()
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Body3D(listOf(BodySlot(female), BodySlot(female, back = true)), Brand.Blue, Modifier.fillMaxWidth().height(340.dp), heat = heat,
                            pulse = if (lastWeek) emptySet() else com.repwise.app.engine.MuscleWeek.behind(heat, stats.workoutsThisWeek),
                            replay = if (lastWeek) 1 else 0, highlight = tapped, focus = tapped, onTap = { tapped = it })
                        WeekWipe(lastWeek, Modifier.matchParentSize())
                    }
                    // Tap a muscle: the camera eases in and a data card slides up; tap beside the body to go back.
                    androidx.compose.animation.AnimatedVisibility(tapped != null,
                        enter = androidx.compose.animation.slideInVertically { it / 2 } + androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.slideOutVertically { it / 2 } + androidx.compose.animation.fadeOut()) {
                        val g = tapped ?: ""
                        val n = week.filter { g in com.repwise.app.engine.MuscleWeek.bodyGroups(it.first) }.maxOfOrNull { it.second } ?: 0
                        MuscleFocusCard(vm, g, n, pro, onOpenPro = { onOpen(ProgressRoutes.RECOVERY) }, onOpen = { onOpen(ProgressRoutes.explore(g)) }, onClose = { tapped = null })
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BodyShortcut(tr("Muscles"), false, pro) { onOpen(ProgressRoutes.explore(null)) }
                        BodyShortcut(tr("Recovery"), true, pro) { onOpen(ProgressRoutes.RECOVERY) }
                        BodyShortcut(tr("Month"), true, pro) { onOpen(ProgressRoutes.MONTH) }
                        BodyShortcut(tr("Share"), false, pro) { onOpen(ProgressRoutes.SHARE_WEEK) }
                    }
                    // What to train next: a big muscle group with nothing yet this week.
                    val nextUp = com.repwise.app.engine.MuscleWeek.behind(com.repwise.app.engine.MuscleWeek.bodyHeat(stats.weeklySets, stats.weeklyTarget), stats.workoutsThisWeek).firstOrNull()
                    val plan by vm.plan.collectAsStateWithLifecycle()
                    val running by vm.activeWorkout.collectAsStateWithLifecycle()
                    if (running == null && plan?.items?.isNotEmpty() == true && goal?.done != true) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("NEXT BEST STEP"), style = MaterialTheme.typography.labelMedium, color = Brand.Link, fontWeight = FontWeight.Bold)
                            Text(nextUp?.let { tr("No {0} yet this week", com.repwise.app.engine.BodyMaps.label(it).lowercase()) } ?: plan?.title.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Button(onClick = onStart, shape = RoundedCornerShape(16.dp), modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Start workout"), fontWeight = FontWeight.Bold) }
                    }
                    // Last week vs this week.
                    TextButton(onClick = { lastWeek = !lastWeek; tapped = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (lastWeek) tr("Show this week") else tr("Show last week"))
                    }
                    Text(line ?: tr("Train and the muscles you work light up here."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        listOf(1.0 to tr("Done this week"), 0.0 to tr("Started")).forEach { (a, l) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(com.repwise.app.engine.BodyMaps.shade(com.repwise.app.engine.BodyMaps.RGB.of(Brand.Blue.toArgb()), a).argb())))
                                Text(l, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
            }
        }
        if (history.isEmpty()) item(key = "empty") {
            Text(tr("Your first week starts with your first workout."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        } else item(key = "balance") { NavLine(tr("Muscle balance"), tr("Sets per muscle and what's behind")) { onOpen(ProgressRoutes.MUSCLES) } }
        item(key = "body") {
            NavLine(tr("Body"), BodyLog.latest(body, BodyMetric.WEIGHT)?.let { BodyLog.format(BodyMetric.WEIGHT, it.value) } ?: tr("Weight and measurements · only you see it"), onClick = onOpenBody)
        }
        if (history.isNotEmpty()) item(key = "goals") {
            NavLine(tr("Goals and monthly recap"), if (pro) tr("Your strength goals and your month in numbers") else tr("Part of Pro"), locked = !pro) { onOpen(ProgressRoutes.GOALS) }
        }
    }
}

/** A shortcut chip under the body card (Pro ones show a lock without Pro). */
@Composable
private fun BodyShortcut(label: String, proOnly: Boolean, pro: Boolean, onClick: () -> Unit) {
    val i = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(onClick = onClick, interactionSource = i, shape = RoundedCornerShape(50), color = Brand.BlueSoft, modifier = Modifier.heightIn(min = 40.dp).squish(i)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Brand.BlueInk, style = MaterialTheme.typography.labelLarge)
            if (proOnly && !pro) Icon(Icons.Filled.Lock, contentDescription = tr("Pro"), tint = Brand.BlueInk, modifier = Modifier.padding(start = 6.dp).size(14.dp))
        }
    }
}

/** Your main barbell lift: the headline, then the bar as it was each month. Nothing to show without a barbell lift. */
@Composable
private fun BarThenAndNow(vm: MainViewModel) {
    val best by vm.bestLifts.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val pick = remember(best, stats, exercises) {
        val barbell = exercises.filter { it.equipType == com.repwise.app.model.EquipType.BARBELL }.map { it.id }.toSet()
        val tracked = stats.tracked.map { it.id }
        best.filter { !it.bodyweightOnly && it.exerciseId in barbell }
            .map { it to com.repwise.app.engine.MonthlyBar.of(vm.exerciseStats(it.exerciseId).sessions.flatMap { d -> d.sets.map { s -> d.at to s.weightKg } }) }
            .filter { it.second.isNotEmpty() }
            .sortedWith(compareByDescending<Pair<com.repwise.app.engine.BestLift, List<com.repwise.app.engine.MonthlyBar.Month>>> { it.second.size }.thenByDescending { it.first.exerciseId in tracked }.thenByDescending { it.first.bestMaxKg })
            .firstOrNull()
    } ?: return
    val (lift, months) = pick
    val loc = java.util.Locale(com.repwise.app.engine.I18n.lang)
    var at by remember(lift.exerciseId, months.size) { mutableStateOf(months.lastIndex) }
    val now = months[at.coerceIn(0, months.lastIndex)]
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        com.repwise.app.engine.MonthlyBar.gain(months)?.let { g ->
            Text(tr("You're lifting {0} more than in {1}", Units.w(g), months.first().month.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, loc)),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        }
        RedCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(lift.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(if (months.size > 1) tr("Your bar, then and now") else tr("Your heaviest this month"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                Text(Units.num(now.kg), style = com.repwise.app.ui.theme.numberStyle(52))
                Text(" " + Units.label, color = Brand.Muted)
            }
            val load = com.repwise.app.engine.Plates.load(now.kg)
            BarbellPicture("l%02d".format(java.util.Locale.ROOT, load.perSide.size.coerceIn(0, 4) * 9), Modifier.fillMaxWidth().height(130.dp))
            Text(if (load.perSide.isEmpty()) tr("Just the bar") else tr("Each side: {0}", load.perSide.joinToString(" + ") { if (it % 1.0 == 0.0) "${it.toInt()}" else "$it" }),
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (months.size > 1) Segments(months.mapIndexed { i, m -> i to m.month.month.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, loc).replaceFirstChar { it.uppercase() } }, at) { at = it }
        }
    }
}

/** The body picture with this week's muscles coloured in: full colour when done, faded when started. */
@Composable
internal fun MuscleWeekPicture(levels: Map<com.repwise.app.model.Muscle, com.repwise.app.engine.MuscleWeek.Level>, back: Boolean, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val side = if (back) "back" else "front"
    val areas = com.repwise.app.engine.MuscleWeek.areaLevels(levels).filterKeys { it.startsWith(side + "_") }
    Box(modifier) {
        listOf("${side}_base" to 1f).plus(areas.toSortedMap().map { (a, l) -> a to if (l == com.repwise.app.engine.MuscleWeek.Level.DONE) 1f else 0.45f }).forEach { (name, alpha) ->
            val id = remember(name) { context.resources.getIdentifier("mw_$name", "drawable", context.packageName) }
            if (id != 0) androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(id), contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(alpha), contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            )
        }
    }
}

// ------------------------------------------------------------------ strength

// ------------------------------------------------------------------ muscles

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
    }
}

// ------------------------------------------------------------------ records

@Composable
internal fun LiftStoryCard(lift: com.repwise.app.engine.BestLift, st: com.repwise.app.engine.LiftStory) {
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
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
internal fun StoryRow(label: String, value: String, at: Long?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            at?.let { Text(dayText(it), style = MaterialTheme.typography.labelSmall, color = Brand.Muted) }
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

private fun groupName(g: String): String = when (g) {
    "chest" -> tr("Chest"); "shoulders" -> tr("Shoulders"); "arms" -> tr("Biceps"); "armsback" -> tr("Triceps"); "core" -> tr("Core")
    "upperback" -> tr("Upper back"); "back" -> tr("Back"); "glutes" -> tr("Glutes"); "legs" -> tr("Quads"); "legsback" -> tr("Hamstrings")
    "calves" -> tr("Calves"); else -> g
}


/** The data card for a tapped muscle (approved Dec 19): recovery ring (Pro), last trained, sets this week, top lift. */
@Composable
fun MuscleFocusCard(vm: MainViewModel, g: String, setsThisWeek: Int, pro: Boolean, onOpenPro: () -> Unit, onOpen: () -> Unit, onClose: () -> Unit) {
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val now = System.currentTimeMillis()
    val f = remember(g, sets, muscleOf, now / 600_000L) { com.repwise.app.engine.BodyMaps.focus(g, sets, muscleOf, now) }
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(com.repwise.app.engine.BodyMaps.label(g), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text(tr("Close")) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(64.dp).clickable(enabled = !pro, onClick = onOpenPro), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { if (pro) f.recovered / 100f else 0f }, modifier = Modifier.fillMaxSize(), color = Brand.Blue, trackColor = Brand.Line, strokeWidth = 6.dp)
                    Text(if (pro) "${f.recovered}%" else tr("Pro"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (pro) (if (f.recovered >= 100) tr("Recovered") else tr("Recovering")) else tr("Recovery details are Pro"), fontWeight = FontWeight.Bold)
                    Text(when (val d = f.daysAgo) { null -> tr("Not trained yet"); 0 -> tr("Last trained today"); 1 -> tr("Last trained yesterday"); else -> tr("Last trained {0} days ago", d) },
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    Text(if (setsThisWeek == 1) tr("1 set this week") else tr("{0} sets this week", setsThisWeek), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    f.topId?.let { id ->
                        val name = exercises.firstOrNull { it.id == id }?.displayName ?: ""
                        Text(tr("Top lift: {0}", "$name · ${Units.w(f.topKg)} × ${f.topReps}"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                }
            }
            TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) { Text(tr("Exercises for it") + " ›") }
        }
    }
}


/** Wipe between weeks (approved Dec 13): a band sweeps across when the week changes. */
@Composable
private fun WeekWipe(trigger: Boolean, modifier: Modifier) {
    val off = motionOff()
    val x = remember { androidx.compose.animation.core.Animatable(-1.2f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(trigger) {
        if (first) { first = false; return@LaunchedEffect }
        if (off) return@LaunchedEffect
        x.snapTo(-0.5f); x.animateTo(1.1f, androidx.compose.animation.core.tween(450))
    }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.clipToBounds()) {
        val w = maxWidth
        Box(Modifier.fillMaxHeight().width(w * 0.5f).offset(x = w * x.value)
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Brand.Blue.copy(alpha = 0f), Brand.Blue.copy(alpha = 0.18f), Brand.Blue.copy(alpha = 0f)))))
    }
}
