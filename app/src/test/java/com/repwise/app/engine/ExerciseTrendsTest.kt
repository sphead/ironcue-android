package com.repwise.app.engine

import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseTrendsTest {
    private fun s(ex: Long, w: Long, kg: Double, reps: Int, t: Long) = LoggedSet(ex, w, kg, reps, 2, t)

    @Test fun topsPerWorkoutOldestFirst_andBestLastSet() {
        val sets = listOf(
            s(1, 10, 30.0, 10, 1000), s(1, 10, 32.5, 8, 1001),
            s(1, 11, 32.5, 10, 2000), s(1, 11, 32.5, 9, 2001),
            s(2, 11, 0.0, 12, 2000), s(2, 11, 0.0, 15, 2001),
        )
        val t = ExerciseTrends.compute(sets)
        assertEquals(listOf(32.5, 32.5), t[1]!!.tops)
        assertEquals(10, t[1]!!.last.reps)
        assertEquals(2, t[1]!!.workouts)
        assertEquals(listOf(15.0), t[2]!!.tops)
    }

    @Test fun keepsOnlyRecent_andOftenNeedsTwoWorkouts() {
        val sets = (1..9).map { i -> s(1, i.toLong(), i.toDouble(), 8, i * 1000L) } + s(2, 1, 10.0, 8, 1000)
        val t = ExerciseTrends.compute(sets, keep = 6)
        assertEquals(listOf(4.0, 5.0, 6.0, 7.0, 8.0, 9.0), t[1]!!.tops)
        assertEquals(listOf(1L), ExerciseTrends.often(t))
    }

    @Test fun muscleTabs() {
        assertTrue(MuscleTab.ARMS.matches(Muscle.BICEPS))
        assertTrue(MuscleTab.LEGS.matches(Muscle.GLUTES))
        assertFalse(MuscleTab.CHEST.matches(Muscle.BACK))
        assertTrue(MuscleTab.ALL.matches(Muscle.CORE))
        assertEquals(MuscleTab.ARMS, MuscleTab.of(Muscle.TRICEPS))
    }
}

class ExerciseProgressTest {
    private fun day(w: Long, t: Long, vararg s: Pair<Double, Int>) = ExerciseDay(w, t, s.map { LoggedSet(1, w, it.first, it.second, 2, t) })

    @Test fun seriesAndRecords() {
        val days = listOf(day(1, 1, 30.0 to 10), day(2, 2, 32.5 to 8), day(3, 3, 30.0 to 8), day(4, 4, 32.5 to 10))
        assertEquals(listOf(30.0, 32.5, 30.0, 32.5), ExerciseProgress.series(days, ProgressMetric.HEAVIEST).map { it.value })
        assertEquals(listOf(300.0, 260.0, 240.0, 325.0), ExerciseProgress.series(days, ProgressMetric.VOLUME).map { it.value })
        assertEquals(setOf(2L, 4L), ExerciseProgress.recordWorkouts(days))
    }

    @Test fun repsOnlyRecords() {
        val days = listOf(day(1, 1, 0.0 to 10), day(2, 2, 0.0 to 12), day(3, 3, 0.0 to 12))
        assertEquals(setOf(2L), ExerciseProgress.recordWorkouts(days))
        assertEquals(emptyList<Double>(), ExerciseProgress.series(days, ProgressMetric.HEAVIEST).map { it.value })
        assertEquals(listOf(10.0, 12.0, 12.0), ExerciseProgress.series(days, ProgressMetric.REPS).map { it.value })
    }
}
