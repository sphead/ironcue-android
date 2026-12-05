package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Experience
import com.repwise.app.model.Pattern
import kotlin.math.floor

enum class BaseLift { SQUAT, BENCH, DEADLIFT }

/**
 * Predicted one-rep maxes (kg) for the three base lifts, from the on-device model
 * (trained on OpenPowerlifting), already scaled from "competition lifter" to "gym-goer".
 */
data class StartingEstimates(val e1rmKg: Map<BaseLift, Double>)

/**
 * Turns base-lift estimates into a conservative first working weight for any exercise.
 *
 * The chain: base-lift max → pattern ratio (rough population averages, e.g. overhead press ≈ 65%
 * of bench) → exercise load factor (barbell vs dumbbell vs machine, from [ExerciseCatalog]) →
 * working weight for the target reps (inverse Epley) → 25% safety margin, rounded DOWN (careful first weights).
 * Only used for the very first session of an exercise; after that real logs take over.
 */
object StartingWeights {

    /** Competition data overstates gym strength; scale by experience. */
    fun populationScale(exp: Experience): Double = when (exp) {
        Experience.BEGINNER -> 0.55
        Experience.INTERMEDIATE -> 0.75
        Experience.ADVANCED -> 0.90
    }

    /** Model input for experience (proxy: how many meets a lifter has done). */
    fun experienceIndex(exp: Experience): Float = when (exp) {
        Experience.BEGINNER -> 0f
        Experience.INTERMEDIATE -> 1f
        Experience.ADVANCED -> 2f
    }

    private const val SAFETY = 0.75

    /** Base lift and ratio of the pattern's barbell reference to that lift's max. */
    private val patternRatio: Map<Pattern, Pair<BaseLift, Double>> = mapOf(
        Pattern.HORIZONTAL_PUSH to (BaseLift.BENCH to 1.00),
        Pattern.VERTICAL_PUSH to (BaseLift.BENCH to 0.65),
        Pattern.TRICEPS to (BaseLift.BENCH to 0.85),
        Pattern.FLY to (BaseLift.BENCH to 0.25),
        Pattern.LATERAL_RAISE to (BaseLift.BENCH to 0.12),
        Pattern.REAR_DELT to (BaseLift.BENCH to 0.30),
        Pattern.CURL to (BaseLift.BENCH to 0.45),
        Pattern.HORIZONTAL_PULL to (BaseLift.BENCH to 0.90),
        Pattern.VERTICAL_PULL to (BaseLift.BENCH to 0.90),
        Pattern.SQUAT to (BaseLift.SQUAT to 1.00),
        Pattern.LUNGE to (BaseLift.SQUAT to 0.25),
        Pattern.KNEE_EXTENSION to (BaseLift.SQUAT to 0.50),
        Pattern.HIP_THRUST to (BaseLift.SQUAT to 1.10),
        Pattern.GLUTE_ISO to (BaseLift.SQUAT to 0.15),
        Pattern.HINGE to (BaseLift.DEADLIFT to 0.75),
        Pattern.KNEE_FLEXION to (BaseLift.DEADLIFT to 0.30),
        Pattern.CORE_FLEXION to (BaseLift.DEADLIFT to 0.30),
        Pattern.CALF_RAISE to (BaseLift.SQUAT to 0.60),
        Pattern.SHRUG to (BaseLift.DEADLIFT to 0.55),
        Pattern.ADDUCTION to (BaseLift.SQUAT to 0.30),
        Pattern.FRONT_RAISE to (BaseLift.BENCH to 0.12),
    )

    /** First working weight in kg for [reps] with [rir] in reserve, or null if no estimate applies. */
    fun forExercise(ex: ExerciseInfo, est: StartingEstimates?, reps: Int, rir: Int): Double? {
        if (est == null || ex.equipType == EquipType.BODYWEIGHT) return null
        val (lift, ratio) = patternRatio[ex.pattern] ?: return null
        val base = est.e1rmKg[lift] ?: return null
        val factor = ex.loadFactor ?: return null
        val exerciseMax = base * ratio * factor
        val working = exerciseMax / (1.0 + (reps + rir) / 30.0) * SAFETY
        val step = ProgressionEngine.stepOf(ex)
        val rounded = floor(working / step) * step
        // A barbell can't go below the empty bar (20 kg / 45 lb).
        if (ex.equipType == EquipType.BARBELL) return maxOf(rounded, if (Units.lbs) 45 * Units.KG_PER_LB else 20.0)
        return if (rounded >= step) rounded else null
    }
}
