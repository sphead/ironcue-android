package com.repwise.app.ui

import androidx.compose.foundation.layout.offset
import android.content.Context
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.data.SetEntity
import com.repwise.app.engine.ProgressionEngine
import com.repwise.app.engine.Units
import com.repwise.app.engine.Warmups
import com.repwise.app.engine.tr
import com.repwise.app.model.EquipType
import com.repwise.app.ui.theme.Focus
import kotlin.math.max

/** How the live workout is shown: the checklist (default) or one big card at a time. */
object WorkoutViewPrefs {
    /** Short how-to hints show only for the first few workouts. */
    fun showTips(ctx: Context): Boolean = ctx.getSharedPreferences("display", Context.MODE_PRIVATE).getInt("workouts_seen", 0) < 3
    fun workoutDone(ctx: Context) {
        val p = ctx.getSharedPreferences("display", Context.MODE_PRIVATE)
        p.edit().putInt("workouts_seen", p.getInt("workouts_seen", 0) + 1).apply()
    }
    fun focus(ctx: Context): Boolean = ctx.getSharedPreferences("display", Context.MODE_PRIVATE).getBoolean("workout_focus", false)
    fun setFocus(ctx: Context, on: Boolean) = ctx.getSharedPreferences("display", Context.MODE_PRIVATE).edit().putBoolean("workout_focus", on).apply()
}

/** A short message with an Undo button at the bottom of the workout screen. */
/** [logged]: a set was just logged (green check, goes away a bit sooner). */
data class UndoBar(val message: String, val undo: () -> Unit, val key: Long = System.nanoTime(), val showUndo: Boolean = true, val logged: Boolean = false)

/** "20 × 12", "12 reps", "45 s" or "BW × 10" for a logged set. */
fun setText(set: SetEntity, ex: ExerciseEntity?): String {
    val info = ex?.toInfo()
    return when {
        info?.timed == true -> tr("{0} s", set.reps)
        info?.repsOnly == true || (set.weightKg <= 0 && ex?.equipType != EquipType.BODYWEIGHT) -> tr("{0} reps", set.reps)
        set.weightKg <= 0 -> "BW × ${set.reps}"
        else -> "${Units.num(set.weightKg)} × ${set.reps}"
    }
}

private fun effortLabel(rir: Int?): String = when (rir) {
    null -> ""
    0 -> tr("0 left")
    else -> if (rir >= 3) tr("3+ left") else tr("{0} left", rir)
}

/** Holds and carries: logged in seconds (in the reps field), no weight. */
private fun isTimed(ex: ExerciseEntity?): Boolean = ex?.toInfo()?.timed == true

/** Reps only, no weight (Dead Bug, crunches, band work). */
private fun isRepsOnly(ex: ExerciseEntity?): Boolean = ex?.toInfo()?.repsOnly == true

private fun weightText(set: SetEntity, ex: ExerciseEntity?): String {
    if (isTimed(ex) || isRepsOnly(ex)) return ""
    val w = if (set.completed || set.weightKg > 0) set.weightKg else set.targetWeightKg ?: 0.0
    return if (ex?.equipType == EquipType.BODYWEIGHT && w == 0.0) "BW" else Units.num(w)
}

private fun repsOf(set: SetEntity) = if (set.completed || set.reps > 0) set.reps else set.targetReps ?: 8

/** The set as it would be logged if you tick it now (coach's numbers unless you changed them). */
private fun asLogged(set: SetEntity, timed: Boolean, repsOnly: Boolean = false) = set.copy(
    weightKg = if (timed || repsOnly) 0.0 else if (set.weightKg > 0) set.weightKg else set.targetWeightKg ?: 0.0,
    reps = repsOf(set),
    rir = if (timed) null else set.rir ?: set.targetRir,
    completed = true,
)

/**
 * The checklist: every exercise and set on one page. Tick a set when you've done it; nothing moves
 * on by itself. Tap a set's numbers to change them, swipe left to delete, long-press for more.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChecklistBody(
    vm: com.repwise.app.MainViewModel,
    sets: List<SetEntity>,
    blocks: List<List<SetEntity>>,
    byId: Map<Long, ExerciseEntity>,
    notes: Map<Long, String>,
    onSwap: (SetEntity) -> Unit,
    onHowTo: (String) -> Unit,
    onPlates: (Double) -> Unit,
    onBar: (UndoBar) -> Unit,
    /** Beginners and first-timers: how-to pictures on the current exercise's card. */
    showsHowTo: (Long) -> Boolean = { false },
    onHideHowTo: () -> Unit = {},
    /** The exercise you're on, kept by the workout screen so both views agree. */
    chosenOrder: Int? = null,
    onChoose: (Int?) -> Unit = {},
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var warmupsFor by remember { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<SetEntity?>(null) }
    var menuFor by remember { mutableStateOf<SetEntity?>(null) }
    var moving by remember { mutableStateOf<SetEntity?>(null) }
    var movingToNew by remember { mutableStateOf<SetEntity?>(null) }
    var justLogged by remember { mutableStateOf<Long?>(null) }
    // The exercise you're on: the one you picked ("Do this next") while it has sets left, otherwise the
    // first one with sets left. Only it (and its back-to-back partner) is open; a finished one opens with "Edit".
    var editOrder by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }
    var whyFor by remember { mutableStateOf<Int?>(null) }
    val pick = com.repwise.app.engine.CurrentExercise.pick(blocks.filter { b -> b.any { !it.completed } }.map { it.first().exerciseOrder }, chosenOrder)
    val currentBlock = blocks.firstOrNull { it.first().exerciseOrder == pick }
    val currentOrder = currentBlock?.first()?.exerciseOrder
    val currentGroup = currentBlock?.first()?.supersetGroup

    blocks.forEach { block ->
        val first = block.first()
        val ex = byId[first.exerciseId]
        val name = ex?.name ?: tr("Exercise")
        val isCurrent = first.exerciseOrder == currentOrder || (currentGroup != null && first.supersetGroup == currentGroup)
        val isEditing = first.exerciseOrder == editOrder
        val allDone = block.all { it.completed }
        if (!isCurrent && !isEditing) {
            // One line: finished ("Edit") or still to do ("Do this next").
            Surface(shape = RoundedCornerShape(20.dp), color = Focus.Card.copy(alpha = if (allDone) 0.6f else 1f)) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp).heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                    // The exercise's picture, with a green tick once it's done.
                    Box(Modifier.padding(end = 12.dp)) {
                        Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White)) { ExerciseThumb(name, 44.dp) }
                        if (allDone) Box(
                            Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).size(18.dp).clip(CircleShape).background(Focus.Done),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Check, contentDescription = tr("Done"), tint = if (Focus.isDark) Focus.Bg else Color.White, modifier = Modifier.size(12.dp)) }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(name, color = if (allDone) Focus.Muted else Focus.Text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (allDone) block.joinToString("  ") { if (it.weightKg > 0) "${Units.num(it.weightKg)}×${it.reps}" else "${it.reps}" }
                            else tr("{0} of {1} sets", block.count { it.completed }, block.size),
                            color = Focus.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                        )
                    }
                    if (allDone) {
                        TextButton(onClick = { editOrder = first.exerciseOrder }) { Text(tr("Edit"), color = Focus.Muted) }
                    } else {
                        TextButton(
                            onClick = { onChoose(first.exerciseOrder); editOrder = null },
                            modifier = Modifier.semantics { contentDescription = tr("Do {0} next", name) },
                        ) { Text(tr("Next"), color = Focus.Accent) }
                    }
                }
            }
            return@forEach
        }
        val partner = first.supersetGroup?.let { g -> sets.firstOrNull { it.supersetGroup == g && it.exerciseId != first.exerciseId }?.let { byId[it.exerciseId]?.name } }
        val target = first.targetWeightKg ?: first.weightKg.takeIf { it > 0 }
        val warmups = if (ex != null && block.none { it.completed }) Warmups.forExercise(ex.toInfo(), target) else emptyList()
        var menuOpen by remember(first.exerciseOrder) { mutableStateOf(false) }
        // "Too heavy today": only for weighted exercises with sets still to do.
        val canLighten = ex != null && !isTimed(ex) && block.any { !it.completed && ((it.targetWeightKg ?: 0.0) > 0 || it.weightKg > 0) }

        Surface(
            shape = RoundedCornerShape(20.dp), color = Focus.Card,
            border = BorderStroke(1.dp, if (isCurrent) Focus.Fill else Focus.Border),
        ) {
            Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 8.dp)) {
                // Header: name, done count, menu
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Tap the picture for the full how-to.
                    Surface(
                        onClick = { onHowTo(name) }, shape = RoundedCornerShape(12.dp), color = Color.White,
                        modifier = Modifier.padding(end = 12.dp).semantics { contentDescription = tr("How to do {0}", name) },
                    ) { ExerciseThumb(name, 52.dp) }
                    Column(Modifier.weight(1f)) {
                        Text(if (isCurrent) tr("NOW") else tr("EDITING"), color = if (isCurrent) Focus.Accent else Focus.Muted, style = MaterialTheme.typography.labelSmall)
                        Text(name, color = Focus.Text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val done = block.count { it.completed }
                        Text(
                            listOfNotNull(
                                tr("{0} of {1} sets", done, block.size),
                                partner?.let { tr("Superset with {0}", it) },
                                ex?.takeIf { it.equipType == EquipType.DUMBBELL }?.let { tr("{0} per hand", Units.label) },
                            ).joinToString(" · "),
                            color = if (done == block.size) Focus.Done else Focus.Muted, style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = tr("More for {0}", name), tint = Focus.Muted) }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text(tr("How to do it")) }, onClick = { menuOpen = false; onHowTo(name) })
                            DropdownMenuItem(text = { Text(tr("Swap exercise")) }, onClick = { menuOpen = false; onSwap(block.firstOrNull { !it.completed } ?: first) })
                            if (canLighten) DropdownMenuItem(text = { Text(tr("Too heavy today")) }, onClick = {
                                menuOpen = false
                                scope.launch {
                                    val r = vm.tooHeavyToday(first.exerciseOrder)
                                    if (r == null) onBar(UndoBar(tr("Already at the lightest step for {0}.", name), {}, showUndo = false))
                                    else onBar(UndoBar(tr("{0}: {1} for the rest of today. I'll remember this.", name, Units.w(r.weightKg)), { vm.undoTooHeavy(r) }))
                                }
                            })
                            if (ex?.equipType == EquipType.BARBELL && (target ?: 0.0) > 0) {
                                DropdownMenuItem(text = { Text(tr("Plates")) }, onClick = { menuOpen = false; onPlates(target!!) })
                            }
                            DropdownMenuItem(text = { Text(tr("Remove exercise")) }, onClick = { menuOpen = false; vm.removeExercise(first.exerciseOrder) })
                        }
                    }
                }
                if (isCurrent && block.none { it.completed } && showsHowTo(first.exerciseId)) {
                    Box(Modifier.padding(top = 8.dp, end = 8.dp)) { HowToStrip(name, onFull = { onHowTo(name) }, onHide = onHideHowTo) }
                }
                // One quiet row: warm-ups (tap to show) and "Why this weight?".
                val note = notes[first.exerciseId]
                if (warmups.isNotEmpty() || note != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    if (warmups.isNotEmpty()) {
                        val open = warmupsFor == first.exerciseOrder
                        TextButton(
                            onClick = { warmupsFor = if (open) null else first.exerciseOrder },
                            contentPadding = PaddingValues(horizontal = 0.dp),
                            modifier = Modifier.semantics { contentDescription = tr("Warm-up") + ", " + tr("{0} sets", warmups.size) + ". " + if (open) tr("Hides the warm-up sets") else tr("Shows the warm-up sets") },
                        ) {
                            Text(tr("Warm-up") + " · " + tr("{0} sets", warmups.size) + if (open) " ▴" else " ▾", color = Focus.Muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (warmups.isNotEmpty() && note != null) Spacer(Modifier.width(16.dp))
                    if (note != null) TextButton(onClick = { whyFor = if (whyFor == first.exerciseOrder) null else first.exerciseOrder }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Text(if (whyFor == first.exerciseOrder) tr("Hide why") else tr("Why this weight?"), color = Focus.Accent, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (warmups.isNotEmpty() && warmupsFor == first.exerciseOrder) {
                    Text(
                        tr("Warm-up: {0}", warmups.joinToString(", ") { "${Units.num(it.weightKg)}×${it.reps}" }),
                        color = Focus.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 8.dp, bottom = 4.dp),
                    )
                }
                if (note != null && whyFor == first.exerciseOrder) {
                    Text(plainLanguage(note), color = Focus.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 8.dp, bottom = 4.dp))
                }
                // Column labels
                Row(Modifier.padding(top = 4.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("SET"), Modifier.width(36.dp), color = Focus.Muted, style = MaterialTheme.typography.labelSmall)
                    val timedEx = isTimed(ex)
                    Text(if (timedEx || isRepsOnly(ex)) "" else Units.label.uppercase(), Modifier.weight(1f), color = Focus.Muted, style = MaterialTheme.typography.labelSmall)
                    Text(if (timedEx) tr("SECONDS") else tr("REPS"), Modifier.weight(1f), color = Focus.Muted, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.width(56.dp))
                }
                block.forEachIndexed { i, set ->
                    SetRow(
                        number = i + 1,
                        set = set,
                        ex = ex,
                        showEffort = justLogged == set.id && set.completed && !isTimed(ex),
                        onTick = {
                            if (set.completed) {
                                vm.toggleSet(set, false)
                                if (justLogged == set.id) justLogged = null
                            } else {
                                val done = asLogged(set, isTimed(ex), isRepsOnly(ex))
                                vm.logSet(done)
                                onChoose(set.exerciseOrder)
                                justLogged = set.id
                                onBar(UndoBar(tr("{0} · set {1} of {2} logged · {3}", name, i + 1, block.size, setText(done, ex)),
                                    { vm.toggleSet(set, false); justLogged = null }, logged = true))
                            }
                        },
                        onEdit = { editing = set },
                        onMenu = { menuFor = set },
                        onEffort = { vm.updateSet(set.copy(rir = it)) },
                        onDelete = {
                            val undo = vm.deleteSetWithUndo(set)
                            onBar(UndoBar(tr("Set deleted"), undo))
                        },
                    )
                }
                Row {
                    TextButton(onClick = { vm.addSet(first.exerciseOrder) }) { Text(tr("+ Add set"), color = Focus.Accent) }
                    if (isEditing && !isCurrent) {
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { editOrder = null }) { Text(tr("Done editing"), color = Focus.Muted) }
                    }
                }
            }
        }
    }

    // Long-press menu
    menuFor?.let { s ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            title = { Text(tr("Set {0} of {1}", blocks.firstOrNull { b -> b.any { it.id == s.id } }?.indexOfFirst { it.id == s.id }?.plus(1) ?: 1, byId[s.exerciseId]?.name ?: "")) },
            text = {
                Column {
                    TextButton(onClick = { menuFor = null; editing = s }, modifier = Modifier.fillMaxWidth()) { Text(tr("Edit weight and reps"), Modifier.fillMaxWidth()) }
                    TextButton(onClick = { menuFor = null; moving = s }, modifier = Modifier.fillMaxWidth()) { Text(tr("Move to another exercise"), Modifier.fillMaxWidth()) }
                    TextButton(onClick = {
                        menuFor = null
                        val undo = vm.deleteSetWithUndo(s)
                        onBar(UndoBar(tr("Set deleted"), undo))
                    }, modifier = Modifier.fillMaxWidth()) { Text(tr("Delete set"), Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { TextButton(onClick = { menuFor = null }) { Text(tr("Close")) } },
        )
    }
    moving?.let { s ->
        MoveSetDialog(
            current = s,
            blocks = blocks,
            names = byId.mapValues { it.value.name },
            onPick = { order ->
                val to = blocks.firstOrNull { it.first().exerciseOrder == order }?.first()?.exerciseId
                vm.moveSet(s, order)
                // Undo puts the set back exactly as it was.
                onBar(UndoBar(tr("Set moved to {0}", to?.let { byId[it]?.name } ?: ""), { vm.updateSet(s) }))
                moving = null
            },
            onOther = { movingToNew = s; moving = null },
            onDismiss = { moving = null },
        )
    }
    movingToNew?.let { s ->
        ExercisePickerDialog(
            equipment = vm.equipment(),
            exercises = vm.exercises.value,
            onPick = {
                vm.moveSetToNewExercise(s, it.id)
                onBar(UndoBar(tr("Set moved to {0}", it.name), { vm.updateSet(s) }))
                movingToNew = null
            },
            onCreate = null,
            onDismiss = { movingToNew = null },
            title = tr("Move set to…"),
        )
    }
    editing?.let { s ->
        SetEditorDialog(
            set = s,
            ex = byId[s.exerciseId],
            onSave = { vm.updateSet(it); editing = null },
            onDismiss = { editing = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SetRow(
    number: Int,
    set: SetEntity,
    ex: ExerciseEntity?,
    showEffort: Boolean,
    onTick: () -> Unit,
    onEdit: () -> Unit,
    onMenu: () -> Unit,
    onEffort: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
    })
    SwipeToDismissBox(
        state = dismiss,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Color(0xFF7F1D1D)).padding(end = 16.dp), contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = Color.White)
            }
        },
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (set.completed) (if (Focus.isDark) Color(0xFF14261A) else Color(0xFFDCFCE7)) else Focus.Card)
                .combinedClickable(onClick = onEdit, onLongClick = onMenu, onClickLabel = tr("Edit"), onLongClickLabel = tr("More options")),
        ) {
            Row(Modifier.heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$number", Modifier.width(36.dp).padding(start = 4.dp), color = Focus.Muted, style = MaterialTheme.typography.titleSmall)
                Text(
                    weightText(set, ex), Modifier.weight(1f),
                    color = if (set.completed) Focus.Text else Focus.Text.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                )
                Text(
                    (if (isTimed(ex)) tr("{0} s", repsOf(set)) else "${repsOf(set)}") +
                        (if (set.completed && set.rir != null) "  ·  ${effortLabel(set.rir)}" else ""),
                    Modifier.weight(1f),
                    color = if (set.completed) Focus.Text else Focus.Text.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                )
                // Tick box: big target, clear state
                Surface(
                    onClick = onTick,
                    shape = RoundedCornerShape(12.dp),
                    color = if (set.completed) Focus.Done else Focus.Control,
                    border = if (set.completed) null else BorderStroke(1.dp, Focus.Border),
                    modifier = Modifier.padding(horizontal = 6.dp).size(44.dp).semantics {
                        contentDescription = tr("Set {0}", number)
                        stateDescription = if (set.completed) tr("Logged") else tr("Not logged")
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (set.completed) Icon(Icons.Filled.Check, contentDescription = null, tint = Focus.OnAccent)
                    }
                }
            }
            if (showEffort) {
                Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("How many more reps could you have done?"), color = Focus.Muted, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 1, 2, 3).forEach { r ->
                            val selected = (set.rir ?: -1) == r
                            Surface(
                                onClick = { onEffort(r) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Focus.Accent else Focus.Control,
                                modifier = Modifier.weight(1f).height(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(if (r == 3) "3+" else "$r", color = if (selected) Focus.OnAccent else Focus.Text, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(4.dp))
}

/** Edit one set: weight and reps with − / + (tap the number to type), plus effort for logged sets. */
@Composable
fun SetEditorDialog(set: SetEntity, ex: ExerciseEntity?, onSave: (SetEntity) -> Unit, onDismiss: () -> Unit) {
    val step = ex?.let { ProgressionEngine.stepOf(it.toInfo()) } ?: 2.5
    val bodyweight = ex?.equipType == EquipType.BODYWEIGHT
    val timed = remember(ex?.id) { isTimed(ex) }
    val repsOnly = remember(ex?.id) { isRepsOnly(ex) }
    var weight by remember(set.id) { mutableDoubleStateOf(if (timed || repsOnly) 0.0 else if (set.completed || set.weightKg > 0) set.weightKg else set.targetWeightKg ?: 0.0) }
    var reps by remember(set.id) { mutableIntStateOf(repsOf(set)) }
    var rir by remember(set.id) { mutableStateOf(set.rir ?: set.targetRir) }
    var typing by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Focus.Card,
        title = { Text(ex?.name ?: tr("Edit set"), color = Focus.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (timed) {
                    Stepper(
                        label = tr("SECONDS"),
                        value = "$reps",
                        onMinus = { reps = max(0, reps - 5) },
                        onPlus = { reps = minOf(3600, reps + 5) },
                        onTapValue = { typing = "reps" },
                        minusLabel = tr("5 seconds less"), plusLabel = tr("5 seconds more"),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (repsOnly) {
                    Stepper(
                        label = tr("REPS"),
                        value = "$reps",
                        onMinus = { reps = max(0, reps - 1) },
                        onPlus = { reps += 1 },
                        onTapValue = { typing = "reps" },
                        minusLabel = tr("Fewer reps"), plusLabel = tr("More reps"),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stepper(
                        label = if (bodyweight && weight == 0.0) tr("ADDED {0}", Units.label.uppercase()) else Units.label.uppercase(),
                        value = if (bodyweight && weight == 0.0) "BW" else Units.num(weight),
                        onMinus = { weight = max(0.0, weight - step) },
                        onPlus = { weight += step },
                        onTapValue = { typing = "kg" },
                        minusLabel = tr("Less weight"), plusLabel = tr("More weight"),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Stepper(
                        label = tr("REPS"),
                        value = "$reps",
                        onMinus = { reps = max(0, reps - 1) },
                        onPlus = { reps += 1 },
                        onTapValue = { typing = "reps" },
                        minusLabel = tr("Fewer reps"), plusLabel = tr("More reps"),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (set.completed && !timed) {
                    Text(tr("How many more reps could you have done?"), color = Focus.Muted, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0, 1, 2, 3).forEach { r ->
                            val selected = rir == r
                            Surface(onClick = { rir = r }, shape = CircleShape, color = if (selected) Focus.Accent else Focus.Control, modifier = Modifier.weight(1f).height(40.dp)) {
                                Box(contentAlignment = Alignment.Center) { Text(if (r == 3) "3+" else "$r", color = if (selected) Focus.OnAccent else Focus.Text) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(if (timed) set.copy(weightKg = 0.0, reps = reps.coerceIn(0, 3600), rir = null)
                else set.copy(weightKg = if (repsOnly) 0.0 else weight, reps = reps, rir = if (set.completed) rir else set.rir))
            }) { Text(tr("Save"), color = Focus.Accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel"), color = Focus.Muted) } },
    )
    typing?.let { field ->
        NumberDialog(
            title = if (field == "kg") tr("Weight ({0})", Units.label) else if (timed) tr("Seconds") else tr("Reps"),
            initial = if (field == "kg") Units.num(weight) else reps.toString(),
            decimal = field == "kg",
            onDone = { text ->
                if (field == "kg") weight = Units.fromDisplay(parseKg(text)) else reps = text.toIntOrNull() ?: reps
                typing = null
            },
            onDismiss = { typing = null },
        )
    }
}

/** "Which exercise does this set belong to?" Used during a workout and in History. */
@Composable
fun MoveSetDialog(
    current: SetEntity,
    blocks: List<List<SetEntity>>,
    names: Map<Long, String>,
    onPick: (Int) -> Unit,
    onOther: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Move to which exercise?")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                blocks.filter { it.first().exerciseOrder != current.exerciseOrder }.forEach { b ->
                    TextButton(onClick = { onPick(b.first().exerciseOrder) }, modifier = Modifier.fillMaxWidth()) {
                        Text(names[b.first().exerciseId] ?: tr("Exercise"), Modifier.fillMaxWidth())
                    }
                }
                TextButton(onClick = onOther, modifier = Modifier.fillMaxWidth()) { Text(tr("Another exercise…"), Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

/** "Too heavy today": lowers the rest of today's sets for this exercise; the coach learns from it. Undo puts them back. */
@Composable
internal fun TooHeavyButton(vm: com.repwise.app.MainViewModel, exerciseOrder: Int, name: String, onBar: (UndoBar) -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    TextButton(
        onClick = {
            scope.launch {
                val r = vm.tooHeavyToday(exerciseOrder)
                if (r == null) onBar(UndoBar(tr("Already at the lightest step for {0}.", name), {}, showUndo = false))
                else onBar(UndoBar(tr("{0}: {1} for the rest of today. I'll remember this.", name, Units.w(r.weightKg)), { vm.undoTooHeavy(r) }))
            }
        },
        contentPadding = PaddingValues(horizontal = 0.dp),
    ) {
        Text(tr("Too heavy today"), color = Focus.Accent, style = MaterialTheme.typography.labelMedium)
    }
}
