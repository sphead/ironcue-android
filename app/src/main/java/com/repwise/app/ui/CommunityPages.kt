package com.repwise.app.ui

import android.content.Intent
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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

/*
 * Community's main page and the pages behind it, as approved on Dec 21. Same as iOS CommunityPages.swift.
 */

/**
 * Community's top part, above the feed: requests, your crew's bar (or "Your plate is on. Who's next?"), who's training
 * now, something worth a cheer, then Compete, Boards and Train together.
 */
@Composable
fun CommunityTop(
    vm: MainViewModel, onUser: (String) -> Unit, onSearch: () -> Unit, onInvite: () -> Unit, onCrew: () -> Unit, onCompete: () -> Unit, onBoards: () -> Unit, onMonthly: () -> Unit, onGoToWorkout: () -> Unit,
) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val duels by vm.duels.collectAsStateWithLifecycle()
    var together by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshFriends(); vm.loadDuels(); vm.loadChallenges() }
    val prefs = LocalContext.current.getSharedPreferences("community", android.content.Context.MODE_PRIVATE)
    var closed by remember { mutableStateOf(prefs.getBoolean("crewRowClosed", false)) }
    val challenges by vm.communityChallenges.collectAsStateWithLifecycle()
    // This month's challenge: the workouts one first, something to join on your own.
    val month = challenges?.list?.let { l -> l.firstOrNull { it.kind == "workouts" } ?: l.firstOrNull() }
    val monthName = java.time.LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.getDefault()).replaceFirstChar { it.uppercase() }
    val crew = ps.crew?.takeIf { it.members.size > 1 }
    val open = duels?.list.orEmpty().filter { it.status != "done" }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FriendRequestBanner(vm)
        if (crew != null) CrewRow(vm, onCrew) { together = true }
        else if (!closed) StartCrewRow(onOpen = onCrew, onInvite = onInvite) { closed = true; prefs.edit().putBoolean("crewRowClosed", true).apply() }
        TrainingNowStrip(vm, onAdd = onSearch, onGoToWorkout = onGoToWorkout)
        WorthACheer(vm, onUser)
        // One row of small buttons; it runs to both edges of the screen.
        Row(
            Modifier.layout { m, c ->
                val side = 18.dp.roundToPx()
                val p = m.measure(c.copy(minWidth = 0, maxWidth = c.maxWidth + side * 2))
                layout(c.maxWidth, p.height) { p.place(-side, 0) }
            }.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            month?.let { c ->
                HubChip(Icons.Filled.EmojiEvents, if (c.joined) tr("{0}: {1} of {2}", monthName, minOf(c.progress, c.target), c.target)
                    else tr("{0} challenge", if (com.repwise.app.engine.I18n.lang == "en") monthName else monthName.lowercase()), hot = true, onClick = onMonthly)
            }
            HubChip(Icons.Filled.SportsScore, tr("Compete"), count = open.size, onClick = onCompete)
            HubChip(Icons.Filled.Leaderboard, tr("Boards"), onClick = onBoards)
            HubChip(Icons.Filled.Groups, tr("Train together")) { together = true }
            if (closed && crew == null) HubChip(Icons.Filled.GroupAdd, tr("Start a crew"), onClick = onCrew)
        }
    }
    if (together) TrainTogetherScreen(vm, onDismiss = { together = false }, onStarted = onGoToWorkout)
}

/** A small button: an icon, a word, and a count when something's waiting. */
@Composable
private fun HubChip(icon: ImageVector, title: String, count: Int = 0, hot: Boolean = false, onClick: () -> Unit) =
    Surface(onClick = onClick, shape = CircleShape, color = if (hot) Brand.BlueSoft else Brand.Card, border = BorderStroke(1.dp, if (hot) Brand.BlueBorder else Brand.Line), modifier = Modifier.heightIn(min = 44.dp)) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, Modifier.size(18.dp), tint = if (hot) Brand.BlueInk else Brand.Link)
            Text(title, style = MaterialTheme.typography.labelLarge, color = if (hot) Brand.BlueInk else Brand.Ink, maxLines = 1)
            if (count > 0) Box(Modifier.heightIn(min = 20.dp).clip(CircleShape).background(Brand.Blue).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
                Text("$count", color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }

/** One slim row at the top of Community: a small plate, a title with a line under it, and one button. */
@Composable
private fun SlimRow(title: String, sub: String, button: String, onOpen: () -> Unit, onAction: () -> Unit, onClose: (() -> Unit)? = null, art: @Composable () -> Unit) =
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = Brand.Card, contentColor = Brand.Ink, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 66.dp).padding(start = 12.dp, end = if (onClose == null) 12.dp else 2.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            art()
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Small(sub)
            }
            Button(onClick = onAction, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 16.dp)) { Text(button, maxLines = 1) }
            if (onClose != null) IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) { Icon(Icons.Filled.Close, tr("Close"), Modifier.size(18.dp), tint = Brand.Muted) }
        }
    }

/** No crew yet: your half of a plate, waiting for a friend's. The big plate is on the crew page. */
@Composable
private fun StartCrewRow(onOpen: () -> Unit, onInvite: () -> Unit, onClose: () -> Unit) =
    SlimRow(tr("Start a crew"), tr("You both get Pro days"), tr("Invite"), onOpen, onInvite, onClose) { HalvesView(Modifier.size(54.dp, 46.dp)) }

/** Your crew in one row: this week's plate, how far you are together, and Train. */
@Composable
private fun CrewRow(vm: MainViewModel, onOpen: () -> Unit, onTogether: () -> Unit) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val crew = ps.crew ?: return
    val p = remember(ps.feed, crew) {
        com.repwise.app.engine.CrewGoals.compute(ps.feed.map { com.repwise.app.engine.PairSession(it.userId, it.startedAt) }, crew.active.map { it.id }, crew.weeklyGoal, System.currentTimeMillis(), since = crew.createdAt)
    }
    SlimRow(tr("Your crew"), tr("{0} of {1} workouts together", p.total, p.weeklyGoal), tr("Train"), onOpen, onTogether) {
        CrewPlateView(crewParts(crew, ps.myId, p.perMember), Modifier.size(46.dp))
    }
}

/** Each person's part of the crew plate, 0 to 1: their own weekly target when they show it, else an equal share of the goal. */
internal fun crewParts(crew: IroncueApi.Crew, myId: String?, done: Map<String, Int>): List<Float> {
    val share = maxOf(1, (crew.weeklyGoal + crew.active.size - 1) / maxOf(crew.active.size, 1))
    return crewOrder(crew, myId).map { m -> minOf(1f, (done[m.id] ?: 0).toFloat() / maxOf(1, m.target ?: share)) }
}

/** A friend's record or first workout back, with one-tap emoji. Only people you follow or your crew. */
@Composable
private fun WorthACheer(vm: MainViewModel, onUser: (String) -> Unit) {
    val items by vm.activity.collectAsStateWithLifecycle()
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val sent = remember { mutableStateMapOf<String, String>() }
    val scope = rememberCoroutineScope()
    val since = System.currentTimeMillis() - 48 * 3_600_000L
    val back = ps.crew?.members.orEmpty().filter { it.back && it.id != ps.myId }.mapNotNull { m -> fs.friends.firstOrNull { it.id == m.id }?.username }.toSet()
    val fresh = items.filter { it.at > since && it.postId != null && it.username != null && (it.kind == "record" || (it.kind == "post" && it.username in back)) }
        .distinctBy { it.username }.sortedByDescending { it.username in back }.take(2)
    if (fresh.isEmpty()) return
    RedCard {
        Label(tr("Worth a cheer"))
        fresh.forEach { h ->
            val name = h.displayName ?: h.username.orEmpty()
            val id = h.postId ?: return@forEach
            PersonRow(
                if (h.username in back) tr("{0} is back after a break", name) else tr("{0} set a record", name),
                if (h.username in back) tr("Say welcome back") else h.title, h.username, onClick = { h.username?.let(onUser) }, person = name,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("strong" to "💪", "fire" to "🔥", "clap" to "👏").forEach { (k, e) ->
                    val on = sent[id] == k
                    Surface(
                        onClick = { if (sent[id] == null) { sent[id] = k; scope.launch { val r = vm.withAccount { IroncueApi.react(it, id, k, true) }; if (r !is IroncueApi.Result.Ok) sent.remove(id) } } },
                        shape = CircleShape, color = if (on) Brand.BlueSoft else Brand.Chip, border = BorderStroke(1.dp, if (on) Brand.BlueBorder else Brand.Line),
                        modifier = Modifier.weight(1f).height(44.dp).semantics { selected = on; contentDescription = tr("Send {0}", e) },
                    ) { Box(contentAlignment = Alignment.Center) { Text(e, fontSize = 18.sp, modifier = Modifier.clearAndSetSemantics {}) } }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- training now, friends, requests

/** Friends training right now: a card each, with Join. Nothing when nobody is. */
@Composable
fun TrainingNowStrip(vm: MainViewModel, onAdd: () -> Unit, onGoToWorkout: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    var joining by remember { mutableStateOf<IroncueApi.LiveSession?>(null) }
    LaunchedEffect(Unit) { vm.refreshFriends() }
    fs.trainingNow.take(3).forEach { f -> val live = f.live ?: return@forEach; RedCard { FriendLiveRow(f, live, fs, onCancel = { vm.cancelFriendRequest(live.session.id) }) { joining = live.session } } }
    joining?.let { s -> JoinFriendScreen(vm, s, workoutRunning = active != null, onDismiss = { joining = null }, onJoined = { joining = null; onGoToWorkout() }) }
}

@Composable
private fun FriendLiveRow(f: IroncueApi.Friend, live: IroncueApi.FriendLive, fs: com.repwise.app.partner.FriendsState, onCancel: () -> Unit, onJoin: () -> Unit) {
    val st = fs.asked[live.session.id] ?: live.status
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box { PersonAvatar(f.name, 48, f.username); LiveDot(12.dp, Modifier.align(Alignment.BottomEnd)) }
        Column(Modifier.weight(1f)) {
            Text(tr("{0} is training", f.name), style = MaterialTheme.typography.titleSmall)
            Small(when {
                st == "quiet" -> tr("Not taking anyone right now")
                st == "pending" -> tr("Waiting for {0} to accept…", f.name)
                live.invited -> tr("Invited you")
                else -> liveLine(live.session)
            })
        }
        if (st == null) Button(onClick = onJoin) { Text(tr("Join")) } else if (st == "pending" || st == "quiet") TextButton(onClick = onCancel) { Text(tr("Cancel")) }
    }
}

/** Friends: who's training, who sees you, alerts, and your friends (star = close friend; press and hold to block or report). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FriendsScreen(vm: MainViewModel, onDismiss: () -> Unit, onGoToWorkout: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val opened by vm.openFriendSession.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var joining by remember { mutableStateOf<IroncueApi.LiveSession?>(null) }
    var reporting by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.refreshFriends() }
    // Opened from a notification: offer that session.
    LaunchedEffect(opened, fs.friends) {
        val id = opened ?: return@LaunchedEffect
        fs.friends.firstNotNullOfOrNull { f -> f.live?.session?.takeIf { it.id == id } }?.let { joining = it; vm.openFriendSession(null) }
    }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.setFriendAlerts(true) }
    FullPage(tr("Training with friends"), onDismiss) {
        fs.message?.let { Small(it, color = Brand.Down) }
        FriendRequestBanner(vm)
        if (fs.trainingNow.isNotEmpty()) {
            Label(tr("Training now"))
            fs.trainingNow.forEach { f -> f.live?.let { l -> RedCard { FriendLiveRow(f, l, fs, onCancel = { vm.cancelFriendRequest(l.session.id) }) { joining = l.session } } } }
        }
        Label(tr("Show me training to"))
        Segments(listOf("all", "close", "nobody").map { it to visibilityLabel(it) }, fs.settings.visibility) { vm.setFriendVisibility(it) }
        Small(tr("They see that you're training and your exercises. Never where you are."))
        Rows(
            { SwitchRow(Icons.Filled.Notifications, tr("Friend alerts"), tr("When they start or ask to join. Never at night."), fs.settings.notify) { on ->
                val needs = on && android.os.Build.VERSION.SDK_INT >= 33 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                if (needs) askNotify.launch(android.Manifest.permission.POST_NOTIFICATIONS) else vm.setFriendAlerts(on)
            } },
            { SwitchRow(Icons.Filled.Star, tr("Close friends join without asking"), tr("Fewer pop-ups during your sets"), fs.settings.closeAuto) { vm.setCloseAuto(it) } },
            if (active != null && fs.settings.visibility != "nobody") ({ SwitchRow(Icons.Filled.Lock, tr("Go invisible for this workout"), tr("Friends won't see this one."), fs.invisible) { vm.setInvisible(it) } }) else null,
        )
        if (!com.repwise.app.push.Push.configured) Small(tr("Alerts aren't available in this version yet."))
        Label(if (fs.friends.isEmpty()) tr("Your friends") else tr("Your friends · {0}", fs.friends.size))
        if (fs.loaded && fs.friends.isEmpty()) EmptyState(
            title = tr("No friends yet"), body = tr("Follow people in Community. When they follow you back, they show up here. Your crew is here too."),
            action = tr("Find people"), onAction = { onDismiss(); vm.openCommunitySearch() },
        )
        if (fs.friends.isNotEmpty()) Rows(*fs.friends.map { f -> @Composable {
            var menu by remember { mutableStateOf(false) }
            Box {
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).combinedClickable(onClick = {}, onLongClick = { if (f.username != null) menu = true }, onLongClickLabel = tr("Block or report")).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box { PersonAvatar(f.name, 44, f.username); if (f.live != null) LiveDot(11.dp, Modifier.align(Alignment.BottomEnd)) }
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Small(listOfNotNull(if (f.close) tr("Close friend") else null, if (f.crew) tr("Crew") else f.username?.let { "@$it" }).joinToString(" · "))
                    }
                    IconButton(onClick = { vm.setCloseFriend(f.id, !f.close) }) {
                        Icon(if (f.close) Icons.Filled.Star else Icons.Outlined.StarOutline, if (f.close) tr("Remove {0} from close friends", f.name) else tr("Make {0} a close friend", f.name), tint = if (f.close) Brand.HotInk else Brand.Muted)
                    }
                }
                f.username?.let { u ->
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(tr("Report")) }, onClick = { menu = false; reporting = u })
                        DropdownMenuItem(text = { Text(tr("Block")) }, onClick = { menu = false; scope.launch { vm.withAccount { IroncueApi.block(it, u, true) }; vm.refreshFriends() } })
                    }
                }
            }
        } }.toTypedArray())
        Small(tr("Friends are people you follow who follow you back, and your crew. Press and hold a name to block or report."))
    }
    joining?.let { s -> JoinFriendScreen(vm, s, workoutRunning = active != null, onDismiss = { joining = null }, onJoined = { joining = null; onDismiss(); onGoToWorkout() }) }
    reporting?.let { u -> ReportDialog(onDismiss = { reporting = null }) { reason -> scope.launch { vm.withAccount { IroncueApi.report(it, null, u, reason) } } } }
}

/** Requests to join: waiting ones (Accept / No) and the ones you said no to in this workout (Let in). */
@Composable
fun RequestsScreen(vm: MainViewModel, onDismiss: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); tick = System.currentTimeMillis(); vm.refreshFriends() } }
    FullPage(tr("Requests"), onDismiss, fluid = true) {
        fs.message?.let { Small(it, color = Brand.Down) }
        if (fs.mine == null) EmptyState(tr("No requests right now"), tr("When you train and friends can see you, their requests to join show up here."))
        else if (fs.pendingRequests.isEmpty() && fs.declinedRequests.isEmpty()) EmptyState(tr("No requests yet"), tr("Friends who see you training can ask to join. You'll get them here."))
        if (fs.pendingRequests.isNotEmpty()) Label(tr("Waiting for you"))
        fs.pendingRequests.forEach { r ->
            RedCard(hot = true) {
                PersonRow(tr("{0} wants to train with you", r.name), if (r.quiet) tr("Arrived quietly: you said no to them a few times lately") else remember(tick, r.at) { askedAgo(r.at) }, size = 48.dp, person = r.name)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { vm.answerFriend(r.userId, true) }, modifier = Modifier.weight(1f)) { Text(tr("Accept")) }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { NoMenu(r.name) { never -> vm.answerFriend(r.userId, false, never) } }
                }
            }
        }
        if (fs.declinedRequests.isNotEmpty()) {
            Label(tr("You said no"))
            Rows(*fs.declinedRequests.map { r -> @Composable { PersonRow(r.name, tr("This workout only")) { OutlinedButton(onClick = { vm.answerFriend(r.userId, true) }) { Text(tr("Let in")) } } } }.toTypedArray())
            NoteCard(Icons.Filled.Schedule, tr("Mistake?"), tr("You can still let them in until this workout ends."))
        }
        UndoNoBar(vm)
    }
}

/**
 * Join someone training now: which workout you do. Their workout (from where they are, or the beginning), your plan
 * for today, a routine or an empty workout. With a workout open: replace it (nothing logged yet), keep it, or add their
 * exercises after yours. Friends get a request and say yes or no; your crew (or an invite) lets you straight in.
 */
@Composable
fun JoinFriendScreen(vm: MainViewModel, session: IroncueApi.LiveSession, workoutRunning: Boolean, onDismiss: () -> Unit, onJoined: () -> Unit, crew: Boolean = false) {
    val check = remember(session.id) { vm.joinCheck(session) }
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val sets by vm.activeSets.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val programView by vm.programView.collectAsStateWithLifecycle()
    val name = session.hostName.ifBlank { tr("your friend") }
    val at = if (session.plan.isEmpty()) 0 else check.hostIndex.coerceIn(0, session.plan.size - 1)
    val logged = sets.count { it.completed }
    val picks = when {
        active == null -> if (session.plan.isEmpty()) listOf("plan", "routine", "empty") else listOf("theirs", "plan", "routine", "empty")
        logged == 0 -> if (session.plan.isEmpty()) listOf("keep") else listOf("theirs", "keep")
        else -> if (session.plan.isEmpty()) listOf("keep") else listOf("append", "keep")
    }
    var pick by remember { mutableStateOf<String?>(null) }
    var fromStart by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf(true) }
    var routineId by remember { mutableStateOf<Long?>(null) }
    val chosen = pick?.takeIf { it in picks } ?: picks.first()
    val invited = fs.friends.firstOrNull { it.id == session.hostId }?.live?.invited == true
    fun choice(p: String): MainViewModel.JoinChoice = when (p) {
        "theirs" -> MainViewModel.JoinChoice.Theirs(fromStart)
        "routine" -> (routineId ?: routines.firstOrNull()?.id)?.let { MainViewModel.JoinChoice.Routine(it) } ?: MainViewModel.JoinChoice.Plan
        "empty" -> MainViewModel.JoinChoice.Empty
        "keep" -> MainViewModel.JoinChoice.Keep
        "append" -> MainViewModel.JoinChoice.Append
        else -> MainViewModel.JoinChoice.Plan
    }
    FullPage(tr("Join {0}", name), onDismiss, bottom = {
        BigButton(when (chosen) {
            "theirs" -> tr("Join with {0}'s workout", name)
            "routine" -> tr("Join with this routine")
            "empty" -> tr("Join with an empty workout")
            "keep" -> tr("Join with {0}", active?.title ?: tr("your workout"))
            "append" -> tr("Join and add their exercises")
            else -> tr("Join with your plan")
        }) {
            val c = choice(chosen)
            if (crew) vm.joinTrainTogether(session, c, onJoined)
            else vm.askToJoinFriend(session, c, chosen == "theirs" && count && check.programDay != null, onJoined)
            onDismiss()
        }
    }) {
        RedCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PersonAvatar(name, 56)
                Column(Modifier.weight(1f)) {
                    Text(tr("{0} is training", name), style = MaterialTheme.typography.titleLarge)
                    Small(listOfNotNull(session.title.ifBlank { null }, if (session.plan.isNotEmpty()) tr("exercise {0} of {1}", at + 1, session.plan.size) else null).joinToString(" · "))
                }
            }
            if (session.plan.isNotEmpty()) Meter((at + 1f) / session.plan.size)
        }
        if (active != null && logged > 0) Small(tr("You've already started {0}: {1} sets logged. They're never deleted.", active?.title ?: "", logged))
        Label(tr("Which workout?"))
        picks.forEach { p ->
            val (icon, title, sub) = when (p) {
                "theirs" -> Triple(Icons.Filled.Groups, tr("{0}'s workout", name) + (if (session.title.isBlank()) "" else " · " + session.title),
                    if (active != null) tr("Replaces {0}. You haven't logged anything yet.", active?.title ?: "") else tr("Their exercises, your own weights. An extra session: your program waits."))
                "plan" -> Triple(Icons.Filled.FitnessCenter, tr("Your plan for today") + (plan?.let { " · " + it.title } ?: ""),
                    listOfNotNull(programView?.takeIf { !it.locked }?.program?.name, tr("you'll see each other's sets")).joinToString(" · "))
                "routine" -> Triple(Icons.AutoMirrored.Filled.List, tr("One of your routines"), if (routines.isEmpty()) tr("You don't have any routines yet") else routines.take(3).joinToString(", ") { it.name })
                "empty" -> Triple(Icons.Filled.Add, tr("Empty workout"), tr("Add exercises as you go"))
                "keep" -> Triple(Icons.Filled.FitnessCenter, tr("Keep {0}", active?.title ?: tr("your workout")), tr("The workout you have open. You'll see each other's sets."))
                else -> Triple(Icons.Filled.Add, tr("Add their exercises after yours"), tr("Your sets stay. Their exercises come next."))
            }
            if (p == "routine" && routines.isEmpty()) return@forEach
            ChoiceCard(icon, title, sub, chosen == p) { pick = p }
            if (chosen == p && p == "theirs" && at > 0) Segments(listOf(false to tr("Start where they are"), true to tr("From the beginning")), fromStart) { fromStart = it }
            if (chosen == p && p == "routine") Chips(routines.map { it.id to it.name }, { it == (routineId ?: routines.first().id) }) { routineId = it }
        }
        if (chosen == "theirs") {
            check.programDay?.let { day ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Small(if (count) tr("Counts as your {0} day", day) else tr("Doesn't count as a program day"), Modifier.weight(1f))
                    TextButton(onClick = { count = !count }) { Text(tr("Change")) }
                }
            }
            if (check.recovery.isNotEmpty()) Small(tr("You trained {0} yesterday. Go lighter.", check.recovery.joinToString(tr(" and ")) { it.label.lowercase() }), color = Brand.Warn)
        }
        if (!crew && !invited) Small(tr("{0} gets a request and says yes or no.", name))
    }
}

/**
 * Train together: what you're training (when nothing is open yet), then who's invited: your crew and people you both
 * follow. Invited people join without asking and can do your workout or their own.
 */
@Composable
fun TrainTogetherScreen(vm: MainViewModel, preselect: Set<String> = emptySet(), onDismiss: () -> Unit, onStarted: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    var pick by remember { mutableStateOf("plan") }
    var routineId by remember { mutableStateOf<Long?>(null) }
    var chosen by remember { mutableStateOf(preselect) }
    LaunchedEffect(Unit) { vm.refreshFriends() }
    val names = fs.friends.filter { it.id in chosen }.map { it.name }
    val what = when (pick) {
        "plan" -> plan?.title ?: tr("your workout")
        "empty" -> tr("an empty workout")
        else -> routines.firstOrNull { it.id == (routineId ?: routines.firstOrNull()?.id) }?.name ?: tr("your routine")
    }
    FullPage(tr("Train together"), onDismiss, bottom = {
        BigButton(when {
            active != null -> if (names.size == 1) tr("Invite 1 person") else tr("Invite {0} people", names.size)
            names.isEmpty() -> tr("Start {0}", what)
            names.size == 1 -> tr("Start {0} and invite {1}", what, names[0])
            else -> tr("Start {0} and invite {1} people", what, names.size)
        }, enabled = active == null || chosen.isNotEmpty()) {
            val start = when (pick) {
                "empty" -> MainViewModel.StartChoice.Empty
                "routine" -> (routineId ?: routines.firstOrNull()?.id)?.let { MainViewModel.StartChoice.Routine(it) } ?: MainViewModel.StartChoice.Plan
                else -> MainViewModel.StartChoice.Plan
            }
            vm.inviteToTrain(chosen.toList(), start, onStarted)
            onDismiss()
        }
    }) {
        Small(if (active == null) tr("Each of you uses your own weights and sees the other's sets live.") else tr("Invite people to join this workout live. Each of you uses your own weights."))
        if (active == null) {
            Label(tr("1 · WHAT ARE YOU TRAINING?"))
            ChoiceCard(Icons.Filled.FitnessCenter, tr("Today's plan"), plan?.let { it.title + " · " + tr("{0} exercises", it.items.size) } ?: "", pick == "plan") { pick = "plan" }
            if (routines.isNotEmpty()) {
                ChoiceCard(Icons.AutoMirrored.Filled.List, tr("A routine"), tr("Pick one of your {0} routines", routines.size), pick == "routine") { pick = "routine" }
                if (pick == "routine") Chips(routines.map { it.id to it.name }, { it == (routineId ?: routines.first().id) }) { routineId = it }
            }
            ChoiceCard(Icons.Filled.Add, tr("Empty workout"), tr("Add exercises as you go"), pick == "empty") { pick = "empty" }
        }
        Label(if (active == null) tr("2 · WHO'S INVITED?") else tr("WHO'S INVITED?"))
        if (fs.loaded && fs.friends.isEmpty()) Small(tr("Nobody to invite yet. Your crew and people you both follow show up here."))
        if (fs.friends.isNotEmpty()) Rows(*fs.friends.sortedByDescending { it.crew }.map { f -> @Composable {
            val on = f.id in chosen
            Box(Modifier.semantics { selected = on; role = Role.Checkbox }) {
                PersonRow(f.name, if (f.crew) tr("Your crew") else tr("You both follow each other"), f.username, onClick = { chosen = if (on) chosen - f.id else if (chosen.size < 5) chosen + f.id else chosen }) { Tick(on) }
            }
        } }.toTypedArray())
        Small(tr("They can do your workout or their own. Up to 5 people."))
        fs.message?.let { Small(it, color = Brand.Down) }
    }
}

// ---------------------------------------------------------------- duels and challenges

/** Two people face to face. */
@Composable
private fun Versus(vm: MainViewModel, name: String, user: String?) {
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        PersonAvatar(me?.displayName ?: tr("You"), 74, me?.username)
        Text("VS", style = numberStyle(40), color = Brand.Link)
        PersonAvatar(name, 74, user)
    }
}

/** Pick a duel (what and how long) and send the invite. */
@Composable
fun StartDuelDialog(vm: MainViewModel, username: String, displayName: String, onDismiss: () -> Unit) {
    var metric by remember { mutableStateOf("sets") }
    var days by remember { mutableStateOf(7) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var sent by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    FullPage(tr("Duel {0}", displayName), onDismiss) {
        Versus(vm, displayName, username)
        if (sent) {
            BigTitle(tr("Duel sent"), tr("They have 3 days to accept. Only workouts logged live count."))
            BigButton(tr("Done"), onClick = onDismiss)
            return@FullPage
        }
        Label(tr("Who does more?"))
        Segments(listOf("sets", "workouts").map { it to metricName(it) }, metric) { metric = it }
        Label(tr("How long?"))
        Segments(listOf(3, 7, 14).map { it to tr("{0} days", it) }, days) { days = it }
        NoteCard(Icons.Filled.Schedule, tr("They have 3 days to accept. Only workouts logged live count."))
        error?.let { Small(it, color = Brand.Down) }
        BigButton(tr("Send duel"), enabled = !busy) {
            busy = true; error = null
            scope.launch { val e = vm.startDuel(username, metric, days); busy = false; if (e == null) sent = true else error = e }
        }
    }
}

/** You against a friend: this week's sets per muscle group, bars growing from the middle, and the two bodies. */
@Composable
fun CompareDialog(vm: MainViewModel, username: String, onDismiss: () -> Unit) {
    var data by remember { mutableStateOf<IroncueApi.Compare?>(null) }
    var failed by remember { mutableStateOf(false) }
    var duel by remember { mutableStateOf(false) }
    LaunchedEffect(username) { when (val r = vm.withAccount { IroncueApi.compare(it, username) }) { is IroncueApi.Result.Ok -> data = r.value; else -> failed = true } }
    val d = data
    FullPage(d?.let { tr("You vs {0}", it.displayName) } ?: tr("Compare"), onDismiss) {
        if (failed) { EmptyState(tr("Can't compare"), tr("You can't compare with this person. They choose who can, in their profile.")); return@FullPage }
        if (d == null) { Skeleton(); return@FullPage }
        val me by vm.socialProfile.collectAsStateWithLifecycle()
        fun groups(m: Map<String, Int>) = Radar.axes.associateWith { m[it.name.lowercase()] ?: 0 }
        val you = groups(d.you); val them = groups(d.them)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PersonAvatar(me?.displayName ?: tr("You"), 52, me?.username); Text(tr("You"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text(d.displayName, style = MaterialTheme.typography.titleLarge); PersonAvatar(d.displayName, 52, username)
        }
        if (you.values.sum() + them.values.sum() == 0) { EmptyState(tr("Nothing to compare yet"), tr("No sets logged by either of you this week yet.")); return@FullPage }
        RedCard {
            Small(tr("Sets this week"), Modifier.fillMaxWidth(), center = true)
            Radar.axes.forEach { g ->
                val a = you.getValue(g); val b = them.getValue(g)
                MirrorRow(g.label, a.toDouble(), b.toDouble(), "$a", "$b")
            }
        }
        // Both of you on the 3D bodies.
        RedCard { CrewBodies(vm, d.you, d.them, d.displayName) }
        BigButton(tr("Start a duel"), quiet = true) { duel = true }
    }
    if (duel && d != null) StartDuelDialog(vm, username, d.displayName) { duel = false }
}

/** The other person's colour in duels and comparisons. */
internal val Them = Color(0xFF7C4DBC)

/** "Make a challenge" in 3 steps: who (a friend, or a group of people who follow you), what, and how long. */
@Composable
fun ChallengeMakerDialog(vm: MainViewModel, group: Boolean = false, onDismiss: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(1) }
    var who by remember { mutableStateOf<Pair<String, String>?>(if (group) "" to "" else null) }   // (username, name); ("", group)
    var metric by remember { mutableStateOf("workouts") }
    var days by remember { mutableStateOf(if (group) 14 else 7) }
    var target by remember { mutableStateOf(8) }
    var title by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.refreshFriends() }
    val isGroup = who?.first == ""
    val people = fs.friends.filter { it.username != null }
    val maxTarget = (if (metric == "sets") 90 else 3) * days
    val withName = if (isGroup) tr("a group") else who?.second ?: ""
    FullPage(tr("Make a challenge"), { if (step == 1) onDismiss() else step-- }, bottom = {
        BigButton(when (step) { 1 -> tr("Next: what"); 2 -> tr("Next: how long"); else -> if (isGroup) tr("Make the challenge") else tr("Send the challenge") },
            enabled = !busy && who != null && (step < 3 || !isGroup || title.trim().length >= 3)) {
            if (step < 3) { step++; return@BigButton }
            val w = who ?: return@BigButton
            busy = true; error = null
            scope.launch {
                val e = if (w.first == "") vm.createOwnChallenge(title.trim(), metric, target.coerceIn(1, maxTarget), days) else vm.startDuel(w.first, metric, days)
                busy = false
                if (e == null) onDismiss() else error = e
            }
        }
    }) {
        Small(if (step == 1) tr("Step {0} of 3", 1) else tr("Step {0} of 3 · with {1}", step, withName))
        Meter(step / 3f)
        Text(when (step) { 1 -> tr("Who?"); 2 -> tr("What's the challenge?"); else -> tr("How long?") }, style = MaterialTheme.typography.headlineMedium)
        when (step) {
            1 -> {
                ChoiceCard(Icons.Filled.Groups, tr("A group"), tr("Make a goal people who follow you can join"), isGroup) { who = "" to ""; metric = "workouts"; days = 14 }
                if (people.isEmpty()) Small(tr("People you both follow show up here."))
                else Rows(*people.map { f -> @Composable {
                    PersonRow(f.name, if (f.crew) tr("Your crew") else tr("You both follow each other"), f.username, onClick = { who = f.username!! to f.name; days = 7 }) { Tick(who?.first == f.username) }
                } }.toTypedArray())
            }
            2 -> if (isGroup) {
                ChoiceCard(Icons.Filled.Groups, tr("Workouts together"), tr("Hit a number of workouts as a team. No winner."), metric == "workouts") { metric = "workouts" }
                ChoiceCard(Icons.Filled.FitnessCenter, tr("Sets together"), tr("Hit a number of working sets as a team."), metric == "sets") { metric = "sets" }
            } else {
                ChoiceCard(Icons.Filled.CalendarMonth, tr("Most workouts"), tr("Whoever trains more days wins"), metric == "workouts") { metric = "workouts" }
                ChoiceCard(Icons.Filled.EmojiEvents, tr("Most sets"), tr("Total working sets"), metric == "sets") { metric = "sets" }
                Small(tr("Fair fight (against your own past) runs every month for your crew, on its own."))
            }
            else -> {
                Segments((if (isGroup) listOf(7, 14, 30) else listOf(3, 7, 14)).map { it to tr("{0} days", it) }, days) { d -> days = d; target = target.coerceAtMost((if (metric == "sets") 90 else 3) * d) }
                if (isGroup) {
                    OutlinedTextField(title, { title = it.filter { c -> !c.isISOControl() }.take(40) }, Modifier.fillMaxWidth(), label = { Text(tr("Name")) }, singleLine = true)
                    val by = if (metric == "sets") 10 else 1
                    BigStepper(tr("Goal"), "$target", if (metric == "sets") tr("sets") else tr("workouts"), tr("1 to {0}", maxTarget), tr("Less"), tr("More"), { target = (target - by).coerceAtLeast(1) }, { target = (target + by).coerceAtMost(maxTarget) })
                } else NoteCard(Icons.Filled.Schedule, tr("They have 3 days to accept. Only workouts logged live count."))
                error?.let { Small(it, color = Brand.Down) }
            }
        }
    }
}

// ---------------------------------------------------------------- crew: start, invite, join

/** Start a crew: you and two empty places, share the link or show the QR code, or use a friend's code. */
@Composable
internal fun StartCard(vm: MainViewModel, ps: com.repwise.app.partner.PartnerState, pro: Boolean, onPro: () -> Unit) {
    val context = LocalContext.current
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    var code by remember { mutableStateOf("") }
    var then by remember { mutableStateOf("") }
    var qr by remember { mutableStateOf(false) }
    val invite = ps.invite
    // The link is made on the first tap; then the thing you tapped happens.
    LaunchedEffect(invite?.code) { if (invite != null) { if (then == "share") shareCrewLink(context, invite) else if (then == "qr") qr = true; then = "" } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HalvesView(Modifier.fillMaxWidth().height(190.dp))
        BigTitle(tr("You have half a plate"), tr("Invite a friend and they bring the other half."))
        BigTitle(tr("A few friends, one weekly goal"), tr("Share workouts, cheer each other on and train live. Members never pay."))
        if (!pro) TextButton(onClick = onPro, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(tr("Free: 1 partner. Pro: crews of up to 6.")) }
        BigButton(tr("Share invite link"), enabled = !ps.busy) { if (invite != null) shareCrewLink(context, invite) else { then = "share"; vm.createCrewInvite() } }
        BigButton(if (qr) tr("Hide QR code") else tr("Show QR code"), enabled = !ps.busy, quiet = true) { if (invite != null) qr = !qr else { then = "qr"; vm.createCrewInvite() } }
        if (invite != null) InviteCode(invite, qr, ps.busy) { vm.createCrewInvite(fresh = true) }
        RedCard {
            Text(tr("Have a code?"), style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' || c == ' ' }.take(9) }, Modifier.weight(1f), singleLine = true, placeholder = { Text(tr("Invite code")) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Characters),
                )
                OutlinedButton(onClick = { vm.joinCrew(code) }, enabled = !ps.busy && code.count { it.isLetterOrDigit() } == 8, modifier = Modifier.heightIn(min = 54.dp)) { Text(tr("Join")) }
            }
        }
    }
}

private fun crewUrl(i: IroncueApi.Invite) = i.url.ifBlank { "https://ironcue.app/join/?c=${i.code}" }
private fun shareCrewLink(context: android.content.Context, i: IroncueApi.Invite) {
    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tr("Train with me on Ironcue! Join my crew: {0}", crewUrl(i))), null)) }
}

/** The code (and its QR picture) for a crew invite. */
@Composable
private fun InviteCode(invite: IroncueApi.Invite, qr: Boolean, busy: Boolean, onNewLink: () -> Unit) = RedCard {
    if (qr) {
        val url = crewUrl(invite); val picture = remember(url) { qrBitmap(url, 640) }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White) { Image(picture, contentDescription = tr("QR code for the invite link"), modifier = Modifier.size(240.dp).padding(12.dp)) }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(tr("Code"), Brand.Link)
            Text(invite.code.chunked(4).joinToString("-"), style = numberStyle(36), modifier = Modifier.semantics { contentDescription = invite.code.toCharArray().joinToString(" ") })
        }
        TextButton(onClick = onNewLink, enabled = !busy) { Text(tr("New link")) }
    }
    Small(tr("It works for 7 days, for {0} more people.", (invite.maxMembers - invite.members).coerceAtLeast(1)))
}

/** On Manage crew: share the link, show the QR code, and the code itself. */
@Composable
internal fun InviteCard(invite: IroncueApi.Invite, onNewLink: () -> Unit, busy: Boolean) {
    val context = LocalContext.current
    var qr by remember { mutableStateOf(false) }
    BigButton(tr("Share invite link")) { shareCrewLink(context, invite) }
    BigButton(if (qr) tr("Hide QR code") else tr("Show QR code"), quiet = true) { qr = !qr }
    InviteCode(invite, qr, busy, onNewLink)
}

/** You opened a crew link: the shared bar, what a crew is, and Join. */
@Composable
internal fun PendingJoinCard(vm: MainViewModel, code: String, busy: Boolean, inCrew: Boolean) = Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    HalvesView(Modifier.fillMaxWidth().height(230.dp))
    Label(tr("Crew invite"), Brand.Link)
    Text(tr("A friend has the other half"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Small(if (inCrew) tr("You're already in a crew. Leave it first to join another one.") else tr("Share workouts, one weekly goal and live sessions. Free for you, always."), Modifier.fillMaxWidth(), center = true)
    BigButton(tr("Join"), enabled = !busy && !inCrew) { vm.joinCrew(code) }
    LineButton(tr("Not now")) { vm.setPendingJoinCode(null) }
}

/** Right after joining: who's in it, what you follow together, and what you share. */
@Composable
fun CrewWelcomeDialog(crew: IroncueApi.Crew, myId: String?, share: Boolean, onShare: (Boolean) -> Unit, onStart: () -> Unit, onDismiss: () -> Unit) {
    val owner = crew.members.firstOrNull { it.id == crew.ownerId }?.name ?: tr("your friend")
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Page {
            PageBody(Modifier.padding(top = 24.dp)) {
                var joined by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { kotlinx.coroutines.delay(500); joined = true }
                HalvesView(Modifier.fillMaxWidth().height(230.dp), joined)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Label(tr("Welcome to the crew"), Brand.Link) }
                BigTitle(tr("You and {0} have a whole plate", owner), crew.program?.let { p -> com.repwise.app.engine.ProgramCatalog.byId(p.id)?.let { it.name + tr(", {0} days a week. Same exercises, your own weights.", p.daysPerWeek) } }
                    ?: if (crew.sync != null) tr("The crew trains on the same days. Same split, your own weights.") else tr("Everyone trains their own program, and you see each other's workouts."))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) { crewOrder(crew, myId).take(6).forEachIndexed { i, m -> CrewAvatar(m.name, crewColor(i), 48) } }
                Rows({ SwitchRow(null, tr("Share my workouts with the crew"), tr("A summary only: title, time, sets, total weight and best sets. Never your body log or health answers."), share, onChange = onShare) })
                BigButton(tr("Start training"), onClick = onStart)
                LineButton(tr("Later"), onClick = onDismiss)
            }
        }
    }
}

/** Back and title for a page inside Community. */
@Composable
internal fun SubPageTitle(title: String, onBack: () -> Unit) = Row(Modifier.heightIn(min = 48.dp).offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) { BackKey(onBack); Text(title, style = MaterialTheme.typography.titleLarge) }

/** Who's in the crew, and Invite someone. */
@Composable
internal fun MembersCard(ps: com.repwise.app.partner.PartnerState, crew: IroncueApi.Crew, pro: Boolean, onPro: () -> Unit, onRemove: (IroncueApi.Member) -> Unit, onInvite: () -> Unit) {
    val out = crew.members.filter { it.paused }
    Label(if (out.isNotEmpty()) tr("Members · {0} active, {1} paused", crew.active.size, out.size) else if (crew.members.size > crew.maxMembers) tr("Members · {0}", crew.members.size) else tr("Members · {0} of {1}", crew.members.size, crew.maxMembers))
    Rows(*(crewOrder(crew, ps.myId) + out).mapIndexed { i, m -> @Composable {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CrewAvatar(m.name, crewColor(i), 44)
            Column(Modifier.weight(1f)) {
                Text(if (m.id == ps.myId) tr("{0} (you)", m.name) else m.name, style = MaterialTheme.typography.titleSmall)
                Small(if (m.paused) tr("Paused") else if (m.id == crew.ownerId) tr("Owner") else tr("Joined {0}", shortDate(m.since)))
            }
            if (ps.isOwner && m.id != ps.myId) TextButton(onClick = { onRemove(m) }) { Text(tr("Remove")) }
        }
    } }.toTypedArray())
    when {
        ps.hasRoom && ps.invite == null -> BigButton(tr("Invite someone"), enabled = !ps.busy, onClick = onInvite)
        !ps.hasRoom && ps.isOwner && !pro -> TextButton(onClick = onPro) { Text(tr("Want a bigger crew? Pro lets you have up to 6 people.")) }
    }
}

// ---------------------------------------------------------------- training together, live

/** Strip at the top of the live workout: one line per session. Tap to see everyone's lane, react or leave. */
@Composable
fun LiveStrip(vm: MainViewModel) {
    val live by vm.liveState.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val l = live ?: return
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(l.events.size) { while (true) { delay(1000); tick++ } }
    val others = remember(l, tick, ps.crew) { crewLive(l, ps.crew, ps.myId) }
    var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = true }, shape = RoundedCornerShape(20.dp), color = Focus.Card, contentColor = Focus.Text, border = BorderStroke(1.dp, Focus.Border), modifier = Modifier.fillMaxWidth().semantics { contentDescription = tr("Show training together") }) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            others.take(3).forEach { (p, _) -> PersonAvatar(p.name, 34) }
            Text(
                when {
                    !l.connected -> tr("Reconnecting…")
                    others.isEmpty() && l.friend -> tr("Waiting for your friend to join")
                    others.isEmpty() -> tr("Waiting for {0} to join", ps.crew?.othersLabel(ps.myId)?.ifBlank { null } ?: tr("your crew"))
                    else -> others.joinToString("  ·  ") { (p, _) -> p.name + " · " + when { p.finished -> tr("finished"); p.restLeft != null -> tr("resting {0}", fmtSeconds(p.restLeft)); else -> whereText(p) } }
                },
                color = Focus.Text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Focus.Muted)
        }
    }
    if (open) LivePage(vm, l, others) { open = false }
}

/** Training together: a lane for you and each friend (sets done, resting, last set), a quick reaction, and Leave. */
@Composable
private fun LivePage(vm: MainViewModel, l: com.repwise.app.partner.LiveState, others: List<Pair<com.repwise.app.engine.LiveProgress, Boolean>>, onDismiss: () -> Unit) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val sets by vm.activeSets.collectAsStateWithLifecycle()
    var detail by remember { mutableStateOf<String?>(null) }
    var leave by remember { mutableStateOf(false) }
    FullPage(tr("Training together"), onDismiss, actions = {
        Text(if (l.connected) tr("Live") else tr("Reconnecting…"), Modifier.padding(end = 10.dp), color = if (l.connected) Brand.Up else Brand.Warn, style = MaterialTheme.typography.labelMedium)
    }) {
        val now = sets.filter { !it.completed }.minByOrNull { it.exerciseOrder * 100 + it.setIndex } ?: sets.lastOrNull()
        val mine = sets.filter { it.exerciseOrder == now?.exerciseOrder }
        val names by vm.exercises.collectAsStateWithLifecycle()
        others.maxByOrNull { it.first.setsDone }?.first?.let { one ->
            val me = sets.count { it.completed }; val theirs = one.setsDone; val name = firstName(one.name)
            RedCard {
                TiltBar(theirs, me)
                Row {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text("$theirs", style = numberStyle(40)); Small(name) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text("$me", style = numberStyle(40)); Small(tr("You")) }
                }
                Text(if (theirs == me) tr("Level. Keep it there!") else if (theirs > me) tr("{0} is {1} sets ahead. Lift to level it.", name, theirs - me) else tr("You're {0} sets ahead of {1}.", me - theirs, name),
                    Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
            }
        }
        if (now != null) Lane(tr("You"), names.firstOrNull { it.id == now.exerciseId }?.let { tr(it.name) } ?: "", mine.count { it.completed }, mine.size, null, true, null)
        if (others.isEmpty()) EmptyState(tr("Nobody's here yet"), if (l.friend) tr("Waiting for your friend to join") else tr("Waiting for {0} to join", ps.crew?.othersLabel(ps.myId)?.ifBlank { null } ?: tr("your crew")))
        others.forEach { (p, online) ->
            Lane(p.name, if (p.finished) tr("Finished · {0} sets", p.setsDone) else (p.current?.let { tr(it) } ?: tr("Getting started")) + (p.restLeft?.let { " · " + tr("resting {0}", fmtSeconds(it)) } ?: ""),
                p.currentDone, p.currentOf, p.last?.let { tr("Last set: {0}", loadText(it)) } ?: tr("Just started"), online) { detail = p.userId }
        }
        if (others.isNotEmpty()) {
            Text(if (others.size == 1) tr("React to {0}'s set", others[0].first.name) else tr("React to everyone"), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("💪", "🔥", "👏").forEach { e ->
                    Surface(onClick = { vm.cheer(e) }, shape = RoundedCornerShape(20.dp), color = Brand.Chip, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.weight(1f).height(56.dp).semantics { contentDescription = tr("Send {0}", e) }) {
                        Box(contentAlignment = Alignment.Center) { Text(e, fontSize = 24.sp, modifier = Modifier.clearAndSetSemantics {}) }
                    }
                }
            }
        }
        BigButton(tr("Back to the workout"), onClick = onDismiss)
        LineButton(tr("Leave the session")) { leave = true }
    }
    detail?.let { id -> val p = others.firstOrNull { it.first.userId == id }?.first; if (p == null) detail = null else LiveDetailSheet(p, l.events, ps.myId, onReact = { e, ex, set -> vm.react(e, p.userId, ex, set) }) { detail = null } }
    if (leave) AlertDialog(onDismissRequest = { leave = false }, title = { Text(tr("Leave the session?")) }, text = { Text(tr("Your workout stays open. You just stop seeing each other's sets.")) },
        confirmButton = { Button(onClick = { leave = false; onDismiss(); vm.leaveLive() }) { Text(tr("Leave the session")) } }, dismissButton = { TextButton(onClick = { leave = false }) { Text(tr("Stay")) } })
}

@Composable
private fun Lane(name: String, sub: String, done: Int, of: Int?, note: String?, online: Boolean, onOpen: (() -> Unit)?) = RedCard(if (onOpen != null) Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onOpen) else Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box { PersonAvatar(name, 48); if (online) LiveDot(11.dp, Modifier.align(Alignment.BottomEnd)) }
        Column(Modifier.weight(1f)) { Text(name, style = MaterialTheme.typography.titleSmall); Small(sub) }
        Text(if (of != null) "$done/$of" else "$done", style = numberStyle(34))
    }
    SetPieces(done, of ?: (done + 1))
    if (note != null) Small(note)
}
