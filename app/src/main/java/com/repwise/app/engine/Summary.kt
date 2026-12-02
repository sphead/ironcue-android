package com.repwise.app.engine

import com.repwise.app.model.Muscle

/** XP and levels: every finished workout counts, not only records. Derived from history, so it survives reinstalls. */
object Xp {
    const val PER_WORKOUT = 50
    const val PER_SET = 5
    const val MAX_SET_XP = 150   // 30 sets: long sessions aren't rewarded beyond this
    const val PER_RECORD = 25

    data class Level(val level: Int, val total: Int, val into: Int, val needed: Int) {
        val fraction: Float get() = if (needed <= 0) 1f else into.toFloat() / needed
    }

    fun forWorkout(sets: Int, records: Int = 0): Int =
        if (sets <= 0) 0 else PER_WORKOUT + minOf(sets * PER_SET, MAX_SET_XP) + records * PER_RECORD

    /** XP needed to reach [level] (level 1 = 0, 2 = 200, 3 = 600, 4 = 1200 … gets slower as you go). */
    fun threshold(level: Int): Int = 100 * level * (level - 1)

    fun level(total: Int): Level {
        var l = 1
        while (threshold(l + 1) <= total) l++
        return Level(l, total, total - threshold(l), threshold(l + 1) - threshold(l))
    }

    /** Total XP from every workout logged (records not counted here, so the number never jumps around). */
    fun fromHistory(sets: List<LoggedSet>): Int =
        sets.filter { it.reps > 0 }.groupBy { it.workoutId }.values.sumOf { forWorkout(it.size) }
}

/** The facts behind the post-workout summary; the app turns them into sentences. */
data class WorkoutFacts(
    val sets: Int,
    val volumeKg: Double,
    /** The last workout with mostly the same exercises: its volume, for "8% more than last time". */
    val previousVolumeKg: Double?,
    /** Muscles that did most of the work (by sets), most first. */
    val topMuscles: List<Muscle>,
    val xpGained: Int,
    val levelBefore: Xp.Level,
    val levelAfter: Xp.Level,
    /** Sets per muscle, most first (top 3), for the muscle bar on posts. */
    val muscleSets: List<Pair<Muscle, Int>> = emptyList(),
) {
    val changePct: Int? get() = previousVolumeKg?.takeIf { it > 0 && volumeKg > 0 }?.let { Math.round((volumeKg - it) / it * 100).toInt() }
    val leveledUp: Boolean get() = levelAfter.level > levelBefore.level
}

object WorkoutSummary {
    fun compute(workout: List<LoggedSet>, history: List<LoggedSet>, infos: Map<Long, ExerciseInfo>, records: Int): WorkoutFacts {
        val done = workout.filter { it.reps > 0 }
        val volume = done.sumOf { it.weightKg * it.reps }
        val mine = done.map { it.exerciseId }.toSet()
        // Most recent earlier workout sharing at least half of today's exercises.
        val previous = history.filter { it.reps > 0 && it.workoutId != done.firstOrNull()?.workoutId }
            .groupBy { it.workoutId }.values
            .filter { w -> val ids = w.map { it.exerciseId }.toSet(); mine.isNotEmpty() && (ids intersect mine).size * 2 >= mine.size }
            .maxByOrNull { it.first().startedAt }
        val counts = done.mapNotNull { infos[it.exerciseId]?.muscle }.groupingBy { it }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<Muscle, Int>> { it.value }.thenBy { it.key.ordinal })
        val muscles = counts.take(2).map { it.key }
        val before = Xp.fromHistory(history)
        val gained = Xp.forWorkout(done.size, records)
        return WorkoutFacts(
            sets = done.size,
            volumeKg = volume,
            previousVolumeKg = previous?.sumOf { it.weightKg * it.reps },
            topMuscles = muscles,
            xpGained = gained,
            levelBefore = Xp.level(before),
            levelAfter = Xp.level(before + gained),
            muscleSets = counts.take(3).map { it.key to it.value },
        )
    }
}
