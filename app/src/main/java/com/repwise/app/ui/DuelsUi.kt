package com.repwise.app.ui

import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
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

/** Your duels, a card each: the invite, the score so far, or how it ended. */
@Composable
fun DuelsCard(vm: MainViewModel, onUser: (String) -> Unit) {
    val data by vm.duels.collectAsStateWithLifecycle()
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadDuels() }
    val now = System.currentTimeMillis()
    data?.list.orEmpty().forEach { d ->
        if (d.status == "pending") RedCard(hot = d.incoming) {
            Label(if (d.incoming) tr("Duel invite") else tr("Duel sent"), Brand.Link)
            PersonRow(tr("You vs {0}", d.displayName), metricName(d.metric) + " · " + tr("{0} days", d.days), d.username, size = 48.dp, onClick = { onUser(d.username) }, person = d.displayName) {
                if (!d.incoming) TextButton(onClick = { vm.answerDuel(d.id, "cancel") }) { Text(tr("Cancel")) }
            }
            if (d.incoming) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { BigButton(tr("Accept")) { vm.answerDuel(d.id, "accept") } }
                Box(Modifier.weight(1f)) { BigButton(tr("Decline"), quiet = true) { vm.answerDuel(d.id, "decline") } }
            } else Small(tr("Waiting for them to accept."))
        } else RedCard(hot = d.status == "active") {
            Label(if (d.status == "active") tr("Duel · {0} days left", ((d.endsAt ?: now) - now).coerceAtLeast(0) / DAY + 1) else tr("Duel"), Brand.Link)
            Row(Modifier.fillMaxWidth().clickable { onUser(d.username) }, verticalAlignment = Alignment.CenterVertically) {
                @Composable fun side(name: String, user: String?, n: Int, label: String) = Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    PersonAvatar(name, 52, user); Text("$n", style = com.repwise.app.ui.theme.numberStyle(48)); Small(label)
                }
                side(me?.displayName ?: tr("You"), me?.username, d.mine, tr("You"))
                Text("VS", style = com.repwise.app.ui.theme.numberStyle(28), color = Brand.Link)
                side(d.displayName, d.username, d.theirs, d.displayName)
            }
            val part = (if (d.mine + d.theirs == 0) 0.5f else d.mine.toFloat() / (d.mine + d.theirs)).coerceIn(0.04f, 0.96f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(part).height(9.dp).clip(RoundedCornerShape(5.dp)).background(Brand.Blue))
                Box(Modifier.weight(1 - part).height(9.dp).clip(RoundedCornerShape(5.dp)).background(Them))
            }
            if (d.status == "done") Text(when (d.result) { "won" -> tr("You won 🏆"); "lost" -> tr("They won"); else -> tr("Tie") }, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium,
                color = if (d.result == "won") Brand.Up else Brand.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Small(metricName(d.metric), Modifier.fillMaxWidth(), center = true)
        }
    }
}

/** Goals friends made for a group: your progress, who's in it, and Join. */
@Composable
fun OwnChallengesBlock(vm: MainViewModel, canCreate: Boolean, showEmpty: Boolean = true) {
    val list by vm.ownChallenges.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadOwnChallenges() }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val now = System.currentTimeMillis()
    val l = list.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (l.isNotEmpty() || showEmpty) Label(tr("Friends' challenges"))
        if (l.isEmpty() && showEmpty) Small(tr("Make a challenge for you and your friends. People who follow you can join."))
        l.forEach { c ->
            RedCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IconTile(Icons.Filled.Flag)
                    Column(Modifier.weight(1f)) {
                        Text(c.title, style = MaterialTheme.typography.titleSmall)
                        Small(listOf(metricLabel(c.metric, c.target), tr("{0} days left", (c.endsAt - now).coerceAtLeast(0) / DAY + 1), tr("by {0}", c.ownerName), tr("{0} joined", c.members)).joinToString(" · "))
                    }
                    if (!c.mine && !c.joined) Button(onClick = { vm.joinOwnChallenge(c.id, true) }) { Text(tr("Join")) }
                }
                if (c.joined) Meter((c.progress.toFloat() / c.target.coerceAtLeast(1)).coerceIn(0f, 1f))
                c.top.take(5).forEachIndexed { i, e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", Modifier.width(24.dp), style = com.repwise.app.ui.theme.numberStyle(22), color = if (e.you) Brand.Link else Brand.Muted)
                        Text(if (e.you) tr("You") else e.displayName, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Small("${e.progress.coerceAtMost(c.target)}/${c.target}")
                    }
                }
                if (c.mine || c.joined) LineButton(if (c.mine) tr("Delete") else tr("Leave")) { if (c.mine) deleting = c.id else vm.joinOwnChallenge(c.id, false) }
            }
        }
        if (canCreate) BigButton(tr("Make a challenge"), quiet = true) { creating = true }
    }
    if (creating) ChallengeMakerDialog(vm, group = true) { creating = false }
    deleting?.let { id -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text(tr("Delete this challenge?")) },
        confirmButton = { TextButton(onClick = { deleting = null; vm.deleteOwnChallenge(id) }) { Text(tr("Delete"), color = Brand.Down) } }, dismissButton = { TextButton(onClick = { deleting = null }) { Text(tr("Cancel")) } }) }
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

