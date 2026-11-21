package com.repwise.app.ui

import com.repwise.app.engine.Units
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.ProfileLoad
import com.repwise.app.SwapChoice
import com.repwise.app.engine.PlannedExercise
import com.repwise.app.engine.WorkoutPlan
import com.repwise.app.model.FeedbackKind
import com.repwise.app.model.Joint
import com.repwise.app.ui.theme.Brand
import java.time.LocalTime
import kotlin.math.roundToInt

private val TIME_OPTIONS = listOf<Int?>(null, 30, 45, 60, 75)
private val CoachBubbleShape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
private val UserBubbleShape = RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)

@Composable
fun CoachScreen(vm: MainViewModel, onGoToWorkout: () -> Unit, onOpenAccount: () -> Unit, onOpenPro: () -> Unit = {}) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val choices by vm.choices.collectAsStateWithLifecycle()
    val load by vm.profile.collectAsStateWithLifecycle()
    val minutes = (load as? ProfileLoad.Ready)?.profile?.sessionMinutes
    val useLbs by vm.useLbs.collectAsStateWithLifecycle()
    val clearanceAdvised by vm.clearanceAdvised.collectAsStateWithLifecycle()

    var avoidDialog by remember { mutableStateOf(false) }
    var timeDialog by remember { mutableStateOf(false) }
    var swapFor by remember { mutableStateOf<PlannedExercise?>(null) }
    var askOpen by remember { mutableStateOf(false) }
    val pro by vm.pro.collectAsStateWithLifecycle()
    val editable = active == null

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        CoachHeader(useLbs = useLbs, onToggleUnits = { vm.toggleUnits() }, onOpenAccount = onOpenAccount)

        val p = plan
        if (p == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (active != null) {
                item { CoachBubble { Text("You have a workout in progress. Tap below to jump back in.") } }
            }
            if (clearanceAdvised) {
                item {
                    CoachBubble(warning = true) {
                        Text(
                            "Reminder: your health check suggested talking to a doctor before training hard. " +
                                "Until you have, keep the effort light and stop if you feel unwell.",
                        )
                    }
                }
            }
            item { CoachBubble { Text(greeting(p, minutes)) } }

            if (choices.feelingOff) item { UserBubble("I'm feeling off today") }
            if (choices.avoid.isNotEmpty()) {
                item {
                    UserBubble(
                        text = "Avoiding my ${choices.avoid.joinToString(" and ") { it.label.lowercase() }} today",
                        hint = if (editable) "Tap to change" else null,
                        onClick = if (editable) ({ avoidDialog = true }) else null,
                    )
                }
            }

            item {
                PlanCard(
                    items = p.items,
                    adjust = choices.loadAdjust,
                    editable = editable,
                    onFeedback = { id, kind -> vm.giveFeedback(id, kind) },
                    onSwap = { swapFor = it },
                )
            }

            // Coach notes (skip the first one; the greeting already says why this day was picked)
            items(p.notes.drop(1)) { note ->
                val warn = note.contains("physiotherapist") || note.contains("health professional")
                CoachBubble(warning = warn) { Text(note) }
            }
            if (p.items.isNotEmpty()) {
                item {
                    CoachBubble {
                        Text("Tap any exercise to see why I picked it, or to tell me it's too heavy or too light.")
                    }
                }
            }
        }

        if (editable) {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickReply(if (minutes == null) "How much time?" else "Time: $minutes min") { timeDialog = true }
                QuickReply(if (choices.feelingOff) "Feeling better" else "Feeling off", selected = choices.feelingOff) {
                    vm.setFeelingOff(!choices.feelingOff)
                }
                QuickReply(
                    if (choices.avoid.isEmpty()) "Avoid an area" else "Avoiding ${choices.avoid.size}",
                    selected = choices.avoid.isNotEmpty(),
                ) { avoidDialog = true }
                QuickReply("Ask the coach") { if (pro) askOpen = true else onOpenPro() }
            }
        }

        Button(
            onClick = { if (active != null) onGoToWorkout() else vm.startPlannedWorkout(onGoToWorkout) },
            enabled = active != null || p.items.isNotEmpty(),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 2.dp)
                .height(56.dp),
        ) {
            Text(
                if (active != null) "Continue workout" else "Start workout · ${p.estimatedMinutes} min",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        }
    }

    if (timeDialog) {
        TimeDialog(
            current = minutes,
            onPick = {
                vm.setSessionMinutes(it)
                timeDialog = false
            },
            onDismiss = { timeDialog = false },
        )
    }
    if (avoidDialog) {
        AvoidAreaDialog(
            initial = choices.avoid,
            onSave = {
                vm.setAvoid(it)
                avoidDialog = false
            },
            onDismiss = { avoidDialog = false },
        )
    }
    if (askOpen) AskCoachSheet(vm) { askOpen = false }
    swapFor?.let { item ->
        SwapDialog(
            title = "Swap ${item.exercise.name}",
            options = remember(item) { vm.swapOptionsForPlan(item) },
            onPick = {
                vm.swapPlanned(item.exercise.id, it.exercise.id)
                swapFor = null
            },
            onDismiss = { swapFor = null },
        )
    }
}

private fun greeting(p: WorkoutPlan, minutes: Int?): String {
    val hour = LocalTime.now().hour
    val hello = when {
        hour < 12 -> "Morning!"
        hour < 18 -> "Hi!"
        else -> "Evening!"
    }
    val muscles = p.day.muscles.take(2).joinToString(" and ") { it.label.lowercase() }
    val time = when {
        minutes == null -> "It takes about ${p.estimatedMinutes} minutes."
        p.estimatedMinutes <= minutes -> "I've fitted it to your $minutes minutes (about ${p.estimatedMinutes})."
        else -> "The shortest safe version takes about ${p.estimatedMinutes} minutes, a bit over your $minutes."
    }
    return if (p.notes.firstOrNull()?.startsWith("First session") == true) {
        if (p.items.any { it.sets.firstOrNull()?.weightKg != null && it.sets.first().weightKg!! > 0 }) {
            "$hello Here's your first ${p.day.label.lowercase()} day. I've estimated starting weights from people with your build, kept on the light side. If a set feels easy, go up a step. $time"
        } else {
            "$hello Here's your first ${p.day.label.lowercase()} day. Pick weights that feel challenging but leave 2–3 reps in the tank. I'll set the weights for you from next time. $time"
        }
    } else {
        "$hello Your $muscles are ${p.readinessPct}% recovered, so today is ${p.day.label.lowercase()} day. $time"
    }
}

// ------------------------------------------------------------------ building blocks

@Composable
private fun CoachHeader(useLbs: Boolean, onToggleUnits: () -> Unit, onOpenAccount: () -> Unit) {
    Surface(color = Brand.Card) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brand.Blue),
                    contentAlignment = Alignment.Center,
                ) { Text("R", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                Column(Modifier.weight(1f)) {
                    Text("Your coach", style = MaterialTheme.typography.titleLarge)
                    Text("Plans adapt to how you lift", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                UnitSwitch(useLbs = useLbs, onToggle = onToggleUnits, dark = false)
                OutlinedButton(
                    onClick = onOpenAccount,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp),
                    border = BorderStroke(1.dp, Brand.Line),
                    modifier = Modifier.size(44.dp),
                ) { Icon(Icons.Filled.AccountCircle, contentDescription = "Your account", tint = Brand.Ink) }
            }
            HorizontalDivider(color = Brand.Line)
        }
    }
}

@Composable
fun CoachBubble(warning: Boolean = false, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Surface(
            shape = CoachBubbleShape,
            color = if (warning) Brand.PainBg else Brand.Card,
            border = BorderStroke(1.dp, if (warning) Brand.PainBg else Brand.Line),
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                    androidx.compose.material3.LocalContentColor provides if (warning) Brand.PainInk else Brand.Ink,
                ) { content() }
            }
        }
    }
}

@Composable
private fun UserBubble(text: String, hint: String? = null, onClick: (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = UserBubbleShape,
            color = Brand.Blue,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall)
                if (hint != null) Text(hint, color = Color(0xFFDBE6FF), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun QuickReply(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Brand.Blue else Brand.BlueSoft,
        border = BorderStroke(1.dp, if (selected) Brand.Blue else Brand.BlueBorder),
        modifier = Modifier.heightIn(min = 44.dp),
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 11.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) Color.White else Brand.BlueInk, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun PlanCard(
    items: List<PlannedExercise>,
    adjust: Map<Long, Int>,
    editable: Boolean,
    onFeedback: (Long, FeedbackKind) -> Unit,
    onSwap: (PlannedExercise) -> Unit,
) {
    if (items.isEmpty()) return
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            items.forEachIndexed { i, item ->
                PlanRow(
                    item = item,
                    adjusted = adjust[item.exercise.id] ?: 0,
                    editable = editable,
                    onFeedback = { onFeedback(item.exercise.id, it) },
                    onSwap = { onSwap(item) },
                )
                if (i < items.lastIndex) HorizontalDivider(color = Brand.Divider)
            }
        }
    }
}

@Composable
private fun PlanRow(
    item: PlannedExercise,
    adjusted: Int,
    editable: Boolean,
    onFeedback: (FeedbackKind) -> Unit,
    onSwap: () -> Unit,
) {
    var open by remember(item.exercise.id) { mutableStateOf(false) }
    val first = item.sets.firstOrNull()
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClickLabel = if (open) "Hide details" else "Show why") { open = !open }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                item.supersetGroup?.let {
                    Text("BACK TO BACK · PAIR ${'A' + (it - 1)}", style = MaterialTheme.typography.labelSmall, color = Brand.Blue)
                }
                Text(item.exercise.name, style = MaterialTheme.typography.titleSmall)
                Text(setsSummary(item), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(loadText(first?.weightKg, item.exercise.equipType.name == "DUMBBELL"), style = MaterialTheme.typography.titleMedium)
                item.deltaKg?.takeIf { it != 0.0 }?.let { d ->
                    Text(
                        "${if (d > 0) "↑" else "↓"} ${Units.w(kotlin.math.abs(d))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (d > 0) Brand.Up else Brand.Muted,
                    )
                }
            }
            Icon(
                if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = Brand.Muted,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        if (open) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brand.Page)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Why: ") }
                        append(plainLanguage(item.reason))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                item.details.forEach { Text("• ${plainLanguage(it)}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                if (editable) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        SmallAction("Too heavy") { onFeedback(FeedbackKind.TOO_HEAVY) }
                        SmallAction("Too light") { onFeedback(FeedbackKind.TOO_LIGHT) }
                        SmallAction("Swap", icon = true) { onSwap() }
                    }
                    if (adjusted != 0) {
                        Text(
                            "Got it: weight ${if (adjusted < 0) "lowered" else "raised"} for today. I'll remember this next time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Brand.Up,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallAction(label: String, icon: Boolean = false, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Brand.Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Brand.Card, contentColor = Brand.Ink),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.heightIn(min = 44.dp),
    ) {
        if (icon) Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp).padding(end = 2.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

private fun setsSummary(item: PlannedExercise): String {
    val s = item.sets
    if (s.isEmpty()) return ""
    return if (s.all { it.reps == s.first().reps }) "${s.size} sets of ${s.first().reps}" else "${s.size} sets"
}

private fun loadText(w: Double?, perHand: Boolean): String = when {
    w == null -> "Your pick"
    w == 0.0 -> "Bodyweight"
    perHand -> "${Units.w(w)} each"
    else -> Units.w(w)
}

/** Swaps coaching jargon for everyday words in coach messages. */
fun plainLanguage(s: String): String = s
    .replace(Regex("""at ~(\d+(\.\d)?) RIR"""), "with ~$1 reps left")
    .replace("RIR", "reps left")
    .replace("estimated 1RM", "estimated max")
    .replace("Estimated 1RM", "Estimated max")
    .replace("e1RM", "estimated max")
    .replace("Deload", "Lighter week")
    .replace("deload", "lighter session")

// ------------------------------------------------------------------ dialogs

@Composable
private fun TimeDialog(current: Int?, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How much time do you have?") },
        text = {
            Column {
                Text(
                    "I'll fit the workout in: pairing exercises back to back first, then trimming extras. Main lifts stay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
                TIME_OPTIONS.forEach { m ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = current == m, onClick = { onPick(m) }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = current == m, onClick = null)
                        Text(if (m == null) "No limit" else "$m minutes", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * "Avoid an area today": pick body areas to leave out of this session. No pain scores, nothing saved,
 * no diagnosis. Cleared automatically when the workout is finished.
 */
@Composable
private fun AvoidAreaDialog(initial: Set<Joint>, onSave: (Set<Joint>) -> Unit, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Avoid an area today") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "I'll leave out exercises that load these areas for today's session only. Nothing is saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
                Joint.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { j ->
                            FilterChip(
                                selected = j in selected,
                                onClick = { selected = if (j in selected) selected - j else selected + j },
                                label = { Text(j.label) },
                            )
                        }
                    }
                }
                Surface(color = Brand.PainBg, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        "RepWise can't assess pain or injuries. Pain that is sharp, sudden, spreading or doesn't go away " +
                            "should be checked by a health professional. Chest pain, or pain with dizziness or shortness " +
                            "of breath: stop and call your local emergency number.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Brand.PainInk,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(selected) }) { Text(if (selected.isEmpty()) "Clear" else "Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Shared with the Workout screen. */
@Composable
fun SwapDialog(title: String, options: List<SwapChoice>, onPick: (SwapChoice) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    "Machine taken or not feeling it? Closest matches first. I've converted the weight for you.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
                if (options.isEmpty()) {
                    Text("Nothing else fits your equipment and the areas you're avoiding.", Modifier.padding(top = 12.dp))
                }
                Box(Modifier.heightIn(max = 380.dp)) {
                    LazyColumn {
                        items(options, key = { it.exercise.id }) { o ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable { onPick(o) }
                                    .padding(vertical = 10.dp),
                            ) {
                                Text(o.exercise.name, style = MaterialTheme.typography.titleSmall)
                                Text(o.preview, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

