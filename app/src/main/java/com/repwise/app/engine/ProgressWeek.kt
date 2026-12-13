package com.repwise.app.engine

import com.repwise.app.model.Muscle
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/** Progress → This week: the two numbers and the "Muscles this week" card. Same rules as iOS ProgressWeek.swift. */
data class ProgressWeek(val workouts: Int, val liftedKg: Double, val changePct: Int?) {
    companion object {
        private const val WEEK = 7 * 86_400_000L

        /**
         * [items]: (started at ms, volume kg) per finished workout. Last week is compared up to the same moment,
         * so a Tuesday isn't measured against a whole week.
         */
        fun compute(items: List<Pair<Long, Double>>, now: Long, zone: ZoneId = ZoneId.systemDefault()): ProgressWeek {
            val monday = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone).toInstant().toEpochMilli()
            val thisWeek = items.filter { it.first in monday..now }
            val last = items.filter { it.first >= monday - WEEK && it.first <= now - WEEK }
            val lifted = thisWeek.sumOf { it.second }
            val before = last.sumOf { it.second }
            val pct = if (before > 0 && lifted > 0) ((lifted - before) / before * 100).roundToInt() else null
            return ProgressWeek(thisWeek.size, lifted, pct)
        }
    }
}

/** How much each body area got this week, for the coloured body picture. */
object MuscleWeek {
    enum class Level { NONE, SOME, DONE }

    /** Areas of the body pictures (front and back) each muscle colours in; drawables are mw_<area>. */
    fun areas(m: Muscle): List<String> = when (m) {
        Muscle.CHEST -> listOf("front_chest")
        Muscle.SHOULDERS -> listOf("front_shoulders", "back_shoulders")
        Muscle.BICEPS -> listOf("front_arms")
        Muscle.TRICEPS -> listOf("back_armsback")
        Muscle.CORE -> listOf("front_core")
        Muscle.QUADS -> listOf("front_legs")
        Muscle.HAMSTRINGS -> listOf("back_legsback")
        Muscle.GLUTES -> listOf("back_glutes")
        Muscle.CALVES -> listOf("front_calves", "back_calves")
        Muscle.BACK -> listOf("back_back", "back_upperback", "front_upperback")
    }

    /** Per muscle: done at half the weekly target or more, some when it got at least one set. */
    fun levels(weeklySets: List<Pair<Muscle, Int>>, target: Int): Map<Muscle, Level> {
        val half = maxOf(1, (maxOf(1, target) + 1) / 2)
        return weeklySets.associate { (m, n) -> m to if (n >= half) Level.DONE else if (n > 0) Level.SOME else Level.NONE }
    }

    /** Muscle groups of the 3D bodies each muscle colours in (the texture's region names). Same as iOS. */
    fun bodyGroups(m: Muscle): List<String> = when (m) {
        Muscle.CHEST -> listOf("chest")
        Muscle.SHOULDERS -> listOf("shoulders")
        Muscle.BICEPS -> listOf("arms")
        Muscle.TRICEPS -> listOf("armsback")
        Muscle.CORE -> listOf("core")
        Muscle.QUADS -> listOf("legs")
        Muscle.HAMSTRINGS -> listOf("legsback")
        Muscle.GLUTES -> listOf("glutes")
        Muscle.CALVES -> listOf("calves")
        Muscle.BACK -> listOf("back", "upperback")
    }

    /** How deep each 3D group's colour is: sets against the weekly target (0..1), strongest muscle per group. Same as iOS. */
    fun bodyHeat(weeklySets: List<Pair<Muscle, Int>>, target: Int): Map<String, Double> {
        val out = HashMap<String, Double>()
        for ((m, n) in weeklySets) if (n > 0) {
            val h = minOf(1.0, n.toDouble() / maxOf(1, target))
            for (g in bodyGroups(m)) if ((out[g] ?: 0.0) < h) out[g] = h
        }
        return out
    }

    /** Big groups (chest, back, legs) with nothing yet this week: they pulse gently as a nudge. */
    fun behind(heat: Map<String, Double>, workoutsThisWeek: Int): Set<String> =
        if (workoutsThisWeek <= 0) emptySet() else listOf("chest", "back", "legs").filter { (heat[it] ?: 0.0) == 0.0 }.toSet()

    /** Strongest level per 3D muscle group. */
    fun bodyLevels(levels: Map<Muscle, Level>): Map<String, Level> {
        val out = HashMap<String, Level>()
        for ((m, l) in levels) if (l != Level.NONE) for (g in bodyGroups(m)) if ((out[g]?.ordinal ?: 0) < l.ordinal) out[g] = l
        return out
    }

    /** Strongest level per picture area. */
    fun areaLevels(levels: Map<Muscle, Level>): Map<String, Level> {
        val out = HashMap<String, Level>()
        for ((m, l) in levels) if (l != Level.NONE) for (a in areas(m)) if ((out[a]?.ordinal ?: 0) < l.ordinal) out[a] = l
        return out
    }

    /** "Chest, shoulders and legs done." plus the big group (chest, back, legs) with nothing yet. */
    fun line(levels: Map<Muscle, Level>): String? {
        val groups = HashMap<MuscleGroup, Level>()
        for ((m, l) in levels) { val g = MuscleGroup.of(m); if ((groups[g]?.ordinal ?: 0) < l.ordinal) groups[g] = l }
        if (groups.values.all { it == Level.NONE }) return null
        val done = MuscleGroup.entries.filter { groups[it] == Level.DONE }.map { it.label.lowercase() }
        val behind = listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.LEGS).firstOrNull { (groups[it] ?: Level.NONE) == Level.NONE }
        val parts = ArrayList<String>()
        if (done.isNotEmpty()) {
            val list = if (done.size == 1) done[0] else done.dropLast(1).joinToString(", ") + " " + tr("and") + " " + done.last()
            parts.add(tr("{0} done.", list.replaceFirstChar { it.uppercase() }))
        } else parts.add(tr("A start on a few muscles."))
        if (behind != null) parts.add(tr("{0} hasn't had any sets yet.", behind.label))
        return parts.joinToString(" ")
    }
}

