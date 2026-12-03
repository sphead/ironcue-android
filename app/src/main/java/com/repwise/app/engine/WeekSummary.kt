package com.repwise.app.engine

import com.repwise.app.model.Muscle
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Six easy-to-read groups for the muscle-balance donut (nine muscles is too many slices). */
enum class MuscleGroup(private val labelEn: String, val weight: Int) {
    CHEST("Chest", 1), BACK("Back", 1), SHOULDERS("Shoulders", 1), ARMS("Arms", 2), LEGS("Legs", 3), CORE("Core", 1);

    val label: String get() = tr(labelEn)

    companion object {
        fun of(m: Muscle): MuscleGroup = when (m) {
            Muscle.CHEST -> CHEST
            Muscle.BACK -> BACK
            Muscle.SHOULDERS -> SHOULDERS
            Muscle.BICEPS, Muscle.TRICEPS -> ARMS
            Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES -> LEGS
            Muscle.CORE -> CORE
        }
    }
}

data class BalanceSlice(val group: MuscleGroup, val sets: Int, val share: Double)

data class MuscleBalance(val slices: List<BalanceSlice>, val total: Int, val lagging: MuscleGroup?) {
    /** One coach line under the donut, or null when there's nothing to say. */
    val headline: String?
        get() = when {
            total == 0 -> null
            lagging != null -> tr("Falling behind: {0}, only {1}% of your sets. The coach will add more.", lagging.label, slices.firstOrNull { it.group == lagging }?.let { Math.round(it.share * 100).toInt() } ?: 0)
            else -> tr("Nicely balanced. Keep it up.")
        }

    companion object {
        private const val DAY_MS = 86_400_000L

        /** Completed sets per muscle group over the last `days` days (largest first, empty groups dropped). */
        fun compute(sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, days: Int, now: Long): MuscleBalance {
            val from = now - days * DAY_MS
            val counts = MuscleGroup.entries.associateWith { 0 }.toMutableMap()
            sets.filter { it.startedAt in from..now }.forEach { s ->
                muscleOf[s.exerciseId]?.let { counts[MuscleGroup.of(it)] = counts.getValue(MuscleGroup.of(it)) + 1 }
            }
            val total = counts.values.sum()
            val slices = counts.filter { it.value > 0 }
                .map { (g, n) -> BalanceSlice(g, n, n.toDouble() / total) }
                .sortedByDescending { it.sets }
            // Lagging = the big group (chest, back, legs) furthest below its fair share of those three.
            // Shoulders, arms and core get plenty of indirect work, so they're never flagged.
            val big = listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.LEGS)
            val bigTotal = big.sumOf { counts.getValue(it) }
            val weightSum = big.sumOf { it.weight }.toDouble()
            val lagging = if (bigTotal < 12) null else big
                .map { g -> g to (counts.getValue(g).toDouble() / bigTotal) / (g.weight / weightSum) }
                .filter { it.second < 0.5 }
                .minByOrNull { it.second }?.first
            return MuscleBalance(slices, total, lagging)
        }
    }
}

/** The weekly goal ring: workouts this calendar week (Monday start) against the user's days per week. */
data class WeekGoal(val workouts: Int, val target: Int, val sets: Int) {
    val progress: Float get() = if (target <= 0) 0f else (workouts.toFloat() / target).coerceIn(0f, 1f)
    val done: Boolean get() = workouts >= target

    companion object {
        fun compute(sets: List<LoggedSet>, daysPerWeek: Int, now: Long, zone: ZoneId = ZoneId.systemDefault()): WeekGoal {
            val monday = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val week = sets.filter { it.startedAt in monday..now }
            return WeekGoal(week.map { it.workoutId }.distinct().size, daysPerWeek.coerceIn(1, 7), week.size)
        }
    }
}

/**
 * The Monday plan card: what this week looks like, in a few lines. Suggestions only; the daily plan still
 * comes from the coach (or your program) each day.
 */
data class WeekPlan(val week: Long, val lines: List<String>)

object WeekPlanner {
    fun compute(
        week: Long,
        daysPerWeek: Int,
        balance: MuscleBalance,
        block: BlockStatus?,
        programName: String?,
        program: ProgramProgress?,
        streak: Streak?,
    ): WeekPlan {
        val days = daysPerWeek.coerceIn(1, 7)
        val lines = mutableListOf<String>()
        // How many workouts.
        lines += if (programName != null && program != null && !program.finished) {
            val days2 = program.daysPerWeek
            if (program.weeks != null) tr("{0}, week {1} of {2}: {3} workouts this week.", programName, program.week, program.weeks, days2)
            else tr("{0}, week {1}: {2} workouts this week.", programName, program.week, days2)
        } else {
            tr("{0} workouts this week.", days)
        }
        // Focus.
        val phase = program?.takeIf { !it.finished }?.phase?.name
        val lagging = balance.lagging
        lines += when {
            phase != null -> tr("Focus: {0}.", phase)
            lagging != null -> tr("Focus: {0}. It fell behind lately, so the coach adds more.", lagging.label.lowercase())
            else -> tr("Focus: balance. The coach picks your most recovered muscles each day.")
        }
        // Lighter or test week.
        when {
            program?.deload == true || block?.phase == BlockPhase.LIGHTER ->
                lines += tr("Lighter week: weights drop a little so you recover and come back stronger.")
            block?.phase == BlockPhase.TEST -> lines += tr("Test week: go for new bests on your main lifts.")
        }
        // Streak.
        if (streak != null) when {
            streak.restWeekLastWeek -> lines += tr("Last week was your rest week for this month, so your {0}-week streak is safe.", streak.weeks)
            streak.weeks > 0 -> lines += tr("{0}-week streak. {1} workouts keep it going.", streak.weeks, streak.target)
        }
        return WeekPlan(week, lines)
    }
}
