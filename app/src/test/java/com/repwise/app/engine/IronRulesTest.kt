package com.repwise.app.engine

import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class IronRulesTest {
    private val now = 1_797_940_800_000L // Tue Dec 22 2026 12:00 UTC
    private val day = 86_400_000L

    @Test fun forgeOnlyLooksFinishedWhenItIs() {
        assertEquals(listOf(0, 0, 0, 1, 6, 11, 12), listOf(0.0, Double.NaN, -1.0, 0.01, 0.5, 0.999, 1.0).map(Forge::stage))
        assertEquals(0.5, Forge.part(24, 4, 12), 0.0)
        assertEquals(1.0, Forge.part(99, 4, 12), 0.0)
        assertEquals(1.0, Forge.part(24, 2, null), 0.0)
        assertEquals(1.0 / 24, Forge.part(25, 2, null), 1e-9)
        assertEquals(0.0, Forge.part(0, 0, 0), 0.0)
    }

    @Test fun everyProgramHasAPiece() {
        assertEquals(IronPiece.KETTLEBELL, IronPiece.of(null))
        assertEquals(IronPiece.KETTLEBELL, IronPiece.of("upper_lower_12"))
        assertEquals(IronPiece.DUMBBELL, IronPiece.of("push_pull_legs"))
        assertEquals(IronPiece.of("something_new"), IronPiece.of("something_new"))
    }

    @Test fun plate() {
        assertEquals(listOf(3, 0, 0, 0, 0, 0, 6, 0), IronPlate.grooves(listOf(Muscle.CHEST to 3, Muscle.QUADS to 4, Muscle.GLUTES to 4, Muscle.CORE to 0)))
        assertEquals(listOf(0, 6, 0, 0, 0, 0, 0, 0), IronPlate.groovesOfKeys(listOf("back" to 99, "nope" to 3, "calves" to -1)))
    }

    @Test fun rings() {
        assertEquals(emptyList<Int>(), WeekRings.of(emptyList(), now, ZoneOffset.UTC))
        assertEquals(listOf(1), WeekRings.of(listOf(now), now, ZoneOffset.UTC))
        assertEquals(listOf(1, 0, 2, 1), WeekRings.of(listOf(now, now - 2 * day, now - 3 * day, now - 21 * day), now, ZoneOffset.UTC))
        assertEquals(52, WeekRings.of(listOf(now - 900 * day, now + day), now, ZoneOffset.UTC).size)
    }

    @Test fun realThings() {
        assertNull(RealThing.of(5.0)); assertNull(RealThing.of(Double.POSITIVE_INFINITY))
        assertEquals(RealThing.ELEPHANT to 1, RealThing.of(4717.0))
        assertEquals(RealThing.CAR to 2, RealThing.of(2700.0))
    }

    @Test fun cracksAndRace() {
        assertEquals(listOf(0, 16, 0), listOf(GoalCracks.count(50.0, 100.0), GoalCracks.count(100.0, 100.0), GoalCracks.count(1.0, 0.0)))
        assertTrue(GoalCracks.count(85.0, 100.0) < GoalCracks.count(95.0, 100.0))
        assertEquals(1.0, LiftRace.at(100.0, 80.0, 100.0), 0.0)
        assertEquals(0.0, LiftRace.at(60.0, 80.0, 100.0), 0.0)
        assertEquals(50.0 to 55.0, LiftRace.pair(listOf(now - 40 * day to 50.0, now - 60 * day to 45.0, now - day to 55.0), now))
        assertNull(LiftRace.pair(listOf(now to 50.0), now))
    }
}
