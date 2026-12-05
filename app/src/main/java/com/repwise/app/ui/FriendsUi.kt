package com.repwise.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Focus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** "22 min" since a session started (server time, so a rough clock difference is fine). */
private fun minutesSince(ms: Long, now: Long = System.currentTimeMillis()): Int = ((now - ms) / 60_000).toInt().coerceAtLeast(0)

/** "Legs · 22 min" for a friend training now. */
private fun liveLine(s: IroncueApi.LiveSession): String =
    listOfNotNull(s.title.ifBlank { null }, tr("{0} min", minutesSince(s.createdAt))).joinToString(" · ")

/** "Asked 2 min ago" / "Asked just now". */
private fun askedAgo(at: Long): String {
    if (at <= 0) return tr("Waiting for you")
    val m = minutesSince(at)
    return if (m < 1) tr("Asked just now") else tr("Asked {0} min ago", m)
}

private fun visibilityLabel(v: String) = when (v) { "all" -> tr("Friends"); "close" -> tr("Close friends"); else -> tr("Off") }

/** On the Crew screen: friends training now and requests to join you. Opens the Friends screen. */
@Composable
fun FriendsNowCard(vm: MainViewModel, onOpen: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshFriends() }
    Surface(onClick = onOpen, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("Friends training now"), style = MaterialTheme.typography.titleMedium)
            val now = fs.trainingNow
            Text(
                when {
                    fs.settings.visibility == "nobody" && now.isEmpty() -> tr("Train live with friends wherever they are. Off until you choose who can see you.")
                    now.isEmpty() -> tr("Nobody right now. You'll see friends here when they start.")
                    else -> tr("Training now: {0}", now.joinToString(", ") { it.name })
                },
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
            )
        }
    }
}

/**
 * "Maya wants to train with you · Answer" (Community) or "Maya wants to join · Accept ✕" (workout). Closing only hides
 * the banner: the request waits on the Requests screen.
 */
@Composable
fun FriendRequestBanner(vm: MainViewModel, dark: Boolean = false) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val ink = if (dark) Focus.Text else Brand.BlueInk
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fs.bannerRequests.forEach { r ->
            Surface(
                onClick = { vm.showRequests(true) },
                shape = RoundedCornerShape(16.dp),
                color = if (dark) Focus.Card else Brand.BlueSoft,
                border = BorderStroke(1.dp, if (dark) Focus.Border else Brand.BlueBorder),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PersonAvatar(r.name, 34)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(r.name, color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (dark) tr("wants to join") else tr("wants to train with you"), color = if (dark) Focus.Muted else Brand.BlueInk, style = MaterialTheme.typography.bodySmall)
                    }
                    if (dark) {
                        Button(
                            onClick = { vm.answerFriend(r.userId, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Focus.Accent, contentColor = Focus.OnAccent),
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) { Text(tr("Accept")) }
                        IconButton(onClick = { vm.hideFriendRequest(r.userId) }) { Icon(Icons.Filled.Close, tr("Hide request from {0}", r.name), tint = Focus.Muted) }
                    } else {
                        Button(onClick = { vm.showRequests(true) }, modifier = Modifier.heightIn(min = 40.dp).padding(end = 8.dp)) { Text(tr("Answer")) }
                    }
                }
            }
        }
        UndoNoBar(vm, dark)
    }
}

/** "You said no to Sam · Undo", for a few seconds after saying no. */
@Composable
fun UndoNoBar(vm: MainViewModel, dark: Boolean = false) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val no = fs.lastNo ?: return
    Surface(shape = RoundedCornerShape(14.dp), color = if (dark) Focus.Control else Brand.Ink) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("You said no to {0}", no.name), color = if (dark) Focus.Text else Brand.Card, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.undoFriendNo(no.userId) }) { Text(tr("Undo"), color = if (dark) Focus.Accent else Brand.BlueSoft, fontWeight = FontWeight.Bold) }
        }
    }
}

/** "Priya moved on to Barbell Row." while training live with a friend. */
@Composable
fun LivePromptBanner(vm: MainViewModel) {
    val p by vm.livePrompt.collectAsStateWithLifecycle()
    val text = p ?: return
    Surface(shape = RoundedCornerShape(14.dp), color = Focus.Control) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = Focus.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.dismissLivePrompt() }) { Text(tr("OK"), color = Focus.Text) }
        }
    }
}

/**
 * Requests to join: waiting ones (Accept / No) and the ones you said no to in this workout (Let in). Closing a
 * banner only hides it; everything is here until you answer or your workout ends.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestsScreen(vm: MainViewModel, onDismiss: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); tick = System.currentTimeMillis(); vm.refreshFriends() } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(
                    title = { Text(tr("Requests")) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    fs.message?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodyMedium) }
                    if (fs.mine == null) {
                        EmptyState(
                            title = tr("No requests right now"),
                            body = tr("When you train and friends can see you, their requests to join show up here."),
                        )
                    } else if (fs.pendingRequests.isEmpty() && fs.declinedRequests.isEmpty()) {
                        EmptyState(
                            title = tr("No requests yet"),
                            body = tr("Friends who see you training can ask to join. You'll get them here."),
                        )
                    }
                    if (fs.pendingRequests.isNotEmpty()) {
                        SectionLabel(tr("Waiting for you"))
                        PlainCard {
                            fs.pendingRequests.forEachIndexed { i, r ->
                                if (i > 0) HorizontalDivider(color = Brand.Divider)
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PersonAvatar(r.name, 40)
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text(r.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(remember(tick, r.at) { askedAgo(r.at) }, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                    }
                                    Button(onClick = { vm.answerFriend(r.userId, true) }, modifier = Modifier.heightIn(min = 40.dp)) { Text(tr("Accept")) }
                                    TextButton(onClick = { vm.answerFriend(r.userId, false) }, modifier = Modifier.heightIn(min = 40.dp)) { Text(tr("No")) }
                                }
                            }
                        }
                    }
                    if (fs.declinedRequests.isNotEmpty()) {
                        SectionLabel(tr("You said no"))
                        PlainCard {
                            fs.declinedRequests.forEachIndexed { i, r ->
                                if (i > 0) HorizontalDivider(color = Brand.Divider)
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PersonAvatar(r.name, 40)
                                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                        Text(r.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(tr("This workout only"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                    }
                                    OutlinedButton(onClick = { vm.answerFriend(r.userId, true) }, modifier = Modifier.heightIn(min = 40.dp)) { Text(tr("Let in")) }
                                }
                            }
                        }
                    }
                    Text(
                        tr("Closing a request only hides it. It waits here until you answer or your workout ends. Open this from the bell on your workout screen or Community."),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                    )
                    UndoNoBar(vm)
                }
            }
        }
    }
}

/** A friendly empty screen: what this is for, and one thing to do next. */
@Composable
fun EmptyState(title: String, body: String, action: String? = null, secondary: String? = null, onSecondary: () -> Unit = {}, onAction: () -> Unit = {}) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            if (action != null || secondary != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                action?.let { Button(onClick = onAction, modifier = Modifier.heightIn(min = 44.dp)) { Text(it) } }
                secondary?.let { OutlinedButton(onClick = onSecondary, modifier = Modifier.heightIn(min = 44.dp)) { Text(it) } }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun PlainCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) { content() }
    }
}

/** Three-way switch: Friends · Close friends · Off. */
@Composable
private fun VisibilitySwitch(value: String, onChange: (String) -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = Brand.Page, border = BorderStroke(1.dp, Brand.Line)) {
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("all", "close", "nobody").forEach { v ->
                val on = value == v
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (on) Brand.Blue else Color.Transparent,
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).selectable(selected = on, role = Role.RadioButton) { onChange(v) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(visibilityLabel(v), color = if (on) Color.White else Brand.Ink, style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else null)
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendToggle(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

/**
 * Friends: who sees you training, alerts, close friends joining without asking, and your friends (star = close
 * friend; press and hold to block or report).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(
                    title = { Text(tr("Friends")) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    fs.message?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodyMedium) }
                    FriendRequestBanner(vm)

                    // ---- settings
                    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Show me training to"), style = MaterialTheme.typography.titleSmall)
                            VisibilitySwitch(fs.settings.visibility) { vm.setFriendVisibility(it) }
                            Text(tr("They see that you're training and your exercises. Never where you are."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            HorizontalDivider(color = Brand.Divider)
                            FriendToggle(tr("Friend alerts"), tr("When they start or ask to join. Never at night."), fs.settings.notify) { on ->
                                val needs = on && Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                if (needs) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setFriendAlerts(on)
                            }
                            if (!com.repwise.app.push.Push.configured) {
                                Text(tr("Alerts aren't available in this version yet."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                            HorizontalDivider(color = Brand.Divider)
                            FriendToggle(tr("Close friends join without asking"), tr("Fewer pop-ups during your sets"), fs.settings.closeAuto) { vm.setCloseAuto(it) }
                            if (active != null && fs.settings.visibility != "nobody") {
                                HorizontalDivider(color = Brand.Divider)
                                FriendToggle(tr("Go invisible for this workout"), tr("Friends won't see this one."), fs.invisible) { vm.setInvisible(it) }
                            }
                        }
                    }

                    // ---- friends
                    SectionLabel(if (fs.friends.isEmpty()) tr("Your friends") else tr("Your friends · {0}", fs.friends.size))
                    if (fs.loaded && fs.friends.isEmpty()) {
                        EmptyState(
                            title = tr("No friends yet"),
                            body = tr("Follow people in Community. When they follow you back, they show up here. Your crew is here too."),
                            action = tr("Find people"),
                            onAction = { onDismiss(); vm.openCommunitySearch() },
                        )
                    }
                    if (fs.friends.isNotEmpty()) {
                        Text(tr("Star = close friend"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        PlainCard {
                            fs.friends.forEachIndexed { i, f ->
                                if (i > 0) HorizontalDivider(color = Brand.Divider)
                                var menu by remember { mutableStateOf(false) }
                                Box {
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 60.dp)
                                            .combinedClickable(
                                                onClick = { f.live?.let { l -> if (fs.asked[l.session.id] == null && l.status == null) joining = l.session } },
                                                onLongClick = { if (f.username != null) menu = true },
                                                onLongClickLabel = tr("Block or report"),
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PersonAvatar(f.name, 40)
                                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                            Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val live = f.live
                                            val asked = live?.let { fs.asked[it.session.id] ?: it.status }
                                            Text(
                                                when {
                                                    live != null && asked == "pending" -> tr("Waiting for {0} to accept…", f.name)
                                                    live != null -> listOfNotNull(tr("Training now"), live.session.title.ifBlank { null }).joinToString(" · ")
                                                    f.username != null -> "@${f.username}"
                                                    f.crew -> tr("Crew")
                                                    else -> ""
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (live != null) Brand.Up else Brand.Muted,
                                            )
                                        }
                                        if (f.live != null && (fs.asked[f.live.session.id] ?: f.live.status) == "pending") {
                                            TextButton(onClick = { vm.cancelFriendRequest(f.live.session.id) }) { Text(tr("Cancel")) }
                                        } else if (f.live != null && (fs.asked[f.live.session.id] ?: f.live.status) == null) {
                                            TextButton(onClick = { joining = f.live.session }) { Text(tr("Join")) }
                                        }
                                        IconButton(onClick = { vm.setCloseFriend(f.id, !f.close) }) {
                                            Icon(
                                                if (f.close) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                                contentDescription = if (f.close) tr("Remove {0} from close friends", f.name) else tr("Make {0} a close friend", f.name),
                                                tint = if (f.close) Brand.Blue else Brand.Muted,
                                            )
                                        }
                                    }
                                    f.username?.let { u ->
                                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                            DropdownMenuItem(text = { Text(tr("Report")) }, onClick = { menu = false; reporting = u })
                                            DropdownMenuItem(text = { Text(tr("Block")) }, onClick = {
                                                menu = false
                                                scope.launch { vm.withAccount { IroncueApi.block(it, u, true) }; vm.refreshFriends() }
                                            })
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        tr("Friends are people you follow who follow you back, and your crew. Press and hold a name to block or report."),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                    )
                }
            }
        }
    }
    joining?.let { s ->
        JoinFriendScreen(vm, s, workoutRunning = active != null, onDismiss = { joining = null }, onJoined = { joining = null; onDismiss(); onGoToWorkout() })
    }
    reporting?.let { u ->
        ReportDialog(onDismiss = { reporting = null }) { reason -> scope.launch { vm.withAccount { IroncueApi.report(it, null, u, reason) } } }
    }
}

/**
 * Community home: friends training now (tap to join), who can see you, and a way to add friends. Hidden when you
 * have no friends and nobody can see you (the home stays short).
 */
@Composable
fun TrainingNowStrip(vm: MainViewModel, onAdd: () -> Unit, onGoToWorkout: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    var joining by remember { mutableStateOf<IroncueApi.LiveSession?>(null) }
    LaunchedEffect(Unit) { vm.refreshFriends() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("TRAINING NOW"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.showFriends(true) }) {
                Text(buildAnnotatedString {
                    append(tr("Visible to: "))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(visibilityLabel(fs.settings.visibility)) }
                }, style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val now = fs.trainingNow
            if (now.isEmpty()) {
                Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.width(220.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("Nobody right now"), style = MaterialTheme.typography.titleSmall)
                        Text(tr("Friends show up here when they start a workout."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                }
            }
            now.forEach { f ->
                val live = f.live!!
                Surface(
                    onClick = { joining = live.session },
                    shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
                    modifier = Modifier.width(150.dp),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PersonAvatar(f.name, 36)
                        Text(f.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(liveLine(live.session), style = MaterialTheme.typography.bodySmall, color = Brand.Up, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Surface(onClick = onAdd, shape = RoundedCornerShape(16.dp), color = Brand.Page, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.width(84.dp).heightIn(min = 96.dp)) {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Brand.Blue, modifier = Modifier.size(28.dp))
                    Text(tr("Add"), style = MaterialTheme.typography.labelLarge, color = Brand.Blue)
                }
            }
        }
    }
    joining?.let { s ->
        JoinFriendScreen(vm, s, workoutRunning = active != null, onDismiss = { joining = null }, onJoined = { joining = null; onGoToWorkout() })
    }
}

/**
 * Join a friend: their workout (their exercises, your own weights) or side by side (your plan); where you start, a
 * recovery check, and whether it counts as your program day. They get a request and say yes or no.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JoinFriendScreen(vm: MainViewModel, session: IroncueApi.LiveSession, workoutRunning: Boolean, onDismiss: () -> Unit, onJoined: () -> Unit) {
    val check = remember(session.id) { vm.joinCheck(session) }
    var theirs by remember { mutableStateOf(!workoutRunning && session.plan.isNotEmpty()) }
    var fromStart by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf(check.programDay != null) }
    val name = session.hostName.ifBlank { tr("your friend") }
    val at = check.hostIndex.coerceIn(0, (session.plan.size - 1).coerceAtLeast(0))
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(
                    title = { Text(tr("Join a friend")) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, tr("Close")) } },
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // ---- who and what
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PersonAvatar(name, 52)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                listOfNotNull(
                                    session.title.ifBlank { null },
                                    if (at > 0 && session.plan.isNotEmpty()) tr("on exercise {0} of {1}", at + 1, session.plan.size) else null,
                                    tr("{0} min", minutesSince(session.createdAt)),
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                            )
                        }
                    }
                    if (session.plan.isNotEmpty()) {
                        Text(buildAnnotatedString {
                            session.plan.forEachIndexed { i, p ->
                                if (i > 0) append(" · ")
                                if (i == at && at > 0) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Brand.Ink)) { append(tr(p.exercise)) } else append(tr(p.exercise))
                            }
                        }, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                    }

                    // ---- how
                    JoinOption(
                        selected = theirs, enabled = !workoutRunning && session.plan.isNotEmpty(),
                        title = tr("Join their workout"),
                        sub = if (workoutRunning) tr("Finish or discard your workout first.") else tr("Their exercises, your own weights"),
                    ) { theirs = true }
                    JoinOption(selected = !theirs, enabled = true, title = tr("Train side by side"), sub = tr("Your plan, see each other's sets")) { theirs = false }

                    if (theirs) {
                        Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                check.programDay?.let { day ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            if (count) buildAnnotatedString { append(tr("Counts as your ")); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(day) }; append(tr(" day")) }
                                            else buildAnnotatedString { append(tr("Doesn't count as a program day")) },
                                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { count = !count }) { Text(tr("Change")) }
                                    }
                                }
                                if (check.recovery.isNotEmpty()) {
                                    Text(
                                        tr("You trained {0} yesterday. Go lighter.", check.recovery.joinToString(tr(" and ")) { it.label.lowercase() }),
                                        color = Brand.Warn, style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (at > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            if (fromStart) tr("You'll start from the beginning")
                                            else tr("You'll start at {0}, after a warm-up", tr(session.plan[at].exercise)),
                                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { fromStart = !fromStart }) { Text(if (fromStart) tr("Where they are") else tr("From the start")) }
                                    }
                                }
                            }
                        }
                    }
                    Text(tr("{0} gets a request and says yes or no.", name), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                Button(
                    onClick = { vm.askToJoinFriend(session, theirs, fromStart, theirs && count, onJoined); onDismiss() },
                    modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 52.dp),
                ) { Text(tr("Ask to join")) }
            }
        }
    }
}

@Composable
private fun JoinOption(selected: Boolean, enabled: Boolean, title: String, sub: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Brand.BlueSoft else Brand.Card,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Brand.Blue else Brand.Line),
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (enabled) (if (selected) Brand.BlueInk else Brand.Ink) else Brand.Muted)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = if (selected) Brand.BlueInk else Brand.Muted)
        }
    }
}

/**
 * "First week: 3 workouts": dots for each workout, days left, and a short "done" card for a few days after. Hidden
 * for anyone who isn't new, and when the week ends without 3 (it just goes away).
 */
@Composable
fun FirstWeekCard(vm: MainViewModel) {
    val fw by vm.firstWeek.collectAsStateWithLifecycle()
    val s = fw ?: return
    val done = s.phase == com.repwise.app.engine.FirstWeek.Phase.DONE
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (done) Brand.Card else Brand.BlueSoft,
        border = BorderStroke(1.dp, if (done) Brand.Line else Brand.BlueBorder),
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("FIRST WEEK CHALLENGE"), style = MaterialTheme.typography.labelSmall, color = if (done) Brand.Up else Brand.BlueInk)
                Text(
                    if (done) tr("Done! 3 workouts in your first week.") else tr("{0} workouts this week", s.target),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (done) Brand.Ink else Brand.BlueInk,
                )
                Text(
                    when {
                        done -> tr("That's a habit starting. Keep the rhythm going.")
                        s.done == 0 -> tr("{0} days left. Your first one counts.", s.daysLeft)
                        s.daysLeft == 1 -> tr("{0} of {1} done · last day", s.done, s.target)
                        else -> tr("{0} of {1} done · {2} days left", s.done, s.target, s.daysLeft)
                    },
                    style = MaterialTheme.typography.bodySmall, color = if (done) Brand.Muted else Brand.BlueInk,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 12.dp)
                .semantics(mergeDescendants = true) { contentDescription = tr("{0} of {1} workouts", s.done, s.target) }) {
                repeat(s.target) { i ->
                    val filled = i < s.done
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = if (filled) (if (done) Brand.Up else Brand.Blue) else Color.Transparent,
                        border = BorderStroke(2.dp, if (filled) (if (done) Brand.Up else Brand.Blue) else Brand.BlueBorder),
                        modifier = Modifier.size(22.dp),
                    ) {
                        if (filled) Box(contentAlignment = Alignment.Center) { Text("✓", color = Color.White, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
    }
}
