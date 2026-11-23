package com.repwise.app.engine

import com.repwise.app.data.ExerciseEntity
import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Same checks as iOS AdvancedChartsTests, on the same 8-week sample plan. */
class AdvancedChartsTest {
    private val day = 86_400_000L
    private val now = 1_795_000_000_000L

    private fun sampleSets(): List<LoggedSet> {
        // Session A (squat 60 kg start) on day 0 of each of 8 weeks, ending before now.
        val squat = SampleData.sessions[0][0]
        val first = now - 8 * 7 * day
        return (0 until 8).flatMap { w ->
            val start = first + (w * 7) * day + 18 * 3_600_000L
            SampleData.reps.mapIndexed { i, r -> LoggedSet(1L, 100L + w, SampleData.weight(squat, w), r, if (i == 2) 1 else 2, start) }
        }
    }

    @Test fun metricsAndRanges() {
        val sets = sampleSets()
        val all = AdvancedCharts.series(sets, 1L, ChartMetric.HEAVIEST, ChartRange.ALL, now)
        assertEquals(8, all.size)
        assertEquals(60.0, all.first().value, 0.0)
        assertTrue(AdvancedCharts.series(sets, 1L, ChartMetric.HEAVIEST, ChartRange.MONTH, now).size < all.size)
        assertEquals(60.0 * 23, AdvancedCharts.series(sets, 1L, ChartMetric.VOLUME, ChartRange.ALL, now).first().value, 0.0)
        assertEquals(8.0, AdvancedCharts.series(sets, 1L, ChartMetric.MOST_REPS, ChartRange.ALL, now).first().value, 0.0)
    }

    @Test fun repMaxesGoDown() {
        val rm = AdvancedCharts.repMaxes(sampleSets(), 1L, now)
        assertEquals(listOf(1, 3, 5, 8, 10), rm.map { it.reps })
        assertTrue(rm.zipWithNext().all { (a, b) -> a.kg > b.kg })
    }

    @Test fun weeklySetsAndCalendar() {
        val ex = listOf(ExerciseEntity(1L, "Back Squat", Muscle.QUADS, EquipType.BARBELL, true, 2.5))
        val weekly = AdvancedCharts.weeklySets(sampleSets(), ex, Muscle.QUADS, now = now)
        assertEquals(12, weekly.size)
        assertEquals(24.0, weekly.sumOf { it.value }, 0.0)
        val cal = AdvancedCharts.calendar(sampleSets(), now = now)
        assertEquals(16 * 7, cal.days.size)
        assertEquals(8, cal.days.count { it > 0 })
    }

    @Test fun sampleProgressionHasDeloads() {
        val squat = SampleData.sessions[0][0]
        assertTrue(SampleData.weight(squat, 3) < SampleData.weight(squat, 2))
        assertEquals(listOf(0, 2, 4), SampleData.dayOffsets(3))
    }
}
