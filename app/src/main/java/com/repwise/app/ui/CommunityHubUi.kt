package com.repwise.app.ui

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

/**
 * Compete: every way to compete in one place. Your crew's Fair fight (against your own past), duels and friends'
 * challenges, this month's community challenges, and "Challenge someone".
 */
@Composable
fun CompeteScreen(vm: MainViewModel, onUser: (String) -> Unit, onMonthly: () -> Unit) {
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val duels by vm.duels.collectAsStateWithLifecycle()
    val own by vm.ownChallenges.collectAsStateWithLifecycle()
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    var making by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadDuels(); vm.loadOwnChallenges() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(tr("Every way to compete, in one place."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted) }
        ps.crew?.takeIf { it.members.size > 1 }?.let { c -> item(key = "fair") { LeaderboardCard(vm, c, ps.myId, ps.scores) } }
        item { Text(tr("CHALLENGES"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, fontWeight = FontWeight.Bold) }
        if (duels?.list.isNullOrEmpty() && own.isNullOrEmpty()) item {
            Text(tr("No challenges yet. Challenge a friend, or make a goal for a group."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        if (!duels?.list.isNullOrEmpty()) item(key = "duels") { DuelsCard(vm, onUser) }
        item(key = "own") { OwnChallengesBlock(vm, canCreate = false, showEmpty = false) }
        item(key = "make") {
            Surface(onClick = { making = true }, enabled = me?.public == true, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("+ " + tr("Challenge someone"), color = if (me?.public == true) Brand.Blue else Brand.Muted, fontWeight = FontWeight.Bold) }
            }
            if (me?.public != true) Text(tr("Turn on your public profile to challenge people."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 6.dp))
        }
        item { Text(tr("THIS MONTH"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, fontWeight = FontWeight.Bold) }
        item {
            HubCard(onClick = onMonthly) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Community challenges"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(tr("Monthly goals everyone can join"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    Text("›", color = Brand.Muted, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
    if (making) ChallengeMakerDialog(vm) { making = false }
}

@Composable
private fun HubCard(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val inner = @Composable { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } }
    if (onClick != null) Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) { inner() }
    else Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) { inner() }
}

