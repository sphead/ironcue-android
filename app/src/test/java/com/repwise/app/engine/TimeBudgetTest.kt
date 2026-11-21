package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression tests for "changing the time I have doesn't change the workout". */
class TimeBudgetTest {

    private val library = listOf(
        ExerciseInfo(1, "Back Squat", Muscle.QUADS, EquipType.BARBELL, true, 2.5, Pattern.SQUAT),
        ExerciseInfo(2, "Barbell Bench Press", Muscle.CHEST, EquipType.BARBELL, true, 2.5, Pattern.HORIZONTAL_PUSH),
        ExerciseInfo(3, "Barbell Row", Muscle.BACK, EquipType.BARBELL, true, 2.5, Pattern.HORIZONTAL_PULL),
        ExerciseInfo(4, "Romanian Deadlift", Muscle.HAMSTRINGS, EquipType.BARBELL, true, 2.5, Pattern.HINGE),
        ExerciseInfo(5, "Overhead Press", Muscle.SHOULDERS, EquipType.BARBELL, true, 2.5, Pattern.VERTICAL_PUSH),
        ExerciseInfo(6, "Cable Crunch", Muscle.CORE, EquipType.CABLE, false, 2.5, Pattern.CORE_FLEXION),
    )
    private val beginner3Days = CoachProfile(Goal.HYPERTROPHY, Experience.BEGINNER, 3, Equipment.FULL_GYM)

    private fun plan(minutes: Int?) = ProgressionEngine.generate(
        beginner3Days, library, emptyMap(), options = SessionOptions(minutes = minutes), now = 0,
    )

    private fun totalSets(p: WorkoutPlan) = p.items.sumOf { it.sets.size }

    @Test fun fullBody_has_mainLifts_and_accessories() {
        val p = plan(null)
        assertEquals(DayType.FULL_BODY, p.day)
        assertTrue(p.items.any { it.primary })
        assertTrue(p.items.any { !it.primary }) // shoulders/core are no longer "main lifts"
    }

    @Test fun shorterTime_givesShorterWorkout() {
        val any = plan(null)
        val short = plan(30)
        assertTrue("30 min plan (${short.estimatedMinutes}) should be shorter than open plan (${any.estimatedMinutes})",
            short.estimatedMinutes < any.estimatedMinutes)
        assertTrue(short.estimatedMinutes <= 31)
        assertTrue(short.notes.any { it.startsWith("Your 30 min") })
    }

    @Test fun longerTime_givesMoreSets() {
        val any = plan(null)
        val long = plan(75)
        assertTrue("75 min plan should have more sets", totalSets(long) > totalSets(any))
        assertTrue(long.estimatedMinutes <= 75)
    }

    @Test fun eachTimeOption_isMonotonic() {
        val sets = listOf(30, 45, 60, 75).map { totalSets(plan(it)) }
        assertTrue("sets should not decrease as time grows: $sets", sets.zipWithNext().all { (a, b) -> a <= b })
        assertTrue("30 and 75 must differ: $sets", sets.first() < sets.last())
    }
}
