package com.repwise.app.ui

import androidx.compose.material.icons.filled.Lock
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.ui.theme.Focus
import androidx.compose.foundation.clickable
import com.repwise.app.engine.ProgressMetric
import com.repwise.app.engine.ExerciseProgress
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.repwise.app.MainViewModel
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.engine.ExerciseDetail
import com.repwise.app.engine.ExerciseHowTo
import com.repwise.app.engine.I18n
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand

// ---------------------------------------------------------------- how-to strip

/**
 * On the workout card for beginners and first-timers: the video, the key tip, "Full steps" and Hide.
 * Shown by the HowToCard rule; hidden for everyone with Hide (turn it back on in Look and units).
 */
@Composable
fun HowToStrip(name: String, onFull: () -> Unit, onHide: () -> Unit) {
    val tip = remember(name) { com.repwise.app.engine.ExerciseHowTo.forName(name)?.let { it.cues.firstOrNull() ?: it.setup } }
    val video = hasExerciseVideo(name)
    if (!video && tip == null) return
    Surface(shape = RoundedCornerShape(16.dp), color = Focus.Control) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("FIRST TIME? HERE'S HOW"), color = Focus.Accent, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                Text(
                    tr("Full steps ›"), color = Focus.Accent, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickableMin(onFull).padding(horizontal = 6.dp, vertical = 10.dp),
                )
            }
            if (video) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ExerciseVideo(name, Modifier.size(210.dp), Focus.isDark) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tip ?: "", color = Focus.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(
                    tr("Hide"), color = Focus.Muted, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickableMin(onHide).padding(horizontal = 10.dp, vertical = 12.dp)
                        .semantics { contentDescription = tr("Hide how-to pictures") },
                )
            }
        }
    }
}

private fun Modifier.clickableMin(onClick: () -> Unit) = this.clickable(onClick = onClick)

// ---------------------------------------------------------------- exercise page

/**
 * Everything about one exercise on one page: the coach's next weight and why, what it works, progress
 * (heaviest, estimated max or volume), records, every workout you did it, and how to do it. [onAdd] shows "Add to
 * workout" (from the exercise picker).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePage(vm: MainViewModel, exercise: ExerciseEntity, onAdd: (() -> Unit)? = null, added: Boolean = false, onDismiss: () -> Unit) {
    val st = remember(exercise.id) { vm.exerciseStats(exercise.id) }
    val info = remember(exercise.id, exercise.name) { exercise.toInfo() }
    var next by remember { mutableStateOf<com.repwise.app.engine.PlannedExercise?>(null) }
    LaunchedEffect(exercise.id) { next = vm.coachNext(exercise.id) }
    val weighted = !st.bodyweightOnly && !info.repsOnly && !info.timed
    var chosenMetric by rememberSaveable { mutableStateOf(if (weighted) ProgressMetric.EST_MAX else ProgressMetric.REPS) }
    val pro by vm.pro.collectAsStateWithLifecycle()
    // Where you're heading: 8 weeks on at the trend's pace (Pro, estimated max, only when going up). A suggestion, not a promise.
    val forecast = remember(st) { com.repwise.app.engine.StatsCalculator.forecast(st.maxSeries) }
    val aheadKg = forecast?.takeIf { pro && !it.flat && it.kgPerWeek > 0 }?.kgPerWeek?.times(8)
    var range by rememberSaveable { mutableStateOf(1) }   // 0 = 1M, 1 = 3M, 2 = 1Y, 3 = All
    val records = remember(st) { ExerciseProgress.recordWorkouts(st.sessions) }
    val list = rememberLazyListState()
    val perHand = com.repwise.app.engine.ExerciseCatalog.perHand(exercise.name, exercise.equipType)

    // The picture you tapped grows into the video at the top, and goes back there when you close the page.
    val off = motionOff()
    val view = androidx.compose.ui.platform.LocalView.current
    val video = hasExerciseVideo(exercise.name)
    val guide = remember(exercise.name) { com.repwise.app.engine.ExerciseHowTo.forName(exercise.name) }
    val spot = remember { if (off || !video) null else Fluid.spot(52 * view.resources.displayMetrics.density) }
    val grow = remember { androidx.compose.animation.core.Animatable(if (spot == null) 1f else 0f) }
    var place by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var going by remember { mutableStateOf(false) }
    val close: () -> Unit = { if (!going) { going = true; scope.launch { if (spot != null) grow.animateTo(0f, androidx.compose.animation.core.tween(280, easing = FluidEase)); onDismiss() } } }
    LaunchedEffect(place != null) { if (place != null) grow.animateTo(1f, androidx.compose.animation.core.tween(430, easing = FluidEase)) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        NoDim()
        if (spot != null) PlainWindow()
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (spot == null) 1f else (grow.value * 2.2f).coerceIn(0f, 1f) }) { Page {
            Column {
                TopAppBar(title = { Text(exercise.displayName, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }, navigationIcon = { BackKey(close) })
                LazyColumn(
                    Modifier.weight(1f), state = list,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // ---- how to do it, first
                    if (video || guide != null) item(key = "how") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (video) Box(Modifier.fillMaxWidth().onGloballyPositioned { place = it.boundsInRoot() }.graphicsLayer { alpha = if (grow.value >= 1f) 1f else 0f }) { ExerciseVideo(exercise.name, Modifier.fillMaxWidth()) }
                            HowToCards(exercise.name, video = false)
                        }
                    }

                    // ---- coach's next
                    item(key = "next") {
                        next?.let { n ->
                            val first = n.sets.firstOrNull()
                            val reps = n.sets.map { it.reps }.distinct()
                            val repText = if (reps.size == 1) "${reps[0]}" else "${reps.min()}–${reps.max()}"
                            RedCard(hot = true) {
                                run {
                                    Text(tr("COACH'S NEXT"), style = MaterialTheme.typography.labelMedium, color = Brand.Link, fontWeight = FontWeight.Bold)
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        val w = first?.weightKg
                                        val big = when {
                                            info.timed -> tr("{0} s", first?.reps ?: 0)
                                            info.repsOnly || w == 0.0 -> tr("{0} reps", repText)
                                            w == null -> tr("Your pick")
                                            else -> Units.w(w)
                                        }
                                        Text(big, style = com.repwise.app.ui.theme.numberStyle(56), color = Brand.Ink)
                                        val sub = when {
                                            info.timed || info.repsOnly || first?.weightKg == 0.0 -> tr("{0} sets", n.sets.size)
                                            else -> (if (perHand) tr("each") + " · " else "") + "${n.sets.size} × $repText"
                                        }
                                        Text(sub, style = MaterialTheme.typography.bodyLarge, color = Brand.Muted, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
                                    }
                                    if (exercise.equipType == com.repwise.app.model.EquipType.BARBELL && (first?.weightKg ?: 0.0) > 0) {
                                        val load = com.repwise.app.engine.Plates.load(first!!.weightKg!!)
                                        BarbellPicture("l%02d".format(java.util.Locale.ROOT, load.perSide.size.coerceIn(0, 4) * 9), Modifier.fillMaxWidth().height(130.dp))
                                        Text(if (load.perSide.isEmpty()) tr("Just the bar") else tr("Each side: {0}", load.perSide.joinToString(" + ") { if (it % 1.0 == 0.0) "${it.toInt()}" else "$it" }),
                                            style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                    }
                                    Text(plainLanguage(n.reason), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                                }
                            }
                        }
                    }

                    // ---- what it works, and how to do it
                    item(key = "works") {
                        RedCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                val female by vm.bodyFemale.collectAsStateWithLifecycle()
                                BodyThumb(remember(exercise.id) { heatOf(listOf(info)) }, female, Modifier.width(128.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Label(tr("Works mostly"), Brand.Link)
                                    Text(exercise.muscle.label, style = MaterialTheme.typography.titleLarge)
                                    Small(info.gear.label + if (info.timed) " · " + tr("Logged in seconds") else "")
                                }
                            }
                            if (perHand) Small(tr("Log it: the weight of one dumbbell. Two 35s = 35."))
                        }
                    }

                    // ---- the climb: the heaviest set of each of the last 12 workouts, with a flag on the best
                    item(key = "climb") {
                        val tops = remember(st) { st.sessions.sortedBy { it.at }.mapNotNull { d -> d.sets.maxOfOrNull { it.weightKg }?.takeIf { it > 0 } }.takeLast(12) }
                        if (weighted && tops.size >= 2) RedCard {
                            val goal = next?.sets?.firstOrNull()?.weightKg?.takeIf { it > tops.last() }
                            Text(tr("The climb"), style = MaterialTheme.typography.titleLarge)
                            ClimbChart(tops, goal)
                            Small(goal?.let { tr("Next camp: {0}", Units.w(it)) } ?: tr("Your best set so far is {0}", Units.w(tops.max())))
                        }
                    }

                    // ---- progress
                    item(key = "progress") {
                        RedCard {
                            Text(tr("Progress"), style = MaterialTheme.typography.titleLarge)
                            val metrics = if (weighted) listOf(ProgressMetric.HEAVIEST, ProgressMetric.EST_MAX, ProgressMetric.VOLUME) else listOf(ProgressMetric.REPS)
                            // Free: one line (estimated max, or reps) over 3 months. Other measures and ranges are Pro.
                            val metric = if (pro) chosenMetric else if (weighted) ProgressMetric.EST_MAX else ProgressMetric.REPS
                            val days = listOf(30, 90, 365, null)[if (pro) range else 1]
                            val now = System.currentTimeMillis()
                            val pts = ExerciseProgress.series(st.sessions, metric).filter { days == null || it.timestamp >= now - days * 86_400_000L }
                            fun fmt(v: Double) = when {
                                metric == ProgressMetric.REPS && info.timed -> tr("{0} s", v.toInt())
                                metric == ProgressMetric.REPS -> tr("{0} reps", v.toInt())
                                metric == ProgressMetric.VOLUME -> Units.whole(v)
                                else -> Units.w(v)
                            }
                            if (pts.size >= 2) {
                                val first = pts.first(); val last = pts.last(); val diff = last.value - first.value
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(fmt(last.value), style = com.repwise.app.ui.theme.numberStyle(30))
                                    val month = java.time.Instant.ofEpochMilli(first.timestamp).atZone(java.time.ZoneId.systemDefault()).month
                                        .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.forLanguageTag(I18n.lang))
                                    Text(
                                        (if (diff >= 0) "+" else "−") + fmt(kotlin.math.abs(diff)) + " " + tr("since {0}", month),
                                        style = MaterialTheme.typography.labelLarge, color = if (diff >= 0) Brand.Up else Brand.Muted,
                                        modifier = Modifier.padding(start = 8.dp, bottom = 5.dp),
                                    )
                                }
                                val ahead = if (metric == ProgressMetric.EST_MAX) aheadKg?.let { last.value + it } else null
                                AreaChart(pts.map { it.value }, Modifier.fillMaxWidth().height(130.dp), ahead)
                                if (metric == ProgressMetric.EST_MAX) {
                                    if (ahead != null) {
                                        val by = java.time.Instant.ofEpochMilli(last.timestamp + 8 * 7 * 86_400_000L).atZone(java.time.ZoneId.systemDefault()).month
                                            .getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.forLanguageTag(I18n.lang))
                                        Text(tr("Dashed: where you're heading if you keep this up · about {0} by {1}", Units.w(ahead), by),
                                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                    } else if (!pro && forecast != null) {
                                        Text(tr("Pro shows where you're heading at this pace."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                    }
                                }
                            } else {
                                Text(
                                    if (st.totalSets == 0) tr("You haven't done this exercise yet. Your progress shows here after a couple of workouts.")
                                    else tr("Not enough workouts in this period."),
                                    style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                                )
                            }
                            if (!pro && st.totalSets > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(androidx.compose.material.icons.Icons.Filled.Lock, contentDescription = null, tint = Brand.Muted, modifier = Modifier.size(16.dp))
                                Text(if (weighted) tr("Heaviest, volume and longer time ranges are part of Pro.") else tr("Longer time ranges are part of Pro."),
                                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(start = 6.dp))
                            } else if (pro) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (metrics.size > 1) metrics.forEach { m ->
                                    FilterChip(selected = chosenMetric == m, onClick = { chosenMetric = m }, label = {
                                        Text(when (m) { ProgressMetric.HEAVIEST -> tr("Heaviest"); ProgressMetric.EST_MAX -> tr("Estimated max"); ProgressMetric.VOLUME -> tr("Volume"); ProgressMetric.REPS -> tr("Reps") })
                                    })
                                }
                                listOf(tr("1M"), tr("3M"), tr("1Y"), tr("All")).forEachIndexed { i, l ->
                                    FilterChip(selected = range == i, onClick = { range = i }, label = { Text(l) })
                                }
                            }
                        }
                    }

                    // ---- records
                    item(key = "records") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Your best for each number of reps: up to 4 tiles, preferring 1, 5, 8 and 12.
                            if (weighted) {
                                val recs = st.repRecords.filter { it.weightKg > 0 }
                                val preferred = listOf(1, 5, 8, 12).mapNotNull { r -> recs.firstOrNull { it.reps == r } }
                                val shown = (if (preferred.size >= 3) preferred else recs).take(4)
                                // Rep maxes are part of Pro: show that they exist, not the numbers.
                                if (shown.isNotEmpty() && !pro) {
                                    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line),
                                        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = tr("Your best for each number of reps") + ", " + tr("Part of Pro") }) {
                                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(androidx.compose.material.icons.Icons.Filled.Lock, contentDescription = null, tint = Brand.Muted, modifier = Modifier.size(18.dp))
                                            Text(tr("Your best for each number of reps"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp).weight(1f))
                                            Text(tr("Pro"), style = MaterialTheme.typography.labelSmall, color = Brand.Link)
                                        }
                                    }
                                } else if (shown.isNotEmpty()) {
                                    Text(tr("Your best for each number of reps"), style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        shown.forEach { r ->
                                            Surface(Modifier.weight(1f).semantics(mergeDescendants = true) {}, shape = RoundedCornerShape(20.dp), color = Brand.Card,
                                                border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line)) {
                                                Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(Units.num(r.weightKg), style = com.repwise.app.ui.theme.numberStyle(22), maxLines = 1)
                                                    Text(if (r.reps == 1) tr("1 rep") else tr("{0} reps", r.reps), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Caps(if (perHand && weighted) tr("Records · per dumbbell") else tr("Records"))
                            if (st.totalSets == 0) {
                                Text(tr("Your records show here once you've done it."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (weighted) {
                                    StatTile(tr("Heaviest"), st.heaviest?.let { Units.w(it.weightKg) } ?: "–", st.heaviest?.let { "× ${it.reps} · ${fmtDate(it.startedAt)}" } ?: "", Modifier.weight(1f))
                                    StatTile(tr("Est. max"), Units.w(st.bestMaxKg), "", Modifier.weight(1f))
                                    StatTile(tr("Most reps"), st.mostReps?.reps?.toString() ?: "–", st.mostReps?.takeIf { it.weightKg > 0 }?.let { tr("at {0}", Units.w(it.weightKg)) } ?: "", Modifier.weight(1f))
                                } else {
                                    StatTile(if (info.timed) tr("Longest") else tr("Most reps"), st.mostReps?.reps?.let { if (info.timed) tr("{0} s", it) else "$it" } ?: "–", st.mostReps?.let { fmtDate(it.startedAt) } ?: "", Modifier.weight(1f))
                                    StatTile(tr("Workouts"), "${st.sessions.size}", "", Modifier.weight(1f))
                                    StatTile(tr("Sets"), "${st.totalSets}", "", Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // ---- the body, to turn and tap
                    item(key = "muscles") { ExerciseMusclesCard(vm, info) }

                    // ---- history
                    item(key = "history") { Caps(if (st.sessions.isEmpty()) tr("History") else tr("History · {0} workouts", st.sessions.size)) }
                    items(st.sessions.sortedByDescending { it.at }.take(50), key = { "h${it.workoutId}" }) { d ->
                        val date = java.time.Instant.ofEpochMilli(d.at).atZone(java.time.ZoneId.systemDefault())
                        val loc = java.util.Locale.forLanguageTag(I18n.lang)
                        Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(date.month.getDisplayName(java.time.format.TextStyle.SHORT, loc).uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                                    Text("${date.dayOfMonth}", style = com.repwise.app.ui.theme.numberStyle(24))
                                }
                                Text(
                                    d.sets.joinToString(" · ") {
                                        if (info.timed) tr("{0} s", it.reps) else if (it.weightKg > 0) "${Units.num(it.weightKg)}×${it.reps}" else tr("{0} reps", it.reps)
                                    },
                                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(start = 10.dp),
                                )
                                if (d.workoutId in records) Text(
                                    tr("RECORD"), style = MaterialTheme.typography.labelSmall, color = Color(0xFF0E0F11), fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF4ADE80)).padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    if (st.sessions.isEmpty()) item(key = "nohist") {
                        Text(tr("Every workout you do it in shows here."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                    }

                }
                if (onAdd != null) {
                    HorizontalDivider(color = Brand.Line)
                    Button(
                        onClick = onAdd, shape = RoundedCornerShape(16.dp),
                        colors = if (added) androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Brand.Card, contentColor = Brand.Ink)
                        else androidx.compose.material3.ButtonDefaults.buttonColors(),
                        modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp),
                    ) { Text(if (added) tr("Remove from workout") else tr("Add to workout"), style = MaterialTheme.typography.titleSmall) }
                }
            }
        } }
        // Only while the video's place is on screen (after scrolling down, closing simply fades).
        if (list.firstVisibleItemIndex == 0) FlyingPicture(exercise.name, spot, place) { grow.value }
    }
}

/** The progress chart: a line with a soft fill under it, the last point marked. */
@Composable
private fun AreaChart(values: List<Double>, modifier: Modifier = Modifier, ahead: Double? = null) {
    val line = Brand.Blue
    // Bends from the last line to this one when the period or the measure changes.
    val still = motionOff()
    var before by remember { mutableStateOf<List<Float>>(emptyList()) }
    val bend = remember { androidx.compose.animation.core.Animatable(1f) }
    val shape = remember(values, ahead) { val a = if (ahead != null) values + ahead else values; val lo = a.min(); val r = (a.max() - lo).takeIf { it > 0 } ?: 1.0; values.map { ((it - lo) / r).toFloat() } }
    val drawn = remember { arrayOf(shape) }
    LaunchedEffect(shape) { if (!still && drawn[0] !== shape) { before = drawn[0]; bend.snapTo(0f); drawn[0] = shape; bend.animateTo(1f, androidx.compose.animation.core.tween(500, easing = FluidEase)) } else drawn[0] = shape }
    fun was(i: Int): Float { val b = before; if (b.isEmpty() || shape.size < 2) return shape[i]; val x = i.toFloat() / (shape.size - 1) * (b.size - 1); val k = x.toInt().coerceIn(0, b.lastIndex); val n = (k + 1).coerceAtMost(b.lastIndex); return b[k] + (b[n] - b[k]) * (x - k) }
    androidx.compose.foundation.Canvas(modifier.semantics { contentDescription = tr("Progress chart, from {0} to {1}", Units.num(values.first()), Units.num(values.last())) }) {
        val all = if (ahead != null) values + ahead else values
        val lo = all.min(); val hi = all.max(); val r = (hi - lo).takeIf { it > 0 } ?: 1.0
        val slots = all.size - 1
        fun at(i: Int, v: Double) = androidx.compose.ui.geometry.Offset(6f + i * (size.width - 12f) / slots, 8f + (1f - ((v - lo) / r).toFloat()) * (size.height - 20f))
        val t = bend.value
        val pts = values.mapIndexed { i, v -> if (t >= 1f) at(i, v) else { val y = was(i) + (shape[i] - was(i)) * t; androidx.compose.ui.geometry.Offset(at(i, v).x, 8f + (1f - y) * (size.height - 20f)) } }
        // The dashed line to where you're heading (Pro).
        if (ahead != null) drawLine(line, pts.last(), at(values.size, ahead), 2.5.dp.toPx(),
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
        val path = androidx.compose.ui.graphics.Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        val fill = androidx.compose.ui.graphics.Path().apply { addPath(path); lineTo(pts.last().x, size.height); lineTo(pts[0].x, size.height); close() }
        drawPath(fill, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(line.copy(alpha = 0.35f), line.copy(alpha = 0f))))
        drawPath(path, line, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(Brand.Page, 6.dp.toPx(), pts.last())
        drawCircle(line, 4.5.dp.toPx(), pts.last())
    }
}

@Composable
private fun StatTile(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.padding(12.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 1)
            Text(value, style = com.repwise.app.ui.theme.numberStyle(26), maxLines = 1)
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 2)
        }
    }
}

@Composable
private fun PageCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
private fun Caps(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Brand.Ink)
        }
    }
}

/** Sets or reps: label, value, and well-spaced − / + buttons. */
@Composable
fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, minusEnabled: Boolean = true, plusEnabled: Boolean = true) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.weight(1f))
        StepButton("−", tr("Less"), minusEnabled, onMinus)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp))
        StepButton("+", tr("More"), plusEnabled, onPlus)
    }
}

@Composable
private fun StepButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, enabled = enabled, shape = CircleShape,
        color = Brand.Page, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line),
        modifier = Modifier.size(44.dp).semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, style = MaterialTheme.typography.titleLarge, color = if (enabled) Brand.Ink else Brand.Muted)
        }
    }
}
