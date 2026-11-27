package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class CoupleGoalsTest {
    private val zone = ZoneId.of("America/Toronto")
    private fun at(y: Int, m: Int, d: Int, h: Int = 18) = LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()
    // Thursday 26 Nov 2026
    private val now = at(2026, 11, 26, 20)

    @Test fun thisWeekCountsAndSameDays() {
        val s = listOf(
            PairSession("me", at(2026, 11, 23)), PairSession("her", at(2026, 11, 23)),   // Monday together
            PairSession("me", at(2026, 11, 25)), PairSession("her", at(2026, 11, 22)),   // her Sunday = last week
            PairSession("x", at(2026, 11, 24)),                                          // not us
        )
        val p = CoupleGoals.compute(s, "me", "her", 6, now, zone)
        assertEquals(2, p.mine); assertEquals(1, p.theirs); assertEquals(3, p.together)
        assertEquals(1, p.sameDays)
        assertTrue(!p.weekDone)
    }

    @Test fun streakCountsFullWeeksAndThisWeekOnceMet() {
        val s = mutableListOf<PairSession>()
        // Weeks of 9 Nov and 16 Nov: 4 sessions each (goal 4). Week of 2 Nov: 2 (miss).
        listOf(9, 10, 11, 12, 16, 17, 18, 19).forEach { s += PairSession(if (it % 2 == 0) "me" else "her", at(2026, 11, it)) }
        listOf(2, 3).forEach { s += PairSession("me", at(2026, 11, it)) }
        assertEquals(2, CoupleGoals.compute(s, "me", "her", 4, now, zone).streakWeeks)   // this week not met yet
        listOf(23, 24, 25, 26).forEach { s += PairSession("her", at(2026, 11, it, 7)) }
        assertEquals(3, CoupleGoals.compute(s, "me", "her", 4, now, zone).streakWeeks)
    }

    @Test fun streakStartsAtLink() {
        val s = listOf(9, 10, 16, 17).map { PairSession("me", at(2026, 11, it)) }
        assertEquals(2, CoupleGoals.compute(s, "me", "her", 2, now, zone).streakWeeks)
        assertEquals(1, CoupleGoals.compute(s, "me", "her", 2, now, zone, linkedAt = at(2026, 11, 16)).streakWeeks)
    }

    @Test fun monthlyChallenge() {
        val s = listOf(PairSession("me", at(2026, 10, 31)), PairSession("me", at(2026, 11, 1)), PairSession("her", at(2026, 11, 20)))
        val p = CoupleGoals.compute(s, "me", "her", 6, now, zone)
        assertEquals(2, p.monthTogether)
        assertEquals(26, p.monthTarget) // 6 × 30/7 weeks, rounded up
    }
}
