package com.repwise.app.data

import org.json.JSONArray
import org.json.JSONObject

/** The workout you deleted last, kept on this phone for 24 hours so a mistake can be undone. */
data class DeletedWorkout(val at: Long, val workout: WorkoutEntity, val sets: List<SetEntity>, val notes: List<CoachNoteEntity>, val program: Boolean) {
    fun open(now: Long) = now - at in 0 until KEEP

    /** Ready to go back in: the clock goes on from where it was, as if the time in the bin hadn't passed. */
    fun restored(now: Long) = workout.copy(id = 0, finishedAt = null, startedAt = workout.startedAt + (now - at).coerceAtLeast(0))

    fun toJson(): String = JSONObject().put("at", at).put("program", program).put("title", workout.title).put("started", workout.startedAt).put("sample", workout.isSample)
        .put("sets", JSONArray(sets.map { s ->
            JSONObject().put("ex", s.exerciseId).put("o", s.exerciseOrder).put("i", s.setIndex).put("w", s.weightKg).put("r", s.reps).put("rir", s.rir ?: JSONObject.NULL).put("done", s.completed)
                .put("tw", s.targetWeightKg ?: JSONObject.NULL).put("tr", s.targetReps ?: JSONObject.NULL).put("ti", s.targetRir ?: JSONObject.NULL).put("g", s.supersetGroup ?: JSONObject.NULL).put("d", s.dropSet)
        }))
        .put("notes", JSONArray(notes.map { JSONObject().put("ex", it.exerciseId).put("t", it.text) })).toString()

    companion object {
        const val KEEP = 86_400_000L

        /** Null for anything that isn't a whole, sensible workout. */
        fun parse(raw: String?): DeletedWorkout? = runCatching {
            val o = JSONObject(raw ?: return null)
            fun JSONObject.i(k: String) = if (isNull(k)) null else getInt(k)
            fun objects(k: String) = o.getJSONArray(k).let { a -> (0 until a.length()).map(a::getJSONObject) }
            val sets = objects("sets").map { s ->
                SetEntity(0, 0, s.getLong("ex"), s.getInt("o"), s.getInt("i"), s.getDouble("w"), s.getInt("r"), s.i("rir"), s.getBoolean("done"),
                    if (s.isNull("tw")) null else s.getDouble("tw"), s.i("tr"), s.i("ti"), s.i("g"), s.getBoolean("d"))
            }
            require(sets.size <= 500 && sets.all { it.weightKg.isFinite() && it.weightKg in 0.0..2000.0 && it.reps in 0..3600 })
            DeletedWorkout(o.getLong("at"), WorkoutEntity(0, o.getString("title").take(80), o.getLong("started"), null, o.optBoolean("sample")), sets,
                objects("notes").map { CoachNoteEntity(0, it.getLong("ex"), it.getString("t").take(2000)) }, o.optBoolean("program"))
        }.getOrNull()
    }
}
