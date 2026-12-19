package com.repwise.app.engine

import org.junit.Assert.assertTrue
import org.junit.Test

class InSessionTest {
    private fun next(kg: Double, reps: Int, rir: Int?, planned: Double = kg, finding: Boolean = false) =
        InSession.nextWeight(kg, reps, rir, targetReps = 8, targetRir = 2, plannedKg = planned, step = 2.5, finding = finding)

    @Test
    fun asPlannedKeepsTheWeight() {
        assertTrue(next(60.0, 8, 2) == null)
        assertTrue(next(60.0, 8, null) == null)
    }

    @Test
    fun tooHeavyLowersTheRest() {
        // 5 reps with nothing left at 60 → about 50
        val n = next(60.0, 5, 0)!!
        assertTrue(n < 60.0 && n >= 45.0)
        assertTrue(n % 2.5 == 0.0)
        // Couldn't do a single rep: drop by the maximum
        assertTrue(next(60.0, 0, 0) == 45.0)
    }

    @Test
    fun tooEasyRaisesButNotTooFast() {
        // 8 reps with 5+ left: capped at +10% normally…
        val n = next(60.0, 8, 5)!!
        assertTrue(n > 60.0 && n <= 66.0)
        // …and up to +30% on a "find your weight" set
        val f = next(40.0, 8, 5, finding = true)!!
        assertTrue(f == 47.5)
    }

    @Test
    fun noChangeForLessThanOneStep() {
        assertTrue(next(60.0, 9, 2) == null) // one extra rep ≈ +2 kg < 2.5 step
    }

    @Test
    fun bodyweightIsLeftAlone() {
        assertTrue(next(0.0, 3, 0, planned = 0.0) == null)
    }

    @Test
    fun youWentHeavierThanSuggestedAndItWentWell() {
        // Coach said 50, you did 60 for all 8 with 2 left: the next sets are at least 60 (never back to 55).
        val n = next(60.0, 8, 2, planned = 50.0)!!
        assertTrue("got $n", n >= 60.0 && n <= 66.0)
        assertTrue(InSession.why(n, 60.0, false) == InSession.Why.SAME_AS_YOURS || InSession.why(n, 60.0, false) == InSession.Why.HIGHER)
        // Even easier: up from 60, not from 50.
        val e = next(60.0, 10, 4, planned = 50.0)!!
        assertTrue("got $e", e > 60.0 && e <= 66.0)
        assertTrue(InSession.why(e, 60.0, false) == InSession.Why.HIGHER)
    }

    @Test
    fun yourWeightWinsEvenWhenItWasHard() {
        // Coach said 50, you did 60 but only 5 reps with nothing left: the next sets stay at YOUR 60, not the coach's 50.
        assertTrue(next(60.0, 5, 0, planned = 50.0) == 60.0)
        // You went lighter than the coach (40 vs 50) and did fewer reps: stays at 40.
        assertTrue(next(40.0, 5, 0, planned = 50.0) == 40.0)
        // Same weight as the coach: the coach may still lower it when it was hard.
        val n = next(60.0, 5, 0)!!
        assertTrue(n < 60.0 && InSession.why(n, 60.0, false) == InSession.Why.LOWER)
        // A set with no reps at all still lowers.
        assertTrue(next(60.0, 0, 0, planned = 50.0) == 37.5)
    }
}
