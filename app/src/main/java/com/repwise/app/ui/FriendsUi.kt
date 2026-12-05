package com.repwise.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.launch

/** On the Together tab: friends training now and requests to join you. Opens the Friends screen. */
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
            if (fs.pendingRequests.isNotEmpty()) Text(tr("{0} asked to join you", fs.pendingRequests.joinToString(", ") { it.name }), color = Brand.Blue, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** "Priya wants to train with you": accept or decline (on the workout screen and the Friends screen). */
@Composable
fun FriendRequestsCard(vm: MainViewModel, dark: Boolean = false) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val pending = fs.pendingRequests
    if (pending.isEmpty()) return
    Surface(shape = RoundedCornerShape(18.dp), color = if (dark) Focus.Card else Brand.BlueSoft, border = BorderStroke(1.dp, if (dark) Focus.Border else Brand.BlueBorder)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            pending.forEach { r ->
                Text(tr("{0} wants to train with you", r.name), color = if (dark) Focus.Text else Brand.BlueInk, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.answerFriend(r.userId, true) }, modifier = Modifier.heightIn(min = 44.dp)) { Text(tr("Accept")) }
                    OutlinedButton(onClick = { vm.answerFriend(r.userId, false) }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(tr("Decline"), color = if (dark) Focus.Text else Brand.Ink)
                    }
                }
            }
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
 * Friends: who can see you train, alerts, close friends, who's training now (ask to join), and block or report.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
                    FriendRequestsCard(vm)

                    // ---- who can see you
                    Card {
                        Text(tr("Who can see me training"), style = MaterialTheme.typography.titleMedium)
                        listOf("all" to tr("All friends"), "close" to tr("Close friends only"), "nobody" to tr("Nobody")).forEach { (v, label) ->
                            Row(
                                Modifier.fillMaxWidth().selectable(selected = fs.settings.visibility == v, role = Role.RadioButton) { vm.setFriendVisibility(v) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = fs.settings.visibility == v, onClick = null)
                                Text(label, Modifier.padding(start = 8.dp))
                            }
                        }
                        Text(
                            tr("Friends are people you follow who follow you back, and your crew. They only see that you're training and your exercises, never where you are. They ask to join, and you accept or decline."),
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                        )
                        if (active != null && fs.settings.visibility != "nobody") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tr("Go invisible for this workout"))
                                    Text(tr("Friends won't see this one."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                                Switch(checked = fs.invisible, onCheckedChange = { vm.setInvisible(it) })
                            }
                        }
                    }

                    // ---- alerts
                    Card {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tr("Tell me when friends start"))
                                Text(tr("At most one alert per friend a day, never at night."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                            Switch(checked = fs.settings.notify, onCheckedChange = { on ->
                                val needs = on && Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                if (needs) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setFriendAlerts(on)
                            })
                        }
                        if (!com.repwise.app.push.Push.configured) {
                            Text(tr("Alerts aren't available in this version yet."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                    }

                    // ---- training now
                    val now = fs.trainingNow
                    if (now.isNotEmpty()) {
                        Text(tr("Training now"), style = MaterialTheme.typography.titleMedium)
                        now.forEach { f ->
                            val live = f.live!!
                            val asked = fs.asked[live.session.id] ?: live.status
                            Card {
                                Text(f.name, style = MaterialTheme.typography.titleSmall)
                                if (live.session.plan.isNotEmpty()) {
                                    Text(live.session.plan.joinToString(" · ") { tr(it.exercise) }, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 2)
                                }
                                when (asked) {
                                    "pending" -> Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(tr("Waiting for {0} to accept…", f.name), Modifier.weight(1f), color = Brand.Muted)
                                        TextButton(onClick = { vm.cancelFriendRequest(live.session.id) }) { Text(tr("Cancel")) }
                                    }
                                    "declined" -> Text(tr("They can't take more people right now."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                                    else -> Button(onClick = { joining = live.session }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Ask to join")) }
                                }
                            }
                        }
                    }

                    // ---- all friends
                    Text(tr("Your friends"), style = MaterialTheme.typography.titleMedium)
                    if (fs.loaded && fs.friends.isEmpty()) {
                        Text(tr("No friends yet. Follow people in Community; when they follow you back, they show up here. Your crew is here too."),
                            color = Brand.Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (fs.friends.isNotEmpty()) Text(tr("Tap the star to make someone a close friend."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    fs.friends.forEach { f ->
                        var menu by remember { mutableStateOf(false) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(if (f.live != null) Brand.Up else Brand.Line))
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(f.name, style = MaterialTheme.typography.bodyLarge)
                                Text(listOfNotNull(f.username?.let { "@$it" }, if (f.crew) tr("Crew") else null).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                            IconButton(onClick = { vm.setCloseFriend(f.id, !f.close) }) {
                                Icon(if (f.close) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = if (f.close) tr("Remove {0} from close friends", f.name) else tr("Make {0} a close friend", f.name),
                                    tint = if (f.close) Brand.Blue else Brand.Muted)
                            }
                            f.username?.let { u ->
                                Box {
                                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("More for {0}", f.name), tint = Brand.Muted) }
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
            }
        }
    }
    joining?.let { s ->
        JoinFriendDialog(vm, s, workoutRunning = active != null, onDismiss = { joining = null }, onJoined = { joining = null; onDismiss(); onGoToWorkout() })
    }
    reporting?.let { u ->
        ReportDialog(onDismiss = { reporting = null }) { reason -> scope.launch { vm.withAccount { IroncueApi.report(it, null, u, reason) } } }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/**
 * Before asking to join: your own plan or their workout; if theirs, jump in where they are or start from the
 * beginning; a recovery check; and whether it counts as your program day.
 */
@Composable
fun JoinFriendDialog(vm: MainViewModel, session: IroncueApi.LiveSession, workoutRunning: Boolean, onDismiss: () -> Unit, onJoined: () -> Unit) {
    val check = remember(session.id) { vm.joinCheck(session) }
    var theirs by remember { mutableStateOf(!workoutRunning && session.plan.isNotEmpty()) }
    var fromStart by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf(false) }
    val name = session.hostName.ifBlank { tr("your friend") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Train with {0}", name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fun option(selected: Boolean, title: String, sub: String, enabled: Boolean = true, onClick: () -> Unit) = @Composable {
                    Row(Modifier.fillMaxWidth().selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick), verticalAlignment = Alignment.Top) {
                        RadioButton(selected = selected, onClick = null, enabled = enabled)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(title, fontWeight = FontWeight.SemiBold)
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                    }
                }
                option(!theirs, tr("Do my own plan"), tr("You see each other's sets live.")) { theirs = false }()
                option(theirs, tr("Do their workout"),
                    if (workoutRunning) tr("Finish or discard your workout first.") else tr("Their exercises in their order, with your own weights (never copied from them)."),
                    enabled = !workoutRunning && session.plan.isNotEmpty()) { theirs = true }()
                if (theirs) {
                    Text(tr("If they're already going"), style = MaterialTheme.typography.labelLarge)
                    option(!fromStart, tr("Jump in where they are"), tr("Warm-up sets first; the exercises you missed come at the end.")) { fromStart = false }()
                    option(fromStart, tr("Start from the beginning"), tr("Their whole workout, in order.")) { fromStart = true }()
                    check.programDay?.let { day ->
                        Row(Modifier.fillMaxWidth().selectable(selected = count, role = Role.Checkbox) { count = !count }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = count, onCheckedChange = null)
                            Text(tr("Count this as your {0} day?", day), Modifier.padding(start = 8.dp))
                        }
                    }
                }
                if (theirs && check.recovery.isNotEmpty()) {
                    Text(
                        tr("You trained {0} in the last day. Go lighter, or do your own plan today.", check.recovery.joinToString(tr(" and ")) { it.label.lowercase() }),
                        color = Brand.Down, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(tr("{0} gets a request and can accept or decline.", name), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        },
        confirmButton = {
            Button(onClick = { vm.askToJoinFriend(session, theirs, fromStart, count, onJoined); onDismiss() }) { Text(tr("Ask to join")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}
