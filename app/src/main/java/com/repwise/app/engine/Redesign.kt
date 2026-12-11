package com.repwise.app.engine

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// ============================================================================
// Body map: which parts of the body a program works (for the program pictures)
// ============================================================================

/** Areas drawn on the body picture. Front: shoulders, chest, arms, core, legs, calves. Back: upper back, back, arms, glutes, legs. */
enum class BodyArea(private val labelEn: String, val back: Boolean) {
    SHOULDERS("Shoulders", false),
    CHEST("Chest", false),
    ARMS("Arms", false),
    CORE("Core", false),
    LEGS("Legs", false),
    CALVES("Calves", false),
    UPPER_BACK("Upper back", true),
    BACK("Back", true),
    ARMS_BACK("Arms", true),
    GLUTES("Glutes", true),
    LEGS_BACK("Back of legs", true);

    val label: String get() = tr(labelEn)
}

/** A goal people pick on the Programs screen, and the programs that fit it (first = the suggestion). */
data class ProgramGoal(val id: String, private val titleEn: String, val programIds: List<String>) {
    val title: String get() = tr(titleEn)
}

object BodyMap {
    /** 0 = little, 1 = also worked, 2 = main focus. */
    private fun all(level: Int) = BodyArea.entries.associateWith { level }

    private val levels: Map<String, Map<BodyArea, Int>> = run {
        val full = BodyArea.entries.associateWith { 2 } + mapOf(BodyArea.CORE to 1, BodyArea.CALVES to 1)
        mapOf(
            "first_steps" to all(1),
            "strength_foundations" to all(1) + mapOf(BodyArea.LEGS to 2, BodyArea.BACK to 2, BodyArea.CHEST to 2, BodyArea.CALVES to 0),
            "push_pull_legs" to full,
            "upper_lower_12" to full,
            "glute_focus" to all(0) + mapOf(BodyArea.GLUTES to 2, BodyArea.LEGS_BACK to 2, BodyArea.LEGS to 1, BodyArea.CALVES to 1, BodyArea.CORE to 1),
            "lean_strong" to all(1) + mapOf(BodyArea.CORE to 2),
            "dumbbells_only" to all(1),
            "busy_week" to all(1) + mapOf(BodyArea.CORE to 0),
            "arms_shoulders" to all(0) + mapOf(BodyArea.SHOULDERS to 2, BodyArea.ARMS to 2, BodyArea.ARMS_BACK to 2, BodyArea.CHEST to 1, BodyArea.UPPER_BACK to 1),
            "comeback" to all(1),
            "no_equipment" to all(1),
            "machine_start" to all(1),
            "power_base" to all(1) + mapOf(BodyArea.LEGS to 2, BodyArea.BACK to 2, BodyArea.CHEST to 2, BodyArea.SHOULDERS to 2, BodyArea.CALVES to 0),
            "full_body_plus" to full,
            "five_day_split" to full,
            "upper_body_builder" to all(1) + mapOf(BodyArea.SHOULDERS to 2, BodyArea.ARMS to 2, BodyArea.ARMS_BACK to 2, BodyArea.CHEST to 2, BodyArea.UPPER_BACK to 2, BodyArea.BACK to 2),
            "back_posture" to all(0) + mapOf(BodyArea.UPPER_BACK to 2, BodyArea.BACK to 2, BodyArea.CORE to 2, BodyArea.SHOULDERS to 1),
            "runner_strength" to all(0) + mapOf(BodyArea.LEGS to 2, BodyArea.GLUTES to 2, BodyArea.LEGS_BACK to 2, BodyArea.CALVES to 2, BodyArea.CORE to 2),
            "easy_joints" to all(1),
            "athletic_base" to full,
        )
    }

    /** Levels for a program; a program we don't know shows the whole body, lightly. */
    fun levels(programId: String): Map<BodyArea, Int> = levels[programId] ?: all(1)

    val goals: List<ProgramGoal> = listOf(
        ProgramGoal("glutes", "Stronger glutes and legs", listOf("glute_focus")),
        ProgramGoal("strong", "Feel strong all over", listOf("strength_foundations", "upper_lower_12", "power_base", "athletic_base", "back_posture")),
        ProgramGoal("muscle", "Build muscle", listOf("push_pull_legs", "upper_lower_12", "full_body_plus", "five_day_split")),
        ProgramGoal("arms", "Toned arms and shoulders", listOf("arms_shoulders", "upper_body_builder")),
        ProgramGoal("lean", "Lose fat, keep muscle", listOf("lean_strong")),
        ProgramGoal("home", "Train at home", listOf("dumbbells_only", "no_equipment")),
        ProgramGoal("start", "Start, or come back", listOf("first_steps", "comeback", "machine_start", "easy_joints")),
        ProgramGoal("busy", "Only 2 days a week", listOf("busy_week", "runner_strength")),
    )

    /** Show the back first when the back side holds more of the work (glutes, back of the legs). */
    fun backFirst(levels: Map<BodyArea, Int>): Boolean {
        val back = levels.filterKeys { it.back && it != BodyArea.ARMS_BACK }.values.sum()
        val front = levels.filterKeys { !it.back && it != BodyArea.SHOULDERS && it != BodyArea.CALVES }.values.sum()
        return back > front
    }

    /** "Glutes, Back of legs" (main focus), or null when nothing stands out (whole body). */
    fun mainText(levels: Map<BodyArea, Int>): String? {
        val main = levels.filterValues { it == 2 }.keys
        if (main.isEmpty() || main.size >= 8) return null
        return main.map { it.label }.distinct().joinToString(", ")
    }
}

// ============================================================================
// Week strip: Monday to Sunday, which days you trained
// ============================================================================

enum class StripState { DONE, TODAY, TODAY_DONE, PAST, FUTURE }

data class StripDay(val letter: String, val date: java.time.LocalDate, val state: StripState)

object WeekStrip {
    /** [trainedAt]: start times of finished workouts (any period; only this week counts). */
    fun compute(trainedAt: List<Long>, now: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale(I18n.lang)): List<StripDay> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val days = trainedAt.mapTo(HashSet()) { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        return (0L until 7L).map { i ->
            val d = monday.plusDays(i)
            val trained = d in days
            val state = when {
                d == today && trained -> StripState.TODAY_DONE
                d == today -> StripState.TODAY
                trained -> StripState.DONE
                d.isBefore(today) -> StripState.PAST
                else -> StripState.FUTURE
            }
            StripDay(d.dayOfWeek.getDisplayName(TextStyle.NARROW, locale).uppercase(locale), d, state)
        }
    }
}

// ============================================================================
// All your records, newest first (same rules as Records.detect, in one pass)
// ============================================================================

data class DatedRecord(val record: PersonalRecord, val at: Long, val workoutId: Long)

object RecordHistory {
    private class Best(var e1rm: Double = 0.0, var heaviest: Double = 0.0, var bodyReps: Int = -1, var maxReps: Int = 0, var seen: Boolean = false)

    fun compute(rows: List<LoggedSet>, names: Map<Long, String>, timed: Set<Long> = emptySet()): List<DatedRecord> {
        val out = mutableListOf<DatedRecord>()
        val best = HashMap<Long, Best>()
        // Workouts in time order (ties: by id), each compared with everything before it.
        val workouts = rows.groupBy { it.workoutId }.values.sortedWith(compareBy({ w -> w.minOf { it.startedAt } }, { w -> w.first().workoutId }))
        for (w in workouts) {
            val at = w.minOf { it.startedAt }
            val wid = w.first().workoutId
            for ((id, sets) in w.groupBy { it.exerciseId }) {
                val b = best.getOrPut(id) { Best() }
                val name = names[id] ?: tr("Exercise")
                val e = sets.maxOf { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) }
                val h = sets.maxOf { it.weightKg }
                val r = sets.maxOf { it.reps }
                val bodyR = sets.filter { it.weightKg == 0.0 }.maxOfOrNull { it.reps }
                if (b.seen) {
                    if (id in timed) {
                        if (r > b.maxReps) out += DatedRecord(PersonalRecord(id, name, PrKind.LONGEST_HOLD, r.toDouble(), b.maxReps.toDouble()), at, wid)
                    } else if (sets.any { it.weightKg > 0 }) {
                        if (b.e1rm > 0 && e > b.e1rm + 0.05) out += DatedRecord(PersonalRecord(id, name, PrKind.ESTIMATED_MAX, e, b.e1rm), at, wid)
                        if (b.heaviest > 0 && h > b.heaviest + 0.01) out += DatedRecord(PersonalRecord(id, name, PrKind.HEAVIEST, h, b.heaviest), at, wid)
                    } else if (b.bodyReps >= 0 && r > b.bodyReps) {
                        out += DatedRecord(PersonalRecord(id, name, PrKind.MOST_REPS, r.toDouble(), b.bodyReps.toDouble()), at, wid)
                    }
                }
                b.seen = true
                b.e1rm = maxOf(b.e1rm, e)
                b.heaviest = maxOf(b.heaviest, h)
                b.maxReps = maxOf(b.maxReps, r)
                if (bodyR != null) b.bodyReps = maxOf(b.bodyReps, bodyR)
            }
        }
        return out.sortedByDescending { it.at }
    }
}

/**
 * The body pictures (man and woman together) that show what a program works, front and back.
 * Names match the picture files in both apps. Programs that work everything lightly share one pair.
 */
object BodyPictures {
    data class Views(val front: String, val back: String) {
        fun side(back: Boolean) = if (back) this.back else front
    }

    val all: List<String> = listOf(
        "body_glute_front", "body_glute_back", "body_strength_front", "body_strength_back",
        "body_ppl_front", "body_ppl_back", "body_arms_front", "body_arms_back",
        "body_lean_front", "body_busy_front", "body_allfront", "body_allback",
    )

    fun of(programId: String): Views = when (programId) {
        "glute_focus" -> Views("body_glute_front", "body_glute_back")
        "strength_foundations" -> Views("body_strength_front", "body_strength_back")
        "push_pull_legs", "upper_lower_12" -> Views("body_ppl_front", "body_ppl_back")
        "arms_shoulders" -> Views("body_arms_front", "body_arms_back")
        "lean_strong" -> Views("body_lean_front", "body_allback")
        "busy_week" -> Views("body_busy_front", "body_allback")
        else -> Views("body_allfront", "body_allback")
    }
}
