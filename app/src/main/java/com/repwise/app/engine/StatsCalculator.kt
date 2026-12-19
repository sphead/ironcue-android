package com.repwise.app.engine

import com.repwise.app.data.ExerciseEntity
import com.repwise.app.data.ProfileEntity
import com.repwise.app.data.SetWithDate
import com.repwise.app.data.WorkoutEntity
import com.repwise.app.model.Muscle
import kotlin.math.abs
import kotlin.math.floor

data class E1rmPoint(val timestamp: Long, val value: Double)

/** Linear trend of estimated 1RM, and when the next round number is reached at that pace. */
data class Forecast(
    val currentE1rm: Double,
    val kgPerWeek: Double,
    val milestone: Double?,
    val etaMillis: Long?,
    val flat: Boolean,
)

data class LiftChange(val exerciseId: Long, val name: String, val before: Double, val now: Double) {
    val pct: Double get() = if (before > 0) (now - before) / before * 100 else 0.0
}

data class WeeklyReview(
    val sessions: Int,
    val prevSessions: Int,
    val targetSessions: Int,
    val volumeKg: Double,
    val prevVolumeKg: Double,
    val liftChanges: List<LiftChange>,
    val undertrained: List<Muscle>,
    val bestSessionTitle: String?,
    val bestSessionAt: Long?,
    val focus: List<String>,
)

data class StatsState(
    val totalWorkouts: Int = 0,
    val workoutsThisWeek: Int = 0,
    val volumeThisWeekKg: Double = 0.0,
    val weeklySets: List<Pair<Muscle, Int>> = emptyList(),
    /** Sets per muscle in the week before this one (the 3D bodies' "Last week"). */
    val lastWeekSets: List<Pair<Muscle, Int>> = emptyList(),
    val weeklyTarget: Int = 12,
    val e1rmSeries: Map<Long, List<E1rmPoint>> = emptyMap(),
    val tracked: List<ExerciseEntity> = emptyList(),
    val forecasts: Map<Long, Forecast> = emptyMap(),
    val review: WeeklyReview? = null,
)

object StatsCalculator {
    private const val DAY_MS = 24 * 3_600_000L
    private const val WEEK_MS = 7 * DAY_MS

    fun compute(
        sets: List<SetWithDate>,
        exercises: List<ExerciseEntity>,
        workouts: List<WorkoutEntity>,
        profile: ProfileEntity?,
        now: Long = System.currentTimeMillis(),
    ): StatsState {
        val weekAgo = now - WEEK_MS
        val byId = exercises.associateBy { it.id }
        val recent = sets.filter { it.startedAt >= weekAgo }
        val target = ProgressionEngine.weeklyTarget(profile?.goal)

        val weekly = Muscle.entries.map { m -> m to recent.count { byId[it.set.exerciseId]?.muscle == m } }
        val before = sets.filter { it.startedAt >= weekAgo - WEEK_MS && it.startedAt < weekAgo }
        val lastWeek = Muscle.entries.map { m -> m to before.count { byId[it.set.exerciseId]?.muscle == m } }
        val series = sets.groupBy { it.set.exerciseId }
            .mapValues { (_, rows) ->
                rows.groupBy { it.set.workoutId }
                    .map { (_, r) ->
                        E1rmPoint(
                            r.first().startedAt,
                            r.maxOf { ProgressionEngine.e1rm(it.set.weightKg, it.set.reps, it.set.rir) },
                        )
                    }
                    .filter { it.value > 0 }
                    .sortedBy { it.timestamp }
                    .takeLast(20)
            }
            .filterValues { it.isNotEmpty() }

        return StatsState(
            totalWorkouts = workouts.size,
            workoutsThisWeek = workouts.count { it.startedAt >= weekAgo },
            volumeThisWeekKg = recent.sumOf { it.set.weightKg * it.set.reps },
            weeklySets = weekly,
            lastWeekSets = lastWeek,
            weeklyTarget = target,
            e1rmSeries = series,
            tracked = exercises.filter { it.id in series.keys }.sortedByDescending { series[it.id]?.size ?: 0 },
            forecasts = series.mapNotNull { (id, pts) -> forecast(pts, now)?.let { id to it } }.toMap(),
            review = weeklyReview(sets, exercises, workouts, profile, now),
        )
    }

    // ------------------------------------------------------------------ plateau forecast

    fun forecast(points: List<E1rmPoint>, now: Long = System.currentTimeMillis()): Forecast? {
        val pts = points.sortedBy { it.timestamp }.takeLast(8)
        if (pts.size < 3) return null
        val t0 = pts.first().timestamp
        val xs = pts.map { (it.timestamp - t0).toDouble() / DAY_MS }
        val ys = pts.map { it.value }
        if (xs.last() - xs.first() < 7.0) return null

        val mx = xs.average()
        val my = ys.average()
        val denom = xs.sumOf { (it - mx) * (it - mx) }
        if (denom == 0.0) return null
        val slopePerDay = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / denom
        val perWeek = slopePerDay * 7
        val current = pts.takeLast(3).maxOf { it.value }

        if (perWeek <= current * 0.002) return Forecast(current, perWeek, null, null, flat = true)

        // Next round number in the unit the user sees (e.g. 100 kg, or 225 lb).
        val shown = if (Units.lbs) current * Units.LB_PER_KG else current
        val step = if (Units.lbs) (if (shown < 135) 10.0 else 25.0) else if (current < 60) 5.0 else 10.0
        val milestoneShown = (floor(shown / step) + 1) * step
        val milestone = if (Units.lbs) milestoneShown * Units.KG_PER_LB else milestoneShown
        val days = (milestone - current) / slopePerDay
        val eta = if (days > 365) null else now + (days * DAY_MS).toLong()
        return Forecast(current, perWeek, milestone, eta, flat = false)
    }

    // ------------------------------------------------------------------ weekly review

    fun weeklyReview(
        sets: List<SetWithDate>,
        exercises: List<ExerciseEntity>,
        workouts: List<WorkoutEntity>,
        profile: ProfileEntity?,
        now: Long = System.currentTimeMillis(),
    ): WeeklyReview? {
        if (workouts.isEmpty()) return null
        val weekStart = now - WEEK_MS
        val prevStart = now - 2 * WEEK_MS
        val byId = exercises.associateBy { it.id }
        val thisWeek = sets.filter { it.startedAt >= weekStart }
        val prevWeek = sets.filter { it.startedAt in prevStart until weekStart }
        val before = sets.filter { it.startedAt < weekStart }

        fun vol(rows: List<SetWithDate>) = rows.sumOf { it.set.weightKg * it.set.reps }
        fun best(rows: List<SetWithDate>) = rows.maxOfOrNull { ProgressionEngine.e1rm(it.set.weightKg, it.set.reps, it.set.rir) } ?: 0.0

        val changes = thisWeek.groupBy { it.set.exerciseId }.mapNotNull { (id, rows) ->
            val prior = best(before.filter { it.set.exerciseId == id })
            val now1 = best(rows)
            // A week-to-week jump of more than double (or less than half) is a typo (e.g. 140 logged as 1,501.8): leave it out.
            if (prior > 0 && now1 > 0 && now1 / prior in 0.5..2.0) LiftChange(id, byId[id]?.name ?: tr("Exercise"), prior, now1) else null
        }.sortedByDescending { abs(it.pct) }.take(4)

        val target = ProgressionEngine.weeklyTarget(profile?.goal)
        val splitMuscles = profile?.let { p ->
            ProgressionEngine.dayOptions(p.daysPerWeek).flatMap { it.muscles }.distinct()
        } ?: emptyList()
        val undertrained = splitMuscles.filter { m ->
            thisWeek.count { byId[it.set.exerciseId]?.muscle == m } < target / 2
        }

        val weekWorkouts = workouts.filter { it.startedAt >= weekStart }
        val bestWorkout = weekWorkouts.maxByOrNull { w -> vol(thisWeek.filter { it.set.workoutId == w.id }) }
        val targetSessions = profile?.daysPerWeek ?: 3

        val focus = buildList {
            if (weekWorkouts.size < targetSessions) {
                add(tr("Aim for {0} sessions next week (you did {1}).", targetSessions, weekWorkouts.size))
            }
            if (undertrained.isNotEmpty()) {
                add(tr("Bring up {0}: the coach will add sets there.", undertrained.joinToString { it.label.lowercase() }))
            }
            changes.firstOrNull { it.pct < -3 }?.let {
                add(tr("{0} dipped. Check sleep and recovery; if something hurts, rest it and get it checked.", it.name))
            }
            if (isEmpty()) add(tr("Solid week. Keep the plan as is."))
        }.take(2)

        return WeeklyReview(
            sessions = weekWorkouts.size,
            prevSessions = workouts.count { it.startedAt in prevStart until weekStart },
            targetSessions = targetSessions,
            volumeKg = vol(thisWeek),
            prevVolumeKg = vol(prevWeek),
            liftChanges = changes,
            undertrained = undertrained,
            bestSessionTitle = bestWorkout?.title,
            bestSessionAt = bestWorkout?.startedAt,
            focus = focus,
        )
    }
}
