package com.repwise.app.engine

import com.repwise.app.data.ExerciseEntity
import com.repwise.app.model.Muscle
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Pro "Advanced charts": the numbers behind the chart picker, rep-max table, weekly sets per muscle
 * and the training calendar. Same rules as iOS AdvancedCharts.swift. The basic estimated-max chart stays free.
 */
enum class ChartMetric {
    ESTIMATED_MAX, HEAVIEST, MOST_REPS, VOLUME;

    val label: String get() = when (this) {
        ESTIMATED_MAX -> tr("Est. max")
        HEAVIEST -> tr("Heaviest")
        MOST_REPS -> tr("Most reps")
        VOLUME -> tr("Volume")
    }

    /** Whether the values are weights (shown in kg/lb) or plain counts. */
    val isWeight: Boolean get() = this != MOST_REPS
}

enum class ChartRange(val days: Int?) {
    MONTH(30), QUARTER(91), YEAR(365), ALL(null);

    val label: String get() = when (this) {
        MONTH -> tr("1M")
        QUARTER -> tr("3M")
        YEAR -> tr("1Y")
        ALL -> tr("All")
    }
}

data class ChartPoint(val timestamp: Long, val value: Double)

data class RepMax(val reps: Int, val kg: Double)

data class TrainingCalendar(val firstDay: LocalDate, val days: List<Int>)

object AdvancedCharts {
    private const val DAY_MS = 86_400_000L

    /** One point per session of the exercise, oldest first, inside the range. */
    fun series(sets: List<LoggedSet>, exerciseId: Long, metric: ChartMetric, range: ChartRange, now: Long): List<ChartPoint> {
        val from = range.days?.let { now - it * DAY_MS } ?: Long.MIN_VALUE
        return sets.filter { it.exerciseId == exerciseId && it.startedAt >= from }
            .groupBy { it.workoutId }.values
            .mapNotNull { r ->
                val v = when (metric) {
                    ChartMetric.ESTIMATED_MAX -> r.maxOf { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) }
                    ChartMetric.HEAVIEST -> r.maxOf { it.weightKg }
                    ChartMetric.MOST_REPS -> r.maxOf { it.reps }.toDouble()
                    ChartMetric.VOLUME -> r.sumOf { it.weightKg * it.reps }
                }
                if (v > 0) ChartPoint(r[0].startedAt, v) else null
            }
            .sortedBy { it.timestamp }
    }

    /** Estimated 1, 3, 5, 8 and 10-rep maxes from the best estimated max of the last 90 days (all time if none). */
    fun repMaxes(sets: List<LoggedSet>, exerciseId: Long, now: Long): List<RepMax> {
        val rows = sets.filter { it.exerciseId == exerciseId && it.weightKg > 0 }
        val recent = rows.filter { it.startedAt >= now - 90 * DAY_MS }
        val best = (recent.ifEmpty { rows }).maxOfOrNull { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) } ?: 0.0
        if (best <= 0) return emptyList()
        return listOf(1, 3, 5, 8, 10).map { n -> RepMax(n, if (n == 1) best else best / (1 + n / 30.0)) }
    }

    /** Completed sets per week for one muscle, `weeks` weeks ending now (oldest first). Timestamp = week start. */
    fun weeklySets(sets: List<LoggedSet>, exercises: List<ExerciseEntity>, muscle: Muscle, weeks: Int = 12, now: Long): List<ChartPoint> {
        val ids = exercises.filter { it.muscle == muscle }.map { it.id }.toSet()
        val start = now - weeks * 7 * DAY_MS
        val counts = IntArray(weeks)
        sets.filter { it.exerciseId in ids && it.startedAt >= start && it.startedAt < now }.forEach {
            val i = ((it.startedAt - start) / (7 * DAY_MS)).toInt()
            if (i in 0 until weeks) counts[i]++
        }
        return counts.mapIndexed { i, c -> ChartPoint(start + i * 7 * DAY_MS, c.toDouble()) }
    }

    /**
     * Training calendar: `weeks` columns of Monday–Sunday, ending with the current week.
     * Each value is the number of workouts that day; -1 marks days after today.
     */
    fun calendar(sets: List<LoggedSet>, weeks: Int = 16, now: Long, zone: ZoneId = ZoneId.systemDefault()): TrainingCalendar {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val first = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks((weeks - 1).toLong())
        val perDay = HashMap<Int, MutableSet<Long>>()
        sets.forEach {
            val d = Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()
            val i = ChronoUnit.DAYS.between(first, d).toInt()
            if (i in 0 until weeks * 7) perDay.getOrPut(i) { mutableSetOf() }.add(it.workoutId)
        }
        val todayIndex = ChronoUnit.DAYS.between(first, today).toInt()
        return TrainingCalendar(first, (0 until weeks * 7).map { i -> if (i > todayIndex) -1 else perDay[i]?.size ?: 0 })
    }
}
