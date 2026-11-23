package com.repwise.app.engine

/**
 * "Your own programs" (free): routines you build from any exercises, with your own sets and reps.
 * Starting one creates a normal workout; the coach fills in the weights from your history and
 * re-fits them to the reps you chose, so they keep moving as you get stronger.
 * Same rules as iOS Routines.swift.
 */
data class RoutineItem(val exerciseId: Long, val sets: Int = 3, val reps: Int = 10)

data class Routine(val id: Long = 0, val name: String = "", val items: List<RoutineItem> = emptyList())

object Routines {
    const val MAX_ITEMS = 12
    /** Free users can keep this many programs; Pro is unlimited. */
    const val FREE_LIMIT = 3

    /** Whether a new program can be created. Existing ones always stay usable. */
    fun canCreate(count: Int, pro: Boolean): Boolean = pro || count < FREE_LIMIT
    val SET_RANGE = 1..10
    val REP_RANGE = 1..50

    /** Cleans a routine for saving. Returns (routine, null) or (null, message for the user). */
    fun validate(r: Routine, knownIds: Set<Long>): Pair<Routine?, String?> {
        val name = r.name.trim()
        if (name.isEmpty()) return null to tr("Give your program a name.")
        val items = r.items.filter { it.exerciseId in knownIds }.take(MAX_ITEMS).map {
            it.copy(sets = it.sets.coerceIn(SET_RANGE), reps = it.reps.coerceIn(REP_RANGE))
        }
        if (items.isEmpty()) return null to tr("Add at least one exercise.")
        return r.copy(name = name.take(40), items = items) to null
    }

    /**
     * The coach's weight is for its own rep target; re-fit it to the reps in the program using the
     * same estimated-max rule as the rest of the app (heavier for fewer reps, lighter for more).
     */
    fun weightForReps(weightKg: Double?, coachReps: Int?, programReps: Int, stepKg: Double): Double? {
        if (weightKg == null || weightKg <= 0 || coachReps == null || coachReps <= 0 || coachReps == programReps) return weightKg
        val max = weightKg * (1 + coachReps / 30.0)
        return ProgressionEngine.roundTo(max / (1 + programReps / 30.0), stepKg)
    }
}
