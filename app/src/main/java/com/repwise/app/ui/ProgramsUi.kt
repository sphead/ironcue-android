package com.repwise.app.ui

import androidx.compose.material.icons.filled.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.ProgramView
import com.repwise.app.engine.ProgramCatalog
import com.repwise.app.engine.ProgramPick
import com.repwise.app.engine.QuizAnswers
import com.repwise.app.engine.QuizGoal
import com.repwise.app.engine.TrainingProgram
import com.repwise.app.engine.tr
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.ui.theme.Brand

// ------------------------------------------------------------------ program card (thumbnail)

@Composable
fun ProgramThumb(program: TrainingProgram, active: Boolean, pro: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = artColors(program.art)
    Surface(shape = RoundedCornerShape(16.dp), color = c.bg, modifier = modifier.clickable(onClick = onClick)) {
        Box {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
                ProgramArtwork(program.art, Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp))
                Spacer(Modifier.height(6.dp))
                Text(program.name, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(program.line, style = MaterialTheme.typography.labelMedium, color = c.accent.takeIf { program.art != com.repwise.app.engine.ProgramArt.GLUTES && program.art != com.repwise.app.engine.ProgramArt.COMEBACK } ?: c.ink)
            }
            val badge = when {
                active -> tr("Active")
                program.free -> tr("Free")
                pro -> null
                else -> tr("Pro")
            }
            if (badge != null) {
                Text(
                    badge,
                    Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color(0xB3FFFFFF), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall, color = c.ink,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ goal card (Programs home)

/** Each goal's colour: the dot by its heading and the tint behind its programs' pictures. */
private fun goalColor(id: String): Color = when (id) {
    "strong" -> Color(0xFF3B82F6)
    "muscle" -> Color(0xFF6366F1)
    "glutes" -> Color(0xFFEC4899)
    "arms" -> Color(0xFF14B8A6)
    "lean" -> Color(0xFFF59E0B)
    "home" -> Color(0xFF22C55E)
    "start" -> Color(0xFF38BDF8)
    else -> Color(0xFFA78BFA)
}

/** One program as a card: the body with the worked muscles coloured, its name, what it's for, days and gear. */
@Composable
private fun ProgramCube(vm: MainViewModel, program: TrainingProgram, active: Boolean, pro: Boolean, isNew: Boolean, onClick: () -> Unit) {
    val female by vm.bodyFemale.collectAsStateWithLifecycle()
    val badge = when { active -> tr("Active"); isNew -> tr("NEW"); program.free -> tr("Free"); pro -> null; else -> tr("Pro") }
    RedCard(Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick), hot = active) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BodyThumb(remember(program.id) { vm.heatOfNames(program.days.flatMap { d -> d.slots.map { it.names.first() } }) }, female, Modifier.width(104.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(program.name, style = MaterialTheme.typography.titleMedium)
                Small(program.line)
                Small(com.repwise.app.engine.ProgramShelf.gearText(program))
                badge?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (active) Brand.Link else if (isNew) Brand.Gold else if (program.free) Brand.Up else Brand.Link, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold) }
            }
            RowArrow()
        }
    }
}

// ------------------------------------------------------------------ Coach screen card

/** The program you follow, or an invitation to pick one. Tapping opens the programs. */
@Composable
fun ProgramCoachCard(view: ProgramView?, onOpen: () -> Unit) {
    if (view == null) {
        Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Follow a program"), style = MaterialTheme.typography.titleSmall)
                    Text(tr("Pick a proven plan. The coach still suggests every weight for you."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                Spacer(Modifier.width(10.dp))
                val c = artColors(com.repwise.app.engine.ProgramArt.PUSH_PULL_LEGS)
                Box(Modifier.width(76.dp).clip(RoundedCornerShape(10.dp)).background(c.bg).padding(6.dp)) {
                    ProgramArtwork(com.repwise.app.engine.ProgramArt.PUSH_PULL_LEGS, Modifier.fillMaxWidth())
                }
            }
        }
        return
    }
    val pr = view.progress
    RedCard(Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onOpen), hot = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(view.program.name, style = MaterialTheme.typography.titleLarge)
                Small(
                    when {
                        view.locked && view.active.together -> tr("Your crew's owner no longer has Pro. The coach picks your days for now.")
                        view.locked -> tr("Part of Pro. The coach picks your days until you renew.")
                        pr.finished -> tr("Program complete. Pick your next one.")
                        pr.weeks != null -> tr("Week {0} of {1} · next: {2}", pr.week, pr.weeks, pr.day.title)
                        else -> tr("Next: {0}", pr.day.title)
                    } + (view.trialWorkoutsLeft?.let { " · " + tr("Free trial: {0} workouts left", it) } ?: "")
                        + (if (view.active.together && !view.locked) " · " + tr("with your crew") else ""),
                )
            }
            RowArrow()
        }
        if (pr.weeks != null && !view.locked) WeekRow(pr.week, pr.weeks, view.program.deloadWeeks, pr.finished)
    }
}

/** The program's weeks as circles: done, this one, to come. Lighter weeks are smaller. */
@Composable
private fun WeekRow(week: Int, weeks: Int, light: Set<Int>, finished: Boolean) {
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = tr("Week {0} of {1}", week, weeks) }) {
        (1..weeks).forEach { w ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    val done = w < week || finished
                    Box(Modifier.size(if (w in light) 13.dp else 20.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (done) Brand.Blue else Color.Transparent)
                        .border(2.dp, if (done) Brand.Blue else if (w == week) Brand.Link else Brand.Edge, androidx.compose.foundation.shape.CircleShape))
                }
                Text("$w", style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            }
        }
    }
    if (light.isNotEmpty()) Small(tr("Small dots are lighter weeks"))
}

/** This week as dots: ✓ done, ● next, ○ still to come. */
@Composable
private fun WeekDots(done: Int, total: Int, ink: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr("This week"), style = MaterialTheme.typography.labelSmall, color = ink)
        (0 until total.coerceIn(1, 7)).forEach { i ->
            val mod = Modifier.size(18.dp).clip(androidx.compose.foundation.shape.CircleShape)
            when {
                i < done -> Box(mod.background(ink), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
                i == done -> Box(mod.background(ink.copy(alpha = 0.35f)))
                else -> Box(mod.border(1.5.dp, ink.copy(alpha = 0.5f), androidx.compose.foundation.shape.CircleShape))
            }
        }
    }
}

// ------------------------------------------------------------------ programs screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramsScreen(
    vm: MainViewModel, onBack: (() -> Unit)?, onOpenPro: () -> Unit, onStarted: () -> Unit, onOpenAccount: (() -> Unit)? = null, startOnRoutines: Boolean = false,
    /** Opened from Train's Programs or My routines tile: that page only, no switcher. */
    single: Boolean = false,
) {
    val view by vm.programView.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<ProgramPick?>(null) }
    var openGoal by remember { mutableStateOf<com.repwise.app.engine.ProgramGoal?>(null) }
    var quiz by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    var filter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(com.repwise.app.engine.ProgramFilter.ALL) }
    val now = remember { System.currentTimeMillis() }
    var mine by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(startOnRoutines) }
    val blockStatus by vm.blockStatus.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (single && mine) tr("My routines") else tr("Programs")) },
            navigationIcon = { if (onBack != null) BackKey(onBack) },
            actions = { onOpenAccount?.let { BellButton(); AccountButton(it) } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!(single && mine)) view?.let { v ->
                        ProgramCoachCard(v) { open = ProgramPick(v.program, v.active.daysPerWeek) }
                        TextButton(onClick = { confirmStop = true }) { Text(tr("Stop program, let the coach pick each day")) }
                    }
                    if (!single) Segments(listOf(false to tr("Ironcue programs"), true to tr("My routines")), mine) { mine = it }
                }
            }
            if (mine) {
                item(span = { GridItemSpan(2) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        RoutinesSection(vm, onStarted = onStarted, onOpenPro = onOpenPro)
                        Text(tr("TRAINING BLOCK"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                        if (pro) ProgramCard(blockStatus, onStart = { vm.startBlock(it) }, onEnd = { vm.endBlock() })
                        else LockedCard(tr("Training blocks"), tr("4–8 week blocks with a lighter week and a test week, while the coach picks your days."), onOpenPro)
                    }
                }
            } else {
            item(span = { GridItemSpan(2) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("{0} plans · tap one to see the full plan", com.repwise.app.engine.ProgramShelf.total()), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.repwise.app.engine.ProgramFilter.entries.forEach { f ->
                            FilterChip(
                                selected = filter == f, onClick = { filter = f },
                                label = {
                                    Text(when (f) {
                                        com.repwise.app.engine.ProgramFilter.ALL -> tr("All {0}", com.repwise.app.engine.ProgramShelf.total())
                                        com.repwise.app.engine.ProgramFilter.FREE -> tr("Free")
                                        com.repwise.app.engine.ProgramFilter.GYM -> tr("Gym")
                                        com.repwise.app.engine.ProgramFilter.HOME -> tr("At home")
                                        com.repwise.app.engine.ProgramFilter.SHORT -> tr("2–3 days")
                                        com.repwise.app.engine.ProgramFilter.NEW -> tr("New")
                                    })
                                },
                            )
                        }
                    }
                }
            }
            val activeId = view?.program?.id
            val sections = com.repwise.app.engine.ProgramShelf.sections(filter, now)
            if (sections.isEmpty()) {
                item(span = { GridItemSpan(2) }) { Text(tr("Nothing matches."), color = Brand.Muted, modifier = Modifier.padding(vertical = 12.dp)) }
            }
            // One list, in the order of the goals; "Find my program" after the first three.
            val shown = sections.flatMap { (goal, list) -> list.map { goal to it } }.distinctBy { it.second.id }
            shown.forEachIndexed { n, (goal, p) ->
                item(span = { GridItemSpan(2) }, key = p.id) {
                    ProgramCube(vm, p, active = p.id == activeId, pro = pro, isNew = com.repwise.app.engine.ProgramShelf.isNew(p.id, now)) {
                        openGoal = goal
                        open = ProgramPick(p, if (activeId == p.id) view!!.active.daysPerWeek else p.dayOptions.first())
                    }
                }
                if (n == minOf(2, shown.lastIndex)) item(span = { GridItemSpan(2) }, key = "quiz") {
                    Rows({ CardRow(Icons.Filled.AutoAwesome, tr("Find my program"), tr("Four quick questions and I'll suggest the best fit."), { quiz = true }) })
                }
            }
            item(span = { GridItemSpan(2) }) {
                Text(
                    tr("Every program is our own. It sets the days, exercises, sets and reps; the coach suggests your weights and adapts them each session."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }
            item(span = { GridItemSpan(2) }) { SafetyNote(Modifier.padding(top = 6.dp)) }
            }
        }
    }

    open?.let { pick ->
        val ps by vm.partnerState.collectAsStateWithLifecycle()
        val crew = ps.crew?.takeIf { it.members.size >= 2 }
        ProgramPage(
            vm = vm,
            pick = pick,
            alternatives = openGoal?.programIds?.mapNotNull { ProgramCatalog.byId(it) }?.takeIf { it.size > 1 }.orEmpty(),
            onPickAlternative = { alt -> open = ProgramPick(alt, if (view?.program?.id == alt.id) view!!.active.daysPerWeek else alt.dayOptions.first()) },
            current = view,
            pro = pro,
            canFollow = vm.canFollow(pick.program),
            crewLabel = crew?.takeIf { vm.canFollow(pick.program) || it.ownerPro }?.othersLabel(ps.myId),
            onTogether = { days -> vm.startCrewProgram(pick.program, days); open = null; onStarted() },
            onStart = { days, trial ->
                val err = vm.startProgram(pick.program, days, trial = trial)
                if (err != null) onOpenPro() else { open = null; onStarted() }
            },
            onOpenPro = { open = null; onOpenPro() },
            onDismiss = { open = null; openGoal = null },
        )
    }
    if (quiz) {
        QuizPage(
            defaultExperience = vm.experience(),
            defaultDays = vm.daysPerWeek(),
            defaultEquipment = vm.equipment(),
            onPick = { quiz = false; openGoal = null; open = it },
            onDismiss = { quiz = false },
        )
    }
    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text(tr("Stop this program?")) },
            text = { Text(tr("Your workouts and weights stay. The coach goes back to picking each day for you.")) },
            confirmButton = { TextButton(onClick = { vm.stopProgram(); confirmStop = false }) { Text(tr("Stop program")) } },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text(tr("Cancel")) } },
        )
    }
}

/** Programs and weights are suggestions: lift to your own capacity. */
@Composable
fun SafetyNote(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(Brand.BlueSoft, RoundedCornerShape(12.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = Brand.BlueInk)
        Text(tr("Programs and weights are suggestions. Lift what feels right for your body today, and stop if anything hurts."), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
    }
}

// ------------------------------------------------------------------ quick-start quiz

