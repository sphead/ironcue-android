package com.repwise.app.engine

import com.repwise.app.model.Pattern

/**
 * How long to rest after a set, and when not to rest at all (supersets, drop sets). Same rules as iOS RestRules.swift.
 *
 *  - Heavy barbell lifts 3 min, other compound lifts 2 min, isolation 75 s, core and unloaded bodyweight 50 s.
 *  - Low-rep sets (5 or fewer) get 30 s more, high-rep sets (15 or more) 15 s less.
 *  - Your own rest time for an exercise always wins.
 *  - Superset: no rest until every exercise in the pair (or circuit) has done this round.
 *  - Drop set: no rest between drops, only after the last one.
 */
object RestRules {
    const val HEAVY = 180
    const val COMPOUND = 120
    const val ISOLATION = 75
    const val CORE = 50
    const val MIN = 15
    const val MAX = 600

    /** The big barbell lifts (English names). */
    val heavyLifts: Set<String> = setOf(
        "Back Squat", "Front Squat", "Pause Squat", "Barbell Box Squat", "Barbell Deadlift", "Sumo Deadlift", "Hex Bar Deadlift",
        "Rack Pull", "Barbell Bench Press", "Paused Bench Press", "Incline Barbell Bench Press", "Overhead Press", "Push Press",
        "Romanian Deadlift", "Barbell Row", "Pendlay Row", "Barbell Hip Thrust", "Weighted Pull-Up", "Weighted Dips",
    )

    private val corePatterns = setOf(Pattern.CORE_FLEXION, Pattern.CORE_STABILITY)

    /**
     * Rest for one exercise. [override] = your own time for it (seconds), [targetReps] = the set's reps,
     * [repsOnly] = an unloaded bodyweight move (Dead Bug, Bird-Dog).
     */
    fun seconds(name: String, compound: Boolean, pattern: Pattern?, repsOnly: Boolean, targetReps: Int?, override: Int? = null): Int {
        override?.let { return it.coerceIn(MIN, MAX) }
        var s = when {
            name in heavyLifts -> HEAVY
            pattern in corePatterns || repsOnly -> CORE
            compound -> COMPOUND
            else -> ISOLATION
        }
        val r = targetReps ?: 0
        if (r in 1..5) s += 30
        if (r >= 15) s -= 15
        return s.coerceIn(45, 240)
    }

    /** What the rules need to know about a set. */
    data class Slot(val order: Int, val index: Int, val group: Int?, val drop: Boolean, val completed: Boolean)

    /**
     * Rest after logging [done] (already marked complete in [sets]): 0 = go straight on, else [base] seconds.
     */
    fun restAfter(done: Slot, sets: List<Slot>, base: Int): Int {
        val block = sets.filter { it.order == done.order }.sortedBy { it.index }
        // A drop comes right after: no rest.
        val next = block.firstOrNull { it.index > done.index }
        if (next != null && next.drop && !next.completed) return 0
        val g = done.group ?: return base
        // Superset round = how many normal sets came before in this exercise.
        val round = block.count { !it.drop && it.index < done.index } - (if (done.drop) 1 else 0)
        val partners = sets.filter { it.group == g && it.order != done.order }.map { it.order }.distinct()
        if (partners.isEmpty()) return base
        val waiting = partners.any { o ->
            val normal = sets.filter { it.order == o && !it.drop }.sortedBy { it.index }
            o > done.order && normal.getOrNull(round)?.completed == false
        }
        return if (waiting) 0 else base
    }

    /** Drop sets go on isolation, cable and machine moves, never on the heavy barbell lifts. */
    fun dropAllowed(name: String, compound: Boolean, machineOrCable: Boolean): Boolean =
        name !in heavyLifts && (!compound || machineOrCable)

    /** About 20 % lighter, rounded down to [increment] (never below one increment). */
    fun dropWeight(weightKg: Double, increment: Double = 2.5): Double {
        if (weightKg <= 0) return 0.0
        val inc = if (increment > 0) increment else 2.5
        val w = kotlin.math.floor(weightKg * 0.8 / inc) * inc
        return w.coerceAtLeast(inc).let { if (it >= weightKg) (weightKg - inc).coerceAtLeast(0.0) else it }
    }

    /** "A1", "A2", "B1"… for supersets; null for a normal exercise. Groups are lettered in workout order. */
    fun labels(blocks: List<Pair<Int, Int?>>): Map<Int, String> {
        val letters = blocks.sortedBy { it.first }.mapNotNull { it.second }.distinct().filter { g -> blocks.count { it.second == g } >= 2 }
        val out = mutableMapOf<Int, String>()
        val seen = mutableMapOf<Int, Int>()
        for ((order, g) in blocks.sortedBy { it.first }) {
            if (g == null || blocks.count { it.second == g } < 2) continue
            val n = (seen[g] ?: 0) + 1; seen[g] = n
            out[order] = "${'A' + letters.indexOf(g)}$n"
        }
        return out
    }
}
