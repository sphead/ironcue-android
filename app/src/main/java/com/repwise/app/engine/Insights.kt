package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val DAY = 24 * 3_600_000L
private const val WEEK = 7 * DAY

/** One logged set with its workout (platform-neutral; same as Swift's LoggedSet). */
data class LoggedSet(
    val exerciseId: Long,
    val workoutId: Long,
    val weightKg: Double,
    val reps: Int,
    val rir: Int?,
    val startedAt: Long,
)

// ============================================================================
// Weekly streaks (forgiving: weeks, not days)
// ============================================================================

data class Streak(val weeks: Int, val best: Int, val thisWeek: Int, val target: Int) {
    val thisWeekDone: Boolean get() = thisWeek >= target
}

object Streaks {
    /** Monday-based week number in local time. */
    fun weekIndex(t: Long, offsetMs: (Long) -> Long = { TimeZone.getDefault().getOffset(it).toLong() }): Long =
        Math.floorDiv(Math.floorDiv(t + offsetMs(t), DAY) + 3, 7L)

    /**
     * A week counts when you hit your weekly target (your training days, at least 1).
     * The current week never breaks the streak while it's still running.
     */
    fun compute(
        workoutTimes: List<Long>,
        target: Int,
        now: Long,
        offsetMs: (Long) -> Long = { TimeZone.getDefault().getOffset(it).toLong() },
    ): Streak {
        val goal = max(1, target)
        val perWeek = workoutTimes.groupingBy { weekIndex(it, offsetMs) }.eachCount()
        val current = weekIndex(now, offsetMs)
        val thisWeek = perWeek[current] ?: 0
        var streak = 0
        var w = current - 1
        while ((perWeek[w] ?: 0) >= goal) { streak++; w-- }
        if (thisWeek >= goal) streak++
        // Best streak ever.
        var best = 0
        var run = 0
        if (perWeek.isNotEmpty()) {
            for (wk in perWeek.keys.min()..current) {
                if ((perWeek[wk] ?: 0) >= goal) { run++; best = max(best, run) } else if (wk != current) run = 0
            }
        }
        return Streak(streak, max(best, streak), thisWeek, goal)
    }
}

// ============================================================================
// Personal records
// ============================================================================

enum class PrKind { ESTIMATED_MAX, HEAVIEST, MOST_REPS }

data class PersonalRecord(
    val exerciseId: Long,
    val name: String,
    val kind: PrKind,
    val value: Double,
    val previous: Double,
) {
    val text: String get() = when (kind) {
        PrKind.ESTIMATED_MAX -> "$name: new best estimated max ${Units.w(value)} (was ${Units.w(previous)})"
        PrKind.HEAVIEST -> "$name: heaviest ever, ${Units.w(value)} (was ${Units.w(previous)})"
        PrKind.MOST_REPS -> "$name: most reps ever, ${value.toInt()} (was ${previous.toInt()})"
    }
}

object Records {
    /** PRs set in one workout compared with everything logged before it. First-time exercises don't count. */
    fun detect(workout: List<LoggedSet>, before: List<LoggedSet>, names: Map<Long, String>): List<PersonalRecord> {
        val out = mutableListOf<PersonalRecord>()
        for ((id, sets) in workout.groupBy { it.exerciseId }) {
            val prior = before.filter { it.exerciseId == id }
            if (prior.isEmpty()) continue
            val name = names[id] ?: "Exercise"
            val weighted = sets.any { it.weightKg > 0 }
            if (weighted) {
                val e = sets.maxOf { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) }
                val pe = prior.maxOf { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) }
                if (pe > 0 && e > pe + 0.05) out += PersonalRecord(id, name, PrKind.ESTIMATED_MAX, e, pe)
                val h = sets.maxOf { it.weightKg }
                val ph = prior.maxOf { it.weightKg }
                if (ph > 0 && h > ph + 0.01) out += PersonalRecord(id, name, PrKind.HEAVIEST, h, ph)
            } else {
                val r = sets.maxOf { it.reps }
                val pr = prior.filter { it.weightKg == 0.0 }.maxOfOrNull { it.reps } ?: continue
                if (r > pr) out += PersonalRecord(id, name, PrKind.MOST_REPS, r.toDouble(), pr.toDouble())
            }
        }
        return out
    }
}

// ============================================================================
// Monthly recap
// ============================================================================

data class MonthlyRecap(
    val workouts: Int,
    val sets: Int,
    val volumeKg: Double,
    val prevVolumeKg: Double,
    val prevWorkouts: Int,
    val records: Int,
    val bestLift: LiftChange?,
    val topMuscle: Muscle?,
) {
    val volumeChangePct: Double? get() = if (prevVolumeKg > 0) (volumeKg - prevVolumeKg) / prevVolumeKg * 100 else null

    fun headline(): String {
        if (workouts == 0) return "No workouts this month yet."
        val tonnes = Units.whole(volumeKg)
        val change = volumeChangePct?.let { " (${if (it >= 0) "+" else ""}${it.roundToInt()}% vs last month)" } ?: ""
        return "$workouts workouts, $sets sets, $tonnes lifted$change."
    }
}

object Recaps {
    /** [start, end) is this month in local time; [prevStart, start) the month before. */
    fun month(rows: List<LoggedSet>, exercises: List<ExerciseInfo>, start: Long, end: Long, prevStart: Long): MonthlyRecap {
        val byId = exercises.associateBy { it.id }
        val now = rows.filter { it.startedAt in start until end }
        val prev = rows.filter { it.startedAt in prevStart until start }
        fun vol(r: List<LoggedSet>) = r.sumOf { it.weightKg * it.reps }

        var prs = 0
        for ((_, w) in now.groupBy { it.workoutId }.toList().sortedBy { it.second.first().startedAt }) {
            val t = w.first().startedAt
            prs += Records.detect(w, rows.filter { it.startedAt < t }, emptyMap()).count { it.kind != PrKind.HEAVIEST }
        }

        val changes = now.map { it.exerciseId }.distinct().mapNotNull { id ->
            val b = rows.filter { it.exerciseId == id && it.startedAt < start }.maxOfOrNull { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) } ?: 0.0
            val n = now.filter { it.exerciseId == id }.maxOf { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) }
            if (b > 0 && n > 0) LiftChange(id, byId[id]?.name ?: "Exercise", b, n) else null
        }
        val muscles = now.mapNotNull { byId[it.exerciseId]?.muscle }.groupingBy { it }.eachCount()
        return MonthlyRecap(
            workouts = now.map { it.workoutId }.distinct().size,
            sets = now.size,
            volumeKg = vol(now),
            prevVolumeKg = vol(prev),
            prevWorkouts = prev.map { it.workoutId }.distinct().size,
            records = prs,
            bestLift = changes.filter { it.now > it.before }.maxByOrNull { it.pct },
            topMuscle = muscles.maxByOrNull { it.value }?.key,
        )
    }
}

// ============================================================================
// CSV export (your data, in a spreadsheet-friendly file)
// ============================================================================

object CsvExport {
    const val HEADER = "date,workout,exercise,set,weight_kg,weight_lb,reps,reps_left"

    data class Row(
        val dateIso: String,
        val workout: String,
        val exercise: String,
        val setNumber: Int,
        val weightKg: Double,
        val reps: Int,
        val rir: Int?,
    )

    fun build(rows: List<Row>): String = buildString {
        append(HEADER).append('\n')
        for (r in rows) {
            append(listOf(
                r.dateIso, esc(r.workout), esc(r.exercise), r.setNumber.toString(),
                num(r.weightKg), num(r.weightKg * Units.LB_PER_KG), r.reps.toString(), r.rir?.toString() ?: "",
            ).joinToString(",")).append('\n')
        }
    }

    private fun num(v: Double): String {
        val r = (v * 100).roundToInt() / 100.0
        return if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString()
    }

    private fun esc(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}

// ============================================================================
// Ask the coach (offline, answers from your own logs; no data leaves the phone)
// ============================================================================

data class CoachAnswer(val text: String, val suggestions: List<String> = emptyList())

object CoachQA {
    val starters = listOf(
        "Why did my bench drop?",
        "Can I train legs two days in a row?",
        "How long should I rest?",
        "Am I getting stronger?",
        "I'm stuck. What now?",
        "What does reps left mean?",
    )

    fun answer(
        question: String,
        exercises: List<ExerciseInfo>,
        history: Map<Long, List<ExerciseSession>>,
        profile: CoachProfile?,
        now: Long,
    ): CoachAnswer {
        val q = question.lowercase()
        fun has(vararg w: String) = w.any { q.contains(it) }
        val ex = findExercise(q, exercises, history)
        val muscle = findMuscle(q)

        // Safety first: never assess pain.
        if (has("pain", "hurt", "injur", "sharp", "pop", "tingl", "numb", "chest pain", "dizzy", "faint")) {
            return CoachAnswer(
                "I can't assess pain or injuries. Stop the exercise that causes it. If pain is sharp, sudden, spreading, " +
                    "comes with numbness, dizziness or chest pain, or doesn't go away, see a health professional. " +
                    "You can tap \"Avoid an area\" on the Coach screen to leave out exercises that load it today.",
                listOf("How long should I rest?", "What happens after a break?"),
            )
        }
        if (has("diet", "protein", "calorie", " eat", "food", "supplement", "creatine", "lose weight", "fat loss", "bulking", "cutting")) {
            return CoachAnswer(
                "RepWise coaches your training, not your diet. Steady sleep and eating enough protein help recovery, " +
                    "but for a personal nutrition plan talk to a registered dietitian or your doctor.",
            )
        }
        if (has("stuck", "plateau", "stall", "not progress", "no progress")) {
            val lift = ex ?: mostTrained(exercises, history)
            val extra = lift?.let { trendLine(it, history[it.id].orEmpty(), now) } ?: ""
            return CoachAnswer(
                "When your estimated max hasn't improved for 3 sessions, I automatically drop the weight ~10% for one session, " +
                    "then build back up. That usually breaks a plateau. A program block (Progress → Program) adds a planned lighter week too. " +
                    "Sleep, stress and missed sessions are the most common causes. $extra".trim(),
                listOf("Am I getting stronger?", "What happens after a break?"),
            )
        }
        if (has("drop", "went down", "lower", "lighter", "decrease", "less weight", "why did", "why is", "why was", "deload")) {
            if (ex != null) {
                val sessions = history[ex.id].orEmpty()
                if (sessions.isEmpty()) return CoachAnswer("You haven't logged ${ex.name} yet, so there's nothing to explain. Log a session and I'll start adjusting it.")
                val prof = profile ?: CoachProfile(com.repwise.app.model.Goal.HYPERTROPHY, com.repwise.app.model.Experience.BEGINNER, 3, com.repwise.app.model.Equipment.FULL_GYM)
                val sch = ProgressionEngine.scheme(prof.goal, prof.experience, ex.isCompound)
                val next = ProgressionEngine.prescribe(ex, sch, sessions)
                return CoachAnswer(
                    "Here's what I see for ${ex.name}: ${next.reason} ${trendLine(ex, sessions, now)}".trim() +
                        " Weights also go down after a break, on a lighter week, when you tap \"Feeling off\" or \"Too heavy\".",
                    listOf("I'm stuck. What now?", "Am I getting stronger?"),
                )
            }
            return CoachAnswer(
                "Weights go down for a few reasons: you missed the bottom of the rep range twice, your estimated max stalled for 3 sessions " +
                    "(a planned lighter session), you're back after 2+ weeks off, it's a program lighter week, or you tapped \"Feeling off\" or \"Too heavy\". " +
                    "Tell me the exercise (for example \"why did my squat drop?\") and I'll check your logs.",
            )
        }
        if (has("in a row", "two days", "2 days", "back to back", "every day", "consecutive", "same muscle", "again today")) {
            val m = muscle ?: Muscle.QUADS
            val hours = ProgressionEngine.recoveryHours(m).toInt()
            val last = lastTrained(m, exercises, history)
            val status = last?.let {
                val h = ((now - it) / 3_600_000L).toInt()
                if (h >= hours) " Your ${m.label.lowercase()} were last trained ${h / 24} days ago, so they should be ready."
                else " Your ${m.label.lowercase()} were trained ${h} hours ago, so they're about ${(h * 100 / hours)}% recovered."
            } ?: ""
            return CoachAnswer(
                "You can, but it's rarely the best use of your effort. I plan around ~${hours} hours of recovery for ${m.label.lowercase()} " +
                    "(72 h for big muscles, 48 h for small ones) and pick the most recovered day for you.$status " +
                    "Light work or a different muscle group on the next day is fine.",
            )
        }
        if (has("rest", "between sets", "how long")) {
            return CoachAnswer(
                "Rest about 2–3 minutes between sets of big lifts (squats, presses, rows) and 60–90 seconds for smaller exercises. " +
                    "Supersets rest after both exercises. The rest timer sets this for you; tap +30 s if you need more. " +
                    "Resting longer is fine if it means better reps.",
            )
        }
        if (has("rir", "reps left", "reps in reserve", "in the tank", "failure")) {
            return CoachAnswer(
                "\"Reps left\" is how many more clean reps you could have done when you stopped. 2 left means you stopped with 2 in the tank. " +
                    "I use it to set your next weights: if sets feel easier than planned, the weight goes up faster. " +
                    "You don't need to go to failure to get stronger.",
            )
        }
        if (has("sore", "doms", "stiff", "ache")) {
            return CoachAnswer(
                "Muscle soreness a day or two after training is normal, especially after new exercises or a break, and fades as you adapt. " +
                    "Easy movement helps. Soreness isn't required for progress. Pain in a joint, or pain that is sharp or lasting, is different: see a health professional.",
            )
        }
        if (has("break", "vacation", "holiday", "missed", "sick", "time off", "came back", "coming back", "skip")) {
            return CoachAnswer(
                "After 2–4 weeks away from a lift I start you about 10% lighter; after 4+ weeks, about 20% lighter. " +
                    "If that feels easy, you're back to normal weights the next session. Missing a few days changes nothing: just pick up where you left off.",
            )
        }
        if (has("warm")) {
            return CoachAnswer(
                "For big lifts I add warm-up sets that ramp up to your working weight (for example empty bar × 10, 50% × 8, 70% × 5, 85% × 3). " +
                    "They're shown on the workout screen and don't count toward your progress. Small exercises usually don't need them.",
            )
        }
        if (has("how many sets", "volume", "enough sets", "sets per")) {
            val t = ProgressionEngine.weeklyTarget(profile?.goal)
            return CoachAnswer(
                "I aim for about $t hard sets per muscle per week for your goal, and add a set when a muscle falls far behind. " +
                    "You can see your sets per muscle on the Progress tab.",
            )
        }
        if (has("stronger", "progress", "how am i", "improv", "doing")) {
            val lines = exercises.mapNotNull { e ->
                val s = history[e.id].orEmpty().filter { it.sets.isNotEmpty() }.sortedBy { it.timestamp }
                if (s.size < 2 || s.last().sets.all { it.weightKg == 0.0 }) return@mapNotNull null
                val first = ProgressionEngine.bestE1rm(s.first())
                val last = s.takeLast(3).maxOf { ProgressionEngine.bestE1rm(it) }
                if (first <= 0) null else Triple(e.name, first, last)
            }.sortedByDescending { abs(it.third - it.second) }.take(3)
            if (lines.isEmpty()) return CoachAnswer("Log each lift at least twice and I'll show you how your strength is changing.")
            val txt = lines.joinToString("; ") { (n, a, b) ->
                val pct = ((b - a) / a * 100).roundToInt()
                "$n ${Units.num(a)} → ${Units.w(b)} (${if (pct >= 0) "+" else ""}$pct%)"
            }
            return CoachAnswer("Estimated max since you started: $txt. More on the Progress tab.", listOf("I'm stuck. What now?"))
        }
        return CoachAnswer(
            "I can answer questions about your training from your own logs. Try one of these:",
            starters,
        )
    }

    private fun trendLine(ex: ExerciseInfo, sessions: List<ExerciseSession>, now: Long): String {
        val pts = sessions.map { E1rmPoint(it.timestamp, ProgressionEngine.bestE1rm(it)) }.filter { it.value > 0 }
        val f = StatsCalculator.forecast(pts, now) ?: return ""
        return if (f.flat) "Your ${ex.name} trend is flat right now."
        else "Your ${ex.name} trend is ${if (f.kgPerWeek >= 0) "+" else ""}${Units.num(f.kgPerWeek)} ${Units.label}/week."
    }

    private fun lastTrained(m: Muscle, exercises: List<ExerciseInfo>, history: Map<Long, List<ExerciseSession>>): Long? =
        exercises.filter { it.muscle == m }.flatMap { history[it.id].orEmpty() }.maxOfOrNull { it.timestamp }

    private fun mostTrained(exercises: List<ExerciseInfo>, history: Map<Long, List<ExerciseSession>>): ExerciseInfo? =
        exercises.filter { it.equipType != EquipType.BODYWEIGHT }.maxByOrNull { history[it.id]?.size ?: 0 }
            ?.takeIf { (history[it.id]?.size ?: 0) > 0 }

    private val aliases = mapOf(
        "bench" to "bench press", "squat" to "squat", "deadlift" to "deadlift", "rdl" to "romanian deadlift",
        "ohp" to "overhead press", "row" to "row", "pull-up" to "pull-up", "pullup" to "pull-up", "curl" to "curl",
        "press" to "press", "dip" to "dips", "lunge" to "lunge", "hip thrust" to "hip thrust", "pulldown" to "pulldown",
    )

    /** Matches an exercise named in the question; prefers the one you've logged most. */
    fun findExercise(q: String, exercises: List<ExerciseInfo>, history: Map<Long, List<ExerciseSession>>): ExerciseInfo? {
        val direct = exercises.filter { q.contains(it.name.lowercase()) }
        if (direct.isNotEmpty()) return direct.maxByOrNull { it.name.length }
        val key = aliases.keys.sortedByDescending { it.length }.firstOrNull { q.contains(it) } ?: return null
        val term = aliases.getValue(key)
        val matches = exercises.filter { it.name.lowercase().contains(term) }
        return matches.maxWithOrNull(compareBy<ExerciseInfo>({ history[it.id]?.size ?: 0 }, { if (it.equipType == EquipType.BARBELL) 1 else 0 }))
    }

    private fun findMuscle(q: String): Muscle? = when {
        q.contains("leg") || q.contains("quad") || q.contains("squat") -> Muscle.QUADS
        q.contains("hamstring") -> Muscle.HAMSTRINGS
        q.contains("glute") -> Muscle.GLUTES
        q.contains("chest") || q.contains("bench") -> Muscle.CHEST
        q.contains("back") && !q.contains("back to back") -> Muscle.BACK
        q.contains("shoulder") -> Muscle.SHOULDERS
        q.contains("bicep") || q.contains("arm") -> Muscle.BICEPS
        q.contains("tricep") -> Muscle.TRICEPS
        q.contains("abs") || q.contains("core") -> Muscle.CORE
        else -> null
    }
}
