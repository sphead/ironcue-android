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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
    var searching by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(MuscleTab.ALL) }
    val gears = remember { mutableStateListOf<Gear>() }
    var myGym by rememberSaveable { mutableStateOf(true) }
    val picked = remember { mutableStateListOf<Long>() }
    var details by remember { mutableStateOf<ExerciseEntity?>(null) }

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
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                // ---- header (or the search field)
                if (searching) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it.take(40) },
                            placeholder = { Text(tr("Bench, squat, row…")) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {}),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand.Blue, unfocusedBorderColor = Brand.Line),
                            modifier = Modifier.weight(1f).focusRequester(focus),
                        )
                        TextButton(onClick = { searching = false }) { Text(tr("Done")) }
                    }
                } else {
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) { Text(tr("Cancel")) }
                        Text(title ?: if (multi) tr("Build workout") else tr("Pick an exercise"),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                        Surface(onClick = { searching = true }, shape = RoundedCornerShape(12.dp), color = Brand.Card, modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Search, contentDescription = tr("Search")) }
                        }
                        if (onCreate != null) TextButton(onClick = onCreate) { Text(tr("+ Own")) }
                    }
                }

                // ---- your workout so far
                if (multi && picked.isNotEmpty()) PickedTray(picked, byId)

                // ---- muscle tabs
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    MuscleTab.entries.forEach { t ->
                        val on = tab == t
                        Column(
                            Modifier.heightIn(min = 44.dp).clickable(role = Role.Tab) { tab = t }.semantics { selected = on },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(t.label, style = MaterialTheme.typography.titleSmall, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (on) Brand.Ink else Brand.Muted, modifier = Modifier.padding(top = 12.dp, bottom = 9.dp))
                            Box(Modifier.width(28.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (on) tabColor(t).takeIf { t != MuscleTab.ALL } ?: Brand.Ink else Color.Transparent))
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))

                // ---- equipment buttons
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (equipment != null && equipment != Equipment.FULL_GYM) {
                        Pill(tr("My gym"), myGym) { myGym = !myGym; if (myGym) gears.removeAll { !equipment.allowsGear(it) } }
                    }
                    Pill(tr("Any equipment"), gearSet.isEmpty()) { gears.clear() }
                    gearChoices.forEach { g ->
                        Pill(g.label, g in gearSet, counts[g]) { if (g in gears) gears.remove(g) else gears.add(g) }
                    }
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
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!filtering && often.isNotEmpty()) {
                        item(key = "h-often") { SectionCaps(tr("You do these often")) }
                        items(often.mapNotNull { byId[it] }, key = { "o${it.id}" }) { card(it) }
                        item(key = "h-all") { SectionCaps(tr("All · A–Z"), Modifier.padding(top = 8.dp)) }
                        items(results.filter { it.id !in often }, key = { it.id }) { card(it) }
                    } else {
                        if (results.isEmpty()) item(key = "none") {
                            Text(tr("No exercises match. Try fewer filters."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.padding(vertical = 8.dp))
                        }
                        items(results, key = { it.id }) { card(it) }
                    }
                    if (onCreate != null) item(key = "own") {
                        Surface(
                            onClick = onCreate, shape = RoundedCornerShape(16.dp), color = Color.Transparent,
                            border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                if (query.isNotBlank()) tr("Can't find it? Make your own \"{0}\" exercise", query.trim()) else tr("Can't find it? Make your own exercise"),
                                style = MaterialTheme.typography.bodyMedium, color = Brand.Link, modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                // ---- footer
                if (multi) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Brand.Line))
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (picked.size == 1) tr("1 exercise") else tr("{0} exercises", picked.size), style = MaterialTheme.typography.titleSmall)
                            Text(if (picked.isEmpty()) tr("Tap + to add") else tr("about {0} min · coach sets weights", picked.size * 9),
                                style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        Button(
                            onClick = { onPickMany!!(picked.mapNotNull { byId[it] }) },
                            enabled = picked.isNotEmpty(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.heightIn(min = 52.dp),
                        ) { Text(tr("Add to workout"), style = MaterialTheme.typography.titleSmall) }
                    }
                }
            }
        }
    }
    details?.let { e -> vm?.let { ExercisePage(it, e, onAdd = { toggle(e); details = null }, added = e.id in picked) { details = null } } }
}

@Composable
private fun SectionCaps(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = modifier.padding(horizontal = 2.dp, vertical = 2.dp))
}

@Composable
private fun Pill(label: String, on: Boolean, count: Int? = null, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (on) Brand.BlueSoft else Color.Transparent,
        border = BorderStroke(1.dp, if (on) Brand.BlueBorder else Brand.Line),
        modifier = Modifier.heightIn(min = 36.dp).semantics { selected = on },
    ) {
        Text(buildAnnotatedString {
            append(label)
            if (count != null) withStyle(SpanStyle(fontWeight = FontWeight.Normal)) { append("  $count") }
        }, style = MaterialTheme.typography.labelLarge, color = if (on) Brand.BlueInk else Brand.Muted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

/** A little line of the top of your recent workouts, the last one marked. */
@Composable
private fun Sparkline(values: List<Double>, modifier: Modifier = Modifier) {
    val color = Brand.Blue
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val lo = values.min(); val hi = values.max(); val r = (hi - lo).takeIf { it > 0 } ?: 1.0
        val pts = values.mapIndexed { i, v ->
            Offset(3f + i * (size.width - 6f) / (values.size - 1), size.height - 3f - ((v - lo) / r).toFloat() * (size.height - 6f))
        }
        val path = androidx.compose.ui.graphics.Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color, 2.8.dp.toPx(), pts.last())
    }
}

@Composable
private fun ExerciseCard(
    e: ExerciseEntity, gear: String, timed: Boolean, trend: ExerciseTrend?, number: Int?,
    onToggle: () -> Unit, onDetails: (() -> Unit)?,
) {
    val t = MuscleTab.of(e.muscle)
    val selected = number != null
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Brand.BlueSoft else Brand.Card,
        border = BorderStroke(1.dp, if (selected) Brand.BlueBorder else Brand.Line),
        modifier = Modifier.fillMaxWidth().semantics {
            role = Role.Checkbox
            this.selected = selected
        },
    ) {
        Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(28.dp).clip(RoundedCornerShape(2.dp)).background(tabColor(t)))
            Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp)).background(Color.White)) { ExerciseThumb(e.name, 48.dp) }
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                Text(e.name + if (e.isCustom) " " + tr("(yours)") else "", style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Text(e.muscle.label, style = MaterialTheme.typography.labelMedium, color = tabColor(t), fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(" · $gear", style = MaterialTheme.typography.bodySmall, color = Brand.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (onDetails != null) Text(
                        tr("Details"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, textDecoration = TextDecoration.Underline, maxLines = 1, softWrap = false,
                        modifier = Modifier.padding(start = 6.dp).clickable(role = Role.Button, onClickLabel = tr("Details for {0}", e.name)) { onDetails() }.padding(vertical = 6.dp),
                    )
                }
            }
            when {
                trend != null -> Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 10.dp)) {
                    if (trend.tops.size >= 2) Sparkline(trend.tops, Modifier.width(60.dp).height(20.dp))
                    Text(lastText(trend, timed), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, maxLines = 1)
                }
                else -> Text(tr("New for you"), style = MaterialTheme.typography.labelSmall, color = Brand.BlueInk,
                    modifier = Modifier.padding(end = 10.dp).clip(RoundedCornerShape(8.dp)).background(Brand.BlueSoft).padding(horizontal = 8.dp, vertical = 3.dp))
            }
            // + / the order number
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                    .then(if (selected) Modifier.background(Brand.Blue) else Modifier.border(1.5.dp, Brand.Line, RoundedCornerShape(12.dp)))
                    .clickable(onClickLabel = if (selected) tr("Remove") else tr("Add")) { onToggle() }
                    .semantics { contentDescription = if (selected) tr("Number {0}, tap to remove", number!!) else tr("Add {0}", e.name) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Text("$number", style = numberStyle(20), color = Color.White)
                else Text("+", style = MaterialTheme.typography.titleLarge, color = Brand.Ink)
            }
        }
    }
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
