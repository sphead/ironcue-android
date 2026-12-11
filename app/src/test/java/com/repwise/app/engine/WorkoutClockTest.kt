package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutClockTest {
    @Test fun clock() {
        assertTrue(!WorkoutClock.started(anyLogged = false, startTapped = false))
        assertTrue(WorkoutClock.started(anyLogged = true, startTapped = false))
        assertTrue(WorkoutClock.started(anyLogged = false, startTapped = true))
        // Planned for 6 minutes, first set logged at 10:06 → clock from 10:05.
        val created = 1_000_000L
        assertEquals(created + 5 * 60_000L, WorkoutClock.startFor(created + 6 * 60_000L, created))
        // First set logged 20 s after creating: clock from creation.
        assertEquals(created, WorkoutClock.startFor(created + 20_000L, created))
    }
}
