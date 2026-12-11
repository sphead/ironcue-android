package com.repwise.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.repwise.app.engine.CoachProfile
import com.repwise.app.engine.ExerciseCatalog
import com.repwise.app.engine.I18n
import com.repwise.app.engine.tr
import com.repwise.app.engine.ExerciseInfo
import com.repwise.app.engine.Feedback
import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.FeedbackKind
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscle: Muscle,
    val equipType: EquipType,
    val isCompound: Boolean,
    val incrementKg: Double,
    /** Created by the user ("Create your own exercise"). */
    @ColumnInfo(defaultValue = "0") val isCustom: Boolean = false,
) {
    /** Name in the phone's language (your own exercises keep the name you gave them). */
    val displayName: String get() = if (isCustom) name else tr(I18n.english(name))

    /** Same exercise with its name translated, for the UI. */
    fun localized(): ExerciseEntity = if (isCustom) this else copy(name = displayName)

    fun toInfo(): ExerciseInfo {
        val english = if (isCustom) name else I18n.english(name)
        val meta = ExerciseCatalog.lookup(english, muscle)
        return ExerciseInfo(
            id, displayName, muscle, equipType, isCompound, incrementKg,
            pattern = meta.pattern,
            loadFactor = meta.loadFactor,
            stress = meta.stress,
            gear = if (isCustom) com.repwise.app.model.Gear.of(equipType) else ExerciseCatalog.gear(english, equipType),
            timed = !isCustom && ExerciseCatalog.isTimed(english),
            extra = !isCustom && ExerciseCatalog.isExtra(english),
            repsOnly = !isCustom && ExerciseCatalog.isRepsOnly(english, equipType, ExerciseCatalog.gear(english, equipType)),
        )
    }
}

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    /** Made by "Add sample workouts" (test builds); removed in one go, never mixed with real workouts. */
    @ColumnInfo(defaultValue = "0") val isSample: Boolean = false,
)

@Entity(
    tableName = "sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutId"), Index("exerciseId")],
)
data class SetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: Long,
    /** Position of the exercise inside the workout. */
    val exerciseOrder: Int,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val rir: Int?,
    val completed: Boolean,
    // What the coach prescribed (null for sets the user added freely)
    val targetWeightKg: Double? = null,
    val targetReps: Int? = null,
    val targetRir: Int? = null,
    /** Sets of exercises sharing a group number are done as a superset. (added in DB v2) */
    val supersetGroup: Int? = null,
    /** A drop set: done right after the set before it, lighter, with no rest. Counted with it, not on its own. (DB v9) */
    @ColumnInfo(defaultValue = "0") val dropSet: Boolean = false,
)

@Entity(
    tableName = "coach_notes",
    primaryKeys = ["workoutId", "exerciseId"],
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workoutId")],
)
data class CoachNoteEntity(
    val workoutId: Long,
    val exerciseId: Long,
    val text: String,
)

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val goal: Goal,
    val experience: Experience,
    val daysPerWeek: Int,
    val equipment: Equipment,
    val bodyweightKg: Double?,
    /** Preferred session length in minutes, null = no limit. (added in DB v2) */
    val sessionMinutes: Int? = null,
    /** Show and enter weights in pounds. Stored weights stay in kg. (added in DB v3) */
    @ColumnInfo(defaultValue = "0") val useLbs: Boolean = false,
    /** Optional, for starting-weight estimates: "M", "F", or null. (added in DB v3) */
    val sex: String? = null,
    /** Optional, for starting-weight estimates. (added in DB v3) */
    val age: Int? = null,
    /** What the app calls you. (added in DB v4) */
    val displayName: String? = null,
    /** When this profile was first created (shown as "Member since"). (added in DB v4) */
    val createdAt: Long? = null,
) {
    fun toCoach() = CoachProfile(goal, experience, daysPerWeek, equipment)
}

/** A completed set joined with the start time of its workout. */
data class SetWithDate(
    @Embedded val set: SetEntity,
    @ColumnInfo(name = "startedAt") val startedAt: Long,
)


@Entity(tableName = "feedback")
data class FeedbackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: Long,
    val kind: FeedbackKind,
    val createdAt: Long,
) {
    fun toFeedback() = Feedback(exerciseId, kind, createdAt)
}

/** Body log: bodyweight (kg), body fat (%) or a measurement (cm). [metric] is a BodyMetric name. */
@Entity(tableName = "body_log")
data class BodyLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val metric: String,
    val value: Double,
    val takenAt: Long,
)
