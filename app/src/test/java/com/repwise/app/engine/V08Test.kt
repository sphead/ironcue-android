package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V08Test {
    private val day = 24 * 3_600_000L
    private val bench = ExerciseInfo(1, "Barbell Bench Press", Muscle.CHEST, EquipType.BARBELL, true, 2.5, Pattern.HORIZONTAL_PUSH)
    private val db = ExerciseInfo(2, "Dumbbell Bench Press", Muscle.CHEST, EquipType.DUMBBELL, true, 2.0, Pattern.HORIZONTAL_PUSH)
    private val curl = ExerciseInfo(3, "Dumbbell Curl", Muscle.BICEPS, EquipType.DUMBBELL, false, 1.0, Pattern.CURL)
    private val squat = ExerciseInfo(4, "Back Squat", Muscle.QUADS, EquipType.BARBELL, true, 2.5, Pattern.SQUAT)
    private val pushUp = ExerciseInfo(5, "Push-Up", Muscle.CHEST, EquipType.BODYWEIGHT, true, 2.5)
    private val profile = CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)

    private fun sess(id: Long, t: Long, w: Double, vararg reps: Int) =
        ExerciseSession(id, t, reps.map { SetLog(w, it, 2) })

    init { Units.lbs = false }

    // ---- warm-ups
    @Test fun warmupsRampBelowWorkingWeight() {
        val w = Warmups.forExercise(bench, 100.0)
        assertEquals(listOf(20.0, 50.0, 70.0, 85.0), w.map { it.weightKg })
        assertEquals(listOf(10, 8, 5, 3), w.map { it.reps })
    }
    @Test fun noWarmupsForLightBarOrIsolation() {
        assertTrue(Warmups.forExercise(bench, 22.5).isEmpty())
        assertTrue(Warmups.forExercise(curl, 15.0).isEmpty())
        assertTrue(Warmups.forExercise(pushUp, 0.0).isEmpty())
        assertEquals(listOf(14.0, 22.0), Warmups.forExercise(db, 30.0).map { it.weightKg })
    }

    // ---- plates
    @Test fun platesKg() {
        val p = Plates.load(102.5, lbs = false)
        assertEquals(listOf(25.0, 15.0, 1.25), p.perSide)
        assertTrue(p.exact)
    }
    @Test fun platesLbAndRemainder() {
        val p = Plates.load(225 * Units.KG_PER_LB, lbs = true)
        assertEquals(listOf(45.0, 45.0), p.perSide)
        val odd = Plates.load(101.0, lbs = false)
        assertFalse(odd.exact)
        assertEquals(1.0, odd.remainder, 0.001)
    }

    // ---- program blocks
    @Test fun blockPhases() {
        val b = ProgramBlock(0, 6)
        assertEquals(BlockPhase.BUILD, Programs.status(b, 3 * day)!!.phase)
        assertEquals(BlockPhase.LIGHTER, Programs.status(b, 5 * 7 * day - day)!!.phase)
        assertEquals(BlockPhase.TEST, Programs.status(b, 5 * 7 * day + day)!!.phase)
        assertNull(Programs.status(b, 6 * 7 * day + 1))
    }
    @Test fun lighterWeekAndTestWeekChangePlan() {
        val h = mapOf(1L to listOf(sess(1, 9 * day, 80.0, 8, 8, 8)), 4L to listOf(sess(4, 9 * day, 100.0, 8, 8, 8)))
        val now = 10 * day
        val normal = ProgressionEngine.generate(profile, listOf(bench, squat), h, now = now)
        val light = ProgressionEngine.generate(profile, listOf(bench, squat), h,
            options = SessionOptions(block = BlockStatus(5, 6, BlockPhase.LIGHTER)), now = now)
        val nb = normal.items.first { it.exercise.id == 1L }
        val lb = light.items.first { it.exercise.id == 1L }
        assertTrue(lb.sets.size == nb.sets.size - 1)
        assertTrue(lb.sets[0].weightKg!! < nb.sets[0].weightKg!!)
        val test = ProgressionEngine.generate(profile, listOf(bench, squat), h,
            options = SessionOptions(block = BlockStatus(6, 6, BlockPhase.TEST)), now = now)
        val tb = test.items.first { it.exercise.id == 1L }
        assertEquals(3, tb.sets[0].reps)
        assertEquals(1, tb.sets[0].rir)
        assertTrue(tb.sets[0].weightKg!! > nb.sets[0].weightKg!!)
        assertTrue(test.notes.any { it.contains("test week") })
    }

    // ---- goals
    @Test fun goalOnTrackAndAchieved() {
        val pts = (0..5).map { E1rmPoint(it * 7 * day, 90.0 + it * 2) }
        val on = Goals.status(StrengthGoal(1, 110.0, 35 * day + 10 * 7 * day, 0), "Bench", pts, 35 * day)
        assertEquals(GoalState.ON_TRACK, on.state)
        val behind = Goals.status(StrengthGoal(1, 140.0, 35 * day + 4 * 7 * day, 0), "Bench", pts, 35 * day)
        assertEquals(GoalState.BEHIND, behind.state)
        val done = Goals.status(StrengthGoal(1, 95.0, 100 * day, 0), "Bench", pts, 35 * day)
        assertEquals(GoalState.ACHIEVED, done.state)
        val none = Goals.status(StrengthGoal(1, 95.0, 100 * day, 0), "Bench", emptyList(), 35 * day)
        assertEquals(GoalState.NEED_DATA, none.state)
    }

    // ---- comeback after a break
    @Test fun comebackLowersWeightsAfterBreak() {
        val h = mapOf(1L to listOf(sess(1, 0, 80.0, 8, 8, 8)))
        val soon = ProgressionEngine.generate(profile, listOf(bench), h, now = 3 * day)
        val month = ProgressionEngine.generate(profile, listOf(bench), h, now = 35 * day)
        assertEquals(80.0, soon.items[0].sets[0].weightKg!!, 0.001)
        assertEquals(65.0, month.items[0].sets[0].weightKg!!, 0.001) // 80 × 0.8 = 64 → 65 (nearest 2.5)
        assertTrue(month.notes.any { it.startsWith("Welcome back") })
        // Next session after the lighter comeback: heads back toward the old weight, at most ~10% at a time.
        val after = ProgressionEngine.prescribe(bench, ProgressionEngine.scheme(Goal.HYPERTROPHY, Experience.INTERMEDIATE, true),
            listOf(sess(1, 0, 80.0, 8, 8, 8), sess(1, 35 * day, 65.0, 10, 10, 10)))
        assertEquals(70.0, after.sets[0].weightKg!!, 0.001) // 65 + 10% = 71.5 → 70 (2.5 steps)
    }

    // ---- streaks
    @Test fun weeklyStreakForgivesCurrentWeek() {
        val utc: (Long) -> Long = { 0L }
        // 1970-01-05 is a Monday (epoch day 4).
        val mon = 4 * day
        val times = (0..2).flatMap { w -> listOf(mon + w * 7 * day, mon + w * 7 * day + day, mon + w * 7 * day + 2 * day) }
        val inWeek4 = mon + 3 * 7 * day + 3600_000
        val s = Streaks.compute(times, 3, inWeek4, utc)
        assertEquals(3, s.weeks)
        assertFalse(s.thisWeekDone)
        val s2 = Streaks.compute(times + listOf(inWeek4, inWeek4 + 1, inWeek4 + 2), 3, inWeek4 + 3, utc)
        assertEquals(4, s2.weeks)
        val broken = Streaks.compute(times, 3, mon + 5 * 7 * day, utc)
        assertEquals(0, broken.weeks)
        assertEquals(3, broken.best)
    }

    // ---- personal records
    @Test fun detectsRecordsButNotFirstTime() {
        val before = listOf(LoggedSet(1, 1, 80.0, 8, 2, 0), LoggedSet(5, 1, 0.0, 15, 2, 0))
        val now = listOf(LoggedSet(1, 2, 85.0, 8, 2, day), LoggedSet(5, 2, 0.0, 18, 1, day), LoggedSet(4, 2, 100.0, 5, 2, day))
        val prs = Records.detect(now, before, mapOf(1L to "Bench", 5L to "Push-Up", 4L to "Squat"))
        assertTrue(prs.any { it.exerciseId == 1L && it.kind == PrKind.ESTIMATED_MAX })
        assertTrue(prs.any { it.exerciseId == 1L && it.kind == PrKind.HEAVIEST })
        assertTrue(prs.any { it.exerciseId == 5L && it.kind == PrKind.MOST_REPS })
        assertFalse(prs.any { it.exerciseId == 4L })
    }

    // ---- monthly recap
    @Test fun monthlyRecapCounts() {
        val rows = listOf(
            LoggedSet(1, 1, 80.0, 8, 2, 1 * day), // previous month
            LoggedSet(1, 2, 85.0, 8, 2, 31 * day),
            LoggedSet(1, 2, 85.0, 8, 2, 31 * day),
            LoggedSet(4, 3, 100.0, 5, 2, 40 * day),
        )
        val r = Recaps.month(rows, listOf(bench, squat), 30 * day, 60 * day, 0)
        assertEquals(2, r.workouts)
        assertEquals(3, r.sets)
        assertEquals(85.0 * 16 + 500, r.volumeKg, 0.01)
        assertEquals(1, r.records)
        assertEquals("Barbell Bench Press", r.bestLift?.name)
        assertEquals(Muscle.CHEST, r.topMuscle)
        assertNotNull(r.volumeChangePct)
    }

    // ---- CSV
    @Test fun csvEscapesAndConverts() {
        val csv = CsvExport.build(listOf(CsvExport.Row("2026-11-20", "Upper, heavy", "Barbell Bench Press", 1, 100.0, 5, null, "2026-11-20T18:05")))
        val line = csv.lines()[1]
        assertEquals("2026-11-20,\"Upper, heavy\",Barbell Bench Press,1,100,220.46,5,,2026-11-20T18:05", line)
        // Ironcue's own export imports back in.
        val p = CsvImport.parse(csv, java.time.ZoneId.of("UTC"))
        assertEquals(1, p.workouts.size)
        assertEquals(java.time.Instant.parse("2026-11-20T18:05:00Z").toEpochMilli(), p.workouts[0].startedAt)
        assertEquals(100.0, p.workouts[0].sets[0].weight, 0.0)
    }

    // ---- ask the coach
    @Test fun coachAnswersFromLogs() {
        val h = mapOf(1L to (1..4).map { sess(1, it * day * 3L, 80.0, 8, 8, 8) })
        val ex = listOf(bench, squat, db)
        val pain = CoachQA.answer("my shoulder hurts on bench", ex, h, profile, 20 * day)
        assertTrue(pain.text.contains("health professional"))
        val drop = CoachQA.answer("Why did my bench drop?", ex, h, profile, 20 * day)
        assertTrue(drop.text.contains("Barbell Bench Press"))
        val legs = CoachQA.answer("Can I train legs two days in a row?", ex, h, profile, 20 * day)
        assertTrue(legs.text.contains("72"))
        val fallback = CoachQA.answer("hello", ex, h, profile, 20 * day)
        assertTrue(fallback.suggestions.isNotEmpty())
        assertEquals(bench, CoachQA.findExercise("how's my bench", ex, h))
    }

    @Test fun howToCoversWholeCatalog() {
        for (name in ExerciseCatalog.byName.keys) assertNotNull(name, ExerciseHowTo.forName(name))
    }
}
