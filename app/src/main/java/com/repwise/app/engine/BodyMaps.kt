package com.repwise.app.engine

import com.repwise.app.model.Muscle
import com.repwise.app.model.Pattern
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Logic behind the 3D body screens (Meshy bodies, approved Dec 13). Pure; same as iOS BodyMaps.swift.
 * Group names are the 3D bodies' muscle groups: chest, shoulders, arms, armsback, core, upperback, back, glutes,
 * legs, legsback, calves.
 */
object BodyMaps {
    val groups = listOf("chest", "shoulders", "arms", "armsback", "core", "upperback", "back", "glutes", "legs", "legsback", "calves")

    /** Which body to show: the woman for "F", the man otherwise. */
    fun female(sex: String?): Boolean = sex == "F"

    fun label(g: String): String = when (g) {
        "chest" -> tr("Chest"); "shoulders" -> tr("Shoulders"); "arms" -> tr("Biceps and forearms"); "armsback" -> tr("Triceps")
        "core" -> tr("Core"); "upperback" -> tr("Upper back"); "back" -> tr("Lats and lower back"); "glutes" -> tr("Glutes")
        "legs" -> tr("Quads"); "legsback" -> tr("Hamstrings"); "calves" -> tr("Calves"); else -> g
    }

    /** The app's muscles that colour a group. */
    fun muscles(g: String): List<Muscle> = Muscle.entries.filter { g in MuscleWeek.bodyGroups(it) }

    // ---------------------------------------------------------------- 3D-1 · what an exercise works

    /** Main groups (its muscle) and helpers (from the movement), helpers never repeating a main one. */
    fun works(ex: ExerciseInfo): Pair<List<String>, List<String>> {
        val main = MuscleWeek.bodyGroups(ex.muscle)
        val helps = when (ex.pattern) {
            Pattern.HORIZONTAL_PUSH -> listOf("shoulders", "armsback")
            Pattern.VERTICAL_PUSH -> listOf("armsback", "upperback")
            Pattern.FLY -> listOf("shoulders")
            Pattern.HORIZONTAL_PULL -> listOf("arms", "shoulders", "upperback")
            Pattern.VERTICAL_PULL -> listOf("arms", "upperback")
            Pattern.SQUAT -> listOf("glutes", "core", "legsback")
            Pattern.LUNGE -> listOf("glutes", "legsback", "calves")
            Pattern.HINGE -> listOf("glutes", "legsback", "back")
            Pattern.HIP_THRUST -> listOf("legsback", "legs")
            Pattern.GLUTE_ISO -> listOf("legsback")
            Pattern.KNEE_EXTENSION, Pattern.KNEE_FLEXION, Pattern.CALF_RAISE, Pattern.ADDUCTION -> emptyList()
            Pattern.LATERAL_RAISE, Pattern.FRONT_RAISE, Pattern.REAR_DELT -> listOf("upperback")
            Pattern.CURL, Pattern.TRICEPS, Pattern.CORE_FLEXION -> emptyList()
            Pattern.CORE_STABILITY -> listOf("shoulders", "glutes")
            Pattern.SHRUG -> listOf("arms")
        }
        return main to helps.filter { it !in main }
    }

    // ---------------------------------------------------------------- 3D-2 · tap a muscle to find exercises

    /** Exercises for a group, best first: ones you've done most, then big compound lifts, then the rest by name. */
    fun exercisesFor(g: String, all: List<ExerciseInfo>, timesDone: Map<Long, Int>, limit: Int = 6): List<ExerciseInfo> {
        val ms = muscles(g).toSet()
        return all.filter { it.muscle in ms }
            .sortedWith(compareByDescending<ExerciseInfo> { timesDone[it.id] ?: 0 }.thenByDescending { it.isCompound }.thenBy { it.name })
            .take(maxOf(0, limit))
    }

    // ---------------------------------------------------------------- 3D-3 · recovery

    enum class Recovery { READY, ALMOST, RESTING }

    private const val DAY = 86_400_000L
    private const val HOUR = 3_600_000L

    private fun hits(g: String, s: LoggedSet, muscleOf: Map<Long, Muscle>) = muscleOf[s.exerciseId]?.let { g in MuscleWeek.bodyGroups(it) } == true

    /**
     * Per group, from the last day it was trained: rest needed is 24 h plus 4 h for every set over 3 that day (at most
     * 72 h). Under 60% of that: resting; under 100%: almost; then ready. Never trained = ready.
     */
    fun recovery(sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, now: Long): Map<String, Recovery> = groups.associateWith { g ->
        val hit = sets.filter { it.startedAt <= now && hits(g, it, muscleOf) }
        val t = hit.maxOfOrNull { it.startedAt }
        if (t == null || now - t >= 3 * DAY) Recovery.READY else {
            val n = hit.count { it.startedAt > t - DAY / 2 }
            val need = minOf(72, 24 + 4 * maxOf(0, n - 3)) * HOUR.toDouble()
            val gone = (now - t).toDouble()
            if (gone < need * 0.6) Recovery.RESTING else if (gone < need) Recovery.ALMOST else Recovery.READY
        }
    }

    /** What the data card shows for a tapped muscle: % recovered (100 = ready), days since last trained, and the
     *  heaviest set on an exercise for it in the last 30 days. Same as iOS. */
    data class Focus(val recovered: Int, val daysAgo: Int?, val topId: Long?, val topKg: Double, val topReps: Int)

    fun focus(g: String, sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, now: Long): Focus {
        val hit = sets.filter { it.startedAt <= now && hits(g, it, muscleOf) }
        val t = hit.maxOfOrNull { it.startedAt } ?: return Focus(100, null, null, 0.0, 0)
        val n = hit.count { it.startedAt > t - 43_200_000L }
        val need = minOf(72, 24 + 4 * maxOf(0, n - 3)) * HOUR.toDouble()
        val pct = ((now - t) / need * 100).coerceIn(0.0, 100.0).toInt()
        val best = hit.filter { it.startedAt > now - 30 * DAY && it.weightKg > 0 }.maxWithOrNull(compareBy({ it.weightKg }, { it.reps }))
        return Focus(pct, ((now - t) / DAY).toInt(), best?.exerciseId, best?.weightKg ?: 0.0, best?.reps ?: 0)
    }

    /** Hours until a group is ready (0 when ready). */
    fun hoursToReady(g: String, sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, now: Long): Int {
        val hit = sets.filter { it.startedAt <= now && hits(g, it, muscleOf) }
        val t = hit.maxOfOrNull { it.startedAt } ?: return 0
        val n = hit.count { it.startedAt > t - 43_200_000L }
        val need = minOf(72, 24 + 4 * maxOf(0, n - 3)) * HOUR
        return maxOf(0L, (t + need - now + HOUR - 1) / HOUR).toInt()
    }

    /** The groups to suggest today: big ones that are ready, in this order. */
    fun bestToday(r: Map<String, Recovery>): List<String> =
        listOf("back", "legs", "chest", "shoulders", "glutes", "legsback").filter { r[it] == Recovery.READY }

    // ---------------------------------------------------------------- 3D-5 · month heat map

    fun setsPerGroup(sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, from: Long, to: Long): Map<String, Int> {
        val out = HashMap<String, Int>()
        for (s in sets) if (s.startedAt in from until to) muscleOf[s.exerciseId]?.let { m -> MuscleWeek.bodyGroups(m).forEach { out[it] = (out[it] ?: 0) + 1 } }
        return out
    }

    fun setsPerMuscle(sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, from: Long, to: Long): List<Pair<Muscle, Int>> {
        val n = HashMap<Muscle, Int>()
        for (s in sets) if (s.startedAt in from until to) muscleOf[s.exerciseId]?.let { n[it] = (n[it] ?: 0) + 1 }
        return Muscle.entries.map { it to (n[it] ?: 0) }
    }

    /** Colour depth (0..1): sets against the target for the span. */
    fun heat(perGroup: Map<String, Int>, target: Int): Map<String, Double> =
        perGroup.filterValues { it > 0 }.mapValues { minOf(1.0, it.value.toDouble() / maxOf(1, target)) }

    // ---------------------------------------------------------------- 3D-7 · full-body week

    fun groupsHit(perGroup: Map<String, Int>): Set<String> = groups.filter { (perGroup[it] ?: 0) > 0 }.toSet()

    fun weekStart(t: Long, zone: ZoneId = ZoneId.systemDefault()): Long = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone).toInstant().toEpochMilli()

    /** Weeks (Monday to Sunday) where every group got a set, up to now. */
    fun fullBodyWeeks(sets: List<LoggedSet>, muscleOf: Map<Long, Muscle>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val first = sets.minOfOrNull { it.startedAt } ?: return 0
        var start = weekStart(first, zone)
        val current = weekStart(now, zone)
        var n = 0; var guard = 0
        while (start <= current && guard < 1000) {
            val next = weekStart(start + 7 * DAY + 3 * HOUR, zone)
            if (groupsHit(setsPerGroup(sets, muscleOf, start, next)).size == groups.size) n++
            start = next; guard++
        }
        return n
    }

    // ---------------------------------------------------------------- MB1 · muscle balance

    data class Balance(val push: Double, val pull: Double, val legs: Double, val behind: List<String>, val headline: String?, val detail: String?, val fix: Muscle?)

    /**
     * Push = chest, shoulders, triceps. Pull = back, biceps. Legs = quads, hamstrings, glutes, calves. A side is behind
     * when it has less than half the sets of the biggest side; back vs chest and hamstrings vs quads are checked as pairs.
     */
    fun balance(perMuscle: Map<Muscle, Int>): Balance {
        fun n(m: Muscle) = perMuscle[m] ?: 0
        val push = n(Muscle.CHEST) + n(Muscle.SHOULDERS) + n(Muscle.TRICEPS)
        val pull = n(Muscle.BACK) + n(Muscle.BICEPS)
        val legs = n(Muscle.QUADS) + n(Muscle.HAMSTRINGS) + n(Muscle.GLUTES) + n(Muscle.CALVES)
        val total = push + pull + legs
        if (total == 0) return Balance(0.0, 0.0, 0.0, emptyList(), null, null, null)
        val behind = mutableListOf<String>()
        var headline: String? = null; var detail: String? = null; var fix: Muscle? = null
        val backLine = { tr("{0} back sets vs {1} chest sets. Aim for about the same.", n(Muscle.BACK).toString(), n(Muscle.CHEST).toString()) }
        if (n(Muscle.CHEST) >= 4 && n(Muscle.BACK) * 2 < n(Muscle.CHEST)) {
            behind += listOf("back", "upperback"); headline = tr("Back is behind"); detail = backLine(); fix = Muscle.BACK
        }
        if (n(Muscle.QUADS) >= 4 && n(Muscle.HAMSTRINGS) * 2 < n(Muscle.QUADS)) {
            behind += "legsback"
            if (headline == null) {
                headline = tr("Hamstrings are behind")
                detail = tr("{0} hamstring sets vs {1} quad sets. Aim for at least half as many.", n(Muscle.HAMSTRINGS).toString(), n(Muscle.QUADS).toString())
                fix = Muscle.HAMSTRINGS
            }
        }
        val biggest = maxOf(push, pull, legs)
        if (headline == null && biggest >= 6) {
            when {
                legs * 2 < biggest -> { behind += listOf("legs", "glutes"); headline = tr("Legs are behind"); detail = tr("{0} leg sets this week vs {1} for your upper body.", legs.toString(), (push + pull).toString()); fix = Muscle.QUADS }
                pull * 2 < biggest -> { behind += listOf("back", "upperback"); headline = tr("Back is behind"); detail = backLine(); fix = Muscle.BACK }
                push * 2 < biggest -> { behind += "chest"; headline = tr("Chest is behind"); detail = tr("{0} pushing sets vs {1} pulling sets.", push.toString(), pull.toString()); fix = Muscle.CHEST }
            }
        }
        val t = total.toDouble()
        return Balance(push / t, pull / t, legs / t, behind.distinct(), headline, detail, fix)
    }

    // ---------------------------------------------------------------- colours

    data class RGB(val r: Double, val g: Double, val b: Double) {
        fun mix(o: RGB, t: Double) = RGB(r + (o.r - r) * t, g + (o.g - g) * t, b + (o.b - b) * t)
        fun times(k: Double) = RGB(r * k, g * k, b * k)
        fun argb(): Int = (0xFF shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
        private fun c(v: Double) = (v * 255).let { Math.round(it).toInt() }.coerceIn(0, 255)
        companion object {
            val WHITE = RGB(1.0, 1.0, 1.0)
            fun of(argb: Int) = RGB(((argb shr 16) and 255) / 255.0, ((argb shr 8) and 255) / 255.0, (argb and 255) / 255.0)
        }
    }

    /** Slot of each group in the bodies' palette (u = (slot + 0.5) / 16). 1 = plain skin. */
    val slots = listOf("empty", "skin", "other", "chest", "core", "shoulders", "upperback", "back", "arms", "armsback", "legs", "legsback", "glutes", "calves")

    val clay = RGB(0.89, 0.86, 0.83)
    val muscleRest = RGB(0.81, 0.785, 0.77)
    val lineRest = RGB(0.60, 0.565, 0.55)
    /** Untrained muscles: a faint line only. */
    val lineFaint = RGB(0.72, 0.695, 0.68)
    /** The shorts and top (graphite, chosen Dec 19). */
    val graphite = RGB(0.33, 0.35, 0.42)
    /** Recovery colours (no green, approved Dec 13): blue ready, amber almost, red resting. */
    val ready = RGB(0.376, 0.647, 0.98)
    val almost = RGB(0.984, 0.749, 0.141)
    val resting = RGB(0.882, 0.114, 0.282)
    val behindBlue = RGB(0.376, 0.647, 0.98)

    /** Accent shade for a depth (0..1): light up to a third, middle up to two thirds, deep after. */
    fun shade(accent: RGB, h: Double): RGB {
        val light = RGB.WHITE.mix(accent, 0.35); val mid = RGB.WHITE.mix(accent, 0.68); val deep = accent.times(0.92)
        val x = h.coerceIn(0.0, 1.0)
        return if (x < 0.5) light.mix(mid, x / 0.5) else mid.mix(deep, (x - 0.5) / 0.5)
    }

    /**
     * The 16 × 2 palette: [0] = fill, [1] = outline, per slot. `heat` colours with the accent; `fixed` sets a group's
     * colour outright and wins; `shown` limits colour to revealed groups (null = all); `pulse` glows with `phase`;
     * `highlight` brightens one group.
     */
    fun palette(heat: Map<String, Double>, fixed: Map<String, RGB> = emptyMap(), accent: RGB, shown: Set<String>? = null,
                pulse: Set<String> = emptySet(), phase: Double = 0.0, highlight: String? = null): List<List<RGB>> {
        // Rows: 0 skin, 1 line on skin, 2 clothing (shorts, top), 3 line on clothing. Untrained clothing stays graphite
        // and its lines vanish; untrained skin gets only a faint line.
        val fill = MutableList(16) { clay }; val line = MutableList(16) { clay }
        val cloth = MutableList(16) { graphite }; val clothLine = MutableList(16) { graphite }
        slots.forEachIndexed { i, g ->
            if (i < 3) return@forEachIndexed
            val visible = shown?.contains(g) ?: true
            var c = muscleRest; var l = lineFaint; var on = true
            val f = fixed[g]; val h = heat[g] ?: 0.0
            if (visible && f != null) { c = muscleRest.mix(f, 0.85); l = f.times(0.55) }
            else if (visible && h > 0) { c = shade(accent, h); l = accent.times(0.55) }
            else if (g in pulse) c = muscleRest.mix(shade(accent, 0.0), phase.coerceIn(0.0, 1.0) * 0.7)
            else on = false
            if (highlight == g) { c = c.mix(RGB.WHITE, 0.45); on = true }
            fill[i] = c; line[i] = l
            cloth[i] = if (on) c else graphite; clothLine[i] = if (on) l else graphite
        }
        return listOf(fill, line, cloth, clothLine)
    }
}

/** Exercises picked for the next workout (tap a muscle → +, "Fix the gap"). At most 6, no doubles. Same as iOS. */
object UpNext {
    const val MAX = 6
    /** The queue with `id` added, or null when it's already there or full. */
    fun add(queue: List<Long>, id: Long): List<Long>? = if (id in queue || queue.size >= MAX) null else queue + id
    /** Queued exercises to put into a workout that already has `inWorkout`. */
    fun toAdd(queue: List<Long>, inWorkout: Set<Long>): List<Long> = queue.distinct().filter { it !in inWorkout }
}
