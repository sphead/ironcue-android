package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrentExerciseTest {
    @Test fun staysOnYourChoiceThenMovesForward() {
        assertEquals(0, CurrentExercise.pick(listOf(0, 1, 2, 2), null))
        assertEquals(2, CurrentExercise.pick(listOf(0, 1, 2, 3), 2))
        assertEquals(3, CurrentExercise.pick(listOf(0, 1, 3), 2))
        assertEquals(0, CurrentExercise.pick(listOf(1, 0), 3))
        assertNull(CurrentExercise.pick(emptyList(), 1))
    }
}
