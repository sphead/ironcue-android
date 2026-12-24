package com.repwise.app.engine

import com.repwise.app.model.Muscle
import java.time.ZoneId

/**
 * The iron pictures' rules, the same on iPhone (IronRules.swift): which piece a program makes, how far it is forged,
 * the plate a workout makes, one ring per week, what a weight compares to, and how far a goal has cracked.
 */
enum class IronPiece(val key: String) {
    KETTLEBELL("kb"), DUMBBELL("db"), PLATE("pl"), HANDLE("hd");

    companion object {
        /** Each program always makes the same piece. Without a program it's the kettlebell. */
        fun of(programId: String?): IronPiece = when (programId) {
            null, "upper_lower_12", "busy_week" -> KETTLEBELL
            "push_pull_legs", "dumbbells_only", "lean_strong" -> DUMBBELL
            "first_steps", "strength_foundations", "glute_focus" -> PLATE
            else -> entries[(programId.codePoints().toArray().fold(0L) { a, c -> (a * 31 + c) % 100_003 } % entries.size).toInt()]
        }
        /** Without a program, your goal picks it: the same piece the starting pages promised. */
        fun of(programId: String?, goal: com.repwise.app.model.Goal?): IronPiece = if (programId != null || goal == null) of(programId) else of(goal)
        fun of(goal: com.repwise.app.model.Goal): IronPiece = when (goal) {
            com.repwise.app.model.Goal.STRENGTH -> PLATE
            com.repwise.app.model.Goal.HYPERTROPHY -> DUMBBELL
            com.repwise.app.model.Goal.ENDURANCE -> KETTLEBELL
        }
        fun byKey(k: String?): IronPiece? = entries.firstOrNull { it.key == k }
    }
}

object Forge {
    const val STAGES = 12

    /** The turning pictures come in five half-made shapes: 0 is raw iron, then 2, 4, 6, 8, 10. */
    fun turning(stage: Int): Int = if (stage <= 0) 0 else minOf(10, (stage + 1) / 2 * 2)

    /** Which of the 13 pictures: 0 is raw iron, 12 is finished. It only looks finished when it is. */
    fun stage(part: Double): Int = when {
        !part.isFinite() || part <= 0 -> 0
        part >= 1 -> STAGES
        else -> (part * STAGES).toInt().coerceIn(1, STAGES - 1)
    }

    /** How far a program is. An open-ended one (or none) goes round every 12 weeks' worth of workouts. */
    fun part(completed: Int, daysPerWeek: Int, weeks: Int?): Double {
        val total = (maxOf(1, daysPerWeek) * maxOf(1, weeks ?: 12)).coerceAtLeast(1)
        val n = maxOf(0, completed)
        if (weeks != null) return minOf(1.0, n.toDouble() / total)
        return if (n > 0 && n % total == 0) 1.0 else (n % total).toDouble() / total
    }
}

/** A finished piece on the shelf. */
data class ShelfPiece(val program: String, val at: Long, val workouts: Int) { val piece: IronPiece get() = IronPiece.of(program) }

/** The plate a workout makes: eight parts, one per muscle area, with a groove for each set (at most six). */
object IronPlate {
    const val PARTS = 8
    const val MAX_GROOVES = 6

    fun part(m: Muscle): Int = when (m) {
        Muscle.CHEST -> 0
        Muscle.BACK -> 1
        Muscle.SHOULDERS -> 2
        Muscle.BICEPS -> 3
        Muscle.TRICEPS -> 4
        Muscle.CORE -> 5
        Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES -> 6
        Muscle.CALVES -> 7
    }

    fun grooves(sets: List<Pair<Muscle, Int>>): List<Int> {
        val out = IntArray(PARTS)
        for ((m, n) in sets) if (n > 0) out[part(m)] = minOf(MAX_GROOVES, out[part(m)] + minOf(n, MAX_GROOVES))
        return out.toList()
    }

    /** From a post: muscle keys as the server keeps them ("chest", "quads"). Unknown keys are left out. */
    fun groovesOfKeys(keys: List<Pair<String, Int>>): List<Int> =
        grooves(keys.mapNotNull { (k, n) -> Muscle.entries.firstOrNull { it.name == k.uppercase(java.util.Locale.ROOT) }?.let { it to n } })
}

/** Training rings: one per week (Monday to Sunday), oldest first, at most 52. A week off is a 0. */
object WeekRings {
    const val KEEP = 52
    private const val WEEK = 604_800_000L

    fun of(starts: List<Long>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
        val past = starts.filter { it in 1..now }
        val first = past.minOrNull() ?: return emptyList()
        val current = BodyMaps.weekStart(now, zone)
        // Half a week added, so a clock change can't move a week.
        fun back(t: Long) = ((current - BodyMaps.weekStart(t, zone) + WEEK / 2) / WEEK).toInt()
        val count = (back(first) + 1).coerceIn(1, KEEP)
        val out = IntArray(count)
        for (s in past) { val b = back(s); if (b in 0 until count) out[count - 1 - b] = minOf(7, out[count - 1 - b] + 1) }
        return out.toList()
    }
}

/** "About one elephant": a weight as something real. Rough averages, never exact. */
enum class RealThing(val kg: Double, val emoji: String) {
    DOG(32.0, "🐕"), PIANO(227.0, "🎹"), HORSE(454.0, "🐎"), CAR(1361.0, "🚗"), ELEPHANT(4536.0, "🐘"), BUS(11_793.0, "🚌");

    companion object {
        /** The biggest thing it reaches, and how many. Null for weights too small to compare. */
        fun of(kg: Double): Pair<RealThing, Int>? {
            if (!kg.isFinite() || kg < DOG.kg * 0.92 || kg >= 10_000_000) return null
            val t = entries.last { kg >= it.kg * 0.92 }
            return t to maxOf(1, Math.round(kg / t.kg).toInt())
        }

        fun text(kg: Double): String? {
            val (t, n) = of(kg) ?: return null
            return when (t) {
                DOG -> if (n == 1) tr("About one big dog") else tr("About {0} big dogs", n)
                PIANO -> if (n == 1) tr("About one piano") else tr("About {0} pianos", n)
                HORSE -> if (n == 1) tr("About one horse") else tr("About {0} horses", n)
                CAR -> if (n == 1) tr("About one small car") else tr("About {0} small cars", n)
                ELEPHANT -> if (n == 1) tr("About one elephant") else tr("About {0} elephants", n)
                BUS -> if (n == 1) tr("About one city bus") else tr("About {0} city buses", n)
            }
        }
    }
}

/** "Today you lift about 9,800 lb": every planned set with a weight, in kg. Null when the plan has no weights yet. */
object TodayLift {
    fun kg(plan: WorkoutPlan?): Double? {
        val v = plan?.items.orEmpty().filter { !it.exercise.timed }.sumOf { e -> e.sets.sumOf { s -> (s.weightKg ?: 0.0).takeIf { it.isFinite() && it > 0 && s.reps > 0 }?.times(s.reps) ?: 0.0 } }
        return v.takeIf { it >= 100 }
    }
    /** Rounded, because it's a guess: to 100 above a thousand, else to 10. */
    fun round(shown: Double): Long { val by = if (shown >= 1000) 100 else 10; return Math.round(shown / by) * by }
}

object GoalCracks {
    /** Cracks in the goal's number: none until you're at 60%, then more the closer you get. 100% breaks it. */
    fun count(current: Double, goal: Double): Int {
        if (!current.isFinite() || !goal.isFinite() || goal <= 0 || current <= 0) return 0
        val p = minOf(1.0, current / goal)
        return if (p < 0.6) 0 else maxOf(1, Math.round((p - 0.6) / 0.4 * 16).toInt())
    }
}

object LiftRace {
    /** Where a weight sits on the lane (0 to 1). The lane starts at 60% of the goal, or lower when the lift started lower. */
    fun at(kg: Double, from: Double, goal: Double): Double {
        val lo = minOf(goal * 0.6, from * 0.95); val span = goal - lo
        if (span <= 0 || !kg.isFinite()) return if (kg >= goal) 1.0 else 0.0
        return ((kg - lo) / span).coerceIn(0.0, 1.0)
    }

    /** The heaviest set before the last 30 days, and in them. `sets`: when (ms) and how heavy. */
    fun pair(sets: List<Pair<Long, Double>>, now: Long): Pair<Double, Double>? {
        val cut = now - 30 * 86_400_000L
        val old = sets.filter { it.first <= cut && it.second > 0 }.maxOfOrNull { it.second } ?: return null
        val new = sets.filter { it.first in (cut + 1)..now && it.second > 0 }.maxOfOrNull { it.second } ?: return null
        return old to new
    }
}
