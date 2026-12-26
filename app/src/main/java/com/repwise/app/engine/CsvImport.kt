package com.repwise.app.engine

import com.repwise.app.model.EquipType
import com.repwise.app.model.Gear
import com.repwise.app.model.Muscle
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Imports workout history from a CSV file exported by another workout app (the common formats with
 * one row per set), or from Ironcue's own CSV export. The result is a [Backup] that goes through the
 * normal backup merge, so importing the same file twice adds nothing and nothing is overwritten.
 * Same rules as iOS CsvImport.swift.
 */
object CsvImport {
    enum class Source { APP_A, APP_B, IRONCUE }

    class ImportError(val reason: Reason) : Exception(reason.name)
    enum class Reason { NOT_A_WORKOUT_CSV, EMPTY, TOO_BIG }

    data class ImportedSet(val exercise: String, val weight: Double, val reps: Int, val rir: Int?)

    data class ImportedWorkout(val startedAt: Long, val finishedAt: Long?, val title: String, val sets: List<ImportedSet>)

    data class Parsed(
        val source: Source,
        val workouts: List<ImportedWorkout>,
        /** Every exercise name in the file, most used first. */
        val exercises: List<String>,
        /** true = weights are in lb, false = kg, null = the file doesn't say (ask). */
        val lbs: Boolean?,
        val skippedRows: Int,
    ) {
        val setCount: Int get() = workouts.sumOf { it.sets.size }
    }

    const val MAX_BYTES = 8_000_000
    private const val MAX_ROWS = 200_000

    // ------------------------------------------------------------------ CSV

    fun rows(text: String): List<List<String>> {
        val t = text.removePrefix("﻿")
        val firstLine = t.lineSequence().firstOrNull().orEmpty()
        val sep = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
        val out = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < t.length) {
            val c = t[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < t.length && t[i + 1] == '"') { cell.append('"'); i++ } else quoted = false
                } else cell.append(c)
            } else when (c) {
                '"' -> quoted = true
                sep -> { row += cell.toString(); cell.clear() }
                '\r' -> {}
                '\n' -> {
                    row += cell.toString(); cell.clear()
                    if (row.any { it.isNotBlank() }) out += row
                    row = mutableListOf()
                    if (out.size > MAX_ROWS) throw ImportError(Reason.TOO_BIG)
                }
                else -> cell.append(c)
            }
            i++
        }
        row += cell.toString()
        if (row.any { it.isNotBlank() }) out += row
        return out
    }

    // ------------------------------------------------------------------ parse

    fun parse(text: String, zone: ZoneId = ZoneId.systemDefault()): Parsed {
        if (text.length > MAX_BYTES) throw ImportError(Reason.TOO_BIG)
        val all = rows(text)
        if (all.size < 2) throw ImportError(if (all.isEmpty()) Reason.EMPTY else Reason.NOT_A_WORKOUT_CSV)
        val head = all[0].map { norm(it).replace(' ', '_') }
        fun col(vararg names: String) = names.firstNotNullOfOrNull { n -> head.indexOf(n).takeIf { it >= 0 } }

        val exercise = col("exercise_title", "exercise_name", "exercise") ?: throw ImportError(Reason.NOT_A_WORKOUT_CSV)
        val reps = col("reps") ?: throw ImportError(Reason.NOT_A_WORKOUT_CSV)
        val start = col("start_time", "started_at", "date") ?: throw ImportError(Reason.NOT_A_WORKOUT_CSV)
        val dateOnly = col("date")
        val end = col("end_time")
        val title = col("title", "workout_name", "workout")
        val kg = col("weight_kg")
        val lb = col("weight_lbs", "weight_lb")
        val plain = col("weight")
        val rpe = col("rpe")
        val rirCol = col("reps_left", "rir")
        val setType = col("set_type")
        val setOrder = col("set_order")
        val duration = col("duration")
        val source = when {
            head.contains("exercise_title") -> Source.APP_A
            head.contains("exercise_name") -> Source.APP_B
            else -> Source.IRONCUE
        }
        val lbs: Boolean? = when {
            kg != null -> false
            lb != null -> true
            else -> null
        }

        data class Row(val key: String, val start: Long, val end: Long?, val title: String, val set: ImportedSet)
        var skipped = 0
        val parsed = mutableListOf<Row>()
        for (r in all.drop(1)) {
            fun at(i: Int?) = i?.let { r.getOrNull(it)?.trim() }.orEmpty()
            val name = at(exercise).removePrefix("'")
            val repCount = num(at(reps))?.coerceAtMost(10_000.0)?.roundToInt() ?: 0
            val type = at(setType).lowercase()
            val order = at(setOrder).uppercase()
            if (name.isBlank() || repCount !in 1..1000 || type == "warmup" || order == "W") { skipped++; continue }
            val startText = if (source == Source.IRONCUE) at(start).ifBlank { at(dateOnly) } else at(start)
            val startMs = time(startText, zone) ?: run { skipped++; null } ?: continue
            val weight = num(at(kg)) ?: num(at(lb)) ?: num(at(plain)) ?: 0.0
            val rir = at(rirCol).toIntOrNull()?.coerceIn(0, 10)
                ?: num(at(rpe))?.let { (10 - it).roundToInt().coerceIn(0, 5) }
            val endMs = time(at(end), zone) ?: durationMs(at(duration))?.let { startMs + it }
            val wTitle = at(title).removePrefix("'").ifBlank { tr("Workout") }
            parsed += Row("$startText|$wTitle", startMs, endMs, wTitle, ImportedSet(name.take(80), weight.coerceIn(0.0, 1000.0), repCount.coerceAtMost(500), rir))
        }
        if (parsed.isEmpty()) throw ImportError(Reason.NOT_A_WORKOUT_CSV)

        // Workouts on the same start time + title are one session. Files with only a date get distinct times.
        val used = mutableSetOf<Long>()
        val workouts = parsed.groupBy { it.key }.values.map { rows ->
            var s = rows.first().start
            while (!used.add(s)) s += 60_000
            ImportedWorkout(s, rows.first().end?.takeIf { it > s }, rows.first().title, rows.map { it.set })
        }.sortedBy { it.startedAt }
        val names = parsed.groupingBy { it.set.exercise }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
        return Parsed(source, workouts, names, lbs, skipped)
    }

    private fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 && it <= 1_000_000 }

    private val formats: List<DateTimeFormatter> = listOf(
        "d MMM yyyy, HH:mm", "d MMM yyyy HH:mm", "MMM d, yyyy, HH:mm", "MMM d, yyyy HH:mm",
        "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm",
        "dd/MM/yyyy HH:mm", "MM/dd/yyyy HH:mm",
    ).map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

    /** Epoch ms of a date/time as written in export files; a date alone counts as midday. */
    fun time(raw: String, zone: ZoneId): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        runCatching { return Instant.parse(s).toEpochMilli() }
        runCatching { return OffsetDateTime.parse(s).toInstant().toEpochMilli() }
        for (f in formats) runCatching { return LocalDateTime.parse(s, f).atZone(zone).toInstant().toEpochMilli() }
        runCatching { return LocalDate.parse(s.take(10)).atTime(12, 0).atZone(zone).toInstant().toEpochMilli() }
        return null
    }

    /** "1h 5m", "45m", "3600" (seconds). */
    private fun durationMs(raw: String): Long? {
        val s = raw.trim().lowercase()
        if (s.isEmpty()) return null
        // Longer than a day isn't a workout: a broken file, so no length.
        fun ok(secs: Double) = if (secs > 0 && secs <= 86_400) (secs * 1000).toLong() else null
        s.toDoubleOrNull()?.let { return ok(it) }
        val h = Regex("(\\d+)\\s*h").find(s)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val m = Regex("(\\d+)\\s*m(?!s)").find(s)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val sec = Regex("(\\d+)\\s*s").find(s)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val total = ok(h * 3600 + m * 60 + sec)
        return total
    }

    // ------------------------------------------------------------------ exercise matching

    /** Lowercase words only: "Bench Press (Barbell)" → "bench press barbell". */
    fun norm(s: String): String =
        s.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")

    private val ours: Map<String, String> by lazy { ExerciseCatalog.byName.keys.associateBy { norm(it) } }
    private val oursByKey: Map<String, String> by lazy { ExerciseCatalog.byName.keys.associateBy { key(it) } }

    /** The words of a name in any order, without plurals: "Bench Press (Barbell)" and "Barbell Bench Press" are the same. */
    internal fun key(s: String): String {
        var n = " " + norm(s.replace("'", "").replace("’", "")) + " "
        for ((a, b) in ExerciseAliases.join) n = n.replace(" $a ", " $b ")
        return n.trim().split(' ').map { if (it.length > 3 && it.endsWith("s") && !it.endsWith("ss")) it.dropLast(1) else it }
            .toSet().minus(ExerciseAliases.drop).sorted().joinToString(" ")
    }

    /** Our English exercise name for a name from another app, or null (keep it as your own exercise). */
    fun match(name: String): String? {
        val english = I18n.english(name)
        ours[norm(english)]?.let { return it }
        val k = key(english)
        oursByKey[k]?.let { return it }
        ExerciseAliases.byKey[k]?.let { return it.ifEmpty { null } }
        rules(norm(english))?.takeIf { fits(english, it) }?.let { return it }
        // "Something (Barbell)": the name without the equipment, when the equipment agrees.
        val paren = Regex("^(.*?)\\s*\\(([^)]*)\\)\\s*$").find(name.trim()) ?: return null
        val base = key(paren.groupValues[1])
        return (oursByKey[base] ?: ExerciseAliases.byKey[base]?.ifEmpty { null })?.takeIf { fits(name, it) }
    }

    /** Words that make it a different exercise: a guess must have them too. */
    private val differs = setOf("assisted", "band", "belt", "box", "close", "concentration", "decline", "drag", "ez", "front", "hack", "hex", "high", "incline", "iso", "jump", "kettlebell", "landmine", "low", "meadow", "neutral", "overhead", "pause", "paused", "pendlay", "pendulum", "pistol", "preacher", "rear", "renegade", "reverse", "seated", "single", "sissy", "smith", "spider", "stiff", "straight", "sumo", "trap", "underhand", "weighted", "wide", "wrist", "zercher", "zottman")
    private val equipWords = listOf("smith", "kettlebell", "dumbbell", "barbell", "cable", "machine", "band")

    /** Whether a guess has the same grip, angle and equipment as the name asked for. */
    private fun fits(name: String, guess: String): Boolean {
        val a = key(name).split(' ').toSet()
        val b = key(guess).split(' ').toSet()
        if ((a intersect differs).any { it !in b }) return false
        val wanted = equipWords.firstOrNull { it in a } ?: return true
        val has = equipWords.firstOrNull { it in b } ?: when (ExerciseCatalogMore.all.firstOrNull { it.name == guess }?.gear) {
            Gear.BARBELL, Gear.EZ_BAR -> "barbell"; Gear.DUMBBELL -> "dumbbell"; Gear.KETTLEBELL -> "kettlebell"
            Gear.MACHINE -> "machine"; Gear.SMITH -> "smith"; Gear.CABLE -> "cable"; Gear.BAND -> "band"
            else -> null
        }
        if (has == null) return wanted != "smith" && wanted != "kettlebell" && wanted != "band"
        return wanted == has || (wanted in setOf("machine", "cable") && has in setOf("machine", "cable"))
    }

    private fun rules(n: String): String? {
        val w = " $n "
        fun has(vararg k: String) = k.any { w.contains(" $it ") || (it.contains(' ') && n.contains(it)) }
        val db = has("dumbbell", "dumbbells", "db")
        val cable = has("cable")
        return when {
            has("pushdown", "push down") -> "Cable Pushdown"
            has("pulldown", "pull down") -> "Lat Pulldown"
            has("chin up", "chinup", "chin ups") -> "Chin-Up"
            has("pull up", "pullup", "pull ups") && !has("assisted") -> "Pull-Up"
            has("pike") && has("push up", "pushup") -> "Pike Push-Up"
            has("diamond") && has("push up", "pushup") -> "Diamond Push-Up"
            has("push up", "pushup", "push ups") -> "Push-Up"
            has("face pull") -> "Face Pull"
            has("hip thrust") -> if (db) "Dumbbell Hip Thrust" else "Barbell Hip Thrust"
            has("glute bridge") -> "Glute Bridge"
            has("kickback") && !has("triceps", "tricep") -> "Cable Kickback"
            has("romanian deadlift", "rdl", "stiff leg deadlift") -> if (db) "Dumbbell Romanian Deadlift" else "Romanian Deadlift"
            has("leg press") -> "Leg Press"
            has("leg extension") -> "Leg Extension"
            has("leg curl") -> when { has("seated") -> "Seated Leg Curl"; has("sliding", "slider") -> "Sliding Leg Curl"; else -> "Lying Leg Curl" }
            has("hanging leg raise", "hanging knee raise") -> "Hanging Leg Raise"
            has("ab wheel", "rollout") -> "Ab Wheel Rollout"
            has("dead bug") -> "Dead Bug"
            has("crunch") && cable -> "Cable Crunch"
            has("lateral raise", "side raise") -> if (cable) "Cable Lateral Raise" else "Dumbbell Lateral Raise"
            has("hammer curl") -> "Hammer Curl"
            has("goblet squat") -> "Goblet Squat"
            has("bulgarian", "split squat") -> "Bulgarian Split Squat"
            has("reverse lunge") -> "Reverse Lunge"
            has("air squat", "bodyweight squat") -> "Bodyweight Squat"
            has("squat") && !has("front", "hack", "smith", "overhead", "box", "zercher", "sumo") -> if (db) "Goblet Squat" else "Back Squat"
            has("close grip bench", "close grip press") -> "Close-Grip Bench Press"
            has("incline") && has("press", "bench") && db -> "Incline Dumbbell Press"
            has("chest press") -> "Machine Chest Press"
            has("bench press") && !has("incline", "decline", "smith") -> if (db) "Dumbbell Bench Press" else "Barbell Bench Press"
            has("overhead press", "military press", "ohp", "strict press") && !db -> "Overhead Press"
            has("shoulder press", "overhead press") -> if (db) "Seated Dumbbell Shoulder Press" else "Overhead Press"
            has("inverted row") -> "Inverted Row"
            has("one arm row", "single arm row", "dumbbell row") || (has("row") && db) -> "One-Arm Dumbbell Row"
            has("seated row", "cable row") -> "Seated Cable Row"
            has("bent over row", "barbell row", "pendlay row") -> "Barbell Row"
            has("fly", "flye", "flyes", "flys", "crossover") -> if (cable || has("crossover")) "Cable Fly" else if (db) "Dumbbell Fly" else null
            has("dip", "dips") && !has("bench dip") -> "Dips"
            has("skull crusher", "overhead triceps extension", "overhead tricep extension", "triceps extension") && db -> "Overhead Dumbbell Extension"
            has("curl") && !has("leg", "wrist") -> when { cable -> "Cable Curl"; db -> "Dumbbell Curl"; has("barbell", "ez") -> "Barbell Curl"; else -> null }
            else -> null
        }
    }

    /** Best guess for an exercise we don't have, so it shows up in the right place. */
    fun guessMuscle(name: String): Muscle {
        val n = " ${norm(name)} "
        fun has(vararg k: String) = k.any { n.contains(" $it") }
        return when {
            has("calf", "calves") -> Muscle.CALVES
            has("leg curl", "rdl", "romanian", "good morning", "hamstring", "nordic") -> Muscle.HAMSTRINGS
            has("hip thrust", "glute", "kickback", "abduct") -> Muscle.GLUTES
            has("squat", "lunge", "leg press", "leg extension", "step up", "quad") -> Muscle.QUADS
            has("crunch", "plank", "ab ", "abs", "sit up", "leg raise", "oblique", "core", "russian twist") -> Muscle.CORE
            has("tricep", "pushdown", "skull", "dip") -> Muscle.TRICEPS
            has("curl") -> Muscle.BICEPS
            has("shoulder", "lateral", "overhead press", "military", "raise", "shrug", "upright row", "arnold") -> Muscle.SHOULDERS
            has("bench", "chest", "fly", "push up", "pec") -> Muscle.CHEST
            has("row", "pull", "deadlift", "lat ", "back") -> Muscle.BACK
            else -> Muscle.CORE
        }
    }

    fun guessEquip(name: String): EquipType {
        val n = " ${norm(name)} "
        return when {
            n.contains(" dumbbell") || n.contains(" db ") -> EquipType.DUMBBELL
            n.contains(" cable") -> EquipType.CABLE
            n.contains(" machine") || n.contains(" smith") || n.contains(" leg press") -> EquipType.MACHINE
            n.contains(" barbell") || n.contains(" ez bar") || n.contains(" trap bar") -> EquipType.BARBELL
            n.contains(" bodyweight") || n.contains(" push up") || n.contains(" pull up") || n.contains(" chin up") -> EquipType.BODYWEIGHT
            else -> EquipType.BARBELL
        }
    }

    // ------------------------------------------------------------------ to a backup

    /**
     * [mapping]: each name in the file → one of our exercise names, or null to keep it as your own exercise.
     * [lbs]: whether the weights are in lb (used when the file doesn't say).
     */
    fun toBackup(p: Parsed, mapping: Map<String, String?>, lbs: Boolean, now: Long): Backup {
        val inLbs = p.lbs ?: lbs
        val nameFor = p.exercises.associateWith { orig -> mapping[orig] ?: orig.trim() }
        val custom = p.exercises.filter { mapping[it] == null }.distinctBy { it.trim().lowercase() }.map {
            BExercise(it.trim(), guessMuscle(it).name, guessEquip(it).name, compound = false, incrementKg = 2.5, custom = true)
        }
        val workouts = p.workouts.map { w ->
            val order = mutableMapOf<String, Int>()
            val count = mutableMapOf<String, Int>()
            BWorkout(
                w.startedAt, w.finishedAt ?: (w.startedAt + 60 * 60_000), w.title,
                w.sets.map { s ->
                    val ex = nameFor[s.exercise] ?: s.exercise
                    val o = order.getOrPut(ex) { order.size }
                    val i = count.merge(ex, 1, Int::plus)!! - 1
                    val kg = if (inLbs) s.weight / Units.LB_PER_KG else s.weight
                    BSet(ex, o, i, (kg * 100).roundToInt() / 100.0, s.reps, s.rir, completed = true)
                },
            )
        }
        return Backup(now, "import", null, custom, workouts, emptyList(), emptyList(), emptyList(), emptySet())
    }
}
