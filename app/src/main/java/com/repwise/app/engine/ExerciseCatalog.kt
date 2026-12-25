package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Gear
import com.repwise.app.model.Joint
import com.repwise.app.model.Joint.ELBOW
import com.repwise.app.model.Joint.HIP
import com.repwise.app.model.Joint.KNEE
import com.repwise.app.model.Joint.LOWER_BACK
import com.repwise.app.model.Joint.SHOULDER
import com.repwise.app.model.Joint.WRIST
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import com.repwise.app.model.Pattern.CORE_FLEXION
import com.repwise.app.model.Pattern.CORE_STABILITY
import com.repwise.app.model.Pattern.CURL
import com.repwise.app.model.Pattern.FLY
import com.repwise.app.model.Pattern.GLUTE_ISO
import com.repwise.app.model.Pattern.HINGE
import com.repwise.app.model.Pattern.HIP_THRUST
import com.repwise.app.model.Pattern.HORIZONTAL_PULL
import com.repwise.app.model.Pattern.HORIZONTAL_PUSH
import com.repwise.app.model.Pattern.KNEE_EXTENSION
import com.repwise.app.model.Pattern.KNEE_FLEXION
import com.repwise.app.model.Pattern.LATERAL_RAISE
import com.repwise.app.model.Pattern.LUNGE
import com.repwise.app.model.Pattern.REAR_DELT
import com.repwise.app.model.Pattern.SQUAT
import com.repwise.app.model.Pattern.TRICEPS
import com.repwise.app.model.Pattern.VERTICAL_PULL
import com.repwise.app.model.Pattern.VERTICAL_PUSH

/**
 * Coaching metadata for each exercise.
 *
 * loadFactor: typical working load relative to the pattern's reference lift (the barbell
 * version = 1.0). Dumbbell numbers are PER DUMBBELL. null = bodyweight, no load conversion.
 * These are rough population averages used only to convert loads when swapping; the
 * converted weight is rounded down a little and the coach recalibrates after one session.
 *
 * stress: joints that take meaningful load in the movement (used by "Avoid an area today").
 */
data class CatalogEntry(val pattern: Pattern, val loadFactor: Double?, val stress: Set<Joint>)

fun defaultPattern(m: Muscle): Pattern = when (m) {
    Muscle.CHEST -> HORIZONTAL_PUSH
    Muscle.BACK -> HORIZONTAL_PULL
    Muscle.QUADS -> SQUAT
    Muscle.HAMSTRINGS -> HINGE
    Muscle.GLUTES -> HIP_THRUST
    Muscle.SHOULDERS -> VERTICAL_PUSH
    Muscle.BICEPS -> CURL
    Muscle.TRICEPS -> TRICEPS
    Muscle.CORE -> CORE_STABILITY
    Muscle.CALVES -> Pattern.CALF_RAISE
}

object ExerciseCatalog {

    private fun e(p: Pattern, f: Double?, vararg j: Joint) = CatalogEntry(p, f, j.toSet())

    private val original: Map<String, CatalogEntry> = mapOf(
        // Chest
        "Barbell Bench Press" to e(HORIZONTAL_PUSH, 1.0, SHOULDER, ELBOW, WRIST),
        "Incline Dumbbell Press" to e(HORIZONTAL_PUSH, 0.35, SHOULDER, ELBOW),
        "Dumbbell Bench Press" to e(HORIZONTAL_PUSH, 0.40, SHOULDER, ELBOW),
        "Machine Chest Press" to e(HORIZONTAL_PUSH, 0.90, SHOULDER, ELBOW),
        "Push-Up" to e(HORIZONTAL_PUSH, null, SHOULDER, ELBOW, WRIST),
        "Cable Fly" to e(FLY, 1.0, SHOULDER),
        "Dumbbell Fly" to e(FLY, 1.0, SHOULDER),
        // Back
        "Barbell Row" to e(HORIZONTAL_PULL, 1.0, LOWER_BACK, ELBOW),
        "Seated Cable Row" to e(HORIZONTAL_PULL, 1.0, ELBOW),
        "One-Arm Dumbbell Row" to e(HORIZONTAL_PULL, 0.45, ELBOW),
        "Inverted Row" to e(HORIZONTAL_PULL, null, ELBOW),
        "Lat Pulldown" to e(VERTICAL_PULL, 1.0, SHOULDER, ELBOW),
        "Pull-Up" to e(VERTICAL_PULL, null, SHOULDER, ELBOW),
        "Chin-Up" to e(VERTICAL_PULL, null, SHOULDER, ELBOW),
        // Quads
        "Back Squat" to e(SQUAT, 1.0, KNEE, HIP, LOWER_BACK),
        "Leg Press" to e(SQUAT, 2.0, KNEE, HIP),
        "Goblet Squat" to e(SQUAT, 0.35, KNEE, HIP),
        "Bodyweight Squat" to e(SQUAT, null, KNEE),
        "Bulgarian Split Squat" to e(LUNGE, 1.0, KNEE, HIP),
        "Reverse Lunge" to e(LUNGE, null, KNEE, HIP),
        "Leg Extension" to e(KNEE_EXTENSION, 1.0, KNEE),
        // Hamstrings
        "Romanian Deadlift" to e(HINGE, 1.0, LOWER_BACK, HIP),
        "Dumbbell Romanian Deadlift" to e(HINGE, 0.40, LOWER_BACK, HIP),
        "Lying Leg Curl" to e(KNEE_FLEXION, 1.0, KNEE),
        "Seated Leg Curl" to e(KNEE_FLEXION, 1.1, KNEE),
        "Sliding Leg Curl" to e(KNEE_FLEXION, null, KNEE),
        // Glutes
        "Barbell Hip Thrust" to e(HIP_THRUST, 1.0, HIP),
        "Dumbbell Hip Thrust" to e(HIP_THRUST, 0.40, HIP),
        "Glute Bridge" to e(HIP_THRUST, null),
        "Cable Kickback" to e(GLUTE_ISO, 1.0, HIP),
        // Shoulders
        "Overhead Press" to e(VERTICAL_PUSH, 1.0, SHOULDER, ELBOW, LOWER_BACK),
        "Seated Dumbbell Shoulder Press" to e(VERTICAL_PUSH, 0.40, SHOULDER, ELBOW),
        "Pike Push-Up" to e(VERTICAL_PUSH, null, SHOULDER, WRIST),
        "Dumbbell Lateral Raise" to e(LATERAL_RAISE, 1.0, SHOULDER),
        "Cable Lateral Raise" to e(LATERAL_RAISE, 0.7, SHOULDER),
        "Face Pull" to e(REAR_DELT, 1.0),
        // Biceps
        "Barbell Curl" to e(CURL, 1.0, ELBOW, WRIST),
        "Dumbbell Curl" to e(CURL, 0.45, ELBOW),
        "Hammer Curl" to e(CURL, 0.50, ELBOW),
        "Cable Curl" to e(CURL, 0.90, ELBOW),
        // Triceps
        "Close-Grip Bench Press" to e(TRICEPS, 1.0, SHOULDER, ELBOW, WRIST),
        "Cable Pushdown" to e(TRICEPS, 0.45, ELBOW),
        "Overhead Dumbbell Extension" to e(TRICEPS, 0.30, ELBOW, SHOULDER),
        "Dips" to e(TRICEPS, null, SHOULDER, ELBOW),
        "Diamond Push-Up" to e(TRICEPS, null, ELBOW, WRIST),
        // Core
        "Cable Crunch" to e(CORE_FLEXION, 1.0),
        "Hanging Leg Raise" to e(CORE_FLEXION, null, SHOULDER),
        "Ab Wheel Rollout" to e(CORE_STABILITY, null, LOWER_BACK, SHOULDER),
        "Dead Bug" to e(CORE_STABILITY, null),
    )

    /** The original 49 plus the extra exercises (ExerciseCatalogMore, generated). */
    val byName: Map<String, CatalogEntry> = original + ExerciseCatalogMore.all.associate { it.name to it.entry }

    private val moreByName: Map<String, MoreExercise> = ExerciseCatalogMore.all.associateBy { it.name }

    fun lookup(name: String, muscle: Muscle): CatalogEntry =
        byName[name] ?: CatalogEntry(defaultPattern(muscle), 1.0, emptySet())

    /** Equipment kind of a built-in exercise (English name); your own exercises follow their equipment type. */
    fun gear(name: String, type: EquipType): Gear = moreByName[name]?.gear ?: Gear.of(type)

    /** Hard to learn: never offered as a swap until you've done them. You can always pick them yourself. */
    val hard: Set<String> = setOf("Pistol Squat", "Sissy Squat", "Overhead Squat", "Zercher Squat", "Toes to Bar", "Barbell Thruster", "Renegade Row", "Kettlebell Turkish Get Ups", "Dragon Flag")

    /** Dumbbell exercises where the number is per hand. The ones done with a single weight just show it. */
    fun perHand(name: String, type: EquipType): Boolean {
        if (type != EquipType.DUMBBELL) return false
        val n = I18n.english(name).lowercase()
        return oneWeight.none { it in n }
    }
    private val oneWeight = listOf("goblet", "hip thrust", "sumo", "pullover", "concentration", "one arm", "one-arm", "single arm", "single-arm", "kettlebell",
        "side bend", "decline crunch", "russian twist", "plate", "swing", "overhead tricep", "glute bridge", "preacher")

    /** Logged in seconds with no weight (plank, side plank, carries). */
    fun isTimed(name: String): Boolean = name in ExerciseCatalogMore.timed

    /** Bodyweight exercises where adding weight makes sense (a vest, a belt, dumbbells in hand, a plate). */
    val canAddWeight: Set<String> = setOf(
        "Push-Up", "Pull-Up", "Chin-Up", "Neutral Grip Pull Ups", "Wide Grip Pull Ups", "Weighted Pull-Up",
        "Dips", "Chest Dips", "Weighted Dips", "Reverse Lunge", "Walking Lunge", "Step Ups", "Split Squat", "Side Lunge",
        "Glute Bridge", "Single Leg Glute Bridge", "Single-Leg Hip Thrust", "Back Extension", "Single Leg Calf Raise",
    )

    /**
     * Reps only, no weight box: built-in bodyweight exercises that aren't loaded (core work like Dead Bug, band work,
     * mobility). Machine-assisted ones keep their weight (the assist), and your own bodyweight exercises can add weight.
     */
    fun isRepsOnly(name: String, type: EquipType, gear: Gear): Boolean =
        type == EquipType.BODYWEIGHT && gear != Gear.MACHINE && name !in canAddWeight && !isTimed(name)

    /**
     * One of the extra exercises. The coach never picks these on its own: they come in only when you choose them
     * (picker, swap, program) or once you've logged them, so automatic plans stay exactly as before.
     */
    fun isExtra(name: String): Boolean = name in moreByName
}
