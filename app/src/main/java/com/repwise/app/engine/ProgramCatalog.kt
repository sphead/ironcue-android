package com.repwise.app.engine

import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience

/**
 * Ironcue programs: our own ready-made plans. A program sets the structure (which days, which
 * exercises, sets and rep ranges, how it changes week by week); the coach still suggests every weight
 * from your history and adapts each day. Same rules as iOS ProgramCatalog.swift.
 *
 * Progress counts finished program workouts, not calendar weeks, so a missed week never skips a day.
 */
enum class ProgramLevel(private val labelEn: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ALL("All levels"),
    RETURNING("Returning after a break");

    val label: String get() = tr(labelEn)
}

/** Which illustration the program card shows (drawn in the app; no photos). */
enum class ProgramArt { FIRST_STEPS, STRENGTH, PUSH_PULL_LEGS, UPPER_LOWER, GLUTES, LEAN, DUMBBELLS, BUSY, ARMS, COMEBACK }

/** One exercise slot. [names] in order of preference; if none fit your equipment, any exercise with the same movement is used. */
data class ProgramSlot(
    val names: List<String>,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val rir: Int = 2,
    val primary: Boolean = false,
    /** Part of the stronger partner's bonus block. (repMin = 0 means: use your own rep range for your goal.) */
    val bonus: Boolean = false,
)

data class ProgramDay(private val titleEn: String, val dayType: DayType, val slots: List<ProgramSlot>) {
    val title: String get() = tr(titleEn)
    val englishTitle: String get() = titleEn
}

/** A stretch of weeks with a different rep range (negative = heavier, fewer reps) or extra sets. */
data class ProgramPhase(val fromWeek: Int, private val nameEn: String, val repShift: Int = 0, val setsDelta: Int = 0) {
    val name: String get() = tr(nameEn)
}

data class TrainingProgram(
    val id: String,
    private val nameEn: String,
    private val blurbEn: String,
    private val goalEn: String,
    val level: ProgramLevel,
    /** Training days per week you can choose (most programs have one). */
    val dayOptions: List<Int>,
    /** null = ongoing. */
    val weeks: Int?,
    val free: Boolean,
    /** Minimum equipment: DUMBBELLS means it also works with dumbbells only. */
    val needs: Equipment,
    val days: List<ProgramDay>,
    val art: ProgramArt,
    val deloadWeeks: Set<Int> = emptySet(),
    val phases: List<ProgramPhase> = emptyList(),
    /** Day order per week for a given number of days (index into [days]); default = all days in order. */
    val rotations: Map<Int, List<Int>> = emptyMap(),
) {
    val name: String get() = tr(nameEn)
    val blurb: String get() = tr(blurbEn)
    val goal: String get() = tr(goalEn)

    /** "3 days · full body · 12 weeks": the plain line under the name. */
    val line: String get() {
        val d = if (dayOptions.size == 1) tr("{0} days", dayOptions[0])
        else tr("{0} or {1} days", dayOptions.dropLast(1).joinToString(", "), dayOptions.last())
        val w = weeks?.let { tr("{0} weeks", it) } ?: tr("ongoing")
        return listOf(d, focusOf(id), w).joinToString(" · ")
    }

    fun rotation(daysPerWeek: Int): List<Int> = rotations[daysPerWeek] ?: days.indices.toList()

    /** "3 days · 12 weeks", "3 or 6 days · 12 weeks", "2 days · ongoing". */
    val schedule: String get() {
        val d = if (dayOptions.size == 1) tr("{0} days", dayOptions[0])
        else tr("{0} or {1} days", dayOptions.dropLast(1).joinToString(", "), dayOptions.last())
        val w = weeks?.let { tr("{0} weeks", it) } ?: tr("ongoing")
        return "$d · $w"
    }
}

/**
 * The program you're following. [together] = following your crew's program (same exercises, each at
 * your own level; stronger partners get a bonus block).
 */
data class ActiveProgram(
    val id: String, val daysPerWeek: Int, val startedAt: Long, val completed: Int = 0, val together: Boolean = false,
    /** "Do a different day": this week's day order (positions 0 until daysPerWeek), for week index [swapWeek] only. */
    val swapWeek: Int = -1,
    val swapOrder: List<Int> = emptyList(),
)

/** One program day of this week, for "Do a different day". [position] is 0-based within the week. */
data class WeekDayEntry(val position: Int, val day: ProgramDay, val state: State) {
    enum class State { DONE, TODAY, LATER }
}

/** The coach's reason to swap: today's [group] already had [sets] hard sets in the last 48 hours. */
data class SwapSuggestion<G>(val position: Int, val group: G, val sets: Int)

/** A free 7-day try of one Pro program (one per person). */
/** The free trial of one Pro program: its first [ProgramCatalog.TRIAL_WORKOUTS] workouts. */
data class ProgramTrial(val programId: String, val startedAt: Long, val workouts: Int = 0)

data class ProgramProgress(
    val week: Int,
    val weeks: Int?,
    /** 1-based workout number within this week. */
    val dayInWeek: Int,
    val daysPerWeek: Int,
    val day: ProgramDay,
    val phase: ProgramPhase?,
    val deload: Boolean,
    val finished: Boolean,
    /** 0..1 through the whole program (0 for ongoing). */
    val fraction: Double,
)

/** What the coach needs to build today's program workout. */
data class ProgramDayPlan(
    val programId: String,
    val programName: String,
    val day: ProgramDay,
    val slots: List<ProgramSlot>,
    val deload: Boolean,
    val week: Int,
    val weeks: Int?,
    val phaseName: String?,
    /** Extra exercises at the end for the stronger partner when following together. */
    val bonusCount: Int = 0,
    /** "Join their workout": an extra session that doesn't move your program on. */
    val joined: Boolean = false,
)

/** Quick-start quiz answers. */
enum class QuizGoal(private val labelEn: String) {
    MUSCLE("Build muscle"),
    STRENGTH("Get stronger"),
    GLUTES("Glutes and legs"),
    LEAN("Lose fat, keep muscle"),
    RETURN("Get back into it"),
    GENERAL("Stay fit and healthy");

    val label: String get() = tr(labelEn)
}

data class QuizAnswers(val goal: QuizGoal, val daysPerWeek: Int, val equipment: Equipment, val experience: Experience)

data class ProgramPick(val program: TrainingProgram, val daysPerWeek: Int)

data class ProgramRecommendation(val best: ProgramPick, val alternatives: List<ProgramPick>)

object ProgramCatalog {

    private fun s(sets: Int, min: Int, max: Int, vararg names: String, rir: Int = 2, primary: Boolean = false) =
        ProgramSlot(names.toList(), sets, min, max, rir, primary)

    private fun p(sets: Int, min: Int, max: Int, vararg names: String, rir: Int = 2) =
        ProgramSlot(names.toList(), sets, min, max, rir, primary = true)

    val all: List<TrainingProgram> = listOf(
        TrainingProgram(
            "first_steps", "First Steps",
            "Learn the main lifts with two simple full-body workouts you alternate. Light, steady progress from day one.",
            "Learn the lifts and build a base", ProgramLevel.BEGINNER, listOf(3), 8, free = true, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Full body A", DayType.FULL_BODY, listOf(
                    p(3, 8, 12, "Goblet Squat", "Leg Press"),
                    p(3, 8, 12, "Dumbbell Bench Press", "Machine Chest Press"),
                    s(3, 10, 12, "Lat Pulldown", "One-Arm Dumbbell Row"),
                    s(2, 10, 12, "Dumbbell Romanian Deadlift"),
                    s(2, 8, 12, "Dead Bug"),
                )),
                ProgramDay("Full body B", DayType.FULL_BODY, listOf(
                    p(3, 8, 12, "Leg Press", "Goblet Squat"),
                    p(3, 8, 12, "Seated Cable Row", "One-Arm Dumbbell Row"),
                    s(3, 8, 12, "Seated Dumbbell Shoulder Press"),
                    s(2, 10, 15, "Dumbbell Hip Thrust", "Glute Bridge"),
                    s(2, 10, 15, "Dumbbell Curl"),
                    s(2, 10, 15, "Cable Pushdown", "Overhead Dumbbell Extension"),
                )),
            ),
            ProgramArt.FIRST_STEPS,
        ),
        TrainingProgram(
            "strength_foundations", "Strong Start",
            "Get stronger on the big barbell lifts with sets of 5, then heavier sets of 3 in the second half.",
            "Get stronger on the big lifts", ProgramLevel.BEGINNER, listOf(3), 12, free = false, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Workout A", DayType.FULL_BODY, listOf(
                    p(5, 5, 5, "Back Squat"),
                    p(5, 5, 5, "Barbell Bench Press"),
                    s(5, 5, 5, "Barbell Row"),
                    s(3, 12, 15, "Face Pull"),
                )),
                ProgramDay("Workout B", DayType.FULL_BODY, listOf(
                    p(5, 5, 5, "Back Squat"),
                    p(5, 5, 5, "Overhead Press"),
                    s(3, 5, 8, "Romanian Deadlift"),
                    s(3, 6, 10, "Pull-Up", "Lat Pulldown"),
                )),
            ),
            ProgramArt.STRENGTH,
            deloadWeeks = setOf(6),
            phases = listOf(ProgramPhase(1, "Sets of 5"), ProgramPhase(7, "Heavy sets of 3", repShift = -2)),
        ),
        TrainingProgram(
            "push_pull_legs", "Muscle Builder",
            "Classic muscle-building split: pushing muscles, pulling muscles, then legs. Run it 3 days a week, or twice through for 6.",
            "Build muscle", ProgramLevel.INTERMEDIATE, listOf(3, 6), 12, free = true, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Push", DayType.PUSH, listOf(
                    p(4, 6, 10, "Barbell Bench Press", "Dumbbell Bench Press"),
                    s(3, 8, 12, "Seated Dumbbell Shoulder Press"),
                    s(3, 8, 12, "Incline Dumbbell Press"),
                    s(3, 12, 15, "Cable Lateral Raise", "Dumbbell Lateral Raise", rir = 1),
                    s(3, 10, 15, "Cable Pushdown", rir = 1),
                )),
                ProgramDay("Pull", DayType.PULL, listOf(
                    p(4, 6, 10, "Barbell Row", "Seated Cable Row"),
                    s(3, 8, 12, "Lat Pulldown", "Pull-Up"),
                    s(3, 12, 15, "Face Pull", rir = 1),
                    s(3, 8, 12, "Barbell Curl", "Dumbbell Curl"),
                    s(2, 10, 15, "Hammer Curl", rir = 1),
                )),
                ProgramDay("Legs", DayType.LEGS, listOf(
                    p(4, 6, 10, "Back Squat", "Leg Press"),
                    s(3, 8, 10, "Romanian Deadlift"),
                    s(3, 10, 12, "Bulgarian Split Squat", "Leg Press"),
                    s(3, 10, 15, "Lying Leg Curl", "Seated Leg Curl", rir = 1),
                    s(3, 10, 15, "Hanging Leg Raise", "Cable Crunch"),
                )),
            ),
            ProgramArt.PUSH_PULL_LEGS,
            deloadWeeks = setOf(6, 12),
        ),
        TrainingProgram(
            "upper_lower_12", "Upper & Lower",
            "Four days a week in three phases: build volume, then strength, then a heavy peak. A lighter week ends each phase.",
            "Size and strength", ProgramLevel.INTERMEDIATE, listOf(4), 12, free = false, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Upper A", DayType.UPPER, listOf(
                    p(4, 6, 10, "Barbell Bench Press"),
                    p(4, 6, 10, "Barbell Row"),
                    s(3, 8, 12, "Seated Dumbbell Shoulder Press"),
                    s(3, 8, 12, "Lat Pulldown"),
                    s(2, 10, 12, "Barbell Curl", "Dumbbell Curl", rir = 1),
                    s(2, 10, 12, "Cable Pushdown", rir = 1),
                )),
                ProgramDay("Lower A", DayType.LOWER, listOf(
                    p(4, 6, 10, "Back Squat"),
                    s(3, 8, 10, "Romanian Deadlift"),
                    s(3, 10, 15, "Leg Extension", rir = 1),
                    s(3, 10, 15, "Lying Leg Curl", rir = 1),
                    s(3, 10, 15, "Cable Crunch", "Hanging Leg Raise"),
                )),
                ProgramDay("Upper B", DayType.UPPER, listOf(
                    p(4, 6, 10, "Overhead Press"),
                    p(4, 6, 10, "Pull-Up", "Lat Pulldown"),
                    s(3, 8, 12, "Incline Dumbbell Press"),
                    s(3, 8, 12, "Seated Cable Row"),
                    s(3, 12, 15, "Dumbbell Lateral Raise", rir = 1),
                    s(2, 10, 12, "Hammer Curl", rir = 1),
                )),
                ProgramDay("Lower B", DayType.LOWER, listOf(
                    p(4, 8, 12, "Leg Press"),
                    s(3, 8, 12, "Barbell Hip Thrust"),
                    s(3, 8, 12, "Bulgarian Split Squat"),
                    s(3, 10, 15, "Seated Leg Curl", rir = 1),
                    s(3, 10, 15, "Hanging Leg Raise", "Cable Crunch"),
                )),
            ),
            ProgramArt.UPPER_LOWER,
            deloadWeeks = setOf(4, 8, 12),
            phases = listOf(
                ProgramPhase(1, "Phase 1: build"),
                ProgramPhase(5, "Phase 2: strength", repShift = -2),
                ProgramPhase(9, "Phase 3: peak", repShift = -3),
            ),
        ),
        TrainingProgram(
            "glute_focus", "Glutes & Legs",
            "Glutes and legs twice a week (three times on 4 days), plus one upper-body day to stay balanced.",
            "Glutes and legs", ProgramLevel.ALL, listOf(3, 4), 10, free = false, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Glutes A", DayType.LOWER, listOf(
                    p(4, 8, 12, "Barbell Hip Thrust", "Dumbbell Hip Thrust"),
                    s(3, 8, 10, "Romanian Deadlift", "Dumbbell Romanian Deadlift"),
                    s(3, 10, 12, "Bulgarian Split Squat"),
                    s(3, 12, 15, "Cable Kickback", "Glute Bridge", rir = 1),
                    s(2, 8, 12, "Dead Bug"),
                )),
                ProgramDay("Upper body", DayType.UPPER, listOf(
                    p(3, 8, 12, "Lat Pulldown", "One-Arm Dumbbell Row"),
                    s(3, 8, 12, "Dumbbell Bench Press"),
                    s(3, 8, 12, "Seated Cable Row", "One-Arm Dumbbell Row"),
                    s(3, 8, 12, "Seated Dumbbell Shoulder Press"),
                    s(2, 12, 15, "Face Pull", "Dumbbell Lateral Raise", rir = 1),
                )),
                ProgramDay("Glutes B", DayType.LOWER, listOf(
                    p(4, 8, 12, "Back Squat", "Goblet Squat"),
                    s(3, 10, 15, "Barbell Hip Thrust", "Dumbbell Hip Thrust"),
                    s(3, 10, 12, "Reverse Lunge"),
                    s(3, 10, 15, "Lying Leg Curl", "Sliding Leg Curl", rir = 1),
                    s(2, 15, 20, "Cable Kickback", "Glute Bridge", rir = 1),
                )),
                ProgramDay("Glutes C", DayType.LOWER, listOf(
                    p(3, 15, 20, "Glute Bridge", "Dumbbell Hip Thrust"),
                    s(3, 12, 15, "Leg Press", "Goblet Squat"),
                    s(3, 10, 12, "Dumbbell Romanian Deadlift"),
                    s(3, 15, 15, "Cable Kickback", rir = 1),
                )),
            ),
            ProgramArt.GLUTES,
            deloadWeeks = setOf(5, 10),
            rotations = mapOf(3 to listOf(0, 1, 2), 4 to listOf(0, 1, 2, 3)),
        ),
        TrainingProgram(
            "lean_strong", "Lean & Strong",
            "Keeps your muscle and strength while you lose fat. Full-body strength work plus a short finisher. Fat loss itself mostly comes from what you eat.",
            "Keep muscle while losing fat", ProgramLevel.ALL, listOf(3, 4), 8, free = false, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Full body A", DayType.FULL_BODY, listOf(
                    p(3, 6, 10, "Back Squat", "Goblet Squat"),
                    s(3, 8, 10, "Dumbbell Bench Press"),
                    s(3, 8, 12, "One-Arm Dumbbell Row"),
                    s(3, 10, 12, "Dumbbell Romanian Deadlift"),
                    s(2, 10, 20, "Push-Up", rir = 3),
                    s(2, 12, 15, "Reverse Lunge", rir = 3),
                )),
                ProgramDay("Full body B", DayType.FULL_BODY, listOf(
                    p(3, 8, 12, "Leg Press", "Goblet Squat"),
                    s(3, 8, 10, "Seated Dumbbell Shoulder Press"),
                    s(3, 8, 12, "Lat Pulldown", "Inverted Row"),
                    s(3, 10, 12, "Dumbbell Hip Thrust"),
                    s(2, 15, 25, "Bodyweight Squat", rir = 3),
                    s(2, 8, 12, "Dead Bug"),
                )),
            ),
            ProgramArt.LEAN,
        ),
        TrainingProgram(
            "dumbbells_only", "Home Dumbbells",
            "Three full-body workouts for a home or hotel gym. All you need is a pair of dumbbells and a bench or floor.",
            "Train at home", ProgramLevel.ALL, listOf(3), 8, free = false, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Day 1", DayType.FULL_BODY, listOf(
                    p(3, 8, 12, "Goblet Squat"),
                    p(3, 8, 12, "Dumbbell Bench Press"),
                    s(3, 8, 12, "One-Arm Dumbbell Row"),
                    s(3, 10, 12, "Dumbbell Romanian Deadlift"),
                    s(2, 12, 15, "Dumbbell Lateral Raise", rir = 1),
                )),
                ProgramDay("Day 2", DayType.FULL_BODY, listOf(
                    p(3, 8, 12, "Bulgarian Split Squat"),
                    p(3, 8, 12, "Seated Dumbbell Shoulder Press"),
                    s(3, 8, 12, "Incline Dumbbell Press"),
                    s(3, 10, 15, "Dumbbell Hip Thrust"),
                    s(2, 10, 12, "Hammer Curl", rir = 1),
                    s(2, 10, 12, "Overhead Dumbbell Extension", rir = 1),
                )),
                ProgramDay("Day 3", DayType.FULL_BODY, listOf(
                    p(3, 10, 12, "Reverse Lunge"),
                    s(3, 8, 20, "Push-Up"),
                    p(3, 8, 12, "One-Arm Dumbbell Row"),
                    s(3, 10, 12, "Dumbbell Romanian Deadlift"),
                    s(2, 10, 12, "Dumbbell Curl", rir = 1),
                    s(2, 8, 12, "Dead Bug"),
                )),
            ),
            ProgramArt.DUMBBELLS,
        ),
        TrainingProgram(
            "busy_week", "Busy Week",
            "Two full-body sessions of about 45 minutes. The least you can do and still make real progress.",
            "Progress on little time", ProgramLevel.ALL, listOf(2), null, free = true, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Session A", DayType.FULL_BODY, listOf(
                    p(3, 6, 10, "Back Squat", "Goblet Squat"),
                    p(3, 6, 10, "Barbell Bench Press", "Dumbbell Bench Press"),
                    s(3, 8, 12, "Lat Pulldown", "One-Arm Dumbbell Row"),
                    s(2, 12, 15, "Dumbbell Lateral Raise", rir = 1),
                )),
                ProgramDay("Session B", DayType.FULL_BODY, listOf(
                    p(3, 6, 10, "Romanian Deadlift", "Dumbbell Romanian Deadlift"),
                    p(3, 6, 10, "Overhead Press", "Seated Dumbbell Shoulder Press"),
                    s(3, 8, 12, "Seated Cable Row", "One-Arm Dumbbell Row"),
                    s(2, 10, 12, "Leg Press", "Bulgarian Split Squat"),
                )),
            ),
            ProgramArt.BUSY,
        ),
        TrainingProgram(
            "arms_shoulders", "Arms & Shoulders",
            "A six-week focus block: extra arm and shoulder work four days a week, with enough legs and back to keep the rest.",
            "Bigger arms and shoulders", ProgramLevel.INTERMEDIATE, listOf(4), 6, free = false, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Arms A", DayType.UPPER, listOf(
                    p(4, 6, 10, "Close-Grip Bench Press"),
                    p(4, 8, 12, "Barbell Curl"),
                    s(3, 10, 12, "Overhead Dumbbell Extension", rir = 1),
                    s(3, 10, 12, "Hammer Curl", rir = 1),
                    s(3, 12, 15, "Cable Pushdown", rir = 1),
                )),
                ProgramDay("Shoulders and legs", DayType.FULL_BODY, listOf(
                    p(4, 6, 10, "Overhead Press"),
                    p(3, 6, 10, "Back Squat", "Leg Press"),
                    s(4, 12, 15, "Dumbbell Lateral Raise", rir = 1),
                    s(3, 12, 15, "Face Pull", rir = 1),
                    s(3, 10, 12, "Lying Leg Curl"),
                )),
                ProgramDay("Arms B", DayType.UPPER, listOf(
                    p(3, 6, 10, "Chin-Up", "Lat Pulldown"),
                    p(3, 8, 12, "Dips", "Close-Grip Bench Press"),
                    s(3, 10, 15, "Cable Curl", "Dumbbell Curl", rir = 1),
                    s(3, 10, 15, "Overhead Dumbbell Extension", rir = 1),
                    s(2, 12, 15, "Hammer Curl", rir = 1),
                )),
                ProgramDay("Shoulders and back", DayType.UPPER, listOf(
                    p(4, 8, 12, "Seated Dumbbell Shoulder Press"),
                    p(3, 8, 12, "Lat Pulldown"),
                    s(4, 12, 15, "Cable Lateral Raise", "Dumbbell Lateral Raise", rir = 1),
                    s(3, 8, 12, "Seated Cable Row"),
                    s(3, 15, 20, "Face Pull", rir = 1),
                )),
            ),
            ProgramArt.ARMS,
        ),
        TrainingProgram(
            "comeback", "Comeback",
            "Four easy weeks back after a long break: fewer sets and lighter weights, rising each week so your joints catch up with your muscles.",
            "Return after a break", ProgramLevel.RETURNING, listOf(3), 4, free = false, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Full body A", DayType.FULL_BODY, listOf(
                    p(2, 10, 12, "Goblet Squat", "Leg Press", rir = 3),
                    p(2, 10, 12, "Machine Chest Press", "Dumbbell Bench Press", rir = 3),
                    s(2, 10, 12, "Lat Pulldown", "One-Arm Dumbbell Row", rir = 3),
                    s(2, 12, 15, "Glute Bridge", rir = 3),
                    s(2, 8, 12, "Dead Bug", rir = 3),
                )),
                ProgramDay("Full body B", DayType.FULL_BODY, listOf(
                    p(2, 10, 12, "Leg Press", "Goblet Squat", rir = 3),
                    p(2, 10, 12, "Seated Cable Row", "One-Arm Dumbbell Row", rir = 3),
                    s(2, 10, 12, "Seated Dumbbell Shoulder Press", rir = 3),
                    s(2, 10, 12, "Dumbbell Romanian Deadlift", rir = 3),
                    s(2, 12, 15, "Face Pull", "Dumbbell Lateral Raise", rir = 3),
                )),
            ),
            ProgramArt.COMEBACK,
            phases = listOf(ProgramPhase(1, "Easing in"), ProgramPhase(3, "Building back", setsDelta = 1)),
        ),
        TrainingProgram(
            "no_equipment", "No Equipment",
            "Three full-body workouts with only your body weight. Add reps first, then harder versions as you get stronger.",
            "Train anywhere, no equipment", ProgramLevel.ALL, listOf(3), 8, free = true, Equipment.BODYWEIGHT,
            listOf(
                ProgramDay("Full body A", DayType.FULL_BODY, listOf(
                    p(3, 8, 15, "Bodyweight Squat", "Split Squat"),
                    p(3, 6, 12, "Push-Up", "Knee Push Ups", "Incline Push-Up"),
                    s(3, 6, 12, "Inverted Row", "Pull-Up"),
                    s(3, 10, 15, "Glute Bridge", "Single Leg Glute Bridge"),
                    s(3, 8, 12, "Dead Bug"),
                )),
                ProgramDay("Full body B", DayType.FULL_BODY, listOf(
                    p(3, 8, 12, "Reverse Lunge", "Split Squat"),
                    p(3, 6, 10, "Pike Push-Up", "Push-Up"),
                    s(3, 6, 12, "Chin-Up", "Inverted Row"),
                    s(3, 10, 15, "Single Leg Glute Bridge", "Glute Bridge"),
                    s(3, 10, 15, "Superman", "Bird-Dog"),
                )),
                ProgramDay("Full body C", DayType.FULL_BODY, listOf(
                    p(3, 10, 15, "Step Ups", "Walking Lunge"),
                    p(3, 6, 12, "Diamond Push-Up", "Push-Up"),
                    s(3, 6, 12, "Inverted Row", "Pull-Up"),
                    s(3, 12, 20, "Single Leg Calf Raise"),
                    s(3, 10, 15, "Lying Leg Raise", "Reverse Crunches"),
                )),
            ),
            ProgramArt.DUMBBELLS,
            phases = listOf(ProgramPhase(1, "Build the habit"), ProgramPhase(5, "More sets", setsDelta = 1)),
        ),
        TrainingProgram(
            "machine_start", "Machine Start",
            "Your first weeks in the gym on machines only: easy to set up, simple to learn, and you can focus on the effort.",
            "Start in the gym with machines", ProgramLevel.BEGINNER, listOf(3), 8, free = true, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Machines A", DayType.FULL_BODY, listOf(
                    p(3, 10, 12, "Leg Press"),
                    p(3, 10, 12, "Machine Chest Press"),
                    s(3, 10, 12, "Lat Pulldown"),
                    s(2, 12, 15, "Seated Leg Curl", "Lying Leg Curl"),
                    s(2, 12, 15, "Machine Shoulder Press"),
                )),
                ProgramDay("Machines B", DayType.FULL_BODY, listOf(
                    p(3, 10, 12, "Hack Squat", "Leg Press"),
                    p(3, 10, 12, "Chest-Supported Machine Row", "Seated Cable Row"),
                    s(3, 10, 12, "Pec Deck", "Machine Chest Fly"),
                    s(2, 12, 15, "Leg Extension"),
                    s(2, 12, 15, "Machine Seated Crunch", "Cable Crunch"),
                )),
            ),
            ProgramArt.FIRST_STEPS,
        ),
        TrainingProgram(
            "power_base", "Power Base",
            "Four days built around the squat, bench press, deadlift and overhead press. Volume first, then heavier sets.",
            "Bigger numbers on the main lifts", ProgramLevel.INTERMEDIATE, listOf(4), 12, free = false, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Squat day", DayType.LOWER, listOf(
                    p(5, 3, 5, "Back Squat"),
                    s(3, 6, 8, "Pause Squat", "Front Squat"),
                    s(3, 8, 10, "Romanian Deadlift"),
                    s(3, 10, 15, "Hanging Leg Raise", "Cable Crunch"),
                )),
                ProgramDay("Bench day", DayType.UPPER, listOf(
                    p(5, 3, 5, "Barbell Bench Press"),
                    s(3, 6, 8, "Close-Grip Bench Press"),
                    s(4, 6, 10, "Barbell Row"),
                    s(3, 12, 15, "Face Pull", rir = 1),
                )),
                ProgramDay("Deadlift day", DayType.LOWER, listOf(
                    p(5, 2, 4, "Barbell Deadlift"),
                    s(3, 6, 8, "Front Squat", "Back Squat"),
                    s(3, 8, 12, "Lying Leg Curl", "Seated Leg Curl"),
                    s(3, 10, 15, "Back Extension"),
                )),
                ProgramDay("Press day", DayType.UPPER, listOf(
                    p(5, 3, 5, "Overhead Press"),
                    s(3, 6, 10, "Incline Barbell Bench Press", "Incline Dumbbell Press"),
                    s(4, 5, 8, "Pull-Up", "Lat Pulldown"),
                    s(3, 10, 12, "Barbell Curl", rir = 1),
                )),
            ),
            ProgramArt.STRENGTH,
            deloadWeeks = setOf(4, 8),
            phases = listOf(ProgramPhase(1, "Volume", repShift = 2), ProgramPhase(5, "Strength"), ProgramPhase(9, "Heavy", repShift = -1)),
        ),
        TrainingProgram(
            "full_body_plus", "Full Body Plus",
            "Three full-body days, each with a different main lift. Every muscle trained three times a week.",
            "Build muscle and strength together", ProgramLevel.INTERMEDIATE, listOf(3), 10, free = false, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Day 1", DayType.FULL_BODY, listOf(
                    p(4, 5, 8, "Back Squat"),
                    p(3, 6, 10, "Barbell Bench Press"),
                    s(3, 8, 12, "Seated Cable Row"),
                    s(3, 10, 12, "Lying Leg Curl"),
                    s(2, 12, 15, "Dumbbell Lateral Raise", rir = 1),
                )),
                ProgramDay("Day 2", DayType.FULL_BODY, listOf(
                    p(4, 5, 8, "Romanian Deadlift"),
                    p(3, 6, 10, "Overhead Press"),
                    s(3, 6, 10, "Pull-Up", "Lat Pulldown"),
                    s(3, 10, 12, "Leg Press"),
                    s(2, 10, 15, "Cable Pushdown", rir = 1),
                )),
                ProgramDay("Day 3", DayType.FULL_BODY, listOf(
                    p(3, 8, 10, "Leg Press", "Front Squat"),
                    p(3, 8, 12, "Incline Dumbbell Press"),
                    s(3, 8, 12, "One-Arm Dumbbell Row"),
                    s(3, 10, 15, "Dumbbell Hip Thrust", "Barbell Hip Thrust"),
                    s(2, 10, 15, "Dumbbell Curl", rir = 1),
                )),
            ),
            ProgramArt.UPPER_LOWER,
            deloadWeeks = setOf(5, 10),
        ),
        TrainingProgram(
            "five_day_split", "Five-Day Split",
            "One focus a day: chest, back, legs, shoulders, arms. Lots of sets for each muscle, for people who like to train often.",
            "Build muscle with a body-part split", ProgramLevel.INTERMEDIATE, listOf(5), 12, free = false, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Chest", DayType.PUSH, listOf(
                    p(4, 6, 10, "Barbell Bench Press"),
                    s(3, 8, 12, "Incline Dumbbell Press"),
                    s(3, 10, 12, "Chest Dips", "Dips"),
                    s(3, 12, 15, "Cable Fly", "Pec Deck", rir = 1),
                )),
                ProgramDay("Back", DayType.PULL, listOf(
                    p(4, 6, 10, "Barbell Row", "T-Bar Row"),
                    s(3, 8, 12, "Lat Pulldown", "Pull-Up"),
                    s(3, 10, 12, "Seated Cable Row"),
                    s(3, 12, 15, "Straight-Arm Pulldown", rir = 1),
                )),
                ProgramDay("Legs", DayType.LEGS, listOf(
                    p(4, 6, 10, "Back Squat", "Hack Squat"),
                    s(3, 8, 10, "Romanian Deadlift"),
                    s(3, 10, 12, "Leg Press"),
                    s(3, 10, 15, "Lying Leg Curl", rir = 1),
                    s(3, 12, 15, "Standing Calf Raise", rir = 1),
                )),
                ProgramDay("Shoulders", DayType.PUSH, listOf(
                    p(4, 6, 10, "Overhead Press", "Seated Dumbbell Shoulder Press"),
                    s(4, 12, 15, "Dumbbell Lateral Raise", rir = 1),
                    s(3, 12, 15, "Rear Delt Fly", "Face Pull", rir = 1),
                    s(3, 10, 12, "Dumbbell Shrug"),
                )),
                ProgramDay("Arms", DayType.UPPER, listOf(
                    p(3, 6, 10, "Close-Grip Bench Press"),
                    p(3, 8, 12, "Barbell Curl"),
                    s(3, 10, 12, "Overhead Dumbbell Extension", rir = 1),
                    s(3, 10, 12, "Hammer Curl", rir = 1),
                    s(3, 12, 15, "Cable Pushdown", rir = 1),
                )),
            ),
            ProgramArt.PUSH_PULL_LEGS,
            deloadWeeks = setOf(6, 12),
        ),
        TrainingProgram(
            "upper_body_builder", "Upper Body Builder",
            "Three upper-body days and one leg day: extra chest, back, shoulders and arms without skipping legs.",
            "A bigger upper body", ProgramLevel.ALL, listOf(4), 8, free = false, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Chest and back", DayType.UPPER, listOf(
                    p(4, 6, 10, "Barbell Bench Press", "Dumbbell Bench Press"),
                    p(4, 6, 10, "Barbell Row", "Seated Cable Row"),
                    s(3, 10, 12, "Incline Dumbbell Press"),
                    s(3, 10, 12, "Lat Pulldown"),
                )),
                ProgramDay("Legs", DayType.LOWER, listOf(
                    p(3, 6, 10, "Back Squat", "Leg Press"),
                    s(3, 8, 10, "Romanian Deadlift"),
                    s(3, 10, 15, "Leg Extension"),
                    s(3, 10, 15, "Lying Leg Curl"),
                )),
                ProgramDay("Shoulders and arms", DayType.UPPER, listOf(
                    p(4, 6, 10, "Overhead Press", "Seated Dumbbell Shoulder Press"),
                    s(3, 12, 15, "Cable Lateral Raise", "Dumbbell Lateral Raise", rir = 1),
                    s(3, 8, 12, "EZ-Bar Curl", "Barbell Curl"),
                    s(3, 10, 12, "Skull Crusher", "Overhead Dumbbell Extension"),
                )),
                ProgramDay("Back and chest", DayType.UPPER, listOf(
                    p(4, 6, 10, "Pull-Up", "Lat Pulldown"),
                    s(3, 8, 12, "Incline Barbell Bench Press", "Incline Dumbbell Press"),
                    s(3, 10, 12, "Chest-Supported Dumbbell Row"),
                    s(3, 12, 15, "Face Pull", rir = 1),
                )),
            ),
            ProgramArt.ARMS,
            deloadWeeks = setOf(8),
        ),
        TrainingProgram(
            "back_posture", "Back & Posture",
            "More rows, reverse flys and core work, so your back gets as much attention as your chest.",
            "A stronger upper back and core", ProgramLevel.ALL, listOf(3), 8, free = false, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Back A", DayType.UPPER, listOf(
                    p(3, 8, 12, "Chest-Supported Dumbbell Row", "One-Arm Dumbbell Row"),
                    s(3, 8, 12, "Lat Pulldown", "Pull-Up"),
                    s(3, 12, 15, "Rear Delt Fly", "Face Pull", rir = 1),
                    s(3, 10, 12, "Dumbbell Bench Press"),
                    s(3, 8, 12, "Dead Bug"),
                )),
                ProgramDay("Lower and core", DayType.LOWER, listOf(
                    p(3, 8, 12, "Goblet Squat", "Leg Press"),
                    p(3, 8, 12, "Dumbbell Romanian Deadlift"),
                    s(3, 10, 15, "Back Extension", "Superman"),
                    s(3, 8, 12, "Bird-Dog"),
                    s(3, 8, 12, "Cable Pallof Press", "Dead Bug"),
                )),
                ProgramDay("Back B", DayType.UPPER, listOf(
                    p(3, 8, 12, "Seated Cable Row", "One-Arm Dumbbell Row"),
                    s(3, 10, 12, "Seated Dumbbell Shoulder Press"),
                    s(3, 12, 15, "Band Pull Apart", "Face Pull", rir = 1),
                    s(3, 10, 12, "Dumbbell Shrug"),
                    s(3, 8, 12, "Ab Wheel Rollout", "Dead Bug"),
                )),
            ),
            ProgramArt.LEAN,
        ),
        TrainingProgram(
            "runner_strength", "Strength for Runners",
            "Two short sessions a week to fit around your runs: single-leg work, hips, calves and core.",
            "Strength that fits around running", ProgramLevel.ALL, listOf(2), null, free = false, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Session A", DayType.LOWER, listOf(
                    p(3, 6, 10, "Bulgarian Split Squat", "Split Squat"),
                    p(3, 8, 10, "Single Leg Romanian Deadlift", "Dumbbell Romanian Deadlift"),
                    s(3, 12, 15, "Single Leg Calf Raise"),
                    s(3, 10, 15, "Side-Lying Hip Abduction", "Banded Lateral Walk"),
                    s(3, 8, 12, "Dead Bug"),
                )),
                ProgramDay("Session B", DayType.FULL_BODY, listOf(
                    p(3, 8, 10, "Step Ups", "Reverse Lunge"),
                    p(3, 8, 12, "Single Leg Glute Bridge", "Dumbbell Hip Thrust"),
                    s(3, 8, 12, "One-Arm Dumbbell Row"),
                    s(3, 8, 12, "Push-Up"),
                    s(3, 8, 12, "Cable Pallof Press", "Dead Bug"),
                )),
            ),
            ProgramArt.BUSY,
        ),
        TrainingProgram(
            "easy_joints", "Easy on Joints",
            "Machines, cables and dumbbells with steady, controlled reps and moderate weights. Every exercise can be swapped for one that feels better.",
            "Train with less strain", ProgramLevel.ALL, listOf(3), 8, free = false, Equipment.DUMBBELLS,
            listOf(
                ProgramDay("Full body A", DayType.FULL_BODY, listOf(
                    p(3, 10, 15, "Leg Press", "Goblet Squat", rir = 3),
                    p(3, 10, 15, "Machine Chest Press", "Dumbbell Floor Press", rir = 3),
                    s(3, 10, 15, "Seated Cable Row", "Chest-Supported Dumbbell Row", rir = 3),
                    s(2, 12, 15, "Glute Bridge", rir = 3),
                    s(2, 8, 12, "Dead Bug", rir = 3),
                )),
                ProgramDay("Full body B", DayType.FULL_BODY, listOf(
                    p(3, 10, 15, "Seated Leg Curl", "Sliding Leg Curl", rir = 3),
                    p(3, 10, 15, "Lat Pulldown", "One-Arm Dumbbell Row", rir = 3),
                    s(3, 10, 15, "Machine Shoulder Press", "Seated Dumbbell Shoulder Press", rir = 3),
                    s(2, 12, 15, "Leg Extension", "Step Ups", rir = 3),
                    s(2, 12, 15, "Cable Curl", "Dumbbell Curl", rir = 3),
                )),
                ProgramDay("Full body C", DayType.FULL_BODY, listOf(
                    p(3, 10, 15, "Dumbbell Hip Thrust", "Glute Bridge", rir = 3),
                    p(3, 10, 15, "Cable Chest Press", "Dumbbell Bench Press", rir = 3),
                    s(3, 10, 15, "Lat Pulldown", "One-Arm Dumbbell Row", rir = 3),
                    s(2, 12, 15, "Cable Lateral Raise", "Dumbbell Lateral Raise", rir = 3),
                    s(2, 8, 12, "Bird-Dog", rir = 3),
                )),
            ),
            ProgramArt.COMEBACK,
        ),
        TrainingProgram(
            "athletic_base", "Athletic Base",
            "Strength plus power: fast swings and presses first while you're fresh, then heavy lifts.",
            "Strong, quick and fit", ProgramLevel.INTERMEDIATE, listOf(3), 10, free = false, Equipment.FULL_GYM,
            listOf(
                ProgramDay("Power and legs", DayType.LOWER, listOf(
                    p(4, 3, 5, "Kettlebell Swing"),
                    p(4, 4, 6, "Front Squat", "Back Squat"),
                    s(3, 8, 10, "Single Leg Romanian Deadlift"),
                    s(3, 6, 10, "Nordic Hamstring Curl", "Lying Leg Curl"),
                    s(3, 10, 15, "Back Extension"),
                )),
                ProgramDay("Push and pull", DayType.UPPER, listOf(
                    p(4, 3, 5, "Push Press", "Overhead Press"),
                    p(4, 5, 8, "Pull-Up", "Lat Pulldown"),
                    s(3, 6, 10, "Barbell Bench Press"),
                    s(3, 8, 12, "Pendlay Row", "Barbell Row"),
                    s(3, 8, 12, "Cable Pallof Press"),
                )),
                ProgramDay("Full body", DayType.FULL_BODY, listOf(
                    p(4, 3, 5, "Hex Bar Deadlift", "Barbell Deadlift"),
                    s(3, 8, 10, "Walking Lunge"),
                    s(3, 8, 12, "Landmine Press", "Seated Dumbbell Shoulder Press"),
                    s(3, 8, 12, "One-Arm Dumbbell Row"),
                    s(3, 8, 12, "Russian Twist", "Hanging Knee Raise"),
                )),
            ),
            ProgramArt.GLUTES,
            deloadWeeks = setOf(5, 10),
        ),
    )

    private val byIdMap = all.associateBy { it.id }
    fun byId(id: String?): TrainingProgram? = id?.let { byIdMap[it] }

    /** The trial counts workouts, not days: people who train twice a week get the same trial as daily lifters. */
    const val TRIAL_WORKOUTS = 5
    /** …but it doesn't last forever. */
    const val TRIAL_MAX_DAYS = 60
    private const val DAY_MS = 24L * 3_600_000

    /** Free users can follow the free programs; Pro unlocks all. */
    fun canUse(program: TrainingProgram, pro: Boolean): Boolean = pro || program.free

    /**
     * Whether you can follow [program] right now: Pro, a free program, your free trial of it (first 5 workouts),
     * or following it together with a crew whose owner has Pro.
     */
    fun canFollow(program: TrainingProgram, pro: Boolean, trial: ProgramTrial?, now: Long, crewUnlocked: Boolean = false): Boolean =
        canUse(program, pro) || crewUnlocked || trialActive(trial, program.id, now)

    fun trialActive(trial: ProgramTrial?, programId: String, now: Long): Boolean =
        trial != null && trial.programId == programId && trial.workouts < TRIAL_WORKOUTS && now - trial.startedAt < TRIAL_MAX_DAYS * DAY_MS

    /** Free workouts left in the trial (0 when over). */
    fun trialWorkoutsLeft(trial: ProgramTrial?): Int = trial?.let { (TRIAL_WORKOUTS - it.workouts).coerceAtLeast(0) } ?: 0

    /**
     * No new in-app program trials: the store's 1-week free trial of Pro replaces them. A trial already started
     * on an older version keeps running until its 5 workouts (or 60 days) are used up.
     */
    @Suppress("UNUSED_PARAMETER")
    fun canStartTrial(program: TrainingProgram, pro: Boolean, trial: ProgramTrial?): Boolean = false

    /**
     * Free users preview a Pro program: the first day in full; the other days only by name and number
     * of exercises. Returns the indexes of [rotation] days shown in full.
     */
    fun previewFullDays(program: TrainingProgram, pro: Boolean): Int = if (canUse(program, pro)) Int.MAX_VALUE else 1

    fun start(program: TrainingProgram, daysPerWeek: Int, now: Long): ActiveProgram =
        ActiveProgram(program.id, daysPerWeek.takeIf { it in program.dayOptions } ?: program.dayOptions.first(), now, 0)

    /** This week's day order: the swap if it's for this week and valid, else 0, 1, 2… */
    private fun weekOrder(active: ActiveProgram, perWeek: Int, weekIndex: Int): List<Int> {
        val o = active.swapOrder
        val valid = active.swapWeek == weekIndex && o.size == perWeek && o.sorted() == (0 until perWeek).toList()
        return if (valid) o else (0 until perWeek).toList()
    }

    /** The program day at [position] of the week that [done] workouts falls in. */
    private fun dayAt(program: TrainingProgram, active: ActiveProgram, done: Int, position: Int): ProgramDay {
        val perWeek = active.daysPerWeek.coerceAtLeast(1)
        val rotation = program.rotation(perWeek).ifEmpty { program.days.indices.toList() }
        val weekStart = done - done % perWeek
        val k = weekOrder(active, perWeek, done / perWeek)[position.coerceIn(0, perWeek - 1)]
        return program.days[rotation[(weekStart + k) % rotation.size]]
    }

    /** Every day of the current week: done, today, or later. Empty when the program is finished. */
    fun weekDays(program: TrainingProgram, active: ActiveProgram): List<WeekDayEntry> {
        val perWeek = active.daysPerWeek.coerceAtLeast(1)
        val done = active.completed.coerceAtLeast(0)
        if (program.weeks != null && done / perWeek + 1 > program.weeks) return emptyList()
        val today = done % perWeek
        return (0 until perWeek).map { p ->
            WeekDayEntry(p, dayAt(program, active, done, p), when { p < today -> WeekDayEntry.State.DONE; p == today -> WeekDayEntry.State.TODAY; else -> WeekDayEntry.State.LATER })
        }
    }

    /**
     * Do the day at [position] (later this week) today; today's day takes its place, so nothing is skipped.
     * Swapping back undoes it. Null when [position] isn't a later day of this week.
     */
    fun swapToday(program: TrainingProgram, active: ActiveProgram, position: Int): ActiveProgram? {
        val perWeek = active.daysPerWeek.coerceAtLeast(1)
        val done = active.completed.coerceAtLeast(0)
        if (program.weeks != null && done / perWeek + 1 > program.weeks) return null
        val today = done % perWeek
        if (position <= today || position >= perWeek) return null
        val order = weekOrder(active, perWeek, done / perWeek).toMutableList()
        val t = order[today]; order[today] = order[position]; order[position] = t
        return active.copy(swapWeek = done / perWeek, swapOrder = order)
    }

    /**
     * Suggest doing another day when today's main muscles had a lot of hard sets in the last 48 hours
     * ([recent] = sets per group). Picks the later day whose muscles are freshest. Null when today is fine.
     */
    fun <G> suggestSwap(today: Set<G>, later: List<Pair<Int, Set<G>>>, recent: Map<G, Int>, tooMany: Int = 10): SwapSuggestion<G>? {
        val (group, sets) = today.map { it to (recent[it] ?: 0) }.maxByOrNull { it.second } ?: return null
        if (sets < tooMany) return null
        val best = later.filter { (_, gs) -> gs.isNotEmpty() && gs.none { (recent[it] ?: 0) >= tooMany / 2 } }
            .minByOrNull { (_, gs) -> gs.sumOf { recent[it] ?: 0 } } ?: return null
        return SwapSuggestion(best.first, group, sets)
    }

    fun progress(program: TrainingProgram, active: ActiveProgram): ProgramProgress {
        val perWeek = active.daysPerWeek.coerceAtLeast(1)
        val done = active.completed.coerceAtLeast(0)
        val week = done / perWeek + 1
        val finished = program.weeks != null && week > program.weeks
        val shownWeek = if (finished) program.weeks!! else week
        val day = dayAt(program, active, done, done % perWeek)
        val phase = program.phases.lastOrNull { it.fromWeek <= shownWeek }
        val fraction = program.weeks?.let { (done.toDouble() / (it * perWeek)).coerceIn(0.0, 1.0) } ?: 0.0
        return ProgramProgress(shownWeek, program.weeks, done % perWeek + 1, perWeek, day, phase,
            deload = shownWeek in program.deloadWeeks && !finished, finished, fraction)
    }

    /**
     * Today's program workout with the week's changes applied. Beginners get one set fewer on programs
     * written for more experienced lifters (never below 2).
     */
    /** Ranks for "who's stronger": a bonus block goes to lifters above what the program was written for. */
    private fun rank(e: Experience) = when (e) { Experience.BEGINNER -> 0; Experience.INTERMEDIATE -> 1; Experience.ADVANCED -> 2 }
    private fun rank(l: ProgramLevel) = when (l) { ProgramLevel.BEGINNER, ProgramLevel.RETURNING -> 0; ProgramLevel.ALL, ProgramLevel.INTERMEDIATE -> 1 }

    /** Two extra exercises per day type (when not already in the day). */
    private val BONUS: Map<DayType, List<ProgramSlot>> = mapOf(
        DayType.UPPER to listOf(s(3, 8, 12, "Incline Dumbbell Press", "Dumbbell Bench Press"), s(3, 12, 15, "Face Pull", "Dumbbell Lateral Raise", rir = 1)),
        DayType.LOWER to listOf(s(3, 8, 12, "Bulgarian Split Squat", "Reverse Lunge"), s(3, 10, 15, "Lying Leg Curl", "Seated Leg Curl", "Sliding Leg Curl", rir = 1)),
        DayType.PUSH to listOf(s(3, 8, 12, "Dips", "Close-Grip Bench Press"), s(3, 10, 12, "Overhead Dumbbell Extension", "Cable Pushdown", rir = 1)),
        DayType.PULL to listOf(s(3, 6, 10, "Chin-Up", "Lat Pulldown"), s(2, 8, 12, "Barbell Curl", "Dumbbell Curl", rir = 1)),
        DayType.LEGS to listOf(s(3, 10, 12, "Leg Press", "Goblet Squat"), s(3, 10, 15, "Seated Leg Curl", "Lying Leg Curl", rir = 1)),
        DayType.FULL_BODY to listOf(s(3, 8, 12, "Incline Dumbbell Press", "Dumbbell Bench Press"), s(3, 8, 12, "Bulgarian Split Squat", "Reverse Lunge")),
    )

    fun dayPlan(program: TrainingProgram, active: ActiveProgram, experience: Experience): ProgramDayPlan {
        val pr = progress(program, active)
        val phase = pr.phase
        val easier = experience == Experience.BEGINNER && program.level == ProgramLevel.INTERMEDIATE
        val slots = pr.day.slots.map { s ->
            val shift = phase?.repShift ?: 0
            val min = (s.repMin + shift).coerceAtLeast(3)
            val max = (s.repMax + shift).coerceAtLeast(min)
            var sets = s.sets + (phase?.setsDelta ?: 0)
            if (easier) sets = (sets - 1).coerceAtLeast(2)
            s.copy(repMin = min, repMax = max, sets = sets)
        }
        // Following together: a stronger partner gets a short bonus block so they aren't undertrained.
        val bonus = if (active.together && rank(experience) > rank(program.level)) {
            val inDay = pr.day.slots.flatMap { it.names }.toSet()
            BONUS[pr.day.dayType].orEmpty().filter { b -> b.names.first() !in inDay }.map { it.copy(bonus = true) }
        } else emptyList()
        return ProgramDayPlan(program.id, program.name, pr.day, slots + bonus, pr.deload, pr.week, pr.weeks, phase?.name, bonusCount = bonus.size)
    }

    /**
     * "Join their workout": your partner's exercises today, with your own weights and rep range.
     * Logged as an extra session; your own program waits.
     */
    fun joinPlan(partnerName: String, exercises: List<Pair<String, Int?>>): ProgramDayPlan {
        val slots = exercises.distinctBy { it.first.lowercase() }.take(10).mapIndexed { i, (name, planned) ->
            ProgramSlot(listOf(name), (planned ?: 3).coerceIn(1, 6), 0, 0, primary = i < 2)
        }
        val day = ProgramDay(tr("{0}'s workout", partnerName), DayType.FULL_BODY, slots)
        return ProgramDayPlan("join", tr("Joined {0}", partnerName), day, slots, deload = false, week = 1, weeks = null, phaseName = null, joined = true)
    }

    /** One finished program workout. */
    fun advance(active: ActiveProgram): ActiveProgram = active.copy(completed = active.completed + 1)

    /** Quick-start quiz: the best fit plus two alternatives. */
    fun recommend(a: QuizAnswers): ProgramRecommendation {
        val home = a.equipment != Equipment.FULL_GYM
        val beginner = a.experience == Experience.BEGINNER
        fun pick(id: String) = byId(id)!!.let { ProgramPick(it, closestDays(it, a.daysPerWeek)) }
        val best: String = when {
            a.goal == QuizGoal.RETURN -> "comeback"
            a.daysPerWeek <= 2 -> "busy_week"
            a.goal == QuizGoal.GLUTES -> "glute_focus"
            a.goal == QuizGoal.LEAN -> "lean_strong"
            a.equipment == Equipment.BODYWEIGHT -> "no_equipment"
            home -> "dumbbells_only"
            a.goal == QuizGoal.STRENGTH -> if (a.daysPerWeek >= 4 && !beginner) "upper_lower_12" else "strength_foundations"
            beginner -> "first_steps"
            a.daysPerWeek == 4 -> "upper_lower_12"
            else -> "push_pull_legs"
        }
        val pool = all.filter { it.id != best && (!home || it.needs != Equipment.FULL_GYM) }
            .sortedBy { score(it, a) }
        return ProgramRecommendation(pick(best), pool.take(2).map { ProgramPick(it, closestDays(it, a.daysPerWeek)) })
    }

    private fun closestDays(p: TrainingProgram, wanted: Int): Int = p.dayOptions.minBy { kotlin.math.abs(it - wanted) }

    /** Lower = better fit (days, level, goal). */
    private fun score(p: TrainingProgram, a: QuizAnswers): Int {
        var s = p.dayOptions.minOf { kotlin.math.abs(it - a.daysPerWeek) } * 2
        if (a.experience == Experience.BEGINNER && p.level == ProgramLevel.INTERMEDIATE) s += 3
        if (a.experience != Experience.BEGINNER && p.level == ProgramLevel.BEGINNER) s += 1
        if (p.level == ProgramLevel.RETURNING && a.goal != QuizGoal.RETURN) s += 6
        val goalMatch = when (a.goal) {
            QuizGoal.MUSCLE -> p.id in setOf("push_pull_legs", "upper_lower_12", "arms_shoulders", "first_steps")
            QuizGoal.STRENGTH -> p.id in setOf("strength_foundations", "upper_lower_12")
            QuizGoal.GLUTES -> p.id in setOf("glute_focus", "lean_strong")
            QuizGoal.LEAN -> p.id in setOf("lean_strong", "busy_week", "dumbbells_only")
            QuizGoal.RETURN -> p.id in setOf("first_steps", "busy_week")
            QuizGoal.GENERAL -> p.id in setOf("first_steps", "busy_week", "dumbbells_only", "lean_strong")
        }
        if (!goalMatch) s += 4
        return s
    }
}

/** What each program works, in a few words (the middle of [TrainingProgram.line]). */
private fun focusOf(id: String): String = when (id) {
    "push_pull_legs" -> tr("push, pull, legs")
    "upper_lower_12" -> tr("upper and lower body")
    "glute_focus" -> tr("glutes and legs")
    "dumbbells_only" -> tr("dumbbells only")
    "arms_shoulders" -> tr("upper body focus")
    "no_equipment" -> tr("no equipment")
    "machine_start" -> tr("machines")
    "power_base" -> tr("main lifts")
    "five_day_split" -> tr("one muscle group a day")
    "upper_body_builder" -> tr("upper body focus")
    "back_posture" -> tr("back and core")
    "runner_strength" -> tr("legs and core")
    else -> tr("full body")
}
