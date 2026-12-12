package com.repwise.app.engine

import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarTest {
    private fun set(ex: Long, at: Long) = LoggedSet(ex, 1, 50.0, 8, 2, at)

    @Test fun countsAndScale() {
        val muscles = mapOf(1L to Muscle.CHEST, 2L to Muscle.QUADS, 3L to Muscle.BICEPS)
        val sets = List(6) { set(1, 10) } + List(4) { set(2, 20) } + listOf(set(3, 30), set(3, 500))
        val c = Radar.counts(sets, muscles, 0, 100)
        assertEquals(6, c[MuscleGroup.CHEST]); assertEquals(4, c[MuscleGroup.LEGS]); assertEquals(1, c[MuscleGroup.ARMS])
        val t = Radar.target(4)
        val (week, target) = Radar.scaled(c, t)
        assertEquals(6, week.size)
        assertTrue(week.all { it >= 0f && it <= 1f } && target.all { it >= 0f && it <= 1f })
        assertEquals(1.0, target[4].toDouble(), 0.001) // legs target 14 > 4 done
        assertEquals(0.6, week[0].toDouble(), 0.001) // chest 6 of 10
    }

    @Test fun targetsScaleWithDays() {
        assertEquals(14, Radar.target(4)[MuscleGroup.LEGS])
        assertTrue(Radar.target(2)[MuscleGroup.LEGS]!! < 14)
        assertTrue(Radar.target(6)[MuscleGroup.LEGS]!! > 14)
    }

    @Test fun programAndExercise() {
        val p = Radar.program("arms_shoulders")
        assertEquals(1.0, p[2].toDouble(), 0.001); assertEquals(1.0, p[3].toDouble(), 0.001)
        assertTrue(p[4] < 0.5f)
        val e = Radar.exercise(Muscle.CHEST, Pattern.HORIZONTAL_PUSH)
        assertEquals(1.0, e[0].toDouble(), 0.001); assertEquals(0.5, e[2].toDouble(), 0.001)
        ProgramCatalog.all.forEach { assertEquals(6, Radar.program(it.id).size) }
    }

    @Test fun compare() {
        val now = mapOf(MuscleGroup.LEGS to 10, MuscleGroup.CHEST to 4)
        val before = mapOf(MuscleGroup.LEGS to 6, MuscleGroup.CHEST to 4)
        assertTrue(Radar.compareLine(now, before).contains("4"))
        assertEquals("Same shape as last week.", Radar.compareLine(before, before))
    }

    @Test fun radarOnlyForThreeOrMoreGroups() {
        assertTrue(!Radar.worthShowing(listOf(0, 0, 0, 0, 13, 2)))
        assertTrue(Radar.worthShowing(listOf(4, 0, 3, 2, 0, 0)))
        assertTrue(!Radar.worthShowing(emptyList()))
    }
}
