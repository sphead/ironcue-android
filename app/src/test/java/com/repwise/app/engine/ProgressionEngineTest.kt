package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.FeedbackKind
import com.repwise.app.model.Goal
import com.repwise.app.model.Joint
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionEngineTest {

    private val day = 24 * 3_600_000L

    private val bench = ExerciseInfo(
        1, "Barbell Bench Press", Muscle.CHEST, EquipType.BARBELL, true, 2.5,
        pattern = Pattern.HORIZONTAL_PUSH, loadFactor = 1.0, stress = setOf(Joint.SHOULDER, Joint.ELBOW, Joint.WRIST),
    )
    private val dbBench = ExerciseInfo(
        5, "Dumbbell Bench Press", Muscle.CHEST, EquipType.DUMBBELL, true, 2.0,
        pattern = Pattern.HORIZONTAL_PUSH, loadFactor = 0.40, stress = setOf(Joint.SHOULDER, Joint.ELBOW),
    )
    private val pushUp = ExerciseInfo(2, "Push-Up", Muscle.CHEST, EquipType.BODYWEIGHT, true, 2.5)
    private val squat = ExerciseInfo(
        3, "Back Squat", Muscle.QUADS, EquipType.BARBELL, true, 2.5,
        pattern = Pattern.SQUAT, stress = setOf(Joint.KNEE, Joint.HIP, Joint.LOWER_BACK),
    )
    private val legExt = ExerciseInfo(
        4, "Leg Extension", Muscle.QUADS, EquipType.MACHINE, false, 2.5,
        pattern = Pattern.KNEE_EXTENSION, stress = setOf(Joint.KNEE),
    )
    private val scheme = ProgressionEngine.Scheme(repMin = 6, repMax = 10, sets = 3, targetRir = 2)

    private fun session(t: Long, w: Double, vararg reps: Int, rir: Int? = 2, target: Int? = null) =
        ExerciseSession(1, t, reps.map { SetLog(w, it, rir, target, if (target != null) 2 else null) })

    // ---------------------------------------------------------------- progression (v0.1 behaviour)

    @Test fun newBarbellExercise_startsWithTheEmptyBar() {
        val p = ProgressionEngine.prescribe(bench, scheme, emptyList())
        assertEquals(3, p.sets.size)
        assertEquals(20.0, p.sets.first().weightKg!!, 0.0)
    }

    @Test fun inRange_addsOneRep() {
        val p = ProgressionEngine.prescribe(bench, scheme, listOf(session(day, 60.0, 8, 8, 7)))
        assertEquals(60.0, p.sets.first().weightKg!!, 0.0)
        assertEquals(8, p.sets.first().reps)
    }

    @Test fun topOfRange_addsWeight_andResetsReps() {
        val p = ProgressionEngine.prescribe(bench, scheme, listOf(session(day, 60.0, 10, 10, 10)))
        assertEquals(62.5, p.sets.first().weightKg!!, 0.0)
        assertEquals(6, p.sets.first().reps)
    }

    @Test fun missedTwice_dropsWeight() {
        val history = listOf(session(2 * day, 60.0, 5, 5, 4), session(day, 60.0, 5, 4, 4))
        assertTrue(ProgressionEngine.prescribe(bench, scheme, history).sets.first().weightKg!! < 60.0)
    }

    @Test fun stall_triggersDeload_once() {
        val history = (1..4).map { session(it * day, 60.0, 8, 8, 8) }
        val p = ProgressionEngine.prescribe(bench, scheme, history)
        assertEquals(55.0, p.sets.first().weightKg!!, 0.0)
        val next = ProgressionEngine.prescribe(bench, scheme, history + session(5 * day, 55.0, 7, 7, 7))
        assertEquals(60.0, next.sets.first().weightKg!!, 0.0)
    }

    @Test fun bodyweight_progressesReps() {
        val s = ExerciseSession(2, day, listOf(SetLog(0.0, 12, 2), SetLog(0.0, 11, 2)))
        assertEquals(12, ProgressionEngine.prescribe(pushUp, scheme, listOf(s)).sets.first().reps)
    }

    @Test fun repsOnly_ignoresOldWeightAndProgressesReps() {
        val deadBug = ExerciseInfo(3, "Dead Bug", Muscle.CORE, EquipType.BODYWEIGHT, false, 2.5, repsOnly = true)
        // Someone typed 20 lb on a Dead Bug before the weight box went away: still progressed by reps, no weight.
        val s = ExerciseSession(3, day, listOf(SetLog(9.07, 8, 2), SetLog(9.07, 8, 2)))
        val p = ProgressionEngine.prescribe(deadBug, scheme, listOf(s))
        assertEquals(0.0, p.sets.first().weightKg!!, 0.0)
        assertEquals(9, p.sets.first().reps)
        assertEquals(LoadKind.REPS_ONLY, deadBug.kind)
    }

    @Test fun loadKinds() {
        assertTrue(ExerciseCatalog.isRepsOnly("Dead Bug", EquipType.BODYWEIGHT, com.repwise.app.model.Gear.BODYWEIGHT))
        assertTrue(ExerciseCatalog.isRepsOnly("Crunches", EquipType.BODYWEIGHT, com.repwise.app.model.Gear.BODYWEIGHT))
        assertFalse(ExerciseCatalog.isRepsOnly("Pull-Up", EquipType.BODYWEIGHT, com.repwise.app.model.Gear.BODYWEIGHT))
        assertFalse(ExerciseCatalog.isRepsOnly("Plank", EquipType.BODYWEIGHT, com.repwise.app.model.Gear.BODYWEIGHT))
        assertFalse(ExerciseCatalog.isRepsOnly("Assisted Pull Ups", EquipType.BODYWEIGHT, com.repwise.app.model.Gear.MACHINE))
        assertFalse(ExerciseCatalog.isRepsOnly("Dumbbell Curl", EquipType.DUMBBELL, com.repwise.app.model.Gear.DUMBBELL))
        assertEquals(LoadKind.BODYWEIGHT_PLUS, pushUp.kind)
        assertEquals(LoadKind.WEIGHTED, bench.kind)
    }

    // ---------------------------------------------------------------- personal learning

    @Test fun fastResponder_getsDoubleIncrement() {
        val history = (1..3).map { session(it * day, 60.0, 10, 10, 10, rir = 3, target = 8) }
        val stats = PersonalModel.statsFor(1, history, emptyList())
        assertEquals(2, stats.incrementSteps)
        val p = ProgressionEngine.prescribe(bench, scheme, history.takeLast(1), stats)
        assertEquals(65.0, p.sets.first().weightKg!!, 0.0)
    }

    @Test fun tooHeavyFeedback_makesCoachConfirmBeforeJump() {
        val fb = listOf(Feedback(1, FeedbackKind.TOO_HEAVY, day), Feedback(1, FeedbackKind.TOO_HEAVY, 2 * day))
        val stats = PersonalModel.statsFor(1, emptyList(), fb)
        assertEquals(2, stats.confirmSessions)
        val p = ProgressionEngine.prescribe(bench, scheme, listOf(session(day, 60.0, 10, 10, 10)), stats)
        assertEquals(60.0, p.sets.first().weightKg!!, 0.0) // holds once more
    }

    // ---------------------------------------------------------------- avoid an area today

    @Test fun avoidKnee_leavesOutKneeExercises_andPointsToProfessional() {
        val plan = ProgressionEngine.generate(
            CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM), // full body includes quads
            listOf(bench, squat, legExt),
            emptyMap(),
            options = SessionOptions(avoid = setOf(Joint.KNEE)),
            now = 10 * day,
        )
        assertFalse(plan.items.any { Joint.KNEE in it.exercise.stress })
        assertTrue(plan.items.any { it.exercise.id == bench.id })
        assertTrue(plan.notes.any { it.contains("Avoiding your knee today") && it.contains("health professional") })
    }

    @Test fun avoid_neverChangesLoads_onlyLeavesExercisesOut() {
        val history = mapOf(1L to listOf(ExerciseSession(1, day, listOf(SetLog(60.0, 8, 2), SetLog(60.0, 8, 2), SetLog(60.0, 8, 2)))))
        val profile = CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)
        val normal = ProgressionEngine.generate(profile, listOf(bench, squat), history, now = 10 * day)
        val avoiding = ProgressionEngine.generate(profile, listOf(bench, squat), history, options = SessionOptions(avoid = setOf(Joint.KNEE)), now = 10 * day)
        val benchNormal = normal.items.first { it.exercise.id == bench.id }.sets
        val benchAvoiding = avoiding.items.first { it.exercise.id == bench.id }.sets
        assertEquals(benchNormal, benchAvoiding)
    }

    @Test fun swapOptions_excludeAvoidedAreas() {
        val opts = SessionPlanner.swapOptions(bench, listOf(bench, dbBench, pushUp, squat), Equipment.FULL_GYM, setOf(Joint.SHOULDER), emptySet())
        assertTrue(opts.none { Joint.SHOULDER in it.stress })
    }

    // ---------------------------------------------------------------- swaps & time

    @Test fun convertLoad_barbellToDumbbell() {
        // 100 kg bench → 100 / 1.0 * 0.40 * 0.95 = 38 → floor to 2 kg steps = 38
        assertEquals(38.0, SessionPlanner.convertLoad(bench, dbBench, 100.0)!!, 0.0)
        assertEquals(0.0, SessionPlanner.convertLoad(bench, pushUp, 100.0)!!, 0.0)
        assertNull(SessionPlanner.convertLoad(bench, squat, 100.0)) // different pattern
    }

    @Test fun swapOptions_prefersSamePattern() {
        val opts = SessionPlanner.swapOptions(bench, listOf(bench, dbBench, pushUp, squat), Equipment.FULL_GYM, emptySet(), emptySet())
        assertEquals(dbBench.id, opts.first().id)
        assertFalse(opts.any { it.id == squat.id })
    }

    @Test fun timeBudget_shrinksPlan() {
        val items = (1..6).map { i ->
            val ex = ExerciseInfo(i.toLong(), "Ex$i", Muscle.entries[i], EquipType.CABLE, i <= 2, 2.5)
            PlannedExercise(ex, List(4) { PlannedSet(20.0, 10, 2) }, "", primary = i <= 2)
        }
        val before = SessionPlanner.estimateMinutes(items)
        val (fitted, notes) = SessionPlanner.fitToTime(items, 30)
        assertTrue(before > 30)
        assertTrue(SessionPlanner.estimateMinutes(fitted) <= 30 || fitted.size <= 2)
        assertTrue(fitted.count { it.primary } == 2) // main lifts kept
        assertTrue(notes.isNotEmpty())
    }

    // ---------------------------------------------------------------- day choice & forecast

    @Test fun plan_picksLeastRecentlyTrainedDay() {
        val now = 10 * day
        val history = mapOf(1L to listOf(ExerciseSession(1, now - day, listOf(SetLog(60.0, 8, 2)))))
        val plan = ProgressionEngine.generate(
            CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 4, Equipment.FULL_GYM),
            listOf(bench, squat),
            history,
            now = now,
        )
        assertEquals(DayType.LOWER, plan.day)
    }

    @Test fun forecast_risingTrend_givesEta() {
        val pts = (0..5).map { E1rmPoint(it * 7 * day, 90.0 + it * 1.5) } // +1.5 kg/week
        val f = StatsCalculator.forecast(pts, now = 35 * day)
        assertNotNull(f)
        assertFalse(f!!.flat)
        assertEquals(100.0, f.milestone!!, 0.0)
        assertEquals(1.5, f.kgPerWeek, 0.01)
    }

    @Test fun forecast_flatTrend() {
        val pts = (0..4).map { E1rmPoint(it * 7 * day, 100.0) }
        assertTrue(StatsCalculator.forecast(pts, now = 28 * day)!!.flat)
    }
}
