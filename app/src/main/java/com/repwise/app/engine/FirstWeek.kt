package com.repwise.app.engine

/**
 * "First week: 3 workouts": a personal goal for new people, counted on the phone from their own workouts. No prize
 * and nothing shared, just a clear first goal. It starts on the day of the first workout (or setup) and lasts 7 days.
 */
object FirstWeek {
    const val TARGET = 3
    const val DAY_MS = 86_400_000L
    const val LENGTH_MS = 7 * DAY_MS
    /** How long the "done" card stays after finishing. */
    const val SHOW_DONE_MS = 3 * DAY_MS

    enum class Phase { ACTIVE, DONE }

    data class State(val start: Long, val done: Int, val target: Int, val daysLeft: Int, val phase: Phase, val finishedAt: Long?)

    /**
     * When the challenge starts for someone, or null when they aren't new: anyone with a workout more than 7 days
     * before [now] (like an update from an older version) never gets it.
     */
    fun startFor(workoutStarts: List<Long>, now: Long, setupAt: Long?): Long? {
        val first = workoutStarts.minOrNull()
        if (first != null && first < now - LENGTH_MS) return null
        return listOfNotNull(first, setupAt).minOrNull() ?: now
    }

    /**
     * Where it stands: workouts started inside the 7 days count (one per workout). Null once it's no longer worth
     * showing: a few days after finishing, or when the week ended without 3 (no shame, it just goes away).
     */
    fun state(start: Long, workoutStarts: List<Long>, now: Long): State? {
        val end = start + LENGTH_MS
        val inside = workoutStarts.filter { it in start until end }.sorted()
        val finishedAt = inside.getOrNull(TARGET - 1)
        val done = inside.size.coerceAtMost(TARGET)
        return when {
            finishedAt != null -> if (now - finishedAt <= SHOW_DONE_MS) State(start, done, TARGET, 0, Phase.DONE, finishedAt) else null
            now >= end -> null
            else -> State(start, done, TARGET, (((end - now) + DAY_MS - 1) / DAY_MS).toInt().coerceIn(1, 7), Phase.ACTIVE, null)
        }
    }
}
