package com.repwise.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.BodyMaps
import com.repwise.app.engine.ExerciseInfo
import com.repwise.app.engine.MuscleWeek
import com.repwise.app.engine.ProgressWeek
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.model.Muscle
import com.repwise.app.ui.theme.Brand
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// The 3D body screens (approved Dec 13; design canvas 3D-1 to 3D-8 and MB1). Same as iOS (BodyScreens.swift).

private fun c(rgb: BodyMaps.RGB) = Color(rgb.argb())
private fun accentRgb() = BodyMaps.RGB.of(Brand.Blue.toArgb())

@Composable
private fun BodyCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun Dot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(start = 5.dp))
    }
}

@Composable
private fun DepthLegend() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(0.0 to tr("Some sets"), 0.5 to tr("Good week"), 1.0 to tr("Lots")).forEach { (h, l) -> Dot(c(BodyMaps.shade(accentRgb(), h)), l) }
    }
}

@Composable
private fun Primary(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val i = remember { MutableInteractionSource() }
    Button(onClick = onClick, enabled = enabled, interactionSource = i, shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Brand.Blue, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).squish(i)) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Screen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        ProgressBar(title, onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { item { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() } } }
    }
}

// ---------------------------------------------------------------- 3D-1 · Exercise page: the muscles it works

@Composable
fun ExerciseMusclesCard(vm: MainViewModel, exercise: ExerciseInfo) {
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    var tapped by remember { mutableStateOf<String?>(null) }
    val (main, helps) = remember(exercise.id) { BodyMaps.works(exercise) }
    val heat = remember(exercise.id) { helps.associateWith { 0.05 } + main.associateWith { 1.0 } }
    BodyCard {
        Text(tr("Muscles it works"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Body3D(listOf(BodySlot(female), BodySlot(female, back = true)), Brand.Blue, Modifier.fillMaxWidth().height(300.dp),
                heat = heat, replay = 1, highlight = tapped, label = tr("Muscles it works"), onTap = { tapped = it })
            tapped?.let {
                Text(BodyMaps.label(it), color = Color.White, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(Brand.Ink.copy(alpha = 0.85f)).padding(horizontal = 12.dp, vertical = 6.dp))
            }
            LaunchedEffect(tapped) { if (tapped != null) { kotlinx.coroutines.delay(2000); tapped = null } }
        }
        Text(tr("Drag to turn · tap a muscle"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.align(Alignment.CenterHorizontally))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(c(BodyMaps.shade(accentRgb(), 1.0))))
            Text(tr("Main:") + " " + main.joinToString(", ") { BodyMaps.label(it) }, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
        }
        if (helps.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(c(BodyMaps.shade(accentRgb(), 0.0))))
            Text(tr("Helps:") + " " + helps.joinToString(", ") { BodyMaps.label(it) }, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

// ---------------------------------------------------------------- 3D-2 · Tap a muscle to find exercises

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
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(false to tr("Front"), true to tr("Back")).forEachIndexed { i, (v, l) ->
                SegmentedButton(selected = back == v, onClick = { back = v }, shape = SegmentedButtonDefaults.itemShape(i, 2), icon = {}) { Text(l) }
            }
        }
        Body3D(listOf(BodySlot(female)), Brand.Blue, Modifier.fillMaxWidth().height(420.dp), heat = heat, back = back, highlight = group,
            label = tr("Tap a muscle"), onTap = { if (it != null) group = it })
        val g = group
        if (g == null) {
            Text(tr("Tap a muscle to see the best exercises for it."), color = Brand.Muted, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        } else BodyCard {
            val sets = stats.weeklySets.filter { g in MuscleWeek.bodyGroups(it.first) }.maxOfOrNull { it.second } ?: 0
            Text(BodyMaps.label(g), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(if (sets == 1) tr("1 set this week") else tr("{0} sets this week", sets), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            BodyMaps.exercisesFor(g, exercises.map { it.toInfo() }, timesDone).forEach { e ->
                val queued = e.id in upNext || activeSets.any { it.exerciseId == e.id }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    ExerciseThumb(e.name)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(e.name, fontWeight = FontWeight.Bold)
                        Text(e.equipType.label, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    val i = remember { MutableInteractionSource() }
                    Surface(onClick = { if (e.id in upNext) vm.unqueueNext(e.id) else vm.queueNext(e.id) }, interactionSource = i, shape = CircleShape,
                        color = if (queued) Brand.BlueSoft else Brand.Blue, modifier = Modifier.size(40.dp).squish(i)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (queued) Icons.Filled.Check else Icons.Filled.Add,
                                contentDescription = if (queued) tr("Added") else if (active != null) tr("Add to this workout") else tr("Add to next workout"),
                                tint = if (queued) Brand.Blue else Color.White)
                        }
                    }
                }
            }
            Text(if (active != null) tr("+ adds it to the workout you're doing now.") else tr("+ adds it to your next workout."),
                style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
        }
    }
}

// ---------------------------------------------------------------- 3D-3 · Recovery map (Pro)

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
        if (!pro) LockedCard(tr("Recovery map"), tr("See which muscles are rested and ready, and which need another day."), onOpenPro)
        BodyCard {
            Body3D(listOf(BodySlot(female), BodySlot(female, back = true)), Brand.Blue, Modifier.fillMaxWidth().height(340.dp).blur(if (pro) 0.dp else 8.dp),
                fixed = if (pro) fixed else emptyMap(), label = tr("Recovery map"))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Dot(c(BodyMaps.ready), tr("Ready")); Dot(c(BodyMaps.almost), tr("Almost")); Dot(c(BodyMaps.resting), tr("Resting"))
            }
        }
        if (pro) {
            BodyCard {
                tired.firstOrNull()?.let { t ->
                    Text(tr("{0} needs about {1} more hours.", BodyMaps.label(t), BodyMaps.hoursToReady(t, sets, muscleOf, now)), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                Text(if (best.isEmpty()) tr("Everything is still recovering. A rest day or light cardio is a good choice.")
                     else tr("Best today: {0}", best.take(2).joinToString(" " + tr("and") + " ") { BodyMaps.label(it) }),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("A guide from your logged sets, not medical advice. Go by how you feel."), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            }
            best.firstOrNull()?.let { g -> Primary(tr("Find exercises for {0}", BodyMaps.label(g).lowercase())) { onOpenMuscle(g) } }
        }
    }
}

// ---------------------------------------------------------------- 3D-5 · Month heat map (Pro)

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
    val ms = { d: LocalDate -> d.atStartOfDay(zone).toInstant().toEpochMilli() }
    val end = first.plusMonths(1)
    val weeks = (0 until 6).map { first.plusDays(7L * it) }.filter { it.isBefore(end) }.map { it to minOf(end, it.plusDays(7)) }
    val span = week?.let { weeks.getOrNull(it) } ?: (first to end)
    val per = remember(sets, muscleOf, span) { BodyMaps.setsPerGroup(sets, muscleOf, ms(span.first), ms(span.second)) }
    val heat = BodyMaps.heat(per, stats.weeklyTarget.coerceAtLeast(1) * (if (week == null) 4 else 1))
    val top = per.filterKeys { it != "upperback" }.entries.sortedByDescending { it.value }.take(3)
    Screen(tr("Month heat map"), onBack) {
        if (!pro) LockedCard(tr("Month heat map"), tr("Your whole month on the body, week by week."), onOpenPro) else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthsBack++; week = null }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = tr("Earlier")) }
                Text(first.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale(com.repwise.app.engine.I18n.lang))).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { monthsBack = maxOf(0, monthsBack - 1); week = null }, enabled = monthsBack > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = tr("Later")) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                weeks.indices.forEach { i -> PillChip(tr("Wk {0}", i + 1), week == i) { week = i } }
                PillChip(tr("Month"), week == null) { week = null }
            }
        }
        BodyCard {
            Body3D(listOf(BodySlot(female), BodySlot(female, back = true)), Brand.Blue, Modifier.fillMaxWidth().height(320.dp).blur(if (pro) 0.dp else 8.dp),
                heat = if (pro) heat else emptyMap(), replay = (week ?: 9) + monthsBack * 10, label = tr("Month heat map"))
            Box(Modifier.align(Alignment.CenterHorizontally)) { DepthLegend() }
        }
        if (pro && top.isNotEmpty()) BodyCard {
            Text(tr("Most trained"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val most = (top.first().value).coerceAtLeast(1)
            top.forEach { (g, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(BodyMaps.label(g), style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(110.dp))
                    Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Brand.Line)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(n.toFloat() / most).clip(RoundedCornerShape(4.dp)).background(Brand.Blue))
                    }
                    Text(if (n == 1) tr("1 set") else tr("{0} sets", n), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.width(64.dp).padding(start = 8.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 3D-6 · Crew side by side

/** Coarse groups (chest, back, shoulders, arms, legs, core) spread onto the body's groups. Same as iOS CrewBodies.heat. */
fun crewHeat(m: Map<String, Int>): Map<String, Double> {
    val spread = mapOf("chest" to listOf("chest"), "back" to listOf("back", "upperback"), "shoulders" to listOf("shoulders"),
        "arms" to listOf("arms", "armsback"), "legs" to listOf("legs", "legsback", "glutes", "calves"), "core" to listOf("core"))
    val out = HashMap<String, Double>()
    for ((k, gs) in spread) { val n = m[k] ?: 0; if (n > 0) gs.forEach { out[it] = minOf(1.0, n / 12.0) } }
    return out
}

/** "You both skipped legs this week. Train it together?" */
fun crewNudge(you: Map<String, Int>, them: Map<String, Int>): String? {
    if (you.values.sum() == 0 && them.values.sum() == 0) return null
    for ((k, label) in listOf("legs" to tr("legs"), "back" to tr("back"), "chest" to tr("chest"))) {
        if ((you[k] ?: 0) == 0 && (them[k] ?: 0) == 0) return tr("You both skipped {0} this week. Train it together?", label)
    }
    return null
}

@Composable
fun CrewBodies(vm: MainViewModel, you: Map<String, Int>, them: Map<String, Int>, name: String) {
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Body3D(listOf(BodySlot(female, heat = crewHeat(you)), BodySlot(them["female"] == 1, heat = crewHeat(them))), Brand.Blue,
            Modifier.fillMaxWidth().height(300.dp), replay = 1, label = tr("You vs {0}", name))
        Row {
            Text(tr("You · {0} sets", you.filterKeys { it != "female" }.values.sum()), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text("$name · " + tr("{0} sets", them.filterKeys { it != "female" }.values.sum()), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        crewNudge(you, them)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk) }
    }
}

// ---------------------------------------------------------------- 3D-7 · Full-body week badge

@Composable
fun FullBodyBadgeCard(vm: MainViewModel) {
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    val now = System.currentTimeMillis()
    val monday = BodyMaps.weekStart(now)
    val hit = remember(sets, muscleOf) { BodyMaps.groupsHit(BodyMaps.setsPerGroup(sets, muscleOf, monday, now + 1)) }
    val earned = remember(sets, muscleOf) { BodyMaps.fullBodyWeeks(sets, muscleOf, now) }
    val missing = BodyMaps.groups.filter { it !in hit && it != "upperback" }
    BodyCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Body3D(listOf(BodySlot(female)), Brand.Blue, Modifier.width(130.dp).height(240.dp), heat = hit.associateWith { 0.55 }, pulse = missing.toSet(), label = tr("Full body week"))
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HexMedal("${BodyMaps.groups.size}", 3, earned > 0, 56.dp)
                Text(tr("Full body week"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(when (earned) { 0 -> tr("Train every muscle group in one week to earn it."); 1 -> tr("Earned once."); else -> tr("Earned {0} times.", earned) },
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
        Text(tr("This week: {0} of {1}", hit.size, BodyMaps.groups.size), fontWeight = FontWeight.Bold)
        LinearProgressIndicator(progress = { hit.size.toFloat() / BodyMaps.groups.size }, color = Brand.Blue, trackColor = Brand.Line, modifier = Modifier.fillMaxWidth())
        Text(if (missing.isEmpty()) tr("Every muscle group trained this week. Nice work.")
             else tr("Left: {0}", missing.take(4).joinToString(", ") { BodyMaps.label(it).lowercase() }),
            style = MaterialTheme.typography.bodySmall, color = if (missing.isEmpty()) Brand.Up else Brand.Muted)
    }
}

// ---------------------------------------------------------------- 3D-8 · Share your week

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
    val lifts = sets.filter { it.startedAt >= monday && it.weightKg > 0 }.groupBy { it.exerciseId }
        .mapNotNull { (_, v) -> v.maxByOrNull { it.weightKg } }.sortedByDescending { it.weightKg }.take(3)
        .map { "${names[it.exerciseId] ?: ""} · ${Units.w(it.weightKg)} × ${it.reps}" }
    val date = DateTimeFormatter.ofPattern("MMM d", Locale(com.repwise.app.engine.I18n.lang)).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(monday))
    Screen(tr("Share your week"), onBack) {
        Surface(shape = RoundedCornerShape(22.dp), color = Color(0xFF0E0F11), border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth().height(480.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text(tr("MY WEEK · {0}", date.uppercase()), style = MaterialTheme.typography.labelSmall, color = Color(0xFFA3A7AF))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column { Text("${w.workouts}", style = com.repwise.app.ui.theme.numberStyle(34), color = Color.White); Text(if (w.workouts == 1) tr("workout") else tr("workouts"), style = MaterialTheme.typography.labelSmall, color = Color(0xFFA3A7AF)) }
                    Column { Text(Units.whole(w.liftedKg), style = com.repwise.app.ui.theme.numberStyle(34), color = Color.White); Text(tr("{0} lifted", Units.label), style = MaterialTheme.typography.labelSmall, color = Color(0xFFA3A7AF)) }
                }
                if (style != 0) lifts.forEach { Text("★ $it", color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                if (style != 2) Body3D(listOf(BodySlot(female)), Brand.Blue, Modifier.fillMaxWidth().weight(1f),
                    heat = MuscleWeek.bodyHeat(stats.weeklySets, stats.weeklyTarget), capture = capture, label = tr("Share your week"))
                else Spacer(Modifier.weight(1f))
                Text("⬢ Ironcue", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA3A7AF), modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PillChip(tr("Body"), style == 0) { style = 0 }
            PillChip(tr("Body + lifts"), style == 1) { style = 1 }
            PillChip(tr("Just numbers"), style == 2) { style = 2 }
        }
        Primary(tr("Share or save")) {
            val make = { body: android.graphics.Bitmap? ->
                val bmp = ShareCards.week(context, body, tr("MY WEEK · {0}", date.uppercase()), w.workouts, if (w.workouts == 1) tr("workout") else tr("workouts"),
                    Units.whole(w.liftedKg), tr("{0} lifted", Units.label), if (style == 0) emptyList() else lifts, style != 2)
                ShareCards.share(context, bmp, "ironcue-week.png", tr("Share your week"))
            }
            if (style == 2) make(null) else capture.capture { make(it) }
        }
    }
}

// ---------------------------------------------------------------- 3D-4 · After-workout reveal

@Composable
fun WorkoutReveal(vm: MainViewModel, muscleSets: List<Pair<Muscle, Int>>) {
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val per = HashMap<String, Int>()
    muscleSets.forEach { (m, n) -> MuscleWeek.bodyGroups(m).forEach { per[it] = (per[it] ?: 0) + n } }
    val top = muscleSets.filter { it.second > 0 }.sortedByDescending { it.second }.take(3)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Body3D(listOf(BodySlot(female)), Brand.Blue, Modifier.fillMaxWidth().height(320.dp), heat = BodyMaps.heat(per, 8), replay = 1, fillOnOpen = true, label = tr("Muscles you trained"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            top.forEachIndexed { i, (m, n) ->
                Text(if (i == 0) tr("{0} · {1} sets", m.label, n) else "${m.label} · $n", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = if (i == 0) Color.White else Brand.BlueInk,
                    modifier = Modifier.dropIn().clip(RoundedCornerShape(10.dp)).background(if (i == 0) Brand.Blue else Brand.BlueSoft).padding(horizontal = 10.dp, vertical = 7.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- MB1 · Muscle balance

@Composable
fun BodyBalanceCard(vm: MainViewModel, onOpenPro: () -> Unit, onOpenMuscle: (String) -> Unit = {}) {
    val pro by vm.pro.collectAsStateWithLifecycle()
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val sets by vm.loggedSets.collectAsStateWithLifecycle()
    val muscleOf by vm.muscleOf.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val timesDone by vm.timesDone.collectAsStateWithLifecycle()
    val upNext by vm.upNext.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    var days by rememberSaveable { mutableStateOf(7) }
    var queued by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val per = remember(sets, muscleOf, days) { BodyMaps.setsPerMuscle(sets, muscleOf, now - days * 86_400_000L, now + 1) }
    val b = BodyMaps.balance(per.toMap())
    val heat = MuscleWeek.bodyHeat(per, stats.weeklyTarget.coerceAtLeast(1) * maxOf(1, days / 7))
    val behindColour = c(BodyMaps.behindBlue)
    BodyCard {
        Text(tr("Muscle balance"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7 to tr("7 days"), 30 to tr("30 days"), 90 to tr("90 days")).forEach { (d, l) ->
                val locked = d != 7 && !pro
                PillChip(if (locked) "$l · Pro" else l, days == d) { if (locked) onOpenPro() else days = d }
            }
        }
        if (per.sumOf { it.second } == 0) {
            Text(tr("Log a workout to see how your sets are spread across muscles."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        } else {
            Body3D(listOf(BodySlot(female), BodySlot(female, back = true)), Brand.Blue, Modifier.fillMaxWidth().height(280.dp), heat = heat,
                fixed = b.behind.associateWith { behindColour }, replay = days, label = tr("Muscle balance"), onTap = { it?.let(onOpenMuscle) })
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Dot(Brand.Blue, tr("Trained")); if (b.behind.isNotEmpty()) Dot(behindColour, tr("Behind"))
            }
            Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (b.push > 0) Box(Modifier.weight(b.push.toFloat()).fillMaxHeight().background(Brand.Blue))
                if (b.pull > 0) Box(Modifier.weight(b.pull.toFloat()).fillMaxHeight().background(if ("back" in b.behind) behindColour else Brand.Blue.copy(alpha = 0.6f)))
                if (b.legs > 0) Box(Modifier.weight(b.legs.toFloat()).fillMaxHeight().background(if ("legs" in b.behind) behindColour else Brand.Blue.copy(alpha = 0.35f)))
            }
            Row {
                Text(tr("Push {0}%", Math.round(b.push * 100)), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f))
                Text(tr("Pull {0}%", Math.round(b.pull * 100)), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(tr("Legs {0}%", Math.round(b.legs * 100)), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
            val h = b.headline
            if (h != null) {
                Text(h, fontWeight = FontWeight.Bold)
                b.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                val ex = b.fix?.let { m -> BodyMaps.exercisesFor(MuscleWeek.bodyGroups(m).first(), exercises.map { it.toInfo() }, timesDone, 1).firstOrNull() }
                if (ex != null) {
                    val done = queued || ex.id in upNext
                    Primary(if (done) tr("Added: {0}", ex.name) else if (active != null) tr("Add {0} to this workout", ex.name) else tr("Add {0} to my next workout", ex.name), enabled = !done) {
                        queued = vm.queueNext(ex.id)
                    }
                }
            } else Text(tr("Nicely balanced. Keep it up."), style = MaterialTheme.typography.bodySmall, color = Brand.Up)
        }
    }
}
