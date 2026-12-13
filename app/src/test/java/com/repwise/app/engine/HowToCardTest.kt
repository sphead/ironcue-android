package com.repwise.app.engine

import com.repwise.app.model.Experience
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Same checks as iOS HowToCardTests. */
class HowToCardTest {
    @Test fun countsWorkoutsNotSetsAndSkipsTheCurrentOne() {
        val c = HowToCard.counts(listOf(1L to 10L, 1L to 10L, 1L to 11L, 2L to 11L, 1L to 99L), excludingWorkout = 99L)
        assertEquals(2, c[1L])
        assertEquals(1, c[2L])
        assertTrue("never done", c[3L] == null)
    }

    @Test fun beginnersSeeItThreeTimesOthersOnlyTheFirst() {
        assertTrue("b0", HowToCard.show(Experience.BEGINNER, 0))
        assertTrue("b2", HowToCard.show(Experience.BEGINNER, 2))
        assertTrue("b3", !HowToCard.show(Experience.BEGINNER, 3))
        assertTrue("i0", HowToCard.show(Experience.INTERMEDIATE, 0))
        assertTrue("i1", !HowToCard.show(Experience.INTERMEDIATE, 1))
        assertTrue("a1", !HowToCard.show(Experience.ADVANCED, 1))
        assertTrue("n0", HowToCard.show(null, 0))
    }
}
