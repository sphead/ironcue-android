package com.repwise.app.engine

/**
 * The "ironcue-backup" format (v1), shared by Android and iPhone (see shared/backup-format.md),
 * and the rules for merging a backup from the server into what's on this phone.
 *
 * Records are matched by natural keys that are the same on every phone: a workout by its start time
 * (ms), a body entry by metric + time, feedback by exercise + time, a program by its id, an exercise
 * by its English name. Deletions travel as tombstones ("w:<startedAt>", "b:<metric>:<takenAt>",
 * "r:<id>") so a workout deleted on one phone doesn't come back from another.
 * Merging only ever adds missing records and applies deletions; it never overwrites a record that
 * exists on both sides (the phone's own copy wins).
 */
data class BExercise(
    val name: String, val muscle: String, val equip: String, val compound: Boolean, val incrementKg: Double, val custom: Boolean,
)

data class BSet(
    val exercise: String, val order: Int, val index: Int, val weightKg: Double, val reps: Int, val rir: Int?, val completed: Boolean,
    val targetWeightKg: Double? = null, val targetReps: Int? = null, val targetRir: Int? = null, val superset: Int? = null,
    val drop: Boolean = false,
)

data class BNote(val exercise: String, val text: String)

data class BWorkout(val startedAt: Long, val finishedAt: Long?, val title: String, val sets: List<BSet>, val notes: List<BNote> = emptyList())

data class BBody(val metric: String, val value: Double, val takenAt: Long)

data class BFeedback(val exercise: String, val kind: String, val createdAt: Long)

data class BRoutineItem(val exercise: String, val sets: Int, val reps: Int)

data class BRoutine(val id: Long, val name: String, val items: List<BRoutineItem>)

data class BProfile(
    val goal: String, val experience: String, val daysPerWeek: Int, val equipment: String,
    val bodyweightKg: Double?, val sessionMinutes: Int?, val useLbs: Boolean, val sex: String?, val age: Int?,
    val displayName: String?, val createdAt: Long?,
)

/** The Ironcue program you follow, and your one-time 7-day program trial. */
data class BProgram(val id: String, val daysPerWeek: Int, val startedAt: Long, val completed: Int, val together: Boolean)

data class BTrial(val programId: String, val startedAt: Long, val workouts: Int = 0)

data class Backup(
    val createdAt: Long,
    val platform: String,
    val profile: BProfile?,
    val exercises: List<BExercise>,
    val workouts: List<BWorkout>,
    val body: List<BBody>,
    val feedback: List<BFeedback>,
    val routines: List<BRoutine>,
    val deleted: Set<String>,
    val program: BProgram? = null,
    val trial: BTrial? = null,
    /** Finished programs' pieces. */
    val shelf: List<ShelfPiece> = emptyList(),
) {
    companion object {
        const val FORMAT = "ironcue-backup"
        const val FORMAT_VERSION = 1
        /** Oldest tombstones are dropped past this many (they only need to outlive the other phones' next sync). */
        const val MAX_TOMBSTONES = 5000
    }
}

object BackupMerge {
    fun workoutKey(startedAt: Long) = "w:$startedAt"
    fun bodyKey(b: BBody) = "b:${b.metric}:${b.takenAt}"
    fun routineKey(id: Long) = "r:$id"
    private fun feedbackKey(f: BFeedback) = "${f.exercise.lowercase()}@${f.createdAt}"

    data class Plan(
        val addExercises: List<BExercise>,
        val addWorkouts: List<BWorkout>,
        /** Start times of workouts on this phone to delete (deleted on another phone). */
        val deleteWorkouts: List<Long>,
        val addBody: List<BBody>,
        val deleteBody: List<BBody>,
        val addFeedback: List<BFeedback>,
        val addRoutines: List<BRoutine>,
        val deleteRoutines: List<Long>,
        /** Set only when this phone has no profile yet (a fresh install restoring its backup). */
        val profile: BProfile?,
        val tombstones: Set<String>,
        /** The program to follow: the backup's when this phone has none, or more progress on the same program. */
        val program: BProgram? = null,
        /** The trial already used (so a reinstall doesn't give a second one). */
        val trial: BTrial? = null,
        /** Shelf pieces this phone doesn't have. */
        val addShelf: List<ShelfPiece> = emptyList(),
    ) {
        val isEmpty: Boolean
            get() = addExercises.isEmpty() && addWorkouts.isEmpty() && deleteWorkouts.isEmpty() && addBody.isEmpty() &&
                deleteBody.isEmpty() && addFeedback.isEmpty() && addRoutines.isEmpty() && deleteRoutines.isEmpty() && profile == null &&
                program == null && trial == null && addShelf.isEmpty()
    }

    /** [b] with the exercises you joined under our names, so a backup made before the join doesn't bring yours back. */
    fun renamed(b: Backup, joined: Map<String, String>): Backup {
        if (joined.isEmpty()) return b
        val to = joined.mapKeys { it.key.lowercase() }
        fun n(s: String) = to[s.lowercase()] ?: s
        return b.copy(
            exercises = b.exercises.filterNot { it.custom && it.name.lowercase() in to },
            workouts = b.workouts.map { w -> w.copy(sets = w.sets.map { it.copy(exercise = n(it.exercise)) }, notes = w.notes.map { it.copy(exercise = n(it.exercise)) }) },
            feedback = b.feedback.map { it.copy(exercise = n(it.exercise)) },
            routines = b.routines.map { r -> r.copy(items = r.items.map { it.copy(exercise = n(it.exercise)) }) },
        )
    }

    /** [local] is this phone's data (its exercises = every exercise in the phone's library). */
    fun plan(local: Backup, remote: Backup): Plan {
        val tomb = local.deleted + remote.deleted

        val localW = local.workouts.map { it.startedAt }.toSet()
        val addWorkouts = remote.workouts.filter { it.startedAt !in localW && workoutKey(it.startedAt) !in tomb }
            .distinctBy { it.startedAt }
        val deleteWorkouts = local.workouts.map { it.startedAt }.filter { workoutKey(it) in remote.deleted }

        val localB = local.body.map(::bodyKey).toSet()
        val addBody = remote.body.filter { bodyKey(it) !in localB && bodyKey(it) !in tomb }.distinctBy(::bodyKey)
        val deleteBody = local.body.filter { bodyKey(it) in remote.deleted }

        val localF = local.feedback.map(::feedbackKey).toSet()
        val addFeedback = remote.feedback.filter { feedbackKey(it) !in localF }.distinctBy(::feedbackKey)

        val localR = local.routines.map { it.id }.toSet()
        val addRoutines = remote.routines.filter { it.id !in localR && routineKey(it.id) !in tomb }.distinctBy { it.id }
        val deleteRoutines = local.routines.map { it.id }.filter { routineKey(it) in remote.deleted }

        // Exercises the new records need that this phone doesn't have (custom ones, or a newer library).
        val needed = (addWorkouts.flatMap { w -> w.sets.map { it.exercise } + w.notes.map { it.exercise } } +
            addFeedback.map { it.exercise } + addRoutines.flatMap { r -> r.items.map { it.exercise } } +
            remote.exercises.filter { it.custom }.map { it.name }).map { it.lowercase() }.toSet()
        val have = local.exercises.map { it.name.lowercase() }.toSet()
        val addExercises = remote.exercises.filter { it.name.lowercase() in needed && it.name.lowercase() !in have }
            .distinctBy { it.name.lowercase() }

        return Plan(
            addExercises, addWorkouts, deleteWorkouts, addBody, deleteBody, addFeedback, addRoutines, deleteRoutines,
            profile = if (local.profile == null) remote.profile else null,
            tombstones = trimTombstones(tomb),
            program = remote.program?.takeIf { r ->
                val l = local.program
                l == null && local.profile == null ||
                    l != null && l.id == r.id && l.startedAt == r.startedAt && r.completed > l.completed
            },
            trial = remote.trial?.takeIf { local.trial == null },
            addShelf = local.shelf.mapTo(HashSet()) { it.at }.let { have -> remote.shelf.filter { it.at !in have }.distinctBy { it.at } },
        )
    }

    /** Keeps the newest tombstones (by the time in their key) when there are too many. */
    fun trimTombstones(t: Set<String>): Set<String> {
        if (t.size <= Backup.MAX_TOMBSTONES) return t
        return t.sortedByDescending { it.substringAfterLast(':').toLongOrNull() ?: 0L }.take(Backup.MAX_TOMBSTONES).toSet()
    }
}
