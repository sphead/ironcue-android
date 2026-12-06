package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.FeedbackKind
import com.repwise.app.model.Goal
import com.repwise.app.model.Gear
import com.repwise.app.model.Joint
import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern

/** Pure-Kotlin models used by the coach. No Android or Room types, so the engine is unit-testable. */

data class ExerciseInfo(
    val id: Long,
    val name: String,
    val muscle: Muscle,
    val equipType: EquipType,
    val isCompound: Boolean,
    val incrementKg: Double,
    val pattern: Pattern = defaultPattern(muscle),
    val loadFactor: Double? = if (equipType == EquipType.BODYWEIGHT) null else 1.0,
    val stress: Set<Joint> = emptySet(),
    /** Finer equipment kind (filters, "My gym", swaps). */
    val gear: Gear = Gear.of(equipType),
    /** Logged in seconds with no weight; the reps field holds the seconds. */
    val timed: Boolean = false,
    /** One of the extra exercises: the coach doesn't pick it on its own (see ExerciseCatalog.isExtra). */
    val extra: Boolean = false,
    /** Reps only, no weight (Dead Bug, crunches, band work). */
    val repsOnly: Boolean = false,
) {
    /** How a set is logged. */
    val kind: LoadKind get() = when {
        timed -> LoadKind.TIMED
        repsOnly -> LoadKind.REPS_ONLY
        equipType == EquipType.BODYWEIGHT && gear != Gear.MACHINE -> LoadKind.BODYWEIGHT_PLUS
        else -> LoadKind.WEIGHTED
    }
}

/** How a set is logged: weight × reps, bodyweight (+ optional weight) × reps, reps only, or seconds. */
enum class LoadKind { WEIGHTED, BODYWEIGHT_PLUS, REPS_ONLY, TIMED }

/** One logged set, plus what the coach had prescribed for it (if anything). */
data class SetLog(
    val weightKg: Double,
    val reps: Int,
    val rir: Int?,
    val targetReps: Int? = null,
    val targetRir: Int? = null,
)

/** All completed sets of one exercise within one workout. */
data class ExerciseSession(val exerciseId: Long, val timestamp: Long, val sets: List<SetLog>)

data class Feedback(val exerciseId: Long, val kind: FeedbackKind, val at: Long)

data class CoachProfile(
    val goal: Goal,
    val experience: Experience,
    val daysPerWeek: Int,
    val equipment: Equipment,
)

/** What the coach has learned about how this user responds to one lift. */
data class PersonalStats(
    val exerciseId: Long,
    val sessions: Int,
    val hitRate: Double?,
    val rirSurplus: Double?,
    val tooHeavy: Int,
    val tooLight: Int,
    /** Weight increments added when progressing (1 = normal, 2 = fast responder). */
    val incrementSteps: Int,
    /** Sessions at the top of the range required before adding weight (1 = normal, 2 = cautious). */
    val confirmSessions: Int,
    val summary: String,
)

/** Per-session choices the user makes on the Coach screen. */
data class SessionOptions(
    val minutes: Int? = null,
    val feelingOff: Boolean = false,
    /** Body areas to avoid THIS session only ("Avoid an area today"). Never stored. */
    val avoid: Set<Joint> = emptySet(),
    /** exerciseId → replacement exerciseId */
    val swaps: Map<Long, Long> = emptyMap(),
    /** exerciseId → load change in increments (negative = lighter) */
    val loadAdjust: Map<Long, Int> = emptyMap(),
    /** Model-predicted starting strength (null = ask the user to pick first weights). */
    val starting: StartingEstimates? = null,
    /** Current program-block week, if the user is running a program. */
    val block: BlockStatus? = null,
    /** Synced program with a partner: today's day type is set by the shared schedule. */
    val forcedDay: DayType? = null,
    /** Partner's name, for the coach note. */
    val syncedWith: String? = null,
    /** Today's workout from the Ironcue program you follow (overrides the coach's own day and exercise choice). */
    val programDay: ProgramDayPlan? = null,
) {
}

/** weightKg == null means "no data yet, user picks a starting weight". */
data class PlannedSet(val weightKg: Double?, val reps: Int, val rir: Int)

data class PlannedExercise(
    val exercise: ExerciseInfo,
    val sets: List<PlannedSet>,
    val reason: String,
    /** Extra lines shown when the user taps "Why?". */
    val details: List<String> = emptyList(),
    /** Exercises sharing a group number are done back-to-back as a superset. */
    val supersetGroup: Int? = null,
    /** Main lift of the session (kept when trimming for time). */
    val primary: Boolean = false,
    /** Planned working weight minus last session's top weight (null = no comparison). */
    val deltaKg: Double? = null,
)

enum class DayType(private val labelEn: String, val muscles: List<Muscle>, val doubled: Set<Muscle>) {
    FULL_BODY(
        "Full body",
        listOf(Muscle.QUADS, Muscle.CHEST, Muscle.BACK, Muscle.HAMSTRINGS, Muscle.SHOULDERS, Muscle.CORE),
        emptySet(),
    ),
    UPPER(
        "Upper",
        listOf(Muscle.CHEST, Muscle.BACK, Muscle.SHOULDERS, Muscle.BICEPS, Muscle.TRICEPS),
        setOf(Muscle.CHEST, Muscle.BACK),
    ),
    LOWER(
        "Lower",
        listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CORE),
        setOf(Muscle.QUADS),
    ),
    PUSH(
        "Push",
        listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS),
        setOf(Muscle.CHEST, Muscle.SHOULDERS),
    ),
    PULL(
        "Pull",
        listOf(Muscle.BACK, Muscle.BICEPS, Muscle.CORE),
        setOf(Muscle.BACK),
    ),
    LEGS(
        "Legs",
        listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CORE),
        setOf(Muscle.QUADS, Muscle.HAMSTRINGS),
    );

    val label: String get() = tr(labelEn)
}

data class WorkoutPlan(
    val day: DayType,
    val readinessPct: Int,
    val items: List<PlannedExercise>,
    val notes: List<String>,
    val estimatedMinutes: Int,
    /** Set when today's workout comes from an Ironcue program. */
    val program: ProgramDayPlan? = null,
) {
    /** "Push day", or the program day's own name ("Upper A"). */
    val title: String get() = program?.day?.title ?: tr("{0} day", day.label)
}
