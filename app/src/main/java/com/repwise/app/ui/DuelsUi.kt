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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
internal fun metricName(metric: String) = if (metric == "sets") tr("Most sets") else tr("Most workouts")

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
    if (creating) ChallengeMakerDialog(vm, group = true) { creating = false }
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

