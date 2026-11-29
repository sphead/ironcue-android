package com.repwise.app.ui

import com.repwise.app.engine.tr

import com.repwise.app.engine.Units
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.HistoryItem
import com.repwise.app.MainViewModel

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(vm: MainViewModel, onOpenWorkout: (Long) -> Unit = {}, header: Boolean = true) {
    val history by vm.history.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<HistoryItem?>(null) }
    var calendar by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        if (header) TopAppBar(title = { Text(tr("Your history")) }, windowInsets = WindowInsets(0, 0, 0, 0))
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(tr("Finished workouts will show up here."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(tr("List"), tr("Calendar")).forEachIndexed { i, label ->
                    val on = calendar == (i == 1)
                    Surface(
                        onClick = { calendar = i == 1 },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        color = if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        border = if (on) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp).semantics { selected = on },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelLarge,
                                color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            if (calendar) {
                HistoryCalendar(history, onOpenWorkout)
            } else {
                val zone = java.time.ZoneId.systemDefault()
                val byMonth = history.groupBy { java.time.YearMonth.from(java.time.Instant.ofEpochMilli(it.workout.startedAt).atZone(zone)) }
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
                    byMonth.forEach { (month, items) ->
                        stickyHeader(key = "h$month") {
                            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    tr("{0} · {1} workouts", monthTitle(month), items.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                                )
                            }
                        }
                        items(items, key = { it.workout.id }) { item ->
                            HistoryRow(item, onOpen = { onOpenWorkout(item.workout.id) }, onDelete = { toDelete = item })
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(tr("Delete workout?")) },
            text = { Text(tr("This also removes it from your stats and the coach's history.")) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteWorkout(item.workout.id)
                    toDelete = null
                }) { Text(tr("Delete")) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(tr("Cancel")) } },
        )
    }
}

private fun monthTitle(m: java.time.YearMonth): String {
    val name = m.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
        .replaceFirstChar { it.titlecase(java.util.Locale.getDefault()) }
    return if (m.year == java.time.Year.now().value) name else "$name ${m.year}"
}

/** One short row: date, title, time · sets · first two exercises (+ how many more). Swipe left to delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryRow(item: HistoryItem, onOpen: () -> Unit, onDelete: () -> Unit) {
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            if (v == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) onDelete()
            false   // the row stays until the delete is confirmed
        },
    )
    androidx.compose.material3.SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(Icons.Filled.Delete, tr("Delete workout"), tint = MaterialTheme.colorScheme.onErrorContainer) }
        },
    ) {
        val zone = java.time.ZoneId.systemDefault()
        val date = java.time.Instant.ofEpochMilli(item.workout.startedAt).atZone(zone).toLocalDate()
        val top = item.exercises.take(2).joinToString(", ")
        val more = item.exercises.size - 2
        Surface(
            onClick = onOpen,
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                customActions = listOf(androidx.compose.ui.semantics.CustomAccessibilityAction(tr("Delete workout")) { onDelete(); true })
            },
        ) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium)
                    }
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(item.workout.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(
                            tr("{0} min · {1} sets", item.durationMin, item.setCount) +
                                (if (top.isNotEmpty()) " · $top" else "") + (if (more > 0) " +$more" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Month grid with training days marked. Tap a day to open its workout. */
@Composable
private fun HistoryCalendar(history: List<HistoryItem>, onOpenWorkout: (Long) -> Unit) {
    val zone = java.time.ZoneId.systemDefault()
    val byDay = history.groupBy { java.time.Instant.ofEpochMilli(it.workout.startedAt).atZone(zone).toLocalDate() }
    var month by remember { mutableStateOf(java.time.YearMonth.now()) }
    var picked by remember { mutableStateOf<java.time.LocalDate?>(null) }
    val firstMonth = byDay.keys.minOrNull()?.let { java.time.YearMonth.from(it) } ?: month
    val monthItems = history.filter { java.time.YearMonth.from(java.time.Instant.ofEpochMilli(it.workout.startedAt).atZone(zone)) == month }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = month.minusMonths(1); picked = null }, enabled = month > firstMonth) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Previous month"))
            }
            Text(monthTitle(month), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { month = month.plusMonths(1); picked = null }, enabled = month < java.time.YearMonth.now()) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Next month"))
            }
        }
        Text(tr("{0} workouts", monthItems.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Weekday header, Monday first
        Row(Modifier.fillMaxWidth()) {
            java.time.DayOfWeek.entries.forEach { d ->
                Text(d.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()), Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val first = month.atDay(1)
        val lead = first.dayOfWeek.value - 1
        val cells = lead + month.lengthOfMonth()
        val today = java.time.LocalDate.now()
        for (week in 0 until (cells + 6) / 7) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val idx = week * 7 + col - lead
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (idx in 0 until month.lengthOfMonth()) {
                            val date = month.atDay(idx + 1)
                            val trained = byDay[date] != null
                            val selected = picked == date
                            Surface(
                                onClick = { if (trained) { picked = date; byDay[date]?.singleOrNull()?.let { onOpenWorkout(it.workout.id) } } },
                                enabled = trained,
                                shape = CircleShape,
                                color = when {
                                    selected -> MaterialTheme.colorScheme.primary
                                    trained -> MaterialTheme.colorScheme.primaryContainer
                                    else -> Color.Transparent
                                },
                                border = if (date == today) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.fillMaxSize().semantics {
                                    contentDescription = if (trained) tr("{0}: trained", date.dayOfMonth) else date.dayOfMonth.toString()
                                },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        "${idx + 1}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.onPrimary
                                            trained -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        // Two workouts on one day: list them under the grid.
        picked?.let { d -> byDay[d]?.takeIf { it.size > 1 }?.forEach { item -> HistoryRow(item, onOpen = { onOpenWorkout(item.workout.id) }, onDelete = {}) } }
    }
}
