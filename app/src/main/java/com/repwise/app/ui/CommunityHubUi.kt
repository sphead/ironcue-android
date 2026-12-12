package com.repwise.app.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
 * Community on one page: what your friends are doing this week. Cards show only when they have something
 * in them; a brand-new user gets three simple first steps instead. Everything else is one tap away.
 */
@Composable
fun CommunityHub(
    vm: MainViewModel,
    onUser: (String) -> Unit,
    onSearch: () -> Unit,
    onInvite: () -> Unit,
    onCrew: () -> Unit,
    onPosts: () -> Unit,
    onBoards: () -> Unit,
    onChallenges: () -> Unit,
    onGoToWorkout: () -> Unit,
) {
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val duels by vm.duels.collectAsStateWithLifecycle()
    val activity by vm.activity.collectAsStateWithLifecycle()
    val me by vm.socialProfile.collectAsStateWithLifecycle()
    var following by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(me?.username) {
        vm.refreshFriends(); vm.loadDuels(); vm.loadActivity()
        val u = me?.username ?: return@LaunchedEffect
        val r = vm.withAccount { IroncueApi.userPage(it, u) }
        if (r is IroncueApi.Result.Ok) following = r.value.following
    }
    val crew = ps.crew?.takeIf { it.members.size > 1 }
    val now = fs.trainingNow
    val liveDuels = duels?.list.orEmpty()
    val highlights = activity.filter { it.kind == "record" && it.postId != null }.take(3)
    val newUser = following == 0 && crew == null && now.isEmpty() && liveDuels.isEmpty() && fs.friends.isEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "sub") {
            Text(if (newUser) tr("Train with friends. Everything here is optional.") else tr("What your friends are doing this week"),
                style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
        }
        item(key = "requests") { FriendRequestBanner(vm) }
        if (newUser) {
            item(key = "quiet") {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF1E3A8A))))) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("It's quiet here"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text(tr("Add a friend and this page fills up: who's training now, your crew's goal, duels and records."), color = Color(0xFFDCE6FF))
                    }
                }
            }
            item(key = "s1") { FirstStep(1, tr("Find a friend"), tr("Search by name or username"), tr("Find"), primary = true, onSearch) }
            item(key = "s2") { FirstStep(2, tr("Invite someone"), tr("You both get Pro days"), tr("Invite"), primary = false, onInvite) }
            item(key = "s3") { FirstStep(3, tr("Start a crew"), tr("A few friends, one weekly goal"), tr("Start"), primary = false, onCrew) }
            item(key = "private") {
                Text(tr("Your profile is private until you choose to share. You can change this in You → Privacy and safety."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp))
            }
        } else {
            if (now.isNotEmpty()) item(key = "now") {
                HubCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HubLabel(tr("Training now"), dot = Live)
                            Text(tr("Start a workout and they'll see you joined"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            now.take(3).forEach { f ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                                    Box {
                                        PersonAvatar(f.name, 44)
                                        Box(Modifier.align(Alignment.BottomEnd).size(12.dp).clip(CircleShape).background(Live))
                                    }
                                    Text(f.name.substringBefore(' '), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    if (vm.activeWorkout.collectAsStateWithLifecycle().value == null) {
                        TextButton(onClick = onGoToWorkout) { Text(tr("Start yours")) }
                    }
                }
            }
            crew?.let { c ->
                item(key = "crew") {
                    val p = remember(ps.feed, c) {
                        CrewGoals.compute(ps.feed.map { PairSession(it.userId, it.startedAt) }, c.members.map { it.id }, c.weeklyGoal, System.currentTimeMillis(), since = c.createdAt)
                    }
                    HubCard(onClick = onCrew) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { HubLabel(tr("Your crew")) }
                            Text(tr("Open"), color = Brand.Blue, style = MaterialTheme.typography.labelLarge)
                        }
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${p.total}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                            Text(tr("of {0} workouts this week", p.weeklyGoal), color = Brand.Muted, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        LinearProgressIndicator(progress = { (p.total.toFloat() / p.weeklyGoal).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)))
                        val left = p.weeklyGoal - p.total
                        Text(if (left <= 0) tr("Goal reached this week. Nice work, crew.") else if (left == 1) tr("1 more and the crew hits the goal") else tr("{0} more and the crew hits the goal", left),
                            style = MaterialTheme.typography.bodySmall, color = if (left <= 0) Brand.Up else Brand.Muted)
                    }
                }
            }
            if (liveDuels.isNotEmpty()) item(key = "duel") { DuelsCard(vm, onUser = onUser) }
            if (highlights.isNotEmpty()) item(key = "highlights") {
                HubCard {
                    HubLabel(tr("Highlights"), dot = Gold)
                    highlights.forEach { h -> HighlightRow(vm, h, onUser) }
                }
            }
            if (now.isEmpty() && crew == null && liveDuels.isEmpty() && highlights.isEmpty()) item(key = "calm") {
                HubCard {
                    Text(tr("Nothing new this week yet"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(tr("Records, duels and friends who are training show up here."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onCrew) { Text(tr("Start a crew")) }
                        TextButton(onClick = onSearch) { Text(tr("Find friends")) }
                    }
                }
            }
        }
        item(key = "more") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoreButton(tr("All posts"), tr("Everyone you follow"), Modifier.weight(1f), onPosts)
                MoreButton(tr("Boards"), tr("Who trains most"), Modifier.weight(1f), onBoards)
                MoreButton(tr("Challenges"), tr("Monthly goals"), Modifier.weight(1f), onChallenges)
            }
        }
    }
}

@Composable
private fun HubCard(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val inner = @Composable { Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } }
    if (onClick != null) Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) { inner() }
    else Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) { inner() }
}

@Composable
private fun HubLabel(text: String, dot: Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (dot != null) Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun HighlightRow(vm: MainViewModel, h: IroncueApi.ActivityItem, onUser: (String) -> Unit) {
    var sent by remember(h.postId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val name = h.displayName ?: h.username.orEmpty()
        Surface(onClick = { h.username?.let(onUser) }, shape = CircleShape, color = Color.Transparent) { PersonAvatar(name, 36) }
        Column(Modifier.weight(1f)) {
            Text(tr("{0} · new record", name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            h.title?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        FilledTonalButton(
            enabled = !sent,
            onClick = { sent = true; scope.launch { vm.withAccount { IroncueApi.react(it, h.postId!!, "fire", true) } } },
            colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(containerColor = GoldBg, contentColor = Gold),
        ) { Text(if (sent) tr("Sent") else tr("Kudos"), fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
private fun FirstStep(n: Int, title: String, sub: String, button: String, primary: Boolean, onClick: () -> Unit) {
    HubCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
                Text("$n", color = Brand.BlueInk, fontWeight = FontWeight.ExtraBold)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            if (primary) Button(onClick = onClick, shape = RoundedCornerShape(12.dp)) { Text(button) }
            else FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(12.dp)) { Text(button) }
        }
    }
}

@Composable
private fun MoreButton(title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = modifier.heightIn(min = 64.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 2)
        }
    }
}
