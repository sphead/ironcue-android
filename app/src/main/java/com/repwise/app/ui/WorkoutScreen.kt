package com.repwise.app.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Menu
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Delete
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
    val restEndsAt by vm.restEndsAt.collectAsStateWithLifecycle()
    val restTotal by vm.restTotalMs.collectAsStateWithLifecycle()
    val useLbs by vm.useLbs.collectAsStateWithLifecycle()
    val clock by vm.clockStarted.collectAsStateWithLifecycle()

    // The exercise that's open. It never changes by itself (only to its superset partner).
    var openOrder by androidx.compose.runtime.saveable.rememberSaveable(workout.id) { mutableStateOf<Int?>(null) }
    var pickedId by remember { mutableStateOf<Long?>(null) }   // a set you tapped that isn't done yet
    var fixingId by remember { mutableStateOf<Long?>(null) }   // a done set you're correcting
    var askFor by remember { mutableStateOf<Long?>(null) }     // "How many more?" about the set just logged
    // Weights and reps you changed but haven't logged. Dropped when the coach's number changes ("Too heavy today").
    val drafts = remember(workout.id) { androidx.compose.runtime.mutableStateMapOf<String, SetDraft>() }
    var showPicker by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var swapRef by remember { mutableStateOf<SetEntity?>(null) }
    var showSafety by remember { mutableStateOf(false) }
    var howTo by remember { mutableStateOf<String?>(null) }
    var platesFor by remember { mutableStateOf<Double?>(null) }
    var showCustom by remember { mutableStateOf(false) }
    var why by remember { mutableStateOf<String?>(null) }
    var moving by remember { mutableStateOf<SetEntity?>(null) }
    var movingToNew by remember { mutableStateOf<SetEntity?>(null) }
    var restSheet by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var inviting by remember { mutableStateOf(false) }
    val signedIn = vm.account.collectAsStateWithLifecycle().value != null
    if (inviting) TrainTogetherScreen(vm, onDismiss = { inviting = false }, onStarted = {})
    var bar by remember { mutableStateOf<UndoBar?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(bar?.key) { if (bar != null) { delay(5000); bar = null } }
    val scroll = rememberScrollState()
    val tops = remember(workout.id) { androidx.compose.runtime.mutableStateMapOf<Int, Int>() }   // where each card starts
    var melting by remember { mutableStateOf(false) }          // "Set done" turning into a check mark
    val still = motionOff()

    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val blocks = remember(sets) { sets.groupBy { it.exerciseOrder }.toSortedMap().values.toList() }
    val order = openOrder?.takeIf { o -> blocks.any { it.first().exerciseOrder == o } }
        ?: com.repwise.app.engine.CurrentExercise.pick(sets.filter { !it.completed }.map { it.exerciseOrder }, null)
        ?: blocks.lastOrNull()?.first()?.exerciseOrder
    val resting = isResting(restEndsAt)
    val labels = remember(sets) { com.repwise.app.engine.RestRules.labels(blocks.map { it.first().exerciseOrder to it.first().supersetGroup }) }

    fun open(o: Int) { openOrder = o; pickedId = null; fixingId = null; askFor = null }
    fun draftOf(s: SetEntity, kind: SetKind) = drafts["${s.id}:${s.targetWeightKg}"] ?: SetDraft(
        // No number from the coach yet (first time): the weight you just used.
        kind.startWeight(s).takeIf { it > 0 || s.completed || kind.timed || kind.repsOnly }
            ?: sets.lastOrNull { it.exerciseOrder == s.exerciseOrder && it.completed && !it.dropSet && it.setIndex < s.setIndex }?.weightKg ?: 0.0,
        kind.startReps(s),
    )

    val density = androidx.compose.ui.platform.LocalDensity.current
    val glow = with(density) { listOf(120.dp.toPx(), 230.dp.toPx()) }
    // The colour stays at the top of the screen while the list moves over it.
    Box(Modifier.fillMaxSize().background(Focus.Bg).background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Wk.top, glow[0] / glow[1] to Wk.mid, 1f to Focus.Bg, startY = 0f, endY = glow[1]))) {
    Column(Modifier.fillMaxSize()) {
        // ---- top row: minimize, time, menu, Finish
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // Minimize: the workout keeps going; a bar above the tabs brings you back.
            if (onMinimize != null) IconButton(onClick = onMinimize) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr("Minimize"), tint = Focus.Text) }
            else Spacer(Modifier.width(8.dp))
            if (clock) Elapsed(workout.startedAt)
            Spacer(Modifier.weight(1f))
            // Requests to join (only when someone is waiting).
            val fsBell by vm.friendsState.collectAsStateWithLifecycle()
            val waiting = if (fsBell.mine != null) fsBell.pendingRequests.size else 0
            if (waiting > 0) IconButton(onClick = { vm.showRequests(true) }) {
                androidx.compose.material3.BadgedBox(badge = { androidx.compose.material3.Badge { Text("$waiting") } }) {
                    Icon(Icons.Filled.Notifications, contentDescription = tr("Requests, {0} waiting", waiting), tint = Focus.Text)
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = tr("More"), tint = Focus.Text) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (!clock) DropdownMenuItem(text = { Text(tr("Start the clock now")) }, onClick = { menuOpen = false; vm.startClockNow() })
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
                    DropdownMenuItem(text = { Text(if (useLbs) tr("Show weights in kg") else tr("Show weights in lb")) }, onClick = { menuOpen = false; vm.toggleUnits() })
                    DropdownMenuItem(
                        text = { Text(tr("Account and settings")) },
                        leadingIcon = { Icon(Icons.Filled.AccountCircle, contentDescription = null) },
                        onClick = { menuOpen = false; onOpenAccount() },
                    )
                    DropdownMenuItem(text = { Text(tr("Discard workout"), color = MaterialTheme.colorScheme.error) }, onClick = { menuOpen = false; confirmDiscard = true })
                }
            }
            TextButton(onClick = { confirmFinish = true }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Finish"), color = Focus.Accent, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        }

        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FriendRequestBanner(vm, dark = true)
                LivePromptBanner(vm)
                LiveStrip(vm)
            }
            if (sets.isEmpty()) Text(tr("Add an exercise to start. I'll fill in the weights from your history."), Modifier.padding(vertical = 16.dp), color = Focus.Muted, style = MaterialTheme.typography.bodyMedium)

            blocks.forEach { block ->
                val first = block.first()
                val o = first.exerciseOrder
                val ex = byId[first.exerciseId]
                val name = ex?.name ?: tr("Exercise")
                val done = block.count { it.completed }
                androidx.compose.runtime.key(first.exerciseId, o) { Folding(Modifier.onPlaced { tops[o] = it.positionInParent().y.toInt() }) {
                if (o != order) {
                    // ---- the others: one calm row each
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { open(o) }.heightIn(min = 60.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExerciseThumb(name, 44.dp, Focus.isDark)
                        Text(name, Modifier.weight(1f), color = Focus.Text, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(labels[o], if (done == block.size) tr("Done") else if (done > 0) tr("{0} of {1} sets", done, block.size) else if (block.size == 1) tr("1 set") else tr("{0} sets", block.size)).joinToString(" · "),
                            color = if (done == block.size) Focus.Accent else Focus.Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        )
                    }
                    return@Folding
                }
                // ---- the one you're on
                val kind = remember(ex?.id, ex?.name, useLbs) { SetKind(ex) }
                val fixing = block.firstOrNull { it.id == fixingId && it.completed }
                val current = fixing ?: block.firstOrNull { it.id == pickedId && !it.completed } ?: block.firstOrNull { !it.completed }
                val at = current?.let { c -> block.indexOfFirst { it.id == c.id } } ?: (block.size - 1)
                val partner = first.supersetGroup?.let { g -> sets.firstOrNull { it.supersetGroup == g && it.exerciseId != first.exerciseId }?.let { byId[it.exerciseId]?.name } }
                val last = remember(first.exerciseId, workout.id) { vm.lastSetOf(first.exerciseId) }
                val best = remember(first.exerciseId, workout.id) { vm.exerciseStats(first.exerciseId).heaviest?.weightKg }
                val next = if (current != null) null else blocks.firstOrNull { b -> b.first().exerciseOrder > o && b.any { !it.completed } } ?: blocks.firstOrNull { b -> b.any { !it.completed } }
                val note = notes[first.exerciseId]
                val target = (current ?: first).let { it.targetWeightKg ?: it.weightKg.takeIf { w -> w > 0 } }
                // Keep the open card in view: with a long workout the finished ones above would push it down.
                // Once the one above has folded.
                LaunchedEffect(o) { delay(if (still) 60 else 420); tops[o]?.let { scroll.animateScrollTo(max(0, it - with(density) { 66.dp.roundToPx() })) } }
                val v = current?.let { draftOf(it, kind) }

                Surface(
                    shape = RoundedCornerShape(22.dp), color = Wk.card, border = BorderStroke(1.dp, Wk.cardLine),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(onClick = { howTo = name }, shape = RoundedCornerShape(14.dp), color = Color.Transparent, modifier = Modifier.semantics { contentDescription = tr("How to do {0}", name) }) { ExerciseThumb(name, 48.dp, Focus.isDark) }
                            Column(Modifier.weight(1f)) {
                                Text(name, color = Focus.Text, fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold)
                                Overline(
                                    listOfNotNull(labels[o], when {
                                        fixing != null -> if (resting) null else tr("EDITING")
                                        current == null -> tr("ALL SETS DONE")
                                        current.dropSet -> tr("DROP SET")
                                        else -> tr("SET {0} OF {1}", at + 1, block.size)
                                    }, if (kind.perHand) tr("PER DUMBBELL") else null),
                                    restEndsAt?.takeIf { resting && (fixing != null || current == null) },
                                )
                            }
                            var exMenu by remember { mutableStateOf(false) }
                            IconButton(onClick = { exMenu = true }) { Icon(Icons.Filled.MoreHoriz, contentDescription = tr("More for {0}", name), tint = Wk.soft) }
                            if (exMenu) OptionsSheet(ex?.displayName ?: name, listOfNotNull(
                                SheetOption(Icons.AutoMirrored.Filled.MenuBook, tr("How to do it"), null) { howTo = name },
                                note?.let { SheetOption(Icons.AutoMirrored.Filled.Chat, tr("Why this weight?"), null) { why = it } },
                                SheetOption(Icons.Filled.SwapHoriz, tr("Swap exercise"), tr("Best matches for the same muscles")) { swapRef = block.firstOrNull { !it.completed } ?: first },
                                SheetOption(Icons.Filled.Add, tr("Add a set"), null) { vm.addSet(o) },
                                if (current != null && block.size > 1) SheetOption(Icons.Filled.Remove, tr("Delete set {0}", at + 1), null) { fixingId = null; bar = UndoBar(tr("Set deleted"), vm.deleteSetWithUndo(current)) } else null,
                                if (current != null && (current.completed || kind.startWeight(current) > 0)) SheetOption(Icons.Filled.Menu, tr("Move set {0} to another exercise", at + 1), null) { moving = current } else null,
                                if (!kind.timed && block.any { !it.completed && ((it.targetWeightKg ?: 0.0) > 0 || it.weightKg > 0) }) SheetOption(Icons.Filled.FavoriteBorder, tr("Too heavy today"), tr("Lighter for the rest of today")) {
                                    scope.launch {
                                        val r = vm.tooHeavyToday(o)
                                        bar = if (r == null) UndoBar(tr("Already at the lightest step for {0}.", name), {}, showUndo = false)
                                        else UndoBar(tr("{0}: {1} for the rest of today. I'll remember this.", name, Units.w(r.weightKg)), { vm.undoTooHeavy(r) })
                                    }
                                } else null,
                                if (first.supersetGroup == null && blocks.any { it.first().exerciseOrder > o }) SheetOption(Icons.Filled.Menu, tr("Superset with next"), tr("Back to back, rest after both")) { vm.supersetWithNext(o) } else null,
                                if (first.supersetGroup != null) SheetOption(Icons.Filled.Menu, tr("Leave superset"), null) { vm.leaveSuperset(o) } else null,
                                if (current != null && vm.dropAllowed(first.exerciseId) && (target ?: 0.0) > 0) SheetOption(Icons.Filled.Remove, tr("Add drop set"), tr("Lighter, no rest before it")) { vm.addDrop(current) } else null,
                                if (ex?.equipType == EquipType.BARBELL && (v?.kg ?: target ?: 0.0) > 0) SheetOption(Icons.Filled.FitnessCenter, tr("Plate calculator"), null) { platesFor = v?.kg ?: target } else null,
                                SheetOption(Icons.Filled.Delete, tr("Remove exercise"), null) { vm.removeExercise(o) },
                            )) { exMenu = false }
                        }
                        // Before the first set only: what's worth knowing, one line each.
                        if (done == 0 && current != null) {
                            val warmups = if (ex != null) Warmups.forExercise(ex.toInfo(), target) else emptyList()
                            val beginner = com.repwise.app.ui.theme.WorkoutPrefs.howToCards && com.repwise.app.engine.HowToCard.show(experience, howToCounts[first.exerciseId] ?: 0)
                            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (ex != null && needsSpotter(ex)) SpotterLine()
                                if (beginner) QuietRow(tr("New to this one? See how to do it")) { howTo = name }
                                if (warmups.isNotEmpty()) WarmupToggle(warmups, first.id)
                            }
                        }
                        Spacer(Modifier.height(if (done == 0 && current != null) 10.dp else 12.dp))
                        SetBoxes(block, kind, current?.id, { draftOf(it, kind) }) { s ->
                            if (s.completed) { fixingId = if (fixingId == s.id) null else s.id; pickedId = null } else { pickedId = s.id; fixingId = null; askFor = null }
                        }
                        // ---- one line: where you are, or "How many more?" while you rest
                        val asked = askFor?.takeIf { id -> fixing == null && (resting || current == null) && block.any { it.id == id && it.completed } }
                        Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (asked != null) {
                                Text(tr("How many more?"), Modifier.weight(1f), color = Focus.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                listOf(0 to "0", 1 to "1", 2 to "2", 3 to "3+").forEach { (r, t) ->
                                    Box(Modifier.size(44.dp).clip(CircleShape).clickable { vm.rateSet(asked, r); askFor = null }.semantics(mergeDescendants = true) { contentDescription = tr("{0} more", t) }, contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(38.dp).clip(CircleShape).background(Wk.pill), contentAlignment = Alignment.Center) { Text(t, color = Focus.Text, style = numberStyle(18, FontWeight.Bold)) }
                                    }
                                }
                            } else {
                                Text(
                                    when { fixing != null -> tr("Fix set {0}", at + 1); current == null -> tr("Nice work"); current.dropSet -> tr("Now: drop set"); else -> tr("Now: set {0}", at + 1) },
                                    Modifier.weight(1f), color = Focus.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                )
                                Text(if (last != null) tr("Last time {0}", kind.text(last.first, last.second)) else tr("First time"), color = Wk.soft, fontSize = 14.sp, modifier = Modifier.padding(end = 4.dp))
                            }
                        }
                        // The coach changed the next sets: say so while you rest.
                        val tip = when {
                            fixing != null || current == null -> null
                            resting && adjustNote?.first == o -> adjustNote?.second
                            done == 0 && (current.targetWeightKg ?: 0.0) > 0 && vm.isFindingWeight(first.exerciseId, workout.id) -> tr("Set light on purpose. This set finds your weight.")
                            partner != null -> tr("Back to back with {0}. Rest after both.", partner)
                            else -> null
                        }
                        if (tip != null) Text(tip, Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp), color = Wk.soft, fontSize = 13.sp, lineHeight = 18.sp)

                        if (current != null && v != null) {
                            SetNumbers(kind, v) { drafts["${current.id}:${current.targetWeightKg}"] = it }
                            // Typo check: an extra zero, a missing digit or kg/lb mixed up. Hard limits can't be saved.
                            var keepOdd by remember(current.id) { mutableStateOf<Double?>(null) }
                            val check = remember(v, last, best, kind) {
                                if (kind.timed) com.repwise.app.engine.TypoCheck.Result.Ok
                                else com.repwise.app.engine.TypoCheck.check(if (kind.repsOnly) 0.0 else v.kg, v.reps, last?.first, best, Units.lbs)
                            }
                            val odd = (check as? com.repwise.app.engine.TypoCheck.Result.Suspicious)?.takeIf { keepOdd != v.kg }
                            val blocked = check as? com.repwise.app.engine.TypoCheck.Result.Blocked
                            if (odd != null || blocked != null) TypoCard(
                                blocked?.reason ?: (Units.w(v.kg) + "? " + (last?.let { (kg, r) -> tr("Last time: {0} × {1}.", Units.w(kg), r) } ?: "")),
                                fix = (odd?.suggestion ?: blocked?.suggestion)?.let { kotlin.math.round(it / kind.step) * kind.step },
                                keep = if (odd != null) v.kg else null,
                                onFix = { drafts["${current.id}:${current.targetWeightKg}"] = v.copy(kg = it); keepOdd = null }, onKeep = { keepOdd = v.kg },
                            )
                            Spacer(Modifier.height(10.dp))
                            val ok = odd == null && blocked == null
                            val rests = restEndsAt
                            if (fixing != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { drafts.remove("${fixing.id}:${fixing.targetWeightKg}"); vm.toggleSet(fixing, false); vm.skipRest(); fixingId = null; askFor = null },
                                    shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Wk.box), modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                                ) { Text(tr("Not done"), color = Focus.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                                MainKey(tr("Save"), Modifier.weight(1f), ok) {
                                    vm.updateSet(fixing.copy(weightKg = v.kg, reps = v.reps)); drafts.remove("${fixing.id}:${fixing.targetWeightKg}"); fixingId = null
                                }
                            } else if (melting) MeltKey(Focus.Fill, if (resting) Color(0xFFD0522A) else Focus.Fill) { melting = false }
                            else if (resting && rests != null) HeatRestBar(rests, restTotal, { restSheet = true }, { vm.skipRest(); askFor = null })
                            else MainKey(if (current.dropSet) tr("Drop set done") else tr("Set {0} done", at + 1), Modifier.fillMaxWidth(), ok) {
                                val after = nextSetAfter(sets, current)
                                vm.logSet(current.copy(weightKg = v.kg, reps = v.reps, rir = null, completed = true))
                                drafts.remove("${current.id}:${current.targetWeightKg}")
                                view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                                melting = !still
                                pickedId = null; openOrder = o
                                askFor = if (kind.timed) null else current.id
                                // Back to back: go straight to the partner. Otherwise you stay here until you tap Next.
                                if (after != null && after.exerciseOrder != o && first.supersetGroup != null && after.supersetGroup == first.supersetGroup) open(after.exerciseOrder)
                            }
                        } else if (melting) MeltKey(Focus.Fill, Focus.Fill) { melting = false }
                        else if (next != null) MainKey(tr("Next: {0}", byId[next.first().exerciseId]?.name ?: tr("Next exercise")), Modifier.fillMaxWidth()) { open(next.first().exerciseOrder) }
                        else MainKey(tr("Finish workout"), Modifier.fillMaxWidth()) { confirmFinish = true }
                    }
                }
                } }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { showPicker = true }.heightIn(min = 60.dp).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, contentDescription = null, tint = Focus.Accent) }
                Text(tr("Add exercise"), color = Focus.Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
        }
        bar?.let { b ->
            Surface(color = Focus.Control, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(b.message, Modifier.weight(1f), color = Focus.Text, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { if (b.showUndo) b.undo(); bar = null }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(if (b.showUndo) tr("Undo") else tr("OK"), color = Focus.Accent, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
    }
    if (restSheet) OptionsSheet(tr("Rest"), listOf(
        SheetOption(Icons.Filled.Add, tr("15 seconds more"), tr("Remembered for this exercise")) { vm.extendRest(15) },
        SheetOption(Icons.Filled.Remove, tr("15 seconds less"), tr("Remembered for this exercise")) { if ((restEndsAt ?: 0L) - System.currentTimeMillis() > 15_000) vm.extendRest(-15) else vm.skipRest() },
    )) { restSheet = false }
    why?.let { AlertDialog(onDismissRequest = { why = null }, title = { Text(tr("Why this weight?")) }, text = { Text(plainLanguage(it)) }, confirmButton = { TextButton(onClick = { why = null }) { Text(tr("Close")) } }) }
    moving?.let { s ->
        MoveSetDialog(
            current = s, blocks = blocks, names = byId.mapValues { it.value.name },
            onPick = { to ->
                val name = blocks.firstOrNull { it.first().exerciseOrder == to }?.first()?.exerciseId?.let { byId[it]?.name } ?: ""
                vm.moveSet(s, to)
                bar = UndoBar(tr("Set moved to {0}", name), { vm.updateSet(s) }); moving = null; fixingId = null
            },
            onOther = { movingToNew = s; moving = null }, onDismiss = { moving = null },
        )
    }
    movingToNew?.let { s ->
        ExercisePickerDialog(
            equipment = vm.equipment(), exercises = exercises, onCreate = null, title = tr("Move set to…"), onDismiss = { movingToNew = null },
            onPick = { vm.moveSetToNewExercise(s, it.id); bar = UndoBar(tr("Set moved to {0}", it.name), { vm.updateSet(s) }); movingToNew = null; fixingId = null },
        )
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
                pickedId = null; fixingId = null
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
        FinishSheet(sets.count { it.completed }, sets.size, onFinish = { confirmFinish = false; WorkoutViewPrefs.workoutDone(context); vm.finishWorkout(onFinished) }, onKeep = { confirmFinish = false }, onDiscard = { confirmFinish = false; confirmDiscard = true },
            left = blocks.mapNotNull { b -> b.count { !it.completed }.takeIf { it > 0 }?.let { (byId[b.first().exerciseId]?.name ?: tr("Exercise")) to it } })
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(tr("Delete this workout?")) },
            text = {
                val n = sets.count { it.completed }
                Text((if (n == 0) "" else if (n == 1) tr("You logged 1 set.") + " " else tr("You logged {0} sets.", n) + " ") + tr("You can restore it for 24 hours."))
            },
            confirmButton = { BigButton(tr("Keep it")) { confirmDiscard = false } },
            dismissButton = { HoldButton(tr("Hold to delete")) { confirmDiscard = false; vm.discardWorkout() } },
        )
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

// ------------------------------------------------------------------ small pieces

@Composable
private fun Elapsed(startedAt: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    Text(fmtDuration(max(0L, now - startedAt)), color = Focus.Muted, style = numberStyle(20, FontWeight.Bold), modifier = Modifier.padding(start = 4.dp))
}

/** "SET 2 OF 3", with the rest left while you're fixing another set. */
@Composable
private fun Overline(parts: List<String>, restEndsAt: Long?) = Text(
    (parts + listOfNotNull(restEndsAt?.let { tr("REST {0}", fmtDuration(restLeft(it))) })).joinToString(" · "),
    color = Focus.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, modifier = Modifier.padding(top = 2.dp),
)

@Composable
private fun MainKey(text: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) = Button(
    onClick = onClick, enabled = enabled, shape = RoundedCornerShape(17.dp), modifier = modifier.heightIn(min = 54.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Focus.Fill, contentColor = Focus.OnFill),
) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }

@Composable
private fun QuietRow(text: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Focus.Control).clickable(onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) { Text(text, color = Focus.Text, style = MaterialTheme.typography.labelLarge) }

/** Barbell presses and squats: a small reminder. */
@Composable
private fun SpotterLine() = Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Icon(Icons.Filled.Warning, contentDescription = null, tint = Focus.Warn, modifier = Modifier.size(16.dp))
    Text(LegalText.SPOTTER, color = Focus.Warn, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
private fun TypoCard(text: String, fix: Double?, keep: Double?, onFix: (Double) -> Unit, onKeep: () -> Unit) = Surface(
    shape = RoundedCornerShape(12.dp), color = if (Focus.isDark) Color(0xFF3A2912) else Color(0xFFFEF3C7), border = BorderStroke(1.dp, if (Focus.isDark) Color(0xFF8A6A1E) else Color(0xFFF59E0B)),
    modifier = Modifier.padding(top = 10.dp),
) {
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, color = Focus.Warn, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (fix != null) Button(onClick = { onFix(fix) }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Use {0}", Units.w(fix))) }
            if (keep != null) OutlinedButton(onClick = onKeep, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Keep {0}", Units.w(keep)), color = Focus.Text) }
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

/** New record during the workout: the old number breaks and the new one drops in, about 3 s. Tap to close it sooner. */
@Composable
fun RecordBurst(vm: MainViewModel) {
    val b by vm.recordBurst.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(false) }
    val seen = remember { b.n }
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(b.n) {
        if (b.n == seen) return@LaunchedEffect
        view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
        view.announceForAccessibility(tr("New record!") + " " + b.name)
        shown = true
        delay(3200); shown = false
    }
    androidx.compose.animation.AnimatedVisibility(shown, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
        Column(
            Modifier.fillMaxSize().background(Color(0xF014060A)).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { shown = false }.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            Text(tr("New record!"), color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            if (b.name.isNotBlank()) Text(b.name + " · " + tr("{0} reps", b.reps), color = Color(0xFFF0CDD3), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            androidx.compose.runtime.key(b.n) { BreakNumber(Units.num(b.from), Units.num(b.to), size = 170.dp) }
            Text(tr("{0} more than your best", Units.w(b.to - b.from)), color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
