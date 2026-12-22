package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Weight-jump cap, careful first weights and the big-lift safety line. */
class LaunchSafetyTest {
    private val squat = ExerciseInfo(1, "Barbell Back Squat", Muscle.QUADS, EquipType.BARBELL, true, 2.5, pattern = Pattern.SQUAT, loadFactor = 1.0)
    private val deadlift = ExerciseInfo(2, "Barbell Deadlift", Muscle.HAMSTRINGS, EquipType.BARBELL, true, 2.5, pattern = Pattern.HINGE, loadFactor = 1.0)
    private val curl = ExerciseInfo(3, "Dumbbell Curl", Muscle.BICEPS, EquipType.DUMBBELL, false, 2.0, pattern = Pattern.CURL, loadFactor = 0.2)
    private val scheme = ProgressionEngine.Scheme(6, 10, 3, 2)

    private fun session(t: Long, w: Double, reps: Int, rir: Int? = 2) = ExerciseSession(t, t, List(3) { SetLog(w, reps, rir) })

    private fun <T> kg(block: () -> T): T {
        val before = Units.lbs
        Units.lbs = false
        try { return block() } finally { Units.lbs = before }
    }

    @Test fun maxJump_isAbout10PercentButAtLeastOneStep() {
        assertEquals(10.0, ProgressionEngine.maxJump(100.0, 2.5), 0.0)
        assertEquals(5.0, ProgressionEngine.maxJump(57.5, 2.5), 0.0) // 5.75 → 5
        assertEquals(2.0, ProgressionEngine.maxJump(10.0, 2.0), 0.0) // 1 → at least one step
    }

    @Test fun easyDoubleJump_isCappedNear10Percent() = kg {
        // 10 kg dumbbell, very easy (RIR 5 → double jump = 4 kg = 40%): capped to one step.
        val p = ProgressionEngine.prescribe(curl, scheme, listOf(session(1, 10.0, 10, 5)))
        assertEquals(12.0, p.sets.first().weightKg!!, 0.0)
        assertTrue(p.reason.contains("10%"))
    }

    @Test fun normalJump_unchanged() = kg {
        val p = ProgressionEngine.prescribe(squat, scheme, listOf(session(1, 100.0, 10)))
        assertEquals(102.5, p.sets.first().weightKg!!, 0.0)
        assertTrue(!p.reason.contains("10%"))
    }

    @Test fun deloadReturn_isCapped() = kg {
        // 100 → 80 (a 20% deload): back up to at most 88 today.
        val p = ProgressionEngine.prescribe(squat, scheme, listOf(session(2, 80.0, 8), session(1, 100.0, 8)))
        assertEquals(87.5, p.sets.first().weightKg!!, 0.0)
        val small = ProgressionEngine.prescribe(squat, scheme, listOf(session(2, 92.5, 8), session(1, 100.0, 8)))
        assertEquals(100.0, small.sets.first().weightKg!!, 0.0)
    }

    @Test fun poundReason_namesTheWeightOnTheCard() {
        val before = Units.lbs
        Units.lbs = true
        try {
            // Weights logged in kg don't land on 5 lb steps: the words must still match the planned weight.
            for (top in listOf(51.0, 52.0, 53.3)) {
                val p = ProgressionEngine.prescribe(squat, scheme, listOf(session(2, top, 8), session(1, 57.5, 8)))
                assertTrue(p.reason, p.reason.contains(Units.w(p.sets.first().weightKg!!)))
            }
        } finally { Units.lbs = before }
    }

    @Test fun firstTimeBarbell_withoutEstimate_isTheEmptyBar() = kg {
        val p = ProgressionEngine.prescribe(squat, scheme, emptyList())
        assertEquals(20.0, p.sets.first().weightKg!!, 0.0)
        assertTrue(p.reason.contains("empty bar"))
    }

    @Test fun firstTimeOther_withoutEstimate_saysStartLight() = kg {
        val p = ProgressionEngine.prescribe(curl, scheme, emptyList())
        assertNull(p.sets.first().weightKg)
        assertTrue(p.reason.contains("start light"))
    }

    @Test fun safetyLine_onBigBarbellLiftsOnly() = kg {
        assertTrue(ProgressionEngine.prescribe(squat, scheme, listOf(session(1, 60.0, 8))).reason.contains("safety bars or a spotter"))
        assertTrue(ProgressionEngine.prescribe(deadlift, scheme, listOf(session(1, 60.0, 8))).reason.contains("form breaks"))
        assertNull(ProgressionEngine.safetyLine(curl))
        assertTrue(!ProgressionEngine.prescribe(curl, scheme, listOf(session(1, 10.0, 8))).reason.contains("form breaks"))
    }
}

class ReviewRulesTest {
    @Test fun atMostTwice_60DaysApart() {
        val day = 86_400_000L
        assertTrue(ReviewRules.shouldAsk(0, 0, 1000))
        assertTrue(!ReviewRules.shouldAsk(1, 0, 59 * day))
        assertTrue(ReviewRules.shouldAsk(1, 0, 60 * day))
        assertTrue(!ReviewRules.shouldAsk(2, 0, 999 * day))
    }
}
