package com.repwise.app.engine

import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Same checks as iOS WeekSummaryTests. */
class WeekSummaryTest {
    private val day = 86_400_000L
    private val utc = ZoneOffset.UTC
    // Thursday 2026-11-26 12:00 UTC
    private val now = LocalDateTime.of(2026, 11, 26, 12, 0).toInstant(utc).toEpochMilli()
    private val muscles = mapOf(1L to Muscle.CHEST, 2L to Muscle.BACK, 3L to Muscle.QUADS, 4L to Muscle.BICEPS, 5L to Muscle.CORE)

    private fun sets(ex: Long, n: Int, workout: Long, at: Long) = List(n) { LoggedSet(ex, workout, 50.0, 8, 2, at) }

    @Test fun balanceGroupsAndFlagsLaggingLegs() {
        val s = sets(1, 10, 1, now - day) + sets(2, 10, 1, now - day) + sets(4, 6, 2, now - 2 * day) + sets(3, 1, 2, now - 2 * day) +
            sets(3, 20, 9, now - 20 * day)   // outside 7 days
        val b = MuscleBalance.compute(s, muscles, 7, now)
        assertEquals(27, b.total)
        assertEquals(MuscleGroup.CHEST, b.slices.first().group)
        assertEquals(1.0, b.slices.sumOf { it.share }, 1e-9)
        assertEquals(MuscleGroup.LEGS, b.lagging)
        assertTrue(b.headline!!.contains("4%"))
        // Over 30 days the legs work shows up and nothing lags badly enough to flag.
        assertEquals(MuscleGroup.LEGS, MuscleBalance.compute(s, muscles, 30, now).slices.first().group)
    }

    @Test fun smallSamplesDontNag() {
        val b = MuscleBalance.compute(sets(1, 5, 1, now - day), muscles, 7, now)
        assertNull(b.lagging)
        assertNull(MuscleBalance.compute(emptyList(), muscles, 7, now).headline)
    }

    @Test fun weekGoalCountsWorkoutsSinceMonday() {
        val monday = LocalDateTime.of(2026, 11, 23, 0, 0).toInstant(utc).toEpochMilli()
        val s = sets(1, 4, 1, monday + 3_600_000) + sets(2, 3, 2, now - 3_600_000) + sets(1, 9, 3, monday - 3_600_000)
        val g = WeekGoal.compute(s, 4, now, utc)
        assertEquals(2, g.workouts); assertEquals(4, g.target); assertEquals(7, g.sets)
        assertEquals(0.5, g.progress.toDouble(), 0.0)
        assertTrue(WeekGoal.compute(s, 2, now, utc).done)
    }

    @Test fun programWeightsFollowTheirReps() {
        assertEquals(100.0, Routines.weightForReps(100.0, 8, 8, 2.5)!!, 0.0)
        assertEquals(115.0, Routines.weightForReps(100.0, 10, 5, 2.5)!!, 0.0)   // fewer reps → heavier
        assertEquals(82.5, Routines.weightForReps(100.0, 5, 12, 2.5)!!, 0.0)    // more reps → lighter
        assertNull(Routines.weightForReps(null, 8, 5, 2.5))
    }

    @Test fun freeAccountsKeepThreePrograms() {
        assertTrue(Routines.canCreate(2, pro = false))
        assertTrue(!Routines.canCreate(3, pro = false))
        assertTrue(Routines.canCreate(10, pro = true))
    }

    @Test fun csvDefusesSpreadsheetFormulas() {
        assertEquals("'=HYPERLINK(1)", CsvExport.esc("=HYPERLINK(1)"))
        assertEquals("\"'+1,2\"", CsvExport.esc("+1,2"))
        assertEquals("Bench press", CsvExport.esc("Bench press"))
    }
}
