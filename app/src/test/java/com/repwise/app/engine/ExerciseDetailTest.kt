package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseDetailTest {
    private val day = 86_400_000L
    private fun s(w: Long, kg: Double, reps: Int, ex: Long = 1) = LoggedSet(ex, w, kg, reps, null, w * day)

    @Test
    fun sessionsRecordsAndTrend() {
        val sets = listOf(
            s(1, 60.0, 10), s(1, 60.0, 8),
            s(2, 70.0, 5), s(2, 65.0, 8),
            s(3, 80.0, 3), s(3, 50.0, 12),
            s(3, 100.0, 5, ex = 2), // another exercise
        )
        val st = ExerciseDetail.compute(sets, 1)
        assertTrue(st.sessions.size == 3)
        assertTrue(st.sessions.first().workoutId == 3L) // newest first
        assertTrue(st.totalSets == 6)
        assertTrue(st.heaviest?.weightKg == 80.0)
        assertTrue(st.mostReps?.reps == 12)
        assertTrue(st.maxSeries.map { it.timestamp } == listOf(day, 2 * day, 3 * day)) // oldest first
        // 80 × 3 → 88 kg estimated max is the best
        assertEquals(88.0, st.bestMaxKg, 0.01)
        val recs = st.repRecords.associate { it.reps to it.weightKg }
        assertTrue(recs == mapOf(3 to 80.0, 5 to 70.0, 8 to 65.0, 10 to 60.0, 12 to 50.0))
        assertEquals(60.0 * 18 + 70 * 5 + 65 * 8 + 80 * 3 + 50 * 12, st.totalVolumeKg, 0.01)
    }

    @Test
    fun bodyweightOnly() {
        val st = ExerciseDetail.compute(listOf(s(1, 0.0, 12), s(2, 0.0, 15)), 1)
        assertTrue(st.bodyweightOnly)
        assertTrue(st.maxSeries.isEmpty())
        assertTrue(st.mostReps?.reps == 15)
        assertTrue(st.repRecords.isEmpty())
    }

    @Test
    fun windowKeepsRecentPoints() {
        val pts = listOf(E1rmPoint(1 * day, 1.0), E1rmPoint(50 * day, 2.0), E1rmPoint(95 * day, 3.0))
        assertTrue(ExerciseDetail.window(pts, 100 * day, 30).size == 1)
        assertTrue(ExerciseDetail.window(pts, 100 * day, null).size == 3)
    }
}
