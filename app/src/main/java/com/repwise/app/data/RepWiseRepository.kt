package com.repwise.app.data

import com.repwise.app.engine.tr

import com.repwise.app.engine.CsvExport
import com.repwise.app.engine.ExerciseSession
import com.repwise.app.engine.LoggedSet
import com.repwise.app.engine.PersonalModel
import com.repwise.app.engine.PlannedExercise
import com.repwise.app.engine.PlannedSet
import com.repwise.app.engine.ProgressionEngine
import com.repwise.app.engine.SessionOptions
import com.repwise.app.engine.SessionPlanner
import com.repwise.app.engine.SetLog
import com.repwise.app.engine.StartingEstimates
import com.repwise.app.engine.WorkoutPlan
import com.repwise.app.model.EquipType
import com.repwise.app.model.FeedbackKind
import com.repwise.app.model.Muscle
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.map

class RepWiseRepository(
    private val dao: AppDao,
    /** Model-based starting strength for a profile (null when unavailable). */
    private val estimator: ((ProfileEntity) -> StartingEstimates?)? = null,
) {

    /** For sync/BackupManager only. */
    internal val backupDao: AppDao get() = dao

    val profile: Flow<ProfileEntity?> = dao.profile()
    val exercises: Flow<List<ExerciseEntity>> = dao.exercises()
    val activeWorkout: Flow<WorkoutEntity?> = dao.activeWorkout()
    val finishedWorkouts: Flow<List<WorkoutEntity>> = dao.finishedWorkouts()
    val completedSets: Flow<List<SetWithDate>> = dao.completedSetsFlow()
    suspend fun completedSetsOnce(): List<SetWithDate> = dao.completedSets()

    /** Every lift's sessions (for the fair-fight score). */
    suspend fun coachHistory(): Map<Long, List<com.repwise.app.engine.ExerciseSession>> = buildHistory(dao.completedSets())
    val feedback: Flow<List<FeedbackEntity>> = dao.feedback()

    fun setsFor(workoutId: Long) = dao.setsForWorkout(workoutId)
    fun notesFor(workoutId: Long) = dao.notesForWorkout(workoutId)

    private val seedLock = kotlinx.coroutines.sync.Mutex()

    /**
     * Inserts any built-in exercise this install doesn't have yet (all of them on first launch, the new ones after an
     * update). Matching is by name, case-insensitive, so an exercise you created with the same name is kept and the
     * built-in one is skipped. Existing ids never change.
     */
    suspend fun ensureSeeded() = seedLock.withLock {
        val have = dao.allExercises().mapTo(HashSet()) { it.name.trim().lowercase() }
        val missing = SeedExercises.all.filter { it.name.lowercase() !in have }
        if (missing.isNotEmpty()) dao.insertExercises(missing)
    }

    suspend fun saveProfile(p: ProfileEntity) = dao.upsertProfile(p)

    suspend fun addFeedback(exerciseId: Long, kind: FeedbackKind) =
        dao.insertFeedback(FeedbackEntity(exerciseId = exerciseId, kind = kind, createdAt = System.currentTimeMillis()))

    /** Same as [addFeedback], returning the row id so an undo can remove it. */
    suspend fun addFeedbackUndoable(exerciseId: Long, kind: FeedbackKind): Long =
        dao.insertFeedbackReturningId(FeedbackEntity(exerciseId = exerciseId, kind = kind, createdAt = System.currentTimeMillis()))

    suspend fun removeFeedback(id: Long) = dao.deleteFeedback(id)

    // ---- coach

    /** Builds today's plan; [options] carries time budget, swaps, feedback, "feeling off" and areas to avoid. */
    suspend fun generatePlan(options: SessionOptions): WorkoutPlan? {
        val profile = dao.getProfile() ?: return null
        ensureSeeded()
        val exercises = dao.allExercises().map { it.toInfo() }
        val history = buildHistory(dao.completedSets())
        val personal = PersonalModel.compute(history, dao.allFeedback().map { it.toFeedback() })
        return ProgressionEngine.generate(
            profile.toCoach(),
            exercises,
            history,
            personal,
            options.copy(minutes = profile.sessionMinutes, starting = estimator?.invoke(profile)),
        )
    }

    suspend fun startFromPlan(plan: WorkoutPlan): Long {
        val workoutId = dao.insertWorkout(
            WorkoutEntity(title = plan.title, startedAt = System.currentTimeMillis()),
        )
        val sets = plan.items.flatMapIndexed { order, item ->
            item.sets.mapIndexed { i, s ->
                plannedToEntity(workoutId, item.exercise.id, order, i, s, item.supersetGroup)
            }
        }
        dao.insertSets(sets)
        dao.insertNotes(plan.items.map { CoachNoteEntity(workoutId, it.exercise.id, it.reason) })
        return workoutId
    }

    /** Starts a workout from your own program: your sets and reps, the coach's weights. */
    suspend fun startRoutine(r: com.repwise.app.engine.Routine): Long {
        val workoutId = startEmpty()
        dao.renameWorkout(workoutId, r.name)
        for (item in r.items) {
            val ex = dao.exercise(item.exerciseId) ?: continue
            addExercise(workoutId, item.exerciseId)
            val order = dao.maxOrder(workoutId) ?: continue
            val template = dao.setsForBlock(workoutId, order).minByOrNull { it.setIndex }
            val weight = com.repwise.app.engine.Routines.weightForReps(
                template?.targetWeightKg, template?.targetReps, item.reps,
                com.repwise.app.engine.Units.stepKg(ex.equipType, ex.incrementKg),
            )
            dao.deleteBlock(workoutId, order)
            dao.insertSets((0 until item.sets).map { k ->
                SetEntity(
                    workoutId = workoutId, exerciseId = item.exerciseId, exerciseOrder = order, setIndex = k,
                    weightKg = weight ?: 0.0, reps = item.reps, rir = null, completed = false,
                    targetWeightKg = weight, targetReps = item.reps, targetRir = template?.targetRir ?: 2,
                )
            })
        }
        return workoutId
    }

    // ---- testing tools: sample workouts

    val sampleWorkoutCount: Flow<Int> = dao.sampleWorkoutCount()

    /** Adds `weeks` weeks of finished sample workouts ending yesterday. Returns how many were added. */
    suspend fun addSampleWorkouts(weeks: Int = 8): Int {
        dao.deleteSampleWorkouts()
        val ids = dao.allExercises().filter { !it.isCustom }.associate { com.repwise.app.engine.I18n.english(it.name) to it.id }
        val perWeek = dao.getProfile()?.daysPerWeek ?: 3
        val zone = ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val first = today.minusWeeks(weeks.toLong())
        var added = 0
        var session = 0
        for (w in 0 until weeks) {
            for (k in com.repwise.app.engine.SampleData.dayOffsets(perWeek)) {
                val date = first.plusDays((w * 7 + k).toLong())
                if (!date.isBefore(today)) continue
                val start = date.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
                val lifts = com.repwise.app.engine.SampleData.sessions[session % 3]
                val label = listOf("A", "B", "C")[session % 3]
                session++
                val sets = mutableListOf<Pair<Long, Pair<Int, Double>>>()
                lifts.forEachIndexed { order, lift ->
                    val exId = ids[lift.name] ?: return@forEachIndexed
                    sets += exId to (order to com.repwise.app.engine.SampleData.weight(lift, w))
                }
                if (sets.isEmpty()) continue
                val workoutId = dao.insertWorkout(
                    WorkoutEntity(title = tr("Sample workout {0}", label), startedAt = start, finishedAt = start + 55 * 60_000L, isSample = true),
                )
                dao.insertSets(
                    sets.flatMap { (exId, ow) ->
                        com.repwise.app.engine.SampleData.reps.mapIndexed { i, reps ->
                            SetEntity(
                                workoutId = workoutId, exerciseId = exId, exerciseOrder = ow.first, setIndex = i,
                                weightKg = ow.second, reps = reps, rir = if (i == 2) 1 else 2, completed = true,
                                targetWeightKg = ow.second, targetReps = 8, targetRir = 2,
                            )
                        }
                    },
                )
                added++
            }
        }
        return added
    }

    suspend fun removeSampleWorkouts() = dao.deleteSampleWorkouts()

    suspend fun startEmpty(): Long =
        dao.insertWorkout(WorkoutEntity(title = tr("Workout"), startedAt = System.currentTimeMillis()))

    /** Adds an exercise to a live workout, pre-filled with the coach's prescription. */
    /** What the coach would give you for this exercise next time (exercise page), or null with no profile yet. */
    suspend fun nextFor(exerciseId: Long): PlannedExercise? {
        val ex = dao.exercise(exerciseId) ?: return null
        val profile = dao.getProfile() ?: return null
        val scheme = ProgressionEngine.scheme(profile.goal, profile.experience, ex.isCompound)
        val history = buildHistory(dao.completedSets())
        val personal = PersonalModel.statsFor(
            exerciseId,
            history[exerciseId].orEmpty(),
            dao.allFeedback().map { f -> f.toFeedback() }.filter { f -> f.exerciseId == exerciseId },
        )
        return ProgressionEngine.prescribe(ex.toInfo(), scheme, history[exerciseId].orEmpty(), personal, estimator?.invoke(profile))
    }

    suspend fun addExercise(workoutId: Long, exerciseId: Long) {
        val ex = dao.exercise(exerciseId) ?: return
        val order = (dao.maxOrder(workoutId) ?: -1) + 1
        val profile = dao.getProfile()
        val planned = profile?.let {
            val scheme = ProgressionEngine.scheme(it.goal, it.experience, ex.isCompound)
            val history = buildHistory(dao.completedSets())
            val personal = PersonalModel.statsFor(
                exerciseId,
                history[exerciseId].orEmpty(),
                dao.allFeedback().map { f -> f.toFeedback() }.filter { f -> f.exerciseId == exerciseId },
            )
            ProgressionEngine.prescribe(ex.toInfo(), scheme, history[exerciseId].orEmpty(), personal, estimator?.invoke(it))
        }
        val sets = planned?.sets ?: listOf(PlannedSet(null, 0, 2))
        dao.insertSets(sets.mapIndexed { i, s -> plannedToEntity(workoutId, exerciseId, order, i, s, null) })
        planned?.let { dao.insertNotes(listOf(CoachNoteEntity(workoutId, exerciseId, it.reason))) }
    }

    /**
     * Gym-crowd swap inside a live workout. Unfinished sets move to the new exercise with the
     * load converted (or the coach's own prescription if you've done the new exercise before).
     * Already-completed sets of the old exercise are kept.
     */
    suspend fun swapInWorkout(workoutId: Long, order: Int, newExerciseId: Long) {
        val block = dao.setsForBlock(workoutId, order)
        if (block.isEmpty()) return
        val oldEx = dao.exercise(block.first().exerciseId) ?: return
        val newEx = dao.exercise(newExerciseId) ?: return
        val done = block.filter { it.completed }
        val todo = block.filterNot { it.completed }
        val count = todo.size.coerceAtLeast(1)
        val group = block.first().supersetGroup

        val newOrder = if (done.isEmpty()) {
            dao.deleteBlock(workoutId, order)
            order
        } else {
            todo.forEach { dao.deleteSet(it) }
            (dao.maxOrder(workoutId) ?: order) + 1
        }

        val profile = dao.getProfile()
        val history = buildHistory(dao.completedSets())[newExerciseId].orEmpty()
        val newSets: List<SetEntity>
        val note: String
        if (history.isNotEmpty() && profile != null) {
            val scheme = ProgressionEngine.scheme(profile.goal, profile.experience, newEx.isCompound)
            val p = ProgressionEngine.prescribe(newEx.toInfo(), scheme, history)
            newSets = List(count) { i ->
                plannedToEntity(workoutId, newExerciseId, newOrder, i, p.sets[i.coerceAtMost(p.sets.lastIndex)], group)
            }
            note = tr("Swapped in for {0}. {1}", oldEx.name, p.reason)
        } else if (newEx.toInfo().timed || oldEx.toInfo().timed) {
            // Seconds and reps don't convert: the new exercise starts fresh.
            val scheme = profile?.let { ProgressionEngine.scheme(it.goal, it.experience, newEx.isCompound) } ?: ProgressionEngine.Scheme(8, 12, 3, 2)
            val p = ProgressionEngine.prescribe(newEx.toInfo(), scheme, emptyList())
            newSets = List(count) { i ->
                plannedToEntity(workoutId, newExerciseId, newOrder, i, p.sets[i.coerceAtMost(p.sets.lastIndex)], group)
            }
            note = tr("Swapped in for {0}. {1}", oldEx.name, p.reason)
        } else {
            val ref = todo.firstOrNull() ?: block.last()
            val refWeight = ref.targetWeightKg ?: ref.weightKg.takeIf { it > 0 }
            val converted = SessionPlanner.convertLoad(oldEx.toInfo(), newEx.toInfo(), refWeight)
            val reps = ref.targetReps ?: ref.reps.takeIf { it > 0 } ?: 10
            newSets = List(count) { i ->
                plannedToEntity(workoutId, newExerciseId, newOrder, i, PlannedSet(converted, reps, ref.targetRir ?: 2), group)
            }
            note = when {
                converted == null -> tr("Swapped in for {0}. Pick a weight for {1} reps with ~2 in the tank.", oldEx.name, reps)
                converted == 0.0 -> tr("Swapped in for {0}. Bodyweight: aim for {1} clean reps.", oldEx.name, reps)
                else -> tr("Swapped in for {0}: {1} kg ≈ ", oldEx.name, ProgressionEngine.fmt(refWeight ?: 0.0)) +
                    "${ProgressionEngine.fmt(converted)} kg${if (newEx.equipType == EquipType.DUMBBELL) " per dumbbell" else ""}. " +
                    tr("Rounded down to be safe.")
            }
        }
        dao.insertSets(newSets)
        dao.insertNotes(listOf(CoachNoteEntity(workoutId, newExerciseId, note)))
    }

    suspend fun addSet(workoutId: Long, order: Int) {
        val block = dao.setsForBlock(workoutId, order)
        val last = block.lastOrNull { !it.dropSet } ?: block.lastOrNull() ?: return
        dao.insertSet(last.copy(id = 0, setIndex = block.size, completed = false, rir = null, dropSet = false))
    }

    suspend fun removeLastSet(workoutId: Long, order: Int) {
        val block = dao.setsForBlock(workoutId, order)
        if (block.size > 1) dao.deleteSet(block.last())
    }

    suspend fun removeExercise(workoutId: Long, order: Int) = dao.deleteBlock(workoutId, order)

    /**
     * Supersets the exercise at [order] with the next one in the workout (joining its group if it has one).
     * Returns false when there's no next exercise.
     */
    suspend fun supersetWithNext(workoutId: Long, order: Int): Boolean {
        val all = dao.setsOfWorkout(workoutId)
        val orders = all.map { it.exerciseOrder }.distinct().sorted()
        val next = orders.firstOrNull { it > order } ?: return false
        val mine = all.filter { it.exerciseOrder == order }
        val theirs = all.filter { it.exerciseOrder == next }
        val group = mine.firstOrNull()?.supersetGroup ?: theirs.firstOrNull()?.supersetGroup ?: ((all.mapNotNull { it.supersetGroup }.maxOrNull() ?: 0) + 1)
        (mine + theirs).filter { it.supersetGroup != group }.forEach { dao.updateSet(it.copy(supersetGroup = group)) }
        return true
    }

    /** Takes the exercise out of its superset; a pair left with one exercise becomes normal again. */
    suspend fun leaveSuperset(workoutId: Long, order: Int) {
        val all = dao.setsOfWorkout(workoutId)
        val g = all.firstOrNull { it.exerciseOrder == order }?.supersetGroup ?: return
        all.filter { it.exerciseOrder == order }.forEach { dao.updateSet(it.copy(supersetGroup = null)) }
        val left = all.filter { it.supersetGroup == g && it.exerciseOrder != order }
        if (left.map { it.exerciseOrder }.distinct().size < 2) left.forEach { dao.updateSet(it.copy(supersetGroup = null)) }
    }

    /** Adds a drop right after [after] (or after the last drop of its chain): about 20 % lighter, same reps. */
    suspend fun addDrop(after: SetEntity, increment: Double) {
        val block = dao.setsForBlock(after.workoutId, after.exerciseOrder)
        var at = block.indexOfFirst { it.id == after.id }
        if (at < 0) return
        while (at + 1 < block.size && block[at + 1].dropSet) at++
        val base = block[at]
        val weight = com.repwise.app.engine.RestRules.dropWeight(base.weightKg, increment)
        block.drop(at + 1).forEach { dao.updateSet(it.copy(setIndex = it.setIndex + 1)) }
        dao.insertSet(base.copy(id = 0, setIndex = base.setIndex + 1, weightKg = weight, completed = false, rir = null,
            targetWeightKg = weight, targetReps = base.reps, targetRir = 0, dropSet = true))
    }

    suspend fun updateSet(set: SetEntity) = dao.updateSet(set)

    /** The workout clock starts now (first set logged, or Start tapped). */
    suspend fun startClock(workoutId: Long, at: Long) = dao.setStartedAt(workoutId, at)

    /** Drops unchecked sets; discards the workout entirely if nothing was completed. */
    suspend fun finish(workoutId: Long) {
        dao.deleteIncompleteSets(workoutId)
        if (dao.countSets(workoutId) == 0) {
            dao.deleteWorkout(workoutId)
        } else {
            dao.markFinished(workoutId, System.currentTimeMillis())
        }
    }

    /** Returns the deleted workout's start time (its key for backup and partner sharing). */
    suspend fun deleteWorkout(workoutId: Long): Long? {
        val w = dao.workoutOnce(workoutId)
        w?.let { if (it.finishedAt != null && !it.isSample) com.repwise.app.sync.Tombstones.add(com.repwise.app.engine.BackupMerge.workoutKey(it.startedAt)) }
        dao.deleteWorkout(workoutId)
        return w?.startedAt
    }

    // ---- past workouts (edit after the fact)

    fun workout(id: Long) = dao.workout(id)

    /** Everything about an open workout, to keep for 24 hours after it's deleted. Null when nothing is in it. */
    suspend fun copyForBin(id: Long, program: Boolean, now: Long): DeletedWorkout? {
        val w = dao.workoutOnce(id) ?: return null
        val sets = dao.setsOnce(id)
        return if (sets.isEmpty()) null else DeletedWorkout(now, w, sets, dao.notesOnce(id), program)
    }

    /** Puts a deleted workout back as the open one (never over another open workout). Its new id, or null. */
    suspend fun restore(d: DeletedWorkout, now: Long): Long? =
        if (dao.openWorkouts() > 0) null else runCatching { dao.insertFullWorkout(d.restored(now), d.sets, d.notes) }.getOrNull()
    suspend fun deleteSet(set: SetEntity) = dao.deleteSet(set)

    /** Puts a deleted set back (Undo). */
    suspend fun restoreSet(set: SetEntity) { dao.insertSet(set) }

    /**
     * Moves a set to another exercise already in the same workout (fixes "logged it under the wrong
     * exercise"). Weight, reps, effort and done state are kept; it becomes the last set of that exercise.
     */
    suspend fun moveSet(set: SetEntity, targetOrder: Int) {
        if (targetOrder == set.exerciseOrder) return
        val target = dao.setsForBlock(set.workoutId, targetOrder)
        val first = target.firstOrNull() ?: return
        dao.updateSet(
            set.copy(
                exerciseId = first.exerciseId,
                exerciseOrder = targetOrder,
                setIndex = (target.maxOfOrNull { it.setIndex } ?: -1) + 1,
                supersetGroup = first.supersetGroup,
                targetWeightKg = null, targetReps = null, targetRir = null,
            ),
        )
    }

    /** Moves a set to an exercise that isn't in the workout yet (it's added at the end). */
    suspend fun moveSetToNewExercise(set: SetEntity, exerciseId: Long) {
        if (dao.exercise(exerciseId) == null) return
        val order = (dao.maxOrder(set.workoutId) ?: -1) + 1
        dao.updateSet(
            set.copy(
                exerciseId = exerciseId, exerciseOrder = order, setIndex = 0, supersetGroup = null,
                targetWeightKg = null, targetReps = null, targetRir = null,
            ),
        )
    }
    suspend fun renameWorkout(id: Long, title: String) = dao.renameWorkout(id, title.trim().ifEmpty { tr("Workout") })

    // ---- custom exercises

    sealed interface CustomResult {
        data class Added(val id: Long) : CustomResult
        data class Error(val message: String) : CustomResult
    }

    suspend fun addCustomExercise(name: String, muscle: Muscle, equip: EquipType, compound: Boolean): CustomResult {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        if (clean.length < 3) return CustomResult.Error(tr("Give it a name of at least 3 letters."))
        if (clean.length > 40) return CustomResult.Error(tr("Keep the name under 40 characters."))
        if (dao.countByName(clean) > 0) return CustomResult.Error(tr("You already have an exercise called \"{0}\".", clean))
        val inc = when (equip) {
            EquipType.DUMBBELL -> 2.0
            EquipType.BODYWEIGHT -> 2.5
            else -> if (compound) 2.5 else 1.25
        }
        val id = dao.insertExercise(ExerciseEntity(name = clean, muscle = muscle, equipType = equip, isCompound = compound, incrementKg = inc, isCustom = true))
        return CustomResult.Added(id)
    }

    // ---- export

    /** Every logged set as CSV rows, oldest first. */
    suspend fun csvRows(): List<CsvExport.Row> {
        val names = dao.allExercises().associate { it.id to it.name }
        val zone = ZoneId.systemDefault()
        val titles = mutableMapOf<Long, String>()
        return dao.completedSets()
            .sortedWith(compareBy({ it.startedAt }, { it.set.exerciseOrder }, { it.set.setIndex }))
            .map { r ->
                CsvExport.Row(
                    dateIso = Instant.ofEpochMilli(r.startedAt).atZone(zone).toLocalDate().toString(),
                    workout = titles.getOrPut(r.set.workoutId) { dao.workoutTitle(r.set.workoutId) ?: tr("Workout") },
                    exercise = names[r.set.exerciseId] ?: tr("Exercise"),
                    setNumber = r.set.setIndex + 1,
                    weightKg = r.set.weightKg,
                    reps = r.set.reps,
                    rir = r.set.rir,
                    startedAt = Instant.ofEpochMilli(r.startedAt).atZone(zone).toLocalDateTime().withNano(0).toString(),
                )
            }
    }

    /** Removes every piece of personal data Ironcue stores (keeps only the built-in exercise list). */
    suspend fun deleteAllPersonalData() {
        dao.deleteAllSets()
        dao.deleteAllNotes()
        dao.deleteAllWorkouts()
        dao.deleteAllFeedback()
        dao.deleteProfile()
        dao.deleteCustomExercises()
        dao.deleteAllBody()
    }

    // ---- body log
    val bodyLog: Flow<List<com.repwise.app.engine.BodyEntry>> = dao.bodyLog().map { rows: List<BodyLogEntity> ->
        rows.mapNotNull { r ->
            runCatching { com.repwise.app.engine.BodyMetric.valueOf(r.metric) }.getOrNull()
                ?.let { com.repwise.app.engine.BodyEntry(r.id, it, r.value, r.takenAt) }
        }
    }

    /** Logs a value; a new bodyweight also updates the profile so starting-weight estimates stay current. */
    suspend fun addBody(metric: com.repwise.app.engine.BodyMetric, value: Double, takenAt: Long): Long {
        val id = dao.insertBody(BodyLogEntity(metric = metric.name, value = value, takenAt = takenAt))
        if (metric == com.repwise.app.engine.BodyMetric.WEIGHT) {
            val latest = dao.bodyLogOnce().filter { it.metric == metric.name }.maxByOrNull { it.takenAt }
            if (latest?.id == id) dao.getProfile()?.let { dao.upsertProfile(it.copy(bodyweightKg = value)) }
        }
        return id
    }

    suspend fun deleteBody(id: Long) {
        dao.bodyOnce(id)?.let { com.repwise.app.sync.Tombstones.add(com.repwise.app.engine.BackupMerge.bodyKey(com.repwise.app.engine.BBody(it.metric, it.value, it.takenAt))) }
        dao.deleteBody(id)
    }

    private fun plannedToEntity(
        workoutId: Long,
        exerciseId: Long,
        order: Int,
        index: Int,
        s: PlannedSet,
        supersetGroup: Int?,
    ) = SetEntity(
        workoutId = workoutId,
        exerciseId = exerciseId,
        exerciseOrder = order,
        setIndex = index,
        weightKg = s.weightKg ?: 0.0,
        reps = s.reps,
        rir = null,
        completed = false,
        targetWeightKg = s.weightKg,
        targetReps = s.reps.takeIf { it > 0 },
        targetRir = s.rir,
        supersetGroup = supersetGroup,
    )

    companion object {
        fun toLogged(rows: List<SetWithDate>): List<LoggedSet> =
            rows.map { LoggedSet(it.set.exerciseId, it.set.workoutId, it.set.weightKg, it.set.reps, it.set.rir, it.startedAt) }

        fun buildHistory(rows: List<SetWithDate>): Map<Long, List<ExerciseSession>> =
            rows.groupBy { it.set.exerciseId }.mapValues { (exerciseId, list) ->
                list.groupBy { it.set.workoutId }.map { (_, sets) ->
                    ExerciseSession(
                        exerciseId = exerciseId,
                        timestamp = sets.first().startedAt,
                        sets = sets.map {
                            SetLog(it.set.weightKg, it.set.reps, it.set.rir, it.set.targetReps, it.set.targetRir)
                        },
                    )
                }.sortedByDescending { it.timestamp }
            }
    }
}
