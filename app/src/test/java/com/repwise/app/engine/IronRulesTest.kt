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

    @Test fun theGoalPicksThePieceOnlyWithoutAProgram() {
        assertEquals(IronPiece.PLATE, IronPiece.of(null, com.repwise.app.model.Goal.STRENGTH))
        assertEquals(IronPiece.DUMBBELL, IronPiece.of(null, com.repwise.app.model.Goal.HYPERTROPHY))
        assertEquals(IronPiece.KETTLEBELL, IronPiece.of(null, com.repwise.app.model.Goal.ENDURANCE))
        assertEquals(IronPiece.KETTLEBELL, IronPiece.of(null, null))
        assertEquals(IronPiece.of("first_steps"), IronPiece.of("first_steps", com.repwise.app.model.Goal.HYPERTROPHY))
    }

    @Test fun turningShapesAndTodaysNumber() {
        assertEquals(listOf(0, 2, 2, 4, 4, 6, 6, 8, 8, 10, 10, 10), (0..11).map { Forge.turning(it) })
        assertEquals(9800L, TodayLift.round(9768.0)); assertEquals(460L, TodayLift.round(456.0)); assertEquals(null, TodayLift.kg(null))
    }

    @Test fun theIronModelsAndTheBarbellAreInTheApp() {
        val have = java.io.File("src/main/assets/iron/turn").list().orEmpty().toSet()
        assertEquals((0..36).map { "br%02d.webp".format(java.util.Locale.ROOT, it) }.toSet(), have)
        for (p in IronPiece.entries) {
            val b = java.io.File("src/main/assets/iron3d/${p.key}.bin").readBytes()
            assertEquals(p.key, "IRN1", String(b, 0, 4))
            val h = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN); val n = h.getInt(4); val f = h.getInt(8)
            val z = java.util.zip.Inflater(true); z.setInput(b, 12, b.size - 12); val out = ByteArray(f * 6 + 13 * 7 * n + 1); var at = 0
            while (!z.finished()) { val got = z.inflate(out, at, out.size - at); if (got == 0) break; at += got }
            assertEquals(p.key, f * 6 + 13 * 7 * n, at)
        }
    }
}
