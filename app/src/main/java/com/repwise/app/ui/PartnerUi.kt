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
    val authMessage by vm.authMessage.collectAsStateWithLifecycle()
    val signingIn by vm.signingIn.collectAsStateWithLifecycle()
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
                    Button(onClick = onSignIn, enabled = !signingIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(if (signingIn) tr("Signing in…") else tr("Sign in with Google"))
                    }
                    authMessage?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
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
                    // ---- synced program
                    SyncCard(vm, partner, ps.myId, ps.busy)
                    // ---- fair fight
                    FairFightCard(vm, partner, ps.myId, ps.scores)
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


private val WEEK = java.time.DayOfWeek.entries

private fun dayShort(d: java.time.DayOfWeek): String = d.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SyncCard(vm: MainViewModel, partner: IroncueApi.Partner, myId: String?, busy: Boolean) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val myDays = ((profile as? com.repwise.app.ProfileLoad.Ready)?.profile?.daysPerWeek) ?: 3
    val sync = partner.sync
    var editing by remember(sync) { mutableStateOf(false) }
    val currentSplit = com.repwise.app.engine.SyncSplit.parse(sync?.split)
    var split by remember(sync, editing) { mutableStateOf(currentSplit ?: com.repwise.app.engine.SyncSplit.suggested(myDays, myDays)) }
    var days by remember(sync, editing) {
        mutableStateOf(sync?.days?.map { java.time.DayOfWeek.of(it) }?.toSet() ?: defaultDays(myDays))
    }
    Card {
        Text(tr("Synced program"), style = MaterialTheme.typography.titleMedium)
        if (sync != null && currentSplit != null && !editing) {
            Text(tr("Same days, same muscles: {0}. Each of you keeps your own weights and progress.", currentSplit.label), color = Brand.Muted, style = MaterialTheme.typography.bodyMedium)
            val anchor = runCatching { java.time.LocalDate.parse(sync.anchor) }.getOrNull()
            if (anchor != null) {
                val up = com.repwise.app.engine.SyncedSchedule.upcoming(currentSplit, sync.days.map { java.time.DayOfWeek.of(it) }.toSet(), anchor, java.time.LocalDate.now(), 4)
                up.forEach { d ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(d.date), modifier = Modifier.width(110.dp), style = MaterialTheme.typography.bodyMedium)
                        Text(d.day.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Text(
                if (sync.by == myId) tr("You set this up. {0} sees the same plan.", partner.name) else tr("{0} set this up. You both see the same plan.", partner.name),
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editing = true }, enabled = !busy) { Text(tr("Change")) }
                TextButton(onClick = { vm.setProgramSync(null, emptySet()) }, enabled = !busy) { Text(tr("Stop syncing"), color = Brand.Down) }
            }
        } else {
            Text(tr("Line up your programs with {0}: you train the same muscles on the same days, each with your own weights. Pick a split and your shared days.", partner.name), color = Brand.Muted, style = MaterialTheme.typography.bodyMedium)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.repwise.app.engine.SyncSplit.entries.forEach { sp ->
                    androidx.compose.material3.FilterChip(selected = split == sp, onClick = { split = sp }, label = { Text(sp.label) })
                }
            }
            Text(tr("Training days"), style = MaterialTheme.typography.labelLarge)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WEEK.forEach { d ->
                    androidx.compose.material3.FilterChip(
                        selected = d in days,
                        onClick = { days = if (d in days) days - d else days + d },
                        label = { Text(dayShort(d)) },
                    )
                }
            }
            Button(
                onClick = { vm.setProgramSync(split, days); editing = false },
                enabled = !busy && days.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(if (sync == null) tr("Sync our programs") else tr("Save")) }
            if (editing) TextButton(onClick = { editing = false }) { Text(tr("Cancel")) }
        }
    }
}

private fun defaultDays(perWeek: Int): Set<java.time.DayOfWeek> = when (perWeek.coerceIn(1, 7)) {
    1 -> setOf(java.time.DayOfWeek.MONDAY)
    2 -> setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.THURSDAY)
    3 -> setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.WEDNESDAY, java.time.DayOfWeek.FRIDAY)
    4 -> setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY, java.time.DayOfWeek.THURSDAY, java.time.DayOfWeek.FRIDAY)
    5 -> setOf(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY, java.time.DayOfWeek.WEDNESDAY, java.time.DayOfWeek.FRIDAY, java.time.DayOfWeek.SATURDAY)
    else -> WEEK.take(perWeek).toSet()
}

@Composable
private fun FairFightCard(vm: MainViewModel, partner: IroncueApi.Partner, myId: String?, scores: List<IroncueApi.Score>) {
    val mineLocal by vm.myFairScore.collectAsStateWithLifecycle()
    val month = java.time.YearMonth.now()
    val period = month.toString()
    val theirs = scores.firstOrNull { it.userId == partner.id && it.period == period }?.let { com.repwise.app.engine.FairScore(it.pct, it.lifts, it.sessions) }
    val mine = mineLocal ?: scores.firstOrNull { it.userId == myId && it.period == period }?.let { com.repwise.app.engine.FairScore(it.pct, it.lifts, it.sessions) }
    val monthName = month.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    Card {
        Text(tr("Fair fight · {0}", monthName), style = MaterialTheme.typography.titleMedium)
        Text(tr("Who improved more on their own lifts this month: not who lifts more."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
        FairRow(tr("You"), mine, Brand.Blue)
        FairRow(partner.name, theirs, Brand.Up)
        val verdict = com.repwise.app.engine.FairFight.verdict(mine, theirs)
        Text(
            when (verdict) {
                com.repwise.app.engine.FairFight.Verdict.ME -> tr("You're ahead this month. 💪")
                com.repwise.app.engine.FairFight.Verdict.PARTNER -> tr("{0} is ahead this month. Your move!", partner.name)
                com.repwise.app.engine.FairFight.Verdict.TIE -> tr("Dead even. 🤝")
                com.repwise.app.engine.FairFight.Verdict.NOT_YET -> tr("Not enough training yet this month to compare. Keep logging.")
            },
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
        )
        val last = month.minusMonths(1).toString()
        val lastMine = scores.firstOrNull { it.userId == myId && it.period == last }
        val lastTheirs = scores.firstOrNull { it.userId == partner.id && it.period == last }
        if (lastMine != null && lastTheirs != null) {
            val v = com.repwise.app.engine.FairFight.verdict(
                com.repwise.app.engine.FairScore(lastMine.pct, lastMine.lifts, lastMine.sessions),
                com.repwise.app.engine.FairScore(lastTheirs.pct, lastTheirs.lifts, lastTheirs.sessions),
            )
            val lastName = month.minusMonths(1).month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
            Text(
                when (v) {
                    com.repwise.app.engine.FairFight.Verdict.ME -> tr("{0}: you won.", lastName)
                    com.repwise.app.engine.FairFight.Verdict.PARTNER -> tr("{0}: {1} won.", lastName, partner.name)
                    com.repwise.app.engine.FairFight.Verdict.TIE -> tr("{0}: a draw.", lastName)
                    com.repwise.app.engine.FairFight.Verdict.NOT_YET -> ""
                },
                color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            tr("How it works: for each lift you did both this month and in the 12 weeks before, your best set this month is compared with your best before. Your score is the average change. One lift can count for at most ±50%."),
            color = Brand.Muted, style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun FairRow(name: String, score: com.repwise.app.engine.FairScore?, color: Color) {
    val pct = score?.pct
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                if (pct == null) "—" else (if (pct > 0) "+" else "") + "%.1f%%".format(Locale.getDefault(), pct),
                style = MaterialTheme.typography.titleMedium, color = if (pct == null) Brand.Muted else color,
            )
        }
        LinearProgressIndicator(
            progress = { ((pct ?: 0.0) / 20.0).toFloat().coerceIn(0f, 1f) },
            color = color, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        )
        if (score != null) Text(tr("{0} lifts compared · {1} workouts", score.lifts, score.sessions), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
    }
}
