package com.repwise.app.engine

import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern

/**
 * Spider (radar) charts: six muscle groups, each value 0..1. Same rules as iOS Radar.swift.
 * Used for muscle balance (this week against a target and last week), programs and exercises.
 */
object Radar {
    /** A radar only says something when the workout hit 3 or more of the 6 groups. */
    fun worthShowing(setsPerGroup: List<Int>): Boolean = setsPerGroup.count { it > 0 } >= 3

    val axes: List<MuscleGroup> = listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.LEGS, MuscleGroup.CORE)

    /** Hard sets a week per group that most people do well on, at 4 days a week. */
    private val baseTarget = mapOf(
        MuscleGroup.CHEST to 10, MuscleGroup.BACK to 12, MuscleGroup.SHOULDERS to 8,
        MuscleGroup.ARMS to 8, MuscleGroup.LEGS to 14, MuscleGroup.CORE to 6,
    )

    /** Target sets per group for [daysPerWeek] (fewer days → a bit fewer sets). */
    fun target(daysPerWeek: Int): Map<MuscleGroup, Int> {
        val f = (daysPerWeek.coerceIn(1, 7) / 4.0).coerceIn(0.5, 1.25)
        return baseTarget.mapValues { (_, v) -> kotlin.math.round(v * f).toInt().coerceAtLeast(2) }
    }

    /** Completed sets per group between [from] (inclusive) and [to] (exclusive). */
    fun counts(sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, from: Long, to: Long): Map<MuscleGroup, Int> {
        val out = axes.associateWith { 0 }.toMutableMap()
        for (s in sets) if (s.startedAt >= from && s.startedAt < to) {
            muscleOf[s.exerciseId]?.let { val g = MuscleGroup.of(it); out[g] = out.getValue(g) + 1 }
        }
        return out
    }

    /** Values on a shared scale: each axis against the largest of the series and targets on that axis, so all fit. */
    fun scaled(vararg series: Map<MuscleGroup, Int>): List<List<Float>> {
        val top = axes.associateWith { g -> series.maxOf { it[g] ?: 0 }.coerceAtLeast(1) }
        return series.map { s -> axes.map { g -> ((s[g] ?: 0).toFloat() / top.getValue(g)).coerceIn(0f, 1f) } }
    }

    /** Where a program puts its work (from its body map: 2 = main focus, 1 = also worked). */
    fun program(programId: String): List<Float> {
        val l = BodyMap.levels(programId)
        fun lv(vararg a: BodyArea) = a.maxOf { l[it] ?: 0 } / 2f
        return listOf(
            lv(BodyArea.CHEST), lv(BodyArea.BACK, BodyArea.UPPER_BACK), lv(BodyArea.SHOULDERS),
            lv(BodyArea.ARMS, BodyArea.ARMS_BACK), lv(BodyArea.LEGS, BodyArea.LEGS_BACK, BodyArea.GLUTES, BodyArea.CALVES), lv(BodyArea.CORE),
        ).map { it.coerceIn(0.08f, 1f) }
    }

    /** What one exercise works: its main muscle fully, helpers by movement. */
    fun exercise(muscle: Muscle, pattern: Pattern?): List<Float> {
        val v = axes.associateWith { 0.08f }.toMutableMap()
        fun add(g: MuscleGroup, x: Float) { v[g] = maxOf(v.getValue(g), x) }
        when (pattern) {
            Pattern.HORIZONTAL_PUSH -> { add(MuscleGroup.SHOULDERS, 0.5f); add(MuscleGroup.ARMS, 0.5f) }
            Pattern.VERTICAL_PUSH -> { add(MuscleGroup.ARMS, 0.5f); add(MuscleGroup.CHEST, 0.25f); add(MuscleGroup.CORE, 0.25f) }
            Pattern.FLY -> add(MuscleGroup.SHOULDERS, 0.3f)
            Pattern.HORIZONTAL_PULL, Pattern.VERTICAL_PULL -> { add(MuscleGroup.ARMS, 0.5f); add(MuscleGroup.SHOULDERS, 0.4f) }
            Pattern.SQUAT, Pattern.LUNGE -> add(MuscleGroup.CORE, 0.35f)
            Pattern.HINGE -> { add(MuscleGroup.BACK, 0.5f); add(MuscleGroup.CORE, 0.4f) }
            Pattern.REAR_DELT -> add(MuscleGroup.BACK, 0.5f)
            Pattern.SHRUG -> add(MuscleGroup.SHOULDERS, 0.4f)
            else -> {}
        }
        add(MuscleGroup.of(muscle), 1f)
        return axes.map { v.getValue(it) }
    }

    /** Start of this calendar week (Monday 00:00, local time). */
    fun mondayOf(now: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Long =
        java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            .atStartOfDay(zone).toInstant().toEpochMilli()

    /** One plain line comparing two weeks, for the Sunday recap. */
    fun compareLine(now: Map<MuscleGroup, Int>, before: Map<MuscleGroup, Int>): String {
        val up = axes.maxByOrNull { (now[it] ?: 0) - (before[it] ?: 0) }
        val diff = up?.let { (now[it] ?: 0) - (before[it] ?: 0) } ?: 0
        return if (up != null && diff > 0) tr("Most growth: {0}, {1} more sets than last week.", up.label, diff)
        else tr("Same shape as last week.")
    }
}
