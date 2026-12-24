package com.repwise.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.data.SetEntity
import com.repwise.app.engine.ExerciseCatalog
import com.repwise.app.engine.ProgressionEngine
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.model.EquipType
import com.repwise.app.ui.theme.Focus
import com.repwise.app.ui.theme.numberStyle
import kotlin.math.max
import kotlinx.coroutines.delay

/*
 * The pieces of the workout screen (approved Dec 24): set boxes, two number steppers and the rest bar that empties
 * like cooling iron. Also used to fix past workouts. Same as iOS WorkoutKit.swift.
 */

/** The workout screen's own shades, dark and light. */
internal object Wk {
    private val d get() = Focus.isDark
    val top get() = if (d) Color(0xFF3F1721) else Color(0xFFF6D9DE)
    val mid get() = if (d) Color(0xFF1C1217) else Color(0xFFF9EDEF)
    val card get() = if (d) Color(0xFF241519) else Color(0xFFFFFFFF)
    val cardLine get() = if (d) Color(0xFF8E2A3E) else Color(0xFFD9A0AB)
    val nowBox get() = if (d) Color(0xFF4A1D2A) else Color(0xFFFBE3E7)
    val nowLine get() = Focus.Fill
    val box get() = if (d) Color(0xFF3A3C45) else Color(0xFFD2D5DB)
    val well get() = if (d) Color(0xFF111216) else Color(0xFFF1F0F3)
    val soft get() = if (d) Color(0xFFB4B8BF) else Color(0xFF5B616B)
    val pill get() = if (d) Color(0xFF33343D) else Color(0xFFECEBEF)
    /** Behind the heat: dark in both looks, so the white words stay readable as it empties. */
    val restWell get() = if (d) Color(0xFF111216) else Color(0xFF4B2B32)
    val heat = Brush.horizontalGradient(0f to Color(0xFF7A1B2C), .55f to Color(0xFFA8302F), 1f to Color(0xFFD0522A))
}

/** How an exercise is logged. */
internal class SetKind(ex: ExerciseEntity?) {
    private val info = ex?.toInfo()
    val timed = info?.timed == true
    val repsOnly = info?.repsOnly == true
    val bodyweight = ex?.equipType == EquipType.BODYWEIGHT
    val perHand = ex != null && ExerciseCatalog.perHand(ex.name, ex.equipType)
    val step = info?.let { ProgressionEngine.stepOf(it) } ?: 2.5

    fun startWeight(s: SetEntity): Double = when {
        timed || repsOnly -> 0.0
        s.completed || s.weightKg > 0 -> s.weightKg
        else -> s.targetWeightKg ?: 0.0
    }
    fun startReps(s: SetEntity): Int = if (s.completed || s.reps > 0) s.reps else s.targetReps ?: if (timed) 30 else 8

    /** "125 × 6", "BW × 10", "45 s", "12". */
    fun text(kg: Double, reps: Int): String = when {
        timed -> tr("{0} s", reps)
        repsOnly -> "$reps"
        kg <= 0 -> if (bodyweight) "BW × $reps" else "– × $reps"
        else -> "${Units.num(kg)} × $reps"
    }
    fun spoken(kg: Double, reps: Int): String = when {
        timed -> tr("{0} s", reps)
        repsOnly || kg <= 0 -> tr("{0} reps", reps)
        else -> Units.w(kg) + ", " + tr("{0} reps", reps)
    }
}

/** What a set shows before it's logged: your changes, or the coach's numbers. */
internal data class SetDraft(val kg: Double, val reps: Int)

/** Every set of the exercise at a glance: done, the one you're on, and what's left. Tap one to work on it. */
@Composable
internal fun SetBoxes(block: List<SetEntity>, kind: SetKind, currentId: Long?, draft: (SetEntity) -> SetDraft, onPick: (SetEntity) -> Unit) {
    val big = LocalDensity.current.fontScale > 1.25f
    val cols = when { big -> 2; block.size <= 4 -> max(1, block.size); block.size <= 6 -> 3; else -> 4 }
    // Drops belong to the set before them and don't count as a set of their own.
    var n = 0
    val numbers = block.map { if (it.dropSet) null else ++n }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        block.indices.chunked(cols).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { i ->
                    val s = block[i]; val now = s.id == currentId; val v = draft(s)
                    val name = numbers[i]?.let { tr("Set {0}", it) } ?: tr("Drop")
                    val say = name + ", " + kind.spoken(v.kg, v.reps) + (if (s.completed) ", " + tr("Done") else "")
                    Surface(
                        onClick = { onPick(s) }, shape = RoundedCornerShape(15.dp), color = if (now) Wk.nowBox else Color.Transparent,
                        border = BorderStroke(1.dp, if (now) Wk.nowLine else Wk.box), modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = say },
                    ) {
                        Column(Modifier.heightIn(min = 62.dp).padding(horizontal = 2.dp, vertical = 6.dp).clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            val ink = if (now || s.completed) Focus.Text else Wk.soft
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(name, color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                if (s.completed) Icon(Icons.Filled.Check, null, tint = Focus.Accent, modifier = Modifier.size(15.dp))
                            }
                            Text(kind.text(v.kg, v.reps), color = ink, style = numberStyle(if (cols >= 4) 19 else 22, FontWeight.Bold), maxLines = 1, softWrap = false)
                        }
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Weight and reps side by side (one above the other with large text). Tap a number to type it. */
@Composable
internal fun SetNumbers(kind: SetKind, v: SetDraft, onChange: (SetDraft) -> Unit) {
    var typing by remember { mutableStateOf<String?>(null) }
    val stacked = LocalDensity.current.fontScale > 1.25f
    val reps: @Composable (Modifier) -> Unit = { m ->
        if (kind.timed) NumberWell("${v.reps}", tr("s"), tr("5 seconds less"), tr("5 seconds more"), { onChange(v.copy(reps = max(0, v.reps - 5))) }, { onChange(v.copy(reps = minOf(3600, v.reps + 5))) }, { typing = "reps" }, m)
        else NumberWell("${v.reps}", tr("reps"), tr("Fewer reps"), tr("More reps"), { onChange(v.copy(reps = max(0, v.reps - 1))) }, { onChange(v.copy(reps = minOf(999, v.reps + 1))) }, { typing = "reps" }, m)
    }
    val weight: @Composable (Modifier) -> Unit = { m ->
        val none = v.kg <= 0
        NumberWell(if (none && kind.bodyweight) "BW" else Units.num(v.kg), if (none && kind.bodyweight) "" else Units.label, tr("Less weight"), tr("More weight"),
            { onChange(v.copy(kg = max(0.0, v.kg - kind.step))) }, { onChange(v.copy(kg = v.kg + kind.step)) }, { typing = "kg" }, m)
    }
    when {
        kind.timed || kind.repsOnly -> reps(Modifier.fillMaxWidth())
        stacked -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { weight(Modifier.fillMaxWidth()); reps(Modifier.fillMaxWidth()) }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { weight(Modifier.weight(1f)); reps(Modifier.weight(1f)) }
    }
    typing?.let { field ->
        NumberDialog(
            title = if (field == "kg") tr("Weight ({0})", Units.label) else if (kind.timed) tr("Seconds") else tr("Reps"),
            initial = if (field == "kg") Units.num(v.kg) else "${v.reps}", decimal = field == "kg",
            onDone = { t ->
                if (field == "kg") Units.fromDisplay(parseKg(t)).takeIf { it.isFinite() && it >= 0 }?.let { onChange(v.copy(kg = it)) }
                else t.toIntOrNull()?.let { onChange(v.copy(reps = it.coerceIn(0, if (kind.timed) 3600 else 999))) }
                typing = null
            },
            onDismiss = { typing = null },
        )
    }
}

@Composable
private fun NumberWell(value: String, unit: String, less: String, more: String, onLess: () -> Unit, onMore: () -> Unit, onType: () -> Unit, modifier: Modifier) =
    BoxWithConstraints(modifier.clip(RoundedCornerShape(16.dp)).background(Wk.well)) {
        // 62.5 and 112.5 still fit on a narrow phone.
        val size = (if (value.length <= 4) 32 else if (value.length == 5) 27 else 22) - if (maxWidth < 158.dp) 5 else 0
        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable fun key(t: String, label: String, on: () -> Unit) = Box(Modifier.width(44.dp).heightIn(min = 58.dp).clickable(onClick = on).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                Text(t, Modifier.clearAndSetSemantics { }, color = Focus.Accent, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            }
            key("−", less, onLess)
            Box(Modifier.weight(1f).heightIn(min = 58.dp).clickable(onClickLabel = tr("Edit"), onClick = onType).semantics(mergeDescendants = true) { contentDescription = "$value $unit" }, contentAlignment = Alignment.Center) {
                Text(buildAnnotatedString {
                    append(value)
                    if (unit.isNotEmpty()) withStyle(SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Wk.soft)) { append(" $unit") }
                }, Modifier.clearAndSetSemantics { }, color = Focus.Text, style = numberStyle(size, FontWeight.Bold), maxLines = 1, softWrap = false)
            }
            key("+", more, onMore)
        }
    }

/** True while the rest runs, false the moment it ends (without redrawing the page every second). */
@Composable
internal fun isResting(endsAt: Long?): Boolean {
    var on by remember(endsAt) { mutableStateOf(endsAt != null && endsAt > System.currentTimeMillis()) }
    LaunchedEffect(endsAt) { if (endsAt != null) { delay(max(0L, endsAt - System.currentTimeMillis())); on = false } }
    return on
}

/** Seconds left, counted here so only the clock redraws. */
@Composable
internal fun restLeft(endsAt: Long): Long {
    var now by remember(endsAt) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(endsAt) { while (true) { now = System.currentTimeMillis(); val left = endsAt - now; if (left <= 0) break; delay(left % 1000 + 5) } }
    return max(0L, endsAt - now)
}

/** The rest: the orange empties to the left as the iron cools. Tap the time to change it. */
@Composable
internal fun HeatRestBar(endsAt: Long, totalMs: Long, onTime: (() -> Unit)?, onSkip: () -> Unit, modifier: Modifier = Modifier, height: Int = 54) {
    val left = restLeft(endsAt)
    val part = ((left - 1000).coerceAtLeast(0L).toFloat() / max(1L, totalMs)).coerceIn(0f, 1f)
    val fill by animateFloatAsState(part, if (motionOff()) snap() else tween(1000, easing = LinearEasing), label = "rest")
    val label = tr("Rest, {0} left", fmtDuration(left))
    Box(modifier.fillMaxWidth().heightIn(min = height.dp).clip(RoundedCornerShape(17.dp)).background(Wk.restWell), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.matchParentSize()) { Box(Modifier.fillMaxWidth(fill).fillMaxHeight().background(Wk.heat)) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = height.dp).then(if (onTime != null) Modifier.clickable(onClickLabel = tr("Change rest time"), onClick = onTime) else Modifier).padding(start = 16.dp)
                    .clearAndSetSemantics { contentDescription = label; if (onTime != null) onClick(tr("Change rest time")) { onTime(); true } },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(tr("Rest"), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(fmtDuration(left), color = Color.White, style = numberStyle(32, FontWeight.Bold), maxLines = 1)
            }
            Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onSkip).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                Text(tr("Skip"), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The workout you minimized, above the tabs. While you rest, it empties like the big one. */
@Composable
internal fun MiniWorkoutBar(vm: com.repwise.app.MainViewModel, onOpen: () -> Unit) {
    val end by vm.restEndsAt.collectAsStateWithLifecycle()
    val total by vm.restTotalMs.collectAsStateWithLifecycle()
    val at = end
    if (at != null && isResting(at)) {
        val left = restLeft(at)
        val fill by animateFloatAsState(((left - 1000).coerceAtLeast(0L).toFloat() / max(1L, total)).coerceIn(0f, 1f), if (motionOff()) snap() else tween(1000, easing = LinearEasing), label = "rest")
        Box(Modifier.fillMaxWidth().background(Wk.restWell).clickable(onClick = onOpen)) {
            Box(Modifier.matchParentSize()) { Box(Modifier.fillMaxWidth(fill).fillMaxHeight().background(Wk.heat)) }
            MiniLine(tr("Rest, {0} left", fmtDuration(left)))
        }
    } else Box(Modifier.fillMaxWidth().background(Focus.Fill).clickable(onClick = onOpen)) { MiniLine(tr("Workout in progress")) }
}

@Composable
private fun MiniLine(text: String) = Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(text, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
    Text(tr("Resume"), color = Color.White, fontWeight = FontWeight.ExtraBold)
}
