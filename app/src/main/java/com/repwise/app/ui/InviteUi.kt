package com.repwise.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.auth.IroncueApi.Result
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

private fun inviteError(r: Result<*>): String = when {
    r is Result.Rejected && r.error == "invalid_code" -> tr("That code doesn't exist. Check it and try again.")
    r is Result.Rejected && r.error == "own_code" -> tr("That's your own code. Share it with a friend instead.")
    r is Result.Rejected && r.error == "not_new" -> tr("Invite codes are for new accounts, within 7 days of signing up.")
    r is Result.Rejected && r.error == "already_joined" -> tr("You already used an invite code.")
    r is Result.Rejected && r.error == "not_allowed" -> tr("This code can't be used with your account.")
    r is Result.Rejected && r.error == "limit_reached" -> tr("This code was used a lot today. Try again tomorrow.")
    r is Result.Rejected && r.code == 429 -> tr("Too many tries. Wait a minute and try again.")
    r is Result.Offline -> tr("You're offline. Try again when you're connected.")
    else -> tr("Something went wrong. Try again.")
}

/** "2 weeks", "1 month", "3 months" for a reward length in days. */
fun proLength(days: Int): String = when {
    days % 30 == 0 && days >= 60 -> tr("{0} months", days / 30)
    days == 30 -> tr("1 month")
    days % 7 == 0 -> if (days == 7) tr("1 week") else tr("{0} weeks", days / 7)
    else -> tr("{0} days", days)
}

private fun rewardTitle(r: IroncueApi.InviteReward): String = when (r.kind) {
    "friend" -> tr("Joined with a friend's code: {0} of Pro", proLength(r.days))
    "inviter1" -> tr("1st friend: {0} of Pro", proLength(r.days))
    "inviter3" -> tr("3rd friend: {0} of Pro", proLength(r.days))
    "inviter6" -> tr("6th friend: {0} of Pro", proLength(r.days))
    "founder" -> tr("Founding member: {0} of Pro", proLength(r.days))
    else -> proLength(r.days)
}

private fun rewardShort(r: IroncueApi.InviteReward): Pair<String, String> = when (r.kind) {
    "friend" -> proLength(r.days) + tr(" of Pro") to tr("Joined with a friend")
    "inviter1" -> proLength(r.days) + tr(" of Pro") to tr("1st friend")
    "inviter3" -> proLength(r.days) + tr(" of Pro") to tr("3rd friend")
    "inviter6" -> proLength(r.days) + tr(" of Pro") to tr("6th friend")
    "founder" -> proLength(r.days) + tr(" of Pro") to tr("Founding member")
    else -> proLength(r.days) to ""
}

/**
 * Invite friends: founder spots left, your code and Share, what your friend gets and the three steps you earn at,
 * your progress, your rewards (one store code each), and a friend's code for new accounts.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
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
    LaunchedEffect(Unit) {
        val r = vm.loadInvite()
        if (r !is Result.Ok) error = inviteError(r)
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(
                    title = { Text(tr("Invite friends")) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val i = info
                    if (i == null) {
                        Text(error ?: tr("Loading…"), color = Brand.Muted)
                        return@Column
                    }
                    // ---- founder spots
                    i.founder?.let { f ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                when {
                                    f.number != null -> tr("You're founding member #{0}", f.number)
                                    f.left > 0 -> tr("{0} of {1} founder spots left", f.left, f.total)
                                    else -> tr("All {0} founder spots are taken", f.total)
                                },
                                style = MaterialTheme.typography.titleSmall, color = Brand.BlueInk, modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { how = true }) { Text(tr("How")) }
                        }
                    }
                    // ---- your code
                    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("Your code"), style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                            Text(i.code, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                            Button(onClick = {
                                val text = tr("Train with me on Ironcue. Sign up and enter my code {0} in Account → Invite friends: {1}", i.code, i.url)
                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tr("Share")))
                            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Share my invite")) }
                        }
                    }
                    // ---- what you both get
                    Text(androidx.compose.ui.text.buildAnnotatedString {
                        append(tr("Your friend gets "))
                        withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)) { append(tr("2 weeks of Pro")) }
                        append(tr(" after 2 workouts. You earn more at each step:"))
                    }, style = MaterialTheme.typography.bodyMedium)
                    val milestones = i.milestones.ifEmpty {
                        listOf(IroncueApi.Milestone(1, 14, false), IroncueApi.Milestone(3, 30, false), IroncueApi.Milestone(6, 90, false))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        milestones.forEachIndexed { idx, m ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (m.reached) Brand.BlueSoft else Brand.Card,
                                border = BorderStroke(1.dp, if (m.reached) Brand.Blue else Brand.Line),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(Modifier.padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${m.friends}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (m.reached) Brand.BlueInk else Brand.Ink)
                                    Text(if (m.friends == 1) tr("friend") else tr("friends"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                                    Text((if (idx > 0) "+" else "") + proLength(m.days), style = MaterialTheme.typography.labelLarge, color = if (m.reached) Brand.BlueInk else Brand.Ink)
                                }
                            }
                        }
                    }
                    val next = i.nextMilestone
                    Text(
                        when {
                            next == null && i.friendsQualified >= 6 -> tr("You've earned every invite reward. Thanks for spreading the word!")
                            next == null -> ""
                            i.friendsQualified == 0 -> tr("No friends done yet · {0} to your first reward", next.friends)
                            else -> tr("{0} done · {1} more to your next reward",
                                if (i.friendsQualified == 1) tr("1 friend") else tr("{0} friends", i.friendsQualified), next.friends - i.friendsQualified)
                        },
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                    )
                    if (i.friendsJoined > i.friendsQualified) {
                        Text(tr("{0} joined and still need their 2 workouts.", i.friendsJoined - i.friendsQualified), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }

                    // ---- joined with someone's code: progress
                    i.joined?.takeIf { !it.qualified }?.let { j ->
                        Text(tr("YOUR INVITE"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                        LinearProgressIndicator(progress = { j.progress / j.needed.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
                        Text(tr("{0} of {1} workouts. Each needs 20+ minutes and 6+ sets, on different days.", j.progress, j.needed),
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }

                    // ---- your rewards
                    if (i.rewards.isNotEmpty()) {
                        Text(tr("YOUR REWARDS"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                        Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                                i.rewards.forEachIndexed { idx, rw ->
                                    if (idx > 0) HorizontalDivider(color = Brand.Divider)
                                    val (title, sub) = rewardShort(rw)
                                    val shown = fetched[rw.kind] ?: rw.takeIf { it.code != null }
                                    val c = shown?.code
                                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(title, style = MaterialTheme.typography.titleSmall)
                                            Text(if (c != null) c else sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                                                fontFamily = if (c != null) FontFamily.Monospace else null)
                                        }
                                        when {
                                            c != null && shown?.platform == "ios" -> Text(tr("On iPhone"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                            c != null -> OutlinedButton(onClick = {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/redeem?code=" + Uri.encode(c)))) }
                                            }) { Text(tr("Redeem")) }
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
                                }
                            }
                        }
                        if (i.rewards.any { (fetched[it.kind] ?: it).platform == "ios" }) {
                            Text(tr("This is an App Store code: redeem it on your iPhone."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        rewardNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                    }

                    // ---- use a friend's code (only new accounts; the server checks)
                    if (i.joined == null) {
                        Text(tr("Have a friend's code?"), style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                                singleLine = true, label = { Text(tr("Friend's code")) }, placeholder = { Text("ABCD2345") }, modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(enabled = !busy && code.length == 8, onClick = {
                                busy = true; error = null
                                scope.launch {
                                    val r = vm.claimInvite(code)
                                    busy = false
                                    if (r !is Result.Ok) error = inviteError(r)
                                }
                            }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Use")) }
                        }
                    }
                    error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
    if (how) {
        AlertDialog(
            onDismissRequest = { how = false },
            title = { Text(tr("How it works")) },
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
}

/** "Founding members: 37 of 100 spots left", your progress, or your number. */
@Composable
fun FounderSection(f: IroncueApi.Founder) {
    Text(tr("Founding members"), style = MaterialTheme.typography.labelLarge)
    when {
        f.number != null -> Text(tr("You're founding member #{0}. Thank you for being here from the start!", f.number), style = MaterialTheme.typography.bodyMedium)
        f.left > 0 -> {
            Text(tr("{0} of {1} spots left. Finish 2 workouts on 2 different days (20+ minutes and 6+ sets each) to get 3 months of Pro and the Founding member badge.", f.left, f.total),
                style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(progress = { f.progress / f.needed.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
            Text(tr("{0} of {1} workouts", f.progress, f.needed), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        else -> Text(tr("All {0} founding-member spots are taken.", f.total), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
    }
}

/** Shown once, right after the account becomes a founding member. */
@Composable
fun FounderCelebrationDialog(number: Int, onOpenRewards: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🏅", style = MaterialTheme.typography.displayLarge)
                    Surface(shape = RoundedCornerShape(50), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
                        Text(tr("FOUNDING MEMBER #{0}", number), style = MaterialTheme.typography.labelLarge, color = Brand.BlueInk, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                    Text(tr("You're one of the first 100"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    Text(tr("3 months of Pro are yours, and a badge on your profile."), style = MaterialTheme.typography.bodyLarge, color = Brand.Muted, textAlign = TextAlign.Center)
                }
                Button(onClick = onOpenRewards, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Get my Pro code")) }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Later")) }
            }
        }
    }
}
