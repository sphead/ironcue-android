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
}
