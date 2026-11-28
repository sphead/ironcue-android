package com.repwise.app.engine

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

// ============================================================================
// Fair fight: partners compare how much each improved on their own lifts, not who lifts more.
// ============================================================================

data class FairScore(
    /** Average strength improvement this period vs your own baseline, in % (null = not enough data yet). */
    val pct: Double?,
    /** Lifts that counted (trained in the period and in the baseline). */
    val lifts: Int,
    /** Workouts in the period. */
    val sessions: Int,
)

object FairFight {
    /** The baseline is your best on each lift in the 12 weeks before the period. */
    const val BASELINE_DAYS = 84
    /** One lift can move the score by at most this much, so one fluke doesn't decide the month. */
    const val CAP = 0.5

    /**
     * For each lift done both in the period and in the baseline, compares your best estimated
     * 1-rep max (weight × reps, adjusted for reps left) and averages the % change.
     */
    fun score(history: Map<Long, List<ExerciseSession>>, periodStart: Long, periodEnd: Long): FairScore {
        val baseStart = periodStart - BASELINE_DAYS * 86_400_000L
        val changes = history.values.mapNotNull { sessions ->
            val base = sessions.filter { it.timestamp in baseStart until periodStart }.maxOfOrNull(ProgressionEngine::bestE1rm) ?: return@mapNotNull null
            val now = sessions.filter { it.timestamp in periodStart until periodEnd }.maxOfOrNull(ProgressionEngine::bestE1rm) ?: return@mapNotNull null
            if (base <= 0 || now <= 0) null else ((now - base) / base).coerceIn(-CAP, CAP)
        }
        val sessions = history.values.flatten().filter { it.timestamp in periodStart until periodEnd }.map { it.timestamp }.distinct().size
        val pct = if (changes.isEmpty()) null else (changes.average() * 1000).roundToInt() / 10.0
        return FairScore(pct, changes.size, sessions)
    }

    /**
     * Crew leaderboard: highest improvement first; scores within 0.2% rank by who trained more often.
     * People without a score yet go last, in the given order.
     */
    fun <K> ranking(entries: List<Pair<K, FairScore?>>): List<Pair<K, FairScore?>> {
        val scored = entries.filter { it.second?.pct != null }
        val cmp = Comparator<Pair<K, FairScore?>> { a, b ->
            val pa = a.second!!.pct!!
            val pb = b.second!!.pct!!
            if (kotlin.math.abs(pa - pb) >= 0.2) pb.compareTo(pa) else b.second!!.sessions.compareTo(a.second!!.sessions)
        }
        return scored.sortedWith(cmp) + entries.filter { it.second?.pct == null }
    }

    enum class Verdict { ME, PARTNER, TIE, NOT_YET }

    /** Higher improvement wins; within 0.2% it's a tie, decided by who trained more often. */
    fun verdict(mine: FairScore?, theirs: FairScore?): Verdict {
        val a = mine?.pct
        val b = theirs?.pct
        if (a == null || b == null) return Verdict.NOT_YET
        if (kotlin.math.abs(a - b) >= 0.2) return if (a > b) Verdict.ME else Verdict.PARTNER
        val sa = mine.sessions
        val sb = theirs.sessions
        return if (sa == sb) Verdict.TIE else if (sa > sb) Verdict.ME else Verdict.PARTNER
    }
}

// ============================================================================
// Synced program: partners share training days and the day type (Upper, Legs…); each keeps their own weights.
// ============================================================================

enum class SyncSplit(val days: List<DayType>, private val labelEn: String) {
    FULL_BODY(listOf(DayType.FULL_BODY), "Full body"),
    UPPER_LOWER(listOf(DayType.UPPER, DayType.LOWER), "Upper / Lower"),
    PUSH_PULL_LEGS(listOf(DayType.PUSH, DayType.PULL, DayType.LEGS), "Push / Pull / Legs");

    val label: String get() = tr(labelEn)

    companion object {
        fun parse(s: String?): SyncSplit? = entries.firstOrNull { it.name == s }
        /** A split that suits both people's days per week (the smaller of the two decides). */
        fun suggested(daysA: Int, daysB: Int): SyncSplit = when (minOf(daysA, daysB)) {
            in 0..3 -> FULL_BODY
            4 -> UPPER_LOWER
            else -> PUSH_PULL_LEGS
        }
    }
}

data class SyncedDay(val date: LocalDate, val day: DayType, val trainingDay: Boolean)

object SyncedSchedule {
    /**
     * The day type for [date]: the split's rotation advances on each shared training day since [anchor]
     * (a Monday). Off days show the next training day's type, so training on an off day still matches.
     * Both phones work this out the same way from the same settings, so you stay in step by the calendar.
     */
    fun dayFor(split: SyncSplit, days: Set<DayOfWeek>, anchor: LocalDate, date: LocalDate): SyncedDay {
        val rotation = split.days
        if (days.isEmpty() || date.isBefore(anchor)) return SyncedDay(date, rotation.first(), date.dayOfWeek in days)
        val span = ChronoUnit.DAYS.between(anchor, date).toInt()
        val fullWeeks = span / 7
        var count = fullWeeks * days.size
        var d = anchor.plusWeeks(fullWeeks.toLong())
        while (d.isBefore(date)) { if (d.dayOfWeek in days) count++; d = d.plusDays(1) }
        return SyncedDay(date, rotation[count % rotation.size], date.dayOfWeek in days)
    }

    /** The next [n] shared training days from [from] (inclusive). */
    fun upcoming(split: SyncSplit, days: Set<DayOfWeek>, anchor: LocalDate, from: LocalDate, n: Int = 4): List<SyncedDay> {
        if (days.isEmpty()) return emptyList()
        val out = mutableListOf<SyncedDay>()
        var d = from
        while (out.size < n) {
            if (d.dayOfWeek in days) out += dayFor(split, days, anchor, d)
            d = d.plusDays(1)
        }
        return out
    }

    fun mondayOf(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value - 1).toLong())
}

/** One thing a person did in a live session (a set logged or undone, a rest started, finishing). */
data class LiveMark(
    val type: String, val userId: String, val name: String, val at: Long,
    val exercise: String? = null, val set: Int? = null, val weightKg: Double? = null, val reps: Int? = null, val seconds: Int? = null,
)

/** A set someone logged in a live session. */
data class LiveSetDone(val set: Int, val weightKg: Double, val reps: Int)

/** Someone's progress on one exercise. [planned] is the number of sets in the session plan, when known. */
data class LiveExercise(val name: String, val done: List<LiveSetDone>, val planned: Int?) {
    val complete: Boolean get() = planned != null && done.size >= planned
}

/** Where someone is in a live session: what they're on, whether they're resting, and everything done so far. */
data class LiveProgress(
    val userId: String,
    val name: String,
    /** The exercise they're on (last one they logged a set for, or the first in the plan). */
    val current: String?,
    /** Sets done on [current], and its planned total when known. */
    val currentDone: Int,
    val currentOf: Int?,
    val last: LiveSetDone?,
    /** Seconds of rest left; null when they aren't resting (a set logged after the rest ends it). */
    val restLeft: Int?,
    val finished: Boolean,
    /** Plan exercises first (in plan order), then any others they did. */
    val exercises: List<LiveExercise>,
) {
    val setsDone: Int get() = exercises.sumOf { it.done.size }
}

object LiveTracker {
    /** [plan] is the session plan (exercise → planned sets) in order. */
    fun progress(events: List<LiveMark>, userId: String, fallbackName: String, plan: List<Pair<String, Int>>, now: Long): LiveProgress {
        val theirs = events.filter { it.userId == userId }.sortedBy { it.at }
        val sets = linkedMapOf<String, MutableMap<Int, LiveSetDone>>()
        var current: String? = null
        var last: LiveSetDone? = null
        var restUntil: Long? = null
        var finished = false
        for (e in theirs) when (e.type) {
            "set" -> {
                val ex = e.exercise ?: continue
                val s = LiveSetDone(e.set ?: 0, e.weightKg ?: 0.0, e.reps ?: 0)
                sets.getOrPut(ex) { linkedMapOf() }[s.set] = s
                current = ex
                last = s
                restUntil = null              // logging a set ends any rest
            }
            "unset" -> {
                val ex = e.exercise ?: continue
                sets[ex]?.remove(e.set ?: 0)
                if (ex == current) last = sets[ex]?.values?.maxByOrNull { it.set }
            }
            "rest" -> restUntil = e.at + (e.seconds ?: 0) * 1000L
            "finish" -> { finished = true; restUntil = null }
        }
        val planned = plan.toMap()
        val names = plan.map { it.first } + sets.keys.filter { it !in planned }
        val exercises = names.map { n -> LiveExercise(n, sets[n]?.values?.sortedBy { it.set }.orEmpty(), planned[n]) }
        val cur = current ?: plan.firstOrNull()?.first
        val restLeft = restUntil?.let { ((it - now + 999) / 1000).toInt() }?.takeIf { it > 0 && !finished }
        return LiveProgress(
            userId = userId,
            name = theirs.lastOrNull { it.name.isNotBlank() }?.name ?: fallbackName,
            current = cur,
            currentDone = cur?.let { sets[it]?.size } ?: 0,
            currentOf = cur?.let { planned[it] },
            last = last,
            restLeft = restLeft,
            finished = finished,
            exercises = exercises,
        )
    }
}
