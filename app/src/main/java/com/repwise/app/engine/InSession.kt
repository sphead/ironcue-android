package com.repwise.app.engine

import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Adjusting the rest of an exercise during the workout, from the set just logged.
 * The first set of a new exercise is a "find your weight" set: the coach starts light on purpose and
 * sets the remaining sets from how that set went.
 */
object InSession {
    /** Biggest jump up after one set (normal / finding your weight). Going down is allowed further: safety first. */
    const val MAX_UP = 0.10
    const val MAX_UP_FINDING = 0.30
    const val MAX_DOWN = 0.25

    /**
     * New weight for the remaining sets, or null to keep them.
     * [loggedRir] is "how many more reps could you have done" (null = not answered).
     */
    fun nextWeight(
        loggedKg: Double,
        loggedReps: Int,
        loggedRir: Int?,
        targetReps: Int,
        targetRir: Int,
        plannedKg: Double,
        step: Double,
        finding: Boolean,
    ): Double? {
        if (loggedKg <= 0 || plannedKg <= 0 || targetReps <= 0 || step <= 0) return null
        // Not answered: hitting the target counts as "as planned", missing reps as nothing left.
        val rir = loggedRir ?: if (loggedReps >= targetReps) targetRir else 0
        if (loggedReps <= 0) return roundDown(plannedKg * (1 - MAX_DOWN), step)
        val capable = ProgressionEngine.e1rm(loggedKg, loggedReps, rir.coerceAtMost(5))
        var next = capable / (1.0 + (targetReps + targetRir) / 30.0)
        // "3+ left" on a find-your-weight set: it was clearly light, but we don't know how light. Go up 20%.
        if (finding && rir >= 3 && loggedReps >= targetReps) next = maxOf(next, plannedKg * 1.2)
        val up = if (finding) MAX_UP_FINDING else MAX_UP
        next = next.coerceIn(plannedKg * (1 - MAX_DOWN), plannedKg * (1 + up))
        next = roundDown(next, step)
        // Only change for at least one full step (no fiddly 1 kg changes), and never above what was just lifted
        // by more than the allowed jump.
        if (kotlin.math.abs(next - plannedKg) < step - 1e-6) return null
        return next
    }

    private fun roundDown(kg: Double, step: Double): Double = (floor(kg / step + 1e-6) * step * 100).roundToLong() / 100.0
}
