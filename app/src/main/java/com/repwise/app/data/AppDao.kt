package com.repwise.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // ---- exercises
    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun exerciseCount(): Int

    @Insert
    suspend fun insertExercises(list: List<ExerciseEntity>)

    @Query("SELECT * FROM exercises ORDER BY name")
    fun exercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises")
    suspend fun allExercises(): List<ExerciseEntity>

    @Insert
    suspend fun insertExercise(e: ExerciseEntity): Long

    @Query("SELECT COUNT(*) FROM exercises WHERE LOWER(name) = LOWER(:name)")
    suspend fun countByName(name: String): Int

    @Query("DELETE FROM exercises WHERE isCustom = 1")
    suspend fun deleteCustomExercises()

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun workout(id: Long): Flow<WorkoutEntity?>

    @Query("SELECT title FROM workouts WHERE id = :id")
    suspend fun workoutTitle(id: Long): String?

    @Query("UPDATE workouts SET title = :title WHERE id = :id")
    suspend fun renameWorkout(id: Long, title: String)

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun exercise(id: Long): ExerciseEntity?

    // ---- profile
    @Query("SELECT * FROM profile WHERE id = 1")
    fun profile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun getProfile(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(p: ProfileEntity)

    // ---- workouts
    @Insert
    suspend fun insertWorkout(w: WorkoutEntity): Long

    @Query("SELECT * FROM workouts WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun activeWorkout(): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workouts WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC")
    fun finishedWorkouts(): Flow<List<WorkoutEntity>>

    @Query("UPDATE workouts SET finishedAt = :ts WHERE id = :id")
    suspend fun markFinished(id: Long, ts: Long)

    @Query("UPDATE workouts SET startedAt = :ts WHERE id = :id AND finishedAt IS NULL")
    suspend fun setStartedAt(id: Long, ts: Long)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: Long)

    @Query("SELECT COUNT(*) FROM workouts WHERE isSample = 1")
    fun sampleWorkoutCount(): Flow<Int>

    /** Sets and coach notes go with them (foreign keys cascade). */
    @Query("DELETE FROM workouts WHERE isSample = 1")
    suspend fun deleteSampleWorkouts()

    // ---- sets
    @Insert
    suspend fun insertSets(sets: List<SetEntity>)

    @Insert
    suspend fun insertSet(set: SetEntity): Long

    @Update
    suspend fun updateSet(set: SetEntity)

    @Delete
    suspend fun deleteSet(set: SetEntity)

    @Query("SELECT * FROM sets WHERE workoutId = :workoutId ORDER BY exerciseOrder, setIndex")
    fun setsForWorkout(workoutId: Long): Flow<List<SetEntity>>

    @Query("SELECT * FROM sets WHERE workoutId = :workoutId AND exerciseOrder = :order ORDER BY setIndex")
    suspend fun setsForBlock(workoutId: Long, order: Int): List<SetEntity>

    @Query("SELECT * FROM sets WHERE workoutId = :workoutId ORDER BY exerciseOrder, setIndex")
    suspend fun setsOfWorkout(workoutId: Long): List<SetEntity>

    @Query("SELECT MAX(exerciseOrder) FROM sets WHERE workoutId = :workoutId")
    suspend fun maxOrder(workoutId: Long): Int?

    @Query("DELETE FROM sets WHERE workoutId = :workoutId AND exerciseOrder = :order")
    suspend fun deleteBlock(workoutId: Long, order: Int)

    @Query("DELETE FROM sets WHERE workoutId = :workoutId AND completed = 0")
    suspend fun deleteIncompleteSets(workoutId: Long)

    @Query("SELECT COUNT(*) FROM sets WHERE workoutId = :workoutId")
    suspend fun countSets(workoutId: Long): Int

    @Query(
        """
        SELECT sets.*, workouts.startedAt AS startedAt FROM sets
        INNER JOIN workouts ON sets.workoutId = workouts.id
        WHERE workouts.finishedAt IS NOT NULL AND sets.completed = 1 AND sets.dropSet = 0
        ORDER BY workouts.startedAt DESC, sets.exerciseOrder, sets.setIndex
        """,
    )
    fun completedSetsFlow(): Flow<List<SetWithDate>>

    @Query(
        """
        SELECT sets.*, workouts.startedAt AS startedAt FROM sets
        INNER JOIN workouts ON sets.workoutId = workouts.id
        WHERE workouts.finishedAt IS NOT NULL AND sets.completed = 1 AND sets.dropSet = 0
        ORDER BY workouts.startedAt DESC, sets.exerciseOrder, sets.setIndex
        """,
    )
    suspend fun completedSets(): List<SetWithDate>

    // ---- coach notes
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(notes: List<CoachNoteEntity>)

    @Query("SELECT * FROM coach_notes WHERE workoutId = :workoutId")
    fun notesForWorkout(workoutId: Long): Flow<List<CoachNoteEntity>>

    @Query("SELECT * FROM coach_notes WHERE workoutId = :workoutId AND exerciseId = :exerciseId")
    suspend fun note(workoutId: Long, exerciseId: Long): CoachNoteEntity?

    // ---- backup (sync/BackupManager)
    @Query("SELECT * FROM workouts WHERE finishedAt IS NOT NULL AND isSample = 0 ORDER BY startedAt")
    suspend fun finishedWorkoutsOnce(): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun workoutOnce(id: Long): WorkoutEntity?

    @Query("SELECT * FROM workouts WHERE startedAt = :startedAt")
    suspend fun workoutsStartedAt(startedAt: Long): List<WorkoutEntity>

    @Query("SELECT * FROM sets WHERE workoutId = :workoutId ORDER BY exerciseOrder, setIndex")
    suspend fun setsOnce(workoutId: Long): List<SetEntity>

    @Query("SELECT * FROM coach_notes WHERE workoutId = :workoutId")
    suspend fun notesOnce(workoutId: Long): List<CoachNoteEntity>

    @Query("SELECT * FROM body_log WHERE id = :id")
    suspend fun bodyOnce(id: Long): BodyLogEntity?

    @Query("DELETE FROM body_log WHERE metric = :metric AND takenAt = :takenAt")
    suspend fun deleteBodyAt(metric: String, takenAt: Long)

    /** A restored workout with its sets and coach notes, all or nothing. */
    @Transaction
    suspend fun insertFullWorkout(w: WorkoutEntity, sets: List<SetEntity>, notes: List<CoachNoteEntity>): Long {
        val id = insertWorkout(w)
        insertSets(sets.map { it.copy(id = 0, workoutId = id) })
        if (notes.isNotEmpty()) insertNotes(notes.map { it.copy(workoutId = id) })
        return id
    }

    // ---- joining your own exercise with one of ours
    @Query("SELECT COUNT(*) FROM workouts WHERE finishedAt IS NULL")
    suspend fun openWorkouts(): Int

    @Query("SELECT id FROM sets WHERE exerciseId = :exerciseId")
    suspend fun setIdsOf(exerciseId: Long): List<Long>

    @Query("SELECT COUNT(*) FROM sets WHERE exerciseId = :exerciseId AND completed = 1")
    suspend fun doneSetsOf(exerciseId: Long): Int

    @Query("SELECT workoutId FROM coach_notes WHERE exerciseId = :from AND workoutId NOT IN (SELECT workoutId FROM coach_notes WHERE exerciseId = :to)")
    suspend fun noteWorkoutsToMove(from: Long, to: Long): List<Long>

    @Query("SELECT id FROM feedback WHERE exerciseId = :exerciseId")
    suspend fun feedbackIdsOf(exerciseId: Long): List<Long>

    @Query("UPDATE sets SET exerciseId = :to WHERE exerciseId = :from AND id IN (:ids)")
    suspend fun moveSets(from: Long, to: Long, ids: List<Long>)

    @Query("UPDATE OR IGNORE coach_notes SET exerciseId = :to WHERE exerciseId = :from AND workoutId IN (:workouts)")
    suspend fun moveNotes(from: Long, to: Long, workouts: List<Long>)

    @Query("UPDATE feedback SET exerciseId = :to WHERE exerciseId = :from AND id IN (:ids)")
    suspend fun moveFeedback(from: Long, to: Long, ids: List<Long>)

    @Query("DELETE FROM exercises WHERE id = :id AND isCustom = 1")
    suspend fun deleteCustomExercise(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun putBackExercise(e: ExerciseEntity): Long

    /** Everything logged with your exercises moves to ours in one go, or nothing does. */
    @Transaction
    suspend fun join(list: List<JoinedExercise>) = list.forEach { j ->
        j.setIds.chunked(500).forEach { moveSets(j.mine.id, j.ours, it) }
        j.noteWorkouts.chunked(500).forEach { moveNotes(j.mine.id, j.ours, it) }
        j.feedbackIds.chunked(500).forEach { moveFeedback(j.mine.id, j.ours, it) }
        deleteCustomExercise(j.mine.id)
    }

    @Transaction
    suspend fun undoJoin(list: List<JoinedExercise>) = list.asReversed().forEach { j ->
        putBackExercise(j.mine)
        j.setIds.chunked(500).forEach { moveSets(j.ours, j.mine.id, it) }
        j.noteWorkouts.chunked(500).forEach { moveNotes(j.ours, j.mine.id, it) }
        j.feedbackIds.chunked(500).forEach { moveFeedback(j.ours, j.mine.id, it) }
    }

    // ---- delete everything (Account → Delete account and all data). Exercise library is kept.
    @Query("DELETE FROM workouts")
    suspend fun deleteAllWorkouts() // sets + coach notes cascade

    @Query("DELETE FROM sets")
    suspend fun deleteAllSets()

    @Query("DELETE FROM coach_notes")
    suspend fun deleteAllNotes()

    @Query("DELETE FROM feedback")
    suspend fun deleteAllFeedback()

    @Query("DELETE FROM profile")
    suspend fun deleteProfile()

    // ---- feedback
    @Insert
    suspend fun insertFeedback(f: FeedbackEntity)

    @Insert
    suspend fun insertFeedbackReturningId(f: FeedbackEntity): Long

    @Query("DELETE FROM feedback WHERE id = :id")
    suspend fun deleteFeedback(id: Long)

    @Query("SELECT * FROM feedback ORDER BY createdAt DESC")
    fun feedback(): Flow<List<FeedbackEntity>>

    @Query("SELECT * FROM feedback ORDER BY createdAt DESC")
    suspend fun allFeedback(): List<FeedbackEntity>

    // ---- body log
    @Query("SELECT * FROM body_log ORDER BY takenAt")
    fun bodyLog(): kotlinx.coroutines.flow.Flow<List<BodyLogEntity>>

    @Query("SELECT * FROM body_log ORDER BY takenAt")
    suspend fun bodyLogOnce(): List<BodyLogEntity>

    @Insert
    suspend fun insertBody(e: BodyLogEntity): Long

    @Query("DELETE FROM body_log WHERE id = :id")
    suspend fun deleteBody(id: Long)

    @Query("DELETE FROM body_log")
    suspend fun deleteAllBody()
}
