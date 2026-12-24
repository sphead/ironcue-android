package com.repwise.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.repwise.app.MainViewModel
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.engine.ExerciseSearch
import com.repwise.app.engine.ExerciseTrend
import com.repwise.app.engine.ExerciseTrends
import com.repwise.app.engine.MuscleTab
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.model.Equipment
import com.repwise.app.model.Gear
import com.repwise.app.model.allowsGear
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.numberStyle
import kotlin.math.roundToInt

/** A colour per muscle group, so cards are easy to scan (same in light and dark). */
internal fun tabColor(t: MuscleTab): Color = when (t) {
    MuscleTab.CHEST -> Color(0xFF60A5FA)
    MuscleTab.SHOULDERS -> Color(0xFFA78BFA)
    MuscleTab.BACK -> Color(0xFF38BDF8)
    MuscleTab.ARMS -> Color(0xFFF472B6)
    MuscleTab.LEGS -> Color(0xFF34D399)
    MuscleTab.CORE -> Color(0xFFFBBF24)
    MuscleTab.ALL -> Color(0xFF9CA3AF)
}

/** "70 lb × 10", "12 reps" or "45 s" for a card. */
private fun lastText(t: ExerciseTrend, timed: Boolean): String = when {
    timed -> tr("{0} s", t.last.reps)
    t.last.weightKg > 0 -> "${Units.w(t.last.weightKg)} × ${t.last.reps}"
    else -> tr("{0} reps", t.last.reps)
}

/**
 * Build workout: pick several exercises at once (they're numbered in the order you pick, and the tray at the top can
 * be reordered by holding and dragging), with muscle tabs, equipment buttons and search together. Each card shows
 * your own numbers: a little trend of recent workouts and your best set last time.
 *
 * With [onPickMany] it's the multi-pick "Build workout"; without, tapping + picks one exercise right away ([onPick]).
 */
@Composable
internal fun ExercisePickerDialog(
    exercises: List<ExerciseEntity>,
    onPick: (ExerciseEntity) -> Unit,
    onCreate: (() -> Unit)?,
    onDismiss: () -> Unit,
    /** Your setup from your profile; shows the "My gym" button that hides equipment you don't have. */
    equipment: Equipment? = null,
    onPickMany: ((List<ExerciseEntity>) -> Unit)? = null,
    /** For the cards' numbers and the Details link (exercise page). */
    vm: MainViewModel? = null,
    title: String? = null,
) {
    val multi = onPickMany != null
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(MuscleTab.ALL) }
    val gears = remember { mutableStateListOf<Gear>() }
    var myGym by rememberSaveable { mutableStateOf(true) }
    val picked = remember { mutableStateListOf<Long>() }
    var details by remember { mutableStateOf<ExerciseEntity?>(null) }
    var joining by remember { mutableStateOf(false) }
    val offers = vm?.joinOffers?.collectAsStateWithLifecycle()?.value.orEmpty()
    androidx.compose.runtime.LaunchedEffect(vm) { vm?.refreshJoinOffers() }

    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val infos = remember(exercises) { exercises.associate { it.id to it.toInfo() } }
    val keys = remember(exercises) {
        exercises.associate { e -> e.id to ExerciseSearch.fold(e.name + " " + com.repwise.app.engine.I18n.english(e.name)) }
    }
    val trends = remember(vm) { vm?.exerciseTrends().orEmpty() }
    val gym = if (myGym && equipment != null && equipment != Equipment.FULL_GYM) equipment else null
    val gearSet = gears.toSet()
    val results = remember(exercises, query, tab, gearSet, gym) {
        ExerciseSearch.filterMany(exercises, infos, keys, query, tab, gearSet, gym)
    }
    // Counts per equipment button: what's left with the other filters (ignoring the equipment choice itself).
    val counts = remember(exercises, query, tab, gym) {
        ExerciseSearch.filterMany(exercises, infos, keys, query, tab, emptySet(), gym).groupingBy { infos[it.id]?.gear }.eachCount()
    }
    val gearChoices = remember(counts) { Gear.entries.filter { (counts[it] ?: 0) > 0 } }
    val filtering = query.isNotBlank() || tab != MuscleTab.ALL || gearSet.isNotEmpty()
    val often = remember(trends, results) {
        val ok = results.map { it.id }.toSet()
        ExerciseTrends.often(trends).filter { it in ok }
    }

    fun toggle(e: ExerciseEntity) {
        if (!multi) { onPick(e); return }
        if (e.id in picked) picked.remove(e.id) else picked.add(e.id)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Page {
            Column {
                TopAppBar(title = { Text(title ?: if (multi) tr("Build workout") else tr("Pick an exercise")) }, navigationIcon = { BackKey(onDismiss) },
                    actions = { if (onCreate != null) TextButton(onClick = onCreate) { Text(tr("+ Own")) } })
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(40) }, placeholder = { Text(tr("Bench, squat, row…")) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                )

                // ---- your workout so far
                if (multi && picked.isNotEmpty()) PickedTray(picked, byId)

                // ---- one row of chips: your gym, muscles, then equipment
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (equipment != null && equipment != Equipment.FULL_GYM) PillChip(tr("My gym"), myGym) { myGym = !myGym; if (myGym) gears.removeAll { !equipment.allowsGear(it) } }
                    MuscleTab.entries.forEach { t -> PillChip(t.label, tab == t) { tab = t } }
                }
                if (filtering || gearSet.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    gearChoices.forEach { g -> PillChip(g.label + (counts[g]?.let { "  $it" } ?: ""), g in gearSet) { if (g in gears) gears.remove(g) else gears.add(g) } }
                }

                if (filtering) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(buildAnnotatedString {
                            append(tr("{0} results", results.size))
                            if (query.isNotBlank()) { append(tr(" for ")); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Brand.Ink)) { append("\"${query.trim()}\"") } }
                            if (tab != MuscleTab.ALL) append(" · ${tab.label}")
                            if (gearSet.isNotEmpty()) append(" · " + gearSet.joinToString(tr(" or ")) { it.label })
                        }, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.weight(1f))
                        TextButton(onClick = { query = ""; tab = MuscleTab.ALL; gears.clear() }) { Text(tr("Clear")) }
                    }
                }

                // ---- the list
                val card: @Composable (ExerciseEntity) -> Unit = { e ->
                    ExerciseCard(
                        e, infos[e.id]?.gear?.label ?: "", infos[e.id]?.timed == true, trends[e.id],
                        number = if (multi) picked.indexOf(e.id).takeIf { it >= 0 }?.plus(1) else null,
                        onToggle = { toggle(e) },
                        onDetails = if (vm != null) ({ details = e }) else null,
                    )
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!filtering && offers.isNotEmpty()) item(key = "join") {
                        Rows({ CardRow(Icons.Filled.FitnessCenter, if (offers.size == 1) tr("1 of your own exercises is now in Ironcue") else tr("{0} of your own exercises are now in Ironcue", offers.size), tr("Join them and keep one history"), { joining = true }) })
                    }
                    if (!filtering && often.isNotEmpty()) {
                        item(key = "h-often") { Label(tr("You do these often")) }
                        item(key = "often") { Rows(*often.mapNotNull { byId[it] }.map { e -> @Composable { card(e) } }.toTypedArray()) }
                        item(key = "h-all") { Label(tr("All · A–Z")) }
                    }
                    if (results.isEmpty()) item(key = "none") { Small(tr("No exercises match. Try fewer filters.")) }
                    // Groups of ten, so a long list still opens at once.
                    val rest = if (filtering) results else results.filter { it.id !in often }
                    items(rest.chunked(10), key = { it.first().id }) { group -> Rows(*group.map { e -> @Composable { card(e) } }.toTypedArray()) }
                    if (onCreate != null) item(key = "own") { LineButton(if (query.isNotBlank()) tr("Can't find it? Make your own \"{0}\" exercise", query.trim()) else tr("Can't find it? Make your own exercise"), onClick = onCreate) }
                }

                // ---- footer
                if (multi && picked.isNotEmpty()) Box(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    RedCard(hot = true) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) { Text(if (picked.size == 1) tr("1 exercise") else tr("{0} exercises", picked.size), style = MaterialTheme.typography.titleSmall); Small(tr("about {0} min · coach sets weights", picked.size * 9)) }
                            Button(onClick = { onPickMany!!(picked.mapNotNull { byId[it] }) }) { Text(tr("Add to workout")) }
                        }
                    }
                }
            }
        }
    }
    if (joining && vm != null) JoinExercisesPage(vm) { joining = false }
    details?.let { e -> vm?.let { ExercisePage(it, e, onAdd = { toggle(e); details = null }, added = e.id in picked) { details = null } } }
}

@Composable
private fun SectionCaps(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = modifier.padding(horizontal = 2.dp, vertical = 2.dp))
}

/** Your workout so far, numbered; hold a chip and drag it sideways to change the order. */
@Composable
private fun PickedTray(picked: MutableList<Long>, byId: Map<Long, ExerciseEntity>) {
    val xs = remember { mutableStateMapOf<Long, Float>() }
    var dragging by remember { mutableStateOf<Long?>(null) }
    var dx by remember { mutableStateOf(0f) }
    Column(Modifier.fillMaxWidth().background(Brand.Card.copy(alpha = 0.6f)).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("YOUR WORKOUT · {0}", picked.size), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.weight(1f))
            if (picked.size > 1) Text(tr("Hold and drag to reorder"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            picked.forEachIndexed { i, id ->
                val e = byId[id] ?: return@forEachIndexed
                val moving = dragging == id
                Row(
                    Modifier
                        .onGloballyPositioned { xs[id] = it.positionInParent().x }
                        .offset { IntOffset(if (moving) dx.roundToInt() else 0, 0) }
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (moving) Brand.BlueSoft else Brand.Page)
                        .border(1.dp, if (moving) Brand.Blue else Brand.Line, RoundedCornerShape(12.dp))
                        .pointerInput(id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { dragging = id; dx = 0f },
                                onDragEnd = { dragging = null; dx = 0f },
                                onDragCancel = { dragging = null; dx = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dx += amount.x
                                    val from = picked.indexOf(id)
                                    val myX = (xs[id] ?: 0f) + dx
                                    // Passed the middle of a neighbour: swap with it.
                                    val next = picked.getOrNull(from + 1)
                                    val prev = picked.getOrNull(from - 1)
                                    if (next != null && myX > (xs[next] ?: Float.MAX_VALUE)) {
                                        val shift = (xs[next] ?: 0f) - (xs[id] ?: 0f)
                                        picked.removeAt(from); picked.add(from + 1, id); dx -= shift
                                    } else if (prev != null && myX < (xs[prev] ?: Float.MIN_VALUE)) {
                                        val shift = (xs[id] ?: 0f) - (xs[prev] ?: 0f)
                                        picked.removeAt(from); picked.add(from - 1, id); dx += shift
                                    }
                                },
                            )
                        }
                        .heightIn(min = 40.dp)
                        .padding(start = 4.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(Brand.Blue), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = numberStyle(17), color = Color.White)
                    }
                    Text(e.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                    Text("⋮⋮", color = Brand.Muted, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

/** One exercise: picture, name, muscle and what you did last time; + adds it (or shows its number). */
@Composable
private fun ExerciseCard(e: ExerciseEntity, gear: String, timed: Boolean, trend: ExerciseTrend?, number: Int?, onToggle: () -> Unit, onDetails: (() -> Unit)?) {
    val on = number != null
    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = if (onDetails != null) tr("Details for {0}", e.name) else tr("Add {0}", e.name)) { (onDetails ?: onToggle)() }, verticalAlignment = Alignment.CenterVertically) {
            ExerciseThumb(e.name, 48.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(e.name + if (e.isCustom) " " + tr("(yours)") else "", style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Small(e.muscle.label + " · " + (trend?.let { lastText(it, timed) } ?: gear))
            }
        }
        if (trend != null && trend.tops.size >= 2) TrendChart(trend.tops, Modifier.width(52.dp).height(30.dp).padding(end = 10.dp))
        Surface(onClick = onToggle, shape = CircleShape, color = if (on) Brand.Blue else Brand.Quiet, contentColor = if (on) Color.White else Brand.Ink,
            modifier = Modifier.size(44.dp).semantics { selected = on; contentDescription = if (on) tr("Number {0}, tap to remove", number!!) else tr("Add {0}", e.name) }) {
            Box(contentAlignment = Alignment.Center) { if (on) Text("$number", style = numberStyle(22)) else Text("+", style = MaterialTheme.typography.titleLarge) }
        }
    }
}
