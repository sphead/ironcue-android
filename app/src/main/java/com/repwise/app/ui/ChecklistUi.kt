package com.repwise.app.ui

import androidx.compose.foundation.layout.offset
import android.content.Context
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.data.SetEntity
import com.repwise.app.engine.ProgressionEngine
import com.repwise.app.engine.Units
import com.repwise.app.engine.Warmups
import com.repwise.app.engine.tr
import com.repwise.app.model.EquipType
import com.repwise.app.ui.theme.Focus
import kotlin.math.max

/** Small things the workout screen remembers. */
object WorkoutViewPrefs {
    /** Short how-to hints show only for the first few workouts. */
    fun showTips(ctx: Context): Boolean = ctx.getSharedPreferences("display", Context.MODE_PRIVATE).getInt("workouts_seen", 0) < 3
    fun workoutDone(ctx: Context) {
        val p = ctx.getSharedPreferences("display", Context.MODE_PRIVATE)
        p.edit().putInt("workouts_seen", p.getInt("workouts_seen", 0) + 1).apply()
    }
}

/** A short message with an Undo button at the bottom of the workout screen. */
/** [logged]: a set was just logged (green check, goes away a bit sooner). */
data class UndoBar(val message: String, val undo: () -> Unit, val key: Long = System.nanoTime(), val showUndo: Boolean = true, val logged: Boolean = false)

/** "20 × 12", "12 reps", "45 s" or "BW × 10" for a logged set. */
fun setText(set: SetEntity, ex: ExerciseEntity?): String {
    val info = ex?.toInfo()
    return when {
        info?.timed == true -> tr("{0} s", set.reps)
        info?.repsOnly == true || (set.weightKg <= 0 && ex?.equipType != EquipType.BODYWEIGHT) -> tr("{0} reps", set.reps)
        set.weightKg <= 0 -> "BW × ${set.reps}"
        else -> "${Units.num(set.weightKg)} × ${set.reps}"
    }
}

/** "Which exercise does this set belong to?" Used during a workout and in History. */
@Composable
fun MoveSetDialog(
    current: SetEntity,
    blocks: List<List<SetEntity>>,
    names: Map<Long, String>,
    onPick: (Int) -> Unit,
    onOther: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Move to which exercise?")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                blocks.filter { it.first().exerciseOrder != current.exerciseOrder }.forEach { b ->
                    TextButton(onClick = { onPick(b.first().exerciseOrder) }, modifier = Modifier.fillMaxWidth()) {
                        Text(names[b.first().exerciseId] ?: tr("Exercise"), Modifier.fillMaxWidth())
                    }
                }
                TextButton(onClick = onOther, modifier = Modifier.fillMaxWidth()) { Text(tr("Another exercise…"), Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}
