package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.ZoneId

class WinsTest {
    private val utc = ZoneId.of("UTC")
    private val day = 86_400_000L
    /** Monday 2026-01-05, 10:00 UTC. */
    private val mon = 1_767_607_200_000L
    private fun set(workout: Long, at: Long, kg: Double = 100.0, reps: Int = 1) = LoggedSet(1, workout, kg, reps, null, at)

    @Before fun kg() { Units.lbs = false }

    @Test fun week_showsOnlyOnTheWorkoutThatReachesTheGoal() {
        val h = listOf(set(1, mon), set(1, mon), set(2, mon + 2 * day))
        assertNull(Wins.week(listOf(set(1, mon)), listOf(set(2, mon + 2 * day)), 3, utc))
        val w = Wins.week(h, listOf(set(3, mon + 4 * day)), 3, utc)!!
        assertEquals(listOf("WEEK", "DONE"), w.lines)
        assertEquals("Mon  Wed  Fri", w.top)
        assertEquals("3 of 3 workouts", w.sub)
        assertNull("an extra workout doesn't show it again", Wins.week(h + set(3, mon + 4 * day), listOf(set(4, mon + 5 * day)), 3, utc))
    }

    @Test fun week_countsWeeksInARow_andIgnoresLastWeek() {
        val h = listOf(set(1, mon - 7 * day), set(2, mon - 5 * day), set(3, mon))
        assertEquals("WEEK 2", Wins.week(h, listOf(set(4, mon + day)), 2, utc)!!.lines.first())
        assertNull(Wins.week(h.take(2), listOf(set(4, mon)), 2, utc))
        // Two workouts on one day: the day is named once.
        assertEquals("Mon", Wins.week(listOf(set(3, mon)), listOf(set(4, mon + 3_600_000)), 2, utc)!!.top)
    }

    @Test fun strengthGoal_showsOnceWithProgress() {
        val g = StrengthGoal(1, 120.0, mon + 90 * day, mon)
        val before = listOf(E1rmPoint(mon - day, 100.0), E1rmPoint(mon + 40 * day, 112.0))
        val now = mon + 77 * day
        assertNull(Wins.strength(g, "Back Squat", before, E1rmPoint(now, 119.0), now))
        assertNull(Wins.strength(g, "Back Squat", before, null, now))
        val w = Wins.strength(g, "Back Squat", before, E1rmPoint(now, 122.0), now)!!
        assertEquals(listOf("BACK SQUAT", "122"), w.lines)
        assertEquals("kg estimated max", w.sub)
        assertEquals(listOf("BACK SQUAT", "+22%"), w.hiddenLines)
        assertEquals("Stronger in 11 weeks", w.hiddenSub)
        assertNull("already reached", Wins.strength(g, "Back Squat", before + E1rmPoint(now - day, 121.0), E1rmPoint(now, 125.0), now))
    }

    @Test fun hiddenWin_neverShowsTheWeight() {
        val g = StrengthGoal(1, 50.0, mon + day, mon)
        val w = Wins.strength(g, "Curl", emptyList(), E1rmPoint(mon, 57.0), mon)!!
        assertEquals(listOf("CURL", "REACHED"), w.hiddenLines)
        assertFalse((w.hiddenLines + w.hiddenSub).joinToString().contains("57"))
    }

    @Test fun longNames_splitInTheMiddle() {
        assertEquals(listOf("BACK SQUAT"), Wins.split("Back Squat"))
        assertEquals(listOf("INCLINE DUMBBELL", "BENCH PRESS"), Wins.split("Incline Dumbbell Bench Press"))
        assertEquals(listOf("SUPERCALIFRAGILISTIC"), Wins.split("Supercalifragilistic"))
    }

    @Test fun records_hideWeights() {
        assertEquals(listOf(WinRecord("Deadlift", "110 kg", "+10%")), Wins.records(listOf(set(1, mon, 100.0), set(2, mon + day, 110.0)), mapOf(1L to "Deadlift")))
        assertEquals("5 reps", Wins.records(listOf(set(1, mon, 100.0, 5)), mapOf(1L to "Deadlift")).first().hidden)
    }

    @Test fun minutesPerExercise_addUpToTheWorkout() {
        fun item(id: Long, sets: Int, group: Int? = null) = PlannedExercise(
            ExerciseInfo(id, "E$id", Muscle.CHEST, EquipType.BARBELL, id < 3, 2.5), List(sets) { PlannedSet(20.0, 10, 2) }, "", supersetGroup = group)
        val items = listOf(item(1, 5), item(2, 3), item(3, 3, 1), item(4, 2, 1))
        val each = SessionPlanner.minutesEach(items)
        assertEquals(4, each.size)
        assertEquals(SessionPlanner.estimateMinutes(items), each.sum() + SessionPlanner.estimateMinutes(emptyList()), 0.001)
    }
}
