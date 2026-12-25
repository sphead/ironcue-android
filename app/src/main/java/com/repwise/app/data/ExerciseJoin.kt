package com.repwise.app.data

import com.repwise.app.engine.CsvImport
import com.repwise.app.engine.I18n
import com.repwise.app.engine.StrengthGoal
import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import org.json.JSONArray
import org.json.JSONObject

/** One of your own exercises that is really one of ours (it was imported before our list had it). */
data class JoinOffer(val mine: ExerciseEntity, val ours: ExerciseEntity, /** Sets you logged with it. */ val sets: Int)

/** What was moved from your exercise to ours, so it can be put back exactly. */
data class JoinedExercise(
    val mine: ExerciseEntity,
    val ours: Long,
    val oursName: String,
    val setIds: List<Long>,
    val noteWorkouts: List<Long>,
    val feedbackIds: List<Long>,
    /** "routine id:position". */
    val routineSpots: List<String> = emptyList(),
    val goal: StrengthGoal? = null,
) {
    fun toJson(): JSONObject = JSONObject().put("id", mine.id).put("name", mine.name).put("muscle", mine.muscle.name).put("equip", mine.equipType.name)
        .put("compound", mine.isCompound).put("inc", mine.incrementKg).put("ours", ours).put("oursName", oursName)
        .put("sets", JSONArray(setIds)).put("notes", JSONArray(noteWorkouts)).put("feedback", JSONArray(feedbackIds)).put("routines", JSONArray(routineSpots))
        .apply { goal?.let { put("goal", JSONObject().put("kg", it.targetKg).put("deadline", it.deadline).put("createdAt", it.createdAt)) } }

    companion object {
        private fun longs(a: JSONArray) = (0 until a.length()).map { a.getLong(it) }

        fun fromJson(o: JSONObject): JoinedExercise {
            val mine = ExerciseEntity(o.getLong("id"), o.getString("name"), Muscle.valueOf(o.getString("muscle")), EquipType.valueOf(o.getString("equip")),
                o.getBoolean("compound"), o.getDouble("inc"), isCustom = true)
            val r = o.getJSONArray("routines")
            return JoinedExercise(mine, o.getLong("ours"), o.getString("oursName"), longs(o.getJSONArray("sets")), longs(o.getJSONArray("notes")),
                longs(o.getJSONArray("feedback")), (0 until r.length()).map { r.getString(it) },
                o.optJSONObject("goal")?.let { StrengthGoal(mine.id, it.getDouble("kg"), it.getLong("deadline"), it.getLong("createdAt")) })
        }
    }
}

/** Your own exercises that match one of ours. Not during a workout, so nothing changes under your hands. */
suspend fun RepWiseRepository.joinOffers(): List<JoinOffer> {
    if (backupDao.openWorkouts() > 0) return emptyList()
    val all = backupDao.allExercises()
    val ours = all.filter { !it.isCustom }.associateBy { I18n.english(it.name) }
    return all.filter { it.isCustom }.mapNotNull { mine ->
        val name = CsvImport.match(mine.name) ?: return@mapNotNull null
        // Same name as a new one of ours: ours isn't in the list yet, joining puts it there.
        val target = ours[name] ?: SeedExercises.all.firstOrNull { it.name == name } ?: return@mapNotNull null
        JoinOffer(mine, target, backupDao.doneSetsOf(mine.id))
    }
}

/** Moves everything logged with these exercises to ours. Weights, reps and dates stay exactly the same. */
suspend fun RepWiseRepository.join(ids: Set<Long>, training: TrainingStore) {
    val dao = backupDao
    val list = joinOffers().filter { it.mine.id in ids }.map { o ->
        val to = if (o.ours.id != 0L) o.ours.id else dao.insertExercise(o.ours)
        JoinedExercise(o.mine, to, I18n.english(o.ours.name), dao.setIdsOf(o.mine.id), dao.noteWorkoutsToMove(o.mine.id, to), dao.feedbackIdsOf(o.mine.id))
    }
    if (list.isEmpty()) return
    // Written down before anything moves, so it can always be undone.
    training.joinRoutinesAndGoals(list)
    dao.join(list)
}

/** Puts every joined exercise back the way it was. Sets logged since then stay with our exercise. */
suspend fun RepWiseRepository.undoJoin(training: TrainingStore) {
    if (backupDao.openWorkouts() > 0) return
    val list = training.joined.value
    if (list.isEmpty()) return
    backupDao.undoJoin(list)
    training.undoJoin()
}
