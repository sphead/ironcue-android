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

class CrewGoalsTest {
    private val zone = java.time.ZoneId.of("America/Toronto")
    private fun at(date: String, hour: Int = 18) = java.time.LocalDate.parse(date).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @org.junit.Test
    fun countsEveryMemberTowardsOneGoal() {
        val now = at("2026-11-27")          // Friday
        val s = listOf(
            PairSession("a", at("2026-11-23")), PairSession("b", at("2026-11-23")), PairSession("c", at("2026-11-24")),
            PairSession("a", at("2026-11-26")), PairSession("x", at("2026-11-26")),   // x isn't in the crew
            PairSession("b", at("2026-11-17")), PairSession("c", at("2026-11-18")),  // last week
        )
        val p = CrewGoals.compute(s, listOf("a", "b", "c"), weeklyGoal = 4, now = now, zone = zone)
        org.junit.Assert.assertEquals(mapOf("a" to 2, "b" to 1, "c" to 1), p.perMember)
        org.junit.Assert.assertEquals(4, p.total)
        org.junit.Assert.assertTrue(p.weekDone)
        org.junit.Assert.assertEquals(1, p.streakWeeks)       // last week had 2 < 4
        org.junit.Assert.assertEquals(1, p.sharedDays)        // Monday: a and b
        org.junit.Assert.assertEquals(6, p.monthTotal)
        org.junit.Assert.assertEquals(18, p.monthTarget)      // ceil(4 × 30 / 7)
        org.junit.Assert.assertEquals(listOf(listOf("a", "b"), listOf("c"), emptyList(), listOf("a"), emptyList(), emptyList(), emptyList()), p.days)
        org.junit.Assert.assertEquals(4, p.todayIndex)
    }

    @org.junit.Test
    fun leaderboardRanksByImprovementThenSessions() {
        val r = FairFight.ranking(listOf(
            "a" to FairScore(3.0, 4, 8), "b" to null, "c" to FairScore(5.0, 3, 6), "d" to FairScore(3.1, 5, 12), "e" to FairScore(null, 0, 2),
        ))
        org.junit.Assert.assertEquals(listOf("c", "d", "a", "b", "e"), r.map { it.first })
    }
}
