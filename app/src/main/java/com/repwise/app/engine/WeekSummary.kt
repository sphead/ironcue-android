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
