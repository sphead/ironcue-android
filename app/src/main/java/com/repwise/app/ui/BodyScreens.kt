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

internal fun c(rgb: BodyMaps.RGB) = Color(rgb.argb())
internal fun accentRgb() = BodyMaps.RGB.of(Brand.Blue.toArgb())

@Composable
internal fun BodyCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
internal fun Dot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(start = 5.dp))
    }
}

@Composable
internal fun DepthLegend() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(0.0 to tr("Some sets"), 0.5 to tr("Good week"), 1.0 to tr("Lots")).forEach { (h, l) -> Dot(c(BodyMaps.shade(accentRgb(), h)), l) }
    }
}

@Composable
internal fun Primary(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val i = remember { MutableInteractionSource() }
    androidx.compose.material3.Button(onClick = onClick, enabled = enabled, interactionSource = i, shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Brand.Blue, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).squish(i)) { Text(text, fontWeight = FontWeight.Bold) }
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

// ---------------------------------------------------------------- 3D-3 · Recovery map (Pro)

// ---------------------------------------------------------------- 3D-5 · Month heat map (Pro)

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

// ---------------------------------------------------------------- 3D-8 · Share your week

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

