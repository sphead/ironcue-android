package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramCatalogTest {
    init { Units.lbs = false }

    private fun equip(n: String) = when {
        n.startsWith("Barbell") || n in setOf("Back Squat", "Overhead Press", "Romanian Deadlift", "Close-Grip Bench Press") -> EquipType.BARBELL
        n.contains("Dumbbell") || n.startsWith("Goblet") || n.startsWith("Hammer") || n.startsWith("Bulgarian") || n.startsWith("Incline") -> EquipType.DUMBBELL
        n.startsWith("Cable") || n.contains("Pulldown") || n == "Face Pull" || n == "Seated Cable Row" -> EquipType.CABLE
        n.contains("Machine") || n.contains("Leg ") || n.startsWith("Lying") || n.startsWith("Seated Leg") -> EquipType.MACHINE
        else -> EquipType.BODYWEIGHT
    }

    private val exercises = ExerciseCatalog.byName.entries.mapIndexed { i, (n, c) ->
        ExerciseInfo(i + 1L, n, (Muscle.entries.firstOrNull { defaultPattern(it) == c.pattern } ?: Muscle.CORE), equip(n), true, 2.5, c.pattern,
            if (equip(n) == EquipType.BODYWEIGHT) null else 1.0, c.stress)
    }.let { list -> list }

    private val ppl = ProgramCatalog.byId("push_pull_legs")!!
    private val ul = ProgramCatalog.byId("upper_lower_12")!!

    @Test fun everySlotNamesARealExercise() {
        ProgramCatalog.all.forEach { p ->
            p.days.flatMap { it.slots }.flatMap { it.names }.forEach { n ->
                assertTrue("${p.id}: $n", ExerciseCatalog.byName.containsKey(n))
            }
            p.rotations.values.flatten().forEach { assertTrue(it in p.days.indices) }
        }
    }

    @Test fun twentyProgramsFiveFree() {
        assertEquals(20, ProgramCatalog.all.size)
        assertEquals(20, ProgramCatalog.all.map { it.id }.toSet().size)
        assertEquals(setOf("first_steps", "busy_week", "push_pull_legs", "no_equipment", "machine_start"), ProgramCatalog.all.filter { it.free }.map { it.id }.toSet())
        assertEquals(ProgramArt.entries.toSet(), ProgramCatalog.all.map { it.art }.toSet())
        assertFalse(ProgramCatalog.canUse(ul, pro = false))
        assertTrue(ProgramCatalog.canUse(ul, pro = true))
        assertTrue(ProgramCatalog.canUse(ppl, pro = false))
    }

    @Test fun progressCountsWorkoutsNotWeeks() {
        var a = ProgramCatalog.start(ppl, 3, 0)
        assertEquals("Push", ProgramCatalog.progress(ppl, a).day.englishTitle)
        a = ProgramCatalog.advance(a)
        assertEquals("Pull", ProgramCatalog.progress(ppl, a).day.englishTitle)
        a = a.copy(completed = 3)
        val pr = ProgramCatalog.progress(ppl, a)
        assertEquals(2, pr.week); assertEquals(1, pr.dayInWeek); assertEquals("Push", pr.day.englishTitle)
        // 6 days a week: twice through, still 12 weeks
        val six = ProgramCatalog.start(ppl, 6, 0).copy(completed = 5)
        assertEquals(1, ProgramCatalog.progress(ppl, six).week)
        assertEquals("Legs", ProgramCatalog.progress(ppl, six).day.englishTitle)
        assertEquals(2, ProgramCatalog.progress(ppl, six.copy(completed = 6)).week)
    }

    @Test fun unknownDayCountFallsBack() {
        assertEquals(3, ProgramCatalog.start(ppl, 5, 0).daysPerWeek)
    }

    @Test fun finishedAfterLastWeek() {
        val a = ProgramCatalog.start(ul, 4, 0).copy(completed = 48)
        val pr = ProgramCatalog.progress(ul, a)
        assertTrue(pr.finished); assertEquals(12, pr.week); assertEquals(1.0, pr.fraction, 0.001)
        assertFalse(pr.deload)
        val busy = ProgramCatalog.byId("busy_week")!!
        assertFalse(ProgramCatalog.progress(busy, ProgramCatalog.start(busy, 2, 0).copy(completed = 500)).finished)
    }

    @Test fun phasesAndDeloads() {
        val start = ProgramCatalog.start(ul, 4, 0)
        val w1 = ProgramCatalog.dayPlan(ul, start, Experience.INTERMEDIATE)
        assertEquals(6, w1.slots.first().repMin); assertFalse(w1.deload)
        val w4 = ProgramCatalog.dayPlan(ul, start.copy(completed = 12), Experience.INTERMEDIATE)
        assertTrue(w4.deload)
        val w5 = ProgramCatalog.dayPlan(ul, start.copy(completed = 16), Experience.INTERMEDIATE)
        assertEquals(4, w5.slots.first().repMin); assertEquals(8, w5.slots.first().repMax)
        val w9 = ProgramCatalog.dayPlan(ul, start.copy(completed = 32), Experience.INTERMEDIATE)
        assertEquals(3, w9.slots.first().repMin)
        val sf = ProgramCatalog.byId("strength_foundations")!!
        val late = ProgramCatalog.dayPlan(sf, ProgramCatalog.start(sf, 3, 0).copy(completed = 18), Experience.BEGINNER)
        assertEquals(3, late.slots.first().repMax)
    }

    @Test fun beginnersGetOneSetFewerOnIntermediatePrograms() {
        val a = ProgramCatalog.start(ppl, 3, 0)
        assertEquals(4, ProgramCatalog.dayPlan(ppl, a, Experience.INTERMEDIATE).slots.first().sets)
        assertEquals(3, ProgramCatalog.dayPlan(ppl, a, Experience.BEGINNER).slots.first().sets)
        val cb = ProgramCatalog.byId("comeback")!!
        assertEquals(3, ProgramCatalog.dayPlan(cb, ProgramCatalog.start(cb, 3, 0).copy(completed = 6), Experience.BEGINNER).slots.first().sets)
    }

    @Test fun quizPicks() {
        fun best(g: QuizGoal, d: Int, e: Equipment = Equipment.FULL_GYM, x: Experience = Experience.INTERMEDIATE) =
            ProgramCatalog.recommend(QuizAnswers(g, d, e, x)).best
        assertEquals("comeback", best(QuizGoal.RETURN, 3).program.id)
        assertEquals("busy_week", best(QuizGoal.MUSCLE, 2).program.id)
        assertEquals("glute_focus", best(QuizGoal.GLUTES, 4).program.id)
        assertEquals(4, best(QuizGoal.GLUTES, 4).daysPerWeek)
        assertEquals("lean_strong", best(QuizGoal.LEAN, 3).program.id)
        assertEquals("dumbbells_only", best(QuizGoal.MUSCLE, 3, Equipment.DUMBBELLS).program.id)
        assertEquals("first_steps", best(QuizGoal.MUSCLE, 3, x = Experience.BEGINNER).program.id)
        assertEquals("upper_lower_12", best(QuizGoal.MUSCLE, 4).program.id)
        val six = best(QuizGoal.MUSCLE, 6)
        assertEquals("push_pull_legs", six.program.id); assertEquals(6, six.daysPerWeek)
        assertEquals("strength_foundations", best(QuizGoal.STRENGTH, 3).program.id)
        val home = ProgramCatalog.recommend(QuizAnswers(QuizGoal.MUSCLE, 3, Equipment.DUMBBELLS, Experience.INTERMEDIATE))
        assertEquals(2, home.alternatives.size)
        assertTrue(home.alternatives.all { it.program.needs != Equipment.FULL_GYM })
    }

    @Test fun coachBuildsTheProgramDayWithItsOwnWeights() {
        val profile = CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)
        val pull = ProgramCatalog.dayPlan(ppl, ProgramCatalog.start(ppl, 3, 0).copy(completed = 1), Experience.INTERMEDIATE)
        val row = exercises.first { it.name == "Barbell Row" }
        val now = 100L * 24 * 3_600_000
        val history = mapOf(row.id to listOf(ExerciseSession(row.id, now - 3 * 24 * 3_600_000L, List(4) { SetLog(60.0, 10, 2) })))
        val plan = ProgressionEngine.generate(profile, exercises, history, options = SessionOptions(programDay = pull), now = now)
        assertEquals("Pull", plan.title)
        assertEquals(listOf("Barbell Row", "Lat Pulldown", "Face Pull", "Barbell Curl", "Hammer Curl"), plan.items.map { it.exercise.name })
        val first = plan.items.first()
        assertEquals(4, first.sets.size)
        assertTrue(first.primary)
        assertNotNull(first.sets.first().weightKg)
        assertTrue(first.sets.first().weightKg!! >= 60.0)
        assertTrue(plan.notes.first().contains("week 1 of 12"))
        assertNotNull(plan.program)
    }

    @Test fun dumbbellsOnlyFallsBackToSameMovement() {
        val profile = CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.DUMBBELLS)
        val push = ProgramCatalog.dayPlan(ppl, ProgramCatalog.start(ppl, 3, 0), Experience.INTERMEDIATE)
        val plan = ProgressionEngine.generate(profile, exercises, emptyMap(), options = SessionOptions(programDay = push))
        assertEquals("Dumbbell Bench Press", plan.items.first().exercise.name)
        assertTrue(plan.items.none { it.exercise.equipType == EquipType.CABLE || it.exercise.equipType == EquipType.BARBELL })
    }

    @Test fun deloadWeekIsLighter() {
        val profile = CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)
        val bench = exercises.first { it.name == "Barbell Bench Press" }
        val now = 100L * 24 * 3_600_000
        val history = mapOf(bench.id to listOf(ExerciseSession(bench.id, now - 2 * 24 * 3_600_000L, List(4) { SetLog(80.0, 8, 2) })))
        val start = ProgramCatalog.start(ppl, 3, 0)
        val normal = ProgressionEngine.generate(profile, exercises, history, options = SessionOptions(programDay = ProgramCatalog.dayPlan(ppl, start.copy(completed = 3), Experience.INTERMEDIATE)), now = now)
        val light = ProgressionEngine.generate(profile, exercises, history, options = SessionOptions(programDay = ProgramCatalog.dayPlan(ppl, start.copy(completed = 15), Experience.INTERMEDIATE)), now = now)
        assertTrue(light.program!!.deload)
        assertTrue(light.items.first().sets.size < normal.items.first().sets.size)
        assertTrue(light.items.first().sets.first().weightKg!! < normal.items.first().sets.first().weightKg!!)
        assertNull(normal.notes.firstOrNull { it.startsWith("Lighter week") })
    }

    @Test fun trialIsFiveWorkoutsOnOneProgram() {
        val day = 24L * 3_600_000
        // New trials come from the store (1 week of Pro); old in-app trials keep running.
        assertFalse(ProgramCatalog.canStartTrial(ul, pro = false, trial = null))
        assertFalse(ProgramCatalog.canStartTrial(ppl, pro = false, trial = null))   // free anyway
        assertFalse(ProgramCatalog.canStartTrial(ul, pro = true, trial = null))
        val t = ProgramTrial(ul.id, 0)
        assertFalse(ProgramCatalog.canStartTrial(ProgramCatalog.byId("glute_focus")!!, pro = false, trial = t))
        assertTrue(ProgramCatalog.canFollow(ul, pro = false, trial = t, now = 20 * day))   // days don't matter…
        assertTrue(ProgramCatalog.canFollow(ul, pro = false, trial = t.copy(workouts = 4), now = day))
        assertEquals(1, ProgramCatalog.trialWorkoutsLeft(t.copy(workouts = 4)))
        assertFalse(ProgramCatalog.canFollow(ul, pro = false, trial = t.copy(workouts = 5), now = day))   // …workouts do
        assertFalse(ProgramCatalog.canFollow(ul, pro = false, trial = t, now = 61 * day))   // with an outer limit
        assertFalse(ProgramCatalog.canFollow(ProgramCatalog.byId("glute_focus")!!, pro = false, trial = t, now = day))
        assertTrue(ProgramCatalog.canFollow(ul, pro = false, trial = null, now = 0, crewUnlocked = true))
        assertEquals(1, ProgramCatalog.previewFullDays(ul, pro = false))
        assertEquals(Int.MAX_VALUE, ProgramCatalog.previewFullDays(ppl, pro = false))
    }

    @Test fun strongerPartnerGetsABonusBlockWhenTogether() {
        val fs = ProgramCatalog.byId("first_steps")!!
        val alone = ProgramCatalog.start(fs, 3, 0)
        val together = alone.copy(together = true)
        assertEquals(0, ProgramCatalog.dayPlan(fs, alone, Experience.ADVANCED).bonusCount)
        assertEquals(0, ProgramCatalog.dayPlan(fs, together, Experience.BEGINNER).bonusCount)
        val me = ProgramCatalog.dayPlan(fs, together, Experience.INTERMEDIATE)
        assertEquals(2, me.bonusCount)
        assertTrue(me.slots.takeLast(2).all { it.bonus })
        assertTrue(fs.days[0].slots.map { it.names } == me.slots.dropLast(2).map { it.names })
        // Intermediate program: only advanced lifters get a bonus.
        assertEquals(0, ProgramCatalog.dayPlan(ppl, ProgramCatalog.start(ppl, 3, 0).copy(together = true), Experience.INTERMEDIATE).bonusCount)
        assertEquals(2, ProgramCatalog.dayPlan(ppl, ProgramCatalog.start(ppl, 3, 0).copy(together = true), Experience.ADVANCED).bonusCount)
        val profile = CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)
        val plan = ProgressionEngine.generate(profile, exercises, emptyMap(), options = SessionOptions(programDay = me))
        assertTrue(plan.notes.any { it.contains("Bonus block") })
        assertEquals(fs.days[0].slots.size + 2, plan.items.size)
    }

    @Test fun joinTheirWorkoutUsesTheirExercisesAndYourRepRange() {
        val j = ProgramCatalog.joinPlan("Priya", listOf("Goblet Squat" to 3, "barbell bench press" to null, "Goblet Squat" to 2, "Made-up Move" to 4))
        assertTrue(j.joined)
        assertEquals(3, j.slots.size)
        val profile = CoachProfile(Goal.STRENGTH, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)
        val plan = ProgressionEngine.generate(profile, exercises, emptyMap(), options = SessionOptions(programDay = j))
        assertEquals("Priya's workout", plan.title)
        assertEquals(listOf("Goblet Squat", "Barbell Bench Press"), plan.items.map { it.exercise.name })
        assertEquals(3, plan.items[0].sets.size)
        assertTrue(plan.notes.any { it.contains("extra session") })
    }

    @Test fun newProgramsAreValid() {
        val gear = ExerciseCatalogMore.all.associate { it.name to it.equipType }
        val ids = listOf("no_equipment", "machine_start", "power_base", "full_body_plus", "five_day_split",
            "upper_body_builder", "back_posture", "runner_strength", "easy_joints", "athletic_base")
        for (id in ids) {
            val p = ProgramCatalog.byId(id)!!
            assertTrue(id, p.days.isNotEmpty() && p.days.all { it.slots.size in 4..6 })
            p.days.flatMap { it.slots }.forEach { s ->
                assertTrue("$id sets", s.sets in 2..5); assertTrue("$id reps", s.repMin in 2..20 && s.repMax >= s.repMin)
                s.names.forEach { n -> assertTrue("$id timed $n", !ExerciseCatalog.isTimed(n)) }
            }
            assertTrue(id, BodyMap.goals.any { id in it.programIds })
            p.deloadWeeks.forEach { w -> assertTrue(p.weeks != null && w <= p.weeks!!) }
            assertTrue(p.line.isNotBlank())
        }
        // No Equipment: only bodyweight moves.
        ProgramCatalog.byId("no_equipment")!!.days.flatMap { it.slots }.flatMap { it.names }.forEach { n ->
            assertTrue(n, (gear[n] ?: equip(n)) == EquipType.BODYWEIGHT)
        }
        // Easy on Joints: never a barbell, always some reps in reserve.
        ProgramCatalog.byId("easy_joints")!!.days.flatMap { it.slots }.forEach { s ->
            assertTrue(s.rir >= 3); s.names.forEach { n -> assertTrue(n, (gear[n] ?: equip(n)) != EquipType.BARBELL) }
        }
        val bw = QuizAnswers(QuizGoal.GENERAL, 3, Equipment.BODYWEIGHT, Experience.BEGINNER)
        assertEquals("no_equipment", ProgramCatalog.recommend(bw).best.program.id)
    }
}
