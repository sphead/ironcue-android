package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryTest {
    private fun s(w: Long, ex: Long, kg: Double, reps: Int) = LoggedSet(ex, w, kg, reps, null, w * 86_400_000L)
    private val infos = mapOf(
        1L to ExerciseInfo(1, "Bench", Muscle.CHEST, EquipType.BARBELL, true, 2.5),
        2L to ExerciseInfo(2, "Pushdown", Muscle.TRICEPS, EquipType.CABLE, false, 2.5),
        3L to ExerciseInfo(3, "Squat", Muscle.QUADS, EquipType.BARBELL, true, 2.5),
    )

    @Test
    fun levels() {
        assertTrue(Xp.level(0).level == 1)
        assertTrue(Xp.level(199).level == 1)
        assertTrue(Xp.level(200).level == 2)
        assertTrue(Xp.level(600).level == 3)
        val l = Xp.level(300)
        assertTrue(l.into == 100 && l.needed == 400)
        assertTrue(Xp.forWorkout(0) == 0)
        assertTrue(Xp.forWorkout(10, records = 1) == 50 + 50 + 25)
        assertTrue(Xp.forWorkout(100) == 50 + 150)
    }

    @Test
    fun comparesWithTheLastSimilarWorkout() {
        val history = listOf(
            s(1, 1, 60.0, 10), s(1, 2, 20.0, 10),   // push, 800 kg
            s(2, 3, 100.0, 5),                        // legs
        )
        val today = listOf(s(3, 1, 60.0, 10), s(3, 1, 60.0, 10), s(3, 2, 30.0, 10))
        val f = WorkoutSummary.compute(today, history, infos, records = 1)
        assertTrue(f.previousVolumeKg == 800.0)
        assertTrue(f.changePct == 88) // 1500 vs 800
        assertTrue(f.topMuscles.first() == Muscle.CHEST)
        assertTrue(f.sets == 3)
        assertTrue(f.xpGained == 50 + 15 + 25)
        assertTrue(f.levelBefore.total == Xp.fromHistory(history))
    }

    @Test
    fun noComparisonForANewKindOfWorkout() {
        val f = WorkoutSummary.compute(listOf(s(3, 3, 100.0, 5)), listOf(s(1, 1, 60.0, 10)), infos, 0)
        assertTrue(f.previousVolumeKg == null && f.changePct == null)
    }
}
