package com.repwise.app.engine

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrewRecapTest {
    private val z = ZoneId.of("America/Toronto")
    private fun at(d: Int, h: Int) = LocalDateTime.of(2026, 12, d, h, 0).atZone(z).toInstant().toEpochMilli()
    private val monday = LocalDate.of(2026, 12, 14)
    private val two = listOf(CrewRecap.Member("a", 2), CrewRecap.Member("b", null))

    @Test fun shownFromSundayEveningToTuesday() {
        assertNull(CrewRecap.week(at(20, 17), z))              // Sunday afternoon
        assertEquals(monday, CrewRecap.week(at(20, 18), z))
        assertEquals(monday, CrewRecap.week(at(21, 0), z))     // Monday looks back
        assertEquals(monday, CrewRecap.week(at(22, 23), z))
        assertNull(CrewRecap.week(at(23, 0), z))               // Wednesday
    }

    @Test fun fullBarWhenEveryoneHitTheirGoal() {
        val s = listOf(CrewRecap.Session("a", at(14, 9)), CrewRecap.Session("a", at(16, 9), "Squat"), CrewRecap.Session("b", at(15, 9)), CrewRecap.Session("b", at(20, 20)), CrewRecap.Session("b", at(21, 0)))
        val r = CrewRecap.make(s, two, 4, monday, 0, z)!!
        assertTrue(r.full); assertTrue(r.reached); assertEquals(4, r.total); assertEquals(1, r.streakWeeks)   // Monday's workout is next week's
        assertEquals("Squat", r.rows[0].record); assertNull(r.rows[1].record)
        val less = CrewRecap.make(s.drop(1), two, 4, monday, 0, z)!!
        assertFalse(less.full); assertFalse(less.reached); assertFalse(less.rows[0].hit); assertTrue(less.rows[1].hit)
    }

    @Test fun nothingToLookBackOn() {
        assertNull(CrewRecap.make(emptyList(), two, 4, monday, 0, z))
        val s = listOf(CrewRecap.Session("a", at(14, 9)))
        assertNull(CrewRecap.make(s, two.take(1), 4, monday, 0, z))
        assertNull(CrewRecap.make(s, two, 4, monday, at(21, 9), z))   // made after that week
    }
}
