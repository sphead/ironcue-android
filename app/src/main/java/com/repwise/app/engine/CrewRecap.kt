package com.repwise.app.engine

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** One member's week. [hit]: they reached their own goal (or their share of the crew's, when they don't show theirs). */
data class RecapRow(val id: String, val done: Int, val hit: Boolean, val record: String?)

/** The crew's finished week. */
data class CrewWeekRecap(val monday: LocalDate, val total: Int, val goal: Int, val streakWeeks: Int, val rows: List<RecapRow>) {
    /** Everyone's plate is on the bar. */
    val full: Boolean get() = rows.isNotEmpty() && rows.all { it.hit }
    val reached: Boolean get() = total >= goal
}

/** The crew's recap: from Sunday 18:00 for the week that's ending, until Tuesday night. Same as iOS CrewRecap. */
object CrewRecap {
    data class Session(val userId: String, val startedAt: Long, val record: String? = null)
    data class Member(val id: String, val target: Int?)

    /** The Monday of the week to look back on, or null when it isn't time. */
    fun week(now: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
        val t = Instant.ofEpochMilli(now).atZone(zone)
        val monday = t.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return when (t.dayOfWeek) {
            DayOfWeek.SUNDAY -> if (t.hour >= 18) monday else null
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY -> monday.minusWeeks(1)
            else -> null
        }
    }

    /** Null when nobody trained, for a crew of one, or for a crew made after that week. */
    fun make(sessions: List<Session>, members: List<Member>, weeklyGoal: Int, monday: LocalDate, since: Long, zone: ZoneId = ZoneId.systemDefault()): CrewWeekRecap? {
        if (members.size < 2) return null
        val from = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = monday.plusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        if (since > end) return null
        val goal = weeklyGoal.coerceIn(1, 42)
        val share = (goal + members.size - 1) / members.size
        val week = sessions.filter { it.startedAt in from..end }.distinctBy { it.userId to it.startedAt }
        val rows = members.map { m ->
            val mine = week.filter { it.userId == m.id }
            RecapRow(m.id, mine.size, mine.size >= (m.target ?: share).coerceAtLeast(1), mine.sortedByDescending { it.startedAt }.firstNotNullOfOrNull { it.record })
        }
        val total = rows.sumOf { it.done }
        if (total == 0) return null
        val streak = CrewGoals.compute(sessions.map { PairSession(it.userId, it.startedAt) }, members.map { it.id }, goal, end, zone, since).streakWeeks
        return CrewWeekRecap(monday, total, goal, streak, rows)
    }
}
