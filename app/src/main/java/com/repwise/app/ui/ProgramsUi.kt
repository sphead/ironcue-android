package com.repwise.app.ui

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
private fun ProgramCube(program: TrainingProgram, tint: Color, active: Boolean, pro: Boolean, isNew: Boolean, onClick: () -> Unit) {
    val levels = com.repwise.app.engine.BodyMap.levels(program.id)
    val badge = when {
        active -> tr("Active")
        program.free -> tr("Free")
        pro -> null
        else -> tr("Pro")
    }
    Surface(
        onClick = onClick, shape = RoundedCornerShape(18.dp), color = Brand.Card,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) Brand.Blue else Brand.Line), modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tint.copy(alpha = 0.22f), Color.Transparent)))
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(Modifier.fillMaxWidth()) {
                BodyPicture(
                    program.id, back = com.repwise.app.engine.BodyMap.backFirst(levels),
                    modifier = Modifier.fillMaxWidth().height(118.dp).padding(top = 4.dp),
                )
                badge?.let { Box(Modifier.align(Alignment.TopEnd)) { Tag(it) } }
            }
            if (isNew) Text(tr("NEW"), style = MaterialTheme.typography.labelSmall, color = Color(0xFFF5B83D), fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
            Text(program.name, style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(program.line, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 2, minLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(
                com.repwise.app.engine.ProgramShelf.daysText(program) + " · " + com.repwise.app.engine.ProgramShelf.gearText(program),
                style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 1,
            )
        }
    }
}

// ------------------------------------------------------------------ Coach screen card

/** The program you follow, or an invitation to pick one. Tapping opens the programs. */
@Composable
fun ProgramCoachCard(view: ProgramView?, onOpen: () -> Unit) {
    if (view == null) {
        Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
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
    val c = artColors(view.program.art)
    val pr = view.progress
    Surface(shape = RoundedCornerShape(16.dp), color = c.bg, modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("YOUR PROGRAM"), style = MaterialTheme.typography.labelSmall, color = c.ink)
                Text(view.program.name, style = MaterialTheme.typography.titleMedium, color = c.ink)
                Text(
                    when {
                        view.locked && view.active.together -> tr("Your crew's owner no longer has Pro. The coach picks your days for now.")
                        view.locked -> tr("Part of Pro. The coach picks your days until you renew.")
                        pr.finished -> tr("Program complete. Pick your next one.")
                        pr.weeks != null -> tr("Week {0} of {1} · next: {2}", pr.week, pr.weeks, pr.day.title)
                        else -> tr("Next: {0}", pr.day.title)
                    } + (view.trialWorkoutsLeft?.let { " · " + tr("Free trial: {0} workouts left", it) } ?: "")
                        + (if (view.active.together && !view.locked) " · " + tr("with your crew") else ""),
                    style = MaterialTheme.typography.bodySmall, color = c.ink,
                )
                if (!view.locked && !pr.finished) WeekDots(pr.dayInWeek - 1, pr.daysPerWeek, c.ink)
                if (pr.weeks != null) {
                    LinearProgressIndicator(
                        progress = { pr.fraction.toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = c.ink, trackColor = Color(0x55FFFFFF),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            ProgramArtwork(view.program.art, Modifier.width(84.dp))
        }
    }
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

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = { Text(if (single && mine) tr("My routines") else tr("Programs")) },
            navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            actions = { onOpenAccount?.let { BellButton(); AccountButton(it) } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!(single && mine)) view?.let { v ->
                        ProgramCoachCard(v) { open = ProgramPick(v.program, v.active.daysPerWeek) }
                        TextButton(onClick = { confirmStop = true }) { Text(tr("Stop program, let the coach pick each day")) }
                    }
                    if (!single) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !mine, onClick = { mine = false }, label = { Text(tr("Ironcue programs")) })
                        FilterChip(selected = mine, onClick = { mine = true }, label = { Text(tr("My routines")) })
                    }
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
            sections.forEach { (g, list) ->
                item(span = { GridItemSpan(2) }, key = "goal-" + g.id) {
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(goalColor(g.id)))
                        Text(g.title, style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Text(list.size.toString(), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
                    }
                }
                items(list, key = { g.id + "/" + it.id }) { p ->
                    ProgramCube(p, goalColor(g.id), active = p.id == activeId, pro = pro, isNew = com.repwise.app.engine.ProgramShelf.isNew(p.id, now)) {
                        openGoal = g
                        open = ProgramPick(p, if (activeId == p.id) view!!.active.daysPerWeek else p.dayOptions.first())
                    }
                }
            }
            item(span = { GridItemSpan(2) }) {
                Surface(shape = RoundedCornerShape(16.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder), modifier = Modifier.fillMaxWidth().clickable { quiz = true }) {
                    Column(Modifier.padding(14.dp)) {
                        Text(tr("Find my program"), style = MaterialTheme.typography.titleSmall, color = Brand.BlueInk)
                        Text(tr("Four quick questions and I'll suggest the best fit."), style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
                    }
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
        ProgramDetailSheet(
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
        QuizDialog(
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProgramDetailSheet(
    pick: ProgramPick,
    alternatives: List<TrainingProgram>,
    onPickAlternative: (TrainingProgram) -> Unit,
    current: ProgramView?,
    pro: Boolean,
    canFollow: Boolean,
    crewLabel: String?,
    onTogether: (Int) -> Unit,
    onStart: (days: Int, trial: Boolean) -> Unit,
    onOpenPro: () -> Unit,
    onDismiss: () -> Unit,
) {
    val p = pick.program
    val c = artColors(p.art)
    val isCurrent = current?.program?.id == p.id
    var days by remember(p.id) { mutableIntStateOf(if (isCurrent) current!!.active.daysPerWeek else pick.daysPerWeek) }
    var confirmSwitch by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val levels = com.repwise.app.engine.BodyMap.levels(p.id)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brand.Card).padding(horizontal = 6.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    BodyPicture(p.id, back = false, modifier = Modifier.fillMaxWidth().height(210.dp))
                    Text(tr("FRONT"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    BodyPicture(p.id, back = true, modifier = Modifier.fillMaxWidth().height(210.dp))
                    Text(tr("BACK"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                }
            }
            if (alternatives.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    alternatives.forEach { a -> PillChip(a.name, a.id == p.id) { onPickAlternative(a) } }
                }
            }
            Text(tr("YOUR PLAN"), style = MaterialTheme.typography.labelSmall, color = Brand.Blue)
            Text(p.name, style = MaterialTheme.typography.headlineSmall)
            Text(p.line, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RadarChart(
                    listOf(RadarSeries(com.repwise.app.engine.Radar.program(p.id), Brand.Blue)), size = 150.dp,
                    description = tr("Which muscles {0} works", p.name),
                )
                Text(tr("Where this program puts the work. Bigger = more sets."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.weight(1f))
            }
            com.repwise.app.engine.BodyMap.mainText(levels)?.let { Text(tr("Works {0}", it.lowercase()), style = MaterialTheme.typography.titleSmall, color = Brand.Blue) }
            p.weeks?.takeIf { !isCurrent }?.let { w ->
                val finish = java.time.LocalDate.now().plusWeeks(w.toLong())
                val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale(com.repwise.app.engine.I18n.lang))
                Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row {
                            Text(tr("Start today"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            Text(tr("Finish line: {0}", fmt.format(finish)), style = MaterialTheme.typography.labelLarge)
                        }
                        LinearProgressIndicator(progress = { 0.03f }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = Brand.Blue, trackColor = Brand.Line)
                        Text(tr("Miss a day and the plan moves with you."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                }
            }
            Text(p.blurb, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(p.goal, p.schedule, p.level.label, if (p.needs == Equipment.FULL_GYM) tr("Full gym") else tr("Gym or dumbbells"))
                    .forEach { Tag(it) }
                Tag(if (p.free) tr("Free") else tr("Pro"))
            }
            if (p.dayOptions.size > 1) {
                Text(tr("DAYS PER WEEK"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    p.dayOptions.forEach { d -> FilterChip(selected = days == d, onClick = { days = d }, label = { Text(tr("{0} days", d)) }) }
                }
            }
            Text(tr("WHAT YOU'LL DO"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            // Free users see the first day in full and the rest by name (Pro is what runs the plan for you).
            val full = if (canFollow) Int.MAX_VALUE else ProgramCatalog.previewFullDays(p, pro)
            p.rotation(days).distinct().forEachIndexed { n, idx ->
                val day = p.days[idx]
                Surface(shape = RoundedCornerShape(14.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(day.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                            if (n >= full) {
                                Text(tr("{0} exercises", day.slots.size), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                Icon(Icons.Filled.Lock, contentDescription = tr("Pro"), tint = Brand.Muted, modifier = Modifier.padding(start = 6.dp).height(16.dp))
                            }
                        }
                        if (n < full) day.slots.forEach { s ->
                            Row {
                                Text(tr(s.names.first()), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text(if (s.repMin == s.repMax) "${s.sets} × ${s.repMin}" else "${s.sets} × ${s.repMin}–${s.repMax}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                            }
                        }
                    }
                }
            }
            if (p.phases.size > 1 || p.deloadWeeks.isNotEmpty()) {
                val parts = p.phases.map { tr("from week {0}: {1}", it.fromWeek, it.name) } +
                    (if (p.deloadWeeks.isNotEmpty()) listOf(tr("lighter weeks: {0}", p.deloadWeeks.sorted().joinToString(", "))) else emptyList())
                Text(parts.joinToString(" · ").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            Text(tr("Your weights carry over from your history. If you can't do an exercise, the coach swaps in the same movement."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            if (!p.free && !pro) WhatProAdds()
            SafetyNote()
            when {
                !canFollow -> {
                    Button(onClick = onOpenPro, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(tr("Unlock with Pro"))
                    }
                    Text(tr("New Pro subscribers can try it free for 1 week. Cancel anytime in Google Play before the week ends and you won't be charged."),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                isCurrent -> {
                    if (days != current!!.active.daysPerWeek) {
                        Button(onClick = { onStart(days, false) }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(tr("Restart with {0} days", days)) }
                    } else {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(tr("You're on this program")) }
                    }
                }
                current != null -> Button(onClick = { confirmSwitch = true }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(tr("Switch to this program")) }
                else -> Button(onClick = { onStart(days, false) }, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text(tr("Start my plan"), style = MaterialTheme.typography.titleMedium) }
            }
            if (crewLabel != null && !(isCurrent && current?.active?.together == true)) {
                OutlinedButton(onClick = { onTogether(days) }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text(tr("Follow together with {0}", crewLabel))
                }
                Text(tr("Same exercises for everyone, each at your own level with your own weights. Stronger lifters get a short bonus block."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (confirmSwitch) {
        AlertDialog(
            onDismissRequest = { confirmSwitch = false },
            title = { Text(tr("Switch to {0}?", p.name)) },
            text = { Text(tr("You'll start {0} from week 1. Your workouts, records and weights all carry over.", p.name)) },
            confirmButton = { TextButton(onClick = { confirmSwitch = false; onStart(days, false) }) { Text(tr("Switch")) } },
            dismissButton = { TextButton(onClick = { confirmSwitch = false }) { Text(tr("Cancel")) } },
        )
    }
}

/** Why Pro: what the coach does that a copied list can't. */
@Composable
private fun WhatProAdds() {
    Surface(shape = RoundedCornerShape(14.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("WHAT PRO ADDS"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            listOf(
                tr("The coach suggests every weight from your history"),
                tr("It changes week by week, with lighter weeks to recover"),
                tr("It keeps your place, even after a missed week"),
            ).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Brand.Up, modifier = Modifier.height(18.dp))
                    Text(line, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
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

@Composable
private fun Tag(text: String) {
    Text(text, Modifier.background(Brand.BlueSoft, RoundedCornerShape(8.dp)).padding(horizontal = 9.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium, color = Brand.BlueInk)
}

// ------------------------------------------------------------------ quick-start quiz

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizDialog(
    defaultExperience: Experience,
    defaultDays: Int,
    defaultEquipment: Equipment,
    onPick: (ProgramPick) -> Unit,
    onDismiss: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var goal by remember { mutableStateOf<QuizGoal?>(null) }
    var days by remember { mutableIntStateOf(defaultDays.coerceIn(2, 6)) }
    var equipment by remember { mutableStateOf(if (defaultEquipment == Equipment.FULL_GYM) Equipment.FULL_GYM else Equipment.DUMBBELLS) }
    var experience by remember { mutableStateOf(defaultExperience) }
    val result = if (step == 4) ProgramCatalog.recommend(QuizAnswers(goal ?: QuizGoal.GENERAL, days, equipment, experience)) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(when (step) {
                0 -> tr("What's your main goal?")
                1 -> tr("How many days a week can you train?")
                2 -> tr("Where do you train?")
                3 -> tr("How long have you been lifting?")
                else -> tr("Your best fit")
            })
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (step < 4) Text(tr("Question {0} of 4", step + 1), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                when (step) {
                    0 -> QuizGoal.entries.forEach { g -> Choice(g.label, goal == g) { goal = g; step = 1 } }
                    1 -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (2..6).forEach { d -> FilterChip(selected = days == d, onClick = { days = d; step = 2 }, label = { Text("$d") }) }
                    }
                    2 -> listOf(Equipment.FULL_GYM to tr("A full gym"), Equipment.DUMBBELLS to tr("At home, with dumbbells")).forEach { (e, label) ->
                        Choice(label, equipment == e) { equipment = e; step = 3 }
                    }
                    3 -> Experience.entries.forEach { x -> Choice("${x.label} · ${x.blurb}", experience == x) { experience = x; step = 4 } }
                    else -> result?.let { r ->
                        ProgramThumb(r.best.program, active = false, pro = true, modifier = Modifier.fillMaxWidth()) { onPick(r.best) }
                        Text(tr("Also a good fit:"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            r.alternatives.forEach { a -> ProgramThumb(a.program, active = false, pro = true, modifier = Modifier.weight(1f)) { onPick(a) } }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step == 4 && result != null) TextButton(onClick = { onPick(result.best) }) { Text(tr("See {0}", result.best.program.name)) }
        },
        dismissButton = {
            TextButton(onClick = { if (step == 0) onDismiss() else step -= 1 }) { Text(if (step == 0) tr("Cancel") else tr("Back")) }
        },
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Brand.BlueSoft else Brand.Card,
        border = BorderStroke(1.dp, if (selected) Brand.Blue else Brand.Line),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
