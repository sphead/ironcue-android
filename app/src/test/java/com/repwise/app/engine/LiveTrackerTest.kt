package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveTrackerTest {
    private val plan = listOf("Bench press" to 3, "Barbell row" to 3)
    private fun set(at: Long, ex: String, n: Int, kg: Double = 80.0, reps: Int = 5) = LiveMark("set", "p", "Priya", at, ex, n, kg, reps)

    @Test
    fun aSetAfterARestEndsTheRest() {
        val ev = listOf(set(1_000, "Bench press", 1), LiveMark("rest", "p", "Priya", 2_000, seconds = 120), set(30_000, "Bench press", 2))
        val p = LiveTracker.progress(ev, "p", "Partner", plan, now = 40_000)
        assertNull(p.restLeft)  // she logged the next set, so she isn't resting
        assertEquals("Bench press", p.current)
        assertEquals(2, p.currentDone)
        assertEquals(3, p.currentOf)
    }

    @Test
    fun restingCountsDownAndShowsTheExercise() {
        val ev = listOf(set(1_000, "Bench press", 1), LiveMark("rest", "p", "Priya", 2_000, seconds = 90))
        val p = LiveTracker.progress(ev, "p", "Partner", plan, now = 32_000)
        assertEquals(60, p.restLeft)
        assertEquals("Bench press", p.current)
        assertEquals(LiveSetDone(1, 80.0, 5), p.last)
    }

    @Test
    fun listsEveryExerciseWithWhatsDoneAndUndoes() {
        val ev = listOf(
            set(1, "Bench press", 1), set(2, "Bench press", 2), set(3, "Bench press", 3),
            set(4, "Barbell row", 1, 60.0, 8), set(5, "Dips", 1, 0.0, 12),
            LiveMark("unset", "p", "Priya", 6, "Dips", 1), set(7, "Barbell row", 2, 60.0, 8),
            LiveMark("set", "me", "Me", 8, "Bench press", 1, 100.0, 5),
        )
        val p = LiveTracker.progress(ev, "p", "Partner", plan, now = 10)
        assertEquals(listOf("Bench press", "Barbell row", "Dips"), p.exercises.map { it.name })
        assertTrue(p.exercises[0].complete)
        assertEquals(listOf(1, 2), p.exercises[1].done.map { it.set })
        assertEquals(0, p.exercises[2].done.size)
        assertEquals(5, p.setsDone)
        assertEquals("Barbell row", p.current)
        assertEquals(2, p.currentDone)
    }

    @Test
    fun beforeAnySetTheyreOnTheFirstPlannedExercise() {
        val p = LiveTracker.progress(emptyList(), "p", "Partner", plan, now = 0)
        assertEquals("Bench press", p.current)
        assertEquals(0, p.currentDone)
        assertEquals("Partner", p.name)
    }
}
