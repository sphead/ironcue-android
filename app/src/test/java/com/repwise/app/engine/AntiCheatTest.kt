package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AntiCheatTest {
    init { Units.lbs = false }

    @Test fun liveAndCompetition() {
        assertTrue(AntiCheat.loggedLive(45, 18))
        assertTrue(!AntiCheat.loggedLive(1, 20))           // 20 sets in a minute: typed in
        assertTrue(AntiCheat.countsForCompetition(45, 18))
        assertTrue(!AntiCheat.countsForCompetition(8, 6))  // under 10 minutes
        assertTrue(!AntiCheat.countsForCompetition(12, 40)) // too many sets for the time
        val day = 86_400_000L
        val noon = java.time.LocalDate.of(2026, 12, 1).atTime(12, 0).atZone(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val ws = listOf(
            AntiCheat.W(1, noon, 40, 15), AntiCheat.W(2, noon + 3_600_000, 40, 15), AntiCheat.W(3, noon + 7_200_000, 40, 15),
            AntiCheat.W(4, noon + day, 5, 3),
        )
        assertEquals(listOf(1L, 2L), AntiCheat.competitionWorkouts(ws, java.time.ZoneOffset.UTC).map { it.id })
    }

    @Test fun records() {
        assertTrue(AntiCheat.plausibleRecord(100.0, 5, 90.0))
        assertTrue(!AntiCheat.plausibleRecord(140.0, 5, 90.0))
        assertTrue(!AntiCheat.plausibleRecord(500.0, 1, null))
        assertTrue(AntiCheat.plausibleRecord(30.0, 8, 10.0))   // light lifts jump fast early on
    }

    @Test fun typos() {
        val lb = 0.45359237
        // 1500 lb typed instead of 150 lb (stored in kg).
        val r = TypoCheck.check(1500 * lb, 8, 150 * lb, 150 * lb, lbs = true)
        assertTrue(r is TypoCheck.Result.Blocked)  // 680 kg is over the limit…
        assertEquals(150 * lb, (r as TypoCheck.Result.Blocked).suggestion!!, 0.01)  // …and 150 lb is the likely number
        val r2 = TypoCheck.check(800.0 * lb, 8, 80 * lb, 85 * lb, lbs = true)
        assertTrue(r2 is TypoCheck.Result.Suspicious)
        assertEquals(80 * lb, (r2 as TypoCheck.Result.Suspicious).suggestion, 0.01)
        // Missing digit: 15 for 150.
        val r3 = TypoCheck.check(15.0, 5, 150.0, 150.0, lbs = false)
        assertEquals(150.0, (r3 as TypoCheck.Result.Suspicious).suggestion, 0.01)
        // kg/lb mix-up: 150 typed in kg box meaning lb (≈ 68 kg).
        val r4 = TypoCheck.check(150.0, 5, 68.0, 70.0, lbs = false)
        assertEquals(150 * lb, (r4 as TypoCheck.Result.Suspicious).suggestion, 0.5)
        assertTrue(TypoCheck.check(72.5, 6, 70.0, 75.0, false) is TypoCheck.Result.Ok)
        assertTrue(TypoCheck.check(-5.0, 6, 70.0, 75.0, false) is TypoCheck.Result.Blocked)
        assertTrue(TypoCheck.check(50.0, 101, 70.0, 75.0, false) is TypoCheck.Result.Blocked)
        assertTrue(TypoCheck.check(50.0, 8, null, null, false) is TypoCheck.Result.Ok)
    }
}
