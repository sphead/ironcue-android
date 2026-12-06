package com.repwise.app.engine

/** Everything the exercise page shows about your history with one exercise. */
data class ExerciseStats(
    val sessions: List<ExerciseDay>,
    /** Best estimated max (kg), 0 for bodyweight-only. */
    val bestMaxKg: Double,
    val heaviest: LoggedSet?,
    val mostReps: LoggedSet?,
    val totalVolumeKg: Double,
    val totalSets: Int,
    /** Best estimated max per session, oldest first. */
    val maxSeries: List<E1rmPoint>,
    /** Heaviest weight you've done for each rep count you've done (reps → set), fewest reps first. */
    val repRecords: List<LoggedSet>,
) {
    val bodyweightOnly: Boolean get() = heaviest == null
}

data class ExerciseDay(val workoutId: Long, val at: Long, val sets: List<LoggedSet>) {
    val volumeKg: Double get() = sets.sumOf { it.weightKg * it.reps }
    val bestMaxKg: Double get() = sets.maxOfOrNull { ProgressionEngine.e1rm(it.weightKg, it.reps, null) } ?: 0.0
}

object ExerciseDetail {
    /** Rep counts shown as records (the most useful ones; others still count for "heaviest"). */
    val RECORD_REPS = listOf(1, 3, 5, 8, 10, 12, 15)

    fun compute(sets: List<LoggedSet>, exerciseId: Long): ExerciseStats {
        val mine = sets.filter { it.exerciseId == exerciseId && it.reps > 0 }
        val days = mine.groupBy { it.workoutId }
            .map { (w, s) -> ExerciseDay(w, s.first().startedAt, s) }
            .sortedBy { it.at }
        val weighted = mine.filter { it.weightKg > 0 }
        // Estimated max from completed reps only (reps in reserve aren't known for imported history).
        val series = days.mapNotNull { d -> d.bestMaxKg.takeIf { it > 0 }?.let { E1rmPoint(d.at, it) } }
        val records = RECORD_REPS.mapNotNull { r ->
            weighted.filter { it.reps >= r }.maxWithOrNull(compareBy<LoggedSet>({ it.weightKg }, { -it.startedAt }))
                ?.let { it.copy(reps = r) }
                ?.takeIf { rec -> weighted.any { it.reps == r && it.weightKg == rec.weightKg } }
        }
        return ExerciseStats(
            sessions = days.reversed(),
            bestMaxKg = series.maxOfOrNull { it.value } ?: 0.0,
            heaviest = weighted.maxWithOrNull(compareBy<LoggedSet>({ it.weightKg }, { it.reps })),
            mostReps = mine.maxWithOrNull(compareBy<LoggedSet>({ it.reps }, { it.weightKg })),
            totalVolumeKg = weighted.sumOf { it.weightKg * it.reps },
            totalSets = mine.size,
            maxSeries = series,
            repRecords = records,
        )
    }

    /** Points in the last [days] days (null = all). Keeps the last point before the window so a line can start. */
    fun window(series: List<E1rmPoint>, now: Long, days: Int?): List<E1rmPoint> {
        if (days == null) return series
        val from = now - days * 86_400_000L
        return series.filter { it.timestamp >= from }
    }
}

/** What the exercise page's progress chart shows. */
enum class ProgressMetric { HEAVIEST, EST_MAX, VOLUME, REPS }

object ExerciseProgress {
    /** One value per workout, oldest first, for the chosen metric (workouts without that value are skipped). */
    fun series(days: List<ExerciseDay>, metric: ProgressMetric): List<E1rmPoint> = days.sortedBy { it.at }.mapNotNull { d ->
        val v = when (metric) {
            ProgressMetric.HEAVIEST -> d.sets.maxOf { it.weightKg }
            ProgressMetric.EST_MAX -> d.bestMaxKg
            ProgressMetric.VOLUME -> d.volumeKg
            ProgressMetric.REPS -> d.sets.maxOf { it.reps }.toDouble()
        }
        v.takeIf { it > 0 }?.let { E1rmPoint(d.at, it) }
    }

    /**
     * Workouts that set a record: a new best estimated max (or, with no weight, more reps than ever before). The
     * first workout is never marked (there's nothing to beat yet).
     */
    fun recordWorkouts(days: List<ExerciseDay>): Set<Long> {
        val sorted = days.sortedBy { it.at }
        val weighted = sorted.any { d -> d.sets.any { it.weightKg > 0 } }
        var best = Double.NaN
        val out = mutableSetOf<Long>()
        sorted.forEach { d ->
            val v = if (weighted) d.bestMaxKg else d.sets.maxOf { it.reps }.toDouble()
            if (!best.isNaN() && v > best + 1e-9) out += d.workoutId
            if (best.isNaN() || v > best) best = v
        }
        return out
    }
}
