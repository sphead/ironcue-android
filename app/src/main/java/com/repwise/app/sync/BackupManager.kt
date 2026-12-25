package com.repwise.app.sync

import android.content.Context
import com.repwise.app.auth.AccountStore
import com.repwise.app.auth.IroncueApi
import com.repwise.app.data.BodyLogEntity
import com.repwise.app.data.CoachNoteEntity
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.data.FeedbackEntity
import com.repwise.app.data.ProfileEntity
import com.repwise.app.data.RepWiseRepository
import com.repwise.app.data.SetEntity
import com.repwise.app.data.TrainingStore
import com.repwise.app.data.WorkoutEntity
import com.repwise.app.engine.BBody
import com.repwise.app.engine.BExercise
import com.repwise.app.engine.BFeedback
import com.repwise.app.engine.BNote
import com.repwise.app.engine.BProfile
import com.repwise.app.engine.BProgram
import com.repwise.app.engine.BTrial
import com.repwise.app.engine.BRoutine
import com.repwise.app.engine.BRoutineItem
import com.repwise.app.engine.BSet
import com.repwise.app.engine.BWorkout
import com.repwise.app.engine.Backup
import com.repwise.app.engine.BackupMerge
import com.repwise.app.engine.I18n
import com.repwise.app.engine.Routine
import com.repwise.app.engine.RoutineItem
import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.FeedbackKind
import com.repwise.app.model.Goal
import com.repwise.app.model.Muscle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest

data class BackupStatus(
    val enabled: Boolean,
    val running: Boolean = false,
    val lastSyncAt: Long? = null,
    /** Shown in Account when something needs the user (offline, sign in again…). */
    val problem: String? = null,
    /** After a sync that brought workouts in from the backup. */
    val restoredWorkouts: Int = 0,
)

/**
 * Automatic backup of this phone's Ironcue data to the user's account (api.ironcue.app), and restore
 * on a new or reinstalled phone. Works offline-first: the phone is always the main copy; a sync
 * merges in anything from the backup (other phones, or a previous install) and uploads the result.
 */
class BackupManager(
    private val context: Context,
    private val repo: RepWiseRepository,
    private val training: TrainingStore,
    private val accounts: AccountStore,
) {
    private val prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var pending: Job? = null

    private val _status = MutableStateFlow(
        // Never on by itself: only if the user said yes, or was already backing up before this was asked.
        BackupStatus(enabled = prefs.getBoolean("enabled", prefs.getLong("lastSyncAt", 0) > 0), lastSyncAt = prefs.getLong("lastSyncAt", 0).takeIf { it > 0 }),
    )
    val status: StateFlow<BackupStatus> = _status.asStateFlow()

    private val _checked = MutableStateFlow(prefs.getLong("lastSyncAt", 0) > 0)
    /** False right after signing in until the first sync has looked for a backup (to restore setup answers). */
    val checked: StateFlow<Boolean> = _checked.asStateFlow()

    private val _needsChoice = MutableStateFlow(needsChoiceNow())
    /** Signed in, and this account hasn't been asked "Back up your workouts?" on this phone yet. */
    val needsChoice: StateFlow<Boolean> = _needsChoice.asStateFlow()

    private fun needsChoiceNow(): Boolean {
        if (accounts.sessionToken == null) return false
        val asked = prefs.getString("askedFor", null) ?: return true
        return asked.isNotEmpty() && accounts.userId != null && asked != accounts.userId
    }

    init { instance = this }

    fun setEnabled(on: Boolean) {
        prefs.edit().putBoolean("enabled", on).putString("askedFor", accounts.userId ?: "").apply()
        _needsChoice.value = false
        _status.value = _status.value.copy(enabled = on, problem = null)
        if (on) syncSoon(0)
    }

    /** Something changed: back up in a little while (changes in a burst go up together). */
    fun changed() = syncSoon(20_000)

    fun syncSoon(delayMs: Long = 0) {
        if (accounts.sessionToken == null || !_status.value.enabled) return
        pending?.cancel()
        pending = scope.launch {
            if (delayMs > 0) delay(delayMs)
            // Its own job: a later change cancels only the wait, never an upload half-way through
            // (the lock makes the next sync wait for this one).
            scope.launch { sync() }
        }
    }

    /** Forget the link to the server backup (sign out / account deleted). Data on the phone is kept. */
    fun reset(clearTombstones: Boolean = false) {
        pending?.cancel()
        prefs.edit().remove("lastVersion").remove("lastHash").remove("lastSyncAt").apply()
        _checked.value = false
        if (clearTombstones) { Tombstones.replace(emptySet()); prefs.edit().remove("askedFor").remove("enabled").apply() }
        // Another account (or a first sign-in): off until the user answers.
        _needsChoice.value = needsChoiceNow()
        if (_needsChoice.value || clearTombstones) prefs.edit().remove("enabled").apply()
        _status.value = BackupStatus(enabled = !_needsChoice.value && prefs.getBoolean("enabled", false))
    }

    fun clearRestoredNotice() { _status.value = _status.value.copy(restoredWorkouts = 0) }

    /** Runs one full sync. Returns how many workouts came in from the backup. */
    suspend fun sync(): Int = mutex.withLock {
        val token = accounts.sessionToken ?: return 0
        if (!_status.value.enabled) return 0
        _status.value = _status.value.copy(running = true)
        var restored = 0
        var problem: String? = null
        try {
            attempts@ for (attempt in 1..3) {
                val lastVersion = prefs.getInt("lastVersion", 0)
                val meta = when (val r = IroncueApi.backupMeta(token)) {
                    is IroncueApi.Result.Ok -> r.value
                    is IroncueApi.Result.Rejected -> { problem = rejected(r.code); break@attempts }
                    IroncueApi.Result.Offline -> { problem = OFFLINE; break@attempts }
                }
                var base = meta?.version ?: 0
                if (meta != null && base != lastVersion) {
                    // A newer backup exists (another phone, or this is a fresh install): merge it in first.
                    when (val d = IroncueApi.downloadBackup(token)) {
                        is IroncueApi.Result.Ok -> {
                            restored += merge(BackupCodec.decode(d.value.second))
                            base = d.value.first
                        }
                        is IroncueApi.Result.Rejected -> { problem = rejected(d.code); break@attempts }
                        IroncueApi.Result.Offline -> { problem = OFFLINE; break@attempts }
                    }
                }
                val snapshot = snapshot(forUpload = true)
                val hash = sha256(BackupCodec.encode(snapshot.copy(createdAt = 0), ""))
                if (base > 0 && hash == prefs.getString("lastHash", null)) {
                    done(base, hash)   // nothing new to upload
                    problem = null
                    break@attempts
                }
                val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
                when (val u = IroncueApi.uploadBackup(token, base, BackupCodec.encode(snapshot, appVersion()), device)) {
                    is IroncueApi.Result.Ok -> when (val v = u.value) {
                        is IroncueApi.Upload.Saved -> { done(v.version, hash); problem = null; break@attempts }
                        // Another phone uploaded in between: go round again (download, merge, upload).
                        is IroncueApi.Upload.Conflict -> { prefs.edit().putInt("lastVersion", -1).apply(); problem = RETRY }
                    }
                    is IroncueApi.Result.Rejected -> { problem = rejected(u.code); break@attempts }
                    IroncueApi.Result.Offline -> { problem = OFFLINE; break@attempts }
                }
            }
        } catch (e: IllegalArgumentException) {
            problem = com.repwise.app.engine.tr("Your backup was made by a newer version of Ironcue. Update the app to restore it.")
        } catch (e: Exception) {
            problem = com.repwise.app.engine.tr("Backup didn't finish. It will try again later.")
        }
        finish(restored, problem)
        restored
    }

    private fun finish(restored: Int, problem: String?) {
        _checked.value = true
        _status.value = _status.value.copy(
            running = false,
            problem = problem,
            lastSyncAt = prefs.getLong("lastSyncAt", 0).takeIf { it > 0 },
            restoredWorkouts = _status.value.restoredWorkouts + restored,
        )
    }

    private fun done(version: Int, hash: String) {
        prefs.edit().putInt("lastVersion", version).putString("lastHash", hash).putLong("lastSyncAt", System.currentTimeMillis()).apply()
    }

    private fun rejected(code: Int) =
        if (code == 401) com.repwise.app.engine.tr("Sign in again to keep backing up.")
        else com.repwise.app.engine.tr("Backup didn't finish. It will try again later.")

    private fun appVersion(): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""

    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    // ---------------------------------------------------------------- phone <-> backup format

    private fun canonical(e: ExerciseEntity) = if (e.isCustom) e.name else I18n.english(e.name)

    /** This phone's data. For upload: only exercises that are custom or used. For merging: the whole library. */
    private suspend fun snapshot(forUpload: Boolean): Backup {
        val dao = repo.backupDao
        val exercises = dao.allExercises()
        val nameOf = exercises.associate { it.id to canonical(it) }
        val workouts = dao.finishedWorkoutsOnce().map { w ->
            BWorkout(
                w.startedAt, w.finishedAt, w.title,
                dao.setsOnce(w.id).mapNotNull { s ->
                    val ex = nameOf[s.exerciseId] ?: return@mapNotNull null
                    BSet(ex, s.exerciseOrder, s.setIndex, s.weightKg, s.reps, s.rir, s.completed, s.targetWeightKg, s.targetReps, s.targetRir, s.supersetGroup, s.dropSet)
                },
                dao.notesOnce(w.id).mapNotNull { n -> nameOf[n.exerciseId]?.let { BNote(it, n.text) } },
            )
        }
        val feedback = dao.allFeedback().mapNotNull { f -> nameOf[f.exerciseId]?.let { BFeedback(it, f.kind.name, f.createdAt) } }
        val routines = training.routines.value.map { r ->
            BRoutine(r.id, r.name, r.items.mapNotNull { i -> nameOf[i.exerciseId]?.let { BRoutineItem(it, i.sets, i.reps) } })
        }
        val used = (workouts.flatMap { w -> w.sets.map { it.exercise } } + feedback.map { it.exercise } +
            routines.flatMap { r -> r.items.map { it.exercise } }).toSet()
        val exList = exercises.filter { !forUpload || it.isCustom || canonical(it) in used }.map { e ->
            BExercise(canonical(e), e.muscle.name, e.equipType.name, e.isCompound, e.incrementKg, e.isCustom)
        }
        return Backup(
            createdAt = System.currentTimeMillis(),
            platform = "android",
            profile = dao.getProfile()?.let { p ->
                BProfile(
                    p.goal.name, p.experience.name, p.daysPerWeek, p.equipment.name, p.bodyweightKg, p.sessionMinutes,
                    p.useLbs, p.sex, p.age, p.displayName, p.createdAt,
                )
            },
            exercises = exList,
            workouts = workouts,
            // The body log stays on this phone: it isn't sent to the server (privacy: less sensitive data stored).
            body = if (forUpload) emptyList() else dao.bodyLogOnce().map { BBody(it.metric, it.value, it.takenAt) },
            feedback = feedback,
            routines = routines,
            deleted = Tombstones.all().let { t -> if (forUpload) t.filterNot { it.startsWith("b:") }.toSet() else t },
            program = training.program.value?.let { BProgram(it.id, it.daysPerWeek, it.startedAt, it.completed, it.together) },
            trial = training.trial.value?.let { BTrial(it.programId, it.startedAt, it.workouts) },
            shelf = training.shelf.value,
        )
    }

    /** Applies a backup to this phone. Returns how many workouts were added. */
    /** Brings in workouts from a CSV import (same merge as a backup: nothing is overwritten, duplicates are skipped). */
    /** Start times of every workout on this phone (to tell which posts' workouts are missing). */
    suspend fun workoutStarts(): Set<Long> = snapshot(forUpload = false).workouts.mapTo(HashSet()) { it.startedAt }

    suspend fun import(b: Backup): Int {
        val n = merge(b)
        syncSoon()
        return n
    }

    private suspend fun merge(remote: Backup): Int {
        val dao = repo.backupDao
        val plan = BackupMerge.plan(snapshot(forUpload = false), BackupMerge.renamed(remote, training.joinedNames()))
        if (!plan.isEmpty) {
            for (e in plan.addExercises) {
                val muscle = runCatching { Muscle.valueOf(e.muscle) }.getOrNull() ?: continue
                val equip = runCatching { EquipType.valueOf(e.equip) }.getOrNull() ?: continue
                dao.insertExercise(ExerciseEntity(name = e.name, muscle = muscle, equipType = equip, isCompound = e.compound, incrementKg = e.incrementKg, isCustom = true))
            }
            val idOf = dao.allExercises().associate { canonical(it).lowercase() to it.id }
            for (w in plan.addWorkouts) {
                val sets = w.sets.mapNotNull { s ->
                    val id = idOf[s.exercise.lowercase()] ?: return@mapNotNull null
                    SetEntity(
                        workoutId = 0, exerciseId = id, exerciseOrder = s.order, setIndex = s.index, weightKg = s.weightKg,
                        reps = s.reps, rir = s.rir, completed = s.completed, targetWeightKg = s.targetWeightKg,
                        targetReps = s.targetReps, targetRir = s.targetRir, supersetGroup = s.superset, dropSet = s.drop,
                    )
                }
                if (sets.isEmpty()) continue
                val notes = w.notes.mapNotNull { n -> idOf[n.exercise.lowercase()]?.let { CoachNoteEntity(0, it, n.text) } }
                dao.insertFullWorkout(WorkoutEntity(title = w.title, startedAt = w.startedAt, finishedAt = w.finishedAt ?: w.startedAt), sets, notes)
            }
            for (t in plan.deleteWorkouts) dao.workoutsStartedAt(t).forEach { if (it.finishedAt != null) dao.deleteWorkout(it.id) }
            for (b in plan.addBody) dao.insertBody(BodyLogEntity(metric = b.metric, value = b.value, takenAt = b.takenAt))
            for (b in plan.deleteBody) dao.deleteBodyAt(b.metric, b.takenAt)
            for (f in plan.addFeedback) {
                val id = idOf[f.exercise.lowercase()] ?: continue
                val kind = runCatching { FeedbackKind.valueOf(f.kind) }.getOrNull() ?: continue
                dao.insertFeedback(FeedbackEntity(exerciseId = id, kind = kind, createdAt = f.createdAt))
            }
            training.applyRestoredRoutines(
                plan.addRoutines.map { r -> Routine(r.id, r.name, r.items.mapNotNull { i -> idOf[i.exercise.lowercase()]?.let { RoutineItem(it, i.sets, i.reps) } }) },
                plan.deleteRoutines.toSet(),
            )
            plan.profile?.let { p ->
                runCatching {
                    ProfileEntity(
                        goal = Goal.valueOf(p.goal), experience = Experience.valueOf(p.experience), daysPerWeek = p.daysPerWeek,
                        equipment = Equipment.valueOf(p.equipment), bodyweightKg = p.bodyweightKg, sessionMinutes = p.sessionMinutes,
                        useLbs = p.useLbs, sex = p.sex, age = p.age, displayName = p.displayName, createdAt = p.createdAt,
                    )
                }.getOrNull()?.let { dao.upsertProfile(it) }
            }
            plan.program?.let { p -> training.setProgram(com.repwise.app.engine.ActiveProgram(p.id, p.daysPerWeek, p.startedAt, p.completed, p.together)) }
            if (plan.addShelf.isNotEmpty()) training.addToShelf(plan.addShelf)
            plan.trial?.let { t -> training.setTrial(com.repwise.app.engine.ProgramTrial(t.programId, t.startedAt, t.workouts)) }
        }
        Tombstones.replace(plan.tombstones)
        return plan.addWorkouts.size
    }

    companion object {
        @Volatile var instance: BackupManager? = null
            private set
        private val OFFLINE get() = com.repwise.app.engine.tr("Waiting for a connection to back up.")
        private val RETRY get() = com.repwise.app.engine.tr("Backup didn't finish. It will try again later.")
    }
}
