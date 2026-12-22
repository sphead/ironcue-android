package com.repwise.app.engine

/** How many of the barbell's four plates are on for this week's workouts. The fourth goes on only when the goal is met. */
object PlateCount {
    fun on(done: Int, target: Int): Int = when {
        done <= 0 -> 0
        done >= target -> 4
        else -> ((done * 4 + target - 1) / target).coerceIn(1, 3)
    }
}
