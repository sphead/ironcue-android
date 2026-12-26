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
import androidx.compose.ui.draw.alpha
import com.repwise.app.ProfileLoad
import com.repwise.app.ProgramView
import com.repwise.app.SwapChoice
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.engine.*
import com.repwise.app.model.*

/*
 * The pages behind Train, as approved on Dec 21. Same as iOS TrainingPages.swift.
 */

/** One row of an options sheet. */
class SheetOption(val icon: ImageVector, val title: String, val sub: String?, val go: () -> Unit)

/** What you can do here, as big rows from the bottom. */
@Composable
fun OptionsSheet(title: String, options: List<SheetOption>, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, title = { Text(title) },
    text = { Column(Modifier.verticalScroll(rememberScrollState())) { Rows(*options.map { o -> @Composable { CardRow(o.icon, o.title, o.sub, { onDismiss(); o.go() }) } }.toTypedArray()) } },
    confirmButton = { OutlinedButton(onClick = onDismiss) { Text(tr("Close")) } },
)

/** How much you did, then finish, keep going or throw it away. */
@Composable
fun FinishSheet(done: Int, total: Int, onFinish: () -> Unit, onKeep: () -> Unit, onDiscard: () -> Unit, /** Exercise and how many of its sets are open. */ left: List<Pair<String, Int>> = emptyList()) = AlertDialog(
    onDismissRequest = onKeep, title = { Text(tr("Finish workout?"), style = MaterialTheme.typography.headlineMedium) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Ring(if (total > 0) done.toFloat() / total else 0f, 92.dp) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("$done", style = numberStyle(34)); Small(tr("of {0}", total)) } }
            Column(Modifier.weight(1f)) {
                val open = total - done
                Text(if (open <= 0) tr("Every set is done") else if (open == 1) tr("1 set is still open") else tr("{0} sets are still open", open), style = MaterialTheme.typography.titleSmall)
                Small(tr("Only the sets you logged are saved. Your coach plans the next session from them."))
            }
        }
        if (left.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(tr("STILL OPEN"))
            left.take(5).forEach { (name, n) -> Row { Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Small(if (n == 1) tr("1 set") else tr("{0} sets", n)) } }
            if (left.size > 5) Small(tr("+ {0} more", left.size - 5))
        }
        }
    },
    confirmButton = { Button(onClick = onFinish) { Text(tr("Finish and save")) } },
    dismissButton = { OutlinedButton(onClick = onKeep) { Text(tr("Keep going")) }; TextButton(onClick = onDiscard) { Text(tr("Discard workout"), color = Brand.Down) } },
)

// ---------------------------------------------------------------- Today's plan

@Composable
fun CoachScreen(vm: MainViewModel, onGoToWorkout: () -> Unit, onOpenAccount: () -> Unit, onOpenPro: () -> Unit = {}, onOpenPrograms: () -> Unit = {}, onBack: (() -> Unit)? = null) {
    val program by vm.programView.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val choices by vm.choices.collectAsStateWithLifecycle()
    val load by vm.profile.collectAsStateWithLifecycle()
    val minutes = (load as? ProfileLoad.Ready)?.profile?.sessionMinutes
    val clearanceAdvised by vm.clearanceAdvised.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val weekPlan by vm.weekPlan.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val suggestion by vm.swapSuggestion.collectAsStateWithLifecycle()
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    var avoiding by remember { mutableStateOf(false) }
    var adjusting by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var openId by remember { mutableStateOf<Long?>(null) }
    var swapFor by remember { mutableStateOf<PlannedExercise?>(null) }
    var about by remember { mutableStateOf<ExerciseEntity?>(null) }
    val editable = active == null
    val p = plan
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(tr("Today")) }, navigationIcon = { if (onBack != null) BackKey(onBack) }, windowInsets = WindowInsets(0, 0, 0, 0), actions = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreHoriz, tr("More options")) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(tr("Ask the coach")) }, onClick = { menu = false; if (pro) asking = true else onOpenPro() })
                    DropdownMenuItem(text = { Text(tr("Programs")) }, onClick = { menu = false; onOpenPrograms() })
                }
            }
        })
        PageBody(Modifier.weight(1f)) {
            if (p == null) {
                vm.planPreview?.let { Text(it.title, style = MaterialTheme.typography.headlineLarge); Small(tr("Updating today's plan…")) }
                Skeleton(); return@PageBody
            }
            val pr = program?.takeIf { !it.locked }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (p.items.isEmpty()) tr("Rest day") else p.program?.day?.title ?: p.title, style = MaterialTheme.typography.headlineLarge)
                    Small(when {
                        pr == null -> tr("Picked by the coach")
                        pr.progress.weeks != null -> tr("Week {0} of {1} of {2}", pr.progress.week, pr.progress.weeks!!, pr.program.name)
                        else -> pr.program.name
                    })
                }
                BodyThumb(remember(p) { heatOf(p.items.map { it.exercise }) }, female, Modifier.width(110.dp))
            }
            val pain = tr("Pain that is sharp, sudden, spreading or doesn't go away should be checked by a health professional.")
            if (clearanceAdvised) NoteCard(Icons.Filled.Warning, tr("Reminder: your health check suggested talking to a doctor before training hard. ") + tr("Until you have, keep the effort light and stop if you feel unwell."))
            p.notes.filter { it.contains(pain) }.forEach { NoteCard(Icons.Filled.Warning, it) }
            // Today's muscles are still tired and a fresher day is later this week.
            suggestion?.let { (sug, day) ->
                val today = program?.progress?.day?.title ?: p.title
                RedCard(hot = true) {
                    Text(tr("{0} still tired?", sug.group.label), style = MaterialTheme.typography.titleLarge)
                    Text(tr("Your {0} had {1} hard sets in the last 2 days. Doing {2} today lets them recover. {3} moves later this week.", sug.group.label.lowercase(), sug.sets, day.day.title, today), style = MaterialTheme.typography.bodyMedium)
                    BigButton(tr("Do {0} today", day.day.title)) { vm.swapProgramDay(day.position) }
                    BigButton(tr("Keep {0}", today), quiet = true, onClick = vm::keepTodaysDay)
                }
            }
            if (p.items.isNotEmpty()) {
                Rows(*p.items.map { item -> @Composable { PlanLine(item, { about = exercises.firstOrNull { it.id == item.exercise.id } }) { openId = item.exercise.id } } }.toTypedArray())
                if (editable) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconChip(Icons.Filled.Schedule, tr("{0} min", p.estimatedMinutes), false) { adjusting = true }
                    IconChip(Icons.Filled.Edit, tr("Adjust today") + adjustSummary(minutes, choices.feelingOff, choices.avoid.size), minutes != null || choices.feelingOff || choices.avoid.isNotEmpty()) { adjusting = true }
                }
                CoachNote(greeting(p, minutes).trim(), p.notes.drop(1).filter { !it.contains(pain) }.take(2))
            } else EmptyState(tr("Rest day"), p.notes.firstOrNull() ?: tr("Everything is still recovering. A rest day or light cardio is a good choice."))
            weekPlan?.takeIf { editable }?.let { wp ->
                RedCard {
                    Label(tr("YOUR WEEK"), Brand.Link)
                    wp.lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Small(tr("A suggestion based on your history. Train within your own capacity."))
                    BigButton(tr("Got it"), quiet = true, onClick = vm::dismissWeekPlan)
                }
            }
        }
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 12.dp)) {
            BigButton(if (active != null) tr("Continue workout") else if (p?.items.isNullOrEmpty()) tr("Rest day") else tr("Start workout"), enabled = active != null || !p?.items.isNullOrEmpty()) {
                if (active != null) onGoToWorkout() else vm.startPlannedWorkout(onGoToWorkout)
            }
        }
    }
    p?.items?.firstOrNull { it.exercise.id == openId }?.let { item ->
        PlanItemSheet(item, choices.loadAdjust[item.exercise.id] ?: 0, editable, onFeedback = { vm.giveFeedback(item.exercise.id, it) }, onSwap = { openId = null; swapFor = item },
            onAbout = { openId = null; about = exercises.firstOrNull { it.id == item.exercise.id } }) { openId = null }
    }
    about?.let { ExercisePage(vm, it) { about = null } }
    if (asking) AskCoachSheet(vm) { asking = false }
    if (adjusting) AdjustTodaySheet(vm, minutes, choices.feelingOff, choices.avoid.size, onAvoid = { adjusting = false; avoiding = true }) { adjusting = false }
    if (avoiding) AvoidAreaDialog(vm, choices.avoid, onSave = { vm.setAvoid(it); avoiding = false }) { avoiding = false }
    swapFor?.let { item -> SwapDialog(tr("Swap {0}", item.exercise.name), remember(item) { vm.swapOptionsForPlan(item) }, onPick = { vm.swapPlanned(item.exercise.id, it.exercise.id); swapFor = null }) { swapFor = null } }
}

/** One line from the coach; tap to read the rest. */
@Composable
private fun CoachNote(first: String, more: List<String>) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = if (open) tr("Less") else tr("More")) { open = !open }.heightIn(min = 44.dp).padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(first, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, maxLines = if (open) Int.MAX_VALUE else 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (open) more.forEach { Small(it) }
        }
        Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = Brand.Muted)
    }
}

@Composable
private fun IconChip(icon: ImageVector, text: String, on: Boolean, onClick: () -> Unit) = Surface(onClick = onClick, shape = CircleShape, color = if (on) Brand.BlueSoft else Brand.Card, border = BorderStroke(1.dp, if (on) Brand.BlueBorder else Brand.Edge), modifier = Modifier.heightIn(min = 44.dp)) {
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(icon, null, tint = Brand.Link, modifier = Modifier.size(17.dp)); Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
}

private fun planLoad(item: PlannedExercise): String = if (item.exercise.timed || item.exercise.repsOnly) "" else item.sets.firstOrNull()?.weightKg?.takeIf { it > 0 }?.let { " · " + Units.w(it) } ?: ""

@Composable
private fun PlanLine(item: PlannedExercise, onPicture: () -> Unit, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).heightIn(min = 66.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
    // The picture opens how to do it; the rest of the row says why the coach picked it.
    Box(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = tr("How to do it"), onClick = onPicture)) { TurnsOver(item.exercise.name) { ExerciseThumb(it, 46.dp) } }
    Column(Modifier.weight(1f)) {
        item.supersetGroup?.let { Label(tr("BACK TO BACK · PAIR {0}", 'A' + (it - 1)), Brand.Link) }
        Text(item.exercise.name, style = MaterialTheme.typography.titleSmall)
        Small(setsSummary(item) + planLoad(item))
    }
    item.deltaKg?.takeIf { it != 0.0 }?.let { d -> Text("${if (d > 0) "↑" else "↓"} ${Units.w(kotlin.math.abs(d))}", style = MaterialTheme.typography.labelMedium, color = if (d > 0) Brand.Up else Brand.Muted) }
    RowArrow()
}

/** Why the coach picked it, and what you can change. */
@Composable
private fun PlanItemSheet(item: PlannedExercise, adjusted: Int, editable: Boolean, onFeedback: (FeedbackKind) -> Unit, onSwap: () -> Unit, onAbout: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, title = { Text(item.exercise.name) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Small(setsSummary(item) + planLoad(item))
            Label(tr("Why"), Brand.Link)
            Text(plainLanguage(item.reason))
            item.details.forEach { Small("• " + plainLanguage(it)) }
            if (adjusted != 0) Small(tr("Got it: weight {0} for today. I'll remember this next time.", if (adjusted < 0) tr("lowered") else tr("raised")), color = Brand.Up)
            Rows(
                { CardRow(Icons.AutoMirrored.Filled.MenuBook, tr("How to do it"), tr("Your records and history too"), onAbout) },
                if (editable) ({ CardRow(Icons.Filled.SwapHoriz, tr("Swap exercise"), tr("Best matches for the same muscles"), onSwap) }) else null,
                if (editable && !item.exercise.repsOnly && !item.exercise.timed) ({ CardRow(Icons.Filled.FavoriteBorder, tr("Too heavy"), null, { onFeedback(FeedbackKind.TOO_HEAVY) }) {} }) else null,
                if (editable && !item.exercise.repsOnly && !item.exercise.timed) ({ CardRow(Icons.Filled.Add, tr("Too light"), null, { onFeedback(FeedbackKind.TOO_LIGHT) }) {} }) else null,
            )
        }
    },
    confirmButton = { OutlinedButton(onClick = onDismiss) { Text(tr("Close")) } },
)

/** Everything that changes today's workout: time, feeling tired, avoid an area, do a different day. */
@Composable
internal fun AdjustTodaySheet(vm: MainViewModel, minutes: Int?, tired: Boolean, avoidCount: Int, onAvoid: () -> Unit, onDismiss: () -> Unit) {
    val week by vm.programWeek.collectAsStateWithLifecycle()
    var pickingDay by remember { mutableStateOf(false) }
    if (pickingDay) { PickDaySheet(vm, week, onBack = { pickingDay = false }, onDone = onDismiss); return }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(tr("Adjust today")) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Label(tr("TIME YOU HAVE"))
            Segments(listOf(30 to "30", 45 to "45", 60 to "60", 0 to tr("Full")), minutes ?: 0) { vm.setSessionMinutes(it.takeIf { m -> m > 0 }) }
            Rows(
                { SwitchRow(Icons.Filled.FavoriteBorder, tr("Feeling tired"), tr("Lighter weights, fewer sets today"), tired) { vm.setFeelingOff(it) } },
                { CardRow(Icons.Filled.AccessibilityNew, tr("Avoid an area"), if (avoidCount > 0) tr("Avoiding {0} areas · tap to change", avoidCount) else tr("Skip exercises that load a sore spot"), onAvoid) },
                if (week.any { it.state == WeekDayEntry.State.LATER }) ({ CardRow(Icons.Filled.SwapHoriz, tr("Do a different day"), tr("Pick another day from this week"), { pickingDay = true }) }) else null,
            )
        }
    }, confirmButton = { Button(onClick = onDismiss) { Text(tr("Done")) } })
}

@Composable
private fun PickDaySheet(vm: MainViewModel, week: List<WeekDayEntry>, onBack: () -> Unit, onDone: () -> Unit) {
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf<Int?>(null) }
    val today = week.firstOrNull { it.state == WeekDayEntry.State.TODAY }
    val pick = week.firstOrNull { it.position == picked }
    AlertDialog(onDismissRequest = onDone, title = { Text(tr("Do a different day")) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            week.forEach { d ->
                val later = d.state == WeekDayEntry.State.LATER
                Box(Modifier.alpha(if (d.state == WeekDayEntry.State.DONE) 0.5f else 1f)) {
                    RedCard(Modifier.clip(RoundedCornerShape(20.dp)).clickable(enabled = later) { picked = d.position }.semantics { selected = picked == d.position }, hot = picked == d.position) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BodyThumb(remember(d) { vm.heatOfNames(d.day.slots.map { it.names.first() }) }, female, Modifier.width(84.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.day.title, style = MaterialTheme.typography.titleLarge)
                                Small(when (d.state) { WeekDayEntry.State.DONE -> tr("Done this week"); WeekDayEntry.State.TODAY -> tr("Today's plan"); else -> tr("{0} exercises", d.day.slots.size) })
                            }
                            if (later) Tick(picked == d.position)
                        }
                    }
                }
            }
            Small(if (pick != null && today != null) tr("{0} moves to workout {1} of {2} this week.", today.day.title, pick.position + 1, week.size) else tr("The day you skip moves later this week, so you still do every day."))
        }
    }, confirmButton = { Button(onClick = { pick?.let { vm.swapProgramDay(it.position); onDone() } }, enabled = pick != null) { Text(pick?.let { tr("Do {0} today", it.day.title) } ?: tr("Pick a day")) } },
        dismissButton = { TextButton(onClick = onBack) { Text(tr("Back")) } })
}

/** Leave body areas out of today's session. No pain scores, nothing saved, no diagnosis; cleared when you finish. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AvoidAreaDialog(vm: MainViewModel, initial: Set<Joint>, onSave: (Set<Joint>) -> Unit, onDismiss: () -> Unit) {
    var chosen by remember { mutableStateOf(initial) }
    val changes = remember(chosen) { vm.changedByAvoiding(chosen - initial) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(tr("Avoid an area today")) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Small(tr("I'll leave out exercises that load these areas for today's session only. Nothing is saved."))
            Chips(Joint.entries.map { it to it.label }, { it in chosen }) { chosen = if (it in chosen) chosen - it else chosen + it }
            if (changes.isNotEmpty()) NoteCard(Icons.Filled.SwapHoriz, if (changes.size == 1) tr("1 exercise changes") else tr("{0} exercises change", changes.size), changes.joinToString(", "))
            Small(tr("Ironcue can't assess pain or injuries. Pain that is sharp, sudden, spreading or doesn't go away ") + tr("should be checked by a health professional. Chest pain, or pain with dizziness or shortness ") + tr("of breath: stop and call your local emergency number."), color = Brand.PainInk)
        }
    }, confirmButton = { Button(onClick = { onSave(chosen) }) { Text(tr("Apply")) } }, dismissButton = { OutlinedButton(onClick = { onSave(emptySet()) }) { Text(tr("Clear")) } })
}

/** The best matches first; the rest behind "Show more". Shared with the workout. */
@Composable
fun SwapDialog(title: String, options: List<SwapChoice>, onPick: (SwapChoice) -> Unit, onDismiss: () -> Unit) {
    var more by remember(options) { mutableStateOf(options.none { it.best }) }
    val best = options.filter { it.best }; val rest = options.filterNot { it.best }
    @Composable fun rows(l: List<SwapChoice>) = Rows(*l.map { o -> @Composable {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(o) }.heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ExerciseThumb(o.exercise.name, 44.dp)
            Column(Modifier.weight(1f)) { Text(o.exercise.name, style = MaterialTheme.typography.titleSmall); Small(o.preview) }
            Text(tr("Use"), style = MaterialTheme.typography.titleSmall)
        }
    } }.toTypedArray())
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (options.isEmpty()) Text(tr("Nothing else fits your equipment and the areas you're avoiding."))
            if (best.isNotEmpty()) { Label(tr("Best matches")); rows(best) }
            if (rest.isNotEmpty() && !more) TextButton(onClick = { more = true }) { Text(tr("Show {0} more", rest.size)) }
            if (more && rest.isNotEmpty()) { if (best.isNotEmpty()) Label(tr("Other options")); rows(rest.take(40)) }
        }
    }, confirmButton = { OutlinedButton(onClick = onDismiss) { Text(tr("Cancel")) } })
}

// ---------------------------------------------------------------- A program, and finding one

/** A program: its muscles, its weeks, its days, and one button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgramPage(
    vm: MainViewModel, pick: ProgramPick, alternatives: List<TrainingProgram>, onPickAlternative: (TrainingProgram) -> Unit, current: ProgramView?, pro: Boolean, canFollow: Boolean, crewLabel: String?,
    onTogether: (Int) -> Unit, onStart: (days: Int, trial: Boolean) -> Unit, onOpenPro: () -> Unit, onDismiss: () -> Unit,
) {
    val p = pick.program
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isCurrent = current?.program?.id == p.id
    var days by remember(p.id) { mutableIntStateOf(if (isCurrent) current!!.active.daysPerWeek else pick.daysPerWeek) }
    var switching by remember { mutableStateOf(false) }
    var openDay by remember(p.id) { mutableStateOf<Int?>(null) }
    FullPage(p.name, onDismiss, actions = {
        IconButton(onClick = {
            val text = p.name + " · " + (p.weeks?.let { tr("{0} weeks", it) + " · " } ?: "") + tr("{0} days a week", days) + "\nhttps://ironcue.app"
            runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tr("Share"))) }
        }) { Icon(Icons.Filled.Share, tr("Share")) }
    }, bottom = {
        when {
            !canFollow -> BigButton(tr("Unlock with Pro"), onClick = onOpenPro)
            isCurrent && days != current!!.active.daysPerWeek -> BigButton(tr("Restart with {0} days", days)) { onStart(days, false) }
            isCurrent -> BigButton(tr("You're on this program"), quiet = true, onClick = onDismiss)
            current != null -> BigButton(tr("Switch to this program")) { switching = true }
            else -> BigButton(tr("Start my plan")) { onStart(days, false) }
        }
        if (!canFollow) Small(tr("New Pro subscribers can try it free for 1 week. Cancel anytime in Google Play before the week ends and you won't be charged."), Modifier.fillMaxWidth(), center = true)
    }) {
        BodyThumb(remember(p.id) { vm.heatOfNames(p.days.flatMap { d -> d.slots.map { it.names.first() } }) }, female, Modifier.width(300.dp).align(Alignment.CenterHorizontally))
        if (alternatives.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { alternatives.forEach { a -> PillChip(a.name, a.id == p.id) { onPickAlternative(a) } } }
        Text(p.blurb, style = MaterialTheme.typography.bodyMedium)
        Small(listOf(p.goal, p.level.label, if (p.needs == Equipment.FULL_GYM) tr("Full gym") else tr("Gym or dumbbells"), if (p.free) tr("Free") else tr("Pro")).joinToString(" · "))
        RedCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.weeks?.let { tr("{0} weeks", it) } ?: tr("As long as you like"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); Small(tr("{0} days a week", days))
            }
            p.weeks?.let { n ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.clearAndSetSemantics {}) {
                    val at = if (isCurrent) current!!.progress.week else 1
                    (1..n).forEach { w ->
                        Column(Modifier.width(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(if (w in p.deloadWeeks) 14.dp else 20.dp).clip(CircleShape).then(if (w < at) Modifier.background(Brand.Blue) else Modifier.border(3.dp, if (w == at) Brand.Link else Brand.Track, CircleShape)))
                            }
                            Text("$w", style = MaterialTheme.typography.labelSmall, color = if (w == at) Brand.Ink else Brand.Muted)
                        }
                    }
                }
                if (p.deloadWeeks.isNotEmpty()) Small(tr("Lighter weeks so you recover: {0}", p.deloadWeeks.sorted().joinToString(", ")))
                if (!isCurrent) Small(tr("Start today and you finish around {0}. Miss a day and the plan moves with you.", java.time.LocalDate.now().plusWeeks(n.toLong()).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale(I18n.lang)))))
            }
            if (p.phases.size > 1) Small(p.phases.joinToString(" · ") { tr("from week {0}: {1}", it.fromWeek, it.name) }.replaceFirstChar { it.uppercase() })
        }
        if (p.dayOptions.size > 1) { Label(tr("DAYS PER WEEK")); Segments(p.dayOptions.map { it to "$it" }, days) { days = it } }
        Label(tr("WHAT YOU'LL DO"))
        // Free: the first day in full, the rest by name (Pro runs the plan for you).
        val full = if (canFollow) Int.MAX_VALUE else ProgramCatalog.previewFullDays(p, pro)
        Rows(*p.rotation(days).distinct().mapIndexed { n, i -> @Composable {
            val d = p.days[i]; val can = n < full
            Column {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = can) { openDay = if (openDay == n) null else n }.heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    MiniPlate("${n + 1}", false, 44.dp)
                    Column(Modifier.weight(1f)) { Text(d.title, style = MaterialTheme.typography.titleSmall); Small(tr("{0} exercises", d.slots.size)) }
                    if (can) Icon(if (openDay == n) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = Brand.Muted) else Icon(Icons.Filled.Lock, tr("Pro"), tint = Brand.Muted, modifier = Modifier.size(18.dp))
                }
                if (can && openDay == n) Column(Modifier.padding(start = 58.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    d.slots.forEach { s -> Row { Text(tr(s.names.first()), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); Small(if (s.repMin == s.repMax) "${s.sets} × ${s.repMin}" else "${s.sets} × ${s.repMin}–${s.repMax}") } }
                }
            }
        } }.toTypedArray())
        if (!p.free && !pro) RedCard {
            Label(tr("WHAT PRO ADDS"), Brand.Link)
            listOf(tr("The coach suggests every weight from your history"), tr("It changes week by week, with lighter weeks to recover"), tr("It keeps your place, even after a missed week")).forEach { l ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(Icons.Filled.Check, null, tint = Brand.Up, modifier = Modifier.size(20.dp)); Text(l, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        if (crewLabel != null && !(isCurrent && current?.active?.together == true)) {
            BigButton(tr("Follow together with {0}", crewLabel), quiet = true) { onTogether(days) }
            Small(tr("Same exercises for everyone, each at your own level with your own weights. Stronger lifters get a short bonus block."))
        }
        Small(tr("Your weights carry over from your history. If you can't do an exercise, the coach swaps in the same movement."))
        SafetyNote()
    }
    if (switching) AlertDialog(onDismissRequest = { switching = false }, title = { Text(tr("Switch to {0}?", p.name)) }, text = { Text(tr("You'll start {0} from week 1. Your workouts, records and weights all carry over.", p.name)) },
        confirmButton = { Button(onClick = { switching = false; onStart(days, false) }) { Text(tr("Switch")) } }, dismissButton = { TextButton(onClick = { switching = false }) { Text(tr("Cancel")) } })
}

/** Four questions, one per page, then your best fit. */
@Composable
internal fun QuizPage(defaultExperience: Experience, defaultDays: Int, defaultEquipment: Equipment, onPick: (ProgramPick) -> Unit, onDismiss: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var goal by remember { mutableStateOf<QuizGoal?>(null) }
    var days by remember { mutableIntStateOf(defaultDays.coerceIn(2, 6)) }
    var equipment by remember { mutableStateOf(if (defaultEquipment == Equipment.FULL_GYM) Equipment.FULL_GYM else Equipment.DUMBBELLS) }
    var experience by remember { mutableStateOf(defaultExperience) }
    val result = if (step == 4) ProgramCatalog.recommend(QuizAnswers(goal ?: QuizGoal.GENERAL, days, equipment, experience)) else null
    FullPage(tr("Find my program"), { if (step == 0) onDismiss() else step-- }, bottom = {
        if (result != null) BigButton(tr("See {0}", result.best.program.name)) { onPick(result.best) } else BigButton(tr("Next"), enabled = step > 0 || goal != null) { step++ }
    }) {
        if (step < 4) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Meter((step + 1) / 4f, Modifier.weight(1f)); Small(tr("{0} of 4", step + 1)) }
        Text(when (step) { 0 -> tr("What's your main goal?"); 1 -> tr("How many days a week can you train?"); 2 -> tr("Where do you train?"); 3 -> tr("How long have you been lifting?"); else -> tr("Your best fit") }, style = MaterialTheme.typography.headlineMedium)
        @Composable fun choice(icon: ImageVector, title: String, sub: String?, on: Boolean, pick: () -> Unit) = Rows({ CardRow(icon, title, sub, pick) { Tick(on) } }, hot = on)
        when (step) {
            0 -> QuizGoal.entries.forEach { g -> choice(when (g) { QuizGoal.STRENGTH -> Icons.Filled.FitnessCenter; QuizGoal.LEAN -> Icons.Filled.LocalFireDepartment; QuizGoal.RETURN -> Icons.Filled.Replay; QuizGoal.GENERAL -> Icons.Filled.FavoriteBorder; else -> Icons.Filled.AccessibilityNew }, g.label, null, goal == g) { goal = g } }
            1 -> listOf(2 to (tr("2 days") to tr("Full body each time")), 3 to (tr("3 days") to tr("A good start for most people")), 4 to (tr("4 days") to tr("Upper and lower days")), 5 to (tr("5 or 6 days") to tr("More focus on each muscle"))).forEach { (d, t) ->
                choice(Icons.Filled.CalendarMonth, t.first, t.second, days == d || (d == 5 && days == 6)) { days = d }
            }
            2 -> listOf(Triple(Equipment.FULL_GYM, tr("A full gym"), Icons.Filled.FitnessCenter), Triple(Equipment.DUMBBELLS, tr("At home, with dumbbells"), Icons.Filled.Home)).forEach { (e, l, i) -> choice(i, l, null, equipment == e) { equipment = e } }
            3 -> Experience.entries.forEach { x -> choice(Icons.AutoMirrored.Filled.TrendingUp, x.label, x.blurb, experience == x) { experience = x } }
            else -> result?.let { r ->
                ProgramThumb(r.best.program, active = false, pro = true, modifier = Modifier.fillMaxWidth()) { onPick(r.best) }
                Label(tr("Also a good fit:"))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { r.alternatives.forEach { a -> ProgramThumb(a.program, active = false, pro = true, modifier = Modifier.weight(1f)) { onPick(a) } } }
            }
        }
    }
}

// ---------------------------------------------------------------- Your own routines

/** Free: a few; Pro: unlimited. */
@Composable
fun RoutinesSection(vm: MainViewModel, onStarted: () -> Unit, onOpenPro: () -> Unit) {
    val pro by vm.pro.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Routine?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        error?.let { Small(it, color = Brand.Down) }
        if (routines.isEmpty()) EmptyState(tr("Make your own routine"), tr("Build your own routine. The coach fills in the weights from your history and adjusts them as you get stronger."))
        routines.forEach { r ->
            RedCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BodyThumb(remember(r, byId) { heatOf(r.items.mapNotNull { byId[it.exerciseId]?.toInfo() }) }, female, Modifier.width(104.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.titleLarge)
                        Small(tr("{0} exercises · about {1} min", r.items.size, r.items.sumOf { it.sets } * 3))
                        history.firstOrNull { it.workout.title == r.name }?.let { Small(tr("Last done {0}", fmtDay(it.workout.startedAt))) }
                    }
                    IconButton(onClick = { shareRoutine(context, vm, r) { error = it } }) { Icon(Icons.Filled.Share, tr("Share {0}", r.name), tint = Brand.Muted) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(tr("Start"), Modifier.weight(1f), enabled = active == null) { vm.startRoutine(r, onStarted) }
                    BigButton(tr("Edit"), Modifier.weight(1f), quiet = true) { editing = r }
                }
            }
        }
        if (Routines.canCreate(routines.size, pro)) LineButton(if (pro) tr("New routine") else tr("New routine ({0} of {1} used)", routines.size, Routines.FREE_LIMIT)) { editing = Routine() }
        else LockedCard(tr("Unlimited routines"), tr("Free accounts can keep {0} routines. Go Pro to build as many as you like.", Routines.FREE_LIMIT), onOpenPro)
    }
    editing?.let { r ->
        RoutineEditorDialog(r, exercises, onSave = { vm.saveRoutine(it, exercises.map { e -> e.id }.toSet()).also { err -> if (err == null) editing = null } }, onDelete = { vm.deleteRoutine(r.id); editing = null }, onDismiss = { editing = null }, equipment = vm.equipment())
    }
}

/** Name, exercises (hold a row's handle and drag to reorder), sets and reps. */
@Composable
internal fun RoutineEditorDialog(initial: Routine, exercises: List<ExerciseEntity>, onSave: (Routine) -> String?, onDelete: () -> Unit, onDismiss: () -> Unit, equipment: Equipment? = null) {
    var name by remember { mutableStateOf(initial.name) }
    val items = remember { mutableStateListOf(*initial.items.toTypedArray()) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }   // row, sets (true) or reps
    val names = remember(exercises) { exercises.associate { it.id to it.name } }
    FullPage(if (initial.id == 0L) tr("New routine") else tr("Edit routine"), onDismiss, actions = { Button(onClick = { error = onSave(initial.copy(name = name.trim(), items = items.toList())) }) { Text(tr("Save")) } }) {
        Label(tr("Name"))
        OutlinedTextField(name, { name = it.filter { c -> !c.isISOControl() }.take(40); error = null }, Modifier.fillMaxWidth(), placeholder = { Text(tr("e.g. Push day")) }, singleLine = true)
        error?.let { Small(it, color = Brand.Down) }
        items.forEachIndexed { i, it ->
            val ex = names[it.exerciseId] ?: tr("Exercise")
            // The same exercise can be in a routine twice: its second time gets its own key.
            androidx.compose.runtime.key(it.exerciseId, items.take(i).count { x -> x.exerciseId == it.exerciseId }) { RedCard(Modifier.glides()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column {
                        IconButton(onClick = { val x = items.removeAt(i); items.add(i - 1, x) }, enabled = i > 0, modifier = Modifier.size(width = 40.dp, height = 28.dp)) { Icon(Icons.Filled.KeyboardArrowUp, tr("Move {0} up", ex), tint = if (i > 0) Brand.Muted else Brand.Track) }
                        IconButton(onClick = { val x = items.removeAt(i); items.add(i + 1, x) }, enabled = i < items.lastIndex, modifier = Modifier.size(width = 40.dp, height = 28.dp)) { Icon(Icons.Filled.KeyboardArrowDown, tr("Move {0} down", ex), tint = if (i < items.lastIndex) Brand.Muted else Brand.Track) }
                    }
                    ExerciseThumb(ex, 44.dp)
                    Text(ex, Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { items.removeAt(i) }) { Icon(Icons.Filled.Close, tr("Remove {0}", ex), tint = Brand.Muted) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(tr("Sets") to it.sets, tr("Reps") to it.reps).forEachIndexed { k, (l, v) ->
                        Surface(onClick = { typing = i to (k == 0) }, shape = RoundedCornerShape(14.dp), color = Brand.Page, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.weight(1f).height(54.dp)) {
                            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { Text(l, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text("$v", style = numberStyle(26)) }
                        }
                    }
                }
            } }
        }
        if (items.size < Routines.MAX_ITEMS) BigButton("+ " + tr("Add exercise"), quiet = true) { picking = true }
        Small(tr("The coach fills in the weights from your history when you start."))
        if (initial.id != 0L) TextButton(onClick = { deleting = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(tr("Delete routine"), color = Brand.Down) }
    }
    typing?.let { (i, sets) ->
        val item = items.getOrNull(i)
        if (item == null) typing = null else {
            val range = if (sets) Routines.SET_RANGE else Routines.REP_RANGE; val v = if (sets) item.sets else item.reps
            fun put(n: Int) { items[i] = if (sets) item.copy(sets = n.coerceIn(range)) else item.copy(reps = n.coerceIn(range)) }
            AlertDialog(onDismissRequest = { typing = null }, title = { Text(names[item.exerciseId] ?: tr("Exercise")) },
                text = { BigStepper(if (sets) tr("Sets") else tr("Reps"), "$v", less = tr("Less"), more = tr("More"), onLess = { put(v - 1) }, onMore = { put(v + 1) }) },
                confirmButton = { Button(onClick = { typing = null }) { Text(tr("Done")) } })
        }
    }
    if (picking) ExercisePickerDialog(equipment = equipment, exercises = exercises, title = tr("Add to routine"), onCreate = null, onDismiss = { picking = false },
        onPick = { if (items.size < Routines.MAX_ITEMS) items.add(RoutineItem(it.id)); picking = false }, onPickMany = { l -> l.take(Routines.MAX_ITEMS - items.size).forEach { items.add(RoutineItem(it.id)) }; picking = false })
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text(tr("Delete this routine?")) }, text = { Text(tr("Workouts you already did with it stay in your history.")) },
        confirmButton = { Button(onClick = { deleting = false; onDelete() }) { Text(tr("Delete")) } }, dismissButton = { TextButton(onClick = { deleting = false }) { Text(tr("Cancel")) } })
}

/** A 4 to 8 week block: a lighter week and a test week, while the coach picks your days. */
@Composable
fun ProgramCard(status: BlockStatus?, onStart: (Int) -> Unit, onEnd: () -> Unit) {
    var ending by remember { mutableStateOf(false) }
    RedCard(hot = status != null) {
        Text(tr("Training block"), style = MaterialTheme.typography.titleLarge)
        if (status == null) {
            Small(tr("Run a 4–8 week block: build weeks, a planned lighter week to recover, then a test week to set new bests."))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf(4, 6, 8).forEach { n -> BigButton(tr("{0} weeks", n), Modifier.weight(1f), quiet = true) { onStart(n) } } }
        } else {
            Text(tr("Week {0} of {1} · ", status.week, status.weeks) + when (status.phase) { BlockPhase.BUILD -> tr("building"); BlockPhase.LIGHTER -> tr("lighter week"); BlockPhase.TEST -> tr("test week") }, style = MaterialTheme.typography.titleSmall)
            SetPieces(status.week - 1, status.weeks)
            Small(tr("Your coach adjusts each session to the week you're in."))
            BigButton(tr("End program"), quiet = true) { ending = true }
        }
    }
    if (ending) AlertDialog(onDismissRequest = { ending = false }, title = { Text(tr("End this program?")) }, text = { Text(tr("Your workouts and weights stay. The coach goes back to picking each day for you.")) },
        confirmButton = { Button(onClick = { ending = false; onEnd() }) { Text(tr("End program")) } }, dismissButton = { TextButton(onClick = { ending = false }) { Text(tr("Cancel")) } })
}

// ---------------------------------------------------------------- How to do it, your own exercise

/** The exercise's video. Nothing for your own exercises. */
@Composable
fun PoseCard(name: String) {
    if (hasExerciseVideo(name)) ExerciseVideo(name, Modifier.fillMaxWidth())
}

/** Set up, key points and what to avoid, in three cards. */
@Composable
fun HowToCards(name: String, video: Boolean = true) {
    val h = ExerciseHowTo.forName(name)
    if (video) PoseCard(name)
    if (h == null) RedCard { Text(tr("This is your own exercise, so there are no instructions. Move with control and stop if anything hurts."), style = MaterialTheme.typography.bodyMedium) }
    else {
        RedCard { Label(tr("Set up"), Brand.Link); Text(h.setup, style = MaterialTheme.typography.bodyLarge) }
        RedCard { Label(tr("Key points"), Brand.Link); h.cues.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) } }
        RedCard { Label(tr("Avoid"), Brand.Warn); Text(h.mistake, style = MaterialTheme.typography.bodyLarge) }
    }
    Small(tr("General guidance only, not a substitute for in-person coaching. Stop if you feel pain."))
}

@Composable
fun HowToDialog(name: String, onDismiss: () -> Unit) = FullPage(tr("How to do it"), onDismiss, bottom = { BigButton(tr("Got it"), onClick = onDismiss) }) { Text(name, style = MaterialTheme.typography.titleLarge); HowToCards(name) }

@Composable
fun CustomExerciseDialog(onSave: (name: String, muscle: Muscle, equip: EquipType, compound: Boolean, onError: (String?) -> Unit) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf(Muscle.CHEST) }
    var equip by remember { mutableStateOf(EquipType.DUMBBELL) }
    var compound by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val add = { onSave(name.trim(), muscle, equip, compound) { error = it } }
    FullPage(tr("Create an exercise"), onDismiss, actions = { Button(onClick = add, enabled = name.isNotBlank()) { Text(tr("Add")) } }) {
        Label(tr("Name"))
        OutlinedTextField(name, { name = it.filter { c -> !c.isISOControl() }.take(40); error = null }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(tr("e.g. Sled drag")) })
        error?.let { Small(it, color = Brand.Down) }
        Label(tr("Main muscle"))
        BodyThumb(MuscleWeek.bodyGroups(muscle).filter { it in BodyMaps.groups }.associateWith { 1.0 }, false, Modifier.width(220.dp).align(Alignment.CenterHorizontally))
        Chips(Muscle.entries.map { it to it.label }, { it == muscle }) { muscle = it }
        Label(tr("Equipment"))
        Chips(EquipType.entries.map { it to it.label }, { it == equip }) { equip = it }
        Rows({ SwitchRow(null, tr("Uses several joints"), tr("Like a press, row or squat (not a curl or raise)"), compound) { compound = it } })
    }
}

// ---------------------------------------------------------------- Plates

private fun plateNo(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else v.toString()

/** The loaded bar, then each plate for one side. */
@Composable
fun PlateLoadView(load: PlateLoad) = Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
    BarbellPicture("l%02d".format(java.util.Locale.ROOT, load.perSide.size.coerceIn(0, 4) * 9), Modifier.fillMaxWidth().height(180.dp))
    if (load.perSide.isEmpty()) Text(tr("No plates: just the bar."), style = MaterialTheme.typography.titleSmall)
    else {
        Small(tr("On each side"))
        val top = if (Units.lbs) 45.0 else 25.0
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            load.perSide.forEach { p -> Box(contentAlignment = Alignment.Center, modifier = Modifier.semantics(mergeDescendants = true) {}) { val s = (46 + 26 * (p / top)).dp; HexMedal("", if (p >= top * 0.5) 3 else 0, true, s); Text(plateNo(p), style = numberStyle(19), color = Color.White) } }
        }
    }
    if (!load.exact) Small(tr("Can't make exactly {0} {1} with your plates; {2} {3} short. Use the closest you can.", plateNo(load.total), Units.label, trimNum(load.remainder), Units.label), color = Brand.Warn, center = true)
}

@Composable
fun PlatesDialog(weightKg: Double, onDismiss: () -> Unit) {
    val load = Plates.load(weightKg)
    AlertDialog(onDismissRequest = onDismiss, title = { Text(tr("Load {0} {1}", trimNum(load.total), Units.label)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { PlateLoadView(load); Small(tr("Bar {0} {1}", plateNo(load.bar), Units.label) + ". " + tr("Uses your bar and plates from the plate calculator.")) } },
        confirmButton = { Button(onClick = onDismiss) { Text(tr("Done")) } })
}

@Composable
fun PlateCalculatorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lbs = Units.lbs
    var setup by remember { mutableStateOf(PlatePrefs.load(context)) }
    var total by remember { mutableStateOf(if (lbs) 135.0 else 60.0) }
    var typing by remember { mutableStateOf(false) }
    fun update(s: PlateSetup) { setup = s; PlatePrefs.save(context, s) }
    val step = if (lbs) 5.0 else 2.5
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(tr("Plate calculator")) }, navigationIcon = { BackKey(onBack) }, windowInsets = WindowInsets(0, 0, 0, 0))
        PageBody(Modifier.weight(1f)) {
            RedCard(hot = true) {
                Label(tr("Total weight ({0})", Units.label))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RoundKey("−", tr("Less weight")) { total = (total - step).coerceAtLeast(0.0) }
                    Text(trimNum(total), Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = tr("Type a value")) { typing = true }, style = numberStyle(68), textAlign = TextAlign.Center)
                    RoundKey("+", tr("More weight")) { total = (total + step).coerceAtMost(2000.0) }
                }
                PlateLoadView(Plates.load(Units.fromDisplay(total), lbs, setup.bar(lbs), setup.plates(lbs)))
            }
            Label(tr("YOUR BAR"))
            Chips((if (lbs) Plates.BARS_LB else Plates.BARS_KG).map { it to "${plateNo(it)} ${Units.label}" }, { it == setup.bar(lbs) }) { update(if (lbs) setup.copy(barLb = it) else setup.copy(barKg = it)) }
            Label(tr("YOUR PLATES"))
            val have = if (lbs) setup.plateLb else setup.plateKg
            Chips((if (lbs) Plates.LB else Plates.KG).map { it to plateNo(it) }, { it in have }) { p -> val s = if (p in have) have - p else have + p; update(if (lbs) setup.copy(plateLb = s) else setup.copy(plateKg = s)) }
            Small(tr("Your bar and plates are also used for warm-ups and the plate helper during workouts."))
        }
    }
    if (typing) NumberDialog(tr("Total weight ({0})", Units.label), trimNum(total), true, onDone = { t -> t.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..2000.0 }?.let { total = it }; typing = false }, onDismiss = { typing = false })
}
