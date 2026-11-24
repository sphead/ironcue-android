package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Same checks as iOS AchievementsTests. */
class AchievementsTest {
    private val day = 86_400_000L
    private val utc: (Long) -> Long = { 0L }
    // Monday 2026-11-02 12:00 UTC
    private val start = 1_793_620_800_000L
    private val bench = ExerciseInfo(1, "Bench press", Muscle.CHEST, EquipType.BARBELL, true, 2.5)
    private val curl = ExerciseInfo(2, "Curl", Muscle.BICEPS, EquipType.DUMBBELL, false, 1.0)
    private val infos = mapOf(1L to bench, 2L to curl)

    private fun workout(id: Long, at: Long, benchKg: Double, reps: Int = 5) =
        List(3) { LoggedSet(1, id, benchKg, reps, 2, at) } + List(3) { LoggedSet(2, id, 12.0, 10, 2, at) }

    @Test fun firstWorkoutAndRecords() {
        val s = workout(1, start, 60.0) + workout(2, start + day, 62.5)
        val t = Achievements.compute(s, infos, 3, lbs = false, offsetMs = utc)
        val ids = t.earned.map { it.def.id }
        assertTrue("workouts-1" in ids)
        assertTrue("records-1" in ids)          // 62.5 beat 60
        assertTrue("plate_club-1" in ids)       // 60 kg = bar + one 20 kg plate a side
        assertEquals(start, t.earned.first { it.def.id == "workouts-1" }.earnedAt)
        assertEquals(start + day, t.earned.first { it.def.id == "records-1" }.earnedAt)
        val nextWorkouts = t.next.first { it.def.kind == BadgeKind.WORKOUTS }
        assertEquals(10.0, nextWorkouts.target, 0.0)
        assertEquals(0.2, nextWorkouts.fraction.toDouble(), 1e-6)
    }

    @Test fun streakNeedsTheWeeklyGoalEveryWeek() {
        // 2 workouts a week for 4 weeks, goal 2 → 4-week streak.
        val s = (0 until 4).flatMap { w -> workout(10L + w * 2, start + w * 7 * day, 60.0) + workout(11L + w * 2, start + w * 7 * day + 2 * day, 60.0) }
        val ids = Achievements.compute(s, infos, 2, lbs = false, offsetMs = utc).earned.map { it.def.id }
        assertTrue("streak-2" in ids && "streak-4" in ids)
        assertTrue("streak-8" !in ids)
        // With a goal of 3 a week, no streak at all.
        assertTrue(Achievements.compute(s, infos, 3, lbs = false, offsetMs = utc).earned.none { it.def.kind == BadgeKind.STREAK })
    }

    @Test fun newlyEarnedIsTheDifference() {
        val a = Achievements.compute(workout(1, start, 60.0), infos, 3, lbs = false, offsetMs = utc)
        val b = Achievements.compute(workout(1, start, 60.0) + workout(2, start + day, 100.0), infos, 3, lbs = false, offsetMs = utc)
        val new = Achievements.newlyEarned(a, b).map { it.def.id }
        assertTrue("records-1" in new && "plate_club-2" in new)
        assertTrue("workouts-1" !in new)
    }

    @Test fun poundPlateClubUses45s() {
        assertEquals(135.0, Achievements.plateClubKg(1, lbs = true) * Units.LB_PER_KG, 1e-6)
        assertEquals(225.0, Achievements.plateClubKg(2, lbs = true) * Units.LB_PER_KG, 1e-6)
    }

    @Test fun bestLiftsPickTheBestEstimatedMax() {
        val s = listOf(LoggedSet(1, 1, 100.0, 1, 0, start), LoggedSet(1, 2, 90.0, 8, 0, start + day), LoggedSet(3, 2, 0.0, 15, 0, start + day))
        val best = BestLifts.compute(s, mapOf(1L to "Bench press", 3L to "Push-up"))
        assertEquals("Bench press", best.first().name)
        assertEquals(90.0, best.first().weightKg, 0.0)   // 90 × 8 beats 100 × 1
        assertTrue(best.last().bodyweightOnly && best.last().reps == 15)
    }

    @Test fun platesUseYourBarAndPlates() {
        val home = PlateSetup(barKg = 15.0, plateKg = setOf(10.0, 5.0, 2.5))
        val load = Plates.load(50.0, lbs = false, bar = home.bar(false), available = home.plates(false))
        assertEquals(listOf(10.0, 5.0, 2.5), load.perSide)
        assertTrue(load.exact)
        val short = Plates.load(52.0, lbs = false, bar = 20.0, available = listOf(20.0, 10.0, 5.0))
        assertTrue(!short.exact)
    }
}
