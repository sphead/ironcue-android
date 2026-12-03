package com.repwise.app.data

import com.repwise.app.model.EquipType
import com.repwise.app.model.EquipType.BARBELL
import com.repwise.app.model.EquipType.BODYWEIGHT
import com.repwise.app.model.EquipType.CABLE
import com.repwise.app.model.EquipType.DUMBBELL
import com.repwise.app.model.EquipType.MACHINE
import com.repwise.app.model.Muscle
import com.repwise.app.model.Muscle.BACK
import com.repwise.app.model.Muscle.BICEPS
import com.repwise.app.model.Muscle.CHEST
import com.repwise.app.model.Muscle.CORE
import com.repwise.app.model.Muscle.GLUTES
import com.repwise.app.model.Muscle.HAMSTRINGS
import com.repwise.app.model.Muscle.QUADS
import com.repwise.app.model.Muscle.SHOULDERS
import com.repwise.app.model.Muscle.TRICEPS

/** Built-in exercise library inserted on first launch. */
object SeedExercises {

    private fun ex(name: String, muscle: Muscle, type: EquipType, compound: Boolean): ExerciseEntity {
        val increment = when (type) {
            BARBELL -> 2.5
            DUMBBELL -> 2.0
            MACHINE, CABLE -> 2.5
            BODYWEIGHT -> 2.5 // only used once the user adds external load
        }
        return ExerciseEntity(name = name, muscle = muscle, equipType = type, isCompound = compound, incrementKg = increment)
    }

    /** The original 49 followed by the extra exercises (in that order, so the original ones keep their ids). */
    val all: List<ExerciseEntity> by lazy {
        original + com.repwise.app.engine.ExerciseCatalogMore.all.map {
            ExerciseEntity(name = it.name, muscle = it.muscle, equipType = it.equipType, isCompound = it.compound, incrementKg = it.incrementKg)
        }
    }

    private val original: List<ExerciseEntity> = listOf(
        // Chest
        ex("Barbell Bench Press", CHEST, BARBELL, true),
        ex("Incline Dumbbell Press", CHEST, DUMBBELL, true),
        ex("Dumbbell Bench Press", CHEST, DUMBBELL, true),
        ex("Machine Chest Press", CHEST, MACHINE, true),
        ex("Cable Fly", CHEST, CABLE, false),
        ex("Dumbbell Fly", CHEST, DUMBBELL, false),
        ex("Push-Up", CHEST, BODYWEIGHT, true),
        // Back
        ex("Barbell Row", BACK, BARBELL, true),
        ex("Lat Pulldown", BACK, CABLE, true),
        ex("Seated Cable Row", BACK, CABLE, true),
        ex("One-Arm Dumbbell Row", BACK, DUMBBELL, true),
        ex("Pull-Up", BACK, BODYWEIGHT, true),
        ex("Chin-Up", BACK, BODYWEIGHT, true),
        ex("Inverted Row", BACK, BODYWEIGHT, true),
        // Quads
        ex("Back Squat", QUADS, BARBELL, true),
        ex("Leg Press", QUADS, MACHINE, true),
        ex("Goblet Squat", QUADS, DUMBBELL, true),
        ex("Bulgarian Split Squat", QUADS, DUMBBELL, true),
        ex("Leg Extension", QUADS, MACHINE, false),
        ex("Bodyweight Squat", QUADS, BODYWEIGHT, true),
        ex("Reverse Lunge", QUADS, BODYWEIGHT, true),
        // Hamstrings
        ex("Romanian Deadlift", HAMSTRINGS, BARBELL, true),
        ex("Dumbbell Romanian Deadlift", HAMSTRINGS, DUMBBELL, true),
        ex("Lying Leg Curl", HAMSTRINGS, MACHINE, false),
        ex("Seated Leg Curl", HAMSTRINGS, MACHINE, false),
        ex("Sliding Leg Curl", HAMSTRINGS, BODYWEIGHT, false),
        // Glutes
        ex("Barbell Hip Thrust", GLUTES, BARBELL, true),
        ex("Dumbbell Hip Thrust", GLUTES, DUMBBELL, true),
        ex("Glute Bridge", GLUTES, BODYWEIGHT, true),
        ex("Cable Kickback", GLUTES, CABLE, false),
        // Shoulders
        ex("Overhead Press", SHOULDERS, BARBELL, true),
        ex("Seated Dumbbell Shoulder Press", SHOULDERS, DUMBBELL, true),
        ex("Dumbbell Lateral Raise", SHOULDERS, DUMBBELL, false),
        ex("Cable Lateral Raise", SHOULDERS, CABLE, false),
        ex("Face Pull", SHOULDERS, CABLE, false),
        ex("Pike Push-Up", SHOULDERS, BODYWEIGHT, true),
        // Biceps
        ex("Barbell Curl", BICEPS, BARBELL, false),
        ex("Dumbbell Curl", BICEPS, DUMBBELL, false),
        ex("Hammer Curl", BICEPS, DUMBBELL, false),
        ex("Cable Curl", BICEPS, CABLE, false),
        // Triceps
        ex("Close-Grip Bench Press", TRICEPS, BARBELL, true),
        ex("Cable Pushdown", TRICEPS, CABLE, false),
        ex("Overhead Dumbbell Extension", TRICEPS, DUMBBELL, false),
        ex("Dips", TRICEPS, BODYWEIGHT, true),
        ex("Diamond Push-Up", TRICEPS, BODYWEIGHT, false),
        // Core
        ex("Cable Crunch", CORE, CABLE, false),
        ex("Hanging Leg Raise", CORE, BODYWEIGHT, false),
        ex("Ab Wheel Rollout", CORE, BODYWEIGHT, false),
        ex("Dead Bug", CORE, BODYWEIGHT, false),
    )
}
