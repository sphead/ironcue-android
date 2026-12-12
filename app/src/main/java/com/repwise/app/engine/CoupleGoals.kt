package com.repwise.app.engine

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** A finished workout by one of the two partners (from the shared feed). */
data class PairSession(val userId: String, val startedAt: Long)

data class CoupleProgress(
    val weeklyGoal: Int,
    /** Sessions this week (Monday to Sunday). */
    val mine: Int,
    val theirs: Int,
    /** Weeks in a row you reached the goal together (this week counts once it's reached). */
    val streakWeeks: Int,
    /** Monthly challenge: sessions together this calendar month, out of [monthTarget]. */
    val monthTogether: Int,
    val monthTarget: Int,
    /** Days you both trained this week. */
    val sameDays: Int,
) {
    val together: Int get() = mine + theirs
    val weekDone: Boolean get() = together >= weeklyGoal
}

object CoupleGoals {
    fun compute(
        sessions: List<PairSession>, me: String, partner: String, weeklyGoal: Int, now: Long, zone: ZoneId = ZoneId.systemDefault(),
        linkedAt: Long = 0,
    ): CoupleProgress {
        val goal = weeklyGoal.coerceIn(1, 28)
        val ours = sessions.filter { (it.userId == me || it.userId == partner) && it.startedAt <= now }.distinct()
        fun day(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()
        fun weekOf(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val today = day(now)
        val thisWeek = weekOf(today)
        val byWeek = ours.groupBy { weekOf(day(it.startedAt)) }
        val week = byWeek[thisWeek].orEmpty()

        // Streak: full weeks before this one that met the goal, back to the first miss (or the link date).
        val firstWeek = weekOf(day(maxOf(linkedAt, ours.minOfOrNull { it.startedAt } ?: now)))
        var streak = 0
        var w = thisWeek.minusWeeks(1)
        while (!w.isBefore(firstWeek) && (byWeek[w]?.size ?: 0) >= goal) { streak++; w = w.minusWeeks(1) }
        if (week.size >= goal) streak++

        val monthStart = today.withDayOfMonth(1)
        val month = ours.count { !day(it.startedAt).isBefore(monthStart) }
        val weeksInMonth = today.lengthOfMonth() / 7.0
        val sameDays = week.groupBy { day(it.startedAt) }.count { (_, s) -> s.any { it.userId == me } && s.any { it.userId == partner } }
        return CoupleProgress(
            weeklyGoal = goal,
            mine = week.count { it.userId == me },
            theirs = week.count { it.userId == partner },
            streakWeeks = streak,
            monthTogether = month,
            monthTarget = kotlin.math.ceil(goal * weeksInMonth).toInt(),
            sameDays = sameDays,
        )
    }
}

/** The crew's week: everyone's sessions count towards one shared goal. */
data class CrewProgress(
    val weeklyGoal: Int,
    /** Sessions this week (Monday to Sunday) per member id. */
    val perMember: Map<String, Int>,
    /** Weeks in a row the crew reached the goal (this week counts once it's reached). */
    val streakWeeks: Int,
    val monthTotal: Int,
    val monthTarget: Int,
    /** Days this week when at least two members trained. */
    val sharedDays: Int,
    /** Monday to Sunday this week: who trained each day (member ids, in member order). */
    val days: List<List<String>> = emptyList(),
    /** 0 = Monday … 6 = Sunday. */
    val todayIndex: Int = 0,
) {
    val total: Int get() = perMember.values.sum()
    val weekDone: Boolean get() = total >= weeklyGoal
}

object CrewGoals {
    fun compute(
        sessions: List<PairSession>, members: List<String>, weeklyGoal: Int, now: Long, zone: ZoneId = ZoneId.systemDefault(),
        since: Long = 0,
    ): CrewProgress {
        val goal = weeklyGoal.coerceIn(1, 42)
        val ids = members.toSet()
        val ours = sessions.filter { it.userId in ids && it.startedAt <= now }.distinct()
        fun day(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()
        fun weekOf(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val today = day(now)
        val thisWeek = weekOf(today)
        val byWeek = ours.groupBy { weekOf(day(it.startedAt)) }
        val week = byWeek[thisWeek].orEmpty()

        val firstWeek = weekOf(day(maxOf(since, ours.minOfOrNull { it.startedAt } ?: now)))
        var streak = 0
        var w = thisWeek.minusWeeks(1)
        while (!w.isBefore(firstWeek) && (byWeek[w]?.size ?: 0) >= goal) { streak++; w = w.minusWeeks(1) }
        if (week.size >= goal) streak++

        val monthStart = today.withDayOfMonth(1)
        return CrewProgress(
            weeklyGoal = goal,
            perMember = members.associateWith { id -> week.count { it.userId == id } },
            streakWeeks = streak,
            monthTotal = ours.count { !day(it.startedAt).isBefore(monthStart) },
            monthTarget = kotlin.math.ceil(goal * today.lengthOfMonth() / 7.0).toInt(),
            sharedDays = week.groupBy { day(it.startedAt) }.count { (_, s) -> s.map { it.userId }.toSet().size >= 2 },
            days = (0L until 7L).map { i ->
                val d = thisWeek.plusDays(i)
                val who = week.filter { day(it.startedAt) == d }.map { it.userId }.toSet()
                members.filter { it in who }
            },
            todayIndex = (today.dayOfWeek.value - 1).coerceIn(0, 6),
        )
    }
}
