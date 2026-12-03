package com.repwise.app.engine

import com.repwise.app.data.SeedExercises
import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Gear
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import com.repwise.app.model.allowsGear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ~200-exercise library: data integrity and how the coach treats the extra exercises. */
class LibraryTest {

    private val day = 24 * 3_600_000L

    /** The whole built-in library as the coach sees it, ids 1..n in seed order (like a fresh install). */
    private val library: List<ExerciseInfo> = SeedExercises.all.mapIndexed { i, e -> e.copy(id = i + 1L).toInfo() }

    @Test fun libraryIsComplete() {
        assertEquals(203, SeedExercises.all.size)
        assertEquals(203, SeedExercises.all.map { it.name.lowercase() }.toSet().size)
        // The original 49 come first, unchanged, so existing installs keep their ids.
        assertEquals("Barbell Bench Press", SeedExercises.all.first().name)
        assertEquals("Dead Bug", SeedExercises.all[48].name)
        assertTrue(SeedExercises.all.take(49).none { ExerciseCatalog.isExtra(it.name) })
        assertTrue(SeedExercises.all.drop(49).all { ExerciseCatalog.isExtra(it.name) })
        // Every built-in exercise has coaching data and a how-to.
        for (e in SeedExercises.all) {
            assertNotNull(e.name, ExerciseCatalog.byName[e.name])
            assertNotNull(e.name, ExerciseHowTo.byName[e.name])
        }
    }

    @Test fun timedExercisesCarryNoWeight() {
        val timed = library.filter { it.timed }.map { it.name }.toSet()
        assertEquals(setOf("Plank", "Side Plank", "Dumbbell Farmer's Walk"), timed)
        assertTrue(library.filter { it.timed }.all { it.loadFactor == null })
    }

    @Test fun gearAndEquipmentAgree() {
        val kb = library.first { it.name == "Kettlebell Swing" }
        assertEquals(Gear.KETTLEBELL, kb.gear)
        assertEquals(EquipType.DUMBBELL, kb.equipType)
        assertEquals(Gear.SMITH, library.first { it.name == "Smith Machine Squat" }.gear)
        assertEquals(Gear.BAND, library.first { it.name == "Band Pull Apart" }.gear)
        // A dumbbell home setup has no kettlebells or bands; bodyweight-only has neither.
        assertFalse(Equipment.DUMBBELLS.allowsGear(Gear.KETTLEBELL))
        assertFalse(Equipment.BODYWEIGHT.allowsGear(Gear.BAND))
        assertTrue(Equipment.FULL_GYM.allowsGear(Gear.SMITH))
        assertEquals(Muscle.CALVES, library.first { it.name == "Standing Calf Raise" }.muscle)
    }

    @Test fun coachNeverPicksExtraExercisesOnItsOwn() {
        val profile = CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)
        // Every day type, fresh user and user with history on the original lifts.
        val original = library.filter { !it.extra }
        val history = original.associate { ex -> ex.id to listOf(ExerciseSession(ex.id, day, listOf(SetLog(20.0, 10, 2)))) }
        for (h in listOf(emptyMap(), history)) {
            for (d in DayType.entries) {
                val plan = ProgressionEngine.generate(profile, library, h, options = SessionOptions(forcedDay = d), now = 10 * day)
                assertTrue("$d: ${plan.items.map { it.exercise.name }}", plan.items.none { it.exercise.extra })
            }
        }
    }

    @Test fun extraExerciseYouLoggedCanComeBack() {
        val profile = CoachProfile(Goal.HYPERTROPHY, Experience.INTERMEDIATE, 3, Equipment.FULL_GYM)
        val hack = library.first { it.name == "Hack Squat" }
        // Logged the hack squat many times, nothing else: it's the quads pick with the most history.
        val history = mapOf(hack.id to (1..5).map { ExerciseSession(hack.id, it * day, listOf(SetLog(100.0, 8, 2))) })
        val plan = ProgressionEngine.generate(profile, library, history, options = SessionOptions(forcedDay = DayType.LEGS), now = 10 * day)
        assertTrue(plan.items.any { it.exercise.id == hack.id })
    }

    @Test fun timedPrescriptionCountsSeconds() {
        val plank = library.first { it.name == "Plank" }
        val sch = ProgressionEngine.Scheme(6, 10, 3, 2)
        val first = ProgressionEngine.prescribe(plank, sch, emptyList())
        assertTrue(first.sets.all { it.weightKg == 0.0 && it.reps == ProgressionEngine.TIMED_START })
        val next = ProgressionEngine.prescribe(plank, sch, listOf(ExerciseSession(plank.id, day, listOf(SetLog(0.0, 40, null), SetLog(0.0, 35, null)))))
        assertTrue(next.sets.all { it.reps == 40 })
        val capped = ProgressionEngine.prescribe(plank, sch, listOf(ExerciseSession(plank.id, day, listOf(SetLog(0.0, 120, null)))))
        assertTrue(capped.sets.all { it.reps == ProgressionEngine.TIMED_CAP })
        // Too-short holds start again from the bottom.
        val short = ProgressionEngine.prescribe(plank, sch, listOf(ExerciseSession(plank.id, day, listOf(SetLog(0.0, 5, null)))))
        assertTrue(short.sets.all { it.reps == ProgressionEngine.TIMED_START })
    }

    @Test fun swapOptionsRespectGear() {
        val hack = library.first { it.name == "Hack Squat" }
        val home = SessionPlanner.swapOptions(hack, library, Equipment.DUMBBELLS, emptySet(), emptySet())
        assertTrue(home.isNotEmpty())
        assertTrue(home.all { Equipment.DUMBBELLS.allowsGear(it.gear) })
        assertTrue(home.none { it.gear == Gear.KETTLEBELL })
    }

    @Test fun pickerSearchAndFilters() {
        val entities = SeedExercises.all.mapIndexed { i, e -> e.copy(id = i + 1L) }
        val infos = entities.associate { it.id to it.toInfo() }
        val keys = entities.associate { it.id to ExerciseSearch.fold(it.name) }
        fun names(q: String, m: Muscle? = null, g: Gear? = null, gym: Equipment? = null) =
            ExerciseSearch.filter(entities, infos, keys, q, m, g, gym).map { it.name }
        assertEquals("developpe couche", ExerciseSearch.fold("Développé-couché"))
        // Words in any order, case and punctuation ignored.
        assertTrue("Smith Machine Squat" in names("squat SMITH"))
        assertTrue(names("calf").all { it.contains("Calf") })
        assertEquals(entities.count { it.muscle == Muscle.CALVES }, names("", m = Muscle.CALVES).size)
        assertTrue(names("", g = Gear.KETTLEBELL).all { it.startsWith("Kettlebell") || it.contains("Kettlebell") })
        // My gym (dumbbells at home): no machines, cables, barbells, kettlebells or bands.
        val home = ExerciseSearch.filter(entities, infos, keys, "", null, null, Equipment.DUMBBELLS)
        assertTrue(home.isNotEmpty())
        assertTrue(home.all { infos[it.id]!!.gear in setOf(Gear.DUMBBELL, Gear.BODYWEIGHT) })
        assertTrue(names("zzzz").isEmpty())
    }
}
