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
    r is Result.Rejected && r.code == 429 -> tr("Too many tries. Wait a minute and try again.")
    r is Result.Offline -> tr("You're offline. Try again when you're connected.")
    else -> tr("Something went wrong. Try again.")
}

/**
 * Invite a friend: your code and link, a field to use a friend's code (new accounts), your progress, and your
 * 2-week Pro code once earned (redeemed in Google Play's own screen).
 */
@Composable
fun InviteDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val info by vm.invite.collectAsState()
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reward by remember { mutableStateOf<IroncueApi.InviteReward?>(null) }
    var rewardNote by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        val r = vm.loadInvite()
        if (r !is Result.Ok) error = inviteError(r)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Invite a friend")) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    tr("When a friend signs up with your code and finishes 2 workouts on 2 different days (20+ minutes and 6+ sets each), you both get 2 weeks of Ironcue Pro."),
                    style = MaterialTheme.typography.bodyMedium,
                )
                val i = info
                if (i == null) {
                    Text(error ?: tr("Loading…"), color = Brand.Muted)
                    return@Column
                }
                Text(tr("Your code"), style = MaterialTheme.typography.labelLarge)
                Text(i.code, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Button(onClick = {
                    val text = tr("Train with me on Ironcue. Sign up and enter my code {0} in Account → Invite a friend: {1}", i.code, i.url)
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tr("Share")))
                }) { Text(tr("Share my invite")) }
                if (i.friendsJoined > 0) {
                    Text(
                        tr("{0} joined with your code, {1} finished their 2 workouts.", i.friendsJoined, i.friendsQualified),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                    )
                }
                if (i.inviterRewarded) Text(tr("You've earned your invite reward. Thanks for spreading the word!"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)

                // Joined with someone's code: progress.
                i.joined?.let { j ->
                    Text(tr("Your invite"), style = MaterialTheme.typography.labelLarge)
                    if (j.qualified) Text(tr("Done! You both earned 2 weeks of Pro."), style = MaterialTheme.typography.bodyMedium)
                    else {
                        LinearProgressIndicator(progress = { j.progress / j.needed.coerceAtLeast(1).toFloat() }, modifier = Modifier.fillMaxWidth())
                        Text(tr("{0} of {1} workouts. Each needs 20+ minutes and 6+ sets, on different days.", j.progress, j.needed),
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                }
                // Use a friend's code (only new accounts; the server checks).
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
                // Your reward: a Google Play promo code, redeemed in the Play Store.
                i.reward?.let { rw ->
                    Text(tr("Your reward"), style = MaterialTheme.typography.labelLarge)
                    val shown = reward ?: rw.takeIf { it.code != null }
                    if (shown?.code != null) {
                        Text(shown.code, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
                        if (shown.platform == "ios") {
                            Text(tr("This is an App Store code: redeem it on your iPhone."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        } else Button(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/redeem?code=" + Uri.encode(shown.code))))
                            }
                        }) { Text(tr("Redeem in Google Play")) }
                    } else Button(enabled = !busy, onClick = {
                        busy = true; rewardNote = null
                        scope.launch {
                            val r = vm.withAccount { IroncueApi.rewardCode(it) }
                            busy = false
                            when {
                                r is Result.Ok -> reward = r.value
                                r is Result.Rejected && r.code == 409 -> rewardNote = tr("Your reward is ready, and codes are on their way. Check back soon.")
                                else -> rewardNote = inviteError(r)
                            }
                        }
                    }) { Text(tr("Get my 2-week code")) }
                    rewardNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                }
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } },
    )
}
