package com.repwise.app.engine

/** The last seven days of Activity in one line: cheers, comments and new followers. */
object ActivitySummary {
    data class Item(val kind: String, val at: Long, val count: Int)
    data class Week(val cheers: Int, val comments: Int, val followers: Int) { val any get() = cheers + comments + followers > 0 }

    fun of(items: List<Item>, now: Long): Week {
        val week = items.filter { it.at > now - 7 * 86_400_000L && it.at <= now }
        return Week(week.filter { it.kind == "likes" }.sumOf { it.count.coerceAtLeast(1) }, week.count { it.kind == "comment" }, week.count { it.kind == "follow" })
    }
}
