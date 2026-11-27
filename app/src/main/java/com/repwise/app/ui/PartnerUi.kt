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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.repwise.app.engine.CoupleGoals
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

/** What your partner has done so far in a live session. */
data class PartnerLive(val name: String, val online: Boolean, val setsDone: Int, val last: String?, val finished: Boolean, val resting: Int?)

fun partnerLive(live: LiveState, partnerId: String?, fallbackName: String): PartnerLive {
    val theirs = live.events.filter { it.userId == partnerId }
    val done = mutableSetOf<String>()
    var last: String? = null
    var finished = false
    var restUntil: Long? = null
    for (e in theirs) when (e.type) {
        "set" -> {
            done += "${e.exercise}#${e.set}"
            val load = if ((e.weightKg ?: 0.0) > 0) "${Units.w(e.weightKg!!)} × ${e.reps}" else tr("{0} reps", e.reps ?: 0)
            last = tr("{0} set {1} ✓ {2}", tr(e.exercise ?: ""), e.set ?: 0, load)
        }
        "unset" -> done -= "${e.exercise}#${e.set}"
        "rest" -> restUntil = e.at + (e.seconds ?: 0) * 1000L
        "finish" -> finished = true
    }
    val name = theirs.lastOrNull()?.name?.takeIf { it.isNotBlank() } ?: fallbackName
    val restLeft = restUntil?.let { ((it - System.currentTimeMillis()) / 1000).toInt() }?.takeIf { it > 0 }
    return PartnerLive(name, partnerId != null && partnerId in live.online, done.size, last, finished, restLeft)
}


/** Strip at the top of the live workout while training together: partner's progress and cheers. */
@Composable
fun LiveStrip(vm: MainViewModel) {
    val live by vm.liveState.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val l = live ?: return
    val partnerId = ps.partner?.id
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(l.events.size) { while (true) { kotlinx.coroutines.delay(1000); tick++ } }
    val p = remember(l, tick) { partnerLive(l, partnerId, ps.partner?.name ?: tr("Partner")) }
    val lastCheer = l.events.lastOrNull { it.type == "cheer" && it.userId == partnerId && System.currentTimeMillis() - it.at < 6000 }

    Surface(shape = RoundedCornerShape(18.dp), color = Focus.Card, border = BorderStroke(1.dp, Focus.Border)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (p.online) Focus.Done else Focus.Muted))
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        p.finished -> tr("{0} finished · {1} sets", p.name, p.setsDone)
                        !l.connected -> tr("Reconnecting…")
                        p.online -> tr("Training with {0} · {1} sets", p.name, p.setsDone)
                        else -> tr("Waiting for {0} to join", p.name)
                    },
                    color = Focus.Text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { vm.leaveLive() }) { Text(tr("Leave"), color = Focus.Muted) }
            }
            p.last?.let { Text(it, color = Focus.Muted, style = MaterialTheme.typography.bodyMedium) }
            p.resting?.let { Text(tr("{0} is resting · {1}", p.name, fmtSeconds(it)), color = Focus.Accent, style = MaterialTheme.typography.bodySmall) }
            lastCheer?.let { Text(tr("{0} sent {1}", p.name, it.emoji ?: ""), color = Focus.Text, fontSize = 18.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PartnerManager.CHEERS.take(3).forEach { e ->
                    Surface(
                        onClick = { vm.cheer(e) }, shape = RoundedCornerShape(12.dp), color = Focus.Control,
                        modifier = Modifier.heightIn(min = 44.dp).semantics { contentDescription = tr("Send {0}", e) },
                    ) { Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) } }
                }
            }
        }
    }
}

private fun fmtSeconds(s: Int) = "%d:%02d".format(s / 60, s % 60)

/** Shown when your partner has started a session you haven't joined. */
@Composable
fun JoinLiveCard(vm: MainViewModel, onJoined: () -> Unit, dark: Boolean = false) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val live by vm.liveState.collectAsStateWithLifecycle()
    val s = ps.liveAvailable ?: return
    if (live?.session?.id == s.id) return
    val fromPartner = s.hostId != ps.myId
    Surface(shape = RoundedCornerShape(18.dp), color = if (dark) Focus.Card else Brand.BlueSoft, border = BorderStroke(1.dp, if (dark) Focus.Border else Brand.BlueBorder)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (fromPartner) tr("{0} started training together", s.hostName.ifBlank { ps.partner?.name ?: tr("Your partner") })
                else tr("Your train-together session is open"),
                style = MaterialTheme.typography.titleMedium, color = if (dark) Focus.Text else Brand.BlueInk,
            )
            if (s.plan.isNotEmpty()) {
                Text(s.plan.joinToString(" · ") { tr(it.exercise) }, style = MaterialTheme.typography.bodySmall, color = if (dark) Focus.Muted else Brand.Muted, maxLines = 2)
            }
            Button(onClick = { vm.joinTrainTogether(s, onJoined) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (fromPartner) tr("Join") else tr("Rejoin"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerScreen(vm: MainViewModel, onBack: () -> Unit, onSignIn: () -> Unit, onGoToWorkout: () -> Unit) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val live by vm.liveState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.refreshPartner() }
    var confirmUnlink by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = { Text(tr("Training partner")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ps.message?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodyMedium) }
            val partner = ps.partner
            when {
                !ps.signedIn -> Card {
                    Text(tr("Train with your partner"), style = MaterialTheme.typography.titleLarge)
                    Text(tr("Link up with one person you train with. See each other's workouts, share a weekly goal, and train together live, each with your own weights."), color = Brand.Muted)
                    Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Sign in with Google")) }
                }
                partner == null -> LinkCard(vm, ps.invite, ps.busy, context)
                else -> {
                    Card {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(48.dp).clip(CircleShape).background(Brand.Blue), contentAlignment = Alignment.Center) {
                                Text(partner.name.take(1).uppercase(), color = Color.White, style = MaterialTheme.typography.titleLarge)
                            }
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(partner.name, style = MaterialTheme.typography.titleLarge)
                                Text(tr("Partners since {0}", shortDate(partner.since)), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    // ---- train together
                    JoinLiveCard(vm, onJoined = onGoToWorkout)
                    if (live == null && ps.liveAvailable == null) {
                        Card {
                            Text(tr("Train together"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (active != null) tr("{0} joins your current workout: same exercises, their own weights. You'll see each other's sets live.", partner.name)
                                else tr("Starts today's workout and invites {0}: same exercises, each with your own weights. You'll see each other's sets live.", partner.name),
                                color = Brand.Muted, style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(
                                onClick = { vm.startTrainTogether(onGoToWorkout) }, enabled = !ps.busy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text(tr("Start training together")) }
                        }
                    } else if (live != null) {
                        Card {
                            Text(tr("You're training together now."), style = MaterialTheme.typography.titleMedium)
                            Button(onClick = onGoToWorkout, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Back to the workout")) }
                        }
                    }
                    // ---- couple goals
                    GoalCard(vm, partner, ps.myId, ps.feed)
                    // ---- their recent workouts
                    val theirs = ps.feed.filter { it.userId == partner.id }.take(10)
                    Card {
                        Text(tr("{0}'s recent workouts", partner.name), style = MaterialTheme.typography.titleMedium)
                        if (theirs.isEmpty()) Text(tr("Nothing yet. Workouts show here once they finish one."), color = Brand.Muted)
                        theirs.forEach { FeedRow(it) }
                    }
                    TextButton(onClick = { confirmUnlink = true }) { Text(tr("Unlink {0}", partner.name), color = Brand.Down) }
                }
            }
        }
    }
    if (confirmUnlink) {
        AlertDialog(
            onDismissRequest = { confirmUnlink = false },
            title = { Text(tr("Unlink your partner?")) },
            text = { Text(tr("You'll stop seeing each other's workouts and goals, and any live session ends. Your own workouts aren't affected.")) },
            confirmButton = { TextButton(onClick = { confirmUnlink = false; vm.unlinkPartner() }) { Text(tr("Unlink"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmUnlink = false }) { Text(tr("Cancel")) } },
        )
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun LinkCard(vm: MainViewModel, invite: IroncueApi.Invite?, busy: Boolean, context: android.content.Context) {
    var code by remember { mutableStateOf("") }
    Card {
        Text(tr("Link with your partner"), style = MaterialTheme.typography.titleLarge)
        Text(tr("One of you shares a code, the other types it in. You can unlink at any time."), color = Brand.Muted)
        if (invite == null) {
            Button(onClick = { vm.createPartnerInvite() }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Get my code")) }
        } else {
            val shown = invite.code.chunked(4).joinToString("-")
            Text(shown, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = Brand.Blue, modifier = Modifier.semantics { contentDescription = invite.code.toCharArray().joinToString(" ") })
            Text(tr("Valid for 24 hours, for one person."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = {
                val text = tr("Train with me on Ironcue: open Account → Training partner and enter {0}", shown)
                runCatching {
                    context.startActivity(android.content.Intent.createChooser(
                        android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), null,
                    ))
                }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Share code")) }
        }
    }
    Card {
        Text(tr("Have a code?"), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = code, onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(9) },
            singleLine = true, label = { Text(tr("Partner's code")) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { vm.acceptPartnerInvite(code) }, enabled = !busy && code.count { it.isLetterOrDigit() } == 8,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(tr("Link")) }
    }
}

@Composable
private fun GoalCard(vm: MainViewModel, partner: IroncueApi.Partner, myId: String?, feed: List<IroncueApi.FeedItem>) {
    val me = myId ?: return
    val p = remember(feed, partner.weeklyGoal) {
        CoupleGoals.compute(feed.map { PairSession(it.userId, it.startedAt) }, me, partner.id, partner.weeklyGoal, System.currentTimeMillis(), linkedAt = partner.since)
    }
    Card {
        Text(tr("Couple goal"), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("{0} sessions a week together", p.weeklyGoal), modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { vm.setCoupleGoal(p.weeklyGoal - 1) }, enabled = p.weeklyGoal > 1, modifier = Modifier.size(44.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("−") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { vm.setCoupleGoal(p.weeklyGoal + 1) }, enabled = p.weeklyGoal < 28, modifier = Modifier.size(44.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("+") }
        }
        LinearProgressIndicator(progress = { (p.together.toFloat() / p.weeklyGoal).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)))
        Text(
            if (p.weekDone) tr("Goal reached this week: {0} of {1}!", p.together, p.weeklyGoal)
            else tr("This week: {0} of {1} · you {2}, {3} {4}", p.together, p.weeklyGoal, p.mine, partner.name, p.theirs),
            color = if (p.weekDone) Brand.Up else Brand.Muted, style = MaterialTheme.typography.bodyMedium,
        )
        if (p.sameDays > 0) Text(tr("Trained on the same day {0} times this week", p.sameDays), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("🔥 ${p.streakWeeks}", tr("week streak"), Modifier.weight(1f))
            Stat("${p.monthTogether}/${p.monthTarget}", tr("monthly challenge"), Modifier.weight(1f))
        }
        Text(tr("Monthly challenge: {0} sessions between you this month.", p.monthTarget), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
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
private fun FeedRow(item: IroncueApi.FeedItem) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("${item.title.ifBlank { tr("Workout") }} · ${shortDate(item.startedAt)}", style = MaterialTheme.typography.titleSmall)
        Text(tr("{0} min · {1} sets", item.minutes, item.sets), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        item.exercises.take(4).forEach { e -> Text("${tr(e.name)} · ${e.best}", style = MaterialTheme.typography.bodySmall) }
        item.records.take(3).forEach { r -> Text("🏆 $r", color = Brand.Up, style = MaterialTheme.typography.bodySmall) }
    }
}

private fun shortDate(ts: Long): String =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()))
