package com.repwise.app.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.CrewGoals
import com.repwise.app.engine.PairSession
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

private val Gold = Color(0xFFF5B83D)
private val GoldBg = Color(0xFF2A2312)
private val Live = Color(0xFF4ADE80)

/**
 * Community's top part, above the feed: requests, who's training now, your crew in one row, then Compete, Boards and
 * Train together. A brand-new user gets three simple first steps instead. Same as iOS CommunityTop.
 */
@Composable
fun CommunityTop(
    vm: MainViewModel,
    onUser: (String) -> Unit,
    onSearch: () -> Unit,
    onInvite: () -> Unit,
    onCrew: () -> Unit,
    onCompete: () -> Unit,
    onBoards: () -> Unit,
    onGoToWorkout: () -> Unit,
) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val duels by vm.duels.collectAsStateWithLifecycle()
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    var following by remember { mutableStateOf<Int?>(null) }
    var together by remember { mutableStateOf(false) }
    LaunchedEffect(me?.username) {
        vm.refreshFriends(); vm.loadDuels()
        val u = me?.username ?: return@LaunchedEffect
        val r = vm.withAccount { IroncueApi.userPage(it, u) }
        if (r is IroncueApi.Result.Ok) following = r.value.following
    }
    val crew = ps.crew?.takeIf { it.members.size > 1 }
    val now = fs.trainingNow
    val open = duels?.list.orEmpty().filter { it.status != "done" }
    val newUser = following == 0 && crew == null && now.isEmpty() && open.isEmpty() && fs.friends.isEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FriendRequestBanner(vm)
        if (newUser) {
            Text(tr("Train with friends. Everything here is optional."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            FirstStep(1, tr("Find a friend"), tr("Search by name or username"), tr("Find"), primary = true, onSearch)
            FirstStep(2, tr("Invite someone"), tr("You both get Pro days"), tr("Invite"), primary = false, onInvite)
            FirstStep(3, tr("Start a crew"), tr("A few friends, one weekly goal"), tr("Start"), primary = false, onCrew)
        } else {
            if (now.isNotEmpty()) TrainingNowStrip(vm, onAdd = onSearch, onGoToWorkout = onGoToWorkout)
            if (crew != null) CrewCard(vm, onCrew) { together = true }
            else HubCard(onClick = onCrew) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Start a crew"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(tr("A few friends, one weekly goal"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    Text("›", color = Brand.Muted, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HubChip("⚔️", tr("Compete"), if (open.isEmpty()) null else "${open.size}", Modifier.weight(1f), onCompete)
            HubChip("🏆", tr("Boards"), null, Modifier.weight(1f), onBoards)
            HubChip("🤝", tr("Train together"), null, Modifier.weight(1f)) { together = true }
        }
    }
    if (together) TrainTogetherScreen(vm, onDismiss = { together = false }, onStarted = onGoToWorkout)
}

@Composable
private fun HubChip(emoji: String, title: String, badge: String?, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = modifier.heightIn(min = 44.dp)) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(emoji, modifier = Modifier.clearAndSetSemantics {})
            Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
            if (badge != null) Box(Modifier.padding(start = 4.dp).clip(CircleShape).background(Brand.Blue).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text(badge, color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Compete: every way to compete in one place. Your crew's Fair fight (against your own past), duels and friends'
 * challenges, this month's community challenges, and "Challenge someone".
 */
@Composable
fun CompeteScreen(vm: MainViewModel, onUser: (String) -> Unit, onMonthly: () -> Unit) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val duels by vm.duels.collectAsStateWithLifecycle()
    val own by vm.ownChallenges.collectAsStateWithLifecycle()
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    var making by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadDuels(); vm.loadOwnChallenges() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(tr("Every way to compete, in one place."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted) }
        ps.crew?.takeIf { it.members.size > 1 }?.let { c -> item(key = "fair") { LeaderboardCard(vm, c, ps.myId, ps.scores) } }
        item { Text(tr("CHALLENGES"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, fontWeight = FontWeight.Bold) }
        if (duels?.list.isNullOrEmpty() && own.isNullOrEmpty()) item {
            Text(tr("No challenges yet. Challenge a friend, or make a goal for a group."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        if (!duels?.list.isNullOrEmpty()) item(key = "duels") { DuelsCard(vm, onUser) }
        item(key = "own") { OwnChallengesBlock(vm, canCreate = false, showEmpty = false) }
        item(key = "make") {
            Surface(onClick = { making = true }, enabled = me?.public == true, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("+ " + tr("Challenge someone"), color = if (me?.public == true) Brand.Blue else Brand.Muted, fontWeight = FontWeight.Bold) }
            }
            if (me?.public != true) Text(tr("Turn on your public profile to challenge people."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 6.dp))
        }
        item { Text(tr("THIS MONTH"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, fontWeight = FontWeight.Bold) }
        item {
            HubCard(onClick = onMonthly) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Community challenges"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(tr("Monthly goals everyone can join"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    Text("›", color = Brand.Muted, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
    if (making) ChallengeMakerDialog(vm) { making = false }
}

/** "Challenge someone" in 3 steps: who (a friend, or a group of people who follow you), what, and how long. */
@Composable
fun ChallengeMakerDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(1) }
    var who by remember { mutableStateOf<Pair<String, String>?>(null) }   // (username, name); ("", group)
    var metric by remember { mutableStateOf("workouts") }
    var days by remember { mutableStateOf(7) }
    var target by remember { mutableStateOf(8) }
    var title by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.refreshFriends() }
    val group = who?.first == ""
    val people = fs.friends.filter { it.username != null }
    val maxTarget = (if (metric == "sets") 90 else 3) * days
    val withName = if (group) tr("a group") else who?.second ?: ""
    @Composable fun choice(emoji: String?, avatar: String?, t: String, sub: String, selected: Boolean, onClick: () -> Unit) {
        Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = Brand.Card,
            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Brand.Blue else Brand.Line), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (avatar != null) PersonAvatar(avatar, 40) else if (emoji != null) Text(emoji, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(40.dp).clearAndSetSemantics {})
                Column(Modifier.padding(start = 12.dp)) {
                    Text(t, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            }
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { if (step == 1) onDismiss() else step-- }) { Text(if (step == 1) tr("Cancel") else tr("Back")) }
                    Spacer(Modifier.weight(1f))
                    Text(tr("Step {0} of 3", step), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.padding(end = 16.dp))
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (step) {
                        1 -> {
                            Text(tr("Who?"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            choice("🤝", null, tr("A group"), tr("Make a goal people who follow you can join"), group) { who = "" to ""; metric = "workouts"; days = 14 }
                            if (people.isEmpty()) Text(tr("People you both follow show up here."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            people.forEach { f ->
                                choice(null, f.name, f.name, if (f.crew) tr("Your crew") else tr("You both follow each other"), who?.first == f.username) { who = f.username!! to f.name; days = 7 }
                            }
                        }
                        2 -> {
                            Text(tr("What's the challenge?"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            Text(tr("Step 2 of 3 · with {0}", withName), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            if (group) {
                                choice("🏋️", null, tr("Workouts together"), tr("Hit a number of workouts as a team. No winner."), metric == "workouts") { metric = "workouts" }
                                choice("🔁", null, tr("Sets together"), tr("Hit a number of working sets as a team."), metric == "sets") { metric = "sets" }
                            } else {
                                choice("🏋️", null, tr("Most workouts"), tr("Whoever trains more days wins"), metric == "workouts") { metric = "workouts" }
                                choice("🔁", null, tr("Most sets"), tr("Total working sets"), metric == "sets") { metric = "sets" }
                                Text(tr("Fair fight (against your own past) runs every month for your crew, on its own."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                        }
                        else -> {
                            Text(tr("How long?"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            Text(tr("Step 3 of 3 · with {0}", withName), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (if (group) listOf(7, 14, 30) else listOf(3, 7, 14)).forEach { d ->
                                    androidx.compose.material3.FilterChip(selected = days == d, onClick = { days = d; target = target.coerceAtMost((if (metric == "sets") 90 else 3) * d) }, label = { Text(tr("{0} days", d)) })
                                }
                            }
                            if (group) {
                                androidx.compose.material3.OutlinedTextField(title, { title = it.filter { c -> c != '\n' }.take(40) }, label = { Text(tr("Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr("Goal: {0}", if (metric == "sets") tr("{0} sets", target) else tr("{0} workouts", target)), modifier = Modifier.weight(1f))
                                    TextButton(onClick = { target = (target - if (metric == "sets") 10 else 1).coerceAtLeast(1) }) { Text("−") }
                                    TextButton(onClick = { target = (target + if (metric == "sets") 10 else 1).coerceAtMost(maxTarget) }) { Text("+") }
                                }
                                Text(tr("1 to {0}", maxTarget), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            } else {
                                Text(tr("They have 3 days to accept. Only workouts logged live count."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                            error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
                Button(
                    onClick = {
                        if (step < 3) { step++; return@Button }
                        val w = who ?: return@Button
                        busy = true; error = null
                        scope.launch {
                            val e = if (w.first == "") vm.createOwnChallenge(title.trim(), metric, target.coerceIn(1, maxTarget), days) else vm.startDuel(w.first, metric, days)
                            busy = false
                            if (e == null) onDismiss() else error = e
                        }
                    },
                    enabled = !busy && who != null && (step < 3 || !group || title.trim().length >= 3),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 54.dp),
                ) { Text(when (step) { 1 -> tr("Next: what"); 2 -> tr("Next: how long"); else -> if (group) tr("Make the challenge") else tr("Send the challenge") }, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

@Composable
private fun HubCard(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val inner = @Composable { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } }
    if (onClick != null) Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) { inner() }
    else Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) { inner() }
}

@Composable
private fun HubLabel(text: String, dot: Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (dot != null) Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun HighlightRow(vm: MainViewModel, h: IroncueApi.ActivityItem, onUser: (String) -> Unit) {
    var sent by remember(h.postId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val name = h.displayName ?: h.username.orEmpty()
        Surface(onClick = { h.username?.let(onUser) }, shape = CircleShape, color = Color.Transparent) { PersonAvatar(name, 36) }
        Column(Modifier.weight(1f)) {
            Text(tr("{0} · new record", name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            h.title?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        FilledTonalButton(
            enabled = !sent,
            onClick = { sent = true; scope.launch { vm.withAccount { IroncueApi.react(it, h.postId!!, "fire", true) } } },
            colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(containerColor = GoldBg, contentColor = Gold),
        ) { Text(if (sent) tr("Sent") else tr("Kudos"), fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
private fun FirstStep(n: Int, title: String, sub: String, button: String, primary: Boolean, onClick: () -> Unit) {
    HubCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
                Text("$n", color = Brand.BlueInk, fontWeight = FontWeight.ExtraBold)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            if (primary) Button(onClick = onClick, shape = RoundedCornerShape(12.dp)) { Text(button) }
            else FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(12.dp)) { Text(button) }
        }
    }
}

@Composable
private fun MoreButton(title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = modifier.heightIn(min = 64.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 2)
        }
    }
}

/** Your crew, big: the shared bar, everyone's workouts this week, and Train together. */
@Composable
private fun CrewCard(vm: MainViewModel, onOpen: () -> Unit, onTogether: () -> Unit) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val crew = ps.crew ?: return
    val p = remember(ps.feed, crew) {
        com.repwise.app.engine.CrewGoals.compute(ps.feed.map { com.repwise.app.engine.PairSession(it.userId, it.startedAt) }, crew.members.map { it.id }, crew.weeklyGoal, System.currentTimeMillis(), since = crew.createdAt)
    }
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("YOUR CREW"), style = MaterialTheme.typography.labelMedium, color = Brand.Link, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(tr("{0} of {1} together this week", p.total, p.weeklyGoal), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            BarbellPicture("crew", Modifier.fillMaxWidth().height(150.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                crew.members.sortedByDescending { p.perMember[it.id] ?: 0 }.take(4).forEach { m ->
                    val n = p.perMember[m.id] ?: 0
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                        PersonAvatar(m.name, 48)
                        Text(if (m.id == ps.myId) tr("You") else m.name.substringBefore(' '), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (n == 1) tr("1 workout") else tr("{0} workouts", n), style = MaterialTheme.typography.bodySmall, color = if (n > 0) Brand.Up else Brand.Muted, maxLines = 1)
                    }
                }
            }
            Button(onClick = onTogether, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(tr("Train together"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold) }
        }
    }
}
