package com.repwise.app.ui

import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.ChatBubble
import com.repwise.app.ui.theme.brandPage
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Storage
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 0.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The Forge: your iron, shaped a little by every workout of the program.
            item(key = "forge") { Forge(vm, history.size, profile?.daysPerWeek ?: 3, profile?.goal) }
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
                    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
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
                            StepsLine()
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

/** The piece on Home: which one, and how far (0 to 12). */
internal fun forgeOf(pv: com.repwise.app.ProgramView?, workouts: Int, days: Int, goal: com.repwise.app.model.Goal? = null): Pair<com.repwise.app.engine.IronPiece, Int> {
    val part = if (pv != null) com.repwise.app.engine.Forge.part(pv.active.completed, pv.progress.daysPerWeek, pv.progress.weeks) else com.repwise.app.engine.Forge.part(workouts, days, null)
    return com.repwise.app.engine.IronPiece.of(pv?.program?.id, goal) to com.repwise.app.engine.Forge.stage(part)
}

@Composable
private fun Forge(vm: MainViewModel, workouts: Int, days: Int, goal: com.repwise.app.model.Goal?) {
    val pv by vm.programView.collectAsStateWithLifecycle()
    val (piece, stage) = forgeOf(pv, workouts, days, goal)
    val plan by vm.plan.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // When a workout changed the shape, the old one gives way to the new one, once.
    val from = remember(piece, stage) {
        val p = ctx.getSharedPreferences("display", android.content.Context.MODE_PRIVATE)
        val seen = p.getString("forgeSeen", null)?.split(":")
        p.edit().putString("forgeSeen", "${piece.key}:$stage").apply()
        seen?.takeIf { it.size == 2 && it[0] == piece.key }?.get(1)?.toIntOrNull()?.let { com.repwise.app.engine.Forge.turning(it) }?.takeIf { it < com.repwise.app.engine.Forge.turning(stage) }
    }
    val today = if (active == null) com.repwise.app.engine.TodayLift.kg(plan) else null
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        IronShow(IronAct.Yours(piece, stage), 250.dp, Modifier.fillMaxWidth().height(236.dp), spin = true, from = from)
        if (today != null && stage < com.repwise.app.engine.Forge.STAGES) {
            Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
                Small(tr("Today you lift about"))
                Text(java.text.NumberFormat.getIntegerInstance(Locale(com.repwise.app.engine.I18n.lang)).format(com.repwise.app.engine.TodayLift.round(Units.toDisplay(today))) + " " + Units.label,
                    style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = Brand.HotInk)
                com.repwise.app.engine.RealThing.text(today)?.let { Small(it) }
            }
            return@Column
        }
        val weeks = pv?.progress?.weeks
        Small(
            if (stage == 0) tr("Raw iron. Your first workout starts to shape it.") else if (stage >= com.repwise.app.engine.Forge.STAGES) tr("Finished. It's on your shelf.")
            else if (weeks != null) tr("Week {0} of {1} · every workout shapes it", pv!!.progress.week, weeks) else tr("Every workout shapes it"),
            Modifier.fillMaxWidth(), center = true,
        )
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
                            Box(Modifier.size(56.dp).semantics { contentDescription = item.exercise.name + ", " + setsLine(item) }, contentAlignment = Alignment.Center) {
                                ExerciseThumb(item.exercise.name, 56.dp)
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
        com.repwise.app.engine.CrewGoals.compute(ps.feed.map { com.repwise.app.engine.PairSession(it.userId, it.startedAt) }, crew.active.map { it.id }, crew.weeklyGoal, now, since = crew.createdAt)
    }
    val others = crew.active.filter { it.id != ps.myId }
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
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) { others.take(3).forEach { PersonAvatar(it.name, 34) } }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(when {
                    crew.paused(ps.myId) -> tr("You're paused in this crew")
                    crew.shrinkAt != null -> tr("Back to 3 people on {0}", shortDate(crew.shrinkAt))
                    else -> tr("{0} of {1} together this week", p.total, p.weeklyGoal)
                }, style = MaterialTheme.typography.bodySmall, color = if (crew.shrinkAt != null) Brand.Link else Brand.Muted)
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
    val programWeek by vm.programWeek.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val load by vm.profile.collectAsStateWithLifecycle()
    var browse by remember { mutableStateOf(false) }
    var days by remember { mutableStateOf(false) }
    var time by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf<com.repwise.app.data.ExerciseEntity?>(null) }
    Column(Modifier.fillMaxSize()) {
        Text(tr("Train"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp))
        LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "today") {
                val p = plan
                val pv = programView
                val running = active != null
                val rest = !running && (p?.items?.isEmpty() ?: true)
                // Today's workout on one card: which program, its exercises as pictures, how long you have, and Start.
                RedCard(hot = true) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                if (running) tr("IN PROGRESS") else pv?.takeIf { !it.locked && it.progress.weeks != null }?.let { tr("{0} · WEEK {1} OF {2}", it.program.name.uppercase(), it.progress.week, it.progress.weeks!!) } ?: tr("PICKED BY THE COACH"),
                                style = MaterialTheme.typography.labelMedium, color = Brand.Link, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                            )
                            if (!running && programWeek.any { it.state == com.repwise.app.engine.WeekDayEntry.State.LATER })
                                TextButton(onClick = { days = true }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text(tr("Change day"), fontWeight = FontWeight.Bold) }
                        }
                        Text(if (rest) (if (p == null) tr("Updating today's plan…") else tr("Rest day")) else active?.title ?: p?.title.orEmpty(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    if (!running && !rest && p != null) {
                        TrainPictures(p.items) { x -> page = exercises.firstOrNull { it.id == x.exercise.id } }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(if (p.items.size == 1) tr("1 exercise") else tr("{0} exercises", p.items.size), color = Brand.Muted, modifier = Modifier.weight(1f))
                            val about = tr("about {0} min", p.estimatedMinutes)
                            Surface(onClick = { time = true }, shape = RoundedCornerShape(50), color = Brand.Card, contentColor = Brand.Ink, border = BorderStroke(1.dp, Brand.Line),
                                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = about + ". " + tr("How long do you have?") }) {
                                Row(Modifier.heightIn(min = 46.dp).padding(start = 16.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr("{0} min", p.estimatedMinutes), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Icon(Icons.Filled.KeyboardArrowDown, null, tint = Brand.Muted)
                                }
                            }
                        }
                    }
                    if (!rest) Button(onClick = { if (running) onGoToWorkout() else vm.startPlannedWorkout(onGoToWorkout) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                        Text(if (running) tr("Resume workout") else tr("Start workout"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            // Everything else you can start or look up, one line each.
            item(key = "links") {
                val pv = programView
                Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column {
                        TrainLink(Icons.AutoMirrored.Filled.List, tr("My routines"), onOpenRoutines)
                        HorizontalDivider(color = Brand.Line, modifier = Modifier.padding(horizontal = 16.dp))
                        TrainLink(Icons.Filled.MenuBook, tr("Programs"), if (pv?.locked == true) onOpenPro else onOpenPrograms)
                        HorizontalDivider(color = Brand.Line, modifier = Modifier.padding(horizontal = 16.dp))
                        TrainLink(Icons.Filled.Search, tr("All exercises")) { browse = true }
                        if (active == null) {
                            HorizontalDivider(color = Brand.Line, modifier = Modifier.padding(horizontal = 16.dp))
                            TrainLink(Icons.Filled.Add, tr("Start an empty workout")) { vm.startEmptyWorkout(); onGoToWorkout() }
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                item(key = "recent-head") { Text(tr("RECENT"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
                history.take(2).forEach { h ->
                    item(key = "recent" + h.workout.id) {
                        Surface(onClick = { onOpenWorkout(h.workout.id) }, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
                            modifier = Modifier.semantics(mergeDescendants = true) {}) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                ExerciseThumb(h.exercises.firstOrNull() ?: h.workout.title, 40.dp)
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
    // This week's days: a later one can be done today instead (they swap places).
    if (days) PickSheet(tr("Which day?"), { days = false }) {
        programWeek.forEach { d ->
            val today = d.state == com.repwise.app.engine.WeekDayEntry.State.TODAY
            val done = d.state == com.repwise.app.engine.WeekDayEntry.State.DONE
            PickRow(d.day.title, if (done) tr("Done") else if (today) tr("Today") else tr("Later"), today, !done) { if (!today) vm.swapProgramDay(d.position); days = false }
        }
    }
    if (time) PickSheet(tr("How long do you have?"), { time = false }) {
        val now = (load as? ProfileLoad.Ready)?.profile?.sessionMinutes ?: 0
        listOf(30, 45, 60, 0).forEach { m -> PickRow(if (m == 0) tr("The full workout") else tr("{0} min", m), null, m == now) { vm.setSessionMinutes(m.takeIf { it > 0 }); time = false } }
    }
}

/** Up to four pictures; with more exercises, three and "+2". A picture opens how to do it. */
@Composable
private fun TrainPictures(items: List<com.repwise.app.engine.PlannedExercise>, onOpen: (com.repwise.app.engine.PlannedExercise) -> Unit) =
    androidx.compose.foundation.layout.BoxWithConstraints {
        val side = (maxWidth - 24.dp) / 4
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.take(if (items.size > 4) 3 else 4).forEach { x ->
                Box(Modifier.clip(RoundedCornerShape(side * 0.25f)).clickable(onClickLabel = tr("How to do it")) { onOpen(x) }.semantics { contentDescription = x.exercise.name }) { ExerciseThumb(x.exercise.name, side) }
            }
            if (items.size > 4) Surface(shape = RoundedCornerShape(side * 0.25f), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Box(Modifier.size(side), contentAlignment = Alignment.Center) { Text("+${items.size - 3}", style = com.repwise.app.ui.theme.numberStyle(26), color = Brand.Link) }
            }
        }
    }

@Composable
private fun TrainLink(icon: ImageVector, title: String, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(icon, null, tint = Brand.Link, modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Brand.Muted)
    }

/** A short list to pick one thing from. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PickSheet(title: String, onDismiss: () -> Unit, rows: @Composable () -> Unit) =
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Brand.Page) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            rows()
        }
    }

@Composable
private fun PickRow(title: String, note: String?, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) =
    Surface(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(16.dp), color = if (on) Brand.BlueSoft else Brand.Card, border = BorderStroke(1.dp, if (on) Brand.BlueBorder else Brand.Line),
        modifier = Modifier.semantics(mergeDescendants = true) { selected = on }) {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (enabled) Brand.Ink else Brand.Muted, modifier = Modifier.weight(1f))
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            if (on) Icon(Icons.Filled.Check, null, tint = Brand.Link, modifier = Modifier.padding(start = 8.dp))
        }
    }

// ------------------------------------------------------------------ You

/** You = your own profile, like a social profile: the bell and a gear for Settings sit in the top bar. */
@Composable
fun YouScreen(vm: MainViewModel, onProfile: () -> Unit, onSettings: () -> Unit, onBadges: () -> Unit = {}, onGoToWorkout: () -> Unit = {}) {
    var saved by remember { mutableStateOf(false) }
    if (saved) SavedPostsDialog(vm, onGoToWorkout = { saved = false; onGoToWorkout() }, onDismiss = { saved = false })
    val social by vm.socialProfile.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val profileLoad by vm.profile.collectAsStateWithLifecycle()
    LaunchedEffect(account != null) { if (account != null) vm.loadSocial() }
    val username = social?.username
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(username?.let { "@$it" } ?: tr("You"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (username != null) IconButton(onClick = { saved = true }) { Icon(Icons.Filled.BookmarkBorder, tr("Saved"), tint = Brand.Ink) }
            BellButton()
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, tr("Settings"), tint = Brand.Ink) }
        }
        if (username != null) {
            UserPageDialog(vm, username, onOpenPrograms = {}, onGoToWorkout = {}, onDismiss = {}, embedded = true, onEdit = onProfile, onBadges = onBadges)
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
                BadgeShelf(vm, onBadges)
            }
        }
    }
}

// ------------------------------------------------------------------ Privacy and safety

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
    Surface(onClick = { open = !open }, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
        modifier = Modifier.fillMaxWidth().semantics { stateDescription = if (open) tr("Shows less") else tr("Shows the whole tip") }) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text("💡", modifier = Modifier.padding(end = 10.dp).clearAndSetSemantics {})
                Column(Modifier.weight(1f)) {
                    Text(tr("TIP OF THE WEEK"), style = MaterialTheme.typography.labelSmall, color = Brand.Link, fontWeight = FontWeight.Bold)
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
            Text(tr("Program paused"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Brand.Link)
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
internal fun CommunityPushSettings(vm: MainViewModel) {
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
    NotifyHead(tr("FROM PEOPLE"))
    NotifyCard {
    ToggleRow(tr("Comments and replies"), tr("When someone comments on your workout or after you."), p["comments"] == true, androidx.compose.material.icons.Icons.Filled.ChatBubble) { if (!busy) set("comments", it) }
    ToggleRow(tr("Reactions"), tr("When someone reacts to your workout."), p["reactions"] == true, androidx.compose.material.icons.Icons.Filled.ThumbUp) { if (!busy) set("reactions", it) }
    ToggleRow(tr("New followers"), tr("When someone starts following you."), p["follows"] == true, androidx.compose.material.icons.Icons.Filled.PersonAdd) { if (!busy) set("follows", it) }
    ToggleRow(tr("Training together"), tr("Invites and requests to train together."), p["invites"] == true, androidx.compose.material.icons.Icons.Filled.Group) { if (!busy) set("invites", it) }
    ToggleRow(tr("Ironcue announcements"), tr("News from Ironcue."), p["announce"] == true, androidx.compose.material.icons.Icons.Filled.Campaign) { if (!busy) set("announce", it) }
    ToggleRow(tr("Quiet hours"), tr("Hold community news from 22:00 to 07:00."), p["quiet"] == true, androidx.compose.material.icons.Icons.Filled.Bedtime) { if (!busy) set("quiet", it) }
    }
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
