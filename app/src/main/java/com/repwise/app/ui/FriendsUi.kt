package com.repwise.app.ui

import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
internal fun minutesSince(ms: Long, now: Long = System.currentTimeMillis()): Int = ((now - ms) / 60_000).toInt().coerceAtLeast(0)

/** "Legs · 22 min" for a friend training now. */
internal fun liveLine(s: IroncueApi.LiveSession): String =
    listOfNotNull(s.title.ifBlank { null }, tr("{0} min", minutesSince(s.createdAt))).joinToString(" · ")

/** "Asked 2 min ago" / "Asked just now". */
internal fun askedAgo(at: Long): String {
    if (at <= 0) return tr("Waiting for you")
    val m = minutesSince(at)
    return if (m < 1) tr("Asked just now") else tr("Asked {0} min ago", m)
}

internal fun visibilityLabel(v: String) = when (v) { "all" -> tr("Friends"); "close" -> tr("Close friends"); else -> tr("Off") }

/** On the Crew screen: friends training now and requests to join you. Opens the Friends screen. */
@Composable
fun FriendsNowCard(vm: MainViewModel, onOpen: () -> Unit) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshFriends() }
    Surface(onClick = onOpen, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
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
                shape = RoundedCornerShape(20.dp),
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
                        NoMenu(r.name, dark = true) { never -> vm.answerFriend(r.userId, false, never) }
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

/** "You said no to Sam · Undo" with the seconds left, for 10 seconds after saying no. */
@Composable
fun UndoNoBar(vm: MainViewModel, dark: Boolean = false) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val no = fs.lastNo ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(fs.lastNoAt) { while (true) { now = System.currentTimeMillis(); delay(250) } }
    val total = com.repwise.app.partner.FriendsManager.UNDO_SECONDS
    val left = (total - ((now - fs.lastNoAt) / 1000).toInt()).coerceIn(0, total)
    val ink = if (dark) Focus.Text else Brand.Card
    Surface(shape = RoundedCornerShape(14.dp), color = if (dark) Focus.Control else Brand.Ink) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).semantics { contentDescription = tr("{0} seconds to undo", left) }, contentAlignment = Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(
                    progress = { left / total.toFloat() }, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp,
                    color = if (dark) Focus.Accent else Brand.BlueSoft, trackColor = ink.copy(alpha = 0.25f),
                )
                Text("$left", color = ink, style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(tr("You said no to {0}", no.name), color = ink, style = MaterialTheme.typography.titleSmall)
                Text(tr("Mistake? You can still let them in later."), color = ink.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { vm.undoFriendNo(no.userId) }, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(tr("Undo"), color = if (dark) Focus.Accent else Brand.BlueSoft, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** "No ▾": "No, not now" or "No, and don't ask me again" (stops their requests until you turn them back on in Privacy). */
@Composable
fun NoMenu(name: String, dark: Boolean = false, onNo: (never: Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 44.dp).semantics { contentDescription = tr("Say no to {0}", name) }) {
            Text(tr("No") + " ▾", color = if (dark) Focus.Text else Brand.Ink)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(tr("No, not now")) }, onClick = { open = false; onNo(false) })
            DropdownMenuItem(
                text = {
                    Column {
                        Text(tr("No, and don't ask me again"), color = Brand.Down)
                        Text(tr("Stops their requests until you turn them back on in Privacy. Not a block."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                },
                onClick = { open = false; onNo(true) },
            )
        }
    }
}

/** "Priya moved on to Barbell Row." while training live with a friend. */
@Composable
fun LivePromptBanner(vm: MainViewModel) {
    val p by vm.livePrompt.collectAsStateWithLifecycle()
    val text = p ?: return
    LaunchedEffect(text) { delay(4_000); if (vm.livePrompt.value == text) vm.dismissLivePrompt() }   // stays 4 seconds, like the other banners
    Surface(shape = RoundedCornerShape(20.dp), color = Focus.Card, border = BorderStroke(1.dp, Focus.Border)) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = Focus.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.dismissLivePrompt() }) { Text(tr("OK"), color = Focus.Text) }
        }
    }
}

/** A friendly empty screen: what this is for, and one thing to do next. */
@Composable
fun EmptyState(title: String, body: String, action: String? = null, secondary: String? = null, onSecondary: () -> Unit = {}, onAction: () -> Unit = {}) {
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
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
