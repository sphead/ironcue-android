package com.repwise.app.engine

import com.repwise.app.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RestRulesTest {
    private fun sl(o: Int, i: Int, g: Int? = null, drop: Boolean = false, done: Boolean = false) = RestRules.Slot(o, i, g, drop, done)

    @Test fun restByExercise() {
        assertEquals(180, RestRules.seconds("Back Squat", true, Pattern.SQUAT, false, 8))
        assertEquals(210, RestRules.seconds("Back Squat", true, Pattern.SQUAT, false, 3))
        assertEquals(120, RestRules.seconds("Leg Press", true, Pattern.SQUAT, false, 10))
        assertEquals(75, RestRules.seconds("Dumbbell Curl", false, Pattern.CURL, false, 10))
        assertEquals(60, RestRules.seconds("Dumbbell Curl", false, Pattern.CURL, false, 15))
        assertEquals(50, RestRules.seconds("Dead Bug", false, Pattern.CORE_STABILITY, true, 10))
        assertEquals(45, RestRules.seconds("Dead Bug", false, Pattern.CORE_STABILITY, true, 20))
        // Your own time wins, within limits.
        assertEquals(95, RestRules.seconds("Back Squat", true, Pattern.SQUAT, false, 5, override = 95))
        assertEquals(RestRules.MAX, RestRules.seconds("Back Squat", true, Pattern.SQUAT, false, 5, override = 9999))
        assertEquals(RestRules.MIN, RestRules.seconds("Back Squat", true, Pattern.SQUAT, false, 5, override = 1))
    }

    @Test fun normalSetsRest() {
        val sets = listOf(sl(0, 0, done = true), sl(0, 1))
        assertEquals(90, RestRules.restAfter(sets[0], sets, 90))
    }

    @Test fun supersetRestsAfterTheRound() {
        // A1: 3 sets, A2: 3 sets.
        var sets = listOf(sl(0, 0, 1, done = true), sl(0, 1, 1), sl(0, 2, 1), sl(1, 0, 1), sl(1, 1, 1), sl(1, 2, 1))
        assertEquals(0, RestRules.restAfter(sets[0], sets, 60))          // A1 set 1 → straight to A2
        sets = sets.map { if (it.order == 1 && it.index == 0) it.copy(completed = true) else it }
        assertEquals(60, RestRules.restAfter(sets[3], sets, 60))         // A2 set 1 → rest
        // Circuit of 3: rest only after the third.
        val c = listOf(sl(0, 0, 2, done = true), sl(1, 0, 2), sl(2, 0, 2))
        assertEquals(0, RestRules.restAfter(c[0], c, 60))
        val c2 = c.map { if (it.order == 1) it.copy(completed = true) else it }
        assertEquals(0, RestRules.restAfter(c2[1], c2, 60))
        val c3 = c2.map { it.copy(completed = true) }
        assertEquals(60, RestRules.restAfter(c3[2], c3, 60))
        // A lone "superset" (partner removed) rests normally.
        val lone = listOf(sl(0, 0, 3, done = true), sl(0, 1, 3))
        assertEquals(60, RestRules.restAfter(lone[0], lone, 60))
    }

    @Test fun dropSetsNoRestBetween() {
        val sets = listOf(sl(0, 0, done = true), sl(0, 1, drop = true), sl(0, 2, drop = true), sl(0, 3))
        assertEquals(0, RestRules.restAfter(sets[0], sets, 75))
        val s2 = sets.mapIndexed { i, s -> if (i <= 1) s.copy(completed = true) else s }
        assertEquals(0, RestRules.restAfter(s2[1], s2, 75))
        val s3 = s2.mapIndexed { i, s -> if (i <= 2) s.copy(completed = true) else s }
        assertEquals(75, RestRules.restAfter(s3[2], s3, 75))             // after the last drop
        // Drop inside a superset: after the last drop, go to the partner.
        val ss = listOf(sl(0, 0, 1, done = true), sl(0, 1, 1, drop = true, done = true), sl(0, 2, 1), sl(1, 0, 1), sl(1, 1, 1))
        assertEquals(0, RestRules.restAfter(ss[1], ss, 60))
    }

    @Test fun dropWeightAndWhere() {
        assertEquals(40.0, RestRules.dropWeight(50.0), 0.001)
        assertEquals(17.5, RestRules.dropWeight(22.5), 0.001)
        assertEquals(2.5, RestRules.dropWeight(2.5 + 0.5), 0.001)
        assertEquals(0.0, RestRules.dropWeight(0.0), 0.001)
        assertTrue(RestRules.dropAllowed("Dumbbell Curl", false, false))
        assertTrue(RestRules.dropAllowed("Leg Press", true, true))
        assertTrue(!RestRules.dropAllowed("Back Squat", true, false))
        assertTrue(!RestRules.dropAllowed("Goblet Squat", true, false))
    }

    @Test fun supersetLabels() {
        val l = RestRules.labels(listOf(0 to null, 1 to 5, 2 to 5, 3 to null, 4 to 9, 5 to 9, 6 to 9, 7 to 11))
        assertEquals(mapOf(1 to "A1", 2 to "A2", 4 to "B1", 5 to "B2", 6 to "B3"), l)
    }
}
