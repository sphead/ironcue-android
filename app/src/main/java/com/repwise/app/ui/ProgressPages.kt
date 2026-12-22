package com.repwise.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.Radar
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Focus
import com.repwise.app.ui.theme.numberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.repwise.app.GoalView
import com.repwise.app.HistoryItem
import com.repwise.app.data.SetEntity
import com.repwise.app.engine.*
import com.repwise.app.model.Muscle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DayStyle
import java.util.Locale
import kotlin.math.roundToInt

/*
 * The pages behind Progress, as approved on Dec 21. Same as iOS ProgressPages.swift.
 */

private const val DAY = 86_400_000L
private fun loc() = Locale(I18n.lang)
private fun monthName(m: java.time.Month, full: Boolean = true) = m.getDisplayName(if (full) DayStyle.FULL_STANDALONE else DayStyle.SHORT_STANDALONE, loc()).replaceFirstChar { it.uppercase() }

@Composable
internal fun PillChip(label: String, selected: Boolean, onClick: () -> Unit) = FilterChip(selected, onClick, { Text(label, maxLines = 1) })

/** A line you can read at a glance: soft fill under it, a white dot on the newest point. */
internal fun DrawScope.drawTrend(ys: List<Float>, color: Color) {
    if (ys.size < 2) return
    val step = (size.width - 14.dp.toPx()) / (ys.size - 1)
    fun x(i: Int) = 4.dp.toPx() + i * step
    val line = Path().apply { ys.forEachIndexed { i, y -> if (i == 0) moveTo(x(0), y) else lineTo(x(i), y) } }
    val fill = Path().apply { addPath(line); lineTo(x(ys.lastIndex), size.height); lineTo(x(0), size.height); close() }
    drawPath(fill, color.copy(alpha = 0.18f))
    drawPath(line, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    val end = androidx.compose.ui.geometry.Offset(x(ys.lastIndex), ys.last())
    drawCircle(color, 8.dp.toPx(), end); drawCircle(Color.White, 5.5.dp.toPx(), end)
}

@Composable
internal fun TrendChart(values: List<Double>, modifier: Modifier = Modifier) {
    val line = Brand.Link
    val text = values.joinToString(", ") { Units.w(it) }
    Canvas(modifier.semantics { contentDescription = tr("Chart") + ": " + text }) {
        if (values.size < 2) return@Canvas
        val lo = values.min(); val span = (values.max() - lo).takeIf { it > 0 } ?: 1.0
        drawTrend(values.map { (size.height * 0.88f - (it - lo) / span * size.height * 0.72f).toFloat() }, line)
    }
}

/** One line to another page: icon, title, a line. */
@Composable
internal fun NavLine(title: String, sub: String?, locked: Boolean = false, icon: ImageVector = Icons.Filled.BarChart, onClick: () -> Unit) =
    Rows({ CardRow(icon, title, sub, onClick) { if (locked) Text("Pro", style = MaterialTheme.typography.labelLarge, color = Brand.Link) else RowArrow() } })

@Composable
fun LockedCard(title: String, blurb: String, onUnlock: () -> Unit) = NavLine(title, blurb, locked = true, icon = Icons.Filled.AutoAwesome, onClick = onUnlock)

@Composable
private fun Screen(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize()) {
    TopAppBar(title = { Text(title) }, navigationIcon = { BackKey(onBack) }, actions = actions, windowInsets = WindowInsets(0, 0, 0, 0))
    PageBody(Modifier.weight(1f), content = content)
}

/** A small plate with something in its middle (dates, places on a list). */
@Composable
internal fun MiniPlate(text: String, gold: Boolean, size: Dp = 44.dp) = Box(Modifier.size(size), contentAlignment = Alignment.Center) {
    HexMedal("", if (gold) 4 else 3, true, size)
    Text(text, style = numberStyle((size.value * 0.36f).toInt()), color = Color.White)
}

// ---------------------------------------------------------------- Lifts

/** Your fastest growing lift on the bar, then every lift with its trend, then records, badges and the strength chart. */
@Composable
internal fun LiftsTab(vm: MainViewModel, onOpen: (String) -> Unit, onLift: (Long) -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val best by vm.bestLifts.collectAsStateWithLifecycle()
    val records by vm.recordHistory.collectAsStateWithLifecycle()
    val xp by vm.xpLevel.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val tracked = stats.tracked.map { it.id }
    // Lifts you track first (in that order), then the rest by estimated max.
    val lifts = remember(best, tracked) {
        best.sortedWith(compareBy<BestLift>({ tracked.indexOf(it.exerciseId).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { if (it.bodyweightOnly) 1 else 0 }, { -it.bestMaxKg })).take(30)
    }
    fun series(id: Long) = (stats.e1rmSeries[id] ?: vm.exerciseStats(id).maxSeries).takeLast(10).map { it.value }
    val star = remember(lifts, stats, exercises) {
        val barbell = exercises.filter { it.equipType == com.repwise.app.model.EquipType.BARBELL }.map { it.id }.toSet()
        lifts.filter { !it.bodyweightOnly && it.exerciseId in barbell }
            .map { it to MonthlyBar.of(vm.exerciseStats(it.exerciseId).sessions.flatMap { d -> d.sets.map { s -> d.at to s.weightKg } }) }
            .filter { it.second.size > 1 }.maxByOrNull { (_, m) -> (m.last().kg - m.first().kg) / m.first().kg.coerceAtLeast(1.0) }?.takeIf { (_, m) -> m.last().kg > m.first().kg }
    }
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (lifts.isEmpty()) item { EmptyState(tr("Your lifts show up here"), tr("Finish one workout and each lift gets its own line.")) }
        star?.let { (l, m) ->
            item(key = "star") {
                RedCard(Modifier.clip(RoundedCornerShape(20.dp)).clickable { onLift(l.exerciseId) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        IconTile(Icons.Filled.FitnessCenter)
                        Column(Modifier.weight(1f)) { Text(l.name, style = MaterialTheme.typography.titleLarge); Small(tr("Your fastest growing lift")) }
                    }
                    BarbellPicture("l%02d".format(Locale.ROOT, Plates.load(m.last().kg).perSide.size.coerceIn(0, 4) * 9), Modifier.fillMaxWidth().height(150.dp))
                    Row {
                        Small(tr("{0} in {1}", Units.w(m.first().kg), monthName(m.first().month.month)), Modifier.weight(1f))
                        Text(tr("{0} now", Units.w(m.last().kg)), style = MaterialTheme.typography.titleSmall, color = Brand.Up)
                    }
                }
            }
        }
        if (lifts.isNotEmpty()) item(key = "all") {
            Rows(*lifts.map { l -> @Composable {
                val s = remember(l.exerciseId, stats) { series(l.exerciseId) }
                val up = s.size >= 2 && s.last() > s.first() * 1.005
                val bestText = if (l.bodyweightOnly) tr("Best {0} reps", l.reps) else tr("Best {0}", Units.num(l.weightKg) + " × ${l.reps}")
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onLift(l.exerciseId) }.heightIn(min = 64.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(13.dp)).background(Color.White)) { ExerciseThumb(l.name, 44.dp) }
                    Column(Modifier.weight(1f)) {
                        Text(l.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Small(bestText + if (s.size >= 2) " · " + (if (up) tr("going up") else tr("steady")) else "")
                    }
                    if (s.size >= 2) TrendChart(s, Modifier.width(78.dp).height(40.dp).clearAndSetSemantics {})
                }
            } }.toTypedArray())
        }
        item(key = "more") { Label(tr("More")) }
        item(key = "links") {
            Rows(
                { CardRow(Icons.Filled.EmojiEvents, tr("Records wall"), records.firstOrNull()?.let { tr("{0} records · newest {1}", records.count { r -> r.record.kind != PrKind.HEAVIEST }, it.record.name) } ?: tr("Your records show up here."), { onOpen(ProgressRoutes.RECORDS) }) },
                { CardRow(Icons.Filled.MilitaryTech, tr("Badges and level"), if (xp.total > 0) tr("Level {0}", xp.level) else tr("Earn badges as you train"), { onOpen(ProgressRoutes.BADGES) }) },
                { CardRow(Icons.AutoMirrored.Filled.ShowChart, tr("Strength chart"), tr("Estimated max for your main lifts"), { onOpen(ProgressRoutes.STRENGTH) }) },
            )
        }
    }
}

// ---------------------------------------------------------------- History

/** A month of plates: red = you trained, gold = you set a record that day. Then that month's workouts. */
@Composable
internal fun HistoryTab(vm: MainViewModel, onOpenWorkout: (Long) -> Unit) {
    val history by vm.history.collectAsStateWithLifecycle()
    val records by vm.recordHistory.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    fun day(h: HistoryItem) = Instant.ofEpochMilli(h.workout.startedAt).atZone(zone).toLocalDate()
    val byDay = remember(history) { history.groupBy { day(it) } }
    val recs = remember(records) { records.filter { it.record.kind != PrKind.HEAVIEST }.groupingBy { it.workoutId }.eachCount() }
    val now = java.time.YearMonth.now()
    val firstMonth = remember(byDay) { byDay.keys.minOrNull()?.let { java.time.YearMonth.from(it) } ?: now }
    var at by rememberSaveable { mutableStateOf(0) }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val month = now.minusMonths(at.toLong())
    val inMonth = history.filter { java.time.YearMonth.from(day(it)) == month }.sortedByDescending { it.workout.startedAt }
    val shown = picked?.let { byDay[it] } ?: inMonth
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "cal") {
            RedCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { at++; picked = null }, enabled = month > firstMonth) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Previous month")) }
                    Text(monthName(month.month) + (if (month.year == now.year) "" else " ${month.year}") + " · " + (if (inMonth.size == 1) tr("1 workout") else tr("{0} workouts", inMonth.size)),
                        Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                    IconButton(onClick = { at = maxOf(0, at - 1); picked = null }, enabled = at > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Next month")) }
                }
                Row(Modifier.fillMaxWidth()) {
                    java.time.DayOfWeek.entries.forEach { d -> Text(d.getDisplayName(DayStyle.NARROW, loc()), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, textAlign = TextAlign.Center) }
                }
                val lead = month.atDay(1).dayOfWeek.value - 1
                val today = LocalDate.now()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (week in 0 until (lead + month.lengthOfMonth() + 6) / 7) Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val n = week * 7 + col - lead + 1
                            Box(Modifier.weight(1f).height(46.dp), contentAlignment = Alignment.Center) {
                                if (n in 1..month.lengthOfMonth()) {
                                    val date = month.atDay(n); val done = byDay[date]
                                    if (done != null) {
                                        val gold = done.any { (recs[it.workout.id] ?: 0) > 0 }
                                        Box(Modifier.clip(CircleShape).clickable(onClickLabel = tr("Open")) { if (done.size == 1) onOpenWorkout(done[0].workout.id) else picked = if (picked == date) null else date }
                                            .semantics { contentDescription = tr("{0}: trained", n) + if (gold) ", " + tr("New record") else "" }) { MiniPlate("$n", gold, 44.dp) }
                                    } else Box(Modifier.size(40.dp).then(if (date == today) Modifier.border(2.dp, Brand.Link, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                                        Text("$n", style = MaterialTheme.typography.bodyMedium, color = if (date > today) Brand.Muted.copy(alpha = 0.5f) else Brand.Muted)
                                    }
                                }
                            }
                        }
                    }
                }
                Small(tr("Gold = you set a record that day"), Modifier.fillMaxWidth(), center = true)
            }
        }
        if (history.isEmpty()) item { EmptyState(tr("Your bar is waiting"), tr("Finished workouts will show up here.")) }
        else if (shown.isEmpty()) item { Small(tr("No workouts this month."), Modifier.fillMaxWidth(), center = true) }
        else item(key = "list$month$picked") {
            Rows(*shown.map { h -> @Composable {
                val n = recs[h.workout.id] ?: 0; val date = day(h)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpenWorkout(h.workout.id) }.heightIn(min = 64.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {
                    contentDescription = h.workout.title + ", " + date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", loc()))
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    MiniPlate("${date.dayOfMonth}", n > 0, 46.dp)
                    Column(Modifier.weight(1f)) {
                        Text(h.workout.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Small(tr("{0} min · {1} sets", h.durationMin, h.setCount) + if (n == 0) "" else " · " + (if (n == 1) tr("1 record") else tr("{0} records", n)))
                    }
                    RowArrow()
                }
            } }.toTypedArray())
        }
    }
}

@Composable
fun ProgressHistoryScreen(vm: MainViewModel, onBack: () -> Unit, onOpenWorkout: (Long) -> Unit) = Column(Modifier.fillMaxSize()) {
    ProgressBar(tr("History"), onBack)
    HistoryTab(vm, onOpenWorkout)
}

// ---------------------------------------------------------------- Strength

@Composable
fun ProgressStrengthScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var range by rememberSaveable { mutableStateOf(1) }
    Screen(tr("Strength"), onBack) {
        if (stats.tracked.isEmpty()) { EmptyState(tr("No strength trend yet"), tr("Log a weighted exercise to see your strength trend.")); return@Screen }
        val sel = stats.tracked.firstOrNull { it.id == selected } ?: stats.tracked.first()
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { stats.tracked.forEach { ex -> PillChip(ex.name, ex.id == sel.id) { selected = ex.id } } }
        val all = stats.e1rmSeries[sel.id].orEmpty()
        val weeks = listOf(4, 12, null)[range]
        val cutoff = weeks?.let { System.currentTimeMillis() - it * 7 * DAY }
        val points = if (cutoff == null) all else all.filter { it.timestamp >= cutoff }.let { if (it.size < 2 && all.size >= 2) all.takeLast(2) else it }
        RedCard {
            Label(tr("Estimated max"))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(points.lastOrNull()?.let { Units.num(it.value) } ?: "–", style = numberStyle(72))
                Column {
                    Text(Units.label, style = MaterialTheme.typography.titleSmall)
                    if (points.size >= 2) {
                        val d = points.last().value - points.first().value
                        val span = weeks?.let { tr("{0} weeks", it) } ?: tr("all your workouts")
                        Small(if (d >= 0) tr("Up {0} in {1}", Units.w(d), span) else tr("Down {0} in {1}", Units.w(-d), span), color = if (d > 0) Brand.Up else Brand.Muted)
                    }
                }
            }
            if (points.size < 2) Small(tr("Log one more session of this exercise to see a trend.")) else {
                LineChart(points, Modifier.fillMaxWidth().height(170.dp))
                Row {
                    fun m(t: Long) = monthName(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).month, false)
                    Small(m(points.first().timestamp), Modifier.weight(1f)); Small(m(points.last().timestamp))
                }
            }
            Segments(listOf(tr("4 weeks"), tr("12 weeks"), tr("All")).mapIndexed { i, l -> i to l }, range) { range = it }
        }
        stats.forecasts[sel.id]?.let { f ->
            if (pro) {
                RedCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Ring(f.milestone?.let { (f.currentE1rm / it).toFloat() } ?: 0f, 92.dp, width = 7.dp) { MiniPlate(f.milestone?.let { Units.num(it) } ?: "–", false, 74.dp) }
                        Column(Modifier.weight(1f)) {
                            Text(f.milestone?.let { tr("Next milestone: {0}", Units.w(it)) } ?: tr("Next milestone"), style = MaterialTheme.typography.titleSmall)
                            ForecastText(f)
                        }
                    }
                }
                Small(tr("An estimate from your logs, not a promise."))
            } else LockedCard(tr("Next milestone"), tr("See when you'll hit your next milestone"), onOpenPro)
        }
        if (pro) AdvancedChartsSection(vm, stats)
        else NavLine(tr("Advanced charts"), tr("Rep maxes and volume"), locked = true, icon = Icons.AutoMirrored.Filled.ShowChart, onClick = onOpenPro)
    }
}

// ---------------------------------------------------------------- Records

/** What's new this week in gold, then every lift's best set. Tap one for its story. */
@Composable
fun ProgressRecordsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenWorkout: (Long) -> Unit, onOpenBadges: () -> Unit) {
    val best by vm.bestLifts.collectAsStateWithLifecycle()
    val logged by vm.loggedSets.collectAsStateWithLifecycle()
    val exs by vm.exercises.collectAsStateWithLifecycle()
    val showTop by vm.showTopLifts.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val muscleOf = remember(exs) { exs.associate { it.id to it.muscle } }
    var group by remember { mutableStateOf<MuscleGroup?>(null) }
    var open by remember { mutableStateOf<BestLift?>(null) }
    val now = System.currentTimeMillis()
    LaunchedEffect(best) { if (showTop) vm.setShowTopLifts(true) }
    val list = remember(best, muscleOf, group) { RecordsWall.list(best, muscleOf, group) }
    val newest = remember(best) { best.filter { RecordsWall.isNew(it, now) }.maxByOrNull { it.bestMaxKg } }
    fun value(r: BestLift) = if (r.bodyweightOnly) tr("{0} reps", r.reps) else "${Units.num(r.weightKg)} × ${r.reps}"
    Screen(tr("Records"), onBack) {
        if (best.isEmpty()) { EmptyState(tr("Your records show up here"), tr("Your best set on every exercise shows up here.")); return@Screen }
        newest?.let { r ->
            Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Gold.copy(alpha = 0.55f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(contentAlignment = Alignment.Center) { HexMedal("", 4, true, 100.dp); Icon(Icons.Filled.EmojiEvents, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                        Column(Modifier.weight(1f)) { Label(tr("New this week"), Brand.Gold); Text(r.name, style = MaterialTheme.typography.titleLarge); Text(value(r), style = numberStyle(40)) }
                    }
                    BigButton(tr("Share record"), quiet = true) { ShareCards.shareRecord(context, r) }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillChip(tr("All"), group == null) { group = null }
            Radar.axes.forEach { g -> PillChip(g.label, group == g) { group = g } }
        }
        if (list.isEmpty()) Small(tr("No records here yet."))
        else Rows(*list.map { r -> @Composable {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { open = r }.heightIn(min = 64.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(contentAlignment = Alignment.Center) { HexMedal("", if (RecordsWall.isNew(r, now)) 4 else 2, true, 46.dp); Icon(if (r.bodyweightOnly) Icons.Filled.AccessibilityNew else Icons.Filled.FitnessCenter, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
                Column(Modifier.weight(1f)) { Text(r.name, style = MaterialTheme.typography.titleSmall); Small(Instant.ofEpochMilli(r.at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", loc()))) }
                Text(value(r), style = MaterialTheme.typography.titleSmall)
            }
        } }.toTypedArray())
        if (account != null) Rows({ SwitchRow(null, tr("Show my top 3 on my profile"), null, showTop) { vm.setShowTopLifts(it) } })
        NavLine(tr("Badges and level"), null, icon = Icons.Filled.MilitaryTech, onClick = onOpenBadges)
    }
    open?.let { r ->
        val story = remember(logged, r.exerciseId) { LiftStories.of(logged, r.exerciseId, now) }
        FullPage(r.name, { open = null }, bottom = { BigButton(tr("Share record")) { ShareCards.shareRecord(context, r) } }) { if (story != null) LiftStoryCard(r, story) else RedCard { Text(value(r), style = numberStyle(48)) } }
    }
}

// ---------------------------------------------------------------- Badges and level

/** The four badges on your trophy bar: the ones you chose, then your best. Kept on this phone. */
object TrophyBar {
    private var ids by mutableStateOf<List<String>?>(null)
    private fun prefs(c: android.content.Context) = c.getSharedPreferences("display", android.content.Context.MODE_PRIVATE)
    fun load(c: android.content.Context) { if (ids == null) ids = prefs(c).getString("trophyBar", "").orEmpty().split(',').filter { id -> Achievements.all.any { it.id == id } } }
    fun chosen(id: String) = ids.orEmpty().contains(id)
    fun put(c: android.content.Context, id: String) { ids = (listOf(id) + ids.orEmpty().filter { it != id }).take(4); prefs(c).edit().putString("trophyBar", ids!!.joinToString(",")).apply() }
    /** Best first: the biggest plate goes on the inside. */
    fun of(earned: List<EarnedBadge>): List<EarnedBadge> {
        val mine = ids.orEmpty().mapNotNull { id -> earned.firstOrNull { it.def.id == id } }
        return (mine + earned.sortedByDescending { it.def.tier }).distinctBy { it.def.id }.take(4).sortedByDescending { it.def.tier }
    }
}

/** A bar holding badge plates in their own metals. */
@Composable
fun TrophyBarPicture(tiers: List<Int>, modifier: Modifier) {
    val ctx = LocalContext.current
    val names = listOf("l00") + tiers.take(4).mapIndexed { i, t -> "y$i${t.coerceIn(0, 4)}" }
    val images by produceState(emptyList<androidx.compose.ui.graphics.ImageBitmap>(), names) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { names.mapNotNull { BarbellArt.load(ctx, it) } }
    }
    Box(modifier, contentAlignment = Alignment.Center) { images.forEach { Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit, colorFilter = BarbellArt.filter) } }
}

private fun kindTitle(k: BadgeKind) = when (k) {
    BadgeKind.WORKOUTS -> tr("Workouts"); BadgeKind.STREAK -> tr("Streaks"); BadgeKind.VOLUME -> tr("Weight lifted"); BadgeKind.RECORDS -> tr("Records"); BadgeKind.PLATE_CLUB -> tr("Plate clubs")
    BadgeKind.WARMED_UP, BadgeKind.BALANCED, BadgeKind.EASY_WEEK -> tr("Training smart"); BadgeKind.GYM_PARTNER, BadgeKind.CREW_GOAL, BadgeKind.GOOD_SPORT -> tr("Together")
    else -> tr("Milestones")
}

@Composable
fun ProgressBadgesScreen(vm: MainViewModel, onBack: () -> Unit) {
    val xp by vm.xpLevel.collectAsStateWithLifecycle()
    val trophies by vm.trophies.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var open by remember { mutableStateOf<EarnedBadge?>(null) }
    LaunchedEffect(Unit) { TrophyBar.load(context) }
    val t = trophies
    val top = t?.let { TrophyBar.of(it.earned) }.orEmpty()
    Screen(tr("Badges and level"), onBack, actions = { top.firstOrNull()?.let { b -> IconButton(onClick = { ShareCards.shareBadge(context, b) }) { Icon(Icons.Filled.Share, tr("Share")) } } }) {
        if (t == null) { Skeleton(); return@Screen }
        TrophyBarPicture(top.map { it.def.tier }, Modifier.fillMaxWidth().height(176.dp).semantics { contentDescription = tr("Your trophy bar") + ": " + top.joinToString { it.def.title() } })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(tr("Your trophy bar"), style = MaterialTheme.typography.titleLarge); Small(if (top.isEmpty()) tr("Finish a workout to earn your first badge.") else tr("Your best badges")) }
            Text("${xp.level}", style = numberStyle(46)); Small(" " + tr("level"))
        }
        Meter(xp.fraction)
        Small(tr("{0} XP to level {1}", xp.needed - xp.into, xp.level + 1))
        if (t.next.isNotEmpty()) {
            Label(tr("Up next"))
            t.next.take(3).forEach { p -> RedCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    HexMedal(p.def.medal(), p.def.tier, true, 62.dp)
                    Column(Modifier.weight(1f)) { Text(p.def.title(), style = MaterialTheme.typography.titleSmall); Small(when (p.def.kind) {
                        BadgeKind.STREAK -> tr("Hit your weekly goal {0} weeks in a row", p.def.threshold)
                        else -> tr("{0} to go", if (p.def.kind == BadgeKind.VOLUME || p.def.kind == BadgeKind.PLATE_CLUB) Units.whole(p.target - p.current) else "${(p.target - p.current).toLong().coerceAtLeast(1)}")
                    }) }
                    val big = p.def.kind == BadgeKind.VOLUME || p.def.kind == BadgeKind.PLATE_CLUB
                    Text(if (big) "${(p.fraction * 100).toInt()}%" else "${p.current.toLong()}/${p.target.toLong()}", style = numberStyle(30))
                }
                Meter(p.fraction)
            } }
        }
        streak?.let { NoteCard(Icons.Filled.LocalFireDepartment, if (it.weeks == 0) tr("Start a streak this week") else tr("{0}-week streak", it.weeks), tr("Weeks count, not days: hit your {0} sessions any time this week.", it.target)) }
        val earned = t.earned.associateBy { it.def.id }
        // Surprise badges only show once you have them.
        val hidden = setOf(BadgeKind.COMEBACK, BadgeKind.CHIN_UP, BadgeKind.YEAR, BadgeKind.EASY_WEEK, BadgeKind.FINISHER)
        Achievements.all.groupBy { kindTitle(it.kind) }.forEach { (title, all) ->
            val defs = all.filter { it.id in earned || it.kind !in hidden }
            if (defs.isEmpty()) return@forEach
            RedCard {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Small(tr("{0} of {1} earned", defs.count { it.id in earned }, defs.size))
                defs.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { d ->
                            val e = earned[d.id]
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(enabled = e != null) { open = e }.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                HexMedal(d.medal(), d.tier, e != null, 92.dp)
                                Text(d.title(), style = MaterialTheme.typography.labelMedium, color = if (e != null) Brand.Ink else Brand.Muted, textAlign = TextAlign.Center, maxLines = 2)
                                Small(e?.let { Instant.ofEpochMilli(it.earnedAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", loc())) } ?: tr("Not yet"))
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        FullBodyBadgeCard(vm)
    }
    open?.let { b -> BadgeDialog(b, onShare = { ShareCards.shareBadge(context, b) }, earned = t?.earned.orEmpty().map { it.def.id }.toSet(), onDismiss = { open = null }) }
}

/** Every muscle group in one week: which ones are left. */
@Composable
fun FullBodyBadgeCard(vm: MainViewModel) {
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    val now = System.currentTimeMillis()
    val per = remember(sets, muscleOf) { BodyMaps.setsPerGroup(sets, muscleOf, BodyMaps.weekStart(now), now + 1) }
    val hit = BodyMaps.groups.filter { (per[it] ?: 0) > 0 }; val missing = BodyMaps.groups - hit.toSet()
    RedCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BodyThumb(hit.associateWith { 1.0 }, female, Modifier.width(120.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Full body week"), style = MaterialTheme.typography.titleSmall)
                Small(if (missing.isEmpty()) tr("Every muscle group trained this week. Nice work.") else tr("Left: {0}", missing.take(4).joinToString(", ") { BodyMaps.label(it).lowercase() }), color = if (missing.isEmpty()) Brand.Up else Brand.Muted)
            }
            Text("${hit.size}/${BodyMaps.groups.size}", style = numberStyle(30))
        }
        Meter(hit.size.toFloat() / BodyMaps.groups.size)
    }
}

// ---------------------------------------------------------------- Goals and recap

@Composable
fun ProgressGoalsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val recap by vm.recap.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    var add by remember { mutableStateOf(false) }
    Screen(tr("Goals and recap"), onBack) {
        if (pro) {
            goals.forEach { g -> GoalCard(g) { vm.removeGoal(g.goal.exerciseId) } }
            if (goals.isEmpty()) EmptyState(tr("No goals yet"), tr("Set a target like \"Bench 100 kg by June\" and I'll tell you each week if you're on track."))
            BigButton("+ " + tr("Add goal"), quiet = true) { add = true }
        } else NavLine(tr("Strength goals"), tr("\"Bench 100 kg by June\" tracking, with a forecast of when you'll get there."), locked = true, icon = Icons.Filled.Flag, onClick = onOpenPro)
        recap?.takeIf { it.workouts > 0 }?.let { r -> MonthSoFar(r, history, pro) }
        ProTeasers.forecast(stats)?.let { NavLine(tr("Plateau forecast"), it, locked = !pro, icon = Icons.Filled.Warning) { if (pro) onBack() else onOpenPro() } }
        if (!pro) NavLine(tr("Monthly recap"), ProTeasers.recap(recap, monthName(LocalDate.now().month)) ?: tr("Your month in numbers: volume, records, biggest gains."), locked = true, icon = Icons.Filled.CalendarMonth, onClick = onOpenPro)
    }
    if (add) AddGoalDialog(vm) { add = false }
}

/** The goal in a ring: how close, by when, and whether you're on track. */
@Composable
private fun GoalCard(g: GoalView, onRemove: () -> Unit) {
    val part = g.status.currentKg?.let { (it / g.goal.targetKg.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f) } ?: 0f
    val color = when (g.status.state) { GoalState.ACHIEVED, GoalState.ON_TRACK -> Brand.Up; GoalState.BEHIND, GoalState.MISSED -> Brand.Warn; GoalState.NEED_DATA -> Brand.Muted }
    var asking by remember { mutableStateOf(false) }
    RedCard(hot = true) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Ring(part, 112.dp, width = 8.dp) { MiniPlate("${(part * 100).toInt()}%", false, 92.dp) }
            Column(Modifier.weight(1f)) {
                Text(g.name, style = MaterialTheme.typography.titleLarge)
                val by = Instant.ofEpochMilli(g.goal.deadline).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", loc()))
                Small(g.status.currentKg?.let { tr("{0} of {1} estimated max, by {2}", Units.num(it), Units.w(g.goal.targetKg), by) } ?: tr("{0} by {1}", Units.w(g.goal.targetKg), by))
            }
            IconButton(onClick = { asking = true }) { Icon(Icons.Filled.Close, tr("Remove goal"), tint = Brand.Muted) }
        }
        Small(g.status.message, color = color)
    }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, title = { Text(tr("Remove this goal?")) }, text = { Text(tr("Your workouts stay. Only the target goes away.")) },
        confirmButton = { Button(onClick = { asking = false; onRemove() }) { Text(tr("Remove goal")) } }, dismissButton = { TextButton(onClick = { asking = false }) { Text(tr("Keep it")) } })
}

/** This month in three numbers, and (Pro) its weeks as bars. */
@Composable
private fun MonthSoFar(r: MonthlyRecap, history: List<HistoryItem>, pro: Boolean) = RedCard {
    Label(tr("{0} so far", monthName(LocalDate.now().month)), Brand.Link)
    Row(Modifier.fillMaxWidth()) {
        listOf("${r.workouts}" to (if (r.workouts == 1) tr("workout") else tr("workouts")), "${r.records}" to (if (r.records == 1) tr("record") else tr("records")), Units.short(r.volumeKg) to Units.label).forEach { (n, l) ->
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) { Text(n, style = numberStyle(44)); Small(l) }
        }
    }
    if (pro) {
        val bits = listOfNotNull(r.bestLift?.let { tr("Biggest gain: {0}, +{1}% estimated max", it.name, it.pct.roundToInt()) }, r.topMuscle?.let { tr("Most trained: {0}", it.label.lowercase()) })
        if (bits.isNotEmpty()) Small(bits.joinToString(". "))
        val zone = ZoneId.systemDefault(); val first = LocalDate.now().withDayOfMonth(1); val nowWeek = (LocalDate.now().dayOfMonth - 1) / 7
        val weeks = (0..nowWeek).map { w -> history.filter { val d = Instant.ofEpochMilli(it.workout.startedAt).atZone(zone).toLocalDate(); d >= first && (d.dayOfMonth - 1) / 7 == w }.sumOf { it.volumeKg } }
        if (weeks.size > 1 && weeks.max() > 0) WeekBars(weeks, weeks.indices.map { if (it == nowWeek) tr("Now") else tr("Wk {0}", it + 1) })
    }
}

/** Soft bars, the newest one bright. */
@Composable
internal fun WeekBars(values: List<Double>, labels: List<String>) = Row(Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
    val top = values.max().coerceAtLeast(1.0)
    values.forEachIndexed { i, v ->
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = labels[i] + ": " + Units.whole(v) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth().height((112 * (v / top)).coerceAtLeast(4.0).dp).clip(RoundedCornerShape(8.dp)).background(if (i == values.lastIndex) Brand.Blue else Brand.Blue.copy(alpha = 0.35f)))
            Text(labels[i], style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 1)
        }
    }
}

/** New strength goal: the lift, a target with − and +, and by when. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AddGoalDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val options: List<ExerciseInfo> = remember(stats, exercises) { stats.tracked.map { it.toInfo() }.ifEmpty { exercises.map { it.toInfo() }.filter { it.isCompound && it.equipType != com.repwise.app.model.EquipType.BODYWEIGHT } } }
    var exId by remember { mutableStateOf<Long?>(options.firstOrNull()?.id) }
    var choosing by remember { mutableStateOf(false) }
    val now = exId?.let { stats.e1rmSeries[it] }?.lastOrNull()?.value
    val step = if (Units.lbs) 5.0 else 2.5
    // Starts a little above where you are, on a round number.
    var target by remember(exId) { mutableStateOf(now?.let { kotlin.math.ceil(Units.toDisplay(it) * 1.08 / step) * step } ?: if (Units.lbs) 135.0 else 60.0) }
    var weeks by remember { mutableStateOf<Int?>(12) }
    var date by remember { mutableStateOf(LocalDate.now().plusWeeks(12)) }
    var picking by remember { mutableStateOf(false) }
    FullPage(tr("New strength goal"), onDismiss) {
        val ex = options.firstOrNull { it.id == exId }
        Rows({ CardRow(Icons.Filled.FitnessCenter, ex?.name ?: tr("Pick an exercise"), now?.let { tr("Your current estimated max: {0}", Units.w(it)) }, { choosing = true }) })
        val diff = now?.let { target - Units.toDisplay(it) }
        BigStepper(tr("Target estimated max ({0})", Units.label), trimNum(target), note = diff?.let { if (it > 0) tr("{0} more than now", trimNum(it) + " " + Units.label) else tr("You're already there. Aim a little higher.") },
            less = tr("Less"), more = tr("More"), onLess = { target = (target - step).coerceAtLeast(step) }, onMore = { target = (target + step).coerceAtMost(2000.0) }, size = 76)
        Label(tr("By when"))
        Chips(listOf<Pair<Int?, String>>(4 to tr("4 weeks"), 8 to tr("8 weeks"), 12 to tr("12 weeks"), null to (if (weeks == null) date.format(DateTimeFormatter.ofPattern("d MMM yyyy", loc())) else tr("Pick a date"))), { it == weeks }) {
            if (it == null) picking = true else { weeks = it; date = LocalDate.now().plusWeeks(it.toLong()) }
        }
        val perWeek = diff?.takeIf { it > 0 }?.let { it / maxOf(1.0, java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), date) / 7.0) / Units.toDisplay(now) * 100 }
        NoteCard(Icons.Filled.AutoAwesome, if ((perWeek ?: 0.0) > 1.5) tr("That's fast. More weeks gives you a better chance.") else tr("That gives you time to build up slowly."), tr("Estimated max is worked out from your sets. You never need to actually test it."))
        BigButton(tr("Save goal"), enabled = exId != null && target > 0 && date.isAfter(LocalDate.now())) {
            exId?.let { vm.addGoal(it, Units.fromDisplay(target), date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()); onDismiss() }
        }
    }
    if (choosing) FullPage(tr("Pick an exercise"), { choosing = false }) {
        Rows(*options.map { e -> @Composable { CardRow(Icons.Filled.FitnessCenter, e.name, stats.e1rmSeries[e.id]?.lastOrNull()?.let { tr("Estimated max {0}", Units.w(it.value)) }, { exId = e.id; choosing = false }) { Tick(e.id == exId) } } }.toTypedArray())
    }
    if (picking) {
        val utc = ZoneId.of("UTC")
        val state = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(utc).toInstant().toEpochMilli())
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = {
                state.selectedDateMillis?.let { val d = Instant.ofEpochMilli(it).atZone(utc).toLocalDate(); if (d.isAfter(LocalDate.now())) { date = d; weeks = null } }
                picking = false
            }) { Text(tr("OK")) } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(tr("Cancel")) } },
        ) { androidx.compose.material3.DatePicker(state) }
    }
}

// ---------------------------------------------------------------- Muscles, recovery, month, balance

/** Tap a muscle to find exercises for it, and add them to your next workout. */
@Composable
fun MusclesExplorerScreen(vm: MainViewModel, start: String?, onBack: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val timesDone by vm.timesDone.collectAsStateWithLifecycle()
    val upNext by vm.upNext.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val activeSets by vm.activeSets.collectAsStateWithLifecycle()
    var group by rememberSaveable { mutableStateOf(start) }
    var back by rememberSaveable { mutableStateOf(start in setOf("upperback", "back", "glutes", "legsback", "armsback", "calves")) }
    val heat = remember(stats) { MuscleWeek.bodyHeat(stats.weeklySets, stats.weeklyTarget) }
    Screen(tr("Muscles"), onBack) {
        Segments(listOf(false to tr("Front"), true to tr("Back")), back) { back = it }
        Body3D(listOf(BodySlot(female)), Brand.Blue, Modifier.fillMaxWidth().height(420.dp), heat = heat, back = back, highlight = group, label = tr("Tap a muscle"), onTap = { if (it != null) group = it })
        Small(tr("Drag to turn · tap a muscle"), Modifier.fillMaxWidth(), center = true)
        val g = group
        if (g != null) RedCard(hot = true) {
            val sets = stats.weeklySets.filter { g in MuscleWeek.bodyGroups(it.first) }.maxOfOrNull { it.second } ?: 0
            Text(BodyMaps.label(g), style = MaterialTheme.typography.titleLarge)
            Small((if (sets == 1) tr("1 set this week") else tr("{0} sets this week", sets)) + " · " + if (active != null) tr("+ adds it to the workout you're doing now.") else tr("+ adds it to your next workout."))
            BodyMaps.exercisesFor(g, exercises.map { it.toInfo() }, timesDone).forEach { e ->
                val queued = e.id in upNext || activeSets.any { it.exerciseId == e.id }
                HorizontalDivider(color = Brand.BlueBorder)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(13.dp)).background(Color.White)) { ExerciseThumb(e.name, 44.dp) }
                    Column(Modifier.weight(1f)) { Text(e.name, style = MaterialTheme.typography.titleSmall); Small(e.equipType.label) }
                    IconButton(onClick = { if (e.id in upNext) vm.unqueueNext(e.id) else vm.queueNext(e.id) }) {
                        Icon(if (queued) Icons.Filled.Check else Icons.Filled.Add, if (queued) tr("Added") else if (active != null) tr("Add to this workout") else tr("Add to next workout"), tint = if (queued) Brand.Up else Brand.Link)
                    }
                }
            }
        }
    }
}

@Composable
fun RecoveryScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit, onOpenMuscle: (String) -> Unit) {
    val pro by vm.pro.collectAsStateWithLifecycle()
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    val now = System.currentTimeMillis()
    val r = remember(sets, muscleOf, now / 600_000L) { BodyMaps.recovery(sets, muscleOf, now) }
    val fixed = r.mapValues { (_, v) -> c(when (v) { BodyMaps.Recovery.RESTING -> BodyMaps.resting; BodyMaps.Recovery.ALMOST -> BodyMaps.almost; else -> BodyMaps.ready }) }
    val best = BodyMaps.bestToday(r)
    val tired = BodyMaps.groups.filter { r[it] == BodyMaps.Recovery.RESTING }
    Screen(tr("Recovery"), onBack) {
        Body3D(listOf(BodySlot(female), BodySlot(female, back = true)), Brand.Blue, Modifier.fillMaxWidth().height(360.dp).blur(if (pro) 0.dp else 8.dp), fixed = if (pro) fixed else emptyMap(), label = tr("Recovery map"))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) { Dot(c(BodyMaps.ready), tr("Ready")); Dot(c(BodyMaps.almost), tr("Almost")); Dot(c(BodyMaps.resting), tr("Resting")) }
        if (!pro) { LockedCard(tr("Recovery map"), tr("See which muscles are rested and ready, and which need another day."), onOpenPro); return@Screen }
        RedCard {
            Label(tr("Best today"), Brand.Link)
            Text(if (best.isEmpty()) tr("A rest day") else best.take(2).joinToString(" " + tr("and") + " ") { BodyMaps.label(it) }.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.headlineMedium)
            if (best.isEmpty()) Small(tr("Everything is still recovering. A rest day or light cardio is a good choice."))
            best.firstOrNull()?.let { g -> BigButton(tr("Find exercises for {0}", BodyMaps.label(g).lowercase())) { onOpenMuscle(g) } }
        }
        if (tired.isNotEmpty()) Rows(*tired.take(4).map { t -> @Composable {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconTile(Icons.Filled.Schedule)
                Column { Text(BodyMaps.label(t), style = MaterialTheme.typography.titleSmall); Small(tr("Needs about {0} more hours", BodyMaps.hoursToReady(t, sets, muscleOf, now))) }
            }
        } }.toTypedArray())
        Small(tr("A guide from your logged sets, not medical advice. Go by how you feel."))
    }
}

@Composable
fun MonthHeatScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit) {
    val pro by vm.pro.collectAsStateWithLifecycle()
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    var monthsBack by rememberSaveable { mutableStateOf(0) }
    var week by rememberSaveable { mutableStateOf<Int?>(null) }
    val zone = ZoneId.systemDefault()
    val first = LocalDate.now(zone).withDayOfMonth(1).minusMonths(monthsBack.toLong())
    fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
    val end = first.plusMonths(1)
    val weeks = (0 until 6).map { first.plusDays(7L * it) }.filter { it.isBefore(end) }.map { it to minOf(end, it.plusDays(7)) }
    val span = week?.let { weeks.getOrNull(it) } ?: (first to end)
    val per = remember(sets, muscleOf, span) { BodyMaps.setsPerGroup(sets, muscleOf, ms(span.first), ms(span.second)) }
    val heat = BodyMaps.heat(per, stats.weeklyTarget.coerceAtLeast(1) * (if (week == null) 4 else 1))
    val top = per.filterKeys { it != "upperback" }.entries.sortedByDescending { it.value }.take(2)
    Screen(tr("Month heat map"), onBack) {
        if (pro) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthsBack++; week = null }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Earlier")) }
                Text(monthName(first.month) + " ${first.year}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                IconButton(onClick = { monthsBack = maxOf(0, monthsBack - 1); week = null }, enabled = monthsBack > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Later")) }
            }
            Segments(weeks.indices.map { it to tr("Wk {0}", it + 1) } + (-1 to tr("Month")), week ?: -1) { week = it.takeIf { w -> w >= 0 } }
        }
        Body3D(listOf(BodySlot(female), BodySlot(female, back = true)), Brand.Blue, Modifier.fillMaxWidth().height(360.dp).blur(if (pro) 0.dp else 8.dp), heat = if (pro) heat else emptyMap(), replay = (week ?: 9) + monthsBack * 10, label = tr("Month heat map"))
        Box(Modifier.align(Alignment.CenterHorizontally)) { DepthLegend() }
        if (!pro) LockedCard(tr("Month heat map"), tr("Your whole month on the body, week by week."), onOpenPro)
        else if (top.isNotEmpty() && top.first().value > 0) RedCard {
            Label(tr("Most trained"))
            Row { top.forEach { (g, n) -> Column(Modifier.weight(1f)) { Text(BodyMaps.label(g), style = MaterialTheme.typography.titleLarge); Small(if (n == 1) tr("1 set") else tr("{0} sets", n)) } } }
        }
    }
}

/** Sets per muscle group against your goal, and the one thing that would even it out. */
@Composable
fun ProgressMusclesScreen(vm: MainViewModel, onBack: () -> Unit, onOpenPro: () -> Unit, onOpenDetails: () -> Unit = {}) {
    val pro by vm.pro.collectAsStateWithLifecycle()
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val timesDone by vm.timesDone.collectAsStateWithLifecycle()
    val upNext by vm.upNext.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val goal by vm.weekGoal.collectAsStateWithLifecycle()
    var days by rememberSaveable { mutableStateOf(7) }
    val now = System.currentTimeMillis()
    val counts = remember(sets, muscleOf, days) { Radar.counts(sets, muscleOf, now - days * DAY, now + 1) }
    val per = remember(sets, muscleOf, days) { BodyMaps.setsPerMuscle(sets, muscleOf, now - days * DAY, now + 1) }
    val perWeek = days / 7f
    val target = Radar.target(goal?.target ?: 3)
    Screen(tr("Muscle balance"), onBack) {
        Segments(listOf(7, 30, 90).map { it to tr("{0} days", it) + if (it != 7 && !pro) " · Pro" else "" }, days) { if (it != 7 && !pro) onOpenPro() else days = it }
        if (counts.values.sum() == 0) { EmptyState(tr("Nothing to balance yet"), tr("Log a workout to see how your sets are spread across muscles.")); return@Screen }
        RedCard {
            counts.entries.sortedByDescending { it.value / target.getValue(it.key).toFloat() }.forEach { (g, n) ->
                val week = n / perWeek; val goalN = target.getValue(g); val part = week / (goalN * 1.6f); val ok = week >= goalN * 0.8f
                Row(Modifier.heightIn(min = 34.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Text(g.label, Modifier.width(98.dp), style = MaterialTheme.typography.titleSmall)
                    BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        Meter(part, color = if (ok) Brand.Up else Brand.Blue)
                        Box(Modifier.offset(x = maxWidth / 1.6f).size(2.dp, 18.dp).background(Brand.Ink))
                    }
                    Text(week.roundToInt().toString(), Modifier.width(44.dp), style = numberStyle(24), textAlign = TextAlign.End)
                }
            }
        }
        Small(tr("The line is about how many hard sets a week your goal needs. Numbers are sets per week."))
        val b = BodyMaps.balance(per.toMap())
        val head = b.headline
        if (head != null) {
            val ex = b.fix?.let { m -> BodyMaps.exercisesFor(MuscleWeek.bodyGroups(m).first(), exercises.map { it.toInfo() }, timesDone, 1).firstOrNull() }
            RedCard(hot = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BodyThumb(b.behind.associateWith { 1.0 }, female, Modifier.width(116.dp)); Text(head, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                }
                if (ex != null) {
                    val done = ex.id in upNext
                    BigButton(if (done) tr("Added: {0}", ex.name) else if (active != null) tr("Add {0} to this workout", ex.name) else tr("Add {0} to my next workout", ex.name), enabled = !done) { vm.queueNext(ex.id) }
                }
            }
        } else NoteCard(Icons.Filled.Check, tr("Nicely balanced. Keep it up."))
        NavLine(tr("Your week in review"), stats.review?.let { tr("{0} of {1} sessions", it.sessions, it.targetSessions) } ?: tr("Sets per muscle and your week"), icon = Icons.AutoMirrored.Filled.List, onClick = onOpenDetails)
    }
}

/** Your week in review: sessions, volume, strength changes, sets per muscle and what to focus on. */
@Composable
fun MuscleDetailsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    Screen(tr("Your week in review"), onBack) {
        val target = stats.weeklyTarget.coerceAtLeast(1)
        stats.review?.let { r ->
            RedCard {
                Row {
                    Column(Modifier.weight(1f)) { Text("${r.sessions}/${r.targetSessions}", style = numberStyle(44)); Small(tr("sessions")) }
                    Column(Modifier.weight(1f)) { Text(Units.short(r.volumeKg), style = numberStyle(44)); Small(Units.label + (if (r.prevVolumeKg > 0) tr(" ({0} vs last week)", pctChange(r.volumeKg, r.prevVolumeKg)) else "")) }
                }
            }
            if (r.liftChanges.isNotEmpty()) {
                Label(tr("Strength changes (estimated max)"))
                Rows(*r.liftChanges.map { ch -> @Composable {
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(ch.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text("${Units.num(ch.before)} → ${Units.w(ch.now)}", style = MaterialTheme.typography.titleSmall, color = if (ch.now >= ch.before) Brand.Up else Brand.Muted)
                    }
                } }.toTypedArray())
            }
            if (r.focus.isNotEmpty()) RedCard { Label(tr("Focus for next week"), Brand.Link); r.focus.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) } }
        }
        Label(tr("Sets per muscle, last 7 days"))
        RedCard {
            val scale = maxOf(target * 1.5f, (stats.weeklySets.maxOfOrNull { it.second } ?: 0).toFloat())
            stats.weeklySets.forEach { (m, n) ->
                Row(Modifier.heightIn(min = 32.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Text(m.label, Modifier.width(110.dp), style = MaterialTheme.typography.titleSmall)
                    BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { Meter(n / scale, color = if (n >= target * 0.8f) Brand.Up else Brand.Blue); Box(Modifier.offset(x = maxWidth * (target / scale)).size(2.dp, 18.dp).background(Brand.Ink)) }
                    Text("$n", Modifier.width(40.dp), style = numberStyle(24), textAlign = TextAlign.End)
                }
            }
            Small(tr("Target ≈ {0} hard sets per muscle per week for your goal.", stats.weeklyTarget))
        }
    }
}

// ---------------------------------------------------------------- Share your week

@Composable
fun ShareWeekScreen(vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    var style by rememberSaveable { mutableStateOf(0) }   // 0 body, 1 body + lifts, 2 just numbers
    val capture = remember { Body3DCapture() }
    val now = System.currentTimeMillis()
    val monday = BodyMaps.weekStart(now)
    val w = remember(history) { ProgressWeek.compute(history.map { it.workout.startedAt to it.volumeKg }, now) }
    val names = exercises.associate { it.id to it.name }
    val lifts = sets.filter { it.startedAt >= monday && it.weightKg > 0 }.groupBy { it.exerciseId }.mapNotNull { (_, v) -> v.maxByOrNull { it.weightKg } }.sortedByDescending { it.weightKg }.take(3)
        .map { "${names[it.exerciseId] ?: ""} · ${Units.w(it.weightKg)} × ${it.reps}" }
    val date = DateTimeFormatter.ofPattern("MMM d", loc()).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(monday))
    Screen(tr("Share your week"), onBack) {
        Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF16090D), contentColor = Color.White, border = BorderStroke(1.dp, Color(0xFF6A2636)), modifier = Modifier.fillMaxWidth().height(500.dp)) {
            Box(Modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF3A101B), Color(0xFF16090D))))) {
                BarbellPicture("l09", Modifier.fillMaxWidth().height(150.dp))
                Column(Modifier.padding(18.dp)) {
                    Spacer(Modifier.height(104.dp))
                    Text(tr("MY WEEK · {0}", date.uppercase()), style = MaterialTheme.typography.labelSmall, color = Color(0xFFF0637A))
                    Row {
                        Column(Modifier.weight(1f)) { Text("${w.workouts}", style = numberStyle(56)); Small(if (w.workouts == 1) tr("workout") else tr("workouts"), color = Color(0xFFA8A9B2)) }
                        Column(Modifier.weight(1f)) { Text(Units.short(w.liftedKg), style = numberStyle(56)); Small(tr("{0} lifted", Units.label), color = Color(0xFFA8A9B2)) }
                    }
                    if (style != 0) lifts.forEach { Text("★ $it", style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                    if (style != 2) Body3D(listOf(BodySlot(female)), Brand.Blue, Modifier.fillMaxWidth().weight(1f), heat = MuscleWeek.bodyHeat(stats.weeklySets, stats.weeklyTarget), capture = capture, label = tr("Share your week"))
                    else Spacer(Modifier.weight(1f))
                    Small(tr("Tracked with Ironcue"), Modifier.fillMaxWidth(), color = Color(0xFFA8A9B2), center = true)
                }
            }
        }
        Segments(listOf(0 to tr("Body"), 1 to tr("Body + lifts"), 2 to tr("Just numbers")), style) { style = it }
        BigButton(tr("Share or save")) {
            val make = { body: android.graphics.Bitmap? ->
                val bmp = ShareCards.week(context, body, tr("MY WEEK · {0}", date.uppercase()), w.workouts, if (w.workouts == 1) tr("workout") else tr("workouts"),
                    Units.whole(w.liftedKg), tr("{0} lifted", Units.label), if (style == 0) emptyList() else lifts, style != 2)
                ShareCards.share(context, bmp, "ironcue-week.png", tr("Share your week"))
            }
            if (style == 2) make(null) else capture.capture { make(it) }
        }
    }
}

// ---------------------------------------------------------------- One past workout

/** A past workout: its muscles and numbers, then each exercise with its sets as chips (tap one to fix it). */
@Composable
fun WorkoutDetailScreen(vm: MainViewModel, workoutId: Long, onStart: () -> Unit, onBack: () -> Unit) {
    val workout by remember(workoutId) { vm.workout(workoutId) }.collectAsStateWithLifecycle(null)
    val sets by remember(workoutId) { vm.workoutSets(workoutId) }.collectAsStateWithLifecycle(emptyList())
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val records by vm.recordHistory.collectAsStateWithLifecycle()
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val timedIds = remember(exercises) { exercises.filter { it.toInfo().timed }.mapTo(HashSet()) { it.id } }
    val context = LocalContext.current
    var moving by remember { mutableStateOf<SetEntity?>(null) }
    var movingToNew by remember { mutableStateOf<SetEntity?>(null) }
    var editing by remember { mutableStateOf<SetEntity?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    // Post this workout to the community (any past workout, not only right after finishing).
    val account by vm.account.collectAsStateWithLifecycle()
    val socialProfile by vm.socialProfile.collectAsStateWithLifecycle()
    var composing by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var setUpFirst by remember { mutableStateOf<org.json.JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(account) { if (account != null) vm.loadSocial() }
    composing?.let { PostComposer(vm, it) { composing = null } }
    setUpFirst?.let { pending -> ProfileEditor(vm) { setUpFirst = null; if (vm.socialProfile.value?.public == true) composing = pending } }
    val item = history.firstOrNull { it.workout.id == workoutId }
    fun post() { scope.launch { val sum = vm.postSummaryFor(workoutId) ?: return@launch; if (socialProfile?.public == true) composing = sum else setUpFirst = sum } }
    Screen(workout?.title ?: tr("Workout"), onBack, actions = {
        if (item != null) IconButton(onClick = { shareWorkout(context, vm.shareSummaryFor(item)) }) { Icon(Icons.Filled.Share, tr("Share")) }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreHoriz, tr("More")) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (account != null && workout?.finishedAt != null) DropdownMenuItem(text = { Text(tr("Post to feed")) }, onClick = { menu = false; post() })
                DropdownMenuItem(text = { Text(tr("Rename workout")) }, onClick = { menu = false; renaming = true })
                DropdownMenuItem(text = { Text(tr("Delete workout"), color = Brand.Down) }, onClick = { menu = false; confirmDelete = true })
            }
        }
    }) {
        val w = workout
        if (w == null) { EmptyState(tr("Workout not found"), tr("This workout was deleted.")); return@Screen }
        val heat = remember(sets, byId) { heatOf(sets.mapNotNull { byId[it.exerciseId]?.toInfo() }.distinctBy { it.id }) }
        RedCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                BodyThumb(heat, female, Modifier.width(150.dp))
                Column {
                    @Composable fun line(n: String, u: String) = Row(verticalAlignment = Alignment.CenterVertically) { Text(n, style = numberStyle(36)); Small(" $u") }
                    line("${sets.count { it.completed }}", tr("sets")); if (item != null) { line("${item.durationMin}", tr("min")); line(Units.short(item.volumeKg), Units.label) }
                }
            }
        }
        Small(tr("{0} · tap a set to fix it", fmtDate(w.startedAt)))
        val won = records.filter { it.workoutId == workoutId && it.record.kind != PrKind.HEAVIEST }.map { it.record.exerciseId }.toSet()
        sets.groupBy { it.exerciseOrder }.toSortedMap().values.forEach { block ->
            val id = block.first().exerciseId
            RedCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (id in won) Box(contentAlignment = Alignment.Center) { HexMedal("", 4, true, 48.dp); Icon(Icons.Filled.EmojiEvents, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
                    else Box(Modifier.clip(RoundedCornerShape(13.dp)).background(Color.White)) { ExerciseThumb(byId[id]?.name ?: "", 44.dp) }
                    Column { Text(byId[id]?.name ?: tr("Exercise"), style = MaterialTheme.typography.titleSmall); if (id in won) Small(tr("New record"), color = Brand.Gold) }
                }
                Chips(block.map { s -> s to ((if (id in timedIds) tr("{0} s", s.reps) else if (s.weightKg > 0) "${Units.num(s.weightKg)} × ${s.reps}" else tr("{0} reps", s.reps)) + (s.rir?.let { tr("  ·  {0} left", it) } ?: "")) }, { false }) { editing = it }
            }
        }
        val first = item?.exercises.orEmpty()
        if (first.isNotEmpty()) BigButton(tr("Do it again")) { vm.repeatWorkout(workoutId, onStart) }
        if (account != null && w.finishedAt != null) BigButton(tr("Post to feed"), quiet = true) { post() }
        Small(tr("Changes update your stats and your coach's next plan."))
    }
    editing?.let { s ->
        EditSetDialog(set = s, timed = s.exerciseId in timedIds, canDelete = sets.size > 1, onSave = { vm.editSet(it); editing = null }, onDelete = { vm.deleteSet(s); editing = null }, onDismiss = { editing = null }, onMove = { moving = s; editing = null }, name = byId[s.exerciseId]?.name, number = sets.filter { it.exerciseOrder == s.exerciseOrder }.indexOf(s) + 1)
    }
    moving?.let { s ->
        MoveSetDialog(current = s, blocks = sets.groupBy { it.exerciseOrder }.toSortedMap().values.toList(), names = byId.mapValues { it.value.name }, onPick = { order -> vm.moveSet(s, order); moving = null }, onOther = { movingToNew = s; moving = null }, onDismiss = { moving = null })
    }
    movingToNew?.let { s -> ExercisePickerDialog(equipment = vm.equipment(), exercises = exercises, onPick = { vm.moveSetToNewExercise(s, it.id); movingToNew = null }, onCreate = null, onDismiss = { movingToNew = null }, title = tr("Move set to…")) }
    if (renaming) {
        var title by remember { mutableStateOf(workout?.title ?: "") }
        AlertDialog(onDismissRequest = { renaming = false }, title = { Text(tr("Rename workout")) }, text = { OutlinedTextField(title, { title = it.filter { ch -> !ch.isISOControl() }.take(40) }, Modifier.fillMaxWidth(), singleLine = true) },
            confirmButton = { Button(enabled = title.isNotBlank(), onClick = { vm.renameWorkout(workoutId, title.trim()); renaming = false }) { Text(tr("Save")) } }, dismissButton = { TextButton(onClick = { renaming = false }) { Text(tr("Cancel")) } })
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text(tr("Delete workout?")) }, text = { Text(tr("This also removes it from your stats and the coach's history.")) },
        confirmButton = { Button(onClick = { confirmDelete = false; vm.deleteWorkout(workoutId); onBack() }) { Text(tr("Delete")) } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel")) } })
}

/** "145" or "62.5". */
internal fun trimNum(v: Double): String = (Math.round(v * 10) / 10.0).let { if (it % 1.0 == 0.0) "${it.toLong()}" else String.format(loc(), "%.1f", it) }

/** Fix one set of a past workout: − and + (tap a number to type it), how hard it was, move it or delete it. */
@Composable
internal fun EditSetDialog(set: SetEntity, timed: Boolean = false, canDelete: Boolean, onSave: (SetEntity) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit, onMove: (() -> Unit)? = null, name: String? = null, number: Int = 0) {
    val step = if (Units.lbs) 5.0 else 2.5
    var weight by remember(set.id) { mutableStateOf(Units.toDisplay(set.weightKg.coerceAtLeast(0.0))) }
    var reps by remember(set.id) { mutableStateOf(set.reps) }
    var left by remember(set.id) { mutableStateOf(set.rir) }
    var typing by remember { mutableStateOf<String?>(null) }
    val most = if (timed) 3600 else 200
    val shown = Units.toDisplay(set.weightKg.coerceAtLeast(0.0))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (number > 0) tr("Edit set {0}", number) else tr("Edit set")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                name?.let { Small(it) }
                if (!timed) BigStepper(Units.label, trimNum(weight), less = tr("Less weight"), more = tr("More weight"), onLess = { weight = (weight - step).coerceAtLeast(0.0) }, onMore = { weight = (weight + step).coerceAtMost(2000.0) }, size = 54, onTap = { typing = "kg" })
                BigStepper(if (timed) tr("seconds") else tr("reps"), "$reps", less = if (timed) tr("Less") else tr("Fewer reps"), more = if (timed) tr("More") else tr("More reps"), onLess = { reps = (reps - if (timed) 5 else 1).coerceAtLeast(1) }, onMore = { reps = (reps + if (timed) 5 else 1).coerceAtMost(most) }, size = 54, onTap = { typing = "reps" })
                if (!timed) { Label(tr("Reps left")); Segments(listOf(0 to "0", 1 to "1", 2 to "2", 3 to "3", 4 to "4+"), left?.coerceIn(0, 4) ?: -1) { left = if (left == it) null else it } }
                Rows(
                    onMove?.let { m -> { CardRow(Icons.Filled.SwapHoriz, tr("Move to another exercise"), null, m) } },
                    if (canDelete) ({ CardRow(Icons.Filled.Delete, tr("Delete this set"), null, onDelete) }) else null,
                )
            }
        },
        // An unchanged weight is saved exactly as it was (no rounding from switching units).
        confirmButton = { Button(onClick = { onSave(if (timed) set.copy(weightKg = 0.0, reps = reps, rir = null) else set.copy(weightKg = if (weight == shown) set.weightKg else Units.fromDisplay(weight), reps = reps, rir = left)) }) { Text(tr("Save changes")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
    typing?.let { f ->
        NumberDialog(title = if (f == "kg") tr("Weight ({0})", Units.label) else if (timed) tr("Seconds") else tr("Reps"), initial = if (f == "kg") trimNum(weight) else "$reps", decimal = f == "kg", onDone = { t ->
            if (f == "kg") t.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..2000.0 }?.let { weight = it } else t.toIntOrNull()?.takeIf { it in 1..most }?.let { reps = it }
            typing = null
        }, onDismiss = { typing = null })
    }
}
