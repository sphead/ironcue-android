package com.repwise.app.engine

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** The heaviest weight on one lift per month: "your bar, then and now". */
object MonthlyBar {
    data class Month(val month: YearMonth, val kg: Double)

    /** The last [keep] months with this lift, oldest first. [sets]: when and how heavy. */
    fun of(sets: List<Pair<Long, Double>>, zone: ZoneId = ZoneId.systemDefault(), keep: Int = 3): List<Month> =
        sets.filter { it.second > 0 }.groupBy { YearMonth.from(Instant.ofEpochMilli(it.first).atZone(zone)) }
            .map { (m, l) -> Month(m, l.maxOf { it.second }) }.sortedBy { it.month }.takeLast(keep)

    /** How much heavier the newest month is than the oldest; null when it isn't, or with one month only. */
    fun gain(months: List<Month>): Double? = if (months.size < 2) null else (months.last().kg - months.first().kg).takeIf { it > 0.01 }
}
