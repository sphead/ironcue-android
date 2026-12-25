package com.repwise.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.tr

/** Your own exercises that Ironcue now has too: pick which to join. Everything you logged moves over; Undo puts it back. */
@Composable
internal fun JoinExercisesPage(vm: MainViewModel, onBack: () -> Unit) {
    val offers by vm.joinOffers.collectAsStateWithLifecycle()
    val joined by vm.joined.collectAsStateWithLifecycle()
    val off = remember { mutableStateListOf<Long>() }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshJoinOffers() }
    val on = offers.filter { it.mine.id !in off }
    FullPage(tr("Your own exercises"), onBack, bottom = {
        if (offers.isNotEmpty()) BigButton(if (on.size == 1) tr("Join 1 exercise") else tr("Join {0} exercises", on.size), enabled = on.isNotEmpty() && !busy) {
            busy = true
            vm.joinExercises(on.map { it.mine.id }.toSet()) { busy = false }
        }
    }) {
        if (offers.isNotEmpty()) {
            Small(tr("Ironcue now has these too. Join them to get the pictures, the how-to and one history. Your weights, reps and dates stay the same."))
            Rows(*offers.map { o ->
                @Composable {
                    CardRow(Icons.Filled.FitnessCenter, o.mine.name, "→ " + o.ours.displayName + " · " + (if (o.sets == 1) tr("1 set") else tr("{0} sets", o.sets)),
                        { if (o.mine.id in off) off.remove(o.mine.id) else off.add(o.mine.id) }) { Tick(o.mine.id !in off) }
                }
            }.toTypedArray())
        } else if (joined.isEmpty()) Small(tr("Nothing to join. If you're in a workout, finish it first."))
        if (joined.isNotEmpty()) {
            Label(tr("JOINED"))
            Rows(*joined.map { j -> @Composable { TwoLines(tr(j.oursName), tr("was {0}", j.mine.name)) } }.toTypedArray())
            LineButton(tr("Undo")) { vm.undoJoin() }
        }
    }
}

@Composable
private fun TwoLines(title: String, sub: String) = androidx.compose.foundation.layout.Column(
    androidx.compose.ui.Modifier.padding(vertical = 10.dp),
) { androidx.compose.material3.Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleSmall); Small(sub) }

/** The row in Settings, only when there's something to join or to undo. */
@Composable
internal fun joinExercisesRow(vm: MainViewModel): (@Composable () -> Unit)? {
    val offers by vm.joinOffers.collectAsStateWithLifecycle()
    val joined by vm.joined.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshJoinOffers() }
    if (open) JoinExercisesPage(vm) { open = false }
    if (offers.isEmpty() && joined.isEmpty()) return null
    return { CardRow(Icons.Filled.FitnessCenter, tr("Your own exercises"), if (offers.isNotEmpty()) tr("Join them and keep one history") else tr("{0} joined · Undo", joined.size), { open = true }) }
}
