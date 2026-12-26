package com.repwise.app.engine

import com.repwise.app.model.EquipType
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt

private const val DAY_MS = 24 * 3_600_000L
private const val WEEK_MS = 7 * DAY_MS

// ============================================================================
// Warm-up sets
// ============================================================================

data class WarmupSet(val weightKg: Double, val reps: Int)

/** Ramp-up sets before a compound lift, sized from today's working weight. */
object Warmups {
    /** Empty Olympic bar, in kg (45 lb when the user lifts in pounds). */
    fun barKg(): Double = if (Units.lbs) Plates.setup.barLb * Units.KG_PER_LB else Plates.setup.barKg

    fun forExercise(ex: ExerciseInfo, workingKg: Double?): List<WarmupSet> {
        val w = workingKg ?: return emptyList()
        if (!ex.isCompound || w <= 0 || ex.equipType == EquipType.BODYWEIGHT) return emptyList()
        val step = ProgressionEngine.stepOf(ex)
        val out = mutableListOf<WarmupSet>()
        val ramp: List<Pair<Double, Int>>
        var floorKg = 0.0
        if (ex.equipType == EquipType.BARBELL) {
            val bar = barKg()
            if (w < bar + 2 * step) return emptyList() // working weight is about the bar: no warm-up needed
            out += WarmupSet(bar, 10)
            floorKg = bar
            ramp = listOf(0.5 to 8, 0.7 to 5, 0.85 to 3)
        } else {
            ramp = listOf(0.5 to 10, 0.75 to 5)
        }
        for ((pct, reps) in ramp) {
            val kg = floor(w * pct / step) * step
            if (kg <= floorKg || kg < step || kg >= w - step / 2) continue
            if (out.isNotEmpty() && kg <= out.last().weightKg) continue
            out += WarmupSet(kg, reps)
        }
        return out
    }
}

// ============================================================================
// Plate calculator
// ============================================================================

/** All numbers in the unit the user sees (kg or lb). */
data class PlateLoad(val bar: Double, val perSide: List<Double>, val remainder: Double, val total: Double) {
    val exact: Boolean get() = remainder < 0.01
}

/** The user's own bar and plates (in their unit). Defaults: Olympic bar and the usual gym plates. */
data class PlateSetup(val barKg: Double = 20.0, val barLb: Double = 45.0, val plateKg: Set<Double> = Plates.KG.toSet(), val plateLb: Set<Double> = Plates.LB.toSet()) {
    fun bar(lbs: Boolean) = if (lbs) barLb else barKg
    fun plates(lbs: Boolean) = (if (lbs) plateLb else plateKg).sortedDescending()
}

object Plates {
    val KG = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    val LB = listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)
    val BARS_KG = listOf(20.0, 15.0, 10.0, 7.0)
    val BARS_LB = listOf(45.0, 35.0, 25.0, 15.0)
    /** Set by the app from the user's saved choice. */
    @Volatile var setup = PlateSetup()

    fun load(totalKg: Double, lbs: Boolean = Units.lbs, bar: Double = setup.bar(lbs), available: List<Double> = setup.plates(lbs)): PlateLoad {
        val total = if (lbs) round(totalKg * Units.LB_PER_KG * 10) / 10 else round(totalKg * 100) / 100
        var side = (total - bar) / 2
        val plates = mutableListOf<Double>()
        if (side > 0) {
            for (p in available.sortedDescending()) {
                while (side >= p - 1e-6) {
                    plates += p
                    side -= p
                }
            }
        }
        return PlateLoad(bar, plates, max(0.0, round(side * 2 * 100) / 100), total)
    }
}

// ============================================================================
// Program blocks (4–8 week cycles)
// ============================================================================

enum class BlockPhase { BUILD, LIGHTER, TEST }

data class ProgramBlock(val startedAt: Long, val weeks: Int) {
    init { require(weeks in 4..8) }
}

data class BlockStatus(val week: Int, val weeks: Int, val phase: BlockPhase)

object Programs {
    /** null once the block is over. Build weeks, then one lighter week, then a test week. */
    fun status(block: ProgramBlock, now: Long): BlockStatus? {
        if (now < block.startedAt) return BlockStatus(1, block.weeks, BlockPhase.BUILD)
        val week = ((now - block.startedAt) / WEEK_MS).toInt() + 1
        if (week > block.weeks) return null
        val phase = when (week) {
            block.weeks -> BlockPhase.TEST
            block.weeks - 1 -> BlockPhase.LIGHTER
            else -> BlockPhase.BUILD
        }
        return BlockStatus(week, block.weeks, phase)
    }

    fun note(s: BlockStatus): String = when (s.phase) {
        BlockPhase.BUILD -> tr("Program week {0} of {1}: building. Lighter week in week {2}, test week in week {3}.", s.week, s.weeks, s.weeks - 1, s.weeks)
        BlockPhase.LIGHTER -> tr("Program week {0} of {1}: lighter week. Loads −10% and one set fewer so you recover and come back stronger.", s.week, s.weeks)
        BlockPhase.TEST -> tr("Program week {0} of {1}: test week. Main lifts start with a heavy top set of 3, stopping with 1 rep left. Only go heavy if it feels right; skip it if anything hurts.", s.week, s.weeks)
    }

    /** Heavy single set for test week: about 3 reps with 1 left, from your best recent estimated max. */
    fun topSetKg(ex: ExerciseInfo, sessions: List<ExerciseSession>): Double? {
        val best = sessions.sortedByDescending { it.timestamp }.take(3).maxOfOrNull { ProgressionEngine.bestE1rm(it) } ?: return null
        if (best <= 0) return null
        val step = ProgressionEngine.stepOf(ex)
        // High-rep sets make big guesses: never more than about 20% above what you really lifted lately.
        val lifted = sessions.sortedByDescending { it.timestamp }.take(3).maxOf { s -> s.sets.maxOfOrNull { it.weightKg } ?: 0.0 }
        return max(step, floor(minOf(best / (1 + 4 / 30.0), maxOf(lifted * 1.2, lifted + step)) / step) * step)
    }
}

// ============================================================================
// Goal mode ("Bench 100 kg by June")
// ============================================================================

/** targetKg is an estimated one-rep max. */
data class StrengthGoal(val exerciseId: Long, val targetKg: Double, val deadline: Long, val createdAt: Long)

enum class GoalState { ACHIEVED, ON_TRACK, BEHIND, NEED_DATA, MISSED }

data class GoalStatus(
    val state: GoalState,
    val currentKg: Double?,
    val projectedKg: Double?,
    val neededPerWeekKg: Double?,
    val ratePerWeekKg: Double?,
    val weeksLeft: Double,
    val message: String,
)

object Goals {
    fun status(goal: StrengthGoal, name: String, points: List<E1rmPoint>, now: Long): GoalStatus {
        val weeksLeft = max(0.0, (goal.deadline - now).toDouble() / WEEK_MS)
        val current = points.sortedBy { it.timestamp }.takeLast(3).maxOfOrNull { it.value }
        val target = Units.w(goal.targetKg)
        if (current != null && current >= goal.targetKg) {
            return GoalStatus(GoalState.ACHIEVED, current, current, 0.0, null, weeksLeft,
                tr("Goal reached: your estimated max on {0} is {1}, at or above {2}. Set a new one!", name, Units.w(current), target))
        }
        if (now >= goal.deadline) {
            return GoalStatus(GoalState.MISSED, current, current, null, null, 0.0,
                tr("The deadline for {0} on {1} has passed", target, name) +
                    (current?.let { tr(" (you're at {0})", Units.w(it)) } ?: "") + tr(". Progress still counts: set a new date and keep going."))
        }
        val f = StatsCalculator.forecast(points, now)
        if (current == null || f == null) {
            return GoalStatus(GoalState.NEED_DATA, current, null, null, null, weeksLeft,
                tr("Log {0} a few more times over at least a week and I'll tell you if {1} is on track.", name, target))
        }
        val needed = (goal.targetKg - current) / max(weeksLeft, 0.1)
        val rate = f.kgPerWeek
        val projected = current + rate * weeksLeft
        return if (projected >= goal.targetKg) {
            GoalStatus(GoalState.ON_TRACK, current, projected, needed, rate, weeksLeft,
                tr("On track: at your pace ({0}/week) you'd reach about {1} by the deadline. You need {2}/week.", signed(rate), Units.w(projected), signed(needed)))
        } else {
            GoalStatus(GoalState.BEHIND, current, projected, needed, rate, weeksLeft,
                tr("Behind: you need {0}/week but you're gaining {1}/week (about {2} by the deadline). ", signed(needed), signed(rate), Units.w(projected)) +
                    tr("Consistent sessions and a program block help; or give yourself more time."))
        }
    }

    private fun signed(kg: Double): String {
        val v = Units.toDisplay(kg)
        val r = (v * 10).roundToInt() / 10.0
        val s = if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString()
        return (if (r > 0) "+" else "") + s + " " + Units.label
    }
}

// ============================================================================
// Coming back after a break
// ============================================================================

object Comeback {
    /** Load multiplier after a break from this lift: 2–4 weeks off → 90%, 4+ weeks → 80%. */
    fun factor(daysOff: Long): Double = when {
        daysOff >= 28 -> 0.8
        daysOff >= 14 -> 0.9
        else -> 1.0
    }

    fun daysSince(sessions: List<ExerciseSession>, now: Long): Long? =
        sessions.maxOfOrNull { it.timestamp }?.let { (now - it) / DAY_MS }

    /** A break from training is this many days with no workout at all. */
    const val BREAK_DAYS = 10

    /** Comeback mode: where you are in the return after a break from training (null = not coming back). */
    data class Status(
        /** Days between the last workout before the break and the first one after (or today). */
        val breakDays: Int,
        /** Workouts done since the break (0 = today is the first one back). */
        val sessionsDone: Int,
        /** Workouts the return takes; after that, weights are back to normal. */
        val sessionsTotal: Int,
        /** Share of your pre-break weights for today's session. */
        val factor: Double,
        /** Time of the last workout before the break (weights from then are the reference). */
        val lastBefore: Long,
    )

    /** Longer breaks start lighter and take more sessions to get back to full weights. */
    fun plan(breakDays: Int): Pair<Double, Int> = when {
        breakDays > 90 -> 0.65 to 6
        breakDays > 42 -> 0.75 to 4
        breakDays > 20 -> 0.85 to 3
        else -> 0.9 to 2
    }

    /** [workoutTimes] = start time of every finished workout. Needs at least 3 workouts before the break. */
    fun status(workoutTimes: List<Long>, now: Long): Status? {
        val t = workoutTimes.distinct().sorted()
        if (t.size < 3) return null
        val gaps = t.indices.map { i -> (if (i + 1 < t.size) t[i + 1] else now) - t[i] }
        val i = gaps.indices.lastOrNull { gaps[it] >= BREAK_DAYS * DAY_MS } ?: return null
        if (i + 1 < 3) return null                       // not enough training before the break to return to
        val done = t.size - (i + 1)
        val days = (gaps[i] / DAY_MS).toInt()
        val (start, total) = plan(days)
        if (done >= total) return null
        return Status(days, done, total, start + (1 - start) * done / total, t[i])
    }

    /** Heaviest working weight in the last session of this lift before the break. */
    fun referenceKg(sessions: List<ExerciseSession>, lastBefore: Long): Double? =
        sessions.filter { it.timestamp <= lastBefore }.maxByOrNull { it.timestamp }?.sets?.maxOfOrNull { it.weightKg }?.takeIf { it > 0 }
}
