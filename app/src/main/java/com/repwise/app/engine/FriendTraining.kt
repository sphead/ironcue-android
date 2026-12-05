package com.repwise.app.engine

import com.repwise.app.model.Muscle

/**
 * Training live with a friend: where they are in their workout, joining halfway, prompts when they move on,
 * and the checks before you join (recovery, counting it as a program day).
 */
object FriendTraining {
    /** A live event, reduced to what matters here. */
    data class Mark(val type: String, val userId: String, val exercise: String?, val index: Int? = null)

    /** Index in the host's plan of the exercise they're on now (0 when unknown). */
    fun hostIndex(plan: List<String>, marks: List<Mark>, hostId: String): Int {
        for (m in marks.asReversed()) {
            if (m.userId != hostId || m.exercise == null) continue
            val byName = plan.indexOfFirst { it.equals(m.exercise, ignoreCase = true) }
            when (m.type) {
                "exercise" -> {
                    if (byName >= 0) return byName
                    if (m.index != null && m.index in plan.indices) return m.index
                }
                "set" -> if (byName >= 0) return byName
            }
        }
        return 0
    }

    /**
     * The order you do their workout in. Jumping in halfway starts where they are and offers the exercises you missed
     * at the end; [fromStart] keeps their order. Returns the order and how many missed exercises were moved to the end.
     */
    fun <T> joinOrder(plan: List<T>, hostIndex: Int, fromStart: Boolean): Pair<List<T>, Int> =
        if (fromStart || hostIndex <= 0 || hostIndex >= plan.size) plan to 0
        else (plan.drop(hostIndex) + plan.take(hostIndex)) to hostIndex

    /** Muscles worked in the last day that their workout trains again (core and calves recover fast, so they're left out). */
    fun recoveryOverlap(today: Set<Muscle>, recent: Set<Muscle>): List<Muscle> =
        today.intersect(recent).filter { it != Muscle.CORE && it != Muscle.CALVES }.sortedBy { it.ordinal }

    /** How long ago counts as "yesterday" for the recovery check. */
    const val RECENT_MS = 30L * 3_600_000

    /**
     * Something to tell you when the friend whose workout you're doing moves on or skips (null = nothing to say).
     * [mine] = the exercise you're on now.
     */
    fun prompt(m: Mark, hostId: String, hostName: String, mine: String?): String? {
        if (m.userId != hostId || m.exercise == null) return null
        return when (m.type) {
            "exercise" -> if (mine != null && mine.equals(m.exercise, ignoreCase = true)) null
            else tr("{0} moved on to {1}.", hostName, tr(m.exercise))
            "skip" -> tr("{0} skipped {1}. Skip it too, or keep going.", hostName, tr(m.exercise))
            else -> null
        }
    }
}
