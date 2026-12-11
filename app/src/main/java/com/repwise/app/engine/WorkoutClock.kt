package com.repwise.app.engine

/**
 * The workout clock: building a workout is planning, not training. The clock starts at the first logged set
 * (counting back about a minute for that set) or when you tap Start. Same rules as iOS WorkoutClock.swift.
 */
object WorkoutClock {
    const val FIRST_SET_MS = 60_000L

    /** Started = a set is logged, or Start was tapped. Until then nothing goes live (friends, lock screen). */
    fun started(anyLogged: Boolean, startTapped: Boolean): Boolean = anyLogged || startTapped

    /** When the clock should say it started, at the moment the first set is logged. Never later than the workout was created. */
    fun startFor(firstSetAt: Long, createdAt: Long): Long = maxOf(createdAt, firstSetAt - FIRST_SET_MS)
}
