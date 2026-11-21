package com.repwise.app.model

enum class Goal(val label: String, val blurb: String) {
    STRENGTH("Strength", "Heavier weights, 3–6 reps on big lifts"),
    HYPERTROPHY("Build muscle", "Moderate weights, 6–15 reps"),
    ENDURANCE("Endurance", "Lighter weights, 12–20 reps"),
}

enum class Experience(val label: String, val blurb: String) {
    BEGINNER("Beginner", "Less than 1 year of consistent lifting"),
    INTERMEDIATE("Intermediate", "1–3 years"),
    ADVANCED("Advanced", "3+ years"),
}

enum class Equipment(val label: String, val blurb: String) {
    FULL_GYM("Full gym", "Barbells, dumbbells, machines, cables"),
    DUMBBELLS("Dumbbells only", "Home setup with adjustable dumbbells"),
    BODYWEIGHT("Bodyweight only", "No equipment (a pull-up bar helps)"),
}

enum class EquipType { BARBELL, DUMBBELL, MACHINE, CABLE, BODYWEIGHT }

enum class Muscle(val label: String, val large: Boolean) {
    CHEST("Chest", true),
    BACK("Back", true),
    QUADS("Quads", true),
    HAMSTRINGS("Hamstrings", true),
    GLUTES("Glutes", true),
    SHOULDERS("Shoulders", false),
    BICEPS("Biceps", false),
    TRICEPS("Triceps", false),
    CORE("Core", false),
}

fun Equipment.allows(type: EquipType): Boolean = when (this) {
    Equipment.FULL_GYM -> true
    Equipment.DUMBBELLS -> type == EquipType.DUMBBELL || type == EquipType.BODYWEIGHT
    Equipment.BODYWEIGHT -> type == EquipType.BODYWEIGHT
}

enum class Joint(val label: String) {
    SHOULDER("Shoulder"),
    ELBOW("Elbow"),
    WRIST("Wrist"),
    LOWER_BACK("Lower back"),
    HIP("Hip"),
    KNEE("Knee"),
}

/** Movement pattern: exercises with the same pattern are valid swaps for each other. */
enum class Pattern(val label: String) {
    HORIZONTAL_PUSH("Horizontal press"),
    VERTICAL_PUSH("Overhead press"),
    FLY("Chest fly"),
    HORIZONTAL_PULL("Row"),
    VERTICAL_PULL("Vertical pull"),
    SQUAT("Squat"),
    LUNGE("Lunge"),
    HINGE("Hinge"),
    HIP_THRUST("Hip thrust"),
    GLUTE_ISO("Glute isolation"),
    KNEE_EXTENSION("Knee extension"),
    KNEE_FLEXION("Leg curl"),
    LATERAL_RAISE("Lateral raise"),
    REAR_DELT("Rear delt"),
    CURL("Curl"),
    TRICEPS("Triceps"),
    CORE_FLEXION("Core flexion"),
    CORE_STABILITY("Core stability"),
}

enum class FeedbackKind { TOO_HEAVY, TOO_LIGHT }
