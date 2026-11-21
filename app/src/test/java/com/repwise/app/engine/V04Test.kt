package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Experience
import com.repwise.app.model.Joint
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V04Test {
    private val bench = ExerciseInfo(
        1, "Barbell Bench Press", Muscle.CHEST, EquipType.BARBELL, true, 2.5,
        pattern = Pattern.HORIZONTAL_PUSH, loadFactor = 1.0, stress = setOf(Joint.SHOULDER),
    )
    private val dbPress = ExerciseInfo(
        2, "Seated Dumbbell Shoulder Press", Muscle.SHOULDERS, EquipType.DUMBBELL, true, 2.0,
        pattern = Pattern.VERTICAL_PUSH, loadFactor = 0.40,
    )
    private val pushUp = ExerciseInfo(3, "Push-Up", Muscle.CHEST, EquipType.BODYWEIGHT, true, 2.5)
    private val scheme = ProgressionEngine.Scheme(6, 10, 3, 2)
    private val est = StartingEstimates(mapOf(BaseLift.SQUAT to 100.0, BaseLift.BENCH to 80.0, BaseLift.DEADLIFT to 120.0))

    private fun <T> withLbs(on: Boolean, block: () -> T): T {
        val before = Units.lbs
        Units.lbs = on
        try { return block() } finally { Units.lbs = before }
    }

    @Test fun startingWeight_benchIsConservative() = withLbs(false) {
        // 80 kg max → 80 / (1 + 12/30) = 57.1 → ×0.85 = 48.6 → floor to 2.5 = 47.5
        assertEquals(47.5, StartingWeights.forExercise(bench, est, 10, 2)!!, 0.0)
    }

    @Test fun startingWeight_dumbbellPerHand() = withLbs(false) {
        // 80 × 0.65 × 0.40 = 20.8 → /1.4 = 14.86 → ×0.85 = 12.6 → floor to 2 = 12
        assertEquals(12.0, StartingWeights.forExercise(dbPress, est, 10, 2)!!, 0.0)
    }

    @Test fun startingWeight_nullWithoutEstimatesOrForBodyweight() = withLbs(false) {
        assertNull(StartingWeights.forExercise(bench, null, 10, 2))
        assertNull(StartingWeights.forExercise(pushUp, est, 10, 2))
    }

    @Test fun prescribe_usesEstimateForFirstSession() = withLbs(false) {
        val p = ProgressionEngine.prescribe(bench, scheme, emptyList(), null, est)
        assertEquals(47.5, p.sets.first().weightKg!!, 0.0)
        assertTrue(p.reason.contains("First time"))
    }

    @Test fun populationScale_beginnerLowest() {
        assertTrue(StartingWeights.populationScale(Experience.BEGINNER) < StartingWeights.populationScale(Experience.ADVANCED))
    }

    @Test fun lbs_prescriptionsLandOnFivePoundSteps() = withLbs(true) {
        val s = ExerciseSession(1, 1, listOf(SetLog(60.0, 10, 2), SetLog(60.0, 10, 2), SetLog(60.0, 10, 2)))
        val p = ProgressionEngine.prescribe(bench, scheme, listOf(s))
        val lb = p.sets.first().weightKg!! * Units.LB_PER_KG
        assertEquals(0.0, Math.round(lb * 1000) / 1000.0 % 5.0, 1e-6)
        assertEquals("135 lb", Units.w(p.sets.first().weightKg!!)) // 60 kg ≈ 132.3 lb, +5 lb = 137.3 → nearest plate step 135 lb
    }

    @Test fun units_formatting() {
        withLbs(false) { assertEquals("62.5 kg", Units.w(62.5)) }
        withLbs(true) { assertEquals("135 lb", Units.w(135 * Units.KG_PER_LB)) }
        withLbs(true) { assertEquals(100.0, Units.fromDisplay(220.462) , 0.01) }
    }

    @Test fun forecast_lbsMilestoneIsRoundPounds() = withLbs(true) {
        val day = 24 * 3_600_000L
        val pts = (0..5).map { E1rmPoint(it * 7 * day, 90.0 + it * 1.5) } // 97.5 kg ≈ 215 lb
        val f = StatsCalculator.forecast(pts, now = 35 * day)
        assertNotNull(f)
        assertEquals(225.0, f!!.milestone!! * Units.LB_PER_KG, 0.01)
    }
}
