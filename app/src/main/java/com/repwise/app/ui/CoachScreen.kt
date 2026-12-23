package com.repwise.app.ui

import androidx.compose.ui.draw.alpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Tune
import com.repwise.app.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import com.repwise.app.engine.tr

import com.repwise.app.engine.Units
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.ChatBubbleOutline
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.ProfileLoad
import com.repwise.app.SwapChoice
import com.repwise.app.engine.PlannedExercise
import com.repwise.app.engine.WorkoutPlan
import com.repwise.app.model.FeedbackKind
import com.repwise.app.model.Joint
import com.repwise.app.ui.theme.Brand
import java.time.LocalTime
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.repwise.app.data.ExerciseEntity

private val CoachBubbleShape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
private val UserBubbleShape = RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)

internal fun greeting(p: WorkoutPlan, minutes: Int?): String {
    val hello = ""   // the header says hello
    val muscles = p.day.muscles.take(2).joinToString(tr(" and ")) { it.label.lowercase() }
    val time = when {
        minutes == null -> tr("It takes about {0} minutes.", p.estimatedMinutes)
        p.estimatedMinutes <= minutes -> tr("I've fitted it to your {0} minutes (about {1}).", minutes, p.estimatedMinutes)
        else -> tr("The shortest safe version takes about {0} minutes, a bit over your {1}.", p.estimatedMinutes, minutes)
    }
    p.program?.let { pr ->
        val where = if (pr.weeks != null) tr("Week {0} of {1} of {2}.", pr.week, pr.weeks, pr.programName) else "${pr.programName}."
        return tr("{0} {1} Today is {2}. {3}", hello, where, pr.day.title, time)
    }
    return if (p.notes.firstOrNull() in setOf(
            tr("First session: weights are estimated from people with your build and experience, set light on purpose. Ironcue calibrates from what you log."),
            tr("First session: choose weights that leave 2–3 reps in the tank. Ironcue calibrates from what you log."),
        )) {
        if (p.items.any { it.sets.firstOrNull()?.weightKg != null && it.sets.first().weightKg!! > 0 }) {
            tr("{0} Here's your first {1} day. I've estimated starting weights from people with your build, kept on the light side. If a set feels easy, go up a step. {2}", hello, p.day.label.lowercase(), time)
        } else {
            tr("{0} Here's your first {1} day. Pick weights that feel challenging but leave 2–3 reps in the tank. I'll set the weights for you from next time. {2}", hello, p.day.label.lowercase(), time)
        }
    } else {
        tr("{0} Your {1} are {2}% recovered, so today is {3} day. {4}", hello, muscles, p.readinessPct, p.day.label.lowercase(), time)
    }
}

// ------------------------------------------------------------------ today (week strip + today card)

/** Monday to Sunday: a green dot for each day you trained, today in blue. */
@Composable
internal fun WeekStripRow(days: List<com.repwise.app.engine.StripDay>, goal: com.repwise.app.engine.WeekGoal?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (goal != null) {
            Text(
                if (goal.done) tr("Weekly goal reached. Anything extra is a bonus.") else tr("{0} of {1} workouts this week", goal.workouts, goal.target),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
            )
        }
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                val today = d.state == com.repwise.app.engine.StripState.TODAY || d.state == com.repwise.app.engine.StripState.TODAY_DONE
                val trained = d.state == com.repwise.app.engine.StripState.DONE || d.state == com.repwise.app.engine.StripState.TODAY_DONE
                val desc = d.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale(com.repwise.app.engine.I18n.lang)) +
                    (if (trained) ", " + tr("trained") else "") + (if (today) ", " + tr("today") else "")
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = desc },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(d.letter, style = MaterialTheme.typography.labelMedium, color = if (today) Brand.Ink else Brand.Muted, fontWeight = if (today) FontWeight.Bold else null)
                    val dot = Modifier.size(12.dp).clip(CircleShape)
                    when {
                        trained && today -> Box(dot.background(Brand.Up).border(2.dp, Brand.Blue, CircleShape))
                        trained -> Box(dot.background(Brand.Up))
                        today -> Box(dot.background(Brand.Blue))
                        else -> Box(dot.border(1.5.dp, Brand.Line, CircleShape))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ building blocks

/** A plain note card (amber for safety warnings). */

internal fun setsSummary(item: PlannedExercise): String {
    val s = item.sets
    if (s.isEmpty()) return ""
    if (item.exercise.timed) {
        return if (s.all { it.reps == s.first().reps }) tr("{0} sets of {1} s", s.size, s.first().reps) else tr("{0} sets", s.size)
    }
    return if (s.all { it.reps == s.first().reps }) tr("{0} sets of {1}", s.size, s.first().reps) else "${s.size} sets"
}

internal fun loadText(w: Double?, perHand: Boolean): String = when {
    w == null -> tr("Your pick")
    w == 0.0 -> tr("Bodyweight")
    perHand -> "${Units.w(w)} each"
    else -> Units.w(w)
}

/** Swaps coaching jargon for everyday words in coach messages. */
fun plainLanguage(s: String): String = s
    .replace(Regex("""at ~(\d+(\.\d)?) RIR"""), tr("with ~$1 reps left"))
    .replace("RIR", tr("reps left"))
    .replace("estimated 1RM", tr("estimated max"))
    .replace("Estimated 1RM", tr("Estimated max"))
    .replace("e1RM", tr("estimated max"))
    .replace("Deload", tr("Lighter week"))
    .replace("deload", tr("lighter session"))

// ------------------------------------------------------------------ dialogs

// ============================================================================ your own programs

// ------------------------------------------------------------------ See the plan: header, swap card, Adjust today

/** " · 45 min, tired" after "Adjust today", so changes stay visible. */
internal fun adjustSummary(minutes: Int?, tired: Boolean, avoid: Int): String {
    val parts = listOfNotNull(minutes?.let { tr("{0} min", it) }, if (tired) tr("tired") else null, if (avoid > 0) tr("avoiding {0}", avoid) else null)
    return if (parts.isEmpty()) "" else " · " + parts.joinToString(", ")
}

