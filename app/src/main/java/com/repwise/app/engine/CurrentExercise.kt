package com.repwise.app.engine

/** Which exercise you're on: your own choice while it has sets left, then the next one after it, then the first one left. */
object CurrentExercise {
    /** [open]: the order numbers of exercises that still have sets to do. [on]: the one you chose or logged last. */
    fun pick(open: List<Int>, on: Int?): Int? {
        val o = open.distinct().sorted()
        if (on == null) return o.firstOrNull()
        return o.firstOrNull { it >= on } ?: o.firstOrNull()
    }
}
