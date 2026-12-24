package com.repwise.app.ui

import android.content.Intent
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
import android.net.Uri
import com.repwise.app.auth.IroncueApi.Result

/** Invite friends: your code on the bar, what you both get, your rewards, and a friend's code. */
@Composable
fun InviteDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val info by vm.invite.collectAsState()
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var how by remember { mutableStateOf(false) }
    // Codes fetched in this screen, by reward kind.
    var fetched by remember { mutableStateOf<Map<String, IroncueApi.InviteReward>>(emptyMap()) }
    var rewardNote by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload) { val r = vm.loadInvite(); error = if (r !is Result.Ok) inviteError(r) else null }
    FullPage(tr("Invite friends"), onDismiss, actions = { TextButton(onClick = { how = true }) { Text(tr("How")) } }) {
        val i = info
        if (i == null) { if (error == null) Skeleton() else OfflineCard(error) { reload++ }; return@FullPage }
        i.founder?.let { f ->
            Small(when {
                f.number != null -> tr("You're founding member #{0}", f.number)
                f.left > 0 -> tr("{0} of {1} founder spots left", f.left, f.total)
                else -> tr("All {0} founder spots are taken", f.total)
            }, color = Brand.HotInk)
        }
        Surface(shape = RoundedCornerShape(20.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder), modifier = Modifier.fillMaxWidth()) {
            Column {
                HalvesView(Modifier.fillMaxWidth().height(206.dp).padding(top = 14.dp), joined = i.friendsQualified > 0)
                Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp)) {
                    Label(tr("Your code"), Brand.Link)
                    Text(i.code, style = numberStyle(54), modifier = Modifier.semantics { contentDescription = i.code.toCharArray().joinToString(" ") })
                }
            }
        }
        BigButton(tr("Share my invite")) {
            val text = tr("Train with me on Ironcue. Sign up and enter my code {0} in Account → Invite friends: {1}", i.code, i.url)
            runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tr("Share"))) }
        }
        Small(tr("Your friend gets 2 weeks of Pro after 2 workouts."))
        Label(tr("What you earn"))
        val milestones = i.milestones.ifEmpty { listOf(IroncueApi.Milestone(1, 14, false), IroncueApi.Milestone(3, 30, false), IroncueApi.Milestone(6, 90, false)) }
        RedCard {
            Row(Modifier.fillMaxWidth()) {
                milestones.forEachIndexed { idx, m ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(54.dp).clip(CircleShape).background(if (m.reached) Brand.Blue else Brand.Quiet), contentAlignment = Alignment.Center) { Text("${m.friends}", style = numberStyle(28), color = if (m.reached) Color.White else Brand.Ink) }
                        Text((if (idx > 0) "+" else "") + proLength(m.days), style = MaterialTheme.typography.titleSmall)
                        Small(if (m.friends == 1) tr("1 friend") else tr("{0} friends", m.friends))
                    }
                }
            }
            val next = i.nextMilestone
            Text(when {
                next == null && i.friendsQualified >= 6 -> tr("You've earned every invite reward. Thanks for spreading the word!")
                next == null -> ""
                i.friendsQualified == 0 -> tr("No friends done yet · {0} to your first reward", next.friends)
                else -> tr("{0} done · {1} more to your next reward", if (i.friendsQualified == 1) tr("1 friend") else tr("{0} friends", i.friendsQualified), next.friends - i.friendsQualified)
            }, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
            if (i.friendsJoined > i.friendsQualified) Small(tr("{0} joined and still need their 2 workouts.", i.friendsJoined - i.friendsQualified), Modifier.fillMaxWidth(), center = true)
        }
        // Joined with someone's code: progress.
        i.joined?.takeIf { !it.qualified }?.let { j ->
            Label(tr("Your invite"))
            RedCard { Meter(j.progress / j.needed.coerceAtLeast(1).toFloat()); Small(tr("{0} of {1} workouts. Each needs 20+ minutes and 6+ sets, on different days.", j.progress, j.needed)) }
        }
        if (i.rewards.isNotEmpty()) {
            Label(tr("Your rewards"))
            Rows(*i.rewards.map { rw -> @Composable {
                val (title, sub) = rewardShort(rw)
                val shown = fetched[rw.kind] ?: rw.takeIf { it.code != null }
                val c = shown?.code
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleSmall); Small(c ?: sub) }
                    when {
                        c != null && shown.platform == "ios" -> Small(tr("On iPhone"))
                        c != null -> OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/redeem?code=" + Uri.encode(c)))) } }) { Text(tr("Redeem")) }
                        else -> Button(enabled = !busy, onClick = {
                            busy = true; rewardNote = null
                            scope.launch {
                                val r = vm.withAccount { IroncueApi.rewardCode(it, rw.kind) }
                                busy = false
                                when {
                                    r is Result.Ok -> fetched = fetched + (rw.kind to r.value)
                                    r is Result.Rejected && r.code == 409 -> rewardNote = tr("Your reward is ready, and codes are on their way. Check back soon.")
                                    else -> rewardNote = inviteError(r)
                                }
                            }
                        }) { Text(tr("Get code")) }
                    }
                }
            } }.toTypedArray())
            if (i.rewards.any { (fetched[it.kind] ?: it).platform == "ios" }) Small(tr("This is an App Store code: redeem it on your iPhone."))
            rewardNote?.let { Small(it) }
        }
        // Use a friend's code (only new accounts; the server checks).
        if (i.joined == null) RedCard {
            Text(tr("Have a friend's code?"), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) }, Modifier.weight(1f), singleLine = true, placeholder = { Text(tr("Friend's code")) })
                OutlinedButton(enabled = !busy && code.length == 8, onClick = {
                    busy = true; error = null
                    scope.launch { val r = vm.claimInvite(code); busy = false; if (r !is Result.Ok) error = inviteError(r) }
                }, modifier = Modifier.heightIn(min = 54.dp)) { Text(tr("Use")) }
            }
        }
        error?.let { Small(it, color = Brand.Down) }
    }
    if (how) AlertDialog(
        onDismissRequest = { how = false }, title = { Text(tr("How it works")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                info?.founder?.let { FounderSection(it) }
                    Text(tr("When a friend signs up with your code and finishes 2 workouts on 2 different days (20+ minutes and 6+ sets each), they get 2 weeks of Ironcue Pro, and you earn Pro time at 1, 3 and 6 friends."),
                        style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { TextButton(onClick = { how = false }) { Text(tr("OK")) } },
    )
}

/** You're one of the first 100: a gold plate with your number. */
@Composable
fun FounderCelebrationDialog(number: Int, onOpenRewards: () -> Unit, onDismiss: () -> Unit) = Moment(
    plate = { SpinPlate(4, "#$number", 210.dp) }, label = tr("Founding member #{0}", number), labelColor = Brand.HotInk, title = tr("You're one of the first 100"),
    sub = tr("3 months of Pro are yours, and a gold plate on your profile."), onDismiss = onDismiss,
) { BigButton(tr("Get my Pro code"), onClick = onOpenRewards); LineButton(tr("Later"), onClick = onDismiss) }
