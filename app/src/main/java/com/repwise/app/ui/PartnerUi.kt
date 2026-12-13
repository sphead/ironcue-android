package com.repwise.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.CrewGoals
import com.repwise.app.engine.FairFight
import com.repwise.app.engine.FairScore
import com.repwise.app.engine.LiveMark
import com.repwise.app.engine.LiveProgress
import com.repwise.app.engine.LiveSetDone
import com.repwise.app.engine.LiveTracker
import com.repwise.app.engine.PairSession
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.partner.LiveState
import com.repwise.app.partner.PartnerManager
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Focus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.automirrored.filled.ArrowBack

/** Everyone else in the live session (crew mates, plus anyone who has sent something), with where they are. */
fun crewLive(live: LiveState, crew: IroncueApi.Crew?, me: String?, now: Long = System.currentTimeMillis()): List<Pair<LiveProgress, Boolean>> {
    val ids = ((if (live.friend) emptyList() else crew?.others(me)?.map { it.id }.orEmpty()) + live.events.map { it.userId } + live.online).filter { it.isNotBlank() && it != me }.distinct()
    val marks = live.events.map { LiveMark(it.type, it.userId, it.name, it.at, it.exercise, it.set, it.weightKg, it.reps, it.seconds) }
    val plan = live.session.plan.map { it.exercise to it.sets }
    return ids.map { id ->
        val name = crew?.members?.firstOrNull { it.id == id }?.name
            ?: live.events.lastOrNull { it.userId == id && it.name.isNotBlank() }?.name
            ?: live.session.hostName.takeIf { id == live.session.hostId && it.isNotBlank() }
            ?: if (live.friend) tr("Friend") else tr("Partner")
        LiveTracker.progress(marks, id, name, plan, now) to (id in live.online)
    }.filter { (p, online) -> online || p.setsDone > 0 || p.finished }
}

private fun loadText(s: LiveSetDone) = if (s.weightKg > 0) "${Units.w(s.weightKg)} × ${s.reps}" else tr("{0} reps", s.reps)

/** "Bench press · set 3 of 4" */
private fun whereText(p: LiveProgress): String {
    val ex = p.current?.let { tr(it) } ?: return tr("Getting started")
    val next = p.currentDone + 1
    return when {
        p.currentOf != null && p.currentDone >= p.currentOf -> tr("{0} · done", ex)
        p.currentOf != null -> tr("{0} · set {1} of {2}", ex, next, p.currentOf)
        else -> tr("{0} · set {1}", ex, next)
    }
}

/** Strip at the top of the live workout while training together. Tap someone to see their whole workout. */
@Composable
fun LiveStrip(vm: MainViewModel) {
    val live by vm.liveState.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val l = live ?: return
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(l.events.size) { while (true) { kotlinx.coroutines.delay(1000); tick++ } }
    val others = remember(l, tick, ps.crew) { crewLive(l, ps.crew, ps.myId) }
    var open by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }

    Surface(shape = RoundedCornerShape(18.dp), color = Focus.Card, border = BorderStroke(1.dp, Focus.Border)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Collapsed: one line ("Priya · Squat · set 3 of 4"). Tap to see everyone, reactions and Leave.
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded }.semantics {
                    contentDescription = if (expanded) tr("Hide training together") else tr("Show training together")
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    when {
                        !l.connected -> tr("Reconnecting…")
                        others.isEmpty() && l.friend -> tr("Waiting for your friend to join")
                        others.isEmpty() -> tr("Waiting for {0} to join", ps.crew?.othersLabel(ps.myId)?.ifBlank { null } ?: tr("your crew"))
                        !expanded -> others.joinToString("  ·  ") { (p, _) ->
                            p.name + " · " + when {
                                p.finished -> tr("finished")
                                p.restLeft != null -> tr("resting {0}", fmtSeconds(p.restLeft))
                                else -> whereText(p)
                            }
                        }
                        else -> tr("Training together")
                    },
                    color = Focus.Text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null, tint = Focus.Muted,
                )
            }
            if (!expanded) return@Column
            others.forEach { (p, online) ->
                Surface(
                    onClick = { open = p.userId }, shape = RoundedCornerShape(12.dp), color = Focus.Control,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = tr("See {0}'s workout", p.name) },
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(if (online) Focus.Done else Focus.Muted))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, color = Focus.Text, style = MaterialTheme.typography.titleSmall)
                            Text(if (p.finished) tr("Finished · {0} sets", p.setsDone) else whereText(p), color = Focus.Text, style = MaterialTheme.typography.bodyMedium)
                            when {
                                p.restLeft != null -> Text(tr("Resting · {0}", fmtSeconds(p.restLeft)), color = Focus.Accent, style = MaterialTheme.typography.bodySmall)
                                p.last != null -> Text(tr("Last set: {0}", loadText(p.last)), color = Focus.Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text("›", color = Focus.Muted, fontSize = 22.sp)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("🔥", "💪", "👏", "🎉").forEach { e ->
                    Surface(
                        onClick = { vm.cheer(e) }, shape = RoundedCornerShape(12.dp), color = Focus.Control,
                        modifier = Modifier.heightIn(min = 44.dp).semantics { contentDescription = tr("Send {0}", e) },
                    ) { Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) } }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { vm.leaveLive() }) { Text(tr("Leave"), color = Focus.Muted) }
            }
        }
    }
    open?.let { id ->
        val p = others.firstOrNull { it.first.userId == id }?.first
        if (p == null) open = null else LiveDetailSheet(p, l.events, ps.myId, onReact = { e, ex, set -> vm.react(e, p.userId, ex, set) }) { open = null }
    }
}

/** Someone's whole session: every exercise, each set done (weight × reps), and what's left. Tap a set to react to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveDetailSheet(
    p: LiveProgress, events: List<com.repwise.app.partner.LiveEvent>, myId: String?,
    onReact: (emoji: String, exercise: String, set: Int?) -> Unit, onClose: () -> Unit,
) {
    var picking by remember { mutableStateOf<Pair<String, Int?>?>(null) }
    // Reactions already sent to this person, per exercise#set.
    val reactions = events.filter { it.type == "cheer" && it.to == p.userId && it.exercise != null }
        .groupBy { "${it.exercise}#${it.set ?: 0}" }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tr("{0}'s workout", p.name), style = MaterialTheme.typography.titleLarge)
            Text(
                when {
                    p.finished -> tr("Finished · {0} sets", p.setsDone)
                    p.restLeft != null -> whereText(p) + " · " + tr("Resting · {0}", fmtSeconds(p.restLeft))
                    else -> whereText(p)
                },
                color = Brand.BlueInk, style = MaterialTheme.typography.bodyLarge,
            )
            Text(tr("Tap a set to react to it."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            p.exercises.forEach { ex ->
                val isCurrent = ex.name == p.current && !p.finished
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurrent) Brand.BlueSoft else Brand.Card,
                    border = BorderStroke(1.dp, if (isCurrent) Brand.BlueBorder else Brand.Line),
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (if (ex.complete) "✓ " else "") + tr(ex.name),
                                style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                                color = if (ex.complete) Brand.Up else Brand.Ink,
                            )
                            Text(
                                ex.planned?.let { tr("{0}/{1} sets", ex.done.size, it) } ?: tr("{0} sets", ex.done.size),
                                color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (ex.done.isEmpty()) Text(if (isCurrent) tr("Up now") else tr("Not started"), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                        ex.done.forEach { s ->
                            val key = ex.name to (s.set as Int?)
                            Surface(
                                onClick = { picking = if (picking == key) null else key },
                                shape = RoundedCornerShape(10.dp), color = Color.Transparent,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                            ) {
                                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr("Set {0}: {1}", s.set, loadText(s)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    reactions["${ex.name}#${s.set}"]?.let { list ->
                                        Text(list.mapNotNull { it.emoji }.takeLast(4).joinToString(""), fontSize = 16.sp)
                                    }
                                }
                            }
                            if (picking == key) ReactionBar { e -> onReact(e, ex.name, s.set); picking = null }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReactionBar(onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PartnerManager.REACTIONS.forEach { e ->
            Surface(
                onClick = { onPick(e) }, shape = CircleShape, color = Brand.BlueSoft,
                modifier = Modifier.size(44.dp).semantics { contentDescription = tr("React with {0}", e) },
            ) { Box(contentAlignment = Alignment.Center) { Text(e, fontSize = 22.sp) } }
        }
    }
}

/** Emojis from the crew float up the screen; a banner says who reacted to what. */
@Composable
fun LiveReactionsOverlay(vm: MainViewModel) {
    val live by vm.liveState.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val l = live ?: return
    data class Floater(val id: Long, val emoji: String, val x: Float, val delayMs: Int, val drift: Float)
    val floaters = remember { androidx.compose.runtime.mutableStateListOf<Floater>() }
    var banner by remember { mutableStateOf<String?>(null) }
    var seenUntil by remember(l.session.id) { mutableStateOf(System.currentTimeMillis()) }
    val newest = l.events.lastOrNull { it.type == "cheer" }
    LaunchedEffect(newest?.at, newest?.userId) {
        val fresh = l.events.filter { it.type == "cheer" && it.at > seenUntil && it.userId != ps.myId }
        seenUntil = maxOf(seenUntil, newest?.at ?: 0)
        fresh.takeLast(3).forEach { e ->
            val emoji = e.emoji ?: return@forEach
            val base = System.nanoTime()
            repeat(7) { i ->
                floaters += Floater(base + i, emoji, 0.15f + kotlin.random.Random.nextFloat() * 0.7f, i * 90, kotlin.random.Random.nextFloat() * 60f - 30f)
            }
            banner = when {
                e.to == ps.myId && e.exercise != null && e.set != null -> tr("{0} {1} your {2}, set {3}", e.name, emoji, tr(e.exercise), e.set)
                e.to == ps.myId && e.exercise != null -> tr("{0} {1} your {2}", e.name, emoji, tr(e.exercise))
                e.to != null -> null      // a reaction to someone else: just the floating emoji
                else -> tr("{0} sent {1}", e.name, emoji)
            } ?: banner
        }
        if (fresh.isNotEmpty()) {
            kotlinx.coroutines.delay(2600)
            banner = null
        }
    }
    Box(Modifier.fillMaxSize()) {
        floaters.forEach { f ->
            key(f.id) {
                val progress = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(f.delayMs.toLong())
                    progress.animateTo(1f, androidx.compose.animation.core.tween(2200, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                    floaters.remove(f)
                }
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                    val v = progress.value
                    Text(
                        f.emoji,
                        fontSize = (28 + 14 * kotlin.math.sin(v * Math.PI).toFloat()).sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 90.dp)
                            .offset(x = maxWidth * f.x + (f.drift * v).dp, y = -(maxHeight * 0.6f * v))
                            .graphicsLayer { alpha = if (v < 0.75f) 1f else (1f - v) * 4f },
                    )
                }
            }
        }
        banner?.let {
            Surface(
                shape = RoundedCornerShape(20.dp), color = Brand.Ink.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp, start = 24.dp, end = 24.dp),
            ) { Text(it, color = Color.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) }
        }
    }
}

private fun fmtSeconds(s: Int) = "%d:%02d".format(s / 60, s % 60)

/** Shown when someone in your crew has started a session you haven't joined. */
@Composable
fun JoinLiveCard(vm: MainViewModel, onJoined: () -> Unit, dark: Boolean = false) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val live by vm.liveState.collectAsStateWithLifecycle()
    val s = ps.liveAvailable ?: return
    if (live?.session?.id == s.id) return
    val fromOther = s.hostId != ps.myId
    var joining by remember { mutableStateOf(false) }
    if (joining) JoinFriendScreen(vm, s, workoutRunning = vm.activeWorkout.value != null, onDismiss = { joining = false }, onJoined = onJoined, crew = true)
    Surface(shape = RoundedCornerShape(18.dp), color = if (dark) Focus.Card else Brand.BlueSoft, border = BorderStroke(1.dp, if (dark) Focus.Border else Brand.BlueBorder)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (fromOther) tr("{0} started training together", s.hostName.ifBlank { tr("Your partner") })
                else tr("Your train-together session is open"),
                style = MaterialTheme.typography.titleMedium, color = if (dark) Focus.Text else Brand.BlueInk,
            )
            if (s.plan.isNotEmpty()) {
                Text(s.plan.joinToString(" · ") { tr(it.exercise) }, style = MaterialTheme.typography.bodySmall, color = if (dark) Focus.Muted else Brand.Muted, maxLines = 2)
            }
            // Pick which workout: theirs, your plan, a routine, empty (or keep / add to the one you have open).
            Button(onClick = {
                if (fromOther) joining = true
                else vm.joinTrainTogether(s, if (vm.activeWorkout.value == null) MainViewModel.JoinChoice.Plan else MainViewModel.JoinChoice.Keep, onJoined)
            }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (fromOther) tr("Join {0}", s.hostName.ifBlank { tr("your partner") }) else tr("Rejoin"))
            }
        }
    }
}

/** The Together tab: your training partner or crew, in one place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TogetherScreen(vm: MainViewModel, onSignIn: () -> Unit, onGoToWorkout: () -> Unit, onPro: () -> Unit, onOpenPrograms: () -> Unit = {}, embedded: Boolean = false) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val live by vm.liveState.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val authMessage by vm.authMessage.collectAsStateWithLifecycle()
    val signingIn by vm.signingIn.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshPartner() }
    var confirmLeave by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<IroncueApi.Member?>(null) }
    // The crew page has two sub-pages: Manage crew and Plan together.
    var page by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("main") }
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    androidx.activity.compose.BackHandler(enabled = page != "main") { page = "main" }
    ps.crew?.takeIf { ps.justJoined }?.let { c ->
        CrewWelcomeDialog(
            crew = c, myId = ps.myId, share = ps.shareSummaries,
            onShare = { vm.setShareSummaries(it) },
            onStart = { vm.dismissCrewWelcome(); onGoToWorkout() },
            onDismiss = { vm.dismissCrewWelcome() },
        )
    }
    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        if (!embedded) TopAppBar(title = { Text(tr("Together")) }, windowInsets = WindowInsets(0, 0, 0, 0))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ps.message?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodyMedium) }
            val crew = ps.crew
            when {
                !ps.signedIn -> Card {
                    Text(tr("Train together"), style = MaterialTheme.typography.titleLarge)
                    Text(tr("Train with your partner or a small crew. See each other's workouts, share a weekly goal, and train together live, each with your own weights."), color = Brand.Muted)
                    Button(onClick = onSignIn, enabled = !signingIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(if (signingIn) tr("Signing in…") else tr("Sign in with Google"))
                    }
                    authMessage?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
                    ps.pendingCode?.let { Text(tr("Sign in to join the crew you were invited to."), color = Brand.BlueInk, style = MaterialTheme.typography.bodySmall) }
                }
                else -> {
                    if (crew == null || fs.trainingNow.isNotEmpty()) FriendsNowCard(vm, onOpen = { vm.showFriends(true) })
                    ps.pendingCode?.let { code -> PendingJoinCard(vm, code, ps.busy, inCrew = crew != null) }
                    if (crew == null) {
                        StartCard(vm, ps, pro, onPro)
                    } else if (page == "manage") {
                        SubPageTitle(tr("Manage crew")) { page = "main" }
                        MembersCard(ps, crew, pro, onPro, onRemove = { removing = it }, onInvite = { vm.createCrewInvite() })
                        if (ps.invite != null && ps.hasRoom) InviteCard(ps.invite!!, onNewLink = { vm.createCrewInvite(fresh = true) }, busy = ps.busy)
                        Card {
                            Text(tr("Together"), style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tr("Weekly goal"), style = MaterialTheme.typography.bodyLarge)
                                    Text(tr("{0} sessions a week together", crew.weeklyGoal), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                                }
                                OutlinedButton(onClick = { vm.setCrewGoal(crew.weeklyGoal - 1) }, enabled = crew.weeklyGoal > 1, modifier = Modifier.size(44.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("−") }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(onClick = { vm.setCrewGoal(crew.weeklyGoal + 1) }, enabled = crew.weeklyGoal < 42, modifier = Modifier.size(44.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("+") }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("Share my workouts with the crew"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                androidx.compose.material3.Switch(checked = ps.shareSummaries, onCheckedChange = { vm.setShareSummaries(it) })
                            }
                            Row(Modifier.fillMaxWidth().clickable { page = "plan" }.heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tr("Plan together"), style = MaterialTheme.typography.bodyLarge)
                                    Text(com.repwise.app.engine.ProgramCatalog.byId(crew.program?.id)?.name ?: tr("None yet"), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("›", color = Brand.Muted, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        FriendsNowCard(vm, onOpen = { vm.showFriends(true) })
                        Card {
                            Text(tr("Leave"), style = MaterialTheme.typography.titleMedium)
                            Column(Modifier.fillMaxWidth().clickable { confirmLeave = true }.heightIn(min = 44.dp)) {
                                Text(if (crew.members.size <= 2) tr("Unlink {0}", crew.othersLabel(ps.myId)) else tr("Leave the crew"), color = Brand.Down, style = MaterialTheme.typography.bodyLarge)
                                Text(tr("Everyone keeps their own workouts"), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else if (page == "plan") {
                        SubPageTitle(tr("Plan together")) { page = "main" }
                        CrewProgramCard(vm, crew, ps.myId, ps.busy, onOpenPrograms)
                    } else {
                        CrewTitleRow(crew, ps.myId) { page = "manage" }
                        // Only while someone in the crew is training (starting a session is on Home).
                        JoinLiveCard(vm, onJoined = onGoToWorkout)
                        if (live != null && active == null) {
                            // In a session without a workout (it was discarded or finished): leave, so a new one can start.
                            Card {
                                Text(tr("You're still in the train-together session, but your workout has ended."), style = MaterialTheme.typography.titleMedium)
                                Button(onClick = { vm.leaveLive() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Leave the session")) }
                            }
                        } else if (live != null) {
                            Card {
                                Text(tr("You're training together now."), style = MaterialTheme.typography.titleMedium)
                                Button(onClick = onGoToWorkout, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Back to the workout")) }
                            }
                        }
                        val mine by vm.programView.collectAsStateWithLifecycle()
                        CrewHeroCard(crew, ps.myId, ps.feed, next = mine?.progress?.day?.title)
                        CrewPlanRow(crew, mine) { page = "plan" }
                        LeaderboardCard(vm, crew, ps.myId, ps.scores)
                        if (crew.sync != null && crew.program == null) SyncCard(vm, crew, ps.myId, ps.busy)
                        Card {
                            Text(tr("Recent"), style = MaterialTheme.typography.titleMedium)
                            val items = ps.feed.take(8)
                            if (items.isEmpty()) Text(tr("Nothing yet. Workouts show here once they finish one."), color = Brand.Muted)
                            items.forEach { item -> CrewRecentRow(item, crew, ps.myId) }
                        }
                        Surface(onClick = { page = "manage" }, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tr("Manage crew"), style = MaterialTheme.typography.titleSmall)
                                    Text(tr("Members, invite, sharing, weekly goal"), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("›", color = Brand.Muted, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(tr("Leave the crew?")) },
            text = { Text(tr("You'll stop seeing each other's workouts and goals, and your shared summaries and scores are deleted. Your own workouts aren't affected.")) },
            confirmButton = { TextButton(onClick = { confirmLeave = false; vm.leaveCrew() }) { Text(tr("Leave"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(tr("Cancel")) } },
        )
    }
    removing?.let { m ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(tr("Remove {0}?", m.name)) },
            text = { Text(tr("{0} leaves the crew and their shared summaries are deleted. They can join again with a new link.", m.name)) },
            confirmButton = { TextButton(onClick = { removing = null; vm.removeCrewMember(m.id) }) { Text(tr("Remove"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("Cancel")) } },
        )
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

/** Follow a program together: one program for the crew, each at your own level. */
@Composable
private fun CrewProgramCard(vm: MainViewModel, crew: IroncueApi.Crew, myId: String?, busy: Boolean, onOpenPrograms: () -> Unit) {
    val mine by vm.programView.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf<String?>(null) }
    var confirmStop by remember { mutableStateOf(false) }
    val cp = crew.program
    val program = com.repwise.app.engine.ProgramCatalog.byId(cp?.id)
    Card {
        Text(tr("Follow a program together"), style = MaterialTheme.typography.titleMedium)
        if (cp == null) {
            Text(
                tr("Pick one program for the crew. Everyone does the same exercises at their own level, with their own weights. Stronger lifters get a short bonus block."),
                color = Brand.Muted, style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onOpenPrograms, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Choose a program")) }
            return@Card
        }
        if (program == null) {
            Text(tr("Your crew follows a program this version doesn't have. Update Ironcue to join in."), color = Brand.Muted)
        } else {
            val c = artColors(program.art)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.bg).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(program.name, style = MaterialTheme.typography.titleSmall, color = c.ink)
                    Text(program.schedule, style = MaterialTheme.typography.bodySmall, color = c.ink)
                    val by = crew.members.firstOrNull { it.id == cp.by }?.let { if (it.id == myId) tr("you") else it.name }
                    if (by != null) Text(tr("Picked by {0}", by), style = MaterialTheme.typography.bodySmall, color = c.ink)
                }
                ProgramArtwork(program.art, Modifier.width(76.dp))
            }
            val following = mine?.program?.id == program.id && mine?.active?.together == true
            if (following) {
                val pr = mine!!.progress
                Text(
                    if (pr.weeks != null) tr("You're in. Week {0} of {1} · next: {2}", pr.week, pr.weeks, pr.day.title) else tr("You're in. Next: {0}", pr.day.title),
                    color = Brand.Up, style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(tr("Same exercises for everyone, each at your own level with your own weights. Starts at week 1."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                Button(onClick = { message = vm.joinCrewProgram() }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(if (mine != null) tr("Switch and join in") else tr("Join in"))
                }
                message?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        }
        TextButton(onClick = { confirmStop = true }) { Text(tr("Stop following together"), color = Brand.Down) }
    }
    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text(tr("Stop following together?")) },
            text = { Text(tr("Your crew stops sharing this program. Everyone keeps their own progress and can keep following it alone.")) },
            confirmButton = { TextButton(onClick = { confirmStop = false; vm.stopCrewProgram() }) { Text(tr("Stop")) } },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text(tr("Cancel")) } },
        )
    }
}

@Composable
private fun PendingJoinCard(vm: MainViewModel, code: String, busy: Boolean, inCrew: Boolean) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("You've been invited to a crew"), style = MaterialTheme.typography.titleMedium, color = Brand.BlueInk)
            Text(
                if (inCrew) tr("You're already in a crew. Leave it first to join this one.") else tr("Join to share workouts, a weekly goal and live sessions."),
                color = Brand.Muted, style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.joinCrew(code) }, enabled = !busy && !inCrew, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Join")) }
                OutlinedButton(onClick = { vm.setPendingJoinCode(null) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Not now")) }
            }
        }
    }
}

/** Not in a crew yet: invite people, or join with a code. */
@Composable
private fun StartCard(vm: MainViewModel, ps: com.repwise.app.partner.PartnerState, pro: Boolean, onPro: () -> Unit) {
    var code by remember { mutableStateOf("") }
    Card {
        Box(Modifier.size(56.dp).clip(CircleShape).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Groups, contentDescription = null, tint = Brand.Blue)
        }
        Text(tr("Train together"), style = MaterialTheme.typography.titleLarge)
        Text(tr("Invite up to 2 friends for free, or up to 5 if you have Pro. Members never pay. Everyone keeps their own weights."), color = Brand.Muted)
        val invite = ps.invite
        if (invite == null) {
            Button(onClick = { vm.createCrewInvite() }, enabled = !ps.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Invite someone")) }
        }
        if (!pro) {
            TextButton(onClick = onPro) { Text(tr("Free: 1 partner. Pro: crews of up to 6."), color = Brand.Link) }
        }
    }
    ps.invite?.let { InviteCard(it, onNewLink = { vm.createCrewInvite(fresh = true) }, busy = ps.busy) }
    Card {
        Text(tr("Have a code?"), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = code, onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' || c == ' ' }.take(9) },
            singleLine = true, label = { Text(tr("Invite code")) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { vm.joinCrew(code) }, enabled = !ps.busy && code.count { it.isLetterOrDigit() } == 8,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(tr("Join")) }
    }
}

/** The invite: share the link, show a QR code to scan at the gym, or read out the code. */
@Composable
private fun InviteCard(invite: IroncueApi.Invite, onNewLink: () -> Unit, busy: Boolean) {
    val context = LocalContext.current
    var showQr by remember { mutableStateOf(false) }
    val shown = invite.code.chunked(4).joinToString("-")
    val url = invite.url.ifBlank { "https://ironcue.app/join/?c=${invite.code}" }
    Card {
        Text(tr("Invite to your crew"), style = MaterialTheme.typography.titleMedium)
        Text(tr("Send the link, or let them scan the QR code. It works for 7 days, for {0} more people.", (invite.maxMembers - invite.members).coerceAtLeast(1)), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            val text = tr("Train with me on Ironcue! Join my crew: {0}", url)
            runCatching {
                context.startActivity(android.content.Intent.createChooser(
                    android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), null,
                ))
            }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Filled.Share, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(tr("Share invite link"))
        }
        OutlinedButton(onClick = { showQr = !showQr }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Filled.QrCode2, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(if (showQr) tr("Hide QR code") else tr("Show QR code"))
        }
        if (showQr) {
            val qr = remember(url) { qrBitmap(url, 640) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color.White) {
                    Image(qr, contentDescription = tr("QR code for the invite link"), modifier = Modifier.size(240.dp).padding(12.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Code"), color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 8.dp))
            Text(shown, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Brand.Blue, modifier = Modifier.weight(1f).semantics { contentDescription = invite.code.toCharArray().joinToString(" ") })
            TextButton(onClick = onNewLink, enabled = !busy) { Text(tr("New link")) }
        }
    }
}

/** QR code for [text] as a black-on-white bitmap. */
fun qrBitmap(text: String, size: Int): ImageBitmap {
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size, mapOf(com.google.zxing.EncodeHintType.MARGIN to 1))
    val px = IntArray(m.width * m.height) { i -> if (m.get(i % m.width, i / m.width)) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return android.graphics.Bitmap.createBitmap(px, m.width, m.height, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
private fun MembersCard(
    ps: com.repwise.app.partner.PartnerState, crew: IroncueApi.Crew, pro: Boolean, onPro: () -> Unit,
    onRemove: (IroncueApi.Member) -> Unit, onInvite: () -> Unit,
) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Members · {0} of {1}", crew.members.size, crew.maxMembers), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        crew.members.forEach { m ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(m.name)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(if (m.id == ps.myId) tr("{0} (you)", m.name) else m.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        (if (m.id == crew.ownerId) tr("Owner") + " · " else "") + tr("Joined {0}", shortDate(m.since)),
                        color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (ps.isOwner && m.id != ps.myId) TextButton(onClick = { onRemove(m) }) { Text(tr("Remove"), color = Brand.Down) }
            }
        }
        when {
            ps.hasRoom && ps.invite == null -> OutlinedButton(onClick = onInvite, enabled = !ps.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Invite someone")) }
            !ps.hasRoom && ps.isOwner && !pro -> TextButton(onClick = onPro) { Text(tr("Want a bigger crew? Pro lets you have up to 6 people."), color = Brand.Link) }
        }
    }
}

@Composable
private fun Avatar(name: String) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Brand.Blue), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

private fun shortDate(ts: Long): String =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()))

private val WEEK = java.time.DayOfWeek.entries

private fun dayShort(d: java.time.DayOfWeek): String = d.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SyncCard(vm: MainViewModel, crew: IroncueApi.Crew, myId: String?, busy: Boolean) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val myDays = ((profile as? com.repwise.app.ProfileLoad.Ready)?.profile?.daysPerWeek) ?: 3
    val sync = crew.sync
    val names = crew.othersLabel(myId)
    var editing by remember(sync) { mutableStateOf(false) }
    val currentSplit = com.repwise.app.engine.SyncSplit.parse(sync?.split)
    var split by remember(sync, editing) { mutableStateOf(currentSplit ?: com.repwise.app.engine.SyncSplit.suggested(myDays, myDays)) }
    var days by remember(sync, editing) {
        mutableStateOf(sync?.days?.map { java.time.DayOfWeek.of(it) }?.toSet() ?: defaultDays(myDays))
    }
    Card {
        Text(tr("Synced program"), style = MaterialTheme.typography.titleMedium)
        if (sync != null && currentSplit != null && !editing) {
            Text(tr("Same days, same muscles: {0}. Each of you keeps your own weights and progress.", currentSplit.label), color = Brand.Muted, style = MaterialTheme.typography.bodyMedium)
            val anchor = runCatching { java.time.LocalDate.parse(sync.anchor) }.getOrNull()
            if (anchor != null) {
                val up = com.repwise.app.engine.SyncedSchedule.upcoming(currentSplit, sync.days.map { java.time.DayOfWeek.of(it) }.toSet(), anchor, java.time.LocalDate.now(), 4)
                up.forEach { d ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(d.date), modifier = Modifier.width(110.dp), style = MaterialTheme.typography.bodyMedium)
                        Text(d.day.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            val by = crew.members.firstOrNull { it.id == sync.by }?.name
            Text(
                if (sync.by == myId) tr("You set this up. {0} sees the same plan.", names) else tr("{0} set this up. You all see the same plan.", by ?: names),
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editing = true }, enabled = !busy) { Text(tr("Change")) }
                TextButton(onClick = { vm.setProgramSync(null, emptySet()) }, enabled = !busy) { Text(tr("Stop syncing"), color = Brand.Down) }
            }
        } else {
            Text(tr("Line up your programs with {0}: you train the same muscles on the same days, each with your own weights. Pick a split and your shared days.", names), color = Brand.Muted, style = MaterialTheme.typography.bodyMedium)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.repwise.app.engine.SyncSplit.entries.forEach { sp ->
                    androidx.compose.material3.FilterChip(selected = split == sp, onClick = { split = sp }, label = { Text(sp.label) })
                }
            }
            Text(tr("Training days"), style = MaterialTheme.typography.labelLarge)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WEEK.forEach { d ->
                    androidx.compose.material3.FilterChip(
                        selected = d in days,
                        onClick = { days = if (d in days) days - d else days + d },
                        label = { Text(dayShort(d)) },
                    )
                }
            }
            Button(
                onClick = { vm.setProgramSync(split, days); editing = false },
                enabled = !busy && days.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(if (sync == null) tr("Sync our programs") else tr("Save")) }
            if (editing) TextButton(onClick = { editing = false }) { Text(tr("Cancel")) }
        }
    }
}

private fun defaultDays(perWeek: Int): Set<java.time.DayOfWeek> = when (perWeek.coerceIn(1, 7)) {
    1 -> setOf(java.time.DayOfWeek.MONDAY)
    2 -> setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.THURSDAY)
    3 -> setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.WEDNESDAY, java.time.DayOfWeek.FRIDAY)
    4 -> setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY, java.time.DayOfWeek.THURSDAY, java.time.DayOfWeek.FRIDAY)
    5 -> setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY, java.time.DayOfWeek.WEDNESDAY, java.time.DayOfWeek.FRIDAY, java.time.DayOfWeek.SATURDAY)
    else -> WEEK.take(perWeek).toSet()
}

/** Fair fight for the crew: everyone against their own past, ranked. Bars grow from the middle: right = better. */
@Composable
internal fun LeaderboardCard(vm: MainViewModel, crew: IroncueApi.Crew, myId: String?, scores: List<IroncueApi.Score>) {
    val mineLocal by vm.myFairScore.collectAsStateWithLifecycle()
    var showHow by remember { mutableStateOf(false) }
    val month = java.time.YearMonth.now()
    fun scoreOf(id: String, period: String): FairScore? =
        (if (id == myId && period == month.toString()) mineLocal else null)
            ?: scores.firstOrNull { it.userId == id && it.period == period }?.let { FairScore(it.pct, it.lifts, it.sessions) }
    val order = crewOrder(crew, myId)
    val ranked = FairFight.ranking(order.map { it to scoreOf(it.id, month.toString()) })
    val monthName = month.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    val last = month.minusMonths(1)
    val lastName = last.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    val lastWinner = FairFight.ranking(order.map { it to scoreOf(it.id, last.toString()) }).firstOrNull()?.takeIf { it.second?.pct != null }?.first
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Fair fight · {0}", monthName), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            androidx.compose.material3.IconButton(onClick = { showHow = !showHow }) {
                Icon(androidx.compose.material.icons.Icons.Outlined.Info, contentDescription = tr("How it works"), tint = Brand.Muted)
            }
        }
        Text(
            tr("Who improved most on their own lifts.") + (lastWinner?.let { " " + if (it.id == myId) tr("{0}: you won 🏆", lastName) else tr("{0}: {1} won", lastName, firstName(it.name)) } ?: ""),
            color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
        )
        ranked.forEach { (m, sc) -> FairRow(m, sc, crewColor(order.indexOfFirst { it.id == m.id }.coerceAtLeast(0)), m.id == myId) }
        if (showHow) Text(
            tr("How it works: for each lift you did both this month and in the 12 weeks before, your best set this month is compared with your best before. Your score is the average change. One lift can count for at most ±50%."),
            color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun FairRow(m: IroncueApi.Member, score: FairScore?, color: Color, me: Boolean) {
    val pct = score?.pct
    val name = if (me) tr("You") else firstName(m.name)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CrewAvatar(name, color, 26)
        if (pct == null) {
            Text(if (me) tr("One more workout to get your score") else tr("{0} needs one more workout to get a score", name),
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        } else {
            val good = pct >= 0
            androidx.compose.foundation.Canvas(Modifier.weight(1f).height(16.dp)) {
                val mid = size.width / 2
                val h = 10.dp.toPx(); val top = (size.height - h) / 2
                drawRoundRect(Brand.Line, topLeft = androidx.compose.ui.geometry.Offset(0f, top), size = androidx.compose.ui.geometry.Size(size.width, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2))
                val w = maxOf(6.dp.toPx(), mid * (minOf(kotlin.math.abs(pct), 20.0) / 20.0).toFloat())
                drawRoundRect(if (good) Brand.Up else Brand.Down, topLeft = androidx.compose.ui.geometry.Offset(if (good) mid else mid - w, top),
                    size = androidx.compose.ui.geometry.Size(w, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2))
                drawRect(Brand.Muted.copy(alpha = 0.5f), topLeft = androidx.compose.ui.geometry.Offset(mid - 1f, 0f), size = androidx.compose.ui.geometry.Size(2f, size.height))
            }
            Text((if (pct > 0) "+" else "") + "%.1f%%".format(Locale.getDefault(), pct), color = if (good) Brand.Up else Brand.Down,
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
    }
}

// ------------------------------------------------------------------ crew page (V1)

/** Me first in blue, then the others in their own colours. */
/** Me first in your accent colour (Look and units), then the others in their own colours. */
private val CREW_COLORS = listOf(Color(0xFFEC4899), Color(0xFF14B8A6), Color(0xFFF59E0B), Color(0xFF8B5CF6), Color(0xFF22C55E))
private fun crewColor(i: Int) = if (i % 6 == 0) Brand.Blue else CREW_COLORS[(i % 6) - 1]
/** Members with me first (the order used for colours everywhere on the page). */
private fun crewOrder(crew: IroncueApi.Crew, myId: String?) = crew.members.filter { it.id == myId } + crew.members.filter { it.id != myId }
private fun firstName(name: String) = name.trim().substringBefore(' ').ifBlank { name }

@Composable
private fun CrewAvatar(name: String, color: Color, size: Int = 40) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Brand.Page).padding(2.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size * 0.42).sp)
    }
}

@Composable
private fun SubPageTitle(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.IconButton(onClick = onBack) {
            Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back"))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

/** "You and Priya" with a gear for Manage crew. */
@Composable
private fun CrewTitleRow(crew: IroncueApi.Crew, myId: String?, onManage: () -> Unit) {
    val others = crewOrder(crew, myId).drop(1).map { firstName(it.name) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (others.size == 1) tr("You and {0}", others[0]) else tr("Your crew"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(tr("Crew of {0} · since {1}", crew.members.size, DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()).format(Instant.ofEpochMilli(crew.createdAt).atZone(ZoneId.systemDefault()))),
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Surface(onClick = onManage, shape = CircleShape, color = Brand.Card, modifier = Modifier.size(44.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(androidx.compose.material.icons.Icons.Outlined.Settings, contentDescription = tr("Manage crew"), tint = Brand.Muted)
            }
        }
    }
}

/** This week together: one ring filling toward the goal (a colour per person), who trained each day, streak and challenge. */
@Composable
private fun CrewHeroCard(crew: IroncueApi.Crew, myId: String?, feed: List<IroncueApi.FeedItem>, next: String?) {
    val p = remember(feed, crew) {
        CrewGoals.compute(feed.map { PairSession(it.userId, it.startedAt) }, crew.members.map { it.id }, crew.weeklyGoal, System.currentTimeMillis(), since = crew.createdAt)
    }
    val order = crewOrder(crew, myId)
    Card {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) { order.take(5).forEachIndexed { i, m -> CrewAvatar(m.name, crewColor(i)) } }
            Text(order.joinToString(" · ") { m -> "${if (m.id == myId) tr("You") else firstName(m.name)} ${p.perMember[m.id] ?: 0}" },
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            Box(Modifier.size(150.dp).semantics { contentDescription = tr("{0} of {1} sessions together this week", p.total, p.weeklyGoal) }, contentAlignment = Alignment.Center) {
                val track = Brand.Line
                // Crew ring: each person's part sweeps in when the page opens.
                val off = motionOff()
                val sweep = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (off) 1f else 0f) }
                androidx.compose.runtime.LaunchedEffect(Unit) { if (!off) sweep.animateTo(1f, androidx.compose.animation.core.tween(1200, delayMillis = 150)) }
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(7.dp)) {
                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 14.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawArc(track, 0f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 14.dp.toPx()))
                    val goal = maxOf(p.weeklyGoal, 1).toFloat()
                    var start = 0f
                    order.forEachIndexed { i, m ->
                        val n = (p.perMember[m.id] ?: 0).toFloat()
                        if (n > 0 && start < 1f) {
                            val end = minOf(1f, start + n / goal)
                            drawArc(crewColor(i), -90f + start * 360f, ((end - start) * 360f).coerceAtMost(maxOf(0f, sweep.value * 360f - start * 360f)), false, style = stroke)
                            start = end
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${p.total}/${p.weeklyGoal}", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text(tr("sessions this week"), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            // Monday to Sunday: a dot per person who trained.
            val days = java.time.DayOfWeek.entries
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = tr("Days trained this week") }) {
                days.forEachIndexed { i, d ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(d.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()).uppercase(), style = MaterialTheme.typography.labelSmall,
                            color = if (i == p.todayIndex) MaterialTheme.colorScheme.onSurface else Brand.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            val who = p.days.getOrNull(i).orEmpty()
                            if (who.isEmpty()) Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.Line))
                            who.forEach { id -> Box(Modifier.size(8.dp).clip(CircleShape).background(crewColor(order.indexOfFirst { it.id == id }.coerceAtLeast(0)))) }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroChip("${p.streakWeeks}", flame = p.streakWeeks, label = if (p.streakWeeks == 0) tr("weeks in a row · hit {0} to start", p.weeklyGoal) else tr("weeks in a row"), modifier = Modifier.weight(1f))
                HeroChip("${p.monthTotal}/${p.monthTarget}", tr("{0} challenge", java.time.YearMonth.now().month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())), Modifier.weight(1f))
            }
            if (p.weekDone) {
                Text(tr("Goal reached this week: {0} of {1}!", p.total, p.weeklyGoal), color = Brand.Up, style = MaterialTheme.typography.titleSmall)
            } else {
                val left = p.weeklyGoal - p.total
                Text(
                    androidx.compose.ui.text.buildAnnotatedString {
                        withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)) { append(if (left == 1) tr("1 more to hit your goal.") else tr("{0} more to hit your goal.", left)) }
                        next?.let { withStyle(androidx.compose.ui.text.SpanStyle(color = Brand.Muted)) { append(" " + tr("Next for you: {0}", it)) } }
                    },
                    style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun HeroChip(value: String, label: String, modifier: Modifier, flame: Int? = null) {
    Surface(shape = RoundedCornerShape(14.dp), color = Brand.BlueSoft, modifier = modifier) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Streak flame: a little bigger for every week in a row.
                if (flame != null) StreakFlame(flame)
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(label, style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk, maxLines = 2)
        }
    }
}

/** Slim plan card: the program you follow together, or an invitation to pick one. */
@Composable
private fun CrewPlanRow(crew: IroncueApi.Crew, mine: com.repwise.app.ProgramView?, onOpen: () -> Unit) {
    val program = com.repwise.app.engine.ProgramCatalog.byId(crew.program?.id)
    Surface(onClick = onOpen, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
                Icon(androidx.compose.material.icons.Icons.Outlined.CalendarMonth, contentDescription = null, tint = Brand.BlueInk)
            }
            Column(Modifier.weight(1f)) {
                Text(tr("YOUR PLAN TOGETHER"), style = MaterialTheme.typography.labelSmall, color = Brand.BlueInk, fontWeight = FontWeight.Bold)
                if (program != null) {
                    Text(program.name, style = MaterialTheme.typography.titleSmall)
                    val pr = mine?.takeIf { it.program.id == program.id && it.active.together }?.progress
                    if (pr != null) Text(pr.weeks?.let { tr("Week {0} of {1} · next: {2}", pr.week, it, pr.day.title) } ?: tr("Next: {0}", pr.day.title),
                        color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    else Text(tr("Tap to join in"), color = Brand.Link, style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(tr("Pick a plan together"), style = MaterialTheme.typography.titleSmall)
                    Text(tr("Same exercises, each with your own weights"), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text("›", color = Brand.Muted, style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** "Priya · Pull · your workout · Mon"; tap to see the exercises. */
@Composable
private fun CrewRecentRow(item: IroncueApi.FeedItem, crew: IroncueApi.Crew, myId: String?) {
    var open by remember { mutableStateOf(false) }
    val order = crewOrder(crew, myId)
    val i = order.indexOfFirst { it.id == item.userId }.coerceAtLeast(0)
    val who = if (item.userId == myId) tr("You") else firstName(order.firstOrNull { it.id == item.userId }?.name ?: "")
    val me = crew.members.firstOrNull { it.id == myId }?.name.orEmpty()
    val raw = if (item.cardio) (if (item.sport == "ride") tr("Ride") else tr("Run")) else item.title.ifBlank { tr("Workout") }
    // A session someone did with your exercises is titled with your name: say "your workout".
    val title = if (me.isNotBlank() && item.userId != myId && raw.startsWith(me)) tr("your workout") else raw
    Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CrewAvatar(who, crewColor(i), 28)
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)) { append(who) }
                    append(" · $title")
                },
                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Text(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()).format(Instant.ofEpochMilli(item.startedAt).atZone(ZoneId.systemDefault())),
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (open) Column(Modifier.padding(start = 38.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (item.cardio) {
                Text(listOfNotNull(tr("{0} min", item.minutes), item.distanceKm?.let { Units.distance(it) }).joinToString(" · "), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            } else {
                Text(tr("{0} min · {1} sets", item.minutes, item.sets), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                item.exercises.take(6).forEach { e -> Text("${tr(e.name)} · ${com.repwise.app.engine.PostUnits.best(e.best, item.unit)}", style = MaterialTheme.typography.bodySmall) }
                item.records.take(3).forEach { r -> Text("🏆 $r", color = Brand.Up, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

/**
 * Right after joining a crew: who's in it and who invited you, the crew's plan, what you share (changeable), and that
 * it's free. Start training or later.
 */
@Composable
fun CrewWelcomeDialog(
    crew: IroncueApi.Crew, myId: String?, share: Boolean,
    onShare: (Boolean) -> Unit, onStart: () -> Unit, onDismiss: () -> Unit,
) {
    val owner = crew.members.firstOrNull { it.id == crew.ownerId }?.name ?: tr("your friend")
    var changing by remember { mutableStateOf(false) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column(Modifier.fillMaxSize().padding(24.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(tr("Welcome to the crew"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 24.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        crew.members.take(6).forEach { m -> Box(Modifier.clip(CircleShape).background(Brand.Page).padding(2.dp)) { PersonAvatar(m.name, 52) } }
                    }
                    Text(tr("{0} invited you to their crew", owner), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val program = crew.program?.let { com.repwise.app.engine.ProgramCatalog.byId(it.id) }
                    Text(
                        when {
                            program != null -> androidx.compose.ui.text.buildAnnotatedString {
                                withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)) { append(program.name) }
                                append(tr(", {0} days a week. Same exercises, your own weights.", crew.program!!.daysPerWeek))
                            }
                            crew.sync != null -> androidx.compose.ui.text.AnnotatedString(tr("The crew trains on the same days. Same split, your own weights."))
                            else -> androidx.compose.ui.text.AnnotatedString(tr("Everyone trains their own program, and you see each other's workouts."))
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (share) tr("The crew sees a summary of your workouts.") else tr("The crew doesn't see your workouts."),
                                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { changing = !changing }) { Text(tr("Change")) }
                            }
                            if (changing) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(tr("Share my workouts with the crew"), style = MaterialTheme.typography.bodyMedium)
                                        Text(tr("A summary only: title, time, sets, total weight and best sets. Never your body log or health answers."),
                                            color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                                    }
                                    androidx.compose.material3.Switch(checked = share, onCheckedChange = onShare)
                                }
                            }
                        }
                    }
                    Text(tr("Free for you. Always."), style = MaterialTheme.typography.bodyMedium, color = Brand.Up, fontWeight = FontWeight.SemiBold)
                }
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Start training")) }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Later")) }
            }
        }
    }
}

