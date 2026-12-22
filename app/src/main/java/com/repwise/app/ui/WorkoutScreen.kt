package com.repwise.app.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.Group
import androidx.compose.foundation.layout.offset
import com.repwise.app.engine.tr

import com.repwise.app.engine.Units
import com.repwise.app.engine.ProgressionEngine
import com.repwise.app.engine.Warmups
import com.repwise.app.engine.ExerciseHowTo
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import com.repwise.app.model.allowsGear
import com.repwise.app.engine.ExerciseSearch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Warning
import com.repwise.app.legal.LegalText
import com.repwise.app.model.Pattern
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.data.SetEntity
import com.repwise.app.data.WorkoutEntity
import com.repwise.app.model.EquipType
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Focus
import com.repwise.app.ui.theme.numberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

@Composable
fun WorkoutScreen(vm: MainViewModel, onFinished: () -> Unit, onGoToCoach: () -> Unit, onOpenAccount: () -> Unit = {}, onMinimize: (() -> Unit)? = null) {
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val w = active
    if (w == null) {
        Column(Modifier.fillMaxSize().background(Brand.Page)) {
            Row(Modifier.fillMaxWidth().padding(end = 4.dp, top = 4.dp), horizontalArrangement = Arrangement.End) { AccountButton(onOpenAccount) }
            Box(Modifier.padding(start = 16.dp, end = 16.dp)) { JoinLiveCard(vm, onJoined = {}) }
            Box(Modifier.weight(1f)) { NoActiveWorkout(onGoToCoach = onGoToCoach, onStartEmpty = { vm.startEmptyWorkout() }) }
        }
    } else {
        FocusWorkout(vm, w, onFinished, onOpenAccount, onMinimize)
    }
}

@Composable
private fun NoActiveWorkout(onGoToCoach: () -> Unit, onStartEmpty: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Brand.Page)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(tr("No workout yet today"), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            tr("Start the plan your coach made, or log your own session."),
            style = MaterialTheme.typography.bodyMedium,
            color = Brand.Muted,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGoToCoach, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(tr("See today's plan"), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onStartEmpty,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Brand.Line),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(tr("Log my own workout"), style = MaterialTheme.typography.titleMedium, color = Brand.Ink) }
    }
}

// ================================================================== focus mode

@Composable
private fun FocusWorkout(vm: MainViewModel, workout: WorkoutEntity, onFinished: () -> Unit, onOpenAccount: () -> Unit, onMinimize: (() -> Unit)? = null) {
    // Status bar icons readable on the workout background (it can be dark while the rest of the app is light).
    val view = androidx.compose.ui.platform.LocalView.current
    val workoutDark = Focus.isDark
    if (!view.isInEditMode) {
        DisposableEffect(workoutDark) {
            val window = (view.context as? android.app.Activity)?.window
            val ctl = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
            val before = ctl?.isAppearanceLightStatusBars
            AccountInitial.workoutOwnsBars = true
            ctl?.isAppearanceLightStatusBars = !workoutDark
            onDispose {
                AccountInitial.workoutOwnsBars = false
                if (before != null) ctl.isAppearanceLightStatusBars = before
            }
        }
    }
    val sets by vm.activeSets.collectAsStateWithLifecycle()
    val notes by vm.activeNotes.collectAsStateWithLifecycle()
    val adjustNote by vm.adjustNote.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val howToCounts by vm.howToExerciseCounts.collectAsStateWithLifecycle()
    val profileLoad by vm.profile.collectAsStateWithLifecycle()
    val experience = (profileLoad as? com.repwise.app.ProfileLoad.Ready)?.profile?.experience
    fun showsHowTo(exerciseId: Long) = com.repwise.app.ui.theme.WorkoutPrefs.howToCards &&
        com.repwise.app.engine.HowToCard.show(experience, howToCounts[exerciseId] ?: 0)
    val restEndsAt by vm.restEndsAt.collectAsStateWithLifecycle()
    val restTotal by vm.restTotalMs.collectAsStateWithLifecycle()
    val useLbs by vm.useLbs.collectAsStateWithLifecycle()

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    var focusId by remember { mutableStateOf<Long?>(null) }
    // The exercise you're on, shared by both views: changing the view never moves you to another exercise.
    var onOrder by androidx.compose.runtime.saveable.rememberSaveable(workout.id) { mutableStateOf<Int?>(null) }
    // One-set view: the big rest ring after a set, until you skip it, edit, or the rest ends.
    var restView by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var swapRef by remember { mutableStateOf<SetEntity?>(null) }
    var showSafety by remember { mutableStateOf(false) }
    var howTo by remember { mutableStateOf<String?>(null) }
    var platesFor by remember { mutableStateOf<Double?>(null) }
    var showCustom by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var focusMode by remember { mutableStateOf(WorkoutViewPrefs.focus(context)) }
    val tips = remember { WorkoutViewPrefs.showTips(context) }
    var menuOpen by remember { mutableStateOf(false) }
    var inviting by remember { mutableStateOf(false) }
    val signedIn = vm.account.collectAsStateWithLifecycle().value != null
    if (inviting) TrainTogetherScreen(vm, onDismiss = { inviting = false }, onStarted = {})
    var bar by remember { mutableStateOf<UndoBar?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(bar?.key) { if (bar != null) { delay(if (bar?.logged == true) 3000 else 5000); bar = null } }
    // "Set 2 of 3 logged · 20 × 12", shown on the rest bar until the next set.
    var lastLogged by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    /** Focus mode: the exercise just finished, waiting for the user to tap "Next". */
    var finishedOrder by remember { mutableStateOf<Int?>(null) }

    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val blocks = remember(sets) { sets.groupBy { it.exerciseOrder }.toSortedMap().values.toList() }
    val focused = sets.firstOrNull { it.id == focusId }
        ?: finishedOrder?.let { o -> sets.lastOrNull { it.exerciseOrder == o } }
        ?: com.repwise.app.engine.CurrentExercise.pick(sets.filter { !it.completed }.map { it.exerciseOrder }, onOrder)
            ?.let { o -> sets.firstOrNull { it.exerciseOrder == o && !it.completed } }
    LaunchedEffect(focusMode, focused?.exerciseOrder) { if (focusMode && focused != null) onOrder = focused.exerciseOrder }
    val waitingForNext = finishedOrder != null && sets.filter { it.exerciseOrder == finishedOrder }.let { b -> b.isNotEmpty() && b.all { it.completed } } && focusId == null
    val restLeft = restEndsAt?.let { it - now }?.takeIf { it > 0 }

    Column(
        Modifier
            .fillMaxSize()
            .background(Focus.Bg),
    ) {
        // ---- header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = if (onMinimize != null) 4.dp else 20.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Minimize: the workout keeps going; a bar above the tabs brings you back.
            if (onMinimize != null) IconButton(onClick = onMinimize) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr("Minimize"), tint = Focus.Text)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val clock by vm.clockStarted.collectAsStateWithLifecycle()
                if (clock) Text(fmtDuration(now - workout.startedAt), color = Focus.Text, style = numberStyle(30))
                else TextButton(onClick = { vm.startClockNow() }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Start"), color = Focus.Accent, fontWeight = FontWeight.Bold) }
            }
            Surface(
                onClick = { focusMode = !focusMode; WorkoutViewPrefs.setFocus(context, focusMode); focusId = null; finishedOrder = null },
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier.padding(end = 0.dp).size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (focusMode) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.ViewAgenda,
                        contentDescription = if (focusMode) tr("Show as checklist") else tr("Show one set at a time"),
                        tint = Focus.Text,
                    )
                }
            }
            // Requests to join (while friends can see you train).
            val fsBell by vm.friendsState.collectAsStateWithLifecycle()
            if (fsBell.mine != null) {
                val waiting = fsBell.pendingRequests.size
                Surface(
                    onClick = { vm.showRequests(true) },
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    modifier = Modifier.padding(end = 0.dp).size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        androidx.compose.material3.BadgedBox(badge = { if (waiting > 0) androidx.compose.material3.Badge { Text("$waiting") } }) {
                            Icon(Icons.Filled.Notifications, contentDescription = if (waiting > 0) tr("Requests, {0} waiting", waiting) else tr("Requests"), tint = Focus.Text)
                        }
                    }
                }
            }
            // Less used actions in one menu (so Discard can't be hit by accident).
            Box {
                Surface(
                    onClick = { menuOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    modifier = Modifier.padding(end = 0.dp).size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.MoreVert, contentDescription = tr("More"), tint = Focus.Text) }
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (signedIn) DropdownMenuItem(
                        text = { Text(tr("Invite to train together")) },
                        leadingIcon = { Icon(Icons.Filled.Group, contentDescription = null) },
                        onClick = { menuOpen = false; inviting = true },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("When to stop: safety info")) },
                        leadingIcon = { Icon(Icons.Filled.HealthAndSafety, contentDescription = null) },
                        onClick = { menuOpen = false; showSafety = true },
                    )
                    DropdownMenuItem(
                        text = { Text(if (useLbs) tr("Show weights in kg") else tr("Show weights in lb")) },
                        onClick = { menuOpen = false; vm.toggleUnits() },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Account and settings")) },
                        leadingIcon = { Icon(Icons.Filled.AccountCircle, contentDescription = null) },
                        onClick = { menuOpen = false; onOpenAccount() },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Discard workout"), color = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; confirmDiscard = true },
                    )
                }
            }
        }
        // How far you are: a line, what's done, and Finish always in reach.
        val doneBlocks = blocks.count { b -> b.all { it.completed } }
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            val part by androidx.compose.animation.core.animateFloatAsState(if (sets.isEmpty()) 0f else sets.count { it.completed }.toFloat() / sets.size, label = "done")
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Focus.Track)) {
                Box(Modifier.fillMaxWidth(part).height(8.dp).clip(CircleShape).background(Focus.Fill))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val clock by vm.clockStarted.collectAsStateWithLifecycle()
                Text(if (clock) tr("{0} of {1} exercises done", doneBlocks, blocks.size) + " · " + tr("{0} of {1} sets", sets.count { it.completed }, sets.size)
                    else "${workout.title} · " + tr("Planning · not started"),
                    color = Focus.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { confirmFinish = true }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Finish"), color = Focus.Accent, fontWeight = FontWeight.Bold) }
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FriendRequestBanner(vm, dark = true)
            LivePromptBanner(vm)
            LiveStrip(vm)
            if (!focusMode) {
                if (sets.isEmpty()) {
                    Text(tr("Add an exercise to start. I'll fill in the weights from your history."), color = Focus.Muted, style = MaterialTheme.typography.bodyMedium)
                }
                ChecklistBody(
                    vm = vm, sets = sets, blocks = blocks, byId = byId, notes = notes,
                    onSwap = { swapRef = it }, onHowTo = { howTo = it }, onPlates = { platesFor = it }, onBar = { bar = it; if (it.logged) lastLogged = it.message },
                    showsHowTo = { showsHowTo(it) }, chosenOrder = onOrder, onChoose = { onOrder = it },
                    onHideHowTo = { com.repwise.app.ui.theme.WorkoutPrefs.setHowToCards(context, false) },
                )
            } else {
            if (waitingForNext && focused != null) {
                val doneName = byId[focused.exerciseId]?.name ?: tr("Exercise")
                val next = sets.firstOrNull { !it.completed }
                Surface(shape = RoundedCornerShape(22.dp), color = Focus.Card) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(tr("{0} done", doneName), style = MaterialTheme.typography.titleLarge, color = Focus.Done)
                        if (tips) Text(tr("All sets logged. Tap a set below to change it, or move on when you're ready."), color = Focus.Muted, style = MaterialTheme.typography.bodyMedium)
                        if (next == null && tips) {
                            Text(tr("Tap Finish to save. Your coach will plan the next session from this."), color = Focus.Text, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (next != null) {
                            Button(
                                onClick = { focusId = next.id; finishedOrder = null },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Focus.Fill, contentColor = Focus.OnFill),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            ) { Text(tr("Next: {0}", byId[next.exerciseId]?.name ?: tr("Next exercise")), style = MaterialTheme.typography.titleMedium) }
                        }
                        TextButton(onClick = { vm.addSet(focused.exerciseOrder); finishedOrder = null }) { Text(tr("+ Add another set"), color = Focus.Accent) }
                    }
                }
            } else if (focused != null) {
                val block = sets.filter { it.exerciseOrder == focused.exerciseOrder }
                val ex = byId[focused.exerciseId]
                val partner = focused.supersetGroup?.let { g ->
                    sets.firstOrNull { it.supersetGroup == g && it.exerciseId != focused.exerciseId }?.let { byId[it.exerciseId]?.name }
                }
                val next = nextSetAfter(sets, focused)
                adjustNote?.takeIf { it.first == focused.exerciseOrder }?.let { (_, msg) ->
                    Text("💡 $msg", color = Focus.Accent, style = MaterialTheme.typography.bodyMedium)
                }
                if (restView && restLeft != null && !focused.completed) RestView(
                    leftMs = restLeft, totalMs = restTotal, block = block, saved = lastLogged,
                    next = tr("Next: set {0} of {1}", block.indexOfFirst { it.id == focused.id } + 1, block.size),
                    nextSub = listOfNotNull(ex?.name, (focused.targetWeightKg ?: focused.weightKg).takeIf { it > 0 }?.let { Units.w(it) + " × " + (focused.targetReps ?: focused.reps) }).joinToString(" · "),
                    onChange = { vm.extendRest(it) }, onSkip = { vm.skipRest(); restView = false }, onEdit = { restView = false },
                ) else FocusCard(
                    onTooHeavy = {
                        scope.launch {
                            val r = vm.tooHeavyToday(focused.exerciseOrder)
                            val n = ex?.name ?: tr("Exercise")
                            bar = if (r == null) UndoBar(tr("Already at the lightest step for {0}.", n), {}, showUndo = false)
                            else UndoBar(tr("{0}: {1} for the rest of today. I'll remember this.", n, Units.w(r.weightKg)), { vm.undoTooHeavy(r) })
                        }
                    },
                    set = focused,
                    finding = !focused.completed && block.none { it.completed } && (focused.targetWeightKg ?: 0.0) > 0 &&
                        vm.isFindingWeight(focused.exerciseId, focused.workoutId),
                    exercise = ex,
                    setNumber = block.indexOfFirst { it.id == focused.id } + 1,
                    setCount = block.size,
                    blockDone = block.map { it.completed },
                    partner = partner,
                    note = notes[focused.exerciseId],
                    nextLabel = next?.let { n ->
                        val name = byId[n.exerciseId]?.name ?: tr("Next exercise")
                        val load = n.targetWeightKg?.takeIf { it > 0 }?.let { " · ${Units.w(it)}" } ?: ""
                        tr("Next: {0}{1} × {2}", name, load, n.targetReps ?: n.reps)
                    },
                    onSwap = { swapRef = focused },
                    supersetLabel = com.repwise.app.engine.RestRules.labels(
                        sets.groupBy { it.exerciseOrder }.map { (o, b) -> o to b.first().supersetGroup },
                    )[focused.exerciseOrder],
                    onSuperset = if (focused.supersetGroup == null && sets.any { it.exerciseOrder > focused.exerciseOrder }) {
                        { vm.supersetWithNext(focused.exerciseOrder) }
                    } else null,
                    onLeaveSuperset = if (focused.supersetGroup != null) { { vm.leaveSuperset(focused.exerciseOrder) } } else null,
                    onAddDrop = if (vm.dropAllowed(focused.exerciseId)) { { vm.addDrop(focused) } } else null,
                    lastSet = remember(focused.exerciseId) { vm.lastSetOf(focused.exerciseId) },
                    bestKg = remember(focused.exerciseId) { vm.exerciseStats(focused.exerciseId).heaviest?.weightKg },
                    showHowTo = showsHowTo(focused.exerciseId),
                    onHideHowTo = { com.repwise.app.ui.theme.WorkoutPrefs.setHowToCards(context, false) },
                    onLog = { logged ->
                        if (focused.completed) {
                            vm.updateSet(logged)
                        } else {
                            vm.logSet(logged)
                        }
                        // Stay on this exercise (or its superset partner). Never jump to a different
                        // exercise by itself: when it's finished, show "Next" and let the user tap it.
                        val n = nextSetAfter(sets, focused)
                        val sameExercise = n != null && (n.exerciseOrder == focused.exerciseOrder ||
                            (focused.supersetGroup != null && n.supersetGroup == focused.supersetGroup))
                        if (sameExercise) { focusId = n!!.id; finishedOrder = null } else { focusId = null; finishedOrder = focused.exerciseOrder }
                        if (!focused.completed) {
                            restView = sameExercise
                            val text = tr("Set {0} of {1} logged · {2}", block.indexOfFirst { it.id == focused.id } + 1, block.size, setText(logged, ex))
                            lastLogged = text
                            bar = UndoBar(text, { vm.toggleSet(focused, false); focusId = focused.id; finishedOrder = null; lastLogged = null }, logged = true)
                            // Bring the set card back into view: no scrolling to check where you are.
                            scope.launch { scroll.animateScrollTo(0) }
                        }
                    },
                    onUndo = { vm.toggleSet(focused, false) },
                    warmups = if (!focused.completed && block.firstOrNull()?.id == focused.id && block.none { it.completed } && ex != null) {
                        Warmups.forExercise(ex.toInfo(), focused.targetWeightKg ?: focused.weightKg.takeIf { it > 0 })
                    } else emptyList(),
                    onHowTo = { ex?.let { howTo = it.name } },
                    onPlates = { platesFor = it },
                )
            } else if (sets.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(20.dp), color = Focus.Card) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("All sets done"), style = numberStyle(34), color = Focus.Done)
                        if (tips) Text(tr("Tap Finish to save. Your coach will plan the next session from this."), color = Focus.Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                Text(tr("Add an exercise to start. I'll fill in the weights from your history."), color = Focus.Muted, style = MaterialTheme.typography.bodyMedium)
            }

            // ---- overview of the whole session
            if (blocks.isNotEmpty()) {
                Text(tr("YOUR WORKOUT"), color = Focus.Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
            }
            // Only the current exercise (and its back-to-back partner) is open; the rest are one-line rows.
            val currentOrder = focused?.exerciseOrder
            val currentGroup = focused?.supersetGroup
            blocks.forEach { block ->
                val first = block.first()
                val isCurrent = first.exerciseOrder == currentOrder || (currentGroup != null && first.supersetGroup == currentGroup)
                OverviewBlock(
                    name = byId[first.exerciseId]?.name ?: tr("Exercise"),
                    sets = block,
                    focusedId = focused?.id,
                    state = when {
                        isCurrent -> BlockState.CURRENT
                        block.all { it.completed } -> BlockState.DONE
                        else -> BlockState.UPCOMING
                    },
                    onPick = { focusId = it.id; finishedOrder = null; restView = false },
                    onAddSet = { vm.addSet(first.exerciseOrder) },
                    onRemoveSet = { vm.removeLastSet(first.exerciseOrder) },
                    onRemove = { vm.removeExercise(first.exerciseOrder) },
                )
            }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Focus.Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Focus.Text),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(tr("Add exercise"), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = { confirmFinish = true }, shape = RoundedCornerShape(16.dp),
                    colors = if (sets.isNotEmpty() && sets.all { it.completed }) ButtonDefaults.buttonColors(containerColor = Focus.Fill, contentColor = Focus.OnFill)
                    else ButtonDefaults.buttonColors(containerColor = Focus.Control, contentColor = Focus.Text),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(tr("Finish"), style = MaterialTheme.typography.labelLarge) }
            }
            Spacer(Modifier.height(12.dp))
        }
        // One rest timer for both views: a bar at the bottom.
        val nextUp = sets.firstOrNull { !it.completed }?.let { n ->
            val nx = byId[n.exerciseId]
            val reps = n.targetReps ?: n.reps
            tr("Next: {0} {1}", nx?.name ?: tr("Next exercise"), if (nx?.toInfo()?.timed == true) tr("{0} s", reps) else "× $reps")
        }
        val bigRest = focusMode && restView && focused != null && !focused.completed && !waitingForNext
        if (restLeft != null && !bigRest) RestBar(restLeft, restTotal, logged = lastLogged, next = nextUp, onAdd = { vm.extendRest(30) }, onSkip = { vm.skipRest() })
        bar?.let { b ->
            Surface(color = Focus.Control, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (b.logged) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Focus.Done, modifier = Modifier.padding(end = 8.dp))
                    Text(b.message, Modifier.weight(1f), color = Focus.Text, style = MaterialTheme.typography.bodyMedium)
                    if (b.showUndo) TextButton(onClick = { b.undo(); bar = null }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(tr("Undo"), color = Focus.Accent, style = MaterialTheme.typography.labelLarge)
                    } else TextButton(onClick = { bar = null }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(tr("OK"), color = Focus.Accent, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    // ---- dialogs
    if (showSafety) SafetyDialog { showSafety = false }
    swapRef?.let { ref ->
        val refWeight = ref.targetWeightKg ?: ref.weightKg.takeIf { it > 0 }
        SwapDialog(
            title = tr("Swap {0}", byId[ref.exerciseId]?.name ?: tr("exercise")),
            options = remember(ref.id) { vm.swapOptionsForWorkout(ref.exerciseId, refWeight) },
            onPick = {
                vm.swapInWorkout(ref.exerciseOrder, it.exercise.id)
                focusId = null
                swapRef = null
            },
            onDismiss = { swapRef = null },
        )
    }
    if (showPicker) {
        ExercisePickerDialog(
            equipment = vm.equipment(),
            exercises = exercises,
            vm = vm,
            onPick = {
                vm.addExercise(it.id)
                showPicker = false
            },
            onPickMany = { list ->
                vm.addExercises(list.map { it.id })
                showPicker = false
            },
            onCreate = {
                showPicker = false
                showCustom = true
            },
            onDismiss = { showPicker = false },
        )
    }
    if (showCustom) {
        CustomExerciseDialog(
            onSave = { name, muscle, equip, compound, onError ->
                vm.addCustomExercise(name, muscle, equip, compound) { err ->
                    if (err == null) showCustom = false else onError(err)
                }
            },
            onDismiss = { showCustom = false },
        )
    }
    howTo?.let { n ->
        val ex = exercises.firstOrNull { it.name == n || it.displayName == n }
        if (ex != null) ExercisePage(vm, ex) { howTo = null } else HowToDialog(n) { howTo = null }
    }
    platesFor?.let { PlatesDialog(it) { platesFor = null } }
    var saveAsRoutine by remember { mutableStateOf(false) }
    if (saveAsRoutine) {
        var name by remember { mutableStateOf(workout.title) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { saveAsRoutine = false },
            title = { Text(tr("Save this as a routine for later?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Nothing is logged yet. Keep these exercises as a routine and start it when you're ready."))
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text(tr("Name")) }, singleLine = true)
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val e = vm.saveActiveAsRoutine(name)
                    if (e != null) err = e else { saveAsRoutine = false; vm.discardWorkout() }
                }) { Text(tr("Save routine")) }
            },
            dismissButton = { TextButton(onClick = { saveAsRoutine = false; vm.discardWorkout() }) { Text(tr("Don't save")) } },
        )
    }
    if (confirmFinish && sets.isNotEmpty() && sets.none { it.completed }) {
        // Nothing logged: offer to keep it as a routine instead of an empty workout.
        LaunchedEffect(Unit) { confirmFinish = false; saveAsRoutine = true }
    }
    if (confirmFinish) {
        val done = sets.count { it.completed }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(tr("Finish workout?")) },
            text = {
                Text(
                    if (done == 0) tr("No sets are logged yet, so nothing will be saved.")
                    else tr("{0} sets will be saved. Sets you didn't log are skipped. Your coach will plan the next session from this.", done),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    WorkoutViewPrefs.workoutDone(context)
                    vm.finishWorkout(onFinished)
                }) { Text(tr("Finish")) }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text(tr("Keep going")) } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(tr("Discard this workout?")) },
            text = { Text(tr("Everything logged in this session will be deleted.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    vm.discardWorkout()
                }) { Text(tr("Discard")) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(tr("Cancel")) } },
        )
    }
}

/** Slim rest timer for the checklist, so the list stays in view. */
/** The rest timer: one bar at the bottom of the workout screen, with progress, +30 s and Skip. */
@Composable
private fun RestBar(leftMs: Long, totalMs: Long, logged: String? = null, next: String? = null, onAdd: () -> Unit, onSkip: () -> Unit) {
    val fraction = (leftMs.toFloat() / max(1L, totalMs)).coerceIn(0f, 1f)
    Surface(color = Focus.Card) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(Focus.Track)) {
                Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(Focus.Accent))
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                    .semantics { contentDescription = tr("Rest, {0} left", fmtDuration(leftMs)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Rest ring: drains as the rest runs out.
                val ring by androidx.compose.animation.core.animateFloatAsState(fraction, androidx.compose.animation.core.tween(1000, easing = androidx.compose.animation.core.LinearEasing), label = "rest")
                androidx.compose.material3.CircularProgressIndicator(progress = { ring }, modifier = Modifier.size(28.dp).padding(end = 0.dp),
                    color = Focus.Accent, trackColor = Focus.Track, strokeWidth = 4.dp)
                Spacer(Modifier.width(10.dp))
                Text(tr("Rest"), color = Focus.Muted, style = MaterialTheme.typography.labelLarge)
                Text(fmtDuration(leftMs), Modifier.weight(1f).padding(start = 12.dp), color = Focus.Accent, style = numberStyle(30))
                TextButton(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) { Text("+30 s", color = Focus.Text) }
                Button(
                    onClick = onSkip,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Focus.Text, contentColor = Focus.Bg),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) { Text(tr("Skip"), style = MaterialTheme.typography.labelLarge) }
            }
            // What you just did and what's next, so you don't have to scroll to check.
            if (logged != null || next != null) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (logged != null) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Focus.Done, modifier = Modifier.size(14.dp))
                        Text(logged, color = Focus.Text, style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.padding(start = 4.dp))
                    }
                    if (next != null) {
                        Text((if (logged != null) " · " else "") + next, color = Focus.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRest(leftMs: Long, onAdd: () -> Unit, onSkip: () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = Focus.Control) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp).semantics { contentDescription = tr("Rest, {0} left", fmtDuration(leftMs)) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Rest"), color = Focus.Muted, style = MaterialTheme.typography.labelLarge)
            Text(fmtDuration(leftMs), Modifier.weight(1f).padding(start = 10.dp), color = Focus.Accent, style = numberStyle(26))
            TextButton(onClick = onAdd, modifier = Modifier.heightIn(min = 44.dp)) { Text("+30s", color = Focus.Text) }
            TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Skip"), color = Focus.Text) }
        }
    }
}

/** Next set to do: alternate within a superset, otherwise finish the current exercise first. */
private fun nextSetAfter(sets: List<SetEntity>, current: SetEntity): SetEntity? {
    val remaining = sets.filter { !it.completed && it.id != current.id }
    // A drop comes straight after its set.
    remaining.filter { it.exerciseOrder == current.exerciseOrder && it.setIndex > current.setIndex }.minByOrNull { it.setIndex }
        ?.takeIf { it.dropSet }?.let { return it }
    current.supersetGroup?.let { g ->
        val inGroup = remaining.filter { it.supersetGroup == g && it.exerciseOrder != current.exerciseOrder && !it.dropSet }
            .sortedWith(compareBy({ it.exerciseOrder }, { it.setIndex }))
        (inGroup.firstOrNull { it.exerciseOrder > current.exerciseOrder } ?: inGroup.firstOrNull())?.let { return it }
    }
    remaining.firstOrNull { it.exerciseOrder == current.exerciseOrder }?.let { return it }
    // Done with this exercise: go on to the next one after it, not back to one you skipped. Skipped ones come last.
    val after = remaining.filter { it.exerciseOrder > current.exerciseOrder }
        .sortedWith(compareBy({ it.exerciseOrder }, { it.setIndex })).firstOrNull()
    return after ?: remaining.sortedWith(compareBy({ it.exerciseOrder }, { it.setIndex })).firstOrNull()
}

// ------------------------------------------------------------------ rest ring

/** One line per set: green when logged, red for the one you're on. */
@Composable
internal fun SetLine(done: List<Boolean>, current: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        done.forEachIndexed { i, d ->
            Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(if (d) Focus.Done else if (i == current) Focus.Fill else Focus.Track))
        }
    }
}

/** After a set (one-set view): what you logged, a big rest ring, and what's next. */
@Composable
private fun RestView(
    leftMs: Long, totalMs: Long, block: List<SetEntity>, saved: String?, next: String, nextSub: String,
    onChange: (Int) -> Unit, onSkip: () -> Unit, onEdit: () -> Unit,
) {
    val fraction = (leftMs.toFloat() / max(1L, totalMs)).coerceIn(0f, 1f)
    val ring by androidx.compose.animation.core.animateFloatAsState(fraction, androidx.compose.animation.core.tween(1000, easing = androidx.compose.animation.core.LinearEasing), label = "rest")
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF166534)), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White) }
            Text(saved ?: tr("Set saved"), color = Focus.Text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        SetLine(block.map { it.completed }, block.indexOfFirst { !it.completed })
        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(260.dp).semantics { contentDescription = tr("Rest, {0} left", fmtDuration(leftMs)) }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 16.dp.toPx()
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(Focus.Track, 0f, 360f, false, Offset(stroke / 2, stroke / 2), arcSize, style = Stroke(stroke))
                    drawArc(Focus.Fill, -90f, 360f * ring, false, Offset(stroke / 2, stroke / 2), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("Rest"), color = Focus.Muted, style = MaterialTheme.typography.bodyMedium)
                    Text(fmtDuration(leftMs), color = Focus.Text, style = numberStyle(84))
                    Text(tr("of {0}", fmtDuration(totalMs)), color = Focus.Muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            @Composable fun b(t: String, label: String, on: () -> Unit) = Surface(onClick = on, shape = RoundedCornerShape(14.dp), color = Focus.Control, modifier = Modifier.semantics { contentDescription = label }) {
                Text(t, Modifier.padding(horizontal = 18.dp, vertical = 13.dp), color = Focus.Text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            b("− 15 s", tr("15 seconds less")) { if (leftMs > 15_000) onChange(-15) else onSkip() }
            b(tr("Skip rest"), tr("Skip rest"), onSkip)
            b("+ 15 s", tr("15 seconds more")) { onChange(15) }
        }
        Surface(shape = RoundedCornerShape(20.dp), color = Focus.Card, border = BorderStroke(1.dp, Focus.Border)) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconTile(Icons.Filled.FitnessCenter)
                Column(Modifier.weight(1f)) {
                    Text(next, color = Focus.Text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(nextSub, color = Focus.Muted, style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onEdit) { Text(tr("Edit"), color = Focus.Accent, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

// ------------------------------------------------------------------ the current set

@Composable
private fun FocusCard(
    set: SetEntity,
    finding: Boolean = false,
    exercise: ExerciseEntity?,
    setNumber: Int,
    setCount: Int,
    blockDone: List<Boolean> = emptyList(),
    partner: String?,
    note: String?,
    nextLabel: String?,
    onSwap: () -> Unit,
    onLog: (SetEntity) -> Unit,
    onUndo: () -> Unit,
    warmups: List<com.repwise.app.engine.WarmupSet> = emptyList(),
    onHowTo: () -> Unit = {},
    onPlates: (Double) -> Unit = {},
    onTooHeavy: (() -> Unit)? = null,
    /** "A1", "A2"… when this exercise is in a superset. */
    supersetLabel: String? = null,
    onSuperset: (() -> Unit)? = null,
    onLeaveSuperset: (() -> Unit)? = null,
    onAddDrop: (() -> Unit)? = null,
    /** Last time on this exercise (weight kg, reps) and the heaviest ever, for the typo check. */
    lastSet: Pair<Double, Int>? = null,
    bestKg: Double? = null,
    /** Beginners and first-timers: start/end pictures and the key tip right on the card. */
    showHowTo: Boolean = false,
    onHideHowTo: () -> Unit = {},
) {
    val step = exercise?.let { ProgressionEngine.stepOf(it.toInfo()) } ?: 2.5
    val perHand = exercise?.equipType == EquipType.DUMBBELL
    val bodyweight = exercise?.equipType == EquipType.BODYWEIGHT
    // Holds and carries are logged in seconds (kept in the reps field) with no weight.
    val timed = remember(exercise?.id, exercise?.name) { exercise?.toInfo()?.timed == true }
    // Dead Bug, crunches, band work: reps only, no weight box.
    val repsOnly = remember(exercise?.id, exercise?.name) { exercise?.toInfo()?.repsOnly == true }
    // Keyed on the coach's target too, so "Too heavy today" shows the lighter weight right away.
    var weight by remember(set.id, set.targetWeightKg, Units.lbs) {
        mutableDoubleStateOf(if (timed || repsOnly) 0.0 else if (set.weightKg > 0) set.weightKg else set.targetWeightKg ?: 0.0)
    }
    var reps by remember(set.id) { mutableIntStateOf(if (set.reps > 0) set.reps else set.targetReps ?: if (timed) 30 else 8) }
    var left by remember(set.id) { mutableStateOf(if (timed) null else set.rir ?: set.targetRir) }
    var typing by remember { mutableStateOf<String?>(null) } // "kg" or "reps"
    var showWhy by remember(set.exerciseId) { mutableStateOf(false) }

    var showSpotter by remember(set.exerciseId) { mutableStateOf(false) }

    run {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The exercise's picture: tap for the full how-to.
                if (exercise != null) {
                    Surface(
                        onClick = onHowTo, shape = RoundedCornerShape(14.dp), color = Color.White,
                        modifier = Modifier.padding(end = 12.dp).semantics { contentDescription = tr("How to do {0}", exercise.name) },
                    ) { ExerciseThumb(exercise.name, 60.dp) }
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            listOfNotNull(supersetLabel, exercise?.name ?: tr("Exercise")).joinToString(" · "),
                            color = Focus.Text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f, fill = false),
                        )
                        if (exercise != null && needsSpotter(exercise)) {
                            // Safety note behind a small ⚠ so the card stays calm; tap to read it.
                            IconButton(onClick = { showSpotter = !showSpotter }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Filled.Warning, contentDescription = tr("Safety note"), tint = Focus.Warn, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Text(if (set.completed) tr("Editing set {0} of {1}", setNumber, setCount) else tr("Set {0} of {1}", setNumber, setCount),
                        color = Focus.Muted, style = MaterialTheme.typography.bodyMedium)
                    if (set.dropSet) {
                        Text(tr("Drop set: lighter, no rest before it."), color = Focus.Accent, style = MaterialTheme.typography.bodySmall)
                    }
                    if (partner != null) {
                        Text(tr("Back to back with {0}. Rest after both.", partner), color = Focus.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (finding) {
                        Text(
                            tr("First time: this set finds your weight. It's set light on purpose. Do the reps, tell me how many more you could have done, and I'll set the rest."),
                            color = Focus.Accent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (exercise != null && needsSpotter(exercise) && showSpotter) {
                        Text(LegalText.SPOTTER, color = Focus.Warn, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                // Everything you can do with this exercise, behind one ⋯ button.
                var exMenu by remember { mutableStateOf(false) }
                Box {
                    Surface(onClick = { exMenu = true }, shape = RoundedCornerShape(12.dp), color = Focus.Control, modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.MoreHoriz, contentDescription = tr("Exercise options"), tint = Focus.Text)
                        }
                    }
                    DropdownMenu(expanded = exMenu, onDismissRequest = { exMenu = false }) {
                        if (exercise != null && ExerciseHowTo.forName(exercise.name) != null) {
                            DropdownMenuItem(text = { Text(tr("How to do it")) }, leadingIcon = { Icon(Icons.Filled.Info, null) }, onClick = { exMenu = false; onHowTo() })
                        }
                        DropdownMenuItem(text = { Text(tr("Swap exercise")) }, leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) }, onClick = { exMenu = false; onSwap() })
                        if (onTooHeavy != null && !timed && weight > 0 && !set.completed) {
                            DropdownMenuItem(text = { Text(tr("Too heavy today")) }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) }, onClick = { exMenu = false; onTooHeavy() })
                        }
                        if (onSuperset != null) DropdownMenuItem(text = { Text(tr("Superset with next")) }, leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) }, onClick = { exMenu = false; onSuperset() })
                        if (onLeaveSuperset != null) DropdownMenuItem(text = { Text(tr("Leave superset")) }, leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) }, onClick = { exMenu = false; onLeaveSuperset() })
                        if (onAddDrop != null && weight > 0) DropdownMenuItem(text = { Text(tr("Add drop set")) }, leadingIcon = { Icon(Icons.Filled.ArrowDownward, null) }, onClick = { exMenu = false; onAddDrop() })
                        if (exercise?.equipType == EquipType.BARBELL && weight > 0) {
                            DropdownMenuItem(text = { Text(tr("Plate calculator")) }, leadingIcon = { Icon(Icons.Filled.FitnessCenter, null) }, onClick = { exMenu = false; onPlates(weight) })
                        }
                    }
                }
            }

            SetLine(blockDone, setNumber - 1)
            if (showHowTo && exercise != null) HowToStrip(exercise.name, onFull = onHowTo, onHide = onHideHowTo)
            if (warmups.isNotEmpty()) WarmupToggle(warmups, set.id)


            if (timed) {
                Stepper(
                    label = tr("SECONDS"),
                    value = reps.toString(),
                    onMinus = { reps = max(0, reps - 5) },
                    onPlus = { reps = minOf(3600, reps + 5) },
                    onTapValue = { typing = "reps" },
                    minusLabel = tr("5 seconds less"),
                    plusLabel = tr("5 seconds more"),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (repsOnly) {
                Stepper(
                    label = tr("REPS"),
                    value = reps.toString(),
                    onMinus = { reps = max(0, reps - 1) },
                    onPlus = { reps += 1 },
                    onTapValue = { typing = "reps" },
                    minusLabel = tr("Fewer reps"),
                    plusLabel = tr("More reps"),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Stepper(
                    label = when {
                        bodyweight && weight == 0.0 -> tr("ADDED {0}", Units.label.uppercase())
                        perHand -> tr("{0} EACH", Units.label.uppercase())
                        else -> tr("WEIGHT")
                    },
                    unit = if (bodyweight && weight == 0.0) "" else Units.label,
                    value = if (bodyweight && weight == 0.0) "BW" else Units.num(weight),
                    onMinus = { weight = max(0.0, weight - step) },
                    onPlus = { weight += step },
                    onTapValue = { typing = "kg" },
                    minusLabel = tr("Less weight"),
                    plusLabel = if (bodyweight && weight == 0.0) tr("Add weight") else tr("More weight"),
                    modifier = Modifier.fillMaxWidth(),
                )
                Stepper(
                    label = tr("REPS"),
                    value = reps.toString(),
                    onMinus = { reps = max(0, reps - 1) },
                    onPlus = { reps += 1 },
                    onTapValue = { typing = "reps" },
                    minusLabel = tr("Fewer reps"),
                    plusLabel = tr("More reps"),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (!timed) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr("Reps left in the tank?"), color = Focus.Text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Surface(shape = RoundedCornerShape(16.dp), color = Focus.Card, border = BorderStroke(1.dp, Focus.Border)) {
                    Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0 to "0", 1 to "1", 2 to "2", 3 to "3+").forEach { (v, label) ->
                            val selected = left == v || (v == 3 && (left ?: 0) >= 3)
                            Surface(onClick = { left = v }, shape = RoundedCornerShape(12.dp), color = if (selected) Focus.Soft else Color.Transparent,
                                modifier = Modifier.weight(1f).height(48.dp).semantics { this.selected = selected }) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(label, color = if (selected) Focus.Text else Focus.Muted, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            // One quiet line: the coach's target and, when there is one, "Why this weight?".
            val target = if (!timed) set.targetRir else null
            if (target != null || note != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (target != null) Text(tr("Coach: stop with about {0} left", target), color = Focus.Muted, style = MaterialTheme.typography.bodySmall)
                    if (target != null && note != null) Text(" · ", color = Focus.Muted, style = MaterialTheme.typography.bodySmall)
                    if (note != null) Text(
                        if (showWhy) tr("Hide why") else tr("Why this weight?"), color = Focus.Accent, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { showWhy = !showWhy }.padding(vertical = 12.dp, horizontal = 4.dp),
                    )
                }
            }
            if (note != null && showWhy) {
                Text(plainLanguage(note), color = Focus.Muted, style = MaterialTheme.typography.bodySmall)
            }

            // Typo check: an extra zero, a missing digit or kg/lb mixed up. Hard limits can't be saved.
            var keepOdd by remember(set.id) { mutableStateOf<Double?>(null) }
            val check = remember(weight, reps, lastSet, bestKg, timed, repsOnly) {
                if (timed) com.repwise.app.engine.TypoCheck.Result.Ok
                else com.repwise.app.engine.TypoCheck.check(if (repsOnly) 0.0 else weight, reps, lastSet?.first, bestKg, Units.lbs)
            }
            val odd = (check as? com.repwise.app.engine.TypoCheck.Result.Suspicious)?.takeIf { keepOdd != weight }
            val blocked = check as? com.repwise.app.engine.TypoCheck.Result.Blocked
            if (odd != null || blocked != null) {
                Surface(shape = RoundedCornerShape(12.dp), color = if (Focus.isDark) Color(0xFF3A2912) else Color(0xFFFEF3C7), border = BorderStroke(1.dp, if (Focus.isDark) Color(0xFF8A6A1E) else Color(0xFFF59E0B))) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            blocked?.reason ?: (Units.w(weight) + "? " + (lastSet?.let { (kg, r) -> tr("Last time: {0} × {1}.", Units.w(kg), r) } ?: "")),
                            color = Focus.Warn, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val fix = odd?.suggestion ?: blocked?.suggestion
                            if (fix != null) {
                                val rounded = kotlin.math.round(fix / step) * step
                                Button(onClick = { weight = rounded; keepOdd = null }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Use {0}", Units.w(rounded))) }
                            }
                            if (odd != null) OutlinedButton(onClick = { keepOdd = weight }, modifier = Modifier.heightIn(min = 44.dp)) {
                                Text(tr("Keep {0}", Units.w(weight)), color = Focus.Text)
                            }
                        }
                    }
                }
            }
            Button(
                enabled = blocked == null && odd == null,
                onClick = {
                    onLog(if (timed) set.copy(weightKg = 0.0, reps = reps.coerceIn(0, 3600), rir = null, completed = true)
                    else set.copy(weightKg = if (repsOnly) 0.0 else weight, reps = reps, rir = left, completed = true))
                },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Focus.Fill, contentColor = Focus.OnFill),
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) {
                // Set done: the check pops when the set is logged.
                val pop = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
                androidx.compose.runtime.LaunchedEffect(set.completed) { if (set.completed) { pop.snapTo(1.5f); pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f)) } }
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value })
                Text(
                    if (set.completed) tr("Save changes") else tr("Log set"),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (set.completed) {
                TextButton(onClick = onUndo, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Mark as not done"), color = Focus.Muted, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (nextLabel != null) {
                Text(nextLabel, color = Focus.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
            }

        }
    }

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

@Composable
internal fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onTapValue: () -> Unit,
    minusLabel: String,
    plusLabel: String,
    modifier: Modifier = Modifier,
    unit: String = "",
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Focus.Card)
            .border(1.dp, Focus.Border, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, color = Focus.Muted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RoundButton("−", minusLabel, onMinus)
            Row(verticalAlignment = Alignment.Bottom) {
            // Weight changed: the old number rolls to the new one.
            androidx.compose.animation.AnimatedContent(value, transitionSpec = {
                val up = (targetState.replace(',', '.').toDoubleOrNull() ?: 0.0) >= (initialState.replace(',', '.').toDoubleOrNull() ?: 0.0)
                (androidx.compose.animation.slideInVertically { if (up) it else -it } + androidx.compose.animation.fadeIn()) togetherWith
                    (androidx.compose.animation.slideOutVertically { if (up) -it else it } + androidx.compose.animation.fadeOut())
            }, label = "roll") { shownValue ->
            Text(
                shownValue,
                color = Focus.Text,
                style = numberStyle(60),
                modifier = Modifier
                    .widthIn(min = 72.dp)
                    .clickable(onClickLabel = tr("Type a value"), onClick = onTapValue)
                    .padding(horizontal = 2.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            }
            if (unit.isNotEmpty()) Text(unit, color = Focus.Muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 10.dp))
            }
            RoundButton("+", plusLabel, onPlus)
        }
    }
}

@Composable
private fun RoundButton(symbol: String, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Focus.Control,
        modifier = Modifier
            .size(52.dp)
            .semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, color = Focus.Text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

// ------------------------------------------------------------------ overview

private enum class BlockState { CURRENT, DONE, UPCOMING }

/**
 * One exercise in the "Your workout" list. The current one is open and highlighted (set buttons, + / − set);
 * finished and upcoming ones are a single row: "Edit" reopens a finished one, "Do this next" jumps to an
 * upcoming one (machine busy). Nothing else can be changed from the list.
 */
@Composable
private fun OverviewBlock(
    name: String,
    sets: List<SetEntity>,
    focusedId: Long?,
    state: BlockState,
    onPick: (SetEntity) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: () -> Unit,
    onRemove: () -> Unit,
) {
    val done = sets.count { it.completed }
    if (state != BlockState.CURRENT) {
        Surface(shape = RoundedCornerShape(16.dp), color = Focus.Card.copy(alpha = if (state == BlockState.DONE) 0.6f else 1f)) {
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                // The exercise's picture, with a green tick once it's done.
                Box(Modifier.padding(end = 10.dp)) {
                    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White)) { ExerciseThumb(name, 40.dp) }
                    if (state == BlockState.DONE) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).size(18.dp).clip(CircleShape).background(Focus.Done),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Check, contentDescription = tr("Done"), tint = if (Focus.isDark) Focus.Bg else Color.White, modifier = Modifier.size(12.dp)) }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(name, color = if (state == BlockState.DONE) Focus.Muted else Focus.Text, style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (state == BlockState.DONE) {
                            sets.joinToString("  ") { if (it.weightKg > 0) "${Units.num(it.weightKg)}×${it.reps}" else "${it.reps}" }
                        } else tr("{0} sets", sets.size),
                        color = Focus.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                    )
                }
                if (state == BlockState.DONE) {
                    TextButton(onClick = { onPick(sets.first()) }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(tr("Edit"), color = Focus.Muted, style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    TextButton(
                        onClick = { onPick(sets.firstOrNull { !it.completed } ?: sets.first()) },
                        modifier = Modifier.heightIn(min = 44.dp).semantics { contentDescription = tr("Do {0} next", name) },
                    ) {
                        Text(tr("Next"), color = Focus.Accent, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        return
    }
    Surface(shape = RoundedCornerShape(16.dp), color = Focus.Card, border = BorderStroke(2.dp, Focus.Accent)) {
        Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(end = 10.dp).clip(RoundedCornerShape(10.dp)).background(Color.White)) { ExerciseThumb(name, 40.dp) }
                Column(Modifier.weight(1f)) {
                    Text(
                        sets.first().supersetGroup?.let { tr("NOW · BACK TO BACK · PAIR {0}", 'A' + (it - 1)) } ?: tr("NOW · {0} OF {1} SETS", done, sets.size),
                        color = Focus.Accent, style = MaterialTheme.typography.labelSmall,
                    )
                    Text(name, color = Focus.Text, style = MaterialTheme.typography.titleSmall)
                }
                Surface(onClick = onRemove, shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, contentDescription = tr("Remove {0}", name), tint = Focus.Muted)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp, end = 8.dp)) {
                sets.forEach { s ->
                    val isFocus = s.id == focusedId
                    val label = when {
                        s.completed -> if (s.weightKg > 0) "${Units.num(s.weightKg)}×${s.reps}" else "${s.reps}"
                        else -> "${s.setIndex + 1}"
                    }
                    Surface(
                        onClick = { onPick(s) },
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isFocus -> Focus.Accent
                            s.completed -> Focus.Control
                            else -> Color.Transparent
                        },
                        border = if (!isFocus && !s.completed) BorderStroke(1.dp, Focus.Border) else null,
                        modifier = Modifier.heightIn(min = 44.dp).widthIn(min = 44.dp),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (s.completed && !isFocus) {
                                Icon(Icons.Filled.Check, contentDescription = tr("Done"), tint = Focus.Done, modifier = Modifier.size(16.dp))
                            }
                            Text(label, color = if (isFocus) Focus.OnAccent else Focus.Text, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            Row {
                TextButton(onClick = onAddSet) { Text(tr("+ Set"), color = Focus.Accent, style = MaterialTheme.typography.labelLarge) }
                if (sets.size > 1) {
                    TextButton(onClick = onRemoveSet) { Text(tr("− Set"), color = Focus.Muted, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ dialogs

@Composable
internal fun NumberDialog(title: String, initial: String, decimal: Boolean, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || (decimal && (it == '.' || it == ',')) }) text = v },
                singleLine = true,
                textStyle = numberStyle(32),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onDone(text) }) { Text(tr("Done")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

/** Barbell presses and squats: the lifts where getting stuck under the bar is the main risk. */
internal fun needsSpotter(ex: ExerciseEntity): Boolean =
    ex.equipType == EquipType.BARBELL && ex.isCompound &&
        ex.toInfo().pattern in setOf(Pattern.HORIZONTAL_PUSH, Pattern.SQUAT, Pattern.TRICEPS, Pattern.VERTICAL_PUSH)

@Composable
internal fun DarkChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(10.dp), color = Focus.Control, modifier = Modifier.heightIn(min = 40.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Focus.Text, modifier = Modifier.size(16.dp))
            Text(label, color = Focus.Text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
        }
    }
}


/** New record during the workout (approved Dec 13): a gold burst with the exercise name, about 1.6 s. */
@Composable
fun RecordBurst(vm: MainViewModel) {
    val burst by vm.recordBurst.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(false) }
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    val off = motionOff()
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(burst.first) {
        if (burst.first == 0) return@LaunchedEffect
        view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
        view.announceForAccessibility(tr("New record!") + " " + burst.second)
        shown = true
        if (!off) { scale.snapTo(0.6f); scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f)) }
        kotlinx.coroutines.delay(1600); shown = false
    }
    androidx.compose.animation.AnimatedVisibility(shown, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }.clip(RoundedCornerShape(28.dp)).background(Color(0xF2F5B83D)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🏆", fontSize = 54.sp)
                Text(tr("New record!"), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                if (burst.second.isNotBlank()) Text(burst.second, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
