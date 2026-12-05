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
            Button(onClick = { vm.joinTrainTogether(s, theirs = false, onJoined) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (fromOther) tr("Join with my workout") else tr("Rejoin"))
            }
            if (fromOther && s.plan.isNotEmpty()) {
                OutlinedButton(onClick = { vm.joinTrainTogether(s, theirs = true, onJoined) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(tr("Do their workout"), color = if (dark) Focus.Text else Brand.BlueInk)
                }
                Text(
                    tr("Their exercises with your own weights, as an extra session. Your program waits."),
                    style = MaterialTheme.typography.bodySmall, color = if (dark) Focus.Muted else Brand.Muted,
                )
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
    ps.crew?.takeIf { ps.justJoined }?.let { c ->
        CrewWelcomeDialog(
            crew = c, myId = ps.myId, pro = pro, share = ps.shareSummaries,
            onShare = { vm.setShareSummaries(it) },
            onStart = { vm.dismissCrewWelcome(); onGoToWorkout() },
            onTrial = { vm.dismissCrewWelcome(); onPro() },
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
                    FriendsNowCard(vm, onOpen = { vm.showFriends(true) })
                    ps.pendingCode?.let { code -> PendingJoinCard(vm, code, ps.busy, inCrew = crew != null) }
                    if (crew == null) {
                        StartCard(vm, ps, pro, onPro)
                    } else {
                        MembersCard(ps, crew, pro, onPro, onRemove = { removing = it }, onInvite = { vm.createCrewInvite() })
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Share my workouts with the crew"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            androidx.compose.material3.Switch(checked = ps.shareSummaries, onCheckedChange = { vm.setShareSummaries(it) })
                        }
                        CardioToggle(vm)
                        if (ps.invite != null && ps.hasRoom) InviteCard(ps.invite!!, onNewLink = { vm.createCrewInvite(fresh = true) }, busy = ps.busy)
                        // ---- train together
                        JoinLiveCard(vm, onJoined = onGoToWorkout)
                        if (live == null && ps.liveAvailable == null) {
                            Card {
                                Text(tr("Train together"), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (active != null) tr("Your crew can join your session: each of you does your own workout, or they can do yours. You'll see each other's sets live.")
                                    else tr("Starts today's workout and invites your crew. Each of you does your own workout with your own weights, and you see each other's sets live."),
                                    color = Brand.Muted, style = MaterialTheme.typography.bodyMedium,
                                )
                                Button(onClick = { vm.startTrainTogether(onGoToWorkout) }, enabled = !ps.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                    Text(tr("Start training together"))
                                }
                            }
                        } else if (live != null && active == null) {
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
                        GoalCard(vm, crew, ps.myId, ps.feed)
                        LeaderboardCard(vm, crew, ps.myId, ps.scores)
                        CrewProgramCard(vm, crew, ps.myId, ps.busy, onOpenPrograms)
                        if (crew.sync != null && crew.program == null) SyncCard(vm, crew, ps.myId, ps.busy)
                        // ---- everyone's recent workouts
                        val others = ps.feed.filter { it.userId != ps.myId }.take(12)
                        Card {
                            Text(tr("Recent workouts"), style = MaterialTheme.typography.titleMedium)
                            if (others.isEmpty()) Text(tr("Nothing yet. Workouts show here once they finish one."), color = Brand.Muted)
                            others.forEach { item -> FeedRow(item, crew.members.firstOrNull { it.id == item.userId }?.name) }
                        }
                        TextButton(onClick = { confirmLeave = true }) { Text(if (crew.members.size <= 2) tr("Unlink {0}", crew.othersLabel(ps.myId)) else tr("Leave the crew"), color = Brand.Down) }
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
            Text(if (crew.members.size <= 2) tr("Your training partner") else tr("Your crew"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(tr("{0} of {1}", crew.members.size, crew.maxMembers), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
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

@Composable
private fun GoalCard(vm: MainViewModel, crew: IroncueApi.Crew, myId: String?, feed: List<IroncueApi.FeedItem>) {
    val p = remember(feed, crew) {
        CrewGoals.compute(feed.map { PairSession(it.userId, it.startedAt) }, crew.members.map { it.id }, crew.weeklyGoal, System.currentTimeMillis(), since = crew.createdAt)
    }
    Card {
        Text(tr("Weekly goal"), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("{0} sessions a week together", p.weeklyGoal), modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { vm.setCrewGoal(p.weeklyGoal - 1) }, enabled = p.weeklyGoal > 1, modifier = Modifier.size(44.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("−") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { vm.setCrewGoal(p.weeklyGoal + 1) }, enabled = p.weeklyGoal < 42, modifier = Modifier.size(44.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("+") }
        }
        LinearProgressIndicator(progress = { (p.total.toFloat() / p.weeklyGoal).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)))
        Text(
            if (p.weekDone) tr("Goal reached this week: {0} of {1}!", p.total, p.weeklyGoal) else tr("This week: {0} of {1}", p.total, p.weeklyGoal),
            color = if (p.weekDone) Brand.Up else Brand.Muted, style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            crew.members.joinToString(" · ") { m -> "${if (m.id == myId) tr("you") else m.name} ${p.perMember[m.id] ?: 0}" },
            color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
        )
        if (p.sharedDays > 0) Text(tr("Trained on the same day {0} times this week", p.sharedDays), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("🔥 ${p.streakWeeks}", tr("week streak"), Modifier.weight(1f))
            Stat("${p.monthTotal}/${p.monthTarget}", tr("monthly challenge"), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = Brand.BlueSoft, modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = Brand.BlueInk)
            Text(label, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}

@Composable
private fun FeedRow(item: IroncueApi.FeedItem, who: String?) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val title = if (item.cardio) (if (item.sport == "ride") tr("Ride") else tr("Run")) else item.title.ifBlank { tr("Workout") }
        Text(listOfNotNull(who, title, shortDate(item.startedAt)).joinToString(" · "), style = MaterialTheme.typography.titleSmall)
        if (item.cardio) {
            Text(listOfNotNull(tr("{0} min", item.minutes), item.distanceKm?.let { Units.distance(it) }).joinToString(" · "), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        } else Text(tr("{0} min · {1} sets", item.minutes, item.sets), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        item.exercises.take(4).forEach { e -> Text("${tr(e.name)} · ${e.best}", style = MaterialTheme.typography.bodySmall) }
        item.records.take(3).forEach { r -> Text("🏆 $r", color = Brand.Up, style = MaterialTheme.typography.bodySmall) }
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

/** Fair fight for the crew: everyone against their own past, ranked. */
@Composable
private fun LeaderboardCard(vm: MainViewModel, crew: IroncueApi.Crew, myId: String?, scores: List<IroncueApi.Score>) {
    val mineLocal by vm.myFairScore.collectAsStateWithLifecycle()
    val month = java.time.YearMonth.now()
    fun scoreOf(id: String, period: String): FairScore? =
        (if (id == myId && period == month.toString()) mineLocal else null)
            ?: scores.firstOrNull { it.userId == id && it.period == period }?.let { FairScore(it.pct, it.lifts, it.sessions) }
    val ranked = FairFight.ranking(crew.members.map { it to scoreOf(it.id, month.toString()) })
    val monthName = month.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    Card {
        Text(tr("Fair fight · {0}", monthName), style = MaterialTheme.typography.titleMedium)
        Text(tr("Who improved most on their own lifts this month: not who lifts most."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        ranked.forEachIndexed { i, (m, sc) ->
            FairRow(if (sc?.pct != null) "${i + 1}. ${if (m.id == myId) tr("You") else m.name}" else if (m.id == myId) tr("You") else m.name, sc, if (m.id == myId) Brand.Blue else Brand.Up)
        }
        val leader = ranked.firstOrNull()?.takeIf { it.second?.pct != null }
        Text(
            when {
                leader == null -> tr("Not enough training yet this month to compare. Keep logging.")
                leader.first.id == myId -> tr("You're ahead this month. 💪")
                else -> tr("{0} is ahead this month. Your move!", leader.first.name)
            },
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
        )
        val last = month.minusMonths(1).toString()
        val lastWinner = FairFight.ranking(crew.members.map { it to scoreOf(it.id, last) }).firstOrNull()?.takeIf { it.second?.pct != null }
        if (lastWinner != null) {
            val lastName = month.minusMonths(1).month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
            Text(
                if (lastWinner.first.id == myId) tr("{0}: you won.", lastName) else tr("{0}: {1} won.", lastName, lastWinner.first.name),
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            tr("How it works: for each lift you did both this month and in the 12 weeks before, your best set this month is compared with your best before. Your score is the average change. One lift can count for at most ±50%."),
            color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun FairRow(name: String, score: FairScore?, color: Color) {
    val pct = score?.pct
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                if (pct == null) "—" else (if (pct > 0) "+" else "") + "%.1f%%".format(Locale.getDefault(), pct),
                style = MaterialTheme.typography.titleMedium, color = if (pct == null) Brand.Muted else color,
            )
        }
        LinearProgressIndicator(
            progress = { ((pct ?: 0.0) / 20.0).toFloat().coerceIn(0f, 1f) },
            color = color, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        )
        if (score != null) Text(tr("{0} lifts compared · {1} workouts", score.lifts, score.sessions), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Right after joining a crew: who invited you, the crew's plan, a way to start, the Pro trial (only if you aren't
 * Pro) and what you share.
 */
@Composable
fun CrewWelcomeDialog(
    crew: IroncueApi.Crew, myId: String?, pro: Boolean, share: Boolean,
    onShare: (Boolean) -> Unit, onStart: () -> Unit, onTrial: () -> Unit, onDismiss: () -> Unit,
) {
    val owner = crew.members.firstOrNull { it.id == crew.ownerId }?.name ?: tr("your friend")
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Welcome to the crew!")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("{0} invited you.", owner), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                val others = crew.othersLabel(myId)
                if (others.isNotEmpty()) Text(tr("In the crew: {0}", others), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                Text(tr("The plan"), style = MaterialTheme.typography.labelLarge)
                val program = crew.program?.let { com.repwise.app.engine.ProgramCatalog.byId(it.id) }
                Text(
                    when {
                        program != null -> tr("The crew follows {0}, {1} days a week. Same exercises, your own weights.", program.name, crew.program!!.daysPerWeek)
                        crew.sync != null -> tr("The crew trains on the same days. Same split, your own weights.")
                        else -> tr("No shared plan yet: everyone trains their own program, and you see each other's workouts.")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(tr("Weekly crew goal: {0} workouts.", crew.weeklyGoal), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                Text(tr("Privacy"), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Share my workouts with the crew"), style = MaterialTheme.typography.bodyMedium)
                        Text(tr("A summary only: title, time, sets, total weight and best sets. Never your body log or health answers."),
                            color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    androidx.compose.material3.Switch(checked = share, onCheckedChange = onShare)
                }
                if (!pro) {
                    OutlinedButton(onClick = onTrial, modifier = Modifier.fillMaxWidth()) { Text(tr("Try Ironcue Pro")) }
                    Text(tr("Optional. The crew is free for you either way."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { Button(onClick = onStart) { Text(tr("Start your first session")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Later")) } },
    )
}

/** "Count runs and rides": Health Connect runs and rides count toward the crew goal. */
@Composable
fun CardioToggle(vm: MainViewModel) {
    val context = LocalContext.current
    if (!com.repwise.app.health.HealthSync.available(context)) return
    var on by remember { mutableStateOf(com.repwise.app.health.HealthSync.cardioEnabled(context)) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(com.repwise.app.health.HealthSync.permissionContract()) { granted ->
        val ok = granted.containsAll(com.repwise.app.health.HealthSync.cardioPermissions.take(1))
        com.repwise.app.health.HealthSync.setCardioEnabled(context, ok)
        on = ok
        if (ok) vm.syncCardio(context)
    }
    LaunchedEffect(Unit) { if (on) vm.syncCardio(context) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(tr("Count runs and rides"), style = MaterialTheme.typography.bodyMedium)
            Text(tr("From Health Connect: they count toward the crew goal (time and distance only)."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        androidx.compose.material3.Switch(checked = on, onCheckedChange = { want ->
            if (!want) { com.repwise.app.health.HealthSync.setCardioEnabled(context, false); on = false }
            else ask.launch(com.repwise.app.health.HealthSync.cardioPermissions)
        })
    }
}
