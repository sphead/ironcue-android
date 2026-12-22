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

data class Streak(
    val weeks: Int,
    val best: Int,
    val thisWeek: Int,
    val target: Int,
    /** Missed weeks inside the current streak that a monthly rest week covered (Monday-based week numbers). */
    val restWeeks: List<Long> = emptyList(),
    /** Last week was covered by this month's rest week: tell the user their streak is safe. */
    val restWeekLastWeek: Boolean = false,
) {
    val thisWeekDone: Boolean get() = thisWeek >= target
}

object Streaks {
    /** Monday-based week number in local time. */
    fun weekIndex(t: Long, offsetMs: (Long) -> Long = { TimeZone.getDefault().getOffset(it).toLong() }): Long =
        Math.floorDiv(Math.floorDiv(t + offsetMs(t), DAY) + 3, 7L)

    /** Calendar month (year * 12 + month) of a week's Monday. */
    fun monthOfWeek(week: Long): Int = java.time.LocalDate.ofEpochDay(week * 7 - 3).let { it.year * 12 + it.monthValue }

    /**
     * A week counts when you hit your weekly target (your training days, at least 1).
     * The current week never breaks the streak while it's still running.
     *
     * Streak protection: one missed week per calendar month (the month its Monday falls in) is a rest week. It keeps
     * the streak alive without adding to it. It's used automatically, only inside a streak (never two missed weeks
     * in a row), and it's worked out from your history alone, so every phone agrees.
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
        var run = 0
        var best = 0
        var restInRun = mutableListOf<Long>()
        val usedMonths = HashSet<Int>()
        var lastWasRest = false
        val first = perWeek.keys.filter { it <= current }.minOrNull()
        if (first != null) {
            for (w in first until current) {
                if ((perWeek[w] ?: 0) >= goal) {
                    run++
                    lastWasRest = false
                } else if (run > 0 && !lastWasRest && usedMonths.add(monthOfWeek(w))) {
                    restInRun.add(w)
                    lastWasRest = true
                } else {
                    run = 0
                    restInRun = mutableListOf()
                    lastWasRest = false
                }
                best = max(best, run)
            }
        }
        if (thisWeek >= goal) run++
        best = max(best, run)
        return Streak(
            weeks = run, best = best, thisWeek = thisWeek, target = goal,
            restWeeks = if (run > 0) restInRun.toList() else emptyList(),
            restWeekLastWeek = run > 0 && (current - 1) in restInRun,
        )
    }
}

// ============================================================================
// Personal records
// ============================================================================

enum class PrKind { ESTIMATED_MAX, HEAVIEST, MOST_REPS, LONGEST_HOLD }

data class PersonalRecord(
    val exerciseId: Long,
    val name: String,
    val kind: PrKind,
    val value: Double,
    val previous: Double,
) {
    val text: String get() = when (kind) {
        PrKind.ESTIMATED_MAX -> tr("{0}: new best estimated max {1} (was {2})", name, Units.w(value), Units.w(previous))
        PrKind.HEAVIEST -> tr("{0}: heaviest ever, {1} (was {2})", name, Units.w(value), Units.w(previous))
        PrKind.MOST_REPS -> tr("{0}: most reps ever, {1} (was {2})", name, value.toInt(), previous.toInt())
        PrKind.LONGEST_HOLD -> tr("{0}: longest ever, {1} s (was {2} s)", name, value.toInt(), previous.toInt())
    }
}

object Records {
    /** PRs set in one workout compared with everything logged before it. First-time exercises don't count. */
    fun detect(workout: List<LoggedSet>, before: List<LoggedSet>, names: Map<Long, String>, timed: Set<Long> = emptySet()): List<PersonalRecord> {
        val out = mutableListOf<PersonalRecord>()
        for ((id, sets) in workout.groupBy { it.exerciseId }) {
            val prior = before.filter { it.exerciseId == id }
            if (prior.isEmpty()) continue
            val name = names[id] ?: tr("Exercise")
            if (id in timed) {
                // Holds and carries: the reps field holds seconds, and there's no weight.
                val r = sets.maxOf { it.reps }
                val pr = prior.maxOfOrNull { it.reps } ?: continue
                if (r > pr) out += PersonalRecord(id, name, PrKind.LONGEST_HOLD, r.toDouble(), pr.toDouble())
                continue
            }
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
        if (workouts == 0) return tr("No workouts this month yet.")
        val tonnes = Units.whole(volumeKg)
        val change = volumeChangePct?.let { tr(" ({0}{1}% vs last month)", if (it >= 0) "+" else "", it.roundToInt()) } ?: ""
        return tr("{0} workouts, {1} sets, {2} lifted{3}.", workouts, sets, tonnes, change)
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
            if (b > 0 && n > 0) LiftChange(id, byId[id]?.name ?: tr("Exercise"), b, n) else null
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
    /** started_at (local time) keeps two workouts on the same day apart when the file is imported again. */
    const val HEADER = "date,workout,exercise,set,weight_kg,weight_lb,reps,reps_left,started_at"

    data class Row(
        val dateIso: String,
        val workout: String,
        val exercise: String,
        val setNumber: Int,
        val weightKg: Double,
        val reps: Int,
        val rir: Int?,
        val startedAt: String = "",
    )

    fun build(rows: List<Row>): String = buildString {
        append(HEADER).append('\n')
        for (r in rows) {
            append(listOf(
                r.dateIso, esc(r.workout), esc(r.exercise), r.setNumber.toString(),
                num(r.weightKg), num(r.weightKg * Units.LB_PER_KG), r.reps.toString(), r.rir?.toString() ?: "", r.startedAt,
            ).joinToString(",")).append('\n')
        }
    }

    private fun num(v: Double): String {
        val r = (v * 100).roundToInt() / 100.0
        return if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString()
    }

    /**
     * Quotes fields with commas, quotes or line breaks, and defuses names starting with = + - @ (or a tab),
     * which spreadsheet apps would otherwise run as formulas when the file is opened.
     */
    internal fun esc(raw: String): String {
        val s = if (raw.isNotEmpty() && raw[0] in "=+-@\t\r") "'$raw" else raw
        return if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }
}

// ============================================================================
// Ask the coach (offline, answers from your own logs; no data leaves the phone)
// ============================================================================

data class CoachAnswer(val text: String, val suggestions: List<String> = emptyList())

object CoachQA {
    val PAIN: String get() = tr("What if something hurts?")
    /** "Why did my <exercise> go down?", for the lifts you train most. */
    fun whyDrop(name: String): String = tr("Why did {0} go down?", name)

    val starters: List<String> get() = listOf(
        tr("Why did my bench drop?"),
        tr("Can I train legs two days in a row?"),
        tr("How long should I rest?"),
        tr("Am I getting stronger?"),
        tr("I'm stuck. What now?"),
        tr("What does reps left mean?"),
        tr("What happens after a break?"),
        PAIN,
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
        if (has("pain", "hurt", "injur", "sharp", "pop", "tingl", "numb", "chest pain", "dizzy", "faint", "douleur", "mal ", "mal à", "blessure", "blessé", "engourdi", "étourdi", "vertige", "dolor", "duele", "lesión", "lesion", "entumec", "mareo")) {
            return CoachAnswer(
                tr("I can't assess pain or injuries. Stop the exercise that causes it. If pain is sharp, sudden, spreading, ") +
                    tr("comes with numbness, dizziness or chest pain, or doesn't go away, see a health professional. ") +
                    tr("You can tap \"Avoid an area\" on the Coach screen to leave out exercises that load it today."),
                listOf(tr("How long should I rest?"), tr("What happens after a break?")),
            )
        }
        if (has("diet", "protein", "calorie", " eat", "food", "supplement", "creatine", "lose weight", "fat loss", "bulking", "cutting", "diète", "protéine", "calorie", "manger", "nutrition", "perdre du poids", "dieta", "proteína", "comer", "adelgazar")) {
            return CoachAnswer(
                tr("Ironcue coaches your training, not your diet. Steady sleep and eating enough protein help recovery, ") +
                    tr("but for a personal nutrition plan talk to a registered dietitian or your doctor."),
            )
        }
        if (has("stuck", "plateau", "stall", "not progress", "no progress", "stagne", "bloqué", "plafonne", "estancad", "meseta")) {
            val lift = ex ?: mostTrained(exercises, history)
            val extra = lift?.let { trendLine(it, history[it.id].orEmpty(), now) } ?: ""
            return CoachAnswer(
                tr("When your estimated max hasn't improved for 3 sessions, I automatically drop the weight ~10% for one session, ") +
                    tr("then build back up. That usually breaks a plateau. A program block (Progress → Program) adds a planned lighter week too. ") +
                    tr("Sleep, stress and missed sessions are the most common causes. {0}", extra).trim(),
                listOf(tr("Am I getting stronger?"), tr("What happens after a break?")),
            )
        }
        if (has("drop", "went down", "lower", "lighter", "decrease", "less weight", "why did", "why is", "why was", "deload", "baissé", "baisse", "diminu", "plus léger", "pourquoi mon", "pourquoi ma", "bajó", "menos peso", "por qué bajó", "por qué mi")) {
            if (ex != null) {
                val sessions = history[ex.id].orEmpty()
                if (sessions.isEmpty()) return CoachAnswer(tr("You haven't logged {0} yet, so there's nothing to explain. Log a session and I'll start adjusting it.", ex.name))
                val prof = profile ?: CoachProfile(com.repwise.app.model.Goal.HYPERTROPHY, com.repwise.app.model.Experience.BEGINNER, 3, com.repwise.app.model.Equipment.FULL_GYM)
                val sch = ProgressionEngine.scheme(prof.goal, prof.experience, ex.isCompound)
                val next = ProgressionEngine.prescribe(ex, sch, sessions)
                return CoachAnswer(
                    tr("Here's what I see for {0}: {1} {2}", ex.name, next.reason, trendLine(ex, sessions, now)).trim() +
                        tr(" Weights also go down after a break, on a lighter week, when you tap \"Feeling off\" or \"Too heavy\"."),
                    listOf(tr("I'm stuck. What now?"), tr("Am I getting stronger?")),
                )
            }
            return CoachAnswer(
                tr("Weights go down for a few reasons: you missed the bottom of the rep range twice, your estimated max stalled for 3 sessions ") +
                    tr("(a planned lighter session), you're back after 2+ weeks off, it's a program lighter week, or you tapped \"Feeling off\" or \"Too heavy\". ") +
                    tr("Pick an exercise below and I'll check your logs."),
                topTrained(exercises, history).map { whyDrop(it.name) },
            )
        }
        if (has("in a row", "two days", "2 days", "back to back", "every day", "consecutive", "same muscle", "again today", "de suite", "deux jours", "consécutif", "chaque jour", "seguidos", "dos días", "cada día", "todos los días")) {
            val m = muscle ?: Muscle.QUADS
            val hours = ProgressionEngine.recoveryHours(m).toInt()
            val last = lastTrained(m, exercises, history)
            val status = last?.let {
                val h = ((now - it) / 3_600_000L).toInt()
                if (h >= hours) tr(" Your {0} were last trained {1} days ago, so they should be ready.", m.label.lowercase(), h / 24)
                else tr(" Your {0} were trained {1} hours ago, so they're about {2}% recovered.", m.label.lowercase(), h, (h * 100 / hours))
            } ?: ""
            return CoachAnswer(
                tr("You can, but it's rarely the best use of your effort. I plan around ~{0} hours of recovery for {1} ", hours, m.label.lowercase()) +
                    tr("(72 h for big muscles, 48 h for small ones) and pick the most recovered day for you.{0} ", status) +
                    tr("Light work or a different muscle group on the next day is fine."),
            )
        }
        if (has("rest", "between sets", "how long", "repos", "reposer", "combien de temps", "descans", "cuánto tiempo")) {
            return CoachAnswer(
                tr("Rest about 2–3 minutes between sets of big lifts (squats, presses, rows) and 60–90 seconds for smaller exercises. ") +
                    tr("Supersets rest after both exercises. The rest timer sets this for you; tap +30 s if you need more. ") +
                    tr("Resting longer is fine if it means better reps."),
            )
        }
        if (has("rir", "reps left", "reps in reserve", "in the tank", "failure", "réserve", "échec", "reserva", "fallo")) {
            return CoachAnswer(
                tr("\"Reps left\" is how many more clean reps you could have done when you stopped. 2 left means you stopped with 2 in the tank. ") +
                    tr("I use it to set your next weights: if sets feel easier than planned, the weight goes up faster. ") +
                    tr("You don't need to go to failure to get stronger."),
            )
        }
        if (has("sore", "doms", "stiff", "ache", "courbature", "raide", "agujetas", "rígid")) {
            return CoachAnswer(
                tr("Muscle soreness a day or two after training is normal, especially after new exercises or a break, and fades as you adapt. ") +
                    tr("Easy movement helps. Soreness isn't required for progress. Pain in a joint, or pain that is sharp or lasting, is different: see a health professional."),
            )
        }
        if (has("break", "vacation", "holiday", "missed", "sick", "time off", "came back", "coming back", "skip", "pause", "vacances", "malade", "manqué", "retour", "vacaciones", "enfermo", "volver", "dejo de entrenar", "semanas sin")) {
            return CoachAnswer(
                tr("After 2–4 weeks away from a lift I start you about 10% lighter; after 4+ weeks, about 20% lighter. ") +
                    tr("If that feels easy, you're back to normal weights the next session. Missing a few days changes nothing: just pick up where you left off."),
            )
        }
        if (has("warm", "échauff", "calentam")) {
            return CoachAnswer(
                tr("For big lifts I add warm-up sets that ramp up to your working weight (for example empty bar × 10, 50% × 8, 70% × 5, 85% × 3). ") +
                    tr("They're shown on the workout screen and don't count toward your progress. Small exercises usually don't need them."),
            )
        }
        if (has("how many sets", "volume", "enough sets", "sets per", "combien de séries", "volumen", "cuántas series")) {
            val t = ProgressionEngine.weeklyTarget(profile?.goal)
            return CoachAnswer(
                tr("I aim for about {0} hard sets per muscle per week for your goal, and add a set when a muscle falls far behind. ", t) +
                    tr("You can see your sets per muscle on the Progress tab."),
            )
        }
        if (has("stronger", "progress", "how am i", "improv", "doing", "plus fort", "progrès", "progresse", "más fuerte", "progreso")) {
            val lines = exercises.mapNotNull { e ->
                val s = history[e.id].orEmpty().filter { it.sets.isNotEmpty() }.sortedBy { it.timestamp }
                if (s.size < 2 || s.last().sets.all { it.weightKg == 0.0 }) return@mapNotNull null
                val first = ProgressionEngine.bestE1rm(s.first())
                val last = s.takeLast(3).maxOf { ProgressionEngine.bestE1rm(it) }
                if (first <= 0) null else Triple(e.name, first, last)
            }.sortedByDescending { abs(it.third - it.second) }.take(3)
            if (lines.isEmpty()) return CoachAnswer(tr("Log each lift at least twice and I'll show you how your strength is changing."))
            val txt = lines.joinToString("; ") { (n, a, b) ->
                val pct = ((b - a) / a * 100).roundToInt()
                "$n ${Units.num(a)} → ${Units.w(b)} (${if (pct >= 0) "+" else ""}$pct%)"
            }
            return CoachAnswer(tr("Estimated max since you started: {0}. More on the Progress tab.", txt), listOf(tr("I'm stuck. What now?")))
        }
        return CoachAnswer(
            tr("I can answer questions about your training from your own logs. Try one of these:"),
            starters,
        )
    }

    private fun trendLine(ex: ExerciseInfo, sessions: List<ExerciseSession>, now: Long): String {
        val pts = sessions.map { E1rmPoint(it.timestamp, ProgressionEngine.bestE1rm(it)) }.filter { it.value > 0 }
        val f = StatsCalculator.forecast(pts, now) ?: return ""
        return if (f.flat) tr("Your {0} trend is flat right now.", ex.name)
        else tr("Your {0} trend is {1}{2} {3}/week.", ex.name, if (f.kgPerWeek >= 0) "+" else "", Units.num(f.kgPerWeek), Units.label)
    }

    private fun lastTrained(m: Muscle, exercises: List<ExerciseInfo>, history: Map<Long, List<ExerciseSession>>): Long? =
        exercises.filter { it.muscle == m }.flatMap { history[it.id].orEmpty() }.maxOfOrNull { it.timestamp }

    /** Up to three lifts you've logged most. */
    fun topTrained(exercises: List<ExerciseInfo>, history: Map<Long, List<ExerciseSession>>): List<ExerciseInfo> =
        exercises.filter { (history[it.id]?.size ?: 0) > 0 }.sortedByDescending { history[it.id]?.size ?: 0 }.take(3)

    private fun mostTrained(exercises: List<ExerciseInfo>, history: Map<Long, List<ExerciseSession>>): ExerciseInfo? =
        exercises.filter { it.equipType != EquipType.BODYWEIGHT }.maxByOrNull { history[it.id]?.size ?: 0 }
            ?.takeIf { (history[it.id]?.size ?: 0) > 0 }

    private val aliases = mapOf(
        "bench" to "bench press", "squat" to "squat", "deadlift" to "deadlift", "rdl" to "romanian deadlift",
        "ohp" to "overhead press", "row" to "row", "pull-up" to "pull-up", "pullup" to "pull-up", "curl" to "curl",
        "press" to "press", "dip" to "dips",
        "développé couché" to "développé couché", "soulevé de terre" to "soulevé de terre", "rowing" to "rowing",
        "traction" to "traction", "press de banca" to "press de banca", "sentadilla" to "sentadilla",
        "peso muerto" to "peso muerto", "remo" to "remo", "dominada" to "dominada", "lunge" to "lunge", "hip thrust" to "hip thrust", "pulldown" to "pulldown",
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
        q.contains("calf") || q.contains("calves") || q.contains("mollet") || q.contains("gemelo") -> Muscle.CALVES
        q.contains("leg") || q.contains("jambe") || q.contains("pierna") || q.contains("quad") || q.contains("squat") -> Muscle.QUADS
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
