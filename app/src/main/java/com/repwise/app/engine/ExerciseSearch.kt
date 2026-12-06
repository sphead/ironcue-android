package com.repwise.app.engine

import com.repwise.app.data.ExerciseEntity
import com.repwise.app.model.Equipment
import com.repwise.app.model.Gear
import com.repwise.app.model.Muscle
import com.repwise.app.model.allows
import com.repwise.app.model.allowsGear
import java.text.Normalizer

/** Search and filters for the exercise picker (pure, so it's unit-tested). */
object ExerciseSearch {

    private val marks = Regex("\\p{M}+")
    private val nonWord = Regex("[^a-z0-9]+")

    /** Lower case, no accents, punctuation as spaces: "Développé-couché" → "developpe couche". */
    fun fold(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(marks, "").replace(nonWord, " ").trim()

    /**
     * Exercises matching every filter, sorted by name. [query] words must all appear (in any order) in the name
     * (shown or English), the muscle or the equipment. [myGym] hides equipment your setup doesn't have.
     */
    fun filter(
        exercises: List<ExerciseEntity>,
        infos: Map<Long, ExerciseInfo>,
        keys: Map<Long, String>,
        query: String,
        muscle: Muscle?,
        gear: Gear?,
        myGym: Equipment?,
    ): List<ExerciseEntity> {
        val words = fold(query).split(' ').filter { it.isNotEmpty() }.take(6)
        return exercises.filter { e ->
            val info = infos[e.id] ?: return@filter false
            if (muscle != null && e.muscle != muscle) return@filter false
            if (gear != null && info.gear != gear) return@filter false
            if (myGym != null && !(myGym.allows(e.equipType) && myGym.allowsGear(info.gear))) return@filter false
            if (words.isEmpty()) return@filter true
            val hay = (keys[e.id] ?: fold(e.name)) + " " + fold(e.muscle.label) + " " + fold(info.gear.label)
            words.all { hay.contains(it) }
        }.sortedBy { fold(it.name) }
    }

    /** Same as [filter], with a muscle tab (several muscles) and any number of equipment kinds (empty = any). */
    fun filterMany(
        exercises: List<ExerciseEntity>,
        infos: Map<Long, ExerciseInfo>,
        keys: Map<Long, String>,
        query: String,
        tab: MuscleTab,
        gears: Set<Gear>,
        myGym: Equipment?,
    ): List<ExerciseEntity> =
        filter(exercises, infos, keys, query, null, null, myGym)
            .filter { e -> tab.matches(e.muscle) && (gears.isEmpty() || infos[e.id]?.gear in gears) }
}

/** The muscle tabs in the exercise picker: a few big groups instead of ten muscles. */
enum class MuscleTab(private val labelEn: String, val muscles: Set<Muscle>) {
    ALL("All", emptySet()),
    CHEST("Chest", setOf(Muscle.CHEST)),
    BACK("Back", setOf(Muscle.BACK)),
    SHOULDERS("Shoulders", setOf(Muscle.SHOULDERS)),
    ARMS("Arms", setOf(Muscle.BICEPS, Muscle.TRICEPS)),
    LEGS("Legs", setOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES)),
    CORE("Core", setOf(Muscle.CORE));

    val label: String get() = tr(labelEn)
    fun matches(m: Muscle): Boolean = this == ALL || m in muscles

    companion object {
        fun of(m: Muscle): MuscleTab = entries.first { it != ALL && m in it.muscles }
    }
}

/**
 * What you've done with each exercise, for the picker cards: how often, the top of each recent workout (weight, or
 * reps when there's no weight) and your best set last time.
 */
data class ExerciseTrend(val workouts: Int, val tops: List<Double>, val last: LoggedSet, val lastAt: Long)

object ExerciseTrends {
    /** [keep]: how many recent workouts go into the little trend line. */
    fun compute(sets: List<LoggedSet>, keep: Int = 6): Map<Long, ExerciseTrend> =
        sets.filter { it.reps > 0 }.groupBy { it.exerciseId }.mapValues { (_, rows) ->
            val byWorkout = rows.groupBy { it.workoutId }.values.sortedBy { w -> w.minOf { it.startedAt } }
            val weighted = rows.any { it.weightKg > 0 }
            val tops = byWorkout.takeLast(keep).map { w -> if (weighted) w.maxOf { it.weightKg } else w.maxOf { it.reps }.toDouble() }
            val lastW = byWorkout.last()
            // Best set last time: heaviest, then most reps at that weight.
            val best = lastW.maxWith(compareBy<LoggedSet>({ it.weightKg }, { it.reps }))
            ExerciseTrend(byWorkout.size, tops, best, lastW.minOf { it.startedAt })
        }

    /** Exercises you do often, most first (at least 2 workouts), for "You do these often". */
    fun often(trends: Map<Long, ExerciseTrend>, limit: Int = 8): List<Long> =
        trends.filter { it.value.workouts >= 2 }.entries
            .sortedWith(compareByDescending<Map.Entry<Long, ExerciseTrend>> { it.value.workouts }.thenByDescending { it.value.lastAt })
            .take(limit).map { it.key }
}
