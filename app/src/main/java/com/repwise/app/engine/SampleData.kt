package com.repwise.app.engine

import kotlin.math.roundToLong

/**
 * "Add sample workouts" (test builds only): eight weeks of realistic past sessions so the charts, records,
 * forecasts and recaps can be tried without weeks of real logging. Same plan as iOS SampleData.swift.
 */
object SampleData {
    data class Lift(val name: String, val startKg: Double, val step: Double)

    /** Three rotating full-body sessions (English exercise names). */
    val sessions: List<List<Lift>> = listOf(
        listOf(Lift("Back Squat", 60.0, 2.5), Lift("Barbell Bench Press", 50.0, 2.5), Lift("Barbell Row", 45.0, 2.5), Lift("Dumbbell Curl", 10.0, 1.0)),
        listOf(Lift("Romanian Deadlift", 70.0, 2.5), Lift("Overhead Press", 32.5, 2.5), Lift("Lat Pulldown", 45.0, 2.5), Lift("Cable Pushdown", 20.0, 2.5)),
        listOf(Lift("Leg Press", 100.0, 5.0), Lift("Incline Dumbbell Press", 18.0, 1.0), Lift("Seated Cable Row", 45.0, 2.5), Lift("Dumbbell Lateral Raise", 7.0, 1.0)),
    )

    /** Weight for a lift in week w (0 = oldest): about +2.5% a week, a lighter week every 4th week. */
    fun weight(lift: Lift, week: Int): Double {
        val gain = 1 + 0.025 * week
        val deload = if ((week + 1) % 4 == 0) 0.9 else 1.0
        val raw = lift.startKg * gain * deload
        return (raw / lift.step).roundToLong() * lift.step
    }

    /** Day offsets inside a week for 2–5 sessions. */
    fun dayOffsets(perWeek: Int): List<Int> = listOf(0, 2, 4, 1, 3).take(perWeek.coerceIn(2, 5)).sorted()

    val reps = listOf(8, 8, 7)
}
