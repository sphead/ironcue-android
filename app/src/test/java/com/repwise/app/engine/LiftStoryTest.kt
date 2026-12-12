package com.repwise.app.engine

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LiftStoryTest {
    private val zone = ZoneId.of("UTC")
    private fun at(y: Int, m: Int, d: Int) = ZonedDateTime.of(y, m, d, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    private fun s(w: Long, kg: Double, reps: Int, t: Long, ex: Long = 1) = LoggedSet(ex, w, kg, reps, null, t)

    @Test fun storyPicksBestSetRepsWorkoutAndMonths() {
        val sets = listOf(
            s(1, 80.0, 5, at(2026, 10, 3)), s(1, 80.0, 5, at(2026, 10, 3)),
            s(2, 90.0, 5, at(2026, 12, 1)), s(2, 60.0, 12, at(2026, 12, 1)),
            s(3, 100.0, 1, at(2026, 11, 5)),
            s(4, 200.0, 5, at(2026, 12, 2), ex = 2),   // other exercise
            s(5, 0.0, 0, at(2026, 12, 3)),             // empty set ignored
        )
        val st = LiftStories.of(sets, 1, at(2026, 12, 10), months = 3, zone = zone)!!
        assertTrue("best is 90×5 (e1rm 105) over 100×1", st.bestWeightKg == 90.0 && st.bestReps == 5)
        assertTrue(st.mostReps == 12 && st.mostRepsWeightKg == 60.0)
        assertTrue("workout 2: 450 + 720", st.bestWorkoutKg == 1170.0)
        assertTrue(st.monthly.size == 3)
        assertTrue("Oct, Nov, Dec", st.monthly[0] > 0 && st.monthly[1] > 0 && st.monthly[2] > st.monthly[0])
    }

    @Test fun noSetsNoStory() {
        assertTrue(LiftStories.of(emptyList(), 1, at(2026, 12, 10), zone = zone) == null)
        assertTrue(LiftStories.of(listOf(s(1, 50.0, 5, at(2026, 12, 1), ex = 2)), 1, at(2026, 12, 10), zone = zone) == null)
    }

    @Test fun bodyweightOnlyHasNoBestSet() {
        val st = LiftStories.of(listOf(s(1, 0.0, 15, at(2026, 12, 1))), 1, at(2026, 12, 10), zone = zone)!!
        assertTrue(st.bestWeightKg == null && st.mostReps == 15 && st.monthly.all { it == 0.0 })
    }
}
