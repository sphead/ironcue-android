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
        if (loggedReps <= 0) return roundDown(minOf(loggedKg, plannedKg) * (1 - MAX_DOWN), step) // not one rep: lighter than whatever was tried
        val capable = ProgressionEngine.e1rm(loggedKg, loggedReps, rir.coerceAtMost(5))
        var next = capable / (1.0 + (targetReps + targetRir) / 30.0)
        // "3+ left" on a find-your-weight set: it was clearly light, but we don't know how light. Go up 20%.
        if (finding && rir >= 3 && loggedReps >= targetReps) next = maxOf(next, plannedKg * 1.2)
        val up = if (finding) MAX_UP_FINDING else MAX_UP
        // Limits are from what you actually lifted, not from the coach's number: if you went heavier than
        // suggested, that's the weight you proved.
        next = next.coerceIn(loggedKg * (1 - MAX_DOWN), loggedKg * (1 + up))
        // You chose more than suggested and it went at least as planned: the next sets never drop below it.
        if (loggedKg > plannedKg && loggedReps >= targetReps && rir >= targetRir) next = maxOf(next, loggedKg)
        next = roundDown(next, step)
        // You chose your own weight (a full step from the coach's): the rest never goes back below what you used, whatever the reps were.
        // (A set with no reps at all still lowers, above.) Going up from what you lifted is still allowed.
        if (kotlin.math.abs(loggedKg - plannedKg) >= step - 1e-6 && next < loggedKg) next = roundDown(loggedKg, step)
        // The remaining sets are still at the coach's weight: change them only for at least one full step.
        if (kotlin.math.abs(next - plannedKg) < step - 1e-6) return null
        return next
    }

    enum class Why { LOWER, SAME_AS_YOURS, HIGHER, FOUND }

    /** What to tell you about the new weight, measured against what you just lifted. */
    fun why(nextKg: Double, loggedKg: Double, finding: Boolean): Why = when {
        finding -> Why.FOUND
        nextKg < loggedKg - 1e-6 -> Why.LOWER
        nextKg > loggedKg + 1e-6 -> Why.HIGHER
        else -> Why.SAME_AS_YOURS
    }

    private fun roundDown(kg: Double, step: Double): Double = (floor(kg / step + 1e-6) * step * 100).roundToLong() / 100.0
}
