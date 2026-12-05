package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstWeekTest {
    private val day = FirstWeek.DAY_MS
    private val t0 = 1_800_000_000_000L

    @Test fun newPeopleStartOnTheirFirstWorkoutOrNow() {
        assertEquals(t0, FirstWeek.startFor(emptyList(), t0, null))
        assertEquals(t0 - day, FirstWeek.startFor(emptyList(), t0, t0 - day))
        assertEquals(t0 - 2 * day, FirstWeek.startFor(listOf(t0 - day, t0 - 2 * day), t0, null))
    }

    @Test fun peopleWithOlderWorkoutsDontGetIt() {
        assertNull(FirstWeek.startFor(listOf(t0 - 8 * day), t0, null))
    }

    @Test fun countsWorkoutsInsideTheWeek() {
        val s = FirstWeek.state(t0, listOf(t0 + 1000, t0 + day, t0 + 8 * day), t0 + 2 * day)!!
        assertEquals(2, s.done)
        assertEquals(FirstWeek.Phase.ACTIVE, s.phase)
        assertEquals(5, s.daysLeft)
    }

    @Test fun lastDayAndDaysLeftRoundUp() {
        assertEquals(7, FirstWeek.state(t0, emptyList(), t0)!!.daysLeft)
        assertEquals(1, FirstWeek.state(t0, emptyList(), t0 + 7 * day - 1)!!.daysLeft)
    }

    @Test fun doneAfterThreeThenGoesAway() {
        val starts = listOf(t0, t0 + day, t0 + 2 * day, t0 + 3 * day)
        val s = FirstWeek.state(t0, starts, t0 + 2 * day + 10)!!
        assertEquals(FirstWeek.Phase.DONE, s.phase)
        assertEquals(3, s.done)
        assertEquals(t0 + 2 * day, s.finishedAt)
        assertNull(FirstWeek.state(t0, starts, t0 + 6 * day))
    }

    @Test fun weekOverWithoutThreeHides() {
        assertNull(FirstWeek.state(t0, listOf(t0, t0 + day), t0 + 7 * day))
        assertTrue(FirstWeek.state(t0, listOf(t0, t0 + day), t0 + 7 * day - 1) != null)
    }
}
