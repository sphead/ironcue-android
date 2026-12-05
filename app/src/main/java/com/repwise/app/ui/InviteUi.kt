package com.repwise.app.ui

import android.content.Intent
import android.net.Uri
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

/**
 * Invite a friend and founding members: your code and link, the milestones, a field to use a friend's code (new
 * accounts), your progress, the founding-member counter, and each Pro code you've earned (redeemed in Google Play's
 * own screen).
 */
@Composable
fun InviteDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val info by vm.invite.collectAsState()
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // Codes fetched in this dialog, by reward kind.
    var fetched by remember { mutableStateOf<Map<String, IroncueApi.InviteReward>>(emptyMap()) }
    var rewardNote by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        val r = vm.loadInvite()
        if (r !is Result.Ok) error = inviteError(r)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Invite friends")) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val i = info
                if (i == null) {
                    Text(error ?: tr("Loading…"), color = Brand.Muted)
                    return@Column
                }
                // ---- founding members
                i.founder?.let { f -> FounderSection(f) }

                // ---- your code and the milestones
                Text(
                    tr("When a friend signs up with your code and finishes 2 workouts on 2 different days (20+ minutes and 6+ sets each), they get 2 weeks of Ironcue Pro, and you earn:"),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val milestones = i.milestones.ifEmpty {
                    listOf(IroncueApi.Milestone(1, 14, false), IroncueApi.Milestone(3, 30, false), IroncueApi.Milestone(6, 90, false))
                }
                milestones.forEach { m ->
                    val label = if (m.friends == 1) tr("1 friend: {0} of Pro", proLength(m.days)) else tr("{0} friends: {1} more of Pro", m.friends, proLength(m.days))
                    Text((if (m.reached) "✓ " else "• ") + label, style = MaterialTheme.typography.bodyMedium,
                        color = if (m.reached) Brand.Up else MaterialTheme.colorScheme.onSurface)
                }
                Text(tr("Your code"), style = MaterialTheme.typography.labelLarge)
                Text(i.code, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Button(onClick = {
                    val text = tr("Train with me on Ironcue. Sign up and enter my code {0} in Account → Invite friends: {1}", i.code, i.url)
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tr("Share")))
                }) { Text(tr("Share my invite")) }
                if (i.friendsJoined > 0) {
                    Text(
                        tr("{0} joined with your code, {1} finished their 2 workouts.", i.friendsJoined, i.friendsQualified),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                    )
                }
                i.nextMilestone?.let { n ->
                    if (i.friendsQualified > 0) Text(tr("Next: {0} at {1} friends.", proLength(n.days), n.friends), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                } ?: run {
                    if (i.friendsQualified >= 6) Text(tr("You've earned every invite reward. Thanks for spreading the word!"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }

                // ---- joined with someone's code: progress
                i.joined?.let { j ->
                    Text(tr("Your invite"), style = MaterialTheme.typography.labelLarge)
                    if (j.qualified) Text(tr("Done! You earned 2 weeks of Pro."), style = MaterialTheme.typography.bodyMedium)
                    else {
                        LinearProgressIndicator(progress = { j.progress / j.needed.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
                        Text(tr("{0} of {1} workouts. Each needs 20+ minutes and 6+ sets, on different days.", j.progress, j.needed),
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                }
                // ---- use a friend's code (only new accounts; the server checks)
                if (i.joined == null) {
                    Text(tr("Have a friend's code?"), style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            code, { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                            singleLine = true, placeholder = { Text("ABCD2345") }, modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(enabled = !busy && code.length == 8, onClick = {
                            busy = true; error = null
                            scope.launch {
                                val r = vm.claimInvite(code)
                                busy = false
                                if (r !is Result.Ok) error = inviteError(r)
                            }
                        }) { Text(tr("Use")) }
                    }
                }
                // ---- your rewards: one Google Play promo code each, redeemed in the Play Store
                if (i.rewards.isNotEmpty()) Text(tr("Your rewards"), style = MaterialTheme.typography.labelLarge)
                i.rewards.forEach { rw ->
                    Text(rewardTitle(rw), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    val shown = fetched[rw.kind] ?: rw.takeIf { it.code != null }
                    val c = shown?.code
                    if (c != null) {
                        Text(c, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
                        if (shown?.platform == "ios") {
                            Text(tr("This is an App Store code: redeem it on your iPhone."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        } else OutlinedButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/redeem?code=" + Uri.encode(c))))
                            }
                        }) { Text(tr("Redeem in Google Play")) }
                    } else Button(enabled = !busy, onClick = {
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
                    }) { Text(tr("Get my code")) }
                }
                rewardNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } },
    )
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("You're founding member #{0}!", number)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🏅", style = MaterialTheme.typography.displayMedium)
                Text(tr("You finished 2 workouts on 2 different days, early on. You get 3 months of Ironcue Pro and the Founding member badge on your Community profile."))
                Text(tr("Your Pro code is in Account → Invite friends."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        },
        confirmButton = { Button(onClick = onOpenRewards) { Text(tr("Get my code")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Later")) } },
    )
}
