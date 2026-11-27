package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMergeTest {
    private val bench = BExercise("Bench press", "CHEST", "BARBELL", true, 2.5, false)
    private val myCurl = BExercise("My curl", "BICEPS", "CABLE", false, 2.5, true)
    private fun w(t: Long, ex: String = "Bench press") = BWorkout(t, t + 3_600_000, "Push", listOf(BSet(ex, 0, 0, 60.0, 8, 2, true)))
    private fun backup(
        workouts: List<BWorkout> = emptyList(), deleted: Set<String> = emptySet(), exercises: List<BExercise> = listOf(bench),
        profile: BProfile? = null, body: List<BBody> = emptyList(), routines: List<BRoutine> = emptyList(),
        feedback: List<BFeedback> = emptyList(),
    ) = Backup(0, "android", profile, exercises, workouts, body, feedback, routines, deleted)
    private val profile = BProfile("STRENGTH", "BEGINNER", 3, "FULL_GYM", 70.0, null, false, null, null, "Sam", 1L)

    @Test fun freshPhoneRestoresEverything() {
        val remote = backup(listOf(w(1), w(2)), profile = profile, body = listOf(BBody("WEIGHT", 70.0, 5)))
        val p = BackupMerge.plan(backup(), remote)
        assertEquals(listOf(1L, 2L), p.addWorkouts.map { it.startedAt })
        assertEquals(profile, p.profile)
        assertEquals(1, p.addBody.size)
    }

    @Test fun existingWorkoutsAreNotDuplicatedOrOverwritten() {
        val p = BackupMerge.plan(backup(listOf(w(1))), backup(listOf(w(1).copy(title = "Other"), w(2))))
        assertEquals(listOf(2L), p.addWorkouts.map { it.startedAt })
    }

    @Test fun localProfileWins() {
        assertNull(BackupMerge.plan(backup(profile = profile), backup(profile = profile.copy(displayName = "X"))).profile)
    }

    @Test fun deletionOnOtherPhoneIsApplied() {
        val p = BackupMerge.plan(backup(listOf(w(1), w(2))), backup(listOf(w(2)), deleted = setOf("w:1")))
        assertEquals(listOf(1L), p.deleteWorkouts)
        assertTrue(p.addWorkouts.isEmpty())
        assertTrue("w:1" in p.tombstones)
    }

    @Test fun deletedHereDoesNotComeBack() {
        val p = BackupMerge.plan(backup(listOf(w(2)), deleted = setOf("w:1")), backup(listOf(w(1), w(2))))
        assertTrue(p.addWorkouts.isEmpty())
        assertTrue(p.deleteWorkouts.isEmpty())
    }

    @Test fun customExercisesComeAlong() {
        val remote = backup(listOf(w(3, "My curl")), exercises = listOf(bench, myCurl))
        val p = BackupMerge.plan(backup(), remote)
        assertEquals(listOf("My curl"), p.addExercises.map { it.name })
        // Already in the library (any case): not added again
        assertTrue(BackupMerge.plan(backup(exercises = listOf(bench, myCurl.copy(name = "MY CURL"))), remote).addExercises.isEmpty())
    }

    @Test fun bodyRoutinesFeedback() {
        val b1 = BBody("WEIGHT", 70.0, 10); val b2 = BBody("WEIGHT", 71.0, 20)
        val r1 = BRoutine(100, "A", listOf(BRoutineItem("Bench press", 3, 8))); val r2 = BRoutine(200, "B", emptyList())
        val f = BFeedback("Bench press", "TOO_HEAVY", 5)
        val p = BackupMerge.plan(
            backup(body = listOf(b1), routines = listOf(r1)),
            backup(body = listOf(b1, b2), routines = listOf(r2), feedback = listOf(f, f), deleted = setOf("b:WEIGHT:10", "r:100")),
        )
        assertEquals(listOf(b2), p.addBody)
        assertEquals(listOf(b1), p.deleteBody)
        assertEquals(listOf(r2), p.addRoutines)
        assertEquals(listOf(100L), p.deleteRoutines)
        assertEquals(1, p.addFeedback.size)
    }

    @Test fun sameDataIsEmptyPlan() {
        val b = backup(listOf(w(1)), profile = profile)
        assertTrue(BackupMerge.plan(b, b).isEmpty)
    }

    @Test fun tombstonesAreCapped() {
        val many = (1..6000L).map { "w:$it" }.toSet()
        val t = BackupMerge.trimTombstones(many)
        assertEquals(Backup.MAX_TOMBSTONES, t.size)
        assertTrue("w:6000" in t && "w:1" !in t)
    }
}
