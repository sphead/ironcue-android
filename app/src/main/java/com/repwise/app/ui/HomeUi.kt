package com.repwise.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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

private val TodayGradient = GBrush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF1E3A8A)))

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onGoToWorkout: () -> Unit,
    onOpenPlan: () -> Unit,
    onOpenYou: () -> Unit,
    onOpenCommunity: () -> Unit,
) {
    val load by vm.profile.collectAsStateWithLifecycle()
    val profile = (load as? ProfileLoad.Ready)?.profile
    val plan by vm.plan.collectAsStateWithLifecycle()
    val programView by vm.programView.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val weekGoal by vm.weekGoal.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val clearanceAdvised by vm.clearanceAdvised.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var askReminders by remember { mutableStateOf(!com.repwise.app.notify.Notifier.settings(context).asked) }
    val shareChoice by com.repwise.app.telemetry.Telemetry.choice.collectAsStateWithLifecycle()
    val first = profile?.displayName?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    val hello = when (LocalTime.now().hour) { in 0..11 -> tr("Good morning"); in 12..17 -> tr("Good afternoon"); else -> tr("Good evening") }

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (first == null) hello else tr("Hi {0}", first), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                val day = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE", Locale(com.repwise.app.engine.I18n.lang)))
                    .replaceFirstChar { it.titlecase() }
                Text(listOfNotNull(day, weekGoal?.let { tr("{0} of {1} this week", it.workouts, it.target) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            IconButton(onClick = onOpenYou) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(20.dp)).background(Brand.Blue), contentAlignment = Alignment.Center) {
                    Text((first ?: "?").take(1).uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (clearanceAdvised) item {
                Surface(shape = RoundedCornerShape(14.dp), color = Brand.PainBg) {
                    Text(tr("Reminder: your health check suggested talking to a doctor before training hard. ") +
                        tr("Until you have, keep the effort light and stop if you feel unwell."), Modifier.padding(12.dp), color = Brand.PainInk)
                }
            }
            item(key = "today") {
                val p = plan
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(TodayGradient)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val label = when {
                            active != null -> tr("IN PROGRESS")
                            programView != null && programView?.locked == false && programView?.progress?.weeks != null ->
                                tr("{0} · WEEK {1} OF {2}", programView!!.program.name.uppercase(), programView!!.progress.week, programView!!.progress.weeks)
                            else -> tr("TODAY")
                        }
                        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFFC3D4FF))
                        if (p == null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                Text(tr("Updating today's plan…"), color = Color(0xFFDCE6FF))
                            }
                        } else {
                            Text(if (p.items.isEmpty()) tr("Rest day") else p.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            if (p.items.isNotEmpty()) {
                                val lead = p.items.first()
                                val next = lead.sets.firstOrNull()?.let { s -> s.weightKg?.takeIf { it > 0 }?.let { tr("{0} {1} × {2} next", lead.exercise.name, Units.w(it), s.reps) } }
                                Text(listOfNotNull(
                                    if (p.items.size == 1) tr("1 exercise") else tr("{0} exercises", p.items.size),
                                    tr("about {0} min", p.estimatedMinutes), next,
                                ).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFDCE6FF))
                            }
                        }
                        Button(
                            onClick = { if (active != null) onGoToWorkout() else vm.startPlannedWorkout(onGoToWorkout) },
                            enabled = active != null || (p?.items?.isNotEmpty() == true),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1E3A8A),
                                disabledContainerColor = Color.White.copy(alpha = 0.35f), disabledContentColor = Color(0xFF1E3A8A)),
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(54.dp),
                        ) { Text(if (active != null) tr("Resume workout") else tr("Start workout"), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium) }
                        TextButton(onClick = onOpenPlan, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 44.dp)) {
                            Text(tr("See the plan · change or swap"), color = Color(0xFFDCE6FF), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item(key = "week") {
                Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Box(Modifier.padding(14.dp)) {
                        val strip = remember(history) { com.repwise.app.engine.WeekStrip.compute(history.map { it.workout.startedAt }, System.currentTimeMillis()) }
                        WeekStripRow(strip, null)
                    }
                }
            }
            item(key = "for-you") { Text(tr("FOR YOU"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold) }
            item(key = "now") { TrainingNowStrip(vm, onAdd = onOpenCommunity, onGoToWorkout = onGoToWorkout) }
            item(key = "first-week") { FirstWeekCard(vm) }
            weekGoal?.takeIf { !it.done && it.workouts > 0 }?.let { g ->
                item(key = "goal") {
                    val left = g.target - g.workouts
                    HomeNudge(Icons.Filled.Star, if (left == 1) tr("1 workout to finish the week") else tr("{0} workouts to finish the week", left),
                        streak?.weeks?.takeIf { it > 0 }?.let { tr("Keeps your {0}-week streak", it) } ?: tr("Hit your weekly goal"))
                }
            }
            if (askReminders && active == null) item(key = "reminders") { ReminderInviteCard(profile?.daysPerWeek) { askReminders = false } }
            else if (shareChoice == null && active == null) item(key = "share-usage") { ShareUsageCard() }
        }
    }
}

@Composable
private fun HomeNudge(icon: ImageVector, title: String, sub: String) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A2312)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color(0xFFF5B83D), modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
    }
}

// ------------------------------------------------------------------ Train

@Composable
fun TrainScreen(
    vm: MainViewModel,
    onGoToWorkout: () -> Unit,
    onOpenPrograms: () -> Unit,
    onOpenRoutines: () -> Unit,
    onOpenPro: () -> Unit,
) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val programView by vm.programView.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val names = remember(exercises) { exercises.associate { it.id to it.name } }
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        Text(tr("Train"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp))
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (active != null) item {
                Button(onClick = onGoToWorkout, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    Text(tr("Resume workout"), fontWeight = FontWeight.ExtraBold)
                }
            }
            item(key = "today") {
                val p = plan
                val pv = programView
                Surface(shape = RoundedCornerShape(20.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (pv != null && !pv.locked) tr("FROM YOUR PROGRAM · {0}", pv.program.name.uppercase()) else tr("PICKED BY THE COACH"),
                                style = MaterialTheme.typography.labelSmall, color = Brand.BlueInk, fontWeight = FontWeight.Bold)
                            Text(tr("Start today's workout"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text(listOfNotNull(p?.title, pv?.takeIf { !it.locked && it.progress.weeks != null }?.let { tr("week {0} of {1}", it.progress.week, it.progress.weeks!!) }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
                        }
                        Button(onClick = { vm.startPlannedWorkout(onGoToWorkout) }, enabled = active == null && p?.items?.isNotEmpty() == true,
                            shape = RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Start")) }
                    }
                }
            }
            item(key = "empty") {
                TrainRow(Icons.Filled.Add, tr("Start empty"), tr("Add exercises as you go"), enabled = active == null) {
                    vm.startEmptyWorkout(); onGoToWorkout()
                }
            }
            item(key = "pick") {
                TrainRow(Icons.AutoMirrored.Filled.List, tr("Pick a routine"), if (routines.isEmpty()) tr("Make your own list of exercises") else tr("{0} saved routines", routines.size), onClick = onOpenRoutines)
            }
            if (routines.isNotEmpty()) {
                item(key = "routines-head") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("MY ROUTINES"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = onOpenRoutines) { Text(tr("See all")) }
                    }
                }
                routines.take(3).forEach { r ->
                    item(key = "r" + r.id) {
                        Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
                                    Text(r.name.take(1).uppercase(), color = Brand.BlueInk, fontWeight = FontWeight.ExtraBold)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(r.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(r.items.mapNotNull { names[it.exerciseId] }.take(3).joinToString(" · ") + if (r.items.size > 3) " · " + tr("{0} more", r.items.size - 3) else "",
                                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(onClick = { vm.startRoutine(r, onGoToWorkout) }, enabled = active == null) { Text(tr("Start")) }
                            }
                        }
                    }
                }
            }
            item(key = "programs-head") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("PROGRAMS"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onOpenPrograms) { Text(tr("Browse")) }
                }
            }
            item(key = "program") {
                val pv = programView
                TrainRow(Icons.Filled.Tune, pv?.program?.name ?: tr("No program yet"),
                    when {
                        pv == null -> tr("Pick one, or let the coach choose each day")
                        pv.locked -> tr("Part of Pro")
                        pv.progress.weeks != null -> tr("Active · week {0} of {1}", pv.progress.week, pv.progress.weeks!!)
                        else -> tr("Active")
                    }, onClick = if (pv?.locked == true) onOpenPro else onOpenPrograms)
            }
        }
    }
}

@Composable
private fun TrainRow(icon: ImageVector, title: String, sub: String, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Brand.BlueInk, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (enabled) Brand.Ink else Brand.Muted)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Muted)
        }
    }
}

// ------------------------------------------------------------------ You

private data class YouRow(val icon: ImageVector, val title: String, val sub: String, val keywords: String, val onClick: () -> Unit)

@Composable
fun YouScreen(
    vm: MainViewModel,
    onProfile: () -> Unit,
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
    var query by remember { mutableStateOf("") }
    val privacyLine = social?.let { s ->
        listOf(if (s.public) tr("Public") else tr("Private"), if (s.onBoards) tr("on boards") else tr("not on boards"),
            if (s.discoverable) tr("findable") else tr("not findable")).joinToString(" · ")
    } ?: tr("No public profile")
    val rows = listOf(
        YouRow(Icons.Filled.Person, tr("Profile"), tr("Name, username, gym"), "name username gym photo profile", onProfile),
        YouRow(Icons.Filled.Tune, tr("Training"), tr("Goal, days, experience, equipment"), "goal days experience equipment training rest", onTraining),
        YouRow(Icons.Filled.FitnessCenter, tr("Plate calculator"), tr("Your bar and plates"), "plates plate calculator bar barbell", onPlates),
        YouRow(Icons.Filled.Notifications, tr("Notifications"), tr("Reminders, Sunday recap, friends"), "notifications reminders recap push", onNotifications),
        YouRow(Icons.Filled.Lock, tr("Privacy and safety"), privacyLine, "privacy safety public boards block mute duel comment", onPrivacy),
        YouRow(Icons.Filled.Star, tr("Pro and backup"), if (pro) tr("Pro is on") else tr("Free · see what Pro adds"), "pro subscription backup restore purchases", onPro),
        YouRow(Icons.Filled.Brush, tr("Look and units"), tr("Light or dark, colour, app icon, kg or lb"), "theme dark light colour color icon units kg lb", onLook),
        YouRow(Icons.Filled.PersonAdd, tr("Invite friends"), tr("Get Pro days for each friend"), "invite friends referral", onInvite),
        YouRow(Icons.Filled.Download, tr("Your data"), tr("Export, import, Health app, health check"), "export import csv health connect data health check share usage", onData),
        YouRow(Icons.Filled.Info, tr("Help and legal"), tr("Help, contact, terms, privacy"), "help support faq contact email legal terms privacy safety licence version", onHelp),
        YouRow(Icons.Filled.Settings, tr("Account"), account?.email?.let { maskEmail(it) } ?: tr("Not signed in"), "account email sign in sign out delete account", onAccount),
    )
    val q = query.trim().lowercase()
    val shown = if (q.isEmpty()) rows else rows.filter { (it.title + " " + it.sub + " " + it.keywords).lowercase().contains(q) }
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        Text(tr("You"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 6.dp))
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "search") {
                OutlinedTextField(query, { query = it.take(40) }, singleLine = true, placeholder = { Text(tr("Search settings")) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }, modifier = Modifier.fillMaxWidth())
            }
            item(key = "me") {
                val name = social?.displayName ?: profile?.displayName ?: account?.name ?: tr("You")
                Surface(onClick = onProfile, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PersonAvatar(name, 52)
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(listOfNotNull(social?.username?.let { "@$it" }, tr("Level {0}", xp.level)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        if (pro) Surface(shape = RoundedCornerShape(8.dp), color = Brand.Blue) {
                            Text(tr("PRO"), Modifier.padding(horizontal = 8.dp, vertical = 3.dp), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
            if (shown.isEmpty()) item { Text(tr("Nothing matches."), color = Brand.Muted) }
            shown.forEach { r -> item(key = r.title) { TrainRow(r.icon, r.title, r.sub, onClick = r.onClick) } }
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
    LaunchedEffect(reload) {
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
                    Text(tr("You choose who can comment each time you post. You can change it later from the post's menu."),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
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
fun NotificationsScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = { Text(tr("Notifications")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { NotificationSettingsContent() }
    }
}


/** "s•••••@gmail.com": enough to recognise, not enough to read over a shoulder. */
internal fun maskEmail(email: String): String {
    val at = email.indexOf('@')
    if (at <= 0) return "•••"
    return email.first() + "•••••" + email.substring(at)
}
