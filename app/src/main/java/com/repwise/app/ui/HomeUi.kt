package com.repwise.app.ui

import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush as GBrush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.ProfileLoad
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// The simplified app: Home (one main action), Train (three ways to start), You (settings in groups)
// and Privacy and safety in one place. Everything deeper reuses the existing screens.

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onGoToWorkout: () -> Unit,
    onOpenPlan: () -> Unit,
    onOpenYou: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenPro: () -> Unit = {},
    onOpenPrograms: () -> Unit = {},
    onOpenRoutines: () -> Unit = {},
    onOpenBalance: () -> Unit = {},
) {
    val load by vm.profile.collectAsStateWithLifecycle()
    val profile = (load as? ProfileLoad.Ready)?.profile
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val weekGoal by vm.weekGoal.collectAsStateWithLifecycle()
    val clearanceAdvised by vm.clearanceAdvised.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var askReminders by remember { mutableStateOf(!com.repwise.app.notify.Notifier.settings(context).asked) }
    val shareChoice by com.repwise.app.telemetry.Telemetry.choice.collectAsStateWithLifecycle()
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val acct by vm.account.collectAsStateWithLifecycle()
    var tip by remember { mutableStateOf(TipCache.current(ctx)) }
    LaunchedEffect(acct != null) {
        // This week's tip: from the Following feed, checked at most once a day.
        if (acct != null && TipCache.dueForCheck(ctx)) {
            val r = vm.withAccount { IroncueApi.socialFeed(it, false, null) }
            if (r is IroncueApi.Result.Ok) TipCache.save(ctx, r.value)
        }
        tip = TipCache.current(ctx)
    }
    // No workout logged yet and none running.
    val brandNew = history.isEmpty() && active == null
    val first = profile?.displayName?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    val hello = when (LocalTime.now().hour) { in 0..11 -> tr("Good morning"); in 12..17 -> tr("Good afternoon"); else -> tr("Good evening") }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (first == null) hello else tr("Hi {0}", first), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                val day = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE", Locale(com.repwise.app.engine.I18n.lang)))
                    .replaceFirstChar { it.titlecase() }
                Text(listOfNotNull(day, weekGoal?.let { tr("{0} of {1} this week", it.workouts, it.target) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            BellButton()
            AccountButton(onOpenYou)
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // This week as a barbell: a plate for each workout. Edge to edge, like the design.
            weekGoal?.let { g -> item(key = "barbell") { BarbellWeek(g.workouts, g.target) } }
            item(key = "paused") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ProRenewalCard(vm)
                    ProgramPausedCard(vm, onOpenPro, onOpenPrograms)
                }
            }
            if (clearanceAdvised) item {
                Surface(shape = RoundedCornerShape(14.dp), color = Brand.PainBg) {
                    Text(tr("Reminder: your health check suggested talking to a doctor before training hard. ") +
                        tr("Until you have, keep the effort light and stop if you feel unwell."), Modifier.padding(12.dp), color = Brand.PainInk)
                }
            }
            item(key = "today") { TodayCard(vm, brandNew, onGoToWorkout, onOpenPlan) }
            if (!brandNew) item(key = "quick") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (active == null) QuickChip(Icons.Filled.Add, tr("Empty workout")) { vm.startEmptyWorkout(); onGoToWorkout() }
                    QuickChip(Icons.AutoMirrored.Filled.List, tr("My routines"), onOpenRoutines)
                    QuickChip(Icons.Outlined.Accessibility, tr("Muscle balance"), onOpenBalance)
                }
            }
            if (brandNew) {
                // A brand-new user sees only their first workout; the rest fills in as they train.
                item(key = "new") {
                    Text(
                        tr("Log your sets. After each workout the coach picks your next weights. Progress and Community fill in as you train."),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    )
                }
            } else {
                item(key = "week") {
                    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("This week"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                weekGoal?.let { g ->
                                    Text(if (g.target == 1) tr("{0} of 1 workout", g.workouts) else tr("{0} of {1} workouts", g.workouts, g.target),
                                        style = MaterialTheme.typography.bodySmall, color = if (g.done) Brand.Up else Brand.Muted)
                                }
                            }
                            val strip = remember(history) { com.repwise.app.engine.WeekStrip.compute(history.map { it.workout.startedAt }, System.currentTimeMillis()) }
                            WeekStripRow(strip, null)
                        }
                    }
                }
                // Friends or crew training right now: only when someone is.
                if (fs.friends.any { it.live != null }) item(key = "now") { TrainingNowStrip(vm, onAdd = onOpenCommunity, onGoToWorkout = onGoToWorkout) }
                item(key = "first-week") { FirstWeekCard(vm) }
                item(key = "crew") { CrewHomeRow(vm, onOpenCommunity) }
                tip?.let { t -> item(key = "tip") { TipRow(t) } }
                if (askReminders && active == null) item(key = "reminders") { ReminderInviteCard(profile?.daysPerWeek) { askReminders = false } }
                else if (shareChoice == null && active == null) item(key = "share-usage") { ShareUsageCard() }
            }
        }
    }
}

/** The barbell across the screen, with how many plates are on. */
@Composable
private fun BarbellWeek(done: Int, target: Int) {
    Box(Modifier.fillMaxWidth()) {
        BarbellHero(done, target, Modifier.fillMaxWidth().aspectRatio(2.05f).graphicsLayer { scaleX = 1.1f; scaleY = 1.1f })
        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.align(Alignment.BottomEnd)) {
            Text(tr("{0} of 4 plates on", com.repwise.app.engine.PlateCount.on(done, target)), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
        }
    }
}

/** "4 × 7 · 50 kg" for a planned exercise. */
private fun setsLine(item: com.repwise.app.engine.PlannedExercise): String {
    val s = item.sets.firstOrNull() ?: return ""
    val w = s.weightKg?.takeIf { it > 0 }?.let { " · " + Units.w(it) } ?: ""
    return if (item.exercise.timed) tr("{0} × {1} s", item.sets.size, s.reps) + w else "${item.sets.size} × ${s.reps}" + w
}

/** Today's workout, with the plan right in the card: the first 3 exercises, then "Full plan". */
@Composable
private fun TodayCard(vm: MainViewModel, brandNew: Boolean, onGoToWorkout: () -> Unit, onOpenPlan: () -> Unit) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val programView by vm.programView.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val p = plan
    Surface(shape = RoundedCornerShape(22.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val pv = programView
            val label = when {
                active != null -> tr("IN PROGRESS")
                brandNew -> tr("YOUR FIRST WORKOUT")
                pv != null && !pv.locked && pv.progress.weeks != null -> tr("TODAY · {0} · WEEK {1} OF {2}", pv.program.name.uppercase(), pv.progress.week, pv.progress.weeks!!)
                else -> tr("TODAY")
            }
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Brand.Link)
            if (p == null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(tr("Updating today's plan…"), color = Brand.Muted)
                }
            } else {
                Text(if (p.items.isEmpty()) tr("Rest day") else p.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                if (p.items.isNotEmpty()) {
                    Text(listOf(
                        if (p.items.size == 1) tr("1 exercise") else tr("{0} exercises", p.items.size),
                        tr("about {0} min", p.estimatedMinutes),
                    ).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        p.items.take(3).forEach { item ->
                            Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).semantics { contentDescription = item.exercise.name + ", " + setsLine(item) }, contentAlignment = Alignment.Center) {
                                ExerciseThumb(item.exercise.name, 50.dp)
                            }
                        }
                        if (p.items.size > 3) Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
                            Text("+${p.items.size - 3}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Brand.BlueInk)
                        }
                    }
                }
            }
            Button(
                onClick = { if (active != null) onGoToWorkout() else vm.startPlannedWorkout(onGoToWorkout) },
                enabled = active != null || (p?.items?.isNotEmpty() == true),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(56.dp),
            ) { Text(if (active != null) tr("Resume workout") else tr("Start workout"), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium) }
            if (p?.items?.isNotEmpty() == true) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onOpenPlan, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(tr("See the full plan"), fontWeight = FontWeight.Bold) }
                TextButton(onClick = onOpenPlan, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(tr("Change or swap"), color = Brand.Muted) }
            }
            if (brandNew) {
                TextButton(onClick = { vm.startEmptyWorkout(); onGoToWorkout() }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                    Text(tr("Or log your own"), color = Brand.Ink)
                }
            }
        }
    }
}

/** Home: one row for your crew ("Priya trained yesterday · 3 of 6 together this week"). Nothing without a crew. */
@Composable
internal fun CrewHomeRow(vm: MainViewModel, onOpen: () -> Unit) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val crew = ps.crew?.takeIf { it.members.size > 1 } ?: return
    val now = System.currentTimeMillis()
    val p = remember(ps.feed, crew) {
        com.repwise.app.engine.CrewGoals.compute(ps.feed.map { com.repwise.app.engine.PairSession(it.userId, it.startedAt) }, crew.members.map { it.id }, crew.weeklyGoal, now, since = crew.createdAt)
    }
    val others = crew.members.filter { it.id != ps.myId }
    val latest = ps.feed.filter { it.userId != ps.myId && now - it.startedAt < 7 * 86_400_000L }.maxByOrNull { it.startedAt }
    val who = latest?.let { l -> crew.members.firstOrNull { it.id == l.userId }?.name?.substringBefore(' ') }
    val title = if (latest != null && who != null) {
        val d = java.time.Instant.ofEpochMilli(latest.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val today = LocalDate.now()
        val day = when (d) {
            today -> tr("today")
            today.minusDays(1) -> tr("yesterday")
            else -> d.format(DateTimeFormatter.ofPattern("EEEE", Locale(com.repwise.app.engine.I18n.lang)))
        }
        tr("{0} trained {1}", who, day)
    } else if (others.size == 1) tr("You and {0}", others.first().name.substringBefore(' ')) else tr("Your crew")
    Surface(onClick = onOpen, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) { others.take(3).forEach { PersonAvatar(it.name, 34) } }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(tr("{0} of {1} together this week", p.total, p.weeklyGoal), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            Text("›", color = Brand.Muted, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun TrainScreen(
    vm: MainViewModel,
    onGoToWorkout: () -> Unit,
    onOpenPrograms: () -> Unit,
    onOpenRoutines: () -> Unit,
    onOpenPro: () -> Unit,
    onOpenWorkout: (Long) -> Unit = {},
) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val programView by vm.programView.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val load by vm.profile.collectAsStateWithLifecycle()
    var browse by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf<com.repwise.app.data.ExerciseEntity?>(null) }
    Column(Modifier.fillMaxSize()) {
        Text(tr("Train"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp))
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "today") {
                // The big tile: today's workout in the accent colour. Tap to start (or go back to the one running).
                val p = plan
                val pv = programView
                val running = active != null
                val rest = !running && (p?.items?.isEmpty() ?: true)
                val title = when {
                    running -> tr("Resume workout")
                    rest -> if (p == null) tr("Updating today's plan…") else tr("Rest day")
                    else -> tr("Today: {0}", p?.title ?: "")
                }
                val sub = if (running) tr("Your workout is still going") else listOfNotNull(
                    pv?.takeIf { !it.locked }?.program?.name ?: tr("Picked by the coach"),
                    p?.let { if (it.items.size == 1) tr("1 exercise") else tr("{0} exercises", it.items.size) },
                    p?.let { tr("{0} min", it.estimatedMinutes) },
                ).joinToString(" · ")
                Surface(
                    onClick = { if (running) onGoToWorkout() else vm.startPlannedWorkout(onGoToWorkout) },
                    enabled = !rest, shape = RoundedCornerShape(22.dp), color = Brand.Blue,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp).alpha(if (rest) 0.55f else 1f)
                        .semantics(mergeDescendants = true) {},
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(14.dp))
                        Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                        if (!rest || running) Text(sub, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            item(key = "tiles") {
                val pv = programView
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigTile(Icons.AutoMirrored.Filled.List, tr("My routines"),
                            when (routines.size) { 0 -> tr("Make your own"); 1 -> tr("1 saved"); else -> tr("{0} saved", routines.size) }, Modifier.weight(1f), onClick = onOpenRoutines)
                        BigTile(Icons.Filled.MenuBook, tr("Programs"),
                            pv?.let { if (it.locked) tr("Part of Pro") else it.program.name } ?: tr("{0} to choose from", com.repwise.app.engine.ProgramCatalog.all.size),
                            Modifier.weight(1f), onClick = if (pv?.locked == true) onOpenPro else onOpenPrograms)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigTile(Icons.Filled.Add, tr("Empty workout"), tr("Add as you go"), Modifier.weight(1f), enabled = active == null) { vm.startEmptyWorkout(); onGoToWorkout() }
                        BigTile(Icons.Filled.Search, tr("Exercises"), tr("Pictures and how-to"), Modifier.weight(1f)) { browse = true }
                    }
                }
            }
            if (history.isNotEmpty()) {
                item(key = "recent-head") { Text(tr("RECENT"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
                history.take(2).forEach { h ->
                    item(key = "recent" + h.workout.id) {
                        Surface(onClick = { onOpenWorkout(h.workout.id) }, shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
                            modifier = Modifier.semantics(mergeDescendants = true) {}) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White)) { ExerciseThumb(h.exercises.firstOrNull() ?: h.workout.title, 40.dp) }
                                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                    Text(h.workout.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(java.time.Instant.ofEpochMilli(h.workout.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                                        .format(DateTimeFormatter.ofPattern("EEE", Locale(com.repwise.app.engine.I18n.lang))) + " · " + tr("{0} min", h.durationMin),
                                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Muted)
                            }
                        }
                    }
                }
            }
        }
    }
    // Exercises: browse the library; picking one opens its page (pictures, how-to, your progress).
    if (browse) ExercisePickerDialog(
        exercises = exercises, onPick = { browse = false; page = it }, onCreate = null, onDismiss = { browse = false },
        equipment = (load as? ProfileLoad.Ready)?.profile?.equipment, vm = vm, title = tr("Exercises"),
    )
    page?.let { ExercisePage(vm, it) { page = null } }
}

@Composable
private fun BigTile(icon: ImageVector, title: String, sub: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val press = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
        interactionSource = press,
        modifier = modifier.squish(press).heightIn(min = 112.dp).semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(14.dp)) {
            // Tile icons, option C: large, in your accent colour, no chip.
            Icon(icon, contentDescription = null, tint = Brand.Blue, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (enabled) Brand.Ink else Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------ You

/** You = your own profile, like a social profile: the bell and a gear for Settings sit in the top bar. */
@Composable
fun YouScreen(vm: MainViewModel, onProfile: () -> Unit, onSettings: () -> Unit) {
    val social by vm.socialProfile.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val profileLoad by vm.profile.collectAsStateWithLifecycle()
    LaunchedEffect(account != null) { if (account != null) vm.loadSocial() }
    val username = social?.username
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(username?.let { "@$it" } ?: tr("You"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            BellButton()
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, tr("Settings"), tint = Brand.Ink) }
        }
        if (username != null) {
            UserPageDialog(vm, username, onOpenPrograms = {}, onGoToWorkout = {}, onDismiss = {}, embedded = true, onEdit = onProfile)
        } else {
            val name = (profileLoad as? ProfileLoad.Ready)?.profile?.displayName ?: account?.name ?: tr("You")
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(Brand.Blue), contentAlignment = Alignment.Center) {
                    Text(name.trim().take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                }
                Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (account != null) {
                    Text(tr("Set up a profile to post your workouts and follow friends."), color = Brand.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Button(onClick = onProfile) { Text(tr("Set up my profile")) }
                } else Text(tr("Sign in to get a profile."), color = Brand.Muted)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onTraining: () -> Unit,
    onNotifications: () -> Unit,
    onPrivacy: () -> Unit,
    onPro: () -> Unit,
    onLook: () -> Unit,
    onInvite: () -> Unit,
    onData: () -> Unit,
    onHelp: () -> Unit,
    onAccount: () -> Unit,
    onPlates: () -> Unit,
) {
    val load by vm.profile.collectAsStateWithLifecycle()
    val profile = (load as? ProfileLoad.Ready)?.profile
    val social by vm.socialProfile.collectAsStateWithLifecycle()
    val xp by vm.xpLevel.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    var showMine by remember { mutableStateOf<String?>(null) }
    showMine?.let { u -> UserPageDialog(vm, u, onOpenPrograms = {}, onGoToWorkout = {}, onDismiss = { showMine = null }) }
    // Load your profile here too, so You never stays empty until Community has been opened.
    LaunchedEffect(account != null) { if (account != null) vm.loadSocial() }
    val name = social?.displayName ?: profile?.displayName ?: account?.name ?: tr("You")
    val sub = listOfNotNull(social?.username?.let { "@$it" }, social?.let { if (it.public) tr("Public") else tr("Private") },
        if (pro) tr("Pro") else null, tr("Level {0}", xp.level)).joinToString(" · ")
    val theme = com.repwise.app.ui.theme.ThemePrefs
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) }
            Text(tr("Settings"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "tiles") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigTile(Icons.Filled.Tune, tr("Training"), profile?.let { listOf(it.goal.label, tr("{0} days", it.daysPerWeek)).joinToString(" · ") } ?: tr("Goal, days, equipment"), Modifier.weight(1f), onClick = onTraining)
                        BigTile(Icons.Filled.Brush, tr("Look and units"), listOf(when (theme.current) { com.repwise.app.ui.theme.AppTheme.SYSTEM -> tr("Follow phone"); com.repwise.app.ui.theme.AppTheme.LIGHT -> tr("Light"); else -> tr("Dark") }, com.repwise.app.engine.Units.label).joinToString(" · "), Modifier.weight(1f), onClick = onLook)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigTile(Icons.Filled.Star, tr("Pro and backup"), if (pro) tr("Pro is on") else tr("Free · see what Pro adds"), Modifier.weight(1f), onClick = onPro)
                        BigTile(Icons.Filled.Lock, tr("Privacy"), social?.let { if (it.public) tr("Public profile") else tr("Private profile") } ?: tr("Nothing shared"), Modifier.weight(1f), onClick = onPrivacy)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigTile(Icons.Filled.Notifications, tr("Notifications"), tr("Reminders and recap"), Modifier.weight(1f), onClick = onNotifications)
                        BigTile(Icons.Filled.FitnessCenter, tr("Plates"), tr("Your bar and plates"), Modifier.weight(1f), onClick = onPlates)
                    }
                }
            }
            item(key = "links") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(tr("Invite friends") to onInvite, tr("Your data") to onData, tr("Help") to onHelp, tr("Account") to onAccount).forEach { (t, f) ->
                        TextButton(onClick = f, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(t, color = Brand.Muted, style = MaterialTheme.typography.labelLarge) }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Privacy and safety

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(vm: MainViewModel, onBack: () -> Unit, onSetUpProfile: () -> Unit) {
    val social by vm.socialProfile.collectAsStateWithLifecycle()
    val blocked by vm.blockedUsers.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf<List<String>>(emptyList()) }
    var reload by remember { mutableStateOf(0) }
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    LaunchedEffect(reload) {
        vm.refreshFriends()
        vm.loadSocial()
        val r = vm.withAccount { IroncueApi.mutedList(it) }
        if (r is IroncueApi.Result.Ok) muted = r.value
    }
    fun save(p: IroncueApi.Profile) {
        if (busy) return
        busy = true; error = null
        scope.launch {
            val r = vm.withAccount { IroncueApi.setProfile(it, p) }
            busy = false
            if (r is IroncueApi.Result.Ok) { vm.setSocialProfile(r.value); vm.syncCommunity(force = true) } else error = tr("Couldn't save. Try again.")
        }
    }
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = { Text(tr("Privacy and safety")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val s = social
            if (account == null || s == null) {
                item {
                    Text(if (account == null) tr("Sign in to use Community. Until then nothing about you is shared.")
                         else tr("You don't have a public profile, so nothing about you is shared."), color = Brand.Muted)
                }
                if (account != null) item { Button(onClick = onSetUpProfile) { Text(tr("Set up a profile")) } }
                return@LazyColumn
            }
            item {
                Surface(shape = RoundedCornerShape(14.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                    Text(tr("Right now: {0}", listOf(if (s.public) tr("public profile") else tr("private profile"),
                        if (s.onBoards) tr("on boards") else tr("not on boards"), if (s.discoverable) tr("findable") else tr("not findable")).joinToString(" · ")),
                        Modifier.fillMaxWidth().padding(12.dp), color = Brand.BlueInk)
                }
            }
            item { Text(tr("PROFILE"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold) }
            item {
                PrivacyCard {
                    PrivacySwitch(tr("Public profile"), tr("Off hides your posts, likes and follows."), s.public, !busy) { save(s.copy(public = it)) }
                    PrivacySwitch(tr("Show up in search and suggestions"), tr("People can find you by name, program or gym."), s.discoverable, !busy && s.public) { save(s.copy(discoverable = it)) }
                    PrivacySwitch(tr("Show me on boards"), tr("Your rank appears on leaderboards."), s.onBoards, !busy && s.public) { save(s.copy(onBoards = it)) }
                    PrivacySwitch(tr("Let people copy my workouts"), tr("Shows Copy workout on your posts."), s.allowCopy, !busy && s.public) { save(s.copy(allowCopy = it)) }
                }
            }
            error?.let { e -> item { Text(e, color = Brand.Down) } }
            if (s.public) {
                item { Text(tr("WHO CAN"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold) }
                item { PrivacyCard { DuelSettingRows(vm) } }
                item {
                    // Who can comment: one setting for all your posts, old and new (Dec 14).
                    PrivacyCard {
                        Text(tr("Who can comment on your posts"), fontWeight = FontWeight.Bold)
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("everyone" to tr("Everyone"), "followers" to tr("Followers"), "close" to tr("Close friends"), "off" to tr("Off")).forEach { (k, l) ->
                                FilterChip(selected = s.commentsMode == k, enabled = !busy, onClick = { save(s.copy(commentsMode = k)) }, label = { Text(l) })
                            }
                        }
                        Text(tr("Applies to all your posts, old and new."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                }
            }
            // Who sees you training (your crew and people you both follow), alerts and close friends.
            if (account != null) item {
                PrivacyCard {
                    Column(Modifier.fillMaxWidth().clickable { vm.showFriends(true) }.heightIn(min = 48.dp)) {
                        Text(tr("Show when I'm training"), style = MaterialTheme.typography.titleSmall)
                        Text(when (fs.settings.visibility) { "nobody" -> tr("Nobody · only people you invite"); "close" -> tr("Close friends"); else -> tr("My crew + people I follow back") },
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                }
            }
            // People you said "No, and don't ask me again" to. They can still follow you and see your posts.
            if (account != null) {
                item { Text(tr("NOT ASKING ME TO TRAIN"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold) }
                item {
                    PrivacyCard {
                        if (fs.notAsking.isEmpty()) Text(tr("Nobody. When you say \"No, and don't ask me again\" to a request, they show up here."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                        fs.notAsking.forEach { n ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(n.name, style = MaterialTheme.typography.titleSmall)
                                    Text(tr("Since {0}", java.time.Instant.ofEpochMilli(n.since).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                                        .format(DateTimeFormatter.ofPattern("MMM d", Locale(com.repwise.app.engine.I18n.lang)))), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                                androidx.compose.material3.OutlinedButton(onClick = { vm.askAgain(n.userId) }) { Text(tr("Turn back on")) }
                            }
                        }
                    }
                }
                item { Text(tr("They can still follow you and see your posts. To stop everything, block them instead."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
            }
            item { Text(tr("BLOCKED AND MUTED"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold) }
            item {
                PrivacyCard {
                    if (blocked.isEmpty() && muted.isEmpty()) Text(tr("Nobody blocked or muted."), color = Brand.Muted)
                    blocked.forEach { u ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("@$u · " + tr("blocked"), Modifier.weight(1f))
                            TextButton(onClick = { scope.launch { vm.withAccount { IroncueApi.block(it, u, false) }; reload++ } }) { Text(tr("Unblock")) }
                        }
                    }
                    muted.forEach { u ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("@$u · " + tr("muted"), Modifier.weight(1f))
                            TextButton(onClick = { scope.launch { vm.withAccount { IroncueApi.mute(it, u, false) }; reload++ } }) { Text(tr("Unmute")) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun PrivacySwitch(title: String, sub: String, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) Brand.Ink else Brand.Muted)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        Switch(on, onChange, enabled = enabled)
    }
}

/** Notifications on their own page (from You). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(vm: MainViewModel, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = { Text(tr("Notifications")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            CommunityPushSettings(vm)
            NotificationSettingsContent()
        }
    }
}


/** "s•••••@gmail.com": enough to recognise, not enough to read over a shoulder. */
internal fun maskEmail(email: String): String {
    val at = email.indexOf('@')
    if (at <= 0) return "•••"
    return email.first() + "•••••" + email.substring(at)
}

// ------------------------------------------------------------------ tip of the week (one row on Home)

/**
 * The official weekly tip, remembered from the Following feed so Home can show it without its own feed.
 * Only the tip's number and time are kept; the text is in the app. Same as iOS TipCache.
 */
object TipCache {
    private const val PREFS = "tip_of_week"
    private const val WEEK = 7 * 86_400_000L

    fun save(context: android.content.Context, posts: List<IroncueApi.Post>) {
        val p = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putLong("checked", System.currentTimeMillis())
        val t = posts.firstOrNull { it.kind == "tip" && it.official }
        val id = t?.tip
        if (t != null && id != null && id in 1..com.repwise.app.engine.OfficialTips.COUNT) p.putInt("id", id).putLong("at", t.createdAt)
        p.apply()
    }

    /** This week's tip number, or null when there's none from the last 7 days. */
    fun current(context: android.content.Context): Int? {
        val p = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val id = p.getInt("id", 0)
        val at = p.getLong("at", 0)
        return if (id in 1..com.repwise.app.engine.OfficialTips.COUNT && System.currentTimeMillis() - at <= WEEK) id else null
    }

    /** At most once a day from Home (signed in only). */
    fun dueForCheck(context: android.content.Context): Boolean =
        System.currentTimeMillis() - context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getLong("checked", 0) > 86_400_000L
}

/** "💡 Tip of the week" as one row. Tap to read the whole tip (with the short safety note). */
@Composable
private fun TipRow(tip: Int) {
    var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = !open }, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
        modifier = Modifier.fillMaxWidth().semantics { stateDescription = if (open) tr("Shows less") else tr("Shows the whole tip") }) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text("💡", modifier = Modifier.padding(end = 10.dp).clearAndSetSemantics {})
                Column(Modifier.weight(1f)) {
                    Text(tr("TIP OF THE WEEK"), style = MaterialTheme.typography.labelSmall, color = Brand.Blue, fontWeight = FontWeight.Bold)
                    Text(com.repwise.app.engine.OfficialTips.text(tip) ?: "", style = MaterialTheme.typography.bodySmall,
                        maxLines = if (open) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
                }
                Text(if (open) "▴" else "▾", color = Brand.Muted)
            }
            if (open) Text(tr(com.repwise.app.engine.OfficialTips.DISCLAIMER), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
        }
    }
}


/** Pro ended while a Pro program was on (approved Dec 13): progress is kept; continue with Pro or pick a free program. */
@Composable
private fun ProgramPausedCard(vm: MainViewModel, onOpenPro: () -> Unit, onOpenPrograms: () -> Unit) {
    val pv by vm.programView.collectAsStateWithLifecycle()
    val v = pv ?: return
    if (!v.locked) return
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Program paused"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Brand.Blue)
            Text(tr("Your program is paused because Pro ended."), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(tr("{0}: your progress and history are kept.", v.program.name), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenPro, colors = ButtonDefaults.buttonColors(containerColor = Brand.Blue)) {
                    Text(if (v.progress.weeks != null) tr("Get Pro to continue from week {0}", v.progress.week) else tr("Get Pro to continue"))
                }
                OutlinedButton(onClick = onOpenPrograms) { Text(tr("Pick a free program")) }
            }
        }
    }
}


/** Phone notifications for community news: one switch per kind (saved on the server, which does the sending). */
@Composable
private fun CommunityPushSettings(vm: MainViewModel) {
    var prefs by remember { mutableStateOf<Map<String, Boolean>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { (vm.withAccount { IroncueApi.pushPrefs(it) } as? IroncueApi.Result.Ok)?.let { prefs = it.value } }
    val p = prefs ?: return
    fun set(k: String, on: Boolean) {
        prefs = p + (k to on); busy = true
        scope.launch {
            val r = vm.withAccount { IroncueApi.setPushPrefs(it, k, on) }
            if (r is IroncueApi.Result.Ok) prefs = r.value else prefs = p
            busy = false
        }
    }
    Text(tr("COMMUNITY"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Brand.Muted, modifier = Modifier.padding(bottom = 4.dp))
    PrivacySwitch(tr("Comments and replies"), tr("When someone comments on your workout or after you."), p["comments"] == true, !busy) { set("comments", it) }
    PrivacySwitch(tr("Reactions"), tr("When someone reacts to your workout."), p["reactions"] == true, !busy) { set("reactions", it) }
    PrivacySwitch(tr("New followers"), tr("When someone starts following you."), p["follows"] == true, !busy) { set("follows", it) }
    PrivacySwitch(tr("Training together"), tr("Invites and requests to train together."), p["invites"] == true, !busy) { set("invites", it) }
    PrivacySwitch(tr("Ironcue announcements"), tr("News from Ironcue."), p["announce"] == true, !busy) { set("announce", it) }
    PrivacySwitch(tr("Quiet hours"), tr("Hold community news from 22:00 to 07:00."), p["quiet"] == true, !busy) { set("quiet", it) }
    HorizontalDivider(color = Brand.Divider, modifier = Modifier.padding(vertical = 12.dp))
}

/** A small shortcut under Today's card. */
@Composable
private fun QuickChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = androidx.compose.foundation.shape.CircleShape, color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Row(Modifier.heightIn(min = 46.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = Brand.Link, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
