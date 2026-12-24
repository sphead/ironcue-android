package com.repwise.app.engine

import com.repwise.app.model.Muscle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class CsvImportTest {
    private val utc = ZoneId.of("UTC")

    // One row per set, like the common workout-app export (kg column, warm-ups, RPE, quoted fields).
    private val appA = """
"title","start_time","end_time","description","exercise_title","superset_id","exercise_notes","set_index","set_type","weight_kg","reps","distance_km","duration_seconds","rpe"
"Push Day","26 Nov 2026, 18:05","26 Nov 2026, 19:10","","Bench Press (Barbell)",,"",0,"warmup",40,10,,,
"Push Day","26 Nov 2026, 18:05","26 Nov 2026, 19:10","","Bench Press (Barbell)",,"",1,"normal",80,8,,,8
"Push Day","26 Nov 2026, 18:05","26 Nov 2026, 19:10","","Bench Press (Barbell)",,"",2,"normal",80,7,,,9
"Push Day","26 Nov 2026, 18:05","26 Nov 2026, 19:10","","Lateral Raise (Dumbbell)",,"",0,"normal",10,15,,,
"Push Day","26 Nov 2026, 18:05","26 Nov 2026, 19:10","","Landmine Press, Kneeling",,"",0,"normal",25,10,,,
"Run","27 Nov 2026, 07:00","27 Nov 2026, 07:30","","Running",,"",0,"normal",,,5,1800,
"Legs","28 Nov 2026, 18:00","28 Nov 2026, 19:00","","Squat (Barbell)",,"",0,"normal",100,5,,,
""".trimIndent()

    // Semicolon file in lb without a unit column, set order W for warm-ups, duration text.
    private val appB = """
Date;Workout Name;Duration;Exercise Name;Set Order;Weight;Reps;Distance;Seconds;Notes;Workout Notes;RPE
2026-11-20 17:30:00;Evening;1h 5m;Deadlift (Barbell);W;135;5;0;0;;;
2026-11-20 17:30:00;Evening;1h 5m;Deadlift (Barbell);1;315;5;0;0;;;
2026-11-20 17:30:00;Evening;1h 5m;Lat Pulldown (Cable);1;120;10;0;0;;;
2026-11-20 17:30:00;Evening;1h 5m;Bicep Curl (Dumbbell);1;30;12;0;0;;;
""".trimIndent()

    @Test fun readsOneRowPerSetWithKg() {
        val p = CsvImport.parse(appA, utc)
        assertEquals(CsvImport.Source.APP_A, p.source)
        assertEquals(false, p.lbs)
        assertEquals(2, p.workouts.size)   // the run has no reps
        val push = p.workouts[0]
        assertEquals("Push Day", push.title)
        assertEquals(4, push.sets.size)    // warm-up skipped
        assertEquals(65 * 60_000L, push.finishedAt!! - push.startedAt)
        assertEquals(2, push.sets[0].rir)  // RPE 8
        assertEquals("Landmine Press, Kneeling", push.sets[3].exercise)
        assertEquals("Bench Press (Barbell)", p.exercises.first())
    }

    @Test fun readsSemicolonFileWithoutUnits() {
        val p = CsvImport.parse(appB, utc)
        assertEquals(CsvImport.Source.APP_B, p.source)
        assertNull(p.lbs)
        assertEquals(1, p.workouts.size)
        assertEquals(3, p.workouts[0].sets.size)
        assertEquals(65 * 60_000L, p.workouts[0].finishedAt!! - p.workouts[0].startedAt)
        val b = CsvImport.toBackup(p, p.exercises.associateWith { CsvImport.match(it) }, lbs = true, now = 0)
        // Deadlift is now in the built-in library, so no custom exercise is created for it.
        val dl = b.workouts[0].sets.first { it.exercise == "Barbell Deadlift" }
        assertEquals(142.88, dl.weightKg, 0.01)
        assertTrue(b.exercises.isEmpty())
        assertTrue(b.workouts[0].sets.any { it.exercise == "Lat Pulldown" })
        assertTrue(b.workouts[0].sets.any { it.exercise == "Dumbbell Curl" })
    }

    @Test fun matchesCommonNames() {
        val cases = mapOf(
            "Bench Press (Barbell)" to "Barbell Bench Press",
            "Bench Press (Dumbbell)" to "Dumbbell Bench Press",
            "Incline Bench Press (Dumbbell)" to "Incline Dumbbell Press",
            "Squat (Barbell)" to "Back Squat",
            "Leg Press (Machine)" to "Leg Press",
            "Lat Pulldown (Cable)" to "Lat Pulldown",
            "Seated Cable Row - V Grip (Cable)" to "Seated Cable Row",
            "Bent Over Row (Barbell)" to "Barbell Row",
            "Overhead Press (Barbell)" to "Overhead Press",
            "Shoulder Press (Dumbbell)" to "Seated Dumbbell Shoulder Press",
            "Lateral Raise (Cable)" to "Cable Lateral Raise",
            "Bicep Curl (Barbell)" to "Barbell Curl",
            "Hammer Curl (Dumbbell)" to "Hammer Curl",
            "Triceps Rope Pushdown" to "Cable Pushdown",
            "Romanian Deadlift (Dumbbell)" to "Dumbbell Romanian Deadlift",
            "Romanian Deadlift (Barbell)" to "Romanian Deadlift",
            "Hip Thrust (Barbell)" to "Barbell Hip Thrust",
            "Lying Leg Curl (Machine)" to "Lying Leg Curl",
            "Seated Leg Curl (Machine)" to "Seated Leg Curl",
            "Leg Extension (Machine)" to "Leg Extension",
            "Pull Up" to "Pull-Up",
            "Chin Up" to "Chin-Up",
            "Push Up" to "Push-Up",
            "Triceps Dip" to "Dips",
            "Chest Fly (Dumbbell)" to "Dumbbell Fly",
            "Cable Fly Crossovers" to "Cable Fly",
            "Face Pull" to "Face Pull",
            "Bulgarian Split Squat" to "Bulgarian Split Squat",
            "Goblet Squat" to "Goblet Squat",
            "Dumbbell Row" to "One-Arm Dumbbell Row",
            "Hanging Knee Raise" to "Hanging Knee Raise",
            "Hanging Leg Raise" to "Hanging Leg Raise",
            "Deadlift (Barbell)" to "Barbell Deadlift",
            "Front Squat (Barbell)" to "Front Squat",
            "Seated Calf Raise (Machine)" to "Seated Calf Raise",
            "Plank" to "Plank",
            "Glute Kickback (Cable)" to "Cable Kickback",
            "Barbell Bench Press" to "Barbell Bench Press",
            "Decline Bench Press (Barbell)" to "Decline Barbell Bench Press",
            "Decline Bench Press (Dumbbell)" to "Decline Bench Press",
            "Arnold Press (Dumbbell)" to "Arnold Press",
            "Incline Bench Press (Barbell)" to "Incline Barbell Bench Press",
            "Lunge (Dumbbell)" to "Dumbbell Lunge",
            "Chest Fly (Machine)" to "Machine Chest Fly",
            "Band Pullaparts" to "Band Pull Apart",
            "Rear Delt Reverse Fly (Dumbbell)" to "Rear Delt Fly",
            "Chest Dip" to "Chest Dips",
            "Reverse Curl (Barbell)" to "Reverse Curl",
            "EZ Bar Biceps Curl" to "EZ-Bar Curl",
            "Bench Press - Close Grip (Barbell)" to "Close-Grip Bench Press",
            "Straight Arm Lat Pulldown (Cable)" to "Straight-Arm Pulldown",
            "Bench Press (Smith Machine)" to "Smith Machine Bench Press",
            "Squat (Smith Machine)" to "Smith Machine Squat",
            "Deadlift (Trap bar)" to "Hex Bar Deadlift",
            "Butterfly (Pec Deck)" to "Pec Deck",
            "Skullcrusher (Barbell)" to "Skull Crusher",
            "Crunch" to "Crunches",
            "Sit Up" to "Sit-Ups",
            "V Up" to "V Ups",
            "Step Up" to "Step Ups",
            "Bench Dip" to "Bench Dips",
            "Farmers Walk" to "Dumbbell Farmer's Walk",
            "Triceps Kickback (Dumbbell)" to "Dumbbell Tricep Kickback",
            "Lateral Lunge" to "Side Lunge",
            "Ab Scissors" to "Ab Scissors",
            "Decline Crunch (Weighted)" to "Weighted Decline Crunch",
            "Drag Curl" to "Drag Curl",
            "Pistol Squat" to "Pistol Squat",
            "Calf Raise (Dumbbell)" to "Dumbbell Calf Raise",
            "Preacher Curl (Machine)" to "Machine Preacher Curl",
            "Lateral Raise (Dumbbell)" to "Dumbbell Lateral Raise",
            "Shrug (Dumbbell)" to "Dumbbell Shrug",
            "Single Arm Lat Pulldown" to "One-Arm Lat Pulldown",
            "Seated Cable Row - Bar Wide Grip" to "Wide Grip Seated Cable Row",
        )
        val wrong = cases.filter { (from, to) -> CsvImport.match(from) != to }.map { "${it.key} -> ${CsvImport.match(it.key)}" }
        assertTrue(wrong.joinToString(), wrong.isEmpty())
        // Not ours: kept as your own exercise instead of a wrong guess.
        for (n in listOf("Iso-Lateral Row (Machine)", "Lateral Raise (Machine)", "Belt Squat (Machine)", "Pendulum Squat (Machine)", "Jump Squat", "Reverse Curl (Cable)", "Kettlebell Row", "Running")) assertNull(n, CsvImport.match(n))
        assertEquals(Muscle.HAMSTRINGS, CsvImport.guessMuscle("Nordic Hamstring Curl"))
    }

    @Test fun ironcueExportRoundTrip() {
        val csv = CsvExport.HEADER + "\n" +
            "2026-11-21,Push day,Barbell Bench Press,1,80,176.37,8,2\n" +
            "2026-11-21,Push day,Barbell Bench Press,2,80,176.37,7,1\n" +
            "2026-11-21,Pull day,Barbell Row,1,60,132.28,10,\n"
        val p = CsvImport.parse(csv, utc)
        assertEquals(CsvImport.Source.IRONCUE, p.source)
        assertEquals(false, p.lbs)
        assertEquals(2, p.workouts.size)   // same date, different workouts
        assertTrue(p.workouts[0].startedAt != p.workouts[1].startedAt)
        assertEquals(2, p.workouts.first { it.title == "Push day" }.sets[0].rir)
    }

    @Test fun importingTwiceAddsNothing() {
        val p = CsvImport.parse(appA, utc)
        val b = CsvImport.toBackup(p, p.exercises.associateWith { CsvImport.match(it) }, lbs = false, now = 0)
        val local = Backup(0, "android", null, emptyList(), b.workouts, emptyList(), emptyList(), emptyList(), emptySet())
        assertTrue(BackupMerge.plan(local, b).addWorkouts.isEmpty())
    }

    @Test fun rejectsOtherFiles() {
        for (bad in listOf("", "name,email\nA,b@c.d", "exercise,reps\n")) {
            val r = runCatching { CsvImport.parse(bad, utc) }
            assertTrue(r.exceptionOrNull() is CsvImport.ImportError)
        }
    }

    @Test fun backupCarriesTheProgramAndTrial() {
        fun b(profile: BProfile?, program: BProgram?, trial: BTrial? = null) =
            Backup(0, "x", profile, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptySet(), program, trial)
        val prof = BProfile("STRENGTH", "BEGINNER", 3, "FULL_GYM", null, null, false, null, null, null, null)
        val remote = b(prof, BProgram("push_pull_legs", 3, 100, 5, false), BTrial("upper_lower_12", 50))
        val fresh = BackupMerge.plan(b(null, null), remote)
        assertEquals("push_pull_legs", fresh.program?.id)
        assertEquals("upper_lower_12", fresh.trial?.programId)
        assertEquals(5, BackupMerge.plan(b(prof, BProgram("push_pull_legs", 3, 100, 2, false)), remote).program?.completed)
        assertNull(BackupMerge.plan(b(prof, BProgram("push_pull_legs", 3, 100, 7, false)), remote).program)
        assertNull(BackupMerge.plan(b(prof, BProgram("glute_focus", 3, 200, 0, false)), remote).program)
        assertNull(BackupMerge.plan(b(prof, null), remote).program)
        assertNull(BackupMerge.plan(b(prof, null, BTrial("glute_focus", 9)), remote).trial)
    }
}
