package com.repwise.app.ui

import com.repwise.app.engine.tr

import com.repwise.app.engine.Units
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: MainViewModel, onOpenWorkout: (Long) -> Unit = {}) {
    val history by vm.history.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<HistoryItem?>(null) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(tr("Your history")) }, windowInsets = WindowInsets(0, 0, 0, 0))
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(tr("Finished workouts will show up here."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(history, key = { it.workout.id }) { item ->
                    Card(onClick = { onOpenWorkout(item.workout.id) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.workout.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        fmtDate(item.workout.startedAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { toDelete = item }) { Icon(Icons.Filled.Delete, tr("Delete workout")) }
                            }
                            Text(
                                tr("{0} min · {1} sets · {2} volume", item.durationMin, item.setCount, Units.whole(item.volumeKg)),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            item.lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            Text(tr("Tap to edit or share"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
