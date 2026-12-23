package com.repwise.app.ui

import com.repwise.app.engine.CrewWeekRecap
import com.repwise.app.engine.CrewRecap
import com.repwise.app.auth.IroncueApi
import com.repwise.app.MainViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.repwise.app.engine.Achievements
import com.repwise.app.engine.EarnedBadge
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

/** A big plate that spins in, and again when you tap it. */
@Composable
fun SpinPlate(tier: Int, text: String, size: Dp, ring: Float? = null) {
    val still = motionOff()
    val turn = remember { Animatable(if (still) 0f else -720f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val ease = CubicBezierEasing(0.1f, 0.7f, 0.2f, 1f)
    LaunchedEffect(Unit) { turn.animateTo(0f, tween(1400, easing = ease)) }
    val plate = @Composable {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.graphicsLayer { rotationZ = turn.value }) { HexMedal("", tier, true, size) }
            Text(text, style = com.repwise.app.ui.theme.numberStyle((size.value * (if (text.length <= 2) 0.27f else if (text.length == 3) 0.2f else 0.15f)).toInt()), color = Color.White)
        }
    }
    Box(Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = tr("Spin")) {
        if (!still) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); scope.launch { turn.snapTo(-720f); turn.animateTo(0f, tween(1400, easing = ease)) } }
    }, contentAlignment = Alignment.Center) { if (ring != null) Ring(ring, size * 1.14f, width = 12.dp) { plate() } else plate() }
}

/** A full page for something you earned: the plate, what it is, and what to do with it. */
@Composable
fun Moment(plate: @Composable () -> Unit, label: String, labelColor: Color = Brand.Link, title: String, sub: String?, onDismiss: () -> Unit, extra: (@Composable () -> Unit)? = null, buttons: @Composable ColumnScope.() -> Unit) =
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Page {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 24.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                    plate()
                    Spacer(Modifier.height(8.dp))
                    Label(label, labelColor)
                    Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
                    if (sub != null) Small(sub, center = true)
                    extra?.invoke()
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
            }
        }
    }

/** One badge: its plate, how it was earned, and where it sits in its row (earned and still to come). */
@Composable
fun BadgeDialog(b: EarnedBadge, onShare: () -> Unit, earned: Set<String> = emptySet(), onDismiss: () -> Unit) {
    val family = remember(b.def.kind) { Achievements.all.filter { it.kind == b.def.kind } }
    val at = family.indexOf(b.def)
    val next = family.getOrNull(at + 1)?.takeIf { it.id !in earned }
    Moment(
        plate = { SpinPlate(b.def.tier, b.def.medal(), 230.dp) }, label = tr("Badge"), title = b.def.title(),
        sub = b.def.description() + "\n" + tr("Earned {0}", java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(b.earnedAt))), onDismiss = onDismiss,
        extra = {
            if (family.size > 1) {
                val from = (at - 2).coerceIn(0, maxOf(0, family.size - 5))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    family.drop(from).take(5).forEach { d -> Box(Modifier.semantics { contentDescription = d.title() }) { HexMedal(d.medal(), d.tier, d.id in earned || family.indexOf(d) <= at, 54.dp) } }
                }
                if (next != null) Small(tr("Next: {0}", next.title()))
            }
        },
        ) {
        val context = LocalContext.current
        TrophyBar.load(context)
        val on = TrophyBar.chosen(b.def.id)
        BigButton(tr("Share"), onClick = onShare)
        BigButton(if (on) tr("On your trophy bar") else tr("Put it on my trophy bar"), enabled = !on, quiet = true) { TrophyBar.put(context, b.def.id) }
        LineButton(tr("Close"), onClick = onDismiss)
    }
}

/** A new level: the plate with your number and the ring to the next one. */
@Composable
fun LevelUpDialog(level: Int, part: Float, sub: String, onShare: (() -> Unit)?, onDismiss: () -> Unit) =
    Moment(plate = { SpinPlate(3, "$level", 210.dp, ring = part.coerceIn(0.03f, 1f)) }, label = tr("Level up"), title = tr("Level {0}", level), sub = sub, onDismiss = onDismiss) {
        if (onShare != null) BigButton(tr("Share"), onClick = onShare)
        BigButton(tr("Continue"), quiet = onShare != null, onClick = onDismiss)
    }

/** Shows the crew's finished week once, when it's time (see [com.repwise.app.engine.CrewRecap]) and no workout is open. */
@Composable
fun CrewRecapMoment(vm: MainViewModel) {
    val context = LocalContext.current
    val ps by vm.partnerState.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val crew = ps.crew ?: return
    val prefs = remember { context.getSharedPreferences("crew_recap", android.content.Context.MODE_PRIVATE) }
    var seen by remember { mutableStateOf(prefs.getString("week", null)) }
    val monday = CrewRecap.week(System.currentTimeMillis()) ?: return
    if (active != null || seen == monday.toString()) return
    val recap = remember(ps.feed, crew, monday) {
        CrewRecap.make(ps.feed.map { CrewRecap.Session(it.userId, it.startedAt, it.records.firstOrNull()) }, crewOrder(crew, ps.myId).map { CrewRecap.Member(it.id, it.target) }, crew.weeklyGoal, monday, crew.createdAt)
    } ?: return
    CrewRecapDialog(vm, crew, ps.myId, recap) { prefs.edit().putString("week", monday.toString()).apply(); seen = monday.toString() }
}

/** "Full bar!": the crew's bar, how everyone did, weeks in a row, and a cheer for everyone. */
@Composable
internal fun CrewRecapDialog(vm: MainViewModel, crew: IroncueApi.Crew, myId: String?, r: CrewWeekRecap, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sent by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.noteCrewWeeks(r.streakWeeks) }
    val together = tr("{0} workouts together", r.total)
    FullPage(tr("Your crew's week"), onDismiss, actions = {
        IconButton(onClick = {
            val text = tr("Our crew did {0} workouts together this week.", r.total) + " " + tr("Tracked with Ironcue · ironcue.app")
            runCatching { context.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text), null)) }
        }) { Icon(Icons.Filled.Share, tr("Share")) }
    }, bottom = {
        BigButton(if (sent) tr("Cheer sent") else tr("Send a cheer to everyone"), enabled = !sent) {
            sent = true
            scope.launch { if (vm.withAccount { IroncueApi.cheerCrew(it) } !is IroncueApi.Result.Ok) sent = false }
        }
        BigButton(tr("Same goal next week"), quiet = true, onClick = onDismiss)
    }) {
        CrewPlateView(r.rows.map { if (it.hit) 1f else minOf(.8f, it.done * .25f) }, Modifier.height(230.dp).align(Alignment.CenterHorizontally))
        BigTitle(if (r.full) tr("The plate is whole!") else if (r.reached) tr("Goal reached!") else tr("Your week together"),
            if (r.full) tr("Everyone hit their goal.") + " " + together + "." else tr("{0} of {1} workouts together", r.total, r.goal))
        Rows(*r.rows.mapIndexed { i, row -> @Composable {
            val m = crew.members.firstOrNull { it.id == row.id }
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CrewAvatar(m?.name ?: "?", crewColor(i), 44)
                Column(Modifier.weight(1f)) {
                    Text(if (row.id == myId) tr("You") else firstName(m?.name ?: ""), style = MaterialTheme.typography.titleSmall)
                    Small(when {
                        row.record != null -> tr("{0} record", tr(row.record))
                        m?.back == true && row.id != myId -> tr("Back after a break")
                        row.done == 1 -> tr("1 workout")
                        else -> tr("{0} workouts", row.done)
                    })
                }
                if (row.hit) MiniPlate("${row.done}", gold = row.record != null) else Small("${row.done}")
            }
        } }.toTypedArray())
        if (r.streakWeeks > 0) NoteCard(Icons.Filled.Flag, if (r.streakWeeks == 1) tr("1 week on goal") else tr("{0} weeks in a row on goal", r.streakWeeks),
            if (r.streakWeeks < 4) tr("4 in a row earns the crew badge.") else null)
    }
}
