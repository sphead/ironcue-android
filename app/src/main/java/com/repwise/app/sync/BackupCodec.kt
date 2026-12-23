package com.repwise.app.sync

import com.repwise.app.engine.BBody
import com.repwise.app.engine.BExercise
import com.repwise.app.engine.BFeedback
import com.repwise.app.engine.BNote
import com.repwise.app.engine.BProfile
import com.repwise.app.engine.BProgram
import com.repwise.app.engine.BTrial
import com.repwise.app.engine.BRoutine
import com.repwise.app.engine.BRoutineItem
import com.repwise.app.engine.BSet
import com.repwise.app.engine.BWorkout
import com.repwise.app.engine.Backup
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** JSON for the shared "ironcue-backup" format (shared/backup-format.md), gzip-compressed for upload. */
object BackupCodec {
    private const val MAX_JSON_BYTES = 30_000_000

    fun encode(b: Backup, appVersion: String): ByteArray {
        val o = JSONObject()
            .put("format", Backup.FORMAT).put("formatVersion", Backup.FORMAT_VERSION)
            .put("createdAt", b.createdAt).put("platform", b.platform).put("appVersion", appVersion)
            .put("profile", b.profile?.let(::profile) ?: JSONObject.NULL)
            .put("program", b.program?.let { p ->
                JSONObject().put("id", p.id).put("daysPerWeek", p.daysPerWeek).put("startedAt", p.startedAt)
                    .put("completed", p.completed).put("together", p.together)
            } ?: JSONObject.NULL)
            .put("trial", b.trial?.let { JSONObject().put("programId", it.programId).put("startedAt", it.startedAt).put("workouts", it.workouts) } ?: JSONObject.NULL)
            .put("shelf", JSONArray(b.shelf.map { JSONObject().put("program", it.program).put("at", it.at).put("workouts", it.workouts) }))
            .put("exercises", JSONArray(b.exercises.map { e ->
                JSONObject().put("name", e.name).put("muscle", e.muscle).put("equip", e.equip)
                    .put("compound", e.compound).put("incrementKg", e.incrementKg).put("custom", e.custom)
            }))
            .put("workouts", JSONArray(b.workouts.map { w ->
                JSONObject().put("startedAt", w.startedAt).put("finishedAt", w.finishedAt ?: JSONObject.NULL).put("title", w.title)
                    .put("sets", JSONArray(w.sets.map { s ->
                        JSONObject().put("exercise", s.exercise).put("order", s.order).put("index", s.index)
                            .put("weightKg", s.weightKg).put("reps", s.reps).put("rir", s.rir ?: JSONObject.NULL)
                            .put("completed", s.completed).put("targetWeightKg", s.targetWeightKg ?: JSONObject.NULL)
                            .put("targetReps", s.targetReps ?: JSONObject.NULL).put("targetRir", s.targetRir ?: JSONObject.NULL)
                            .put("superset", s.superset ?: JSONObject.NULL).put("drop", s.drop)
                    }))
                    .put("notes", JSONArray(w.notes.map { JSONObject().put("exercise", it.exercise).put("text", it.text) }))
            }))
            .put("body", JSONArray(b.body.map { JSONObject().put("metric", it.metric).put("value", it.value).put("takenAt", it.takenAt) }))
            .put("feedback", JSONArray(b.feedback.map { JSONObject().put("exercise", it.exercise).put("kind", it.kind).put("createdAt", it.createdAt) }))
            .put("routines", JSONArray(b.routines.map { r ->
                JSONObject().put("id", r.id).put("name", r.name).put("items", JSONArray(r.items.map {
                    JSONObject().put("exercise", it.exercise).put("sets", it.sets).put("reps", it.reps)
                }))
            }))
            .put("deleted", JSONArray(b.deleted.sorted()))
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(o.toString().toByteArray()) }
        return out.toByteArray()
    }

    private fun profile(p: BProfile) = JSONObject()
        .put("goal", p.goal).put("experience", p.experience).put("daysPerWeek", p.daysPerWeek).put("equipment", p.equipment)
        .put("bodyweightKg", p.bodyweightKg ?: JSONObject.NULL).put("sessionMinutes", p.sessionMinutes ?: JSONObject.NULL)
        .put("useLbs", p.useLbs).put("sex", p.sex ?: JSONObject.NULL).put("age", p.age ?: JSONObject.NULL)
        .put("displayName", p.displayName ?: JSONObject.NULL).put("createdAt", p.createdAt ?: JSONObject.NULL)

    /** Throws [IllegalArgumentException] if this isn't a backup we can read. */
    fun decode(gz: ByteArray): Backup {
        val bytes = GZIPInputStream(ByteArrayInputStream(gz)).use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                require(out.size() <= MAX_JSON_BYTES) { "backup too large" }
            }
            out.toByteArray()
        }
        val o = JSONObject(bytes.decodeToString())
        require(o.optString("format") == Backup.FORMAT) { "not an Ironcue backup" }
        require(o.optInt("formatVersion", 0) in 1..Backup.FORMAT_VERSION) { "backup from a newer app version" }
        return Backup(
            createdAt = o.optLong("createdAt"),
            platform = o.optString("platform"),
            program = o.optJSONObject("program")?.let { p ->
                runCatching { BProgram(p.getString("id"), p.getInt("daysPerWeek"), p.getLong("startedAt"), p.optInt("completed"), p.optBoolean("together")) }.getOrNull()
            },
            trial = o.optJSONObject("trial")?.let { t -> runCatching { BTrial(t.getString("programId"), t.getLong("startedAt"), t.optInt("workouts", 0)) }.getOrNull() },
            shelf = o.arr("shelf").take(100).mapNotNull { s ->
                runCatching { com.repwise.app.engine.ShelfPiece(s.getString("program"), s.getLong("at"), s.optInt("workouts").coerceAtLeast(0)) }.getOrNull()?.takeIf { it.program.isNotEmpty() }
            },
            profile = o.optJSONObject("profile")?.let { p ->
                BProfile(
                    p.getString("goal"), p.getString("experience"), p.getInt("daysPerWeek"), p.getString("equipment"),
                    p.dbl("bodyweightKg"), p.int("sessionMinutes"), p.optBoolean("useLbs"), p.str("sex"), p.int("age"),
                    p.str("displayName"), p.lng("createdAt"),
                )
            },
            exercises = o.arr("exercises").map { e ->
                BExercise(e.getString("name"), e.getString("muscle"), e.getString("equip"), e.optBoolean("compound"), e.optDouble("incrementKg", 2.5), e.optBoolean("custom"))
            },
            workouts = o.arr("workouts").map { w ->
                BWorkout(
                    w.getLong("startedAt"), w.lng("finishedAt"), w.optString("title"),
                    w.arr("sets").map { s ->
                        BSet(
                            s.getString("exercise"), s.getInt("order"), s.getInt("index"), s.getDouble("weightKg"), s.getInt("reps"),
                            s.int("rir"), s.optBoolean("completed", true), s.dbl("targetWeightKg"), s.int("targetReps"), s.int("targetRir"), s.int("superset"), s.optBoolean("drop", false),
                        )
                    },
                    w.arr("notes").map { BNote(it.getString("exercise"), it.getString("text")) },
                )
            },
            body = o.arr("body").map { BBody(it.getString("metric"), it.getDouble("value"), it.getLong("takenAt")) },
            feedback = o.arr("feedback").map { BFeedback(it.getString("exercise"), it.getString("kind"), it.getLong("createdAt")) },
            routines = o.arr("routines").map { r ->
                BRoutine(r.getLong("id"), r.optString("name"), r.arr("items").map { BRoutineItem(it.getString("exercise"), it.getInt("sets"), it.getInt("reps")) })
            },
            deleted = o.optJSONArray("deleted")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(),
        )
    }

    private fun JSONObject.arr(name: String): List<JSONObject> =
        optJSONArray(name)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
    private fun JSONObject.str(n: String): String? = if (isNull(n)) null else optString(n).takeIf { it.isNotEmpty() }
    private fun JSONObject.int(n: String): Int? = if (isNull(n) || !has(n)) null else optInt(n)
    private fun JSONObject.lng(n: String): Long? = if (isNull(n) || !has(n)) null else optLong(n)
    private fun JSONObject.dbl(n: String): Double? = if (isNull(n) || !has(n)) null else optDouble(n).takeIf { !it.isNaN() }
}
