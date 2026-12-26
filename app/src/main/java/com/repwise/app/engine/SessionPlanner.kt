package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Joint
import com.repwise.app.model.allows
import com.repwise.app.model.allowsGear
import kotlin.math.max
import kotlin.math.roundToInt

/** Time budgeting (time-boxed sessions) and exercise swaps (gym-crowd swaps, areas to avoid). */
object SessionPlanner {

    private const val WORK_SEC = 40.0
    private const val WARMUP_MIN = 5.0
    private const val SUPERSET_REST_SEC = 75.0

    fun restSeconds(ex: ExerciseInfo): Double = if (ex.isCompound) 150.0 else 90.0

    fun estimateMinutes(items: List<PlannedExercise>): Double {
        var sec = 0.0
        // Standalone exercises get a unique negative key so they're never grouped together.
        items.withIndex()
            .groupBy({ (i, p) -> p.supersetGroup ?: -(i + 1) }, { it.value })
            .values
            .forEach { group ->
                sec += if (group.size == 1) {
                    val p = group.first()
                    p.sets.size * (WORK_SEC + restSeconds(p.exercise))
                } else {
                    group.maxOf { it.sets.size } * (group.size * WORK_SEC + SUPERSET_REST_SEC)
                }
            }
        return WARMUP_MIN + sec / 60.0
    }

    /** Minutes for each exercise, in order, without the warm-up: together with one warm-up they make [estimateMinutes]. */
    fun minutesEach(items: List<PlannedExercise>): List<Double> = items.map { p ->
        val group = if (p.supersetGroup == null) listOf(p) else items.filter { it.supersetGroup == p.supersetGroup }
        (estimateMinutes(group) - WARMUP_MIN) / group.size
    }

    /**
     * Fits a plan to [budgetMin] minutes, in both directions.
     *
     * Too long → shorten, least important first, until it fits:
     *  1. pair accessories into supersets
     *  2. trim accessory sets (down to 2)
     *  3. drop accessories (last first)
     *  4. trim one set from each main lift (down to 2)
     *  5. drop main lifts from the end (always keep at least 2 exercises)
     *  6. trim everything down to 2 sets
     * Clearly shorter than the budget → use the time: add sets, main lifts first,
     * at most +2 per exercise and 5 sets in total.
     */
    fun fitToTime(items: List<PlannedExercise>, budgetMin: Int): Pair<List<PlannedExercise>, List<String>> {
        if (items.isEmpty()) return items to emptyList()
        val est = estimateMinutes(items)
        return when {
            est > budgetMin + SHRINK_TOLERANCE_MIN -> shrink(items, budgetMin)
            est < budgetMin - GROW_SLACK_MIN -> grow(items, budgetMin)
            else -> items to emptyList()
        }
    }

    private const val GROW_SLACK_MIN = 7
    private const val SHRINK_TOLERANCE_MIN = 1.0
    private const val MAX_SETS = 5
    private const val MAX_EXTRA_SETS = 2

    private fun shrink(items: List<PlannedExercise>, budgetMin: Int): Pair<List<PlannedExercise>, List<String>> {
        var list = items
        val notes = mutableListOf<String>()
        // Small tolerance: don't drop a whole exercise to save a few seconds.
        fun fits() = estimateMinutes(list) <= budgetMin + SHRINK_TOLERANCE_MIN

        // 1. supersets
        val accessories = list.filter { !it.primary && it.supersetGroup == null }
        var group = (list.mapNotNull { it.supersetGroup }.maxOrNull() ?: 0)
        val paired = mutableMapOf<Long, Int>()
        val queue = accessories.toMutableList()
        while (queue.size >= 2) {
            val a = queue.removeAt(0)
            val bIndex = queue.indexOfFirst { it.exercise.muscle != a.exercise.muscle }
            if (bIndex < 0) continue
            val b = queue.removeAt(bIndex)
            group += 1
            paired[a.exercise.id] = group
            paired[b.exercise.id] = group
        }
        if (paired.isNotEmpty()) {
            list = regroup(list.map { p -> paired[p.exercise.id]?.let { p.copy(supersetGroup = it) } ?: p })
        }

        // 2. trim accessory sets
        if (!fits()) {
            var trimmed = false
            list = list.map { p ->
                if (!p.primary && p.sets.size > 2) { trimmed = true; p.copy(sets = p.sets.take(2)) } else p
            }
            if (trimmed) notes += tr("accessories trimmed to 2 sets")
        }

        // 3. drop accessories from the end
        while (!fits() && list.size > 2) {
            val victim = list.lastOrNull { !it.primary } ?: break
            list = list - victim
            notes += "dropped ${victim.exercise.name}"
        }
        list = cleanupGroups(list)

        // 4. one set less on main lifts
        if (!fits()) {
            var trimmed = false
            list = list.map { p -> if (p.primary && p.sets.size > 2) { trimmed = true; p.copy(sets = p.sets.dropLast(1)) } else p }
            if (trimmed) notes += tr("main lifts trimmed by 1 set")
        }

        // 5. drop main lifts from the end, keeping at least 2 exercises
        while (!fits() && list.size > 2) {
            val victim = list.last()
            list = list - victim
            notes += "dropped ${victim.exercise.name}"
        }
        list = cleanupGroups(list)

        // 6. everything down to 2 sets
        if (!fits()) {
            list = list.map { p -> if (p.sets.size > 2) p.copy(sets = p.sets.take(2)) else p }
            notes += tr("every exercise at 2 sets")
        }
        if (!fits()) notes += tr("the shortest safe version still takes about {0} min", estimateMinutes(list).roundToInt())

        val supersetNotes = list.filter { it.supersetGroup != null }
            .groupBy { it.supersetGroup }
            .values
            .map { g -> "superset " + g.joinToString(" + ") { it.exercise.name } }
        return list to (supersetNotes + notes)
    }

    private fun grow(items: List<PlannedExercise>, budgetMin: Int): Pair<List<PlannedExercise>, List<String>> {
        val list = items.toMutableList()
        val original = items.associate { it.exercise.id to it.sets.size }
        var added = 0
        // Main lifts first, then the rest; one set per exercise per round.
        val order = list.indices.sortedBy { if (list[it].primary) 0 else 1 }
        var progress = true
        while (progress) {
            progress = false
            for (i in order) {
                val p = list[i]
                val base = original[p.exercise.id] ?: p.sets.size
                if (p.sets.isEmpty() || p.sets.size >= MAX_SETS || p.sets.size >= base + MAX_EXTRA_SETS) continue
                val candidate = list.toMutableList().also { it[i] = p.copy(sets = p.sets + p.sets.last()) }
                if (estimateMinutes(candidate) <= budgetMin) {
                    list[i] = candidate[i]
                    added += 1
                    progress = true
                }
            }
        }
        if (added == 0) return items to emptyList()
        return list to listOf(tr("+{0} sets to use your time (main lifts first)", added))
    }

    /** Puts superset partners next to each other, keeping overall order. */
    private fun regroup(items: List<PlannedExercise>): List<PlannedExercise> {
        val out = mutableListOf<PlannedExercise>()
        val emitted = mutableSetOf<Int>()
        for (p in items) {
            val g = p.supersetGroup
            if (g == null) {
                out += p
            } else if (g !in emitted) {
                emitted += g
                out += items.filter { it.supersetGroup == g }
            }
        }
        return out
    }

    /** A superset whose partner was dropped becomes a normal exercise again. */
    private fun cleanupGroups(items: List<PlannedExercise>): List<PlannedExercise> {
        val counts = items.mapNotNull { it.supersetGroup }.groupingBy { it }.eachCount()
        return items.map { p ->
            val g = p.supersetGroup
            if (g != null && (counts[g] ?: 0) < 2) p.copy(supersetGroup = null) else p
        }
    }

    // ------------------------------------------------------------------ swaps

    /** True if the exercise loads any body area the user chose to avoid today. */
    fun loadsAvoided(ex: ExerciseInfo, avoid: Set<Joint>): Boolean = ex.stress.any { it in avoid }

    /** Same movement pattern first (best like-for-like), then other exercises for the same muscle. */
    fun swapOptions(
        ex: ExerciseInfo,
        all: List<ExerciseInfo>,
        equipment: Equipment,
        avoid: Set<Joint>,
        exclude: Set<Long>,
    ): List<ExerciseInfo> {
        val ok = all.filter {
            it.id != ex.id && it.id !in exclude && equipment.allows(it.equipType) && equipment.allowsGear(it.gear) && !loadsAvoided(it, avoid)
        }
        val same = ok.filter { it.pattern == ex.pattern }
        val sameMuscle = ok.filter { it.muscle == ex.muscle && it.pattern != ex.pattern }
        return same + sameMuscle
    }

    /**
     * "Machine busy": the [n] best alternatives from [options] (already filtered by swapOptions). Same movement and
     * muscle first; then lifts you've done before (so your own numbers carry over), then a different piece of
     * equipment (the busy one is likely the problem), then the original library over the extra exercises.
     * [timesDone]: exerciseId → how many workouts you've logged it in.
     */
    fun bestSwaps(ex: ExerciseInfo, options: List<ExerciseInfo>, timesDone: Map<Long, Int>, n: Int = 3): List<ExerciseInfo> {
        fun score(o: ExerciseInfo): Int =
            (if (o.pattern == ex.pattern) 8 else 0) + (if (o.muscle == ex.muscle) 4 else 0) +
                (if ((timesDone[o.id] ?: 0) > 0) 2 else 0) + (if (o.gear != ex.gear) 1 else 0) + (if (!o.extra) 1 else 0)
        // sortedByDescending is stable, so equal scores keep the library order.
        return options.filter { (it.muscle == ex.muscle || it.pattern == ex.pattern) && ((timesDone[it.id] ?: 0) > 0 || I18n.english(it.name) !in ExerciseCatalog.hard) }
            .sortedByDescending { score(it) * 1000 + minOf(999, timesDone[it.id] ?: 0) }
            .take(n)
    }

    /**
     * Converts a working weight between two exercises of the same pattern using typical
     * load ratios, rounded down ~5% to be safe. Returns null when no sensible conversion
     * exists (different pattern, or bodyweight → weighted), so the user picks the weight.
     */
    fun convertLoad(from: ExerciseInfo, to: ExerciseInfo, weightKg: Double?): Double? {
        if (to.equipType == EquipType.BODYWEIGHT && to.loadFactor == null) return 0.0
        val f = from.loadFactor ?: return null
        val t = to.loadFactor ?: return null
        if (weightKg == null || weightKg <= 0.0 || from.pattern != to.pattern) return null
        val raw = weightKg / f * t * 0.95
        val step = ProgressionEngine.stepOf(to)
        val rounded = kotlin.math.floor(raw / step) * step
        return max(step, rounded)
    }
}
