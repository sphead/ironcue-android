package com.repwise.app.ui

import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.CrewGoals
import com.repwise.app.engine.PairSession
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

private val Gold = Color(0xFFF5B83D)
private val GoldBg = Color(0xFF2A2312)
private val Live = Color(0xFF4ADE80)

/** Compete: your duels, "Challenge someone", this month's challenges, friends' challenges, the crew's Fair fight and Boards. */
@Composable
fun CompeteScreen(vm: MainViewModel, onUser: (String) -> Unit, onMonthly: () -> Unit, onBoards: () -> Unit) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val duels by vm.duels.collectAsStateWithLifecycle()
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    var making by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadDuels(); vm.loadOwnChallenges(); vm.loadChallenges() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (duels?.list.isNullOrEmpty()) NoteCard(Icons.Filled.EmojiEvents, tr("No duels yet"), tr("Challenge a friend, or make a goal for a group."))
        else DuelsCard(vm, onUser)
        BigButton(tr("Challenge someone"), enabled = me?.public == true) { making = true }
        if (me?.public != true) Small(tr("Turn on your public profile to challenge people."))
        Label(tr("This month"))
        MonthChallenges(vm)
        OwnChallengesBlock(vm, canCreate = false, showEmpty = false)
        ps.crew?.takeIf { it.members.size > 1 }?.let { c -> LeaderboardCard(vm, c, ps.myId, ps.scores) }
        Rows(
            { CardRow(Icons.Filled.Leaderboard, tr("Boards"), tr("See where you rank"), onBoards) },
            { CardRow(Icons.Filled.MilitaryTech, tr("Challenge badges"), tr("The ones you earned"), onMonthly) },
        )
    }
    if (making) ChallengeMakerDialog(vm) { making = false }
}

/** This month's challenges for everyone: the workouts one with a bar, the others in a list. */
@Composable
internal fun MonthChallenges(vm: MainViewModel) {
    val data by vm.communityChallenges.collectAsStateWithLifecycle()
    val local = remember(data) { vm.monthProgress() }
    val d = data ?: return Skeleton(1)
    fun left(end: Long) = (end - System.currentTimeMillis()).coerceAtLeast(0) / 86_400_000L + 1
    val month = java.time.LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.getDefault()).replaceFirstChar { it.uppercase() }
    d.list.firstOrNull { it.kind == "workouts" }?.let { c ->
        val n = if (c.joined) (local[c.kind] ?: c.progress).coerceAtMost(c.target) else 0
        RedCard {
            JarView(n, c.target)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tr("{0} challenge", if (com.repwise.app.engine.I18n.lang == "en") month else month.lowercase()), style = MaterialTheme.typography.titleSmall)
                    Small((if (c.joined) tr("{0} of {1} workouts", n, c.target) else challengeTitle(c.kind, c.target)) + " · " + tr("{0} days left", left(c.endsAt)))
                }
                if (!c.joined) Button(onClick = { vm.joinChallenge(c.id, true) }) { Text(tr("Join")) }
            }
            if (c.joined && n >= c.target) Small(tr("Full! The badge is yours."), color = Brand.Up)
            if (c.following > 0) Small(if (c.following == 1) tr("1 person you follow is in it.") else tr("{0} people you follow are in it.", c.following))
            if (c.joined) TextButton(onClick = { vm.joinChallenge(c.id, false) }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(tr("Leave")) }
        }
    }
    val rest = d.list.filter { it.kind != "workouts" }
    if (rest.isNotEmpty()) Rows(*rest.map { c -> @Composable {
        val n = if (c.joined) (local[c.kind] ?: c.progress).coerceAtMost(c.target) else 0
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(if (c.kind == "sets") Icons.Filled.Flag else Icons.Filled.MilitaryTech)
            Column(Modifier.weight(1f)) { Text(challengeTitle(c.kind, c.target), style = MaterialTheme.typography.titleSmall); Small(if (c.joined) tr("{0} of {1} · {2} joined", n, c.target, c.members) else tr("Not joined yet")) }
            if (c.joined) OutlinedButton(onClick = { vm.joinChallenge(c.id, false) }) { Text(tr("Leave")) } else Button(onClick = { vm.joinChallenge(c.id, true) }) { Text(tr("Join")) }
        }
    } }.toTypedArray())
}

