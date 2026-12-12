package com.repwise.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostRestoreTest {
    @Test fun parsesTheBestSet() {
        assertEquals(PostRestore.Best(49.9, 10), PostRestore.parseBest("49.9 kg × 10"))
        assertEquals(PostRestore.Best(0.0, 12), PostRestore.parseBest("12 reps"))
        assertEquals(PostRestore.Best(0.0, 45), PostRestore.parseBest("45 s"))
        assertTrue("empty", PostRestore.parseBest("") == null)
        assertTrue("junk", PostRestore.parseBest("lots") == null)
        assertTrue("negative", PostRestore.parseBest("-5 kg × 10") == null)
        assertTrue("huge", PostRestore.parseBest("5000 kg × 10") == null)
    }

    @Test fun rebuildsOnlyMissingWorkouts() {
        val a = PostRestore.PostWorkout(1_796_000_000_000, 48, "Push", listOf(
            PostRestore.PostExercise("Barbell Bench Press", 3, 8, "49.9 kg × 10"),
            PostRestore.PostExercise("Plank", 2, null, "45 s"),
            PostRestore.PostExercise("Broken", 2, 10, "??"),
        ))
        val b = PostRestore.PostWorkout(1_796_086_400_000, 36, "Pull", listOf(PostRestore.PostExercise("Lat Pulldown", 2, 12, "45.4 kg × 11")))
        assertEquals(listOf(b), PostRestore.missing(listOf(a, b, a), setOf(a.startedAt)))
        val p = PostRestore.toImport(listOf(a, b))
        assertEquals(2, p.workouts.size)
        val push = p.workouts[0]
        assertEquals(a.startedAt + 48 * 60_000L, push.finishedAt)
        assertEquals(listOf(10, 8, 8), push.sets.filter { it.exercise == "Barbell Bench Press" }.map { it.reps })
        assertTrue("same weight", push.sets.filter { it.exercise == "Barbell Bench Press" }.all { it.weight == 49.9 })
        assertEquals(2, push.sets.count { it.exercise == "Plank" })
        assertEquals(5, push.sets.size)
        assertEquals(listOf("Barbell Bench Press", "Plank", "Lat Pulldown"), p.exercises)
        assertEquals("Barbell Bench Press", PostRestore.mapping(p)["Barbell Bench Press"])
    }
}
