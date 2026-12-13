package com.repwise.app.engine

/**
 * Rebuilds workouts from your own posts, for when a workout is gone from the phone but its post still exists
 * (for example after reinstalling before it was backed up). A post keeps, for each exercise, the name, how many
 * sets and the best set, so the rebuilt workout has the right exercises and number of sets, each at the best
 * set's weight. It goes through the normal backup merge: workouts already in your history are never doubled.
 * Same rules as iOS RepWiseCore/PostRestore.swift.
 */
object PostRestore {
    data class PostExercise(val name: String, val sets: Int, val reps: Int?, val best: String)
    data class PostWorkout(val startedAt: Long, val minutes: Int, val title: String, val exercises: List<PostExercise>)
    data class Best(val kg: Double, val reps: Int)

    /** "49.9 kg × 10", "12 reps" or "45 s" (timed: seconds are kept as reps, as when logging). */
    fun parseBest(s: String): Best? {
        val parts = s.replace("×", "x").replace(",", ".").lowercase().trim().split(" ").filter { it.isNotEmpty() }
        // Newer posts are written in the poster's unit ("115 lb × 10").
        if (parts.size == 4 && (parts[1] == "kg" || parts[1] == "lb") && parts[2] == "x") {
            val v = parts[0].toDoubleOrNull(); val r = parts[3].toIntOrNull()
            val kg = if (v == null || !v.isFinite()) null else if (parts[1] == "lb") v * Units.KG_PER_LB else v
            if (kg != null && r != null && kg > 0 && kg < 1000 && r in 1..100) return Best(kg, r)
        }
        if (parts.size == 2 && (parts[1] == "reps" || parts[1] == "s")) {
            val r = parts[0].toIntOrNull()
            if (r != null && r in 1..3600) return Best(0.0, r)
        }
        return null
    }

    /** Posts whose workout isn't on the phone (matched by start time). */
    fun missing(posts: List<PostWorkout>, existingStarts: Set<Long>): List<PostWorkout> {
        val seen = HashSet<Long>()
        return posts.filter { it.startedAt !in existingStarts && seen.add(it.startedAt) && it.exercises.isNotEmpty() }.sortedBy { it.startedAt }
    }

    /** The posts as an import: the best set first, then the other sets at the same weight and the usual reps. */
    fun toImport(posts: List<PostWorkout>): CsvImport.Parsed {
        val names = mutableListOf<String>()
        val seen = HashSet<String>()
        val workouts = posts.mapNotNull { p ->
            val sets = mutableListOf<CsvImport.ImportedSet>()
            for (e in p.exercises.take(20)) {
                val name = e.name.trim()
                val b = parseBest(e.best)
                if (name.isEmpty() || b == null) continue
                val n = e.sets.coerceIn(1, 20)
                val usual = minOf(e.reps?.coerceAtLeast(1) ?: b.reps, b.reps)
                sets += CsvImport.ImportedSet(name, b.kg, b.reps, null)
                repeat(n - 1) { sets += CsvImport.ImportedSet(name, b.kg, usual, null) }
                if (seen.add(name.lowercase())) names += name
            }
            if (sets.isEmpty()) null
            else CsvImport.ImportedWorkout(p.startedAt, p.startedAt + p.minutes.coerceIn(1, 600) * 60_000L, p.title.take(80), sets)
        }
        return CsvImport.Parsed(CsvImport.Source.IRONCUE, workouts, names, lbs = false, skippedRows = 0)
    }

    /** Exercise names Ironcue knows map to themselves; others become your own exercises. */
    fun mapping(p: CsvImport.Parsed): Map<String, String?> = p.exercises.associateWith { CsvImport.match(it) }
}
