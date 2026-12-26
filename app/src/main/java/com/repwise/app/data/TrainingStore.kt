package com.repwise.app.data

import android.content.Context
import com.repwise.app.engine.ProgramBlock
import com.repwise.app.engine.Routine
import com.repwise.app.engine.RoutineItem
import com.repwise.app.engine.StrengthGoal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Small settings that don't need the database: the current program block, strength goals and Pro. */
class TrainingStore(context: Context) {
    private val prefs = context.getSharedPreferences("training", Context.MODE_PRIVATE)

    /** First-week challenge: when it started (ms), -1 = not new (no challenge), absent = not decided yet. */
    var firstWeekStart: Long?
        get() = if (prefs.contains("first_week_start")) prefs.getLong("first_week_start", -1) else null
        set(v) { prefs.edit().apply { if (v == null) remove("first_week_start") else putLong("first_week_start", v) }.apply() }

    private val _badgeFacts = MutableStateFlow(com.repwise.app.engine.BadgeFacts.decode(prefs.getString("badge_facts", null)))
    /** Counts some badges need (warm-ups, sessions together, duels, programs). */
    val badgeFacts: StateFlow<com.repwise.app.engine.BadgeFacts> = _badgeFacts.asStateFlow()
    fun setBadgeFacts(f: com.repwise.app.engine.BadgeFacts) { if (f != _badgeFacts.value) { _badgeFacts.value = f; prefs.edit().putString("badge_facts", f.encode()).apply() } }

    /** Exercises picked for the next workout (at most 6). */
    var upNext: List<Long>
        get() = prefs.getString("up_next", "").orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }.distinct().take(6)
        set(v) { prefs.edit().putString("up_next", v.take(6).joinToString(",")).apply() }

    /** Last plan's headline, shown instantly on the next launch while the coach re-plans. */
    data class PlanPreview(val title: String, val minutes: Int, val exercises: List<String>)

    val planPreview: PlanPreview? = runCatching {
        val o = JSONObject(prefs.getString("planPreview", null) ?: return@runCatching null)
        val a = o.getJSONArray("ex")
        PlanPreview(o.getString("title"), o.getInt("min"), List(a.length()) { a.getString(it) })
    }.getOrNull()

    fun savePlanPreview(p: PlanPreview) {
        val o = JSONObject().put("title", p.title).put("min", p.minutes).put("ex", JSONArray(p.exercises))
        prefs.edit().putString("planPreview", o.toString()).apply()
    }

    private val _block = MutableStateFlow(readBlock())
    val block: StateFlow<ProgramBlock?> = _block.asStateFlow()

    private val _goals = MutableStateFlow(readGoals())
    val goals: StateFlow<List<StrengthGoal>> = _goals.asStateFlow()

    private val _routines = MutableStateFlow(readRoutines())
    /** Your own programs (free). */
    val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

    /** Backup restore: adds programs from another phone, removes ones deleted there (no tombstones written). */
    fun applyRestoredRoutines(add: List<Routine>, remove: Set<Long>) {
        val kept = _routines.value.filter { it.id !in remove }
        writeRoutines(kept + add.filter { r -> kept.none { it.id == r.id } })
    }

    /** Saves a cleaned routine (Routines.validate); id 0 creates a new one. */
    fun saveRoutine(r: Routine) {
        val list = _routines.value
        val saved = if (r.id == 0L) r.copy(id = System.currentTimeMillis()) else r
        writeRoutines(if (list.any { it.id == saved.id }) list.map { if (it.id == saved.id) saved else it } else list + saved)
    }

    fun deleteRoutine(id: Long) {
        com.repwise.app.sync.Tombstones.add(com.repwise.app.engine.BackupMerge.routineKey(id))
        writeRoutines(_routines.value.filter { it.id != id })
    }

    private fun readRoutines(): List<Routine> = runCatching {
        val arr = JSONArray(prefs.getString("routines", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val items = o.getJSONArray("items")
            Routine(o.getLong("id"), o.getString("name"), (0 until items.length()).map { k ->
                val it = items.getJSONObject(k)
                RoutineItem(it.getLong("exerciseId"), it.getInt("sets"), it.getInt("reps"))
            })
        }
    }.getOrDefault(emptyList())

    private fun writeRoutines(list: List<Routine>) {
        val arr = JSONArray()
        list.forEach { r ->
            val items = JSONArray()
            r.items.forEach { items.put(JSONObject().put("exerciseId", it.exerciseId).put("sets", it.sets).put("reps", it.reps)) }
            arr.put(JSONObject().put("id", r.id).put("name", r.name).put("items", items))
        }
        prefs.edit().putString("routines", arr.toString()).apply()
        _routines.value = list
    }

    // ---- your own exercises joined with ours (and how to undo it)

    private val _joined = MutableStateFlow(readJoined())
    val joined: StateFlow<List<JoinedExercise>> = _joined.asStateFlow()

    /** Your name → our name, for every joined exercise. */
    fun joinedNames(): Map<String, String> = _joined.value.associate { it.mine.name to it.oursName }

    private fun readJoined(): List<JoinedExercise> = runCatching {
        val a = JSONArray(prefs.getString("joined", "[]"))
        (0 until a.length()).map { JoinedExercise.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun writeJoined(list: List<JoinedExercise>) {
        // commit: on disk before the sets move.
        prefs.edit().putString("joined", JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).commit()
        _joined.value = list
    }

    fun joinRoutinesAndGoals(list: List<JoinedExercise>) {
        val full = list.map { j ->
            j.copy(
                routineSpots = _routines.value.flatMap { r -> r.items.mapIndexedNotNull { i, it -> if (it.exerciseId == j.mine.id) "${r.id}:$i" else null } },
                goal = _goals.value.firstOrNull { it.exerciseId == j.mine.id },
            )
        }
        writeJoined(_joined.value + full)
        val to = full.associate { it.mine.id to it.ours }
        writeRoutines(_routines.value.map { r -> r.copy(items = r.items.map { it.copy(exerciseId = to[it.exerciseId] ?: it.exerciseId) }) })
        val taken = _goals.value.map { it.exerciseId }.toSet()
        writeGoals(_goals.value.filterNot { g -> to[g.exerciseId]?.let { it in taken } == true }.map { it.copy(exerciseId = to[it.exerciseId] ?: it.exerciseId) }.distinctBy { it.exerciseId })
        upNext = upNext.map { to[it] ?: it }.distinct()
    }

    fun undoJoin() {
        for (j in _joined.value.asReversed()) {
            val spots = j.routineSpots.toSet()
            writeRoutines(_routines.value.map { r ->
                r.copy(items = r.items.mapIndexed { i, it -> if (it.exerciseId == j.ours && "${r.id}:$i" in spots) it.copy(exerciseId = j.mine.id) else it })
            })
            j.goal?.let { g -> writeGoals(_goals.value.filterNot { it.exerciseId == j.ours && it.createdAt == g.createdAt } + g) }
        }
        writeJoined(emptyList())
    }

    private val _program = MutableStateFlow(readProgram())
    /** The Ironcue program you follow (null = the coach picks each day). */
    val program: StateFlow<com.repwise.app.engine.ActiveProgram?> = _program.asStateFlow()

    fun setProgram(p: com.repwise.app.engine.ActiveProgram?) {
        val e = prefs.edit()
        if (p == null) e.remove("program_id").remove("program_days").remove("program_start").remove("program_done").remove("program_workout").remove("program_together")
        else e.putString("program_id", p.id).putInt("program_days", p.daysPerWeek).putLong("program_start", p.startedAt).putInt("program_done", p.completed)
            .putBoolean("program_together", p.together)
            .putInt("program_swap_week", p.swapWeek).putString("program_swap_order", p.swapOrder.joinToString(","))
        e.apply()
        _program.value = p
    }

    /** The last deleted workout, for 24 hours. */
    var deletedWorkout: String?
        get() = prefs.getString("deleted_workout", null)
        set(v) { prefs.edit().apply { if (v == null) remove("deleted_workout") else putString("deleted_workout", v) }.apply() }

    /** The workout started from today's program day; finishing it moves the program on by one. */
    var programWorkoutId: Long
        get() = prefs.getLong("program_workout", -1)
        set(v) { prefs.edit().putLong("program_workout", v).apply() }

    private fun readProgram(): com.repwise.app.engine.ActiveProgram? {
        val id = prefs.getString("program_id", null) ?: return null
        val order = prefs.getString("program_swap_order", "").orEmpty().split(',').mapNotNull { it.toIntOrNull()?.takeIf { n -> n in 0..13 } }.take(14)
        return com.repwise.app.engine.ActiveProgram(id, prefs.getInt("program_days", 3), prefs.getLong("program_start", 0), prefs.getInt("program_done", 0),
            prefs.getBoolean("program_together", false), prefs.getInt("program_swap_week", -1), order)
    }

    private val _shelf = MutableStateFlow(readShelf())
    /** Finished programs' pieces, oldest first. */
    val shelf: StateFlow<List<com.repwise.app.engine.ShelfPiece>> = _shelf.asStateFlow()

    fun addToShelf(new: List<com.repwise.app.engine.ShelfPiece>) {
        val all = (_shelf.value + new).distinctBy { it.at }.sortedBy { it.at }.takeLast(100)
        prefs.edit().putString("shelf", org.json.JSONArray(all.map { org.json.JSONObject().put("p", it.program).put("at", it.at).put("n", it.workouts) }).toString()).apply()
        _shelf.value = all
    }

    private fun readShelf(): List<com.repwise.app.engine.ShelfPiece> = runCatching {
        val a = org.json.JSONArray(prefs.getString("shelf", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { com.repwise.app.engine.ShelfPiece(it.getString("p"), it.getLong("at"), it.optInt("n")) }
    }.getOrDefault(emptyList())

    private val _trial = MutableStateFlow(
        prefs.getString("trial_program", null)?.let { com.repwise.app.engine.ProgramTrial(it, prefs.getLong("trial_start", 0), prefs.getInt("trial_workouts", 0)) },
    )
    /** The one-time free trial (first 5 workouts) of a Pro program (kept after it ends, so it isn't offered again). */
    val trial: StateFlow<com.repwise.app.engine.ProgramTrial?> = _trial.asStateFlow()

    fun setTrial(t: com.repwise.app.engine.ProgramTrial) {
        prefs.edit().putString("trial_program", t.programId).putLong("trial_start", t.startedAt).putInt("trial_workouts", t.workouts).apply()
        _trial.value = t
    }

    private val _pro = MutableStateFlow(prefs.getBoolean("pro", false))
    /** Ironcue Pro. Until store billing is connected this is a testing switch on the Pro screen. */
    val pro: StateFlow<Boolean> = _pro.asStateFlow()

    fun startBlock(weeks: Int, now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("block_start", now).putInt("block_weeks", weeks).apply()
        _block.value = ProgramBlock(now, weeks)
    }

    fun endBlock() {
        prefs.edit().remove("block_start").remove("block_weeks").apply()
        _block.value = null
    }

    fun addGoal(goal: StrengthGoal) {
        val list = _goals.value.filter { it.exerciseId != goal.exerciseId } + goal
        writeGoals(list)
    }

    fun removeGoal(exerciseId: Long) = writeGoals(_goals.value.filter { it.exerciseId != exerciseId })

    /** Newest activity-inbox item already seen (for the bell's dot). */
    var activitySeen: Long
        get() = prefs.getLong("activity_seen", 0L)
        set(v) { prefs.edit().putLong("activity_seen", v).apply() }

    /** Rating prompt: how many times it was offered, and when last (at most twice, 60+ days apart). */
    var reviewAsks: Int
        get() = prefs.getInt("review_asks", 0)
        set(v) { prefs.edit().putInt("review_asks", v).apply() }
    var reviewAskedAt: Long
        get() = prefs.getLong("review_asked_at", 0L)
        set(v) { prefs.edit().putLong("review_asked_at", v).apply() }

    /** Workouts are timed by the server (an invite in progress, or a founding-member spot still open). */
    var invitePending: Boolean
        get() = prefs.getBoolean("invite_pending", false)
        set(v) { prefs.edit().putBoolean("invite_pending", v).apply() }

    /** "workoutId:token" for the workout the server is timing (invite check). */
    var inviteWorkout: String?
        get() = prefs.getString("invite_workout", null)
        set(v) { prefs.edit().putString("invite_workout", v).apply() }

    /** Show your top 3 lifts on your public profile (off by default). */
    var showTopLifts: Boolean
        get() = prefs.getBoolean("show_top_lifts", false)
        set(v) { prefs.edit().putBoolean("show_top_lifts", v).apply() }

    /** Your own rest time per exercise (English name → seconds), set from the rest timer. */
    fun restOverride(exercise: String): Int? = runCatching {
        JSONObject(prefs.getString("rest_overrides", "{}")!!).optInt(exercise, 0).takeIf { it > 0 }
    }.getOrNull()

    fun setRestOverride(exercise: String, seconds: Int?) {
        val o = runCatching { JSONObject(prefs.getString("rest_overrides", "{}")!!) }.getOrDefault(JSONObject())
        if (seconds == null) o.remove(exercise) else o.put(exercise.take(80), seconds.coerceIn(15, 600))
        // Keep it small: at most 300 exercises.
        if (o.length() <= 300) prefs.edit().putString("rest_overrides", o.toString()).apply()
    }

    /** "Pick 3 people to follow" was shown (once, after creating a public profile). */
    var pickToFollowShown: Boolean
        get() = prefs.getBoolean("pick_follow_shown", false)
        set(v) { prefs.edit().putBoolean("pick_follow_shown", v).apply() }

    /** Week (Monday-based number) whose plan card was dismissed. */
    var planSeenWeek: Long
        get() = prefs.getLong("plan_seen_week", Long.MIN_VALUE)
        set(v) { prefs.edit().putLong("plan_seen_week", v).apply() }

    /** Personal records set in a month ("2026-12"), for the monthly records challenge. */
    fun monthRecords(month: String): Int = prefs.getInt("records_$month", 0)
    fun addMonthRecords(month: String, n: Int) { prefs.edit().putInt("records_$month", monthRecords(month) + n).apply() }

    fun setPro(on: Boolean) {
        prefs.edit().putBoolean("pro", on).apply()
        _pro.value = on
    }

    /** Part of "Delete account and all data". */
    fun clear() {
        prefs.edit().clear().apply()
        _block.value = null
        _goals.value = emptyList()
        _routines.value = emptyList()
        _program.value = null
        _trial.value = null
        _shelf.value = emptyList()
        _pro.value = false
    }

    private fun readBlock(): ProgramBlock? {
        val start = prefs.getLong("block_start", -1)
        val weeks = prefs.getInt("block_weeks", 0)
        return if (start >= 0 && weeks in 4..8) ProgramBlock(start, weeks) else null
    }

    private fun readGoals(): List<StrengthGoal> = runCatching {
        val arr = JSONArray(prefs.getString("goals", "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            StrengthGoal(o.getLong("exerciseId"), o.getDouble("targetKg"), o.getLong("deadline"), o.getLong("createdAt"))
        }
    }.getOrDefault(emptyList())

    private fun writeGoals(list: List<StrengthGoal>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("exerciseId", it.exerciseId).put("targetKg", it.targetKg)
                .put("deadline", it.deadline).put("createdAt", it.createdAt))
        }
        prefs.edit().putString("goals", arr.toString()).apply()
        _goals.value = list
    }
}
