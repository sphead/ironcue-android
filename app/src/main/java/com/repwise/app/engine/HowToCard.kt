package com.repwise.app.engine

import com.repwise.app.model.Experience

/**
 * When the workout screen shows an exercise's how-to pictures on the card itself (start and end position, the key
 * tip): beginners until they've done the exercise 3 times, everyone else only the first time ever.
 * After that the small picture next to the name is enough (tap it for the full how-to). Same rule as iOS.
 */
object HowToCard {
    const val BEGINNER_TIMES = 3

    /**
     * For each exercise, in how many earlier workouts it was logged. [logged] is (exerciseId, workoutId) per completed
     * set. The workout in progress doesn't count, so the pictures don't vanish halfway through the first time.
     */
    fun counts(logged: List<Pair<Long, Long>>, excludingWorkout: Long?): Map<Long, Int> {
        val seen = HashMap<Long, MutableSet<Long>>()
        for ((ex, w) in logged) if (w != excludingWorkout) seen.getOrPut(ex) { HashSet() }.add(w)
        return seen.mapValues { it.value.size }
    }

    fun show(experience: Experience?, timesDone: Int): Boolean =
        if (experience == Experience.BEGINNER) timesDone < BEGINNER_TIMES else timesDone == 0
}
