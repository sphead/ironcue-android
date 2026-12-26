package com.repwise.app.engine

import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

enum class WinKind { WEEK, STRENGTH, BADGE }

/**
 * Something you just earned, told on one full screen (a slab of iron) with a picture to share.
 * [hiddenLines] and [hiddenSub] say the same without your weights. Same rules on iOS (Wins.swift).
 */
data class Win(
    val kind: WinKind, val lines: List<String>, val top: String, val sub: String,
    val hiddenLines: List<String> = lines, val hiddenSub: String = sub,
    val medal: String? = null, val tier: Int = 0,
)

/** One line on the "My records" slab: the weight, or how much stronger when weights are hidden. */
data class WinRecord(val name: String, val shown: String, val hidden: String)

object Wins {
    private const val WEEK_MS = 604_800_000L

    /** A long exercise name on two lines, split where the two halves are closest in length. */
    fun split(name: String): List<String> {
        val t = name.trim().uppercase(Locale(I18n.lang))
        if (t.length <= 14) return listOf(t)
        val at = t.indices.filter { t[it] == ' ' }.minByOrNull { maxOf(it, t.length - it - 1) } ?: return listOf(t)
        return listOf(t.substring(0, at), t.substring(at + 1))
    }

    /** The workout that completed your week: the one that brings the count to exactly your goal, so it shows once. */
    fun week(history: List<LoggedSet>, logged: List<LoggedSet>, daysPerWeek: Int, zone: ZoneId = ZoneId.systemDefault()): Win? {
        val done = logged.firstOrNull() ?: return null
        val target = daysPerWeek.coerceIn(1, 7)
        fun day(t: Long) = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
        fun monday(t: Long) = day(t).let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }
        val starts = (history.filter { it.workoutId != done.workoutId }.associate { it.workoutId to it.startedAt } + (done.workoutId to done.startedAt)).values
        val week = starts.filter { monday(it) == monday(done.startedAt) }
        if (week.size != target) return null
        val offset = { t: Long -> zone.rules.getOffset(Instant.ofEpochMilli(t)).totalSeconds * 1000L }
        val streak = Streaks.compute(starts.toList(), target, done.startedAt, offset).weeks
        val days = week.map { day(it) }.distinct().sorted().joinToString("  ") { d ->
            d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale(I18n.lang)).trimEnd('.').replaceFirstChar { c -> c.uppercase() }
        }
        return Win(WinKind.WEEK, listOf(if (streak > 1) tr("WEEK {0}", streak) else tr("WEEK"), tr("DONE")), days, tr("{0} of {1} workouts", week.size, target))
    }

    /** A strength goal this workout reached: it wasn't reached before, and it is now. */
    fun strength(goal: StrengthGoal, name: String, before: List<E1rmPoint>, today: E1rmPoint?, now: Long): Win? {
        if (today == null || today.value <= 0) return null
        if (Goals.status(goal, name, before, now).state == GoalState.ACHIEVED) return null
        val after = Goals.status(goal, name, before + today, now)
        val max = after.currentKg
        if (after.state != GoalState.ACHIEVED || max == null) return null
        val sorted = before.sortedBy { it.timestamp }
        val start = sorted.lastOrNull { it.timestamp <= goal.createdAt } ?: sorted.firstOrNull()
        val pct = start?.takeIf { it.value > 0 }?.let { ((max / it.value - 1) * 100).roundToInt() } ?: 0
        val weeks = maxOf(1, ((now - goal.createdAt).toDouble() / WEEK_MS).roundToInt())
        val lines = split(name)
        return Win(
            WinKind.STRENGTH, lines + Units.toDisplay(max).roundToInt().toString(), tr("Goal reached"), tr("{0} estimated max", Units.label),
            hiddenLines = lines + if (pct > 0) "+$pct%" else tr("REACHED"),
            hiddenSub = if (pct <= 0) tr("Goal reached") else if (weeks == 1) tr("Stronger in 1 week") else tr("Stronger in {0} weeks", weeks),
        )
    }

    fun badge(b: EarnedBadge) = Win(WinKind.BADGE, emptyList(), tr("New badge"), b.def.title(), medal = b.def.medal(), tier = b.def.tier)

    /** Your three strongest lifts. Hidden: how much your estimated max grew since your first workout with it. */
    fun records(sets: List<LoggedSet>, names: Map<Long, String>): List<WinRecord> = RecordsWall.top3(BestLifts.compute(sets, names)).map { b ->
        val mine = sets.filter { it.exerciseId == b.exerciseId && it.weightKg > 0 }
        val first = mine.minByOrNull { it.startedAt }?.workoutId
        val start = mine.filter { it.workoutId == first }.maxOfOrNull { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) } ?: 0.0
        val pct = if (start > 0) ((b.bestMaxKg / start - 1) * 100).roundToInt() else 0
        WinRecord(b.name, Units.w(b.weightKg), if (pct > 0) "+$pct%" else if (b.reps == 1) tr("1 rep") else tr("{0} reps", b.reps))
    }
}
