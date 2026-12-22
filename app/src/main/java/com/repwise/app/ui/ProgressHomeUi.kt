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
import androidx.compose.material3.TopAppBar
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
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
        actions = { onOpenAccount?.let { BellButton(); AccountButton(it) } },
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
            else -> HistoryTab(vm, onOpen, onOpenWorkout)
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
                        androidx.compose.material3.Button(onClick = onStart, shape = RoundedCornerShape(16.dp), modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Start workout"), fontWeight = FontWeight.Bold) }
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

@Composable
private fun LiftsTab(vm: MainViewModel, onOpen: (String) -> Unit, onLift: (Long) -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val best by vm.bestLifts.collectAsStateWithLifecycle()
    val records by vm.recordHistory.collectAsStateWithLifecycle()
    val xp by vm.xpLevel.collectAsStateWithLifecycle()
    val tracked = stats.tracked.map { it.id }
    // Lifts you track first (in that order), then the rest by estimated max.
    val lifts = remember(best, tracked) {
        best.sortedWith(compareBy<com.repwise.app.engine.BestLift>({ tracked.indexOf(it.exerciseId).let { i -> if (i < 0) Int.MAX_VALUE else i } },
            { if (it.bodyweightOnly) 1 else 0 }, { -it.bestMaxKg })).take(30)
    }
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (lifts.isEmpty()) item { Text(tr("Your lifts show up here after your first workout."), color = Brand.Muted, modifier = Modifier.padding(vertical = 8.dp)) }
        items(lifts, key = { "l" + it.exerciseId }) { l ->
            val series = remember(l.exerciseId, stats) { (stats.e1rmSeries[l.exerciseId] ?: vm.exerciseStats(l.exerciseId).maxSeries).takeLast(10).map { it.value } }
            val up = series.size >= 2 && series.last() > series.first() * 1.005
            val bestText = if (l.bodyweightOnly) tr("Best {0} reps", l.reps) else tr("Best {0}", Units.num(l.weightKg) + " × ${l.reps}")
            Surface(onClick = { onLift(l.exerciseId) }, shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = l.name + ", " + bestText + if (series.size >= 2) ", " + (if (up) tr("going up") else tr("steady")) else ""
                }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White)) { ExerciseThumb(l.name, 44.dp) }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(l.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(bestText, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    if (series.size >= 2) Sparkline(series, if (up) Brand.Up else Brand.Muted, Modifier.width(64.dp).height(22.dp))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Muted)
                }
            }
        }
        item(key = "rb") { SectionLabel(tr("RECORDS AND BADGES"), Modifier.padding(top = 8.dp)) }
        item(key = "wall") {
            NavLine(tr("Records wall"), records.firstOrNull()?.let { tr("{0} records · newest {1}", records.count { it.record.kind != PrKind.HEAVIEST }, it.record.name) } ?: tr("Your records show up here.")) { onOpen(ProgressRoutes.RECORDS) }
        }
        item(key = "badges") { NavLine(tr("Badges and level"), if (xp.total > 0) tr("Level {0}", xp.level) else tr("Earn badges as you train")) { onOpen(ProgressRoutes.BADGES) } }
        item(key = "strength") { NavLine(tr("Strength chart"), tr("Estimated max for your main lifts")) { onOpen(ProgressRoutes.STRENGTH) } }
    }
}

@Composable
private fun HistoryTab(vm: MainViewModel, onOpen: (String) -> Unit, onOpenWorkout: (Long) -> Unit) {
    val history by vm.history.collectAsStateWithLifecycle()
    val records by vm.recordHistory.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val months = remember(history) { history.groupBy { Instant.ofEpochMilli(it.workout.startedAt).atZone(zone).toLocalDate().withDayOfMonth(1) }.toSortedMap(compareByDescending { it }) }
    val recs = remember(records) { records.filter { it.record.kind != PrKind.HEAVIEST }.groupingBy { it.workoutId }.eachCount() }
    val loc = Locale(com.repwise.app.engine.I18n.lang)
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (history.isEmpty()) item { Text(tr("Finished workouts will show up here."), color = Brand.Muted, modifier = Modifier.padding(vertical = 8.dp)) }
        else item(key = "cal") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = { onOpen(ProgressRoutes.HISTORY) }) { Text(tr("Calendar")) } }
        }
        months.forEach { (m, items) ->
            val sameYear = m.year == java.time.LocalDate.now().year
            item(key = "m$m") {
                SectionLabel((m.format(java.time.format.DateTimeFormatter.ofPattern(if (sameYear) "LLLL" else "LLLL yyyy", loc)) + " · " +
                    (if (items.size == 1) tr("1 workout") else tr("{0} workouts", items.size))).uppercase(), Modifier.padding(top = 6.dp))
            }
            items(items.sortedByDescending { it.workout.startedAt }, key = { "h" + it.workout.id }) { h ->
                val date = Instant.ofEpochMilli(h.workout.startedAt).atZone(zone).toLocalDate()
                val n = recs[h.workout.id] ?: 0
                val line = tr("{0} min · {1} sets", h.durationMin, h.setCount) + if (n == 0) "" else " · 🏆 " + (if (n == 1) tr("1 record") else tr("{0} records", n))
                Surface(onClick = { onOpenWorkout(h.workout.id) }, shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
                    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                        contentDescription = h.workout.title + ", " + date.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", loc)) + ", " + line + ", " + h.exercises.take(4).joinToString(", ")
                    }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, loc).uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                            Text(date.dayOfMonth.toString(), style = com.repwise.app.ui.theme.numberStyle(26))
                        }
                        Column(Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(h.workout.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(line, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                h.exercises.take(4).forEach { e -> Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Color.White)) { ExerciseThumb(e, 26.dp) } }
                                if (h.exercises.size > 4) Text("+${h.exercises.size - 4}", style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                            }
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Muted)
                    }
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
                Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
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
                Text(tr("Latest {0} · Best {1}", Units.w(latest), Units.w(best)), style = MaterialTheme.typography.labelLarge, color = Brand.Link)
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
fun ProgressMusclesScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit, onOpenDetails: () -> Unit = {}) {
    // Short version (approved Dec 19): the map, the 7/30/90 switch, one sentence and one button. The numbers live on a details screen.
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("Muscle balance"), onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { BodyBalanceCard(vm, onOpenPro) }
            item { NavLine(tr("See details"), tr("Sets per muscle and your week")) { onOpenDetails() } }
        }
    }
}

@Composable
fun MuscleDetailsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(tr("Details"), onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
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
            stats.review?.let { r ->
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tr("Your week in review"), style = MaterialTheme.typography.titleSmall)
                            Text(tr("{0}/{1} sessions · {2} volume", r.sessions, r.targetSessions, Units.whole(r.volumeKg)) +
                                (if (r.prevVolumeKg > 0) tr(" ({0} vs last week)", pctChange(r.volumeKg, r.prevVolumeKg)) else ""), style = MaterialTheme.typography.bodyMedium)
                            if (r.undertrained.isNotEmpty()) Text(tr("Under target: {0}", r.undertrained.joinToString { it.label }), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                    }
                }
            }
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
            FullBodyBadgeCard(vm)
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
