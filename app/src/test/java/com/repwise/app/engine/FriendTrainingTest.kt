package com.repwise.app.engine

import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendTrainingTest {
    private val plan = listOf("Bench Press", "Barbell Row", "Overhead Press", "Lat Pulldown")
    private fun m(type: String, ex: String?, user: String = "h", index: Int? = null) = FriendTraining.Mark(type, user, ex, index)

    @Test fun hostIndex_fromLatestHostEvent() {
        assertEquals(0, FriendTraining.hostIndex(plan, emptyList(), "h"))
        assertEquals(1, FriendTraining.hostIndex(plan, listOf(m("set", "Bench Press"), m("set", "barbell row")), "h"))
        assertEquals(2, FriendTraining.hostIndex(plan, listOf(m("set", "Barbell Row"), m("exercise", "Overhead Press", index = 2)), "h"))
        assertEquals(3, FriendTraining.hostIndex(plan, listOf(m("exercise", "Swapped Thing", index = 3)), "h"))
        assertTrue("a guest's sets don't move the host", FriendTraining.hostIndex(plan, listOf(m("set", "Barbell Row"), m("set", "Lat Pulldown", user = "guest")), "h") == 1)
    }

    @Test fun joinOrder_halfwayPutsMissedAtTheEnd() {
        assertEquals(listOf("Overhead Press", "Lat Pulldown", "Bench Press", "Barbell Row") to 2, FriendTraining.joinOrder(plan, 2, fromStart = false))
        assertEquals(plan to 0, FriendTraining.joinOrder(plan, 2, fromStart = true))
        assertEquals(plan to 0, FriendTraining.joinOrder(plan, 0, fromStart = false))
        assertEquals(plan to 0, FriendTraining.joinOrder(plan, 9, fromStart = false))
    }

    @Test fun recoveryOverlap_bigMusclesOnly() {
        assertEquals(listOf(Muscle.CHEST, Muscle.TRICEPS),
            FriendTraining.recoveryOverlap(setOf(Muscle.CHEST, Muscle.TRICEPS, Muscle.CORE), setOf(Muscle.TRICEPS, Muscle.CHEST, Muscle.CORE, Muscle.QUADS)))
        assertTrue(FriendTraining.recoveryOverlap(setOf(Muscle.QUADS), setOf(Muscle.CHEST)).isEmpty())
    }

    @Test fun prompt_whenTheyMoveOnOrSkip() {
        assertNull(FriendTraining.prompt(m("exercise", "Barbell Row"), "h", "Priya", mine = "Barbell Row"))
        assertTrue(FriendTraining.prompt(m("exercise", "Barbell Row"), "h", "Priya", mine = "Bench Press")!!.contains("Priya"))
        assertTrue(FriendTraining.prompt(m("skip", "Dips"), "h", "Priya", mine = null)!!.contains("Dips"))
        assertNull(FriendTraining.prompt(m("exercise", "Barbell Row", user = "x"), "h", "Priya", mine = null))
        assertNull(FriendTraining.prompt(m("set", "Barbell Row"), "h", "Priya", mine = null))
    }
}
