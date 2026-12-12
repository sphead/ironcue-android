package com.repwise.app.ui

import androidx.compose.ui.draw.alpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Tune
import com.repwise.app.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import com.repwise.app.engine.tr

import com.repwise.app.engine.Units
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.ChatBubbleOutline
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
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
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
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedTextField
import com.repwise.app.data.ExerciseEntity

private val TIME_OPTIONS = listOf<Int?>(null, 30, 45, 60, 75)
private val CoachBubbleShape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
private val UserBubbleShape = RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)

@Composable
fun CoachScreen(vm: MainViewModel, onGoToWorkout: () -> Unit, onOpenAccount: () -> Unit, onOpenPro: () -> Unit = {}, onOpenPrograms: () -> Unit = {}, onBack: (() -> Unit)? = null) {
    val programView by vm.programView.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val choices by vm.choices.collectAsStateWithLifecycle()
    val load by vm.profile.collectAsStateWithLifecycle()
    val profile = (load as? ProfileLoad.Ready)?.profile
    val minutes = profile?.sessionMinutes
    val clearanceAdvised by vm.clearanceAdvised.collectAsStateWithLifecycle()

    var avoidDialog by remember { mutableStateOf(false) }
    var timeDialog by remember { mutableStateOf(false) }
    var swapFor by remember { mutableStateOf<PlannedExercise?>(null) }
    var askOpen by remember { mutableStateOf(false) }
    var moreNotes by remember { mutableStateOf(false) }
    val pro by vm.pro.collectAsStateWithLifecycle()
    val editable = active == null
    val weekGoal by vm.weekGoal.collectAsStateWithLifecycle()
    val weekPlan by vm.weekPlan.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var askReminders by remember { mutableStateOf(!com.repwise.app.notify.Notifier.settings(context).asked) }
    val shareChoice by com.repwise.app.telemetry.Telemetry.choice.collectAsStateWithLifecycle()
    val allExercises by vm.exercises.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    var aboutId by remember { mutableStateOf<Long?>(null) }
    var adjustOpen by remember { mutableStateOf(false) }
    val suggestion by vm.swapSuggestion.collectAsStateWithLifecycle()
    aboutId?.let { id -> allExercises.firstOrNull { it.id == id }?.let { ExercisePage(vm, it) { aboutId = null } } }

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        PlanHeader(
            plan = plan,
            program = programView,
            onBack = onBack,
            onAsk = { if (pro) askOpen = true else onOpenPro() },
            onPrograms = onOpenPrograms,
        )

        val p = plan
        if (p == null) {
            val pv = vm.planPreview
            if (pv == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(22.dp), color = Brand.Blue) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tr("TODAY"), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
                            Text(pv.title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(tr("{0} min", pv.minutes) + " · " + pv.exercises.take(4).joinToString(", "), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                                Text(tr("Updating today's plan…"), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        } else {
        val pain = tr("Pain that is sharp, sudden, spreading or doesn't go away should be checked by a health professional.")
        val warnings = p.notes.filter { it.contains(pain) }
        val others = p.notes.drop(1).filter { it !in warnings }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (clearanceAdvised) {
                item {
                    NoteCard(warning = true) {
                        Text(
                            tr("Reminder: your health check suggested talking to a doctor before training hard. ") +
                                tr("Until you have, keep the effort light and stop if you feel unwell."),
                        )
                    }
                }
            }
            weekPlan?.takeIf { active == null }?.let { wp ->
                item(key = "week-plan") { WeekPlanCard(wp, onClose = vm::dismissWeekPlan) }
            }
            // The coach's swap card: today's muscles are still tired and a fresher day is later this week.
            suggestion?.let { (sug, day) ->
                item(key = "swap-suggestion") {
                    val todayTitle = programView?.progress?.day?.title ?: p.title
                    SwapSuggestionCard(
                        title = tr("{0} still tired?", sug.group.label),
                        body = tr("Your {0} had {1} hard sets in the last 2 days. Doing {2} today lets them recover. {3} moves later this week.",
                            sug.group.label.lowercase(), sug.sets, day.day.title, todayTitle),
                        doLabel = tr("Do {0} today", day.day.title),
                        keepLabel = tr("Keep {0}", todayTitle),
                        onDo = { vm.swapProgramDay(day.position) },
                        onKeep = vm::keepTodaysDay,
                    )
                }
            }
            warnings.forEach { w -> item { NoteCard(warning = true) { Text(w) } } }
            item {
                PlanCard(
                    items = p.items,
                    adjust = choices.loadAdjust,
                    editable = editable,
                    onFeedback = { id, kind -> vm.giveFeedback(id, kind) },
                    onSwap = { swapFor = it },
                    onAbout = { aboutId = it },
                )
            }
            if (editable && p.items.isNotEmpty()) item(key = "adjust") {
                OutlinedButton(onClick = { adjustOpen = true }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(tr("Adjust today") + adjustSummary(minutes, choices.feelingOff, choices.avoid.size), Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
                }
            }
            // The rest of the coach's notes, behind "More".
            if (others.isNotEmpty() || p.items.isNotEmpty()) item {
                NoteCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("COACH'S NOTE"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                        if (moreNotes) {
                            others.forEach { Text(it) }
                            if (p.items.isNotEmpty()) Text(tr("Tap an exercise to see why I picked it, or to tell me it's too heavy or too light."), color = Brand.Muted)
                        } else {
                            Text(tr("Tap an exercise to see why I picked it, or to tell me it's too heavy or too light."), color = Brand.Muted, maxLines = 2)
                        }
                        if (others.isNotEmpty()) {
                            Text(
                                if (moreNotes) tr("Less") else tr("More"),
                                Modifier.clickable { moreNotes = !moreNotes }.padding(vertical = 4.dp),
                                color = Brand.Blue, style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
        // One Start button, always in reach.
        Surface(color = Brand.Page) {
            Column {
                HorizontalDivider(color = Brand.Line)
                Button(
                    onClick = { if (active != null) onGoToWorkout() else vm.startPlannedWorkout(onGoToWorkout) },
                    enabled = active != null || p.items.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Blue, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(56.dp),
                ) {
                    Text(
                        when {
                            active != null -> tr("Continue workout")
                            p.items.isEmpty() -> tr("Rest day")
                            else -> tr("Start workout")
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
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
    if (adjustOpen) AdjustTodaySheet(
        vm = vm,
        minutes = minutes,
        feelingOff = choices.feelingOff,
        avoidCount = choices.avoid.size,
        onAvoid = { adjustOpen = false; avoidDialog = true },
        onDismiss = { adjustOpen = false },
    )
    swapFor?.let { item ->
        SwapDialog(
            title = tr("Swap {0}", item.exercise.name),
            options = remember(item) { vm.swapOptionsForPlan(item) },
            onPick = {
                vm.swapPlanned(item.exercise.id, it.exercise.id)
                swapFor = null
            },
            onDismiss = { swapFor = null },
        )
    }
}

/** Your own routines (free: a few; Pro: unlimited). Lives in the Programs tab. */
@Composable
fun RoutinesSection(vm: MainViewModel, onStarted: () -> Unit, onOpenPro: () -> Unit) {
    val pro by vm.pro.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    var editingRoutine by remember { mutableStateOf<com.repwise.app.engine.Routine?>(null) }
    var shareError by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        shareError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Down) }
        if (routines.isEmpty()) {
            Text(
                tr("Build your own routine. The coach fills in the weights from your history and adjusts them as you get stronger."),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
            )
        }
        routines.forEach { r ->
            Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { editingRoutine = r }) {
                        Text(r.name, style = MaterialTheme.typography.titleSmall)
                        Text(tr("{0} exercises · tap to edit", r.items.size), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    IconButton(onClick = { shareRoutine(context, vm, r) { shareError = it } }) {
                        Icon(Icons.Filled.Share, contentDescription = tr("Share {0}", r.name), tint = Brand.Blue)
                    }
                    Button(onClick = { vm.startRoutine(r, onStarted) }, enabled = active == null) { Text(tr("Start")) }
                }
            }
        }
        if (com.repwise.app.engine.Routines.canCreate(routines.size, pro)) {
            OutlinedButton(onClick = { editingRoutine = com.repwise.app.engine.Routine() }, modifier = Modifier.fillMaxWidth()) {
                Text(if (pro) tr("New routine") else tr("New routine ({0} of {1} used)", routines.size, com.repwise.app.engine.Routines.FREE_LIMIT))
            }
        } else {
            LockedCard(
                tr("Unlimited routines"),
                tr("Free accounts can keep {0} routines. Go Pro to build as many as you like.", com.repwise.app.engine.Routines.FREE_LIMIT),
                onOpenPro,
            )
        }
    }
    editingRoutine?.let { r ->
        RoutineEditorDialog(
            equipment = vm.equipment(),
            initial = r,
            exercises = exercises,
            onSave = { vm.saveRoutine(it, exercises.map { e -> e.id }.toSet()).also { err -> if (err == null) editingRoutine = null } },
            onDelete = { vm.deleteRoutine(r.id); editingRoutine = null },
            onDismiss = { editingRoutine = null },
        )
    }
}

private fun greeting(p: WorkoutPlan, minutes: Int?): String {
    val hello = ""   // the header says hello
    val muscles = p.day.muscles.take(2).joinToString(tr(" and ")) { it.label.lowercase() }
    val time = when {
        minutes == null -> tr("It takes about {0} minutes.", p.estimatedMinutes)
        p.estimatedMinutes <= minutes -> tr("I've fitted it to your {0} minutes (about {1}).", minutes, p.estimatedMinutes)
        else -> tr("The shortest safe version takes about {0} minutes, a bit over your {1}.", p.estimatedMinutes, minutes)
    }
    p.program?.let { pr ->
        val where = if (pr.weeks != null) tr("Week {0} of {1} of {2}.", pr.week, pr.weeks, pr.programName) else "${pr.programName}."
        return tr("{0} {1} Today is {2}. {3}", hello, where, pr.day.title, time)
    }
    return if (p.notes.firstOrNull() in setOf(
            tr("First session: weights are estimated from people with your build and experience, set light on purpose. Ironcue calibrates from what you log."),
            tr("First session: choose weights that leave 2–3 reps in the tank. Ironcue calibrates from what you log."),
        )) {
        if (p.items.any { it.sets.firstOrNull()?.weightKg != null && it.sets.first().weightKg!! > 0 }) {
            tr("{0} Here's your first {1} day. I've estimated starting weights from people with your build, kept on the light side. If a set feels easy, go up a step. {2}", hello, p.day.label.lowercase(), time)
        } else {
            tr("{0} Here's your first {1} day. Pick weights that feel challenging but leave 2–3 reps in the tank. I'll set the weights for you from next time. {2}", hello, p.day.label.lowercase(), time)
        }
    } else {
        tr("{0} Your {1} are {2}% recovered, so today is {3} day. {4}", hello, muscles, p.readinessPct, p.day.label.lowercase(), time)
    }
}

// ------------------------------------------------------------------ today (week strip + today card)

/** Monday to Sunday: a green dot for each day you trained, today in blue. */
@Composable
internal fun WeekStripRow(days: List<com.repwise.app.engine.StripDay>, goal: com.repwise.app.engine.WeekGoal?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (goal != null) {
            Text(
                if (goal.done) tr("Weekly goal reached. Anything extra is a bonus.") else tr("{0} of {1} workouts this week", goal.workouts, goal.target),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
            )
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                val today = d.state == com.repwise.app.engine.StripState.TODAY || d.state == com.repwise.app.engine.StripState.TODAY_DONE
                val trained = d.state == com.repwise.app.engine.StripState.DONE || d.state == com.repwise.app.engine.StripState.TODAY_DONE
                val desc = d.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale(com.repwise.app.engine.I18n.lang)) +
                    (if (trained) ", " + tr("trained") else "") + (if (today) ", " + tr("today") else "")
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = desc },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(d.letter, style = MaterialTheme.typography.labelMedium, color = if (today) Brand.Ink else Brand.Muted, fontWeight = if (today) FontWeight.Bold else null)
                    val dot = Modifier.size(12.dp).clip(CircleShape)
                    when {
                        trained && today -> Box(dot.background(Brand.Up).border(2.dp, Brand.Blue, CircleShape))
                        trained -> Box(dot.background(Brand.Up))
                        today -> Box(dot.background(Brand.Blue))
                        else -> Box(dot.border(1.5.dp, Brand.Line, CircleShape))
                    }
                }
            }
        }
    }
}

/** Today's workout in one card: what, how long, why, and the three quick changes. */
@Composable
private fun TodayCard(
    plan: WorkoutPlan,
    program: com.repwise.app.ProgramView?,
    note: String,
    inProgress: Boolean,
    chips: @Composable () -> Unit,
) {
    Surface(shape = RoundedCornerShape(22.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val label = when {
                inProgress -> tr("IN PROGRESS")
                program != null && !program.locked && program.progress.weeks != null ->
                    tr("{0} · WEEK {1} OF {2}", program.program.name.uppercase(), program.progress.week, program.progress.weeks)
                program != null && !program.locked -> program.program.name.uppercase()
                else -> tr("TODAY")
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.BlueInk)
            Text(if (plan.items.isEmpty()) tr("Rest day") else plan.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (plan.items.isNotEmpty()) {
                Text(
                    listOf(
                        tr("{0} min", plan.estimatedMinutes),
                        if (plan.items.size == 1) tr("1 exercise") else tr("{0} exercises", plan.items.size),
                        plan.day.muscles.take(2).joinToString(tr(" and ")) { it.label },
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Brand.BlueInk,
                )
            }
            if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.bodyMedium)
            chips()
        }
    }
}

/** A quick change to today's plan (icon + words, 44 dp tall). */
@Composable
private fun AdjustChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) Brand.Blue else Brand.Card,
        border = BorderStroke(1.dp, if (selected) Brand.Blue else Brand.BlueBorder),
        modifier = Modifier.heightIn(min = 44.dp).semantics { this.selected = selected },
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = if (selected) Color.White else Brand.BlueInk, modifier = Modifier.size(18.dp))
            Text(label, color = if (selected) Color.White else Brand.BlueInk, style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ------------------------------------------------------------------ building blocks

/** Today's header: a short hello, the program you follow (tap for Programs), ask the coach, account. */
@Composable
private fun TodayHeader(
    name: String?,
    program: com.repwise.app.ProgramView?,
    onProgram: () -> Unit,
    onAsk: () -> Unit,
    onOpenAccount: () -> Unit,
) {
    val hour = LocalTime.now().hour
    val hello = when {
        hour < 12 -> tr("Good morning")
        hour < 18 -> tr("Good afternoon")
        else -> tr("Good evening")
    }
    Surface(color = Brand.Card) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (name.isNullOrBlank()) hello else "$hello, ${name.substringBefore(' ')}", style = MaterialTheme.typography.titleLarge)
                    val line = when {
                        program == null -> tr("No program · choose one")
                        program.locked -> program.program.name
                        program.progress.weeks != null -> tr("{0} · Week {1} · {2}", program.program.name, program.progress.week, program.progress.day.title)
                        else -> tr("{0} · {1}", program.program.name, program.progress.day.title)
                    }
                    Text(line, Modifier.clickable(onClick = onProgram), style = MaterialTheme.typography.bodySmall, color = Brand.Blue, maxLines = 1)
                }
                IconButton(onClick = onAsk) { Icon(Icons.Filled.ChatBubbleOutline, contentDescription = tr("Ask the coach"), tint = Brand.Ink) }
                IconButton(onClick = onOpenAccount) { Icon(Icons.Filled.AccountCircle, contentDescription = tr("Your account"), tint = Brand.Ink) }
            }
            HorizontalDivider(color = Brand.Line)
        }
    }
}

/** A plain note card (amber for safety warnings). */
/** Monday plan: this week's workouts, focus, lighter week and streak, in a few lines. */
@Composable
private fun WeekPlanCard(plan: com.repwise.app.engine.WeekPlan, onClose: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("YOUR WEEK"), style = MaterialTheme.typography.labelSmall, color = Brand.Blue, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text(tr("Got it")) }
            }
            plan.lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 10.dp)) }
            Text(
                tr("A suggestion based on your history. Train within your own capacity."),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 2.dp, end = 10.dp),
            )
        }
    }
}

@Composable
private fun NoteCard(warning: Boolean = false, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (warning) Brand.PainBg else Brand.Card,
        border = BorderStroke(1.dp, if (warning) Brand.PainBg else Brand.Line),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                androidx.compose.material3.LocalContentColor provides if (warning) Brand.PainInk else Brand.Ink,
            ) { content() }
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
    onAbout: (Long) -> Unit,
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
                    onAbout = { onAbout(item.exercise.id) },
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
    onAbout: () -> Unit,
) {
    var open by remember(item.exercise.id) { mutableStateOf(false) }
    val first = item.sets.firstOrNull()
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClickLabel = if (open) tr("Hide details") else tr("Show why")) { open = !open }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseThumb(item.exercise.name, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                item.supersetGroup?.let {
                    Text(tr("BACK TO BACK · PAIR {0}", 'A' + (it - 1)), style = MaterialTheme.typography.labelSmall, color = Brand.Blue)
                }
                Text(item.exercise.name, style = MaterialTheme.typography.titleSmall)
                Text(setsSummary(item), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(if (item.exercise.timed) tr("Timed") else if (item.exercise.repsOnly) tr("No weight") else loadText(first?.weightKg, item.exercise.equipType.name == "DUMBBELL"), style = MaterialTheme.typography.titleMedium)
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
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(tr("Why: ")) }
                        append(plainLanguage(item.reason))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                item.details.forEach { Text("• ${plainLanguage(it)}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                TextButton(onClick = onAbout, contentPadding = PaddingValues(0.dp)) { Text(tr("How to do it, your records and history →")) }
                if (editable) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        if (!item.exercise.repsOnly && !item.exercise.timed) {
                            SmallAction(tr("Too heavy")) { onFeedback(FeedbackKind.TOO_HEAVY) }
                            SmallAction(tr("Too light")) { onFeedback(FeedbackKind.TOO_LIGHT) }
                        }
                        SmallAction(tr("Swap"), icon = true) { onSwap() }
                    }
                    if (adjusted != 0) {
                        Text(
                            tr("Got it: weight {0} for today. I'll remember this next time.", if (adjusted < 0) tr("lowered") else tr("raised")),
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
    if (item.exercise.timed) {
        return if (s.all { it.reps == s.first().reps }) tr("{0} sets of {1} s", s.size, s.first().reps) else tr("{0} sets", s.size)
    }
    return if (s.all { it.reps == s.first().reps }) tr("{0} sets of {1}", s.size, s.first().reps) else "${s.size} sets"
}

private fun loadText(w: Double?, perHand: Boolean): String = when {
    w == null -> tr("Your pick")
    w == 0.0 -> tr("Bodyweight")
    perHand -> "${Units.w(w)} each"
    else -> Units.w(w)
}

/** Swaps coaching jargon for everyday words in coach messages. */
fun plainLanguage(s: String): String = s
    .replace(Regex("""at ~(\d+(\.\d)?) RIR"""), tr("with ~$1 reps left"))
    .replace("RIR", tr("reps left"))
    .replace("estimated 1RM", tr("estimated max"))
    .replace("Estimated 1RM", tr("Estimated max"))
    .replace("e1RM", tr("estimated max"))
    .replace("Deload", tr("Lighter week"))
    .replace("deload", tr("lighter session"))

// ------------------------------------------------------------------ dialogs

@Composable
private fun TimeDialog(current: Int?, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("How much time do you have?")) },
        text = {
            Column {
                Text(
                    tr("I'll fit the workout in: pairing exercises back to back first, then trimming extras. Main lifts stay."),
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
                        Text(if (m == null) tr("No limit") else "$m minutes", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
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
        title = { Text(tr("Avoid an area today")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    tr("I'll leave out exercises that load these areas for today's session only. Nothing is saved."),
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
                        tr("Ironcue can't assess pain or injuries. Pain that is sharp, sudden, spreading or doesn't go away ") +
                            tr("should be checked by a health professional. Chest pain, or pain with dizziness or shortness ") +
                            tr("of breath: stop and call your local emergency number."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Brand.PainInk,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(selected) }) { Text(if (selected.isEmpty()) tr("Clear") else tr("Apply")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

/** Shared with the Workout screen. The 3 best matches first; the rest behind "Show more". */
@Composable
fun SwapDialog(title: String, options: List<SwapChoice>, onPick: (SwapChoice) -> Unit, onDismiss: () -> Unit) {
    var more by remember(options) { mutableStateOf(options.none { it.best }) }
    val best = options.filter { it.best }
    val rest = options.filterNot { it.best }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    tr("Machine taken or not feeling it? Same muscle and movement, with your weight carried over."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
                if (options.isEmpty()) {
                    Text(tr("Nothing else fits your equipment and the areas you're avoiding."), Modifier.padding(top = 12.dp))
                }
                Box(Modifier.heightIn(max = 420.dp)) {
                    LazyColumn {
                        if (best.isNotEmpty()) item(key = "best") {
                            Text(tr("Best matches"), style = MaterialTheme.typography.labelLarge, color = Brand.Blue, modifier = Modifier.padding(top = 10.dp))
                        }
                        items(best, key = { "b" + it.exercise.id }) { o -> SwapRow(o, onPick) }
                        if (rest.isNotEmpty() && !more) item(key = "more") {
                            TextButton(onClick = { more = true }) { Text(tr("Show {0} more", rest.size)) }
                        }
                        if (more) {
                            if (best.isNotEmpty() && rest.isNotEmpty()) item(key = "others") {
                                Text(tr("Other options"), style = MaterialTheme.typography.labelLarge, color = Brand.Muted, modifier = Modifier.padding(top = 10.dp))
                            }
                            items(rest, key = { "r" + it.exercise.id }) { o -> SwapRow(o, onPick) }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

@Composable
private fun SwapRow(o: SwapChoice, onPick: (SwapChoice) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onPick(o) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ExerciseThumb(o.exercise.name, 40.dp)
        Column {
            Text(o.exercise.name, style = MaterialTheme.typography.titleSmall)
            Text(o.preview, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}



// ============================================================================ your own programs

@Composable
internal fun RoutineEditorDialog(
    initial: com.repwise.app.engine.Routine,
    exercises: List<ExerciseEntity>,
    onSave: (com.repwise.app.engine.Routine) -> String?,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    equipment: com.repwise.app.model.Equipment? = null,
) {
    var name by remember { mutableStateOf(initial.name) }
    val items = remember { mutableStateListOf(*initial.items.toTypedArray()) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val names = exercises.associate { it.id to it.name }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) tr("New routine") else tr("Edit routine")) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 460.dp)) {
                item {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it; error = null },
                        label = { Text(tr("Name")) }, placeholder = { Text(tr("e.g. Push day")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
                itemsIndexed(items) { i, it ->
                    Surface(shape = RoundedCornerShape(14.dp), color = Brand.Page, border = BorderStroke(1.dp, Brand.Line)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val exName = names[it.exerciseId] ?: tr("Exercise")
                                ExerciseThumb(exName)
                                Text(exName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { items.removeAt(i) }) { Text(tr("Remove")) }
                            }
                            val sr = com.repwise.app.engine.Routines.SET_RANGE
                            val rr = com.repwise.app.engine.Routines.REP_RANGE
                            StepperRow(tr("Sets"), it.sets.toString(),
                                { items[i] = it.copy(sets = (it.sets - 1).coerceIn(sr)) }, { items[i] = it.copy(sets = (it.sets + 1).coerceIn(sr)) },
                                minusEnabled = it.sets > sr.first, plusEnabled = it.sets < sr.last)
                            StepperRow(tr("Reps"), it.reps.toString(),
                                { items[i] = it.copy(reps = (it.reps - 1).coerceIn(rr)) }, { items[i] = it.copy(reps = (it.reps + 1).coerceIn(rr)) },
                                minusEnabled = it.reps > rr.first, plusEnabled = it.reps < rr.last)
                        }
                    }
                }
                if (items.size < com.repwise.app.engine.Routines.MAX_ITEMS) {
                    item { OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("Add exercise")) } }
                }
                item { Text(tr("The coach fills in the weights from your history when you start."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                error?.let { e -> item { Text(e, style = MaterialTheme.typography.bodySmall, color = Brand.Down) } }
                if (initial.id != 0L) {
                    item { TextButton(onClick = { confirmDelete = true }) { Text(tr("Delete routine"), color = Brand.Down) } }
                }
            }
        },
        confirmButton = { TextButton(onClick = { error = onSave(initial.copy(name = name, items = items.toList())) }) { Text(tr("Save")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
    if (picking) {
        ExercisePickerDialog(
            equipment = equipment,
            exercises = exercises,
            onPick = { ex -> items.add(com.repwise.app.engine.RoutineItem(ex.id)); picking = false },
            onPickMany = { list -> list.forEach { ex -> items.add(com.repwise.app.engine.RoutineItem(ex.id)) }; picking = false },
            title = tr("Add to routine"),
            onCreate = null,
            onDismiss = { picking = false },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Delete this routine?")) },
            text = { Text(tr("Workouts you already did with it stay in your history.")) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(tr("Delete"), color = Brand.Down) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel")) } },
        )
    }
}


// ------------------------------------------------------------------ See the plan: header, swap card, Adjust today

/** Back to Home, the program and week, the day's name and one line about it; Ask the coach and Programs behind ⋯. */
@Composable
private fun PlanHeader(plan: WorkoutPlan?, program: com.repwise.app.ProgramView?, onBack: (() -> Unit)?, onAsk: () -> Unit, onPrograms: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(Brand.Page)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                TextButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(tr("Home"), Modifier.padding(start = 4.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreHoriz, contentDescription = tr("More options"), tint = Brand.Ink) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(tr("Ask the coach")) }, leadingIcon = { Icon(Icons.Filled.ChatBubbleOutline, null) }, onClick = { menu = false; onAsk() })
                    DropdownMenuItem(text = { Text(tr("Programs")) }, leadingIcon = { Icon(Icons.Filled.CalendarMonth, null) }, onClick = { menu = false; onPrograms() })
                }
            }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 6.dp)) {
            val label = when {
                program == null || program.locked -> tr("PICKED BY THE COACH")
                program.progress.weeks != null -> tr("{0} · WEEK {1} OF {2}", program.program.name.uppercase(), program.progress.week, program.progress.weeks!!)
                else -> program.program.name.uppercase()
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Blue, fontWeight = FontWeight.ExtraBold)
            if (plan != null) {
                Text(if (plan.items.isEmpty()) tr("Rest day") else (plan.program?.day?.title ?: plan.title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                if (plan.items.isNotEmpty()) {
                    val muscles = plan.day.muscles.take(2).joinToString(tr(" and ")) { it.label.lowercase() }
                    Text(listOf(if (plan.items.size == 1) tr("1 exercise") else tr("{0} exercises", plan.items.size), tr("about {0} min", plan.estimatedMinutes), muscles)
                        .filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                }
            }
        }
    }
}

@Composable
private fun SwapSuggestionCard(title: String, body: String, doLabel: String, keepLabel: String, onDo: () -> Unit, onKeep: () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Blue)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDo, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).heightIn(min = 44.dp)) { Text(doLabel, maxLines = 1) }
                OutlinedButton(onClick = onKeep, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).heightIn(min = 44.dp)) { Text(keepLabel, maxLines = 1) }
            }
        }
    }
}

/** " · 45 min, tired" after "Adjust today", so changes stay visible. */
private fun adjustSummary(minutes: Int?, tired: Boolean, avoid: Int): String {
    val parts = listOfNotNull(minutes?.let { tr("{0} min", it) }, if (tired) tr("tired") else null, if (avoid > 0) tr("avoiding {0}", avoid) else null)
    return if (parts.isEmpty()) "" else " · " + parts.joinToString(", ")
}

/** Everything that changes today's workout, in one sheet: time, feeling tired, avoid an area, do a different day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdjustTodaySheet(vm: MainViewModel, minutes: Int?, feelingOff: Boolean, avoidCount: Int, onAvoid: () -> Unit, onDismiss: () -> Unit) {
    val week by vm.programWeek.collectAsStateWithLifecycle()
    var pickingDay by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Int?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Brand.Card) {
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!pickingDay) {
                Text(tr("Adjust today"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(tr("TIME YOU HAVE"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf<Int?>(30, 45, null).forEach { m ->
                        FilterChip(selected = minutes == m, onClick = { vm.setSessionMinutes(m) },
                            label = { Text(if (m == null) tr("Full") else tr("{0} min", m)) })
                    }
                }
                AdjustRow(tr("Feeling tired"), tr("Lighter weights, fewer sets today"), selected = feelingOff) { vm.setFeelingOff(!feelingOff) }
                AdjustRow(tr("Avoid an area"), if (avoidCount > 0) tr("Avoiding {0} areas · tap to change", avoidCount) else tr("Skip exercises that load a sore spot"), selected = avoidCount > 0, onClick = onAvoid)
                if (week.count { it.state == com.repwise.app.engine.WeekDayEntry.State.LATER } > 0) {
                    AdjustRow(tr("Do a different day"), tr("Pick another day from this week"), selected = false, chevron = true) { pickingDay = true }
                }
                Button(onClick = onDismiss, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp)) { Text(tr("Done"), fontWeight = FontWeight.ExtraBold) }
            } else {
                TextButton(onClick = { pickingDay = false; picked = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(tr("Adjust today"), Modifier.padding(start = 4.dp))
                }
                Text(tr("Do a different day"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(tr("The day you skip moves later this week, so you still do every day."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                val today = week.firstOrNull { it.state == com.repwise.app.engine.WeekDayEntry.State.TODAY }
                week.forEach { d ->
                    val done = d.state == com.repwise.app.engine.WeekDayEntry.State.DONE
                    val isToday = d.state == com.repwise.app.engine.WeekDayEntry.State.TODAY
                    val sub = when {
                        done -> tr("Done this week")
                        isToday -> tr("Today")
                        else -> tr("Workout {0} of {1} this week", d.position + 1, week.size)
                    }
                    Surface(
                        onClick = { if (!done && !isToday) picked = d.position },
                        enabled = !done && !isToday,
                        shape = RoundedCornerShape(14.dp),
                        color = if (picked == d.position) Brand.BlueSoft else Brand.Page,
                        border = BorderStroke(1.dp, if (picked == d.position) Brand.Blue else Brand.Line),
                        modifier = Modifier.fillMaxWidth().alpha(if (done) 0.5f else 1f),
                    ) {
                        Row(Modifier.padding(14.dp).heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.day.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                            if (!done && !isToday) RadioButton(selected = picked == d.position, onClick = null)
                        }
                    }
                }
                val pick = week.firstOrNull { it.position == picked }
                if (pick != null && today != null) {
                    Text(tr("{0} moves to workout {1} of {2} this week.", today.day.title, pick.position + 1, week.size), color = Brand.Up, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { pick?.let { vm.swapProgramDay(it.position); onDismiss() } },
                    enabled = pick != null,
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp),
                ) { Text(pick?.let { tr("Do {0} today", it.day.title) } ?: tr("Pick a day"), fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

@Composable
private fun AdjustRow(title: String, sub: String, selected: Boolean, chevron: Boolean = false, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), color = if (selected) Brand.BlueSoft else Brand.Page,
        border = BorderStroke(1.dp, if (selected) Brand.Blue else Brand.Line), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Muted)
            else if (selected) Icon(Icons.Filled.Check, contentDescription = tr("On"), tint = Brand.Blue)
        }
    }
}
