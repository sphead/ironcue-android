package com.repwise.app.engine

import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** Same checks as iOS ProgressWeekTests. */
class ProgressWeekTest {
    private val utc = ZoneId.of("UTC")
    private val now = 1_765_281_600_000L + 365 * 86_400_000L
    private val day = 86_400_000L
    private fun monday(): Long = java.time.Instant.ofEpochMilli(now).atZone(utc).toLocalDate()
        .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).atStartOfDay(utc).toInstant().toEpochMilli()

    @Test fun comparesWithTheSameDaysOfLastWeek() {
        val m = monday()
        val w = ProgressWeek.compute(listOf(m + day to 1100.0, m - 7 * day + day to 1000.0, m - 7 * day + 5 * day to 9000.0, m - 30 * day to 5000.0), now, utc)
        assertEquals(1, w.workouts)
        assertEquals(1100.0, w.liftedKg, 0.001)
        assertEquals(10, w.changePct)
    }

    @Test fun noComparisonWithoutLastWeek() {
        assertTrue("none", ProgressWeek.compute(listOf(monday() + 1000 to 500.0), now, utc).changePct == null)
        assertEquals(0, ProgressWeek.compute(emptyList(), now, utc).workouts)
    }

    @Test fun levelsAndAreas() {
        val l = MuscleWeek.levels(listOf(Muscle.CHEST to 6, Muscle.QUADS to 2, Muscle.BACK to 0), 12)
        assertEquals(MuscleWeek.Level.DONE, l[Muscle.CHEST])
        assertEquals(MuscleWeek.Level.SOME, l[Muscle.QUADS])
        assertEquals(MuscleWeek.Level.NONE, l[Muscle.BACK])
        val a = MuscleWeek.areaLevels(l)
        assertEquals(MuscleWeek.Level.DONE, a["front_chest"])
        assertEquals(MuscleWeek.Level.SOME, a["front_legs"])
        assertTrue("no back", a["back_back"] == null)
    }

    @Test fun line() {
        assertTrue("empty", MuscleWeek.line(MuscleWeek.levels(listOf(Muscle.CHEST to 0), 12)) == null)
        assertEquals("Chest, shoulders and legs done. Back hasn't had any sets yet.",
            MuscleWeek.line(MuscleWeek.levels(listOf(Muscle.CHEST to 8, Muscle.SHOULDERS to 7, Muscle.QUADS to 9), 12)))
        assertEquals("A start on a few muscles. Chest hasn't had any sets yet.", MuscleWeek.line(MuscleWeek.levels(listOf(Muscle.BICEPS to 1), 12)))
    }
}

class BodyLevelsTest {
    @org.junit.Test fun everyMuscleHasAGroupAndTheStrongestWins() {
        val names = setOf("chest", "core", "shoulders", "upperback", "back", "arms", "armsback", "legs", "legsback", "glutes", "calves")
        for (m in com.repwise.app.model.Muscle.entries) org.junit.Assert.assertTrue("$m", MuscleWeek.bodyGroups(m).isNotEmpty() && names.containsAll(MuscleWeek.bodyGroups(m)))
        val g = MuscleWeek.bodyLevels(mapOf(com.repwise.app.model.Muscle.CHEST to MuscleWeek.Level.DONE, com.repwise.app.model.Muscle.BACK to MuscleWeek.Level.SOME,
            com.repwise.app.model.Muscle.BICEPS to MuscleWeek.Level.NONE))
        org.junit.Assert.assertTrue(g["chest"] == MuscleWeek.Level.DONE && g["back"] == MuscleWeek.Level.SOME && g["upperback"] == MuscleWeek.Level.SOME && g["arms"] == null)
    }
}

class BodyHeatTest {
    @org.junit.Test fun heatAndBehind() {
        val h = MuscleWeek.bodyHeat(listOf(com.repwise.app.model.Muscle.CHEST to 6, com.repwise.app.model.Muscle.BACK to 12, com.repwise.app.model.Muscle.BICEPS to 0, com.repwise.app.model.Muscle.QUADS to 30), 12)
        org.junit.Assert.assertTrue(h["chest"] == 0.5 && h["back"] == 1.0 && h["upperback"] == 1.0 && h["arms"] == null && h["legs"] == 1.0)
        org.junit.Assert.assertEquals(emptySet<String>(), MuscleWeek.behind(h, 2))
        org.junit.Assert.assertEquals(setOf("back", "legs"), MuscleWeek.behind(mapOf("chest" to 0.5), 1))
        org.junit.Assert.assertEquals(emptySet<String>(), MuscleWeek.behind(emptyMap(), 0))
    }
}
