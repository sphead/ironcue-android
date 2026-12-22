package com.repwise.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.Radar
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

private const val DAY = 86_400_000L

private fun metricLabel(metric: String, n: Int) = if (metric == "sets") tr("{0} sets", n) else tr("{0} workouts", n)
private fun metricName(metric: String) = if (metric == "sets") tr("Most sets") else tr("Most workouts")

/** Duels on the Friends tab: invites to answer, running duels with the score, and results. */
@Composable
fun DuelsCard(vm: MainViewModel, onUser: (String) -> Unit) {
    val data by vm.duels.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadDuels() }
    val list = data?.list.orEmpty()
    if (list.isEmpty()) return
    val now = System.currentTimeMillis()
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("DUELS"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
            list.forEach { d ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            TextButton(onClick = { onUser(d.username) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                                Text(tr("You vs {0}", d.displayName), fontWeight = FontWeight.Bold, color = Brand.Ink)
                            }
                            Text(metricName(d.metric) + " · " + tr("{0} days", d.days), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        when (d.status) {
                            "active" -> Text(tr("{0} days left", ((d.endsAt ?: now) - now).coerceAtLeast(0) / DAY + 1), style = MaterialTheme.typography.labelMedium, color = Brand.Link)
                            "done" -> Text(when (d.result) { "won" -> tr("You won 🏆"); "lost" -> tr("They won"); else -> tr("Tie") },
                                fontWeight = FontWeight.Bold, color = if (d.result == "won") Brand.Up else Brand.Muted)
                        }
                    }
                    when {
                        d.status == "pending" && d.incoming -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.answerDuel(d.id, "accept") }, Modifier.weight(1f).heightIn(min = 44.dp)) { Text(tr("Accept")) }
                            OutlinedButton(onClick = { vm.answerDuel(d.id, "decline") }, Modifier.weight(1f).heightIn(min = 44.dp)) { Text(tr("Decline")) }
                        }
                        d.status == "pending" -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Waiting for them to accept."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.answerDuel(d.id, "cancel") }) { Text(tr("Cancel")) }
                        }
                        else -> {
                            val me by vm.socialProfile.collectAsStateWithLifecycle()
                            val them = Color(0xFF7C4DBC)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                @Composable fun side(name: String, user: String?, n: Int, label: String) = Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    PersonAvatar(name, 52, user)
                                    Text("$n", style = com.repwise.app.ui.theme.numberStyle(48))
                                    Text(label, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1)
                                }
                                side(me?.displayName ?: tr("You"), me?.username, d.mine, tr("You"))
                                Text("VS", style = com.repwise.app.ui.theme.numberStyle(28), color = Brand.Link)
                                side(d.displayName, d.username, d.theirs, d.displayName)
                            }
                            val part = if (d.mine + d.theirs == 0) 0.5f else d.mine.toFloat() / (d.mine + d.theirs)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.weight(part.coerceIn(0.04f, 0.96f)).height(9.dp).clip(RoundedCornerShape(5.dp)).background(Brand.Blue))
                                Box(Modifier.weight((1 - part).coerceIn(0.04f, 0.96f)).height(9.dp).clip(RoundedCornerShape(5.dp)).background(them))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pick a duel (what and how long) and send the invite. */
@Composable
fun StartDuelDialog(vm: MainViewModel, username: String, displayName: String, onDismiss: () -> Unit) {
    var metric by remember { mutableStateOf("workouts") }
    var days by remember { mutableStateOf(7) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var sent by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (sent) tr("Duel sent") else tr("Duel {0}", displayName)) },
        text = {
            if (sent) Text(tr("They have 3 days to accept. Only workouts logged live count."))
            else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Who does more in the time?"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("workouts", "sets").forEach { m -> FilterChip(metric == m, { metric = m }, { Text(metricName(m)) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 7, 14).forEach { d -> FilterChip(days == d, { days = d }, { Text(tr("{0} days", d)) }) }
                }
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            if (sent) TextButton(onClick = onDismiss) { Text(tr("Done")) }
            else Button(enabled = !busy, onClick = {
                busy = true; error = null
                scope.launch { val e = vm.startDuel(username, metric, days); busy = false; if (e == null) sent = true else error = e }
            }) { Text(tr("Send duel")) }
        },
        dismissButton = { if (!sent) TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

/** You against a friend: this week's sets per muscle group on one radar. */
@Composable
fun CompareDialog(vm: MainViewModel, username: String, onDismiss: () -> Unit) {
    var data by remember { mutableStateOf<IroncueApi.Compare?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(username) {
        when (val r = vm.withAccount { IroncueApi.compare(it, username) }) {
            is IroncueApi.Result.Ok -> data = r.value
            else -> failed = true
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(data?.let { tr("You vs {0}", it.displayName) } ?: tr("Compare")) },
        text = {
            val d = data
            when {
                failed -> Text(tr("You can't compare with this person. They choose who can, in their profile."))
                d == null -> Text(tr("Loading…"))
                else -> {
                    fun groups(m: Map<String, Int>) = Radar.axes.associateWith { m[it.name.lowercase()] ?: 0 }
                    val you = groups(d.you); val them = groups(d.them)
                    Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (you.values.sum() + them.values.sum() == 0) Text(tr("No sets logged by either of you this week yet."), color = Brand.Muted)
                        else {
                            // Both of you on the 3D bodies (3D-6).
                            CrewBodies(vm, d.you, d.them, d.displayName)
                            val (y, t) = Radar.scaled(you, them)
                            RadarChart(listOf(RadarSeries(t, Color(0xFFF472B6), filled = false), RadarSeries(y, Brand.Blue)), size = 220.dp,
                                description = Radar.axes.joinToString { "${it.label}: ${you[it]} / ${them[it]}" })
                            RadarKey(listOf(Brand.Blue to tr("You"), Color(0xFFF472B6) to d.displayName))
                            Text(tr("Sets this week per muscle group."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } },
    )
}

/** Who can duel and compare with you. */
@Composable
fun DuelSettingRows(vm: MainViewModel) {
    val data by vm.duels.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadDuels() }
    val current = data?.setting ?: "followers"
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(tr("Who can duel and compare with me"), style = MaterialTheme.typography.titleSmall)
        listOf("everyone" to tr("Everyone"), "followers" to tr("People who follow me"), "mutual" to tr("Only friends (we follow each other)"), "off" to tr("No one"))
            .forEach { (k, label) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                    RadioButton(current == k, { vm.setDuelMode(k) })
                    Text(label)
                }
            }
    }
}

/** Challenges friends made: join, see the top 10, and make your own. */
@Composable
fun OwnChallengesBlock(vm: MainViewModel, canCreate: Boolean, showEmpty: Boolean = true) {
    val list by vm.ownChallenges.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadOwnChallenges() }
    var creating by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Friends' challenges"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (canCreate) TextButton(onClick = { creating = true }) { Text(tr("Make one")) }
        }
        val l = list.orEmpty()
        if (l.isEmpty() && showEmpty) Text(tr("Make a challenge for you and your friends. People who follow you can join."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        l.forEach { c ->
            Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(c.title, fontWeight = FontWeight.Bold)
                    Text(listOf(metricLabel(c.metric, c.target), tr("{0} days left", ((c.endsAt - now) / DAY + 1).coerceAtLeast(0)), tr("by {0}", c.ownerName), tr("{0} joined", c.members)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    if (c.joined) LinearProgressIndicator(progress = { (c.progress.toFloat() / c.target).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                    c.top.take(5).forEachIndexed { i, e ->
                        Row {
                            Text("${i + 1}. ${if (e.you) tr("You") else e.displayName}", style = MaterialTheme.typography.bodySmall, fontWeight = if (e.you) FontWeight.Bold else null, modifier = Modifier.weight(1f))
                            Text("${e.progress.coerceAtMost(c.target)}/${c.target}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            c.mine -> TextButton(onClick = { vm.deleteOwnChallenge(c.id) }) { Text(tr("Delete"), color = Brand.Down) }
                            c.joined -> TextButton(onClick = { vm.joinOwnChallenge(c.id, false) }) { Text(tr("Leave")) }
                            else -> Button(onClick = { vm.joinOwnChallenge(c.id, true) }, Modifier.heightIn(min = 44.dp)) { Text(tr("Join")) }
                        }
                    }
                }
            }
        }
    }
    if (creating) CreateChallengeDialog(vm) { creating = false }
}

@Composable
private fun CreateChallengeDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var metric by remember { mutableStateOf("workouts") }
    var days by remember { mutableStateOf(14) }
    var target by remember { mutableStateOf("8") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val max = (if (metric == "sets") 90 else 3) * days
    val n = target.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("New challenge")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it.filter { c -> !c.isISOControl() }.take(40) }, label = { Text(tr("Name")) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("workouts", "sets").forEach { m -> FilterChip(metric == m, { metric = m }, { Text(if (m == "sets") tr("Sets") else tr("Workouts")) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 14, 30).forEach { d -> FilterChip(days == d, { days = d }, { Text(tr("{0} days", d)) }) }
                }
                OutlinedTextField(target, { target = it.filter(Char::isDigit).take(4) }, label = { Text(tr("Goal")) }, singleLine = true,
                    isError = n == null || n < 1 || n > max, supportingText = { Text(tr("1 to {0}", max)) })
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(enabled = !busy && title.trim().length >= 3 && n != null && n in 1..max, onClick = {
                busy = true; error = null
                scope.launch { val e = vm.createOwnChallenge(title.trim(), metric, n!!, days); busy = false; if (e == null) onDismiss() else error = e }
            }) { Text(tr("Create")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

/** Streaks among people you follow (weeks in a row on goal), from the boards. */
@Composable
fun StreakBoardCard(vm: MainViewModel, onUser: (String) -> Unit, onMore: () -> Unit) {
    var board by remember { mutableStateOf<IroncueApi.Board?>(null) }
    LaunchedEffect(Unit) {
        val r = vm.withAccount { IroncueApi.board(it, false, "following") }
        if (r is IroncueApi.Result.Ok) board = r.value
    }
    val b = board ?: return
    if (b.entries.size < 2) return
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("STREAKS · FRIENDS"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.weight(1f))
                TextButton(onClick = onMore) { Text(tr("All boards")) }
            }
            b.entries.take(5).forEach { e ->
                Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${e.rank}", fontWeight = FontWeight.Bold, color = Brand.Muted, modifier = Modifier.padding(end = 10.dp))
                    TextButton(onClick = { if (!e.mine) onUser(e.username) }, modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text(if (e.mine) tr("You") else e.displayName, color = Brand.Ink, fontWeight = if (e.mine) FontWeight.Bold else null, modifier = Modifier.fillMaxWidth())
                    }
                    Text("🔥 " + tr("{0} wk", e.value.toInt()), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

