package com.repwise.app

import com.repwise.app.engine.tr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.repwise.app.auth.Account
import com.repwise.app.auth.AccountStore
import com.repwise.app.auth.GoogleAuth
import com.repwise.app.auth.SignInResult
import com.repwise.app.data.join
import com.repwise.app.data.joinOffers
import com.repwise.app.data.undoJoin
import com.repwise.app.data.ProfileEntity
import com.repwise.app.legal.LegalStore
import com.repwise.app.data.RepWiseRepository
import com.repwise.app.data.SetEntity
import com.repwise.app.data.WorkoutEntity
import com.repwise.app.data.TrainingStore
import com.repwise.app.engine.BlockStatus
import com.repwise.app.engine.CoachQA
import com.repwise.app.engine.CsvExport
import com.repwise.app.engine.E1rmPoint
import com.repwise.app.engine.GoalStatus
import com.repwise.app.engine.Goals
import com.repwise.app.engine.LoggedSet
import com.repwise.app.engine.MonthlyRecap
import com.repwise.app.engine.PersonalRecord
import com.repwise.app.engine.ProgramBlock
import com.repwise.app.engine.Programs
import com.repwise.app.engine.ProgressionEngine
import com.repwise.app.engine.Recaps
import com.repwise.app.engine.Records
import com.repwise.app.engine.Streak
import com.repwise.app.engine.Streaks
import com.repwise.app.engine.StrengthGoal
import com.repwise.app.model.Muscle
import java.time.LocalDate
import java.time.ZoneId
import com.repwise.app.engine.ExerciseInfo
import com.repwise.app.engine.PlannedExercise
import com.repwise.app.engine.SessionOptions
import com.repwise.app.engine.SessionPlanner
import com.repwise.app.engine.StatsCalculator
import com.repwise.app.engine.Units
import com.repwise.app.engine.StatsState
import com.repwise.app.engine.WorkoutPlan
import com.repwise.app.model.EquipType
import com.repwise.app.model.Equipment
import com.repwise.app.model.FeedbackKind
import com.repwise.app.model.Joint
import com.repwise.app.ui.fmtKg
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ProfileLoad {
    data object Loading : ProfileLoad
    data class Ready(val profile: ProfileEntity?) : ProfileLoad
}

data class HistoryItem(
    val workout: WorkoutEntity,
    val durationMin: Long,
    val volumeKg: Double,
    val setCount: Int,
    val lines: List<String>,
    /** Exercise names in the order they were done (for the short history row). */
    val exercises: List<String> = emptyList(),
)

/** Today-only choices from the Coach screen. Cleared when a workout is finished. */
data class SessionChoices(
    val feelingOff: Boolean = false,
    /** Body areas to leave out today. Session-only: never written to disk. */
    val avoid: Set<Joint> = emptySet(),
    val swaps: Map<Long, Long> = emptyMap(),
    val loadAdjust: Map<Long, Int> = emptyMap(),
    /** Bumped when the phone's language changes so the plan is rebuilt in the new language. */
    val language: String = "",
)

data class SwapChoice(val exercise: ExerciseInfo, val preview: String, val best: Boolean = false)

data class GoalView(val goal: StrengthGoal, val name: String, val status: GoalStatus)

data class ChatLine(val fromUser: Boolean, val text: String)

/** Shown after finishing a workout: new personal records, new badges, and a summary for the share card. */
data class Celebration(
    val records: List<PersonalRecord>,
    val share: ShareSummary,
    val badges: List<com.repwise.app.engine.EarnedBadge> = emptyList(),
    /** The post-workout story: a few plain sentences about what you did. */
    val story: List<String> = emptyList(),
    val facts: com.repwise.app.engine.WorkoutFacts? = null,
    /** The workout summary, ready to post to the public feed. */
    val post: org.json.JSONObject? = null,
    /** First names of the people you trained with live (for the "Trained together" card). */
    val together: List<String> = emptyList(),
    /** The program this workout finished: its piece goes on the shelf. */
    val finished: com.repwise.app.engine.ShelfPiece? = null,
    /** What you earned, in the order it is shown after the summary: your week, strength goals, your best new badge. */
    val wins: List<com.repwise.app.engine.Win> = emptyList(),
)

data class ProgramView(
    val program: com.repwise.app.engine.TrainingProgram,
    val active: com.repwise.app.engine.ActiveProgram,
    val progress: com.repwise.app.engine.ProgramProgress,
    /** A Pro program while Pro is off: kept, but the coach picks your days until you're Pro again. */
    val locked: Boolean,
    /** In the free trial: workouts left. */
    val trialWorkoutsLeft: Int? = null,
)

data class ShareSummary(val title: String, val subtitle: String, val lines: List<String>, val records: List<String>)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repo: RepWiseRepository,
    private val accounts: AccountStore? = null,
    private val legal: LegalStore? = null,
    private val training: TrainingStore? = null,
    private val billing: com.repwise.app.billing.ProBilling? = null,
    private val backup: com.repwise.app.sync.BackupManager? = null,
    private val partner: com.repwise.app.partner.PartnerManager? = null,
    private val friends: com.repwise.app.partner.FriendsManager? = null,
) : ViewModel() {

    // ---------------------------------------------------------------- partner mode

    val partnerState: StateFlow<com.repwise.app.partner.PartnerState> =
        partner?.state ?: MutableStateFlow(com.repwise.app.partner.PartnerState())
    val liveState: StateFlow<com.repwise.app.partner.LiveState?> = partner?.live ?: MutableStateFlow(null)
    val partnerLinkedAt: Long get() = partner?.linkedAt ?: 0

    /** Your fair-fight score this month, from your full history (shown right away, sent to your partner). */
    private val _myFairScore = MutableStateFlow<com.repwise.app.engine.FairScore?>(null)
    val myFairScore: StateFlow<com.repwise.app.engine.FairScore?> = _myFairScore


    fun refreshPartner() { partner?.refresh() }
    fun createCrewInvite(fresh: Boolean = false) { partner?.createInvite(fresh) }
    fun joinCrew(code: String) { partner?.join(code) }
    fun dismissCrewWelcome() { partner?.dismissWelcome() }
    fun setShareSummaries(on: Boolean) { partner?.setShareSummaries(on) }
    fun leaveCrew() { partner?.leaveCrew() }
    /** After Pro ends: who stays active in the crew (the owner's choice). */
    fun keepInCrew(ids: List<String>) { partner?.keep(ids) }
    /** Paused in someone's crew: leave it and start your own. */
    fun startOwnCrew() { partner?.startOwn() }

    /** Signs every other phone out of this account. The number of phones, or null when it didn't work. */
    suspend fun signOutOthers(context: android.content.Context): Int? {
        val t = accounts?.sessionToken ?: return null
        val r = com.repwise.app.auth.IroncueApi.signOutOthers(t) as? com.repwise.app.auth.IroncueApi.Result.Ok ?: return null
        accounts?.let { com.repwise.app.push.Push.register(context.applicationContext, it) }   // notifications stay on here
        return r.value
    }
    fun removeCrewMember(id: String) { partner?.removeMember(id) }
    fun setCrewGoal(goal: Int) { partner?.setWeeklyGoal(goal) }
    /** On: the crew sees your workouts left this week. It follows your own weekly goal. */
    fun setCrewStatus(on: Boolean) { partner?.setCrewStatus(if (on) (currentProfile?.daysPerWeek ?: 3).coerceIn(1, 7) else null) }
    fun setPendingJoinCode(code: String?) { partner?.setPendingCode(code) }
    fun clearPartnerMessage() { partner?.clearMessage() }
    fun cheer(emoji: String) { partner?.cheer(emoji) }
    fun react(emoji: String, to: String, exercise: String, set: Int?) { partner?.cheer(emoji, to, exercise, set) }
    fun leaveLive() { partner?.leaveAfterWorkout() }

    /** English (or custom) name, so the partner's app can show it in their language. */
    /** Muscles a list of (English) exercise names works, for the small bodies on programs and days. */
    fun heatOfNames(names: List<String>): Map<String, Double> {
        val want = names.map { it.lowercase() }.toSet()
        return com.repwise.app.ui.heatOf(exercises.value.filter { (canonicalName(it.id) ?: it.name).lowercase() in want }.map { it.toInfo() })
    }

    /** Exercises in today's plan that "avoid an area" would change. */
    fun changedByAvoiding(joints: Set<com.repwise.app.model.Joint>): List<String> =
        if (joints.isEmpty()) emptyList() else plan.value?.items.orEmpty().filter { com.repwise.app.engine.SessionPlanner.loadsAvoided(it.exercise, joints) }.map { it.exercise.name }

    private fun canonicalName(exerciseId: Long): String? = exercises.value.firstOrNull { it.id == exerciseId }?.let {
        if (it.isCustom) it.name else com.repwise.app.engine.I18n.english(it.name)
    }

    /** Starts today's workout if none is running, then opens a live session for both of you. */
    fun startTrainTogether(onStarted: () -> Unit) = viewModelScope.launch {
        if (activeWorkout.value == null) {
            val p = _plan.value
            if (p != null) startTagged(p) else repo.startEmpty()
        }
        val sets = kotlinx.coroutines.withTimeoutOrNull(3_000) { activeSets.first { it.isNotEmpty() } } ?: activeSets.value
        val plan = sets.groupBy { it.exerciseOrder }.toSortedMap().values.mapNotNull { g ->
            canonicalName(g.first().exerciseId)?.let { com.repwise.app.auth.IroncueApi.LivePlanItem(it, g.size) }
        }
        val title = kotlinx.coroutines.withTimeoutOrNull(1_000) { activeWorkout.first { it != null } }?.title ?: tr("Train together")
        partner?.startLive(title, plan) { viewModelScope.launch { onStarted() } }
    }

    /**
     * Joins your crew's live session. By default you do your own workout (your own program) and see each
     * other's sets live. [theirs] = "Join their workout": their exercises with your own weights, logged as
     * an extra session (your program waits).
     */
    fun joinTrainTogether(session: com.repwise.app.auth.IroncueApi.LiveSession, theirs: Boolean, onJoined: () -> Unit) =
        joinTrainTogether(session, if (theirs) JoinChoice.Theirs(true) else if (activeWorkout.value == null) JoinChoice.Plan else JoinChoice.Keep, onJoined)

    /** Joins your crew's live session with the workout you picked (see [JoinChoice]). */
    fun joinTrainTogether(session: com.repwise.app.auth.IroncueApi.LiveSession, choice: JoinChoice, onJoined: () -> Unit) = viewModelScope.launch {
        partner?.join(session)
        setUpJoined(session, choice, countAsProgram = false, friend = false)
        onJoined()
    }

    /**
     * Which workout you do when you join someone:
     * - [Theirs]: their exercises with your own weights (an extra session; your program waits), from where they are
     *   now or from the beginning. A workout you have open with nothing logged is replaced.
     * - [Plan] / [Routine] / [Empty]: your own workout side by side (only when nothing is open).
     * - [Keep]: the workout you have open. [Append]: keep it and add their exercises after yours.
     */
    sealed interface JoinChoice {
        data class Theirs(val fromStart: Boolean) : JoinChoice
        data object Plan : JoinChoice
        data class Routine(val id: Long) : JoinChoice
        data object Empty : JoinChoice
        data object Keep : JoinChoice
        data object Append : JoinChoice
    }

    /** What you train when you start training together (when no workout is open yet). */
    sealed interface StartChoice {
        data object Plan : StartChoice
        data class Routine(val id: Long) : StartChoice
        data object Empty : StartChoice
    }

    /**
     * Train together: start your workout (if none is open) and invite friends or crew to it. They join without asking.
     * Works even when you're hidden from everyone else (only the people you invite can see it).
     */
    fun inviteToTrain(userIds: List<String>, start: StartChoice?, onStarted: () -> Unit) = viewModelScope.launch {
        if (activeWorkout.value == null) {
            when (val c = start ?: StartChoice.Plan) {
                StartChoice.Plan -> { val p = _plan.value; if (p != null) startTagged(p) else repo.startEmpty() }
                is StartChoice.Routine -> routines.value.firstOrNull { it.id == c.id }?.let { repo.startRoutine(it) } ?: repo.startEmpty()
                StartChoice.Empty -> repo.startEmpty()
            }
        }
        val sets = kotlinx.coroutines.withTimeoutOrNull(3_000) { activeSets.first { it.isNotEmpty() } } ?: activeSets.value
        val plan = sets.groupBy { it.exerciseOrder }.toSortedMap().values.mapNotNull { g ->
            canonicalName(g.first().exerciseId)?.let { com.repwise.app.auth.IroncueApi.LivePlanItem(it, g.size) }
        }
        val title = kotlinx.coroutines.withTimeoutOrNull(1_000) { activeWorkout.first { it != null } }?.title ?: tr("Train together")
        onStarted()
        if (userIds.isNotEmpty()) friends?.invite(userIds, title, plan)
    }

    /** Sets your workout up for a session you just joined (the live channel is already opening). */
    private suspend fun setUpJoined(session: com.repwise.app.auth.IroncueApi.LiveSession, choice: JoinChoice, countAsProgram: Boolean, friend: Boolean) {
        val name = session.hostName.ifBlank { if (friend) tr("Your friend") else tr("Your partner") }
        val open = activeWorkout.value
        when (choice) {
            JoinChoice.Keep -> following = null
            JoinChoice.Append -> {
                // Your logged sets stay; their exercises come next (ones you already have aren't added twice).
                val byName = HashMap<String, Long>()
                exercises.value.forEach { e -> byName.putIfAbsent((canonicalName(e.id) ?: e.name).lowercase(), e.id) }
                val have = activeSets.value.map { it.exerciseId }.toSet()
                val ids = session.plan.mapNotNull { byName[it.exercise.lowercase()] }.filter { it !in have }.distinct()
                val w = open ?: run { repo.startEmpty(); kotlinx.coroutines.withTimeoutOrNull(2_000) { activeWorkout.first { it != null } } }
                if (w != null) ids.forEach { repo.addExercise(w.id, it) }
                following = session.id
            }
            JoinChoice.Plan -> { if (open == null) { val p = _plan.value; if (p != null) startTagged(p) else repo.startEmpty() }; following = null }
            is JoinChoice.Routine -> { if (open == null) routines.value.firstOrNull { it.id == choice.id }?.let { repo.startRoutine(it) } ?: repo.startEmpty(); following = null }
            JoinChoice.Empty -> { if (open == null) repo.startEmpty(); following = null }
            is JoinChoice.Theirs -> {
                var stillOpen = open != null
                // A workout with nothing logged yet is replaced. Logged sets are never deleted.
                if (open != null && activeSets.value.none { it.completed }) {
                    repo.deleteWorkout(open.id)
                    if (open.id == training?.programWorkoutId) training.programWorkoutId = -1
                    stillOpen = false
                }
                if (stillOpen) { following = session.id; return }
                if (session.plan.isEmpty()) { repo.startEmpty(); following = session.id; return }
                // Their workout, where they are now (or from the start), with your own weights.
                val hostAt = kotlinx.coroutines.withTimeoutOrNull(4_000) {
                    liveState.first { it?.session?.id == session.id && it.connected }
                }?.let { l ->
                    com.repwise.app.engine.FriendTraining.hostIndex(session.plan.map { it.exercise },
                        l.events.map { com.repwise.app.engine.FriendTraining.Mark(it.type, it.userId, it.exercise, it.index) }, session.hostId)
                } ?: 0
                val (order, missed) = com.repwise.app.engine.FriendTraining.joinOrder(session.plan, hostAt, choice.fromStart)
                val join = com.repwise.app.engine.ProgramCatalog.joinPlan(name, order.map { it.exercise to it.sets })
                val p = repo.generatePlan(choices.value.toOptions().copy(programDay = join, forcedDay = null))
                val id = if (p != null) repo.startFromPlan(p) else repo.startEmpty()
                if (countAsProgram && activeProgram.value != null) training?.programWorkoutId = id
                following = session.id
                if (missed > 0) _livePrompt.value = tr("You start where {0} is. Warm up first; the {1} exercises you missed are at the end.", name, missed)
            }
        }
    }

    // ---------------------------------------------------------------- training now with friends

    val friendsState: StateFlow<com.repwise.app.partner.FriendsState> =
        friends?.state ?: MutableStateFlow(com.repwise.app.partner.FriendsState())
    fun refreshFriends() { friends?.refresh() }
    fun setFriendVisibility(v: String) { friends?.setVisibility(v) }
    fun setFriendAlerts(on: Boolean) { friends?.setNotify(on) }
    fun setCloseFriend(id: String, close: Boolean) { friends?.setClose(id, close) }
    fun setCloseAuto(on: Boolean) { friends?.setCloseAuto(on) }
    fun hideFriendRequest(userId: String) { friends?.hideRequest(userId) }
    fun undoFriendNo(userId: String) { friends?.undoNo(userId) }
    /** Opens the Invite friends screen (from Community). */
    private val _inviteOpen = MutableStateFlow(false)
    val inviteOpen: StateFlow<Boolean> = _inviteOpen.asStateFlow()
    fun showInvite(open: Boolean) { _inviteOpen.value = open }
    /** The Requests screen is open (from the workout's bell or Community). */
    private val _requestsOpen = MutableStateFlow(false)
    val requestsOpen: StateFlow<Boolean> = _requestsOpen.asStateFlow()
    fun showRequests(open: Boolean) { _requestsOpen.value = open; if (open) friends?.refresh() }
    fun setInvisible(on: Boolean) { friends?.setInvisible(on) }
    fun cancelFriendRequest(sessionId: String) { friends?.cancelAsk(sessionId) }
    fun clearFriendsMessage() { friends?.clearMessage() }

    /** A session opened from a notification: the Friends screen shows it. */
    private val _openFriendSession = MutableStateFlow<String?>(null)
    val openFriendSession: StateFlow<String?> = _openFriendSession.asStateFlow()
    fun openFriendSession(id: String?) { _openFriendSession.value = id; if (id != null) { _friendsOpen.value = true; friends?.refresh() } }
    /** The Friends screen is open. */
    private val _friendsOpen = MutableStateFlow(false)
    val friendsOpen: StateFlow<Boolean> = _friendsOpen.asStateFlow()
    fun showFriends(open: Boolean) { _friendsOpen.value = open }

    /** Host: accept or decline someone asking to join. */
    /** [never]: "No, and don't ask me again". */
    fun answerFriend(userId: String, accept: Boolean, never: Boolean = false) {
        friends?.answer(userId, accept, never) { viewModelScope.launch { sendCurrentExercise(force = true) } }
    }
    /** Privacy: turn someone you said "don't ask again" to back on. */
    fun askAgain(userId: String) { friends?.askAgain(userId) }

    /** You're doing the workout of this session's host (you get told when they move on). */
    private var following: String? = null
    private var joiningFriend = false

    /** "Priya moved on to Barbell Row." while doing a friend's workout, or "Priya finished." */
    private val _livePrompt = MutableStateFlow<String?>(null)
    val livePrompt: StateFlow<String?> = _livePrompt.asStateFlow()
    fun dismissLivePrompt() { _livePrompt.value = null }

    /** What to check before joining: muscles you trained in the last day, and the program day it could count as. */
    data class JoinCheck(val recovery: List<com.repwise.app.model.Muscle>, val programDay: String?, val hostIndex: Int)

    fun joinCheck(session: com.repwise.app.auth.IroncueApi.LiveSession): JoinCheck {
        val byName = exercises.value.associateBy { (canonicalName(it.id) ?: it.name).lowercase() }
        val today = session.plan.mapNotNull { byName[it.exercise.lowercase()]?.muscle }.toSet()
        val since = System.currentTimeMillis() - com.repwise.app.engine.FriendTraining.RECENT_MS
        val muscleOf = exercises.value.associate { it.id to it.muscle }
        val recent = RepWiseRepository.toLogged(completedRows.value).filter { it.startedAt >= since }.mapNotNull { muscleOf[it.exerciseId] }.toSet()
        val day = activeProgram.value?.let { a ->
            com.repwise.app.engine.ProgramCatalog.byId(a.id)?.let { p -> com.repwise.app.engine.ProgramCatalog.progress(p, a).takeIf { !it.finished }?.day?.title }
        }
        val live = liveState.value?.takeIf { it.session.id == session.id }
        val marks = live?.events.orEmpty().map { com.repwise.app.engine.FriendTraining.Mark(it.type, it.userId, it.exercise, it.index) }
        return JoinCheck(
            com.repwise.app.engine.FriendTraining.recoveryOverlap(today, recent), day,
            com.repwise.app.engine.FriendTraining.hostIndex(session.plan.map { it.exercise }, marks, session.hostId),
        )
    }

    /** Ask to join a friend's session; once they accept, [onJoined] runs (after the workout is set up). */
    fun askToJoinFriend(
        session: com.repwise.app.auth.IroncueApi.LiveSession, theirs: Boolean, fromStart: Boolean, countAsProgram: Boolean, onJoined: () -> Unit,
    ) = askToJoinFriend(session, if (theirs) JoinChoice.Theirs(fromStart) else if (activeWorkout.value == null) JoinChoice.Plan else JoinChoice.Keep, countAsProgram, onJoined)

    fun askToJoinFriend(session: com.repwise.app.auth.IroncueApi.LiveSession, choice: JoinChoice, countAsProgram: Boolean, onJoined: () -> Unit) {
        friends?.ask(session) { accepted ->
            viewModelScope.launch {
                joiningFriend = true
                try {
                    partner?.join(accepted, friend = true)
                    setUpJoined(accepted, choice, countAsProgram, friend = true)
                    onJoined()
                } finally {
                    joiningFriend = false
                }
            }
        }
    }

    /** The exercise you're on now (its English name and place), for friends doing your workout. */
    private var lastExerciseSent: String? = null
    private fun sendCurrentExercise(force: Boolean = false) {
        val l = liveState.value ?: return
        if (!l.connected) return
        val sets = activeSets.value
        val order = sets.firstOrNull { !it.completed }?.exerciseOrder ?: return
        val first = sets.firstOrNull { it.exerciseOrder == order } ?: return
        val name = canonicalName(first.exerciseId) ?: return
        val index = sets.map { it.exerciseOrder }.distinct().sorted().indexOf(order).coerceAtLeast(0)
        val key = "${l.session.id}:$name:$index"
        if (!force && key == lastExerciseSent) return
        lastExerciseSent = key
        partner?.sendExercise(name, index)
    }

    // These must be declared before the init blocks below: viewModelScope runs on Main.immediate, so a launch in an
    // init block starts running right away and would read them while still null (crash on every app start).
    val activeWorkout: StateFlow<WorkoutEntity?> =
        repo.activeWorkout.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val activeSets: StateFlow<List<SetEntity>> = repo.activeWorkout
        .flatMapLatest { w -> if (w == null) flowOf(emptyList()) else repo.setsFor(w.id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The clock started (a set logged or Start tapped) for the active workout. */
    private val _clockStarted = MutableStateFlow(false)
    val clockStarted: StateFlow<Boolean> = combine(_clockStarted, activeSets) { tapped, sets -> com.repwise.app.engine.WorkoutClock.started(sets.any { it.completed }, tapped) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        // A workout started: friends who may see you can ask to join. A workout ended: your session ends.
        viewModelScope.launch {
            activeWorkout.map { it?.id }.distinctUntilChanged().drop(1).collect { id ->
                if (id == null) { friends?.onWorkoutEnded(); following = null; _livePrompt.value = null; _clockStarted.value = false; return@collect }
                // Building a workout isn't training: friends see you once the clock starts (first set or Start).
                _clockStarted.value = false
                if (joiningFriend || liveState.value != null) return@collect
                val sets = kotlinx.coroutines.withTimeoutOrNull(3_000) { activeSets.first { it.isNotEmpty() } } ?: activeSets.value
                if (sets.any { it.completed }) { _clockStarted.value = true; goLive() }
            }
        }
        // Training live: tell the others which exercise you're on.
        viewModelScope.launch {
            combine(activeSets, liveState.map { it?.connected == true }.distinctUntilChanged()) { _, c -> c }.collect { c -> if (c) sendCurrentExercise() }
        }
        // Doing a friend's workout: prompts when they move on, skip, or finish.
        viewModelScope.launch {
            var seen = 0
            var session: String? = null
            liveState.collect { l ->
                if (l == null || !l.friend) { seen = 0; session = null; return@collect }
                if (session != l.session.id) { session = l.session.id; seen = l.events.size; return@collect }
                val fresh = l.events.drop(seen)
                seen = l.events.size
                val me = partnerState.value.myId ?: accounts?.userId
                for (e in fresh) {
                    if (e.userId == me) continue
                    if (e.type == "finish" && e.userId == l.session.hostId && l.session.hostId != me) {
                        _livePrompt.value = tr("{0} finished. Keep going, your workout is yours.", e.name.ifBlank { l.session.hostName })
                        continue
                    }
                    if (following != l.session.id) continue
                    val mine = activeSets.value.firstOrNull { !it.completed }?.let { canonicalName(it.exerciseId) }
                    com.repwise.app.engine.FriendTraining.prompt(
                        com.repwise.app.engine.FriendTraining.Mark(e.type, e.userId, e.exercise, e.index), l.session.hostId, l.session.hostName, mine,
                    )?.let { _livePrompt.value = it }
                }
            }
        }
    }

    /**
     * Runs and rides from Health Connect count toward the crew goal: the last week's are shared with the crew (time,
     * sport and distance only), once each, when sharing is on.
     */
    fun syncCardio(context: android.content.Context) = viewModelScope.launch {
        val ps = partnerState.value
        if (ps.crew == null || !ps.shareSummaries) return@launch
        val prefs = context.getSharedPreferences("cardio", android.content.Context.MODE_PRIVATE)
        val sent = prefs.getStringSet("sent", emptySet()).orEmpty()
        val since = System.currentTimeMillis() - 7L * 86_400_000
        val found = com.repwise.app.health.HealthSync.readCardio(context, since)
        val fresh = found.filter { it.startMs.toString() !in sent }
        for (c in fresh) {
            partner?.postSummary(org.json.JSONObject()
                .put("kind", "cardio").put("sport", c.sport).put("startedAt", c.startMs).put("finishedAt", c.endMs)
                .put("minutes", ((c.endMs - c.startMs) / 60_000).toInt())
                .apply { c.distanceKm?.let { put("distanceKm", it) } })
        }
        if (fresh.isNotEmpty()) {
            // Remember the last month only.
            val keep = (sent + fresh.map { it.startMs.toString() }).filter { (it.toLongOrNull() ?: 0) > System.currentTimeMillis() - 30L * 86_400_000 }.toSet()
            prefs.edit().putStringSet("sent", keep).apply()
        }
    }

    /** Push notifications: this phone's token goes to the server while signed in. */
    fun registerPush(context: android.content.Context) { accounts?.let { com.repwise.app.push.Push.register(context.applicationContext, it) } }

    // ---------------------------------------------------------------- backup

    /** Signed in, backup on, and the first look for a backup hasn't finished: hold setup questions briefly. */
    val lookingForBackup: StateFlow<Boolean> =
        (backup?.checked ?: MutableStateFlow(true)).map { checked ->
            !checked && accounts?.sessionToken != null && backup?.status?.value?.enabled == true
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val backupStatus: StateFlow<com.repwise.app.sync.BackupStatus> =
        backup?.status ?: MutableStateFlow(com.repwise.app.sync.BackupStatus(enabled = false))

    /** Signed in, and not yet asked whether to back up. */
    val backupQuestion: StateFlow<Boolean> = backup?.needsChoice ?: MutableStateFlow(false)
    fun setBackupEnabled(on: Boolean) { backup?.setEnabled(on) }
    fun backupNow() { backup?.syncSoon(0) }
    fun clearRestoredNotice() { backup?.clearRestoredNotice() }

    // ---------------------------------------------------------------- legal & safety

    val termsAccepted: StateFlow<Boolean> = legal?.accepted ?: MutableStateFlow(true)
    val termsAcceptedBefore: StateFlow<Boolean> = legal?.acceptedBefore ?: MutableStateFlow(true)
    val healthCheckDone: StateFlow<Boolean> = legal?.healthCheckDone ?: MutableStateFlow(true)
    val clearanceAdvised: StateFlow<Boolean> = legal?.clearanceAdvised ?: MutableStateFlow(false)

    fun acceptTerms() { legal?.accept(); syncTerms() }

    /** Saves the acceptance on the account (once per terms version), so a reinstall doesn't ask again. */
    fun syncTerms() {
        val token = accounts?.sessionToken ?: return
        val l = legal ?: return
        if (!l.accepted.value || l.synced) return
        viewModelScope.launch {
            if (com.repwise.app.auth.IroncueApi.acceptTerms(token, com.repwise.app.legal.LegalText.VERSION) is com.repwise.app.auth.IroncueApi.Result.Ok) l.markSynced()
        }
    }
    fun completeHealthCheck(clearanceAdvised: Boolean) { legal?.completeHealthCheck(clearanceAdvised) }
    fun retakeHealthCheck() { legal?.resetHealthCheck() }

    /** Account → Delete account and all data: workouts, profile, feedback, account and consents. */
    fun deleteAllData(context: android.content.Context) = viewModelScope.launch {
        // Delete the server account first: if that fails, keep everything so the user can try again.
        accounts?.sessionToken?.let { token ->
            when (val r = com.repwise.app.auth.IroncueApi.deleteAccount(token)) {
                is com.repwise.app.auth.IroncueApi.Result.Ok -> Unit
                is com.repwise.app.auth.IroncueApi.Result.Rejected ->
                    if (r.code != 401) { _authMessage.value = tr("Couldn't delete your Ironcue account. Please try again."); return@launch }
                com.repwise.app.auth.IroncueApi.Result.Offline -> {
                    _authMessage.value = tr("Connect to the internet to delete your Ironcue account, then try again. Nothing was deleted.")
                    return@launch
                }
            }
        }
        _authMessage.value = null
        forgetMine(context)
        backup?.reset(clearTombstones = true)
        partner?.reset()
        friends?.reset()
        com.repwise.app.ui.Photos.clear()
        billing?.clearServerPro()
        repo.deleteAllPersonalData()
        com.repwise.app.notify.Notifier.clear(context)
        com.repwise.app.ui.PlatePrefs.clear(context)
        com.repwise.app.widget.WidgetData.clear(context)
        com.repwise.app.health.HealthSync.setEnabled(context, false)
        com.repwise.app.widget.WidgetData.refresh(context)
        GoogleAuth.signOut(context)
        accounts?.clear()
        legal?.clear()
        training?.clear()
        _chat.value = emptyList()
        _restEndsAt.value = null
        resetChoices()
    }


    // ---------------------------------------------------------------- account (Google sign-in)

    val account: StateFlow<Account?> = accounts?.account ?: MutableStateFlow(null)

    val loginSkipped: StateFlow<Boolean> = accounts?.skipped ?: MutableStateFlow(true)

    fun skipLogin() {
        _authMessage.value = null
        accounts?.skip()
    }

    private val _authMessage = MutableStateFlow<String?>(null)
    val authMessage: StateFlow<String?> = _authMessage.asStateFlow()
    private val _signingIn = MutableStateFlow(false)
    /** True while the Google sheet is open or the server is confirming the sign-in. */
    val signingIn: StateFlow<Boolean> = _signingIn.asStateFlow()

    /** [activityContext] must be the Activity (Compose's LocalContext). */
    fun signInWithGoogle(activityContext: android.content.Context, onDone: () -> Unit = {}) = viewModelScope.launch {
        if (_signingIn.value) return@launch
        _authMessage.value = null
        _signingIn.value = true
        try { signInWithGoogleNow(activityContext, onDone) } finally { _signingIn.value = false }
    }

    private suspend fun signInWithGoogleNow(activityContext: android.content.Context, onDone: () -> Unit) {
        val g = if (com.repwise.app.auth.IroncueApi.TEST) SignInResult.Success(com.repwise.app.auth.Account("sam@example.com", "Sam", null), "test") else GoogleAuth.signIn(activityContext)
        when (val r = g) {
            is SignInResult.Success -> {
                val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
                when (val api = com.repwise.app.auth.IroncueApi.signInWithGoogle(r.idToken, device)) {
                    is com.repwise.app.auth.IroncueApi.Result.Ok -> {
                        accounts?.sessionToken = api.value.token
                        accounts?.userId = api.value.userId.takeIf { it.isNotBlank() }
                        accounts?.save(r.account)
                        val v = api.value.termsVersion
                        if (v == com.repwise.app.legal.LegalText.VERSION) legal?.acceptedOnAccount()
                        else { if (v != null) legal?.markAcceptedBefore(); syncTerms() }
                        backup?.reset()
                        backup?.syncSoon(0)   // restores a previous backup on a new phone
                        partner?.refresh()
                        friends?.refresh()
                        accounts?.let { com.repwise.app.push.Push.register(activityContext.applicationContext, it) }
                        billing?.refreshServerPro()
                        onDone()
                    }
                    is com.repwise.app.auth.IroncueApi.Result.Rejected -> {
                        GoogleAuth.signOut(activityContext)
                        _authMessage.value = tr("Ironcue couldn't confirm your Google sign-in. Please try again.") +
                            " (" + tr("code {0}", api.code.toString()) + ")"
                    }
                    com.repwise.app.auth.IroncueApi.Result.Offline -> {
                        // Still signed in on this phone; the server account is created next time you sign in online.
                        accounts?.sessionToken = null
                        accounts?.save(r.account)
                        _authMessage.value = tr("Signed in on this phone. No connection to Ironcue right now, so sign in again later to link your account.")
                        onDone()
                    }
                }
            }
            is SignInResult.Failed -> _authMessage.value = r.message
            SignInResult.Cancelled -> Unit
        }
    }

    fun signOut(context: android.content.Context) = viewModelScope.launch {
        backup?.sync()   // last backup before signing out
        com.repwise.app.push.Push.unregister(context.applicationContext, accounts?.sessionToken)
        friends?.reset()
        com.repwise.app.ui.Photos.clear()
        accounts?.sessionToken?.let { com.repwise.app.auth.IroncueApi.signOut(it) }   // best effort
        backup?.reset()
        partner?.reset()
        billing?.clearServerPro()
        GoogleAuth.signOut(context)
        accounts?.clear()
        forgetMine(context)
    }

    fun clearAuthMessage() { _authMessage.value = null }

    /** Back from step 2 (Health & safety) to step 1 (Sign in). */
    fun backToSignIn(context: android.content.Context) = viewModelScope.launch {
        if (accounts?.account?.value != null) GoogleAuth.signOut(context)
        accounts?.clear()
        forgetMine(context)
    }


    val profile: StateFlow<ProfileLoad> = repo.profile
        .map<ProfileEntity?, ProfileLoad> { ProfileLoad.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfileLoad.Loading)

    private val currentProfile: ProfileEntity? get() = (profile.value as? ProfileLoad.Ready)?.profile

    /** kg or lb. Mirrors the profile into the app-wide [Units] setting. */
    val useLbs: StateFlow<Boolean> = repo.profile
        .map { (it?.useLbs == true).also { lbs -> Units.lbs = lbs } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val language = MutableStateFlow(com.repwise.app.engine.I18n.lang)

    /** Exercises with names in the phone's language (the database keeps the English name). */
    private val localizedExercises = combine(repo.exercises, language) { list, _ -> list.map { it.localized() } }

    val exercises = localizedExercises.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _plan = MutableStateFlow<WorkoutPlan?>(null)
    val plan: StateFlow<WorkoutPlan?> = _plan.asStateFlow()
    /** Shown on the Today screen until the first plan of this launch is ready. */
    val planPreview: com.repwise.app.data.TrainingStore.PlanPreview? = training?.planPreview

    private val _choices = MutableStateFlow(SessionChoices())
    val choices: StateFlow<SessionChoices> = _choices.asStateFlow()

    val activeNotes: StateFlow<Map<Long, String>> = repo.activeWorkout
        .flatMapLatest { w -> if (w == null) flowOf(emptyList()) else repo.notesFor(w.id) }
        .map { notes -> notes.associate { it.exerciseId to it.text } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val history: StateFlow<List<HistoryItem>> = combine(
        repo.finishedWorkouts, repo.completedSets, localizedExercises,
    ) { workouts, sets, exercises ->
        val names = exercises.associate { it.id to it.name }
        val byWorkout = sets.groupBy { it.set.workoutId }
        workouts.map { w ->
            val ss = byWorkout[w.id].orEmpty().map { it.set }
            val lines = ss.groupBy { it.exerciseOrder }.toSortedMap().values.map { group ->
                val best = group.maxWith(compareBy<SetEntity>({ it.weightKg }, { it.reps }))
                val bestTxt = if (best.weightKg > 0) "${Units.w(best.weightKg)} × ${best.reps}" else "${best.reps} reps"
                tr("{0}: {1} sets · best {2}", names[group.first().exerciseId] ?: tr("Exercise"), group.size, bestTxt)
            }
            HistoryItem(
                workout = w,
                durationMin = ((w.finishedAt ?: w.startedAt) - w.startedAt) / 60_000,
                volumeKg = ss.sumOf { it.weightKg * it.reps },
                setCount = ss.size,
                lines = lines,
                exercises = ss.groupBy { it.exerciseOrder }.toSortedMap().values.map { names[it.first().exerciseId] ?: tr("Exercise") },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val stats: StateFlow<StatsState> = combine(
        repo.completedSets, localizedExercises, repo.finishedWorkouts, repo.profile,
    ) { sets, exercises, workouts, profile ->
        Units.lbs = profile?.useLbs == true
        StatsCalculator.compute(sets, exercises, workouts, profile)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StatsState())

    private val _restEndsAt = MutableStateFlow<Long?>(null)
    val restEndsAt: StateFlow<Long?> = _restEndsAt.asStateFlow()

    /** Length of the current rest period, for drawing the rest ring. */
    private val _restTotalMs = MutableStateFlow(90_000L)
    val restTotalMs: StateFlow<Long> = _restTotalMs.asStateFlow()

    // Declared before init: the re-plan below reads them immediately.
    private val completedRows = repo.completedSets.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Exercise ids whose how-to pictures show on the workout card (beginners: first 3 times; others: first time).
     * Only finished workouts count, so the pictures stay for the whole of the workout in progress.
     */
    val howToExerciseCounts: StateFlow<Map<Long, Int>> = repo.completedSets.map { rows ->
        com.repwise.app.engine.HowToCard.counts(rows.map { it.set.exerciseId to it.set.workoutId }, excludingWorkout = null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * "First week: 3 workouts" for new people (counted on the phone). Decided once, from the real history: anyone
     * whose first workout is more than a week old never gets it.
     */
    val firstWeek: StateFlow<com.repwise.app.engine.FirstWeek.State?> = repo.completedSets.map { rows ->
        val starts = rows.map { it.startedAt }.distinct()
        val now = System.currentTimeMillis()
        var start = training?.firstWeekStart
        if (start == null) {
            start = com.repwise.app.engine.FirstWeek.startFor(starts, now, null) ?: -1L
            training?.firstWeekStart = start
        }
        // Older workouts showed up later (a restored backup): not new after all.
        if (start >= 0 && starts.any { it < start - com.repwise.app.engine.FirstWeek.LENGTH_MS }) { start = -1L; training?.firstWeekStart = -1L }
        if (start < 0) null else com.repwise.app.engine.FirstWeek.state(start, starts, now)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Pro test switch (test builds only). */
    val testPro: StateFlow<Boolean> = training?.pro ?: MutableStateFlow(true)
    /** Pro is on when Google Play reports an active subscription, or the test switch is on in a test build. */
    val pro: StateFlow<Boolean> = if (training == null) MutableStateFlow(true) else
        combine(testPro, billing?.entitled ?: MutableStateFlow(false), billing?.serverPro ?: MutableStateFlow(false)) { test, paid, account ->
            paid || account || (test && com.repwise.app.BuildConfig.TEST_TOOLS)
        }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    fun setPro(on: Boolean) { training?.setPro(on) }

    val proPlans: StateFlow<List<com.repwise.app.billing.ProBilling.Plan>> = billing?.plans ?: MutableStateFlow(emptyList())
    val proStoreStatus: StateFlow<com.repwise.app.billing.ProBilling.Status> =
        billing?.status ?: MutableStateFlow(com.repwise.app.billing.ProBilling.Status.UNAVAILABLE)
    val proMessage: StateFlow<String?> = billing?.message ?: MutableStateFlow(null)
    fun loadProStore() { billing?.start() }
    fun buyPro(activity: android.app.Activity, plan: com.repwise.app.billing.ProBilling.Plan) { billing?.buy(activity, plan) }
    fun restorePro() { billing?.restore() }
    val proLifetime: StateFlow<com.repwise.app.billing.ProBilling.Lifetime?> = billing?.lifetime ?: MutableStateFlow(null)
    fun buyLifetime(activity: android.app.Activity, l: com.repwise.app.billing.ProBilling.Lifetime) { billing?.buyLifetime(activity, l) }
    /** Pro's next renewal, for the reminder card and notification. */
    val proRenewal: StateFlow<com.repwise.app.engine.ProReminder.Plan?> = billing?.renewal ?: MutableStateFlow(null)
    fun clearProMessage() { billing?.clearMessage() }

    val block: StateFlow<ProgramBlock?> = training?.block ?: MutableStateFlow(null)
    val blockStatus: StateFlow<BlockStatus?> = block
        .map { b -> b?.let { Programs.status(it, System.currentTimeMillis()) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { repo.ensureSeeded() }
        syncTerms()   // accepted before this was saved on accounts, or while offline
        // Re-plan whenever profile, history, feedback or today's choices change.
        viewModelScope.launch {
            combine(repo.profile, repo.completedSets, repo.feedback, _choices, blockStatus) { p, _, _, c, _ -> p to c }
                .collectLatest { (p, c) ->
                    Units.lbs = p?.useLbs == true
                    val plan = if (p == null) null else repo.generatePlan(c.toOptions())
                    _plan.value = plan
                    if (plan != null && !c.feelingOff && c.avoid.isEmpty() && c.swaps.isEmpty()) training?.savePlanPreview(
                        com.repwise.app.data.TrainingStore.PlanPreview(plan.title, plan.estimatedMinutes, plan.items.map { it.exercise.name }),
                    )
                }
        }
        // Re-plan when the synced program is turned on, changed or off; refresh the fair-fight score when linked.
        viewModelScope.launch {
            partnerState.map { it.crew?.sync to it.crew?.id }.distinctUntilChanged().collect { (_, id) ->
                refreshPlan()
                if (id != null) refreshFairScore()
            }
        }
    }

    private fun SessionChoices.toOptions(): SessionOptions {
        val synced = syncedToday()
        val programDay = programDayToday()
        return SessionOptions(feelingOff = feelingOff, swaps = swaps, loadAdjust = loadAdjust, avoid = avoid,
            block = if (pro.value && programDay == null) blockStatus.value else null,
            programDay = programDay,
            forcedDay = synced?.day, syncedWith = synced?.let { partnerState.value.crew?.othersLabel(partnerState.value.myId) })
    }

    /** Today's shared day type when your program is synced with your partner. */
    fun syncedToday(date: java.time.LocalDate = java.time.LocalDate.now()): com.repwise.app.engine.SyncedDay? {
        val s = partnerState.value.crew?.sync ?: return null
        val split = com.repwise.app.engine.SyncSplit.parse(s.split) ?: return null
        val anchor = runCatching { java.time.LocalDate.parse(s.anchor) }.getOrNull() ?: return null
        return com.repwise.app.engine.SyncedSchedule.dayFor(split, s.days.map { java.time.DayOfWeek.of(it) }.toSet(), anchor, date)
    }

    fun setProgramSync(split: com.repwise.app.engine.SyncSplit?, days: Set<java.time.DayOfWeek>) {
        partner?.setSync(split?.name, days.map { it.value })
    }

    fun refreshFairScore() = viewModelScope.launch {
        val history = repo.coachHistory()
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        fun score(month: java.time.YearMonth): com.repwise.app.engine.FairScore {
            val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            return com.repwise.app.engine.FairFight.score(history, start, end)
        }
        val now = java.time.YearMonth.from(today)
        val mine = score(now)
        _myFairScore.value = mine
        partner?.postScore(now.toString(), mine.pct, mine.lifts, mine.sessions)
        // Early in a month, also settle last month's final score.
        if (today.dayOfMonth <= 7) score(now.minusMonths(1)).let { partner?.postScore(now.minusMonths(1).toString(), it.pct, it.lifts, it.sessions) }
    }

    // ---------------------------------------------------------------- Ironcue programs

    val activeProgram: StateFlow<com.repwise.app.engine.ActiveProgram?> = training?.program ?: MutableStateFlow(null)

    /** The program you follow and where you are in it. */
    val programTrial: StateFlow<com.repwise.app.engine.ProgramTrial?> = training?.trial ?: MutableStateFlow(null)

    val programView: StateFlow<ProgramView?> = combine(activeProgram, pro, programTrial) { a, isPro, trial ->
        val program = com.repwise.app.engine.ProgramCatalog.byId(a?.id) ?: return@combine null
        val now = System.currentTimeMillis()
        val inTrial = !isPro && !program.free && com.repwise.app.engine.ProgramCatalog.trialActive(trial, program.id, now)
        ProgramView(program, a!!, com.repwise.app.engine.ProgramCatalog.progress(program, a),
            locked = !canFollow(program, a),
            trialWorkoutsLeft = if (inTrial) com.repwise.app.engine.ProgramCatalog.trialWorkoutsLeft(trial) else null)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** This week's program days (done, today, later), for "Do a different day". Empty without a usable program. */
    val programWeek: StateFlow<List<com.repwise.app.engine.WeekDayEntry>> = programView.map { v ->
        if (v == null || v.locked || v.progress.finished) emptyList() else com.repwise.app.engine.ProgramCatalog.weekDays(v.program, v.active)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Do the program day at [position] today; today's day moves to that slot. Doing it again swaps back. */
    fun swapProgramDay(position: Int) {
        if (activeWorkout.value != null) return
        val v = programView.value ?: return
        if (v.locked) return
        val swapped = com.repwise.app.engine.ProgramCatalog.swapToday(v.program, v.active, position) ?: return
        training?.setProgram(swapped)   // the plan rebuilds when the program changes
        _swapDismissed.value = null
    }

    private val _swapDismissed = MutableStateFlow<Int?>(null)
    /** "Keep X": hide the coach's swap card for this workout. */
    fun keepTodaysDay() { _swapDismissed.value = activeProgram.value?.completed }

    /**
     * The coach's swap card: today's main muscles already had many hard sets in the last 48 hours and a
     * fresher day is later this week. Not after a swap this week, not when dismissed, not mid-workout.
     */
    val swapSuggestion: StateFlow<Pair<com.repwise.app.engine.SwapSuggestion<com.repwise.app.model.Muscle>, com.repwise.app.engine.WeekDayEntry>?> =
        combine(programView, programWeek, completedRows, exercises, _swapDismissed) { v, week, rows, exs, dismissed ->
            if (v == null || v.locked || week.isEmpty()) return@combine null
            val a = v.active
            val perWeek = a.daysPerWeek.coerceAtLeast(1)
            if (a.swapWeek == a.completed / perWeek || dismissed == a.completed) return@combine null
            val byId = exs.associateBy { it.id }
            val byName = exs.associateBy { it.name.lowercase() }
            fun musclesOf(day: com.repwise.app.engine.ProgramDay) = day.slots.filter { it.primary }.ifEmpty { day.slots }.mapNotNull { s ->
                s.names.firstNotNullOfOrNull { n -> byName[n.lowercase()] ?: byName[com.repwise.app.engine.I18n.english(n).lowercase()] }?.muscle
            }.toSet()
            val since = System.currentTimeMillis() - 48 * 3_600_000L
            val recent = rows.filter { it.startedAt >= since && it.set.reps > 0 }.mapNotNull { byId[it.set.exerciseId]?.muscle }.groupingBy { it }.eachCount()
            val today = week.firstOrNull { it.state == com.repwise.app.engine.WeekDayEntry.State.TODAY } ?: return@combine null
            val later = week.filter { it.state == com.repwise.app.engine.WeekDayEntry.State.LATER && it.day.title != today.day.title }
            val s = com.repwise.app.engine.ProgramCatalog.suggestSwap(musclesOf(today.day), later.map { it.position to musclesOf(it.day) }, recent) ?: return@combine null
            later.firstOrNull { it.position == s.position }?.let { s to it }
        }.combine(activeWorkout) { s, w -> if (w != null) null else s }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Following this crew's program together, in a crew whose owner has Pro: Pro programs are included. */
    private fun crewUnlocked(programId: String, active: com.repwise.app.engine.ActiveProgram?): Boolean {
        val crew = partner?.state?.value?.crew ?: return false
        return crew.ownerPro && crew.program?.id == programId && active?.together == true && active.id == programId
    }

    fun canFollow(program: com.repwise.app.engine.TrainingProgram, active: com.repwise.app.engine.ActiveProgram? = training?.program?.value): Boolean =
        com.repwise.app.engine.ProgramCatalog.canFollow(program, pro.value, training?.trial?.value, System.currentTimeMillis(), crewUnlocked(program.id, active))

    /** The 7-day trial hasn't been used yet. */
    fun canTry(program: com.repwise.app.engine.TrainingProgram): Boolean =
        com.repwise.app.engine.ProgramCatalog.canStartTrial(program, pro.value, training?.trial?.value)

    init { viewModelScope.launch { activeProgram.drop(1).distinctUntilChanged().collect { refreshPlan() } } }

    private fun programDayToday(): com.repwise.app.engine.ProgramDayPlan? {
        val a = training?.program?.value ?: return null
        val program = com.repwise.app.engine.ProgramCatalog.byId(a.id) ?: return null
        if (!canFollow(program, a)) return null
        if (com.repwise.app.engine.ProgramCatalog.progress(program, a).finished) return null
        val exp = currentProfile?.experience ?: com.repwise.app.model.Experience.INTERMEDIATE
        return com.repwise.app.engine.ProgramCatalog.dayPlan(program, a, exp)
    }

    /** Starts (or switches to) a program. Your history and weights carry over. Returns a message when Pro is needed. */
    fun startProgram(program: com.repwise.app.engine.TrainingProgram, daysPerWeek: Int, trial: Boolean = false, together: Boolean = false, startedAt: Long? = null): String? {
        val now = System.currentTimeMillis()
        if (trial && canTry(program)) training?.setTrial(com.repwise.app.engine.ProgramTrial(program.id, now))
        val next = com.repwise.app.engine.ProgramCatalog.start(program, daysPerWeek, startedAt ?: now).copy(together = together)
        if (!canFollow(program, next)) return tr("{0} is part of Ironcue Pro.", program.name)
        training?.endBlock()
        training?.setProgram(next)
        training?.programWorkoutId = -1
        refreshPlan()
        backup?.changed()
        return null
    }

    fun experience(): com.repwise.app.model.Experience = currentProfile?.experience ?: com.repwise.app.model.Experience.INTERMEDIATE
    fun daysPerWeek(): Int = currentProfile?.daysPerWeek ?: 3
    fun equipment(): com.repwise.app.model.Equipment = currentProfile?.equipment ?: com.repwise.app.model.Equipment.FULL_GYM

    // ---------------------------------------------------------------- follow a program together

    /** Chooses a program for the whole crew and starts it for you. Everyone else gets "Join in". */
    fun setTogetherVisible(on: Boolean) { partner?.setFocused(on) }

    // ---------------------------------------------------------------- public profile and feed (opt-in), share links

    /** Runs a server call with this account's sign-in; Rejected(401) when signed out. */
    suspend fun <T> withAccount(call: suspend (String) -> com.repwise.app.auth.IroncueApi.Result<T>): com.repwise.app.auth.IroncueApi.Result<T> {
        val token = accounts?.sessionToken ?: return com.repwise.app.auth.IroncueApi.Result.Rejected(401, "signed_out")
        return call(token)
    }

    private val _pendingRoutine = MutableStateFlow<String?>(null)
    /** A shared-routine link that was opened (its code), waiting to be shown. */
    val pendingRoutine: StateFlow<String?> = _pendingRoutine.asStateFlow()
    fun setPendingRoutine(code: String?) { _pendingRoutine.value = code?.takeIf { Regex("[A-HJ-NP-Z2-9]{8}").matches(it) } }

    private val _socialProfile = MutableStateFlow<com.repwise.app.auth.IroncueApi.Profile?>(null)
    /** Your public profile, if you made one (loaded when the feed or the post option is shown). */
    val socialProfile: StateFlow<com.repwise.app.auth.IroncueApi.Profile?> = _socialProfile.asStateFlow()
    private val _blocked = MutableStateFlow<List<String>>(emptyList())
    val blockedUsers: StateFlow<List<String>> = _blocked.asStateFlow()

    private val _socialLoaded = MutableStateFlow(false)
    /** True once your profile has been asked for (so editors never start from an empty name). */
    val socialLoaded: StateFlow<Boolean> = _socialLoaded.asStateFlow()

    private var myPageContext: android.content.Context? = null
    private val _myPage = MutableStateFlow<com.repwise.app.auth.IroncueApi.UserPage?>(null)
    /** Your own profile page: the copy from last time, then the fresh one. The You tab shows it at once. */
    val myPage: StateFlow<com.repwise.app.auth.IroncueApi.UserPage?> = _myPage.asStateFlow()

    /** At app start: your last profile shows at once, then your profile and your page are refreshed in the background. */
    fun warmProfile(context: android.content.Context) {
        val app = context.applicationContext
        myPageContext = app
        viewModelScope.launch {
            val token = accounts?.sessionToken ?: return@launch
            val saved = withContext(kotlinx.coroutines.Dispatchers.IO) { com.repwise.app.auth.MyPage.load(app, token) }
            if (saved != null) { if (_socialProfile.value == null) _socialProfile.value = saved.profile; if (_myPage.value == null) _myPage.value = saved.page }
            val known = _socialProfile.value?.username
            if (known != null) launch { loadUserPage(known) }
            loadSocial().join()
            _socialProfile.value?.username?.takeIf { it != known }?.let { loadUserPage(it) }
        }
    }

    /** Someone's profile page. Your own is also kept on the phone. */
    suspend fun loadUserPage(username: String): com.repwise.app.auth.IroncueApi.Result<com.repwise.app.auth.IroncueApi.UserPage> {
        var raw: org.json.JSONObject? = null
        val token = accounts?.sessionToken
        val r = withAccount { com.repwise.app.auth.IroncueApi.userPage(it, username) { o -> raw = o } }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok && r.value.mine && token != null && token == accounts?.sessionToken) {
            _myPage.value = r.value
            keepMine(token, page = raw)
        }
        return r
    }

    private suspend fun keepMine(token: String, profile: org.json.JSONObject? = null, page: org.json.JSONObject? = null) {
        val c = myPageContext ?: return
        withContext(kotlinx.coroutines.Dispatchers.IO) { com.repwise.app.auth.MyPage.keep(c, token, profile, page) }
    }

    private fun forgetMine(context: android.content.Context) {
        keepDeleted(null)
        _myPage.value = null; _socialProfile.value = null; _blocked.value = emptyList(); _socialLoaded.value = false
        com.repwise.app.auth.MyPage.clear(context.applicationContext)
    }

    fun loadSocial() = viewModelScope.launch {
        var raw: org.json.JSONObject? = null
        val token = accounts?.sessionToken
        val r = withAccount { com.repwise.app.auth.IroncueApi.socialMe(it) { o -> raw = o } }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok && token == accounts?.sessionToken) {
            _socialProfile.value = r.value.profile; _blocked.value = r.value.blocked
            if (_myPage.value?.username != r.value.profile?.username) _myPage.value = null
            r.value.profile?.let { syncLocalName(it.displayName) }
            if (token != null && raw != null) keepMine(token, profile = raw)
        }
        _socialLoaded.value = true
    }
    fun setSocialProfile(p: com.repwise.app.auth.IroncueApi.Profile?) {
        _socialProfile.value = p
        p?.let { syncLocalName(it.displayName) }
    }

    /** One name everywhere: the coach welcome and Home read the name on the phone, Community the profile name. */
    private fun syncLocalName(name: String) {
        val n = name.trim().take(40)
        val p = (profile.value as? ProfileLoad.Ready)?.profile ?: return
        if (n.isEmpty() || p.displayName == n) return
        viewModelScope.launch { repo.saveProfile(p.copy(displayName = n)) }
    }

    /** "Restore from my posts": your own workout posts whose workout isn't in your history, or a message to show. */
    suspend fun postsMissingFromHistory(): Pair<List<com.repwise.app.engine.PostRestore.PostWorkout>, String?> {
        val none = emptyList<com.repwise.app.engine.PostRestore.PostWorkout>()
        if (_socialProfile.value == null) {
            val r = withAccount { com.repwise.app.auth.IroncueApi.socialMe(it) }
            if (r is com.repwise.app.auth.IroncueApi.Result.Ok) { _socialProfile.value = r.value.profile; _blocked.value = r.value.blocked }
        }
        val me = _socialProfile.value
        if (me == null || !me.public) return none to tr("You need a public profile with posts to restore from them.")
        val page = when (val r = withAccount { com.repwise.app.auth.IroncueApi.userPage(it, me.username) }) {
            is com.repwise.app.auth.IroncueApi.Result.Ok -> r.value
            com.repwise.app.auth.IroncueApi.Result.Offline -> return none to tr("No connection. Try again when you're online.")
            is com.repwise.app.auth.IroncueApi.Result.Rejected -> return none to
                (if (r.code == 401) tr("Sign in again to keep backing up.") else tr("Something went wrong. Try again."))
        }
        val posts = page.posts.filter { it.mine && it.kind == "workout" && !it.workout.cardio }.map { p ->
            com.repwise.app.engine.PostRestore.PostWorkout(
                p.workout.startedAt, p.workout.minutes, p.workout.title,
                p.workout.exercises.map { e -> com.repwise.app.engine.PostRestore.PostExercise(e.name, e.sets, e.reps.takeIf { it > 0 }, e.best) },
            )
        }
        val starts = backup?.workoutStarts() ?: emptySet()
        return com.repwise.app.engine.PostRestore.missing(posts, starts) to null
    }

    /** Adds them to your history (never doubles a workout you already have), then backs up. */
    fun restoreFromPosts(posts: List<com.repwise.app.engine.PostRestore.PostWorkout>, onDone: (Int) -> Unit) = viewModelScope.launch {
        val parsed = com.repwise.app.engine.PostRestore.toImport(posts)
        val b = com.repwise.app.engine.CsvImport.toBackup(parsed, com.repwise.app.engine.PostRestore.mapping(parsed), false, System.currentTimeMillis())
        val n = backup?.import(b) ?: 0
        refreshPlan()
        onDone(n)
    }
    fun setBlocked(list: List<String>) { _blocked.value = list }

    /** Shares a routine as a link (ironcue.app/r/…). [onDone] gets the link, or null when it failed. */
    fun shareRoutineLink(r: com.repwise.app.engine.Routine, onDone: (String?) -> Unit) = viewModelScope.launch {
        val names = exercises.value.associate { it.id to (canonicalName(it.id) ?: it.name) }
        val items = r.items.mapNotNull { i -> names[i.exerciseId]?.let { Triple(it, i.sets, i.reps) } }
        val res = withAccount { com.repwise.app.auth.IroncueApi.shareRoutine(it, r.name, items) }
        onDone((res as? com.repwise.app.auth.IroncueApi.Result.Ok)?.value)
    }

    /** Opens a shared routine (from a link) and saves it as one of your routines. Returns an error message or null. */
    fun importSharedRoutine(shared: com.repwise.app.auth.IroncueApi.SharedRoutine, onDone: (String?) -> Unit) = viewModelScope.launch {
        val byName = exercises.value.associateBy { (canonicalName(it.id) ?: it.name).lowercase() }
        val items = shared.items.mapNotNull { (n, sets, reps) ->
            byName[n.lowercase()]?.let { com.repwise.app.engine.RoutineItem(it.id, sets.coerceIn(com.repwise.app.engine.Routines.SET_RANGE), reps.coerceIn(com.repwise.app.engine.Routines.REP_RANGE)) }
        }
        if (items.isEmpty()) { onDone(tr("None of these exercises are in your exercise list.")); return@launch }
        val err = saveRoutine(com.repwise.app.engine.Routine(name = shared.name.take(40), items = items), exercises.value.map { it.id }.toSet())
        onDone(err)
    }

    /**
     * A finished workout as a post: exercises with sets, reps and best set, records, change vs the last
     * similar workout and sets per main muscle. Works for any past workout (from History).
     */
    suspend fun postSummaryFor(workoutId: Long): org.json.JSONObject? {
        val w = repo.workout(workoutId).first() ?: return null
        val done = repo.setsFor(workoutId).first().filter { it.completed && it.reps > 0 }
        if (done.isEmpty()) return null
        val names = exercises.value.associate { it.id to it.name }
        val infos = allInfos().associateBy { it.id }
        val all = RepWiseRepository.toLogged(completedRows.value)
        val logged = done.map { LoggedSet(it.exerciseId, w.id, it.weightKg, it.reps, it.rir, w.startedAt) }
        val before = all.filter { it.startedAt < w.startedAt }
        // Records that look impossible (a huge jump over your best, or past human limits) get no gold tag.
        val bestBefore = before.filter { it.weightKg > 0 }.groupBy { it.exerciseId }.mapValues { (_, s) -> s.maxOf { it.weightKg } }
        val records = Records.detect(logged, before, names, timedIds()).filter { r ->
            val top = logged.filter { it.exerciseId == r.exerciseId }.maxByOrNull { it.weightKg }
            top == null || com.repwise.app.engine.AntiCheat.plausibleRecord(top.weightKg, top.reps, bestBefore[r.exerciseId])
        }
        val facts = com.repwise.app.engine.WorkoutSummary.compute(logged, before, infos, records.size)
        val end = w.finishedAt ?: w.startedAt
        val minutes = ((end - w.startedAt) / 60_000L).toInt().coerceIn(0, 600)
        val badges = trophies.value?.earned?.let { com.repwise.app.engine.PostBadges.earnedIn(it, w.startedAt, end) }.orEmpty()
        return org.json.JSONObject()
            .put("startedAt", w.startedAt).put("finishedAt", end).put("title", w.title)
            .put("minutes", ((end - w.startedAt) / 60_000L).toInt().coerceIn(0, 600)).put("sets", done.size)
            .put("volumeKg", done.sumOf { it.weightKg * it.reps })
            .put("exercises", org.json.JSONArray(done.groupBy { it.exerciseOrder }.toSortedMap().values.take(20).map { g ->
                val best = g.maxWith(compareBy<SetEntity>({ it.weightKg }, { it.reps }))
                org.json.JSONObject().put("name", canonicalName(g.first().exerciseId) ?: "").put("sets", g.size)
                    .put("reps", g.map { it.targetReps ?: it.reps }.sorted()[g.size / 2].coerceIn(1, 100))
                    .put("best", bestText(g.first().exerciseId, best))
            }))
            .put("records", org.json.JSONArray(records.take(10).map { it.text })).put("unit", com.repwise.app.engine.PostUnits.mine)
            .put("muscles", org.json.JSONArray(facts.muscleSets.map { (m, n) -> org.json.JSONObject().put("key", m.name.lowercase()).put("sets", n) }))
            .put("badges", org.json.JSONArray(badges.map { org.json.JSONObject().put("key", com.repwise.app.engine.PostBadges.key(it)).put("tier", it.tier.coerceIn(0, 5)) }))
            .put("live", com.repwise.app.engine.AntiCheat.loggedLive(minutes, done.size))
            .apply {
                facts.changePct?.let { put("changePct", it) }
                broken(logged, before)?.let { put("broken", it) }
                training?.shelf?.value?.firstOrNull { kotlin.math.abs(it.at - end) < 60_000 }?.let { pieceJson(it) }?.let { put("piece", it) }
            }
    }

    /** "80 kg × 8" / "175 lb × 8" (your unit), "12 reps" or, for holds and carries, "45 s". Shared with others, so it isn't translated. */
    private fun bestText(exerciseId: Long, best: SetEntity): String = when {
        exerciseId in timedIds() -> "${best.reps} s"
        best.weightKg > 0 -> com.repwise.app.engine.PostUnits.bestText(best.weightKg, best.reps, com.repwise.app.engine.Units.lbs)
        else -> "${best.reps} reps"
    }

    /** Ids of the exercises logged in seconds (plank, side plank, farmer's walk). */
    fun timedIds(): Set<Long> = allInfos().filter { it.timed }.mapTo(HashSet()) { it.id }

    // ---------------------------------------------------------------- activity inbox

    private val _openCommunity = MutableStateFlow(0)
    /** Bumped when a community notification is tapped: the app switches to Community and opens the inbox. */
    val openCommunity: StateFlow<Int> = _openCommunity.asStateFlow()
    fun requestCommunity() { _openCommunity.value++; _inboxPending.value = true }

    /** A notification (push or the Activity list) opens this: one post (with its comments), or one profile. */
    data class OpenTarget(val postId: String?, val username: String?, val comments: Boolean, val n: Long = System.nanoTime())
    private val _openTarget = MutableStateFlow<OpenTarget?>(null)
    val openTarget: StateFlow<OpenTarget?> = _openTarget.asStateFlow()
    fun openTarget(postId: String?, username: String?, comments: Boolean) { _openTarget.value = OpenTarget(postId, username, comments) }
    fun clearTarget() { _openTarget.value = null }
    private val _inboxPending = MutableStateFlow(false)
    /** The bell (or a notification) asked for Activity; Community opens it once. */
    val inboxPending: StateFlow<Boolean> = _inboxPending.asStateFlow()
    fun inboxOpened() { _inboxPending.value = false }
    /** Go to Community and open people search (from Friends' "Find people"). */
    private val _openSearch = MutableStateFlow(0)
    val openSearch: StateFlow<Int> = _openSearch.asStateFlow()
    fun openCommunitySearch() { _openSearch.value++ }

    private val _activity = MutableStateFlow<List<com.repwise.app.auth.IroncueApi.ActivityItem>>(emptyList())
    val activity: StateFlow<List<com.repwise.app.auth.IroncueApi.ActivityItem>> = _activity.asStateFlow()
    private val _activitySeen = MutableStateFlow(training?.activitySeen ?: 0L)
    /** Newest activity you haven't opened the inbox for yet. */
    val activityUnseen: StateFlow<Int> = combine(_activity, _activitySeen) { list, seen -> list.count { it.at > seen } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun loadActivity() = viewModelScope.launch {
        val r = withAccount { com.repwise.app.auth.IroncueApi.activity(it, null) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok) _activity.value = r.value
    }
    private val _banners = MutableStateFlow<List<com.repwise.app.auth.IroncueApi.ActivityItem>>(emptyList())
    /** Live banners waiting to show (newest activity while the app is open), at most 3. */
    val banners: StateFlow<List<com.repwise.app.auth.IroncueApi.ActivityItem>> = _banners.asStateFlow()
    private var bannerSince = System.currentTimeMillis()
    fun dismissBanner() { _banners.value = _banners.value.drop(1) }

    /** Checks for new activity while the app is open; new items become banners (not while a workout is in progress). */
    suspend fun pollActivity() {
        if (_socialProfile.value == null) return
        val r = withAccount { com.repwise.app.auth.IroncueApi.activity(it, null) }
        if (r !is com.repwise.app.auth.IroncueApi.Result.Ok) return
        _activity.value = r.value
        val fresh = r.value.filter { it.at > bannerSince }.sortedBy { it.at }
        fresh.lastOrNull()?.let { bannerSince = it.at }
        if (activeWorkout.value == null && fresh.isNotEmpty()) _banners.value = (_banners.value + fresh).takeLast(3)
    }

    /** When you last opened Activity (rows newer than this are unread). */
    fun activitySeenNow(): Long = _activitySeen.value
    fun markActivitySeen() {
        val newest = _activity.value.maxOfOrNull { it.at } ?: return
        training?.activitySeen = newest
        _activitySeen.value = newest
    }

    /** Copy a workout from a post as your routine; the coach picks your own weights. [start] also starts it. */
    fun copyWorkout(post: com.repwise.app.auth.IroncueApi.Post, start: Boolean, onStarted: () -> Unit, onDone: (String?) -> Unit) = viewModelScope.launch {
        if (!post.copyable) { onDone(tr("This person doesn't let others copy their workouts.")); return@launch }
        val byName = exercises.value.associateBy { (canonicalName(it.id) ?: it.name).lowercase() }
        val items = post.workout.exercises.take(20).mapNotNull { e ->
            byName[e.name.lowercase()]?.let {
                com.repwise.app.engine.RoutineItem(it.id, e.sets.coerceIn(com.repwise.app.engine.Routines.SET_RANGE),
                    (if (e.reps > 0) e.reps else 10).coerceIn(com.repwise.app.engine.Routines.REP_RANGE))
            }
        }
        if (items.isEmpty()) { onDone(tr("None of these exercises are in your exercise list.")); return@launch }
        val name = post.workout.title.take(40).ifBlank { tr("Copied workout") }
        val r = com.repwise.app.engine.Routine(name = name, items = items)
        val err = saveRoutine(r, exercises.value.map { it.id }.toSet())
        if (err != null) { onDone(err); return@launch }
        onDone(null)
        if (start) routines.value.lastOrNull { it.name == name }?.let { startRoutine(it, onStarted) }
    }

    // ---------------------------------------------------------------- community: stats, challenges

    private val _challenges = MutableStateFlow<com.repwise.app.auth.IroncueApi.Challenges?>(null)
    val communityChallenges: StateFlow<com.repwise.app.auth.IroncueApi.Challenges?> = _challenges.asStateFlow()
    private val _duels = MutableStateFlow<com.repwise.app.auth.IroncueApi.Duels?>(null)
    val duels: StateFlow<com.repwise.app.auth.IroncueApi.Duels?> = _duels.asStateFlow()
    private val _own = MutableStateFlow<List<com.repwise.app.auth.IroncueApi.OwnChallenge>?>(null)
    val ownChallenges: StateFlow<List<com.repwise.app.auth.IroncueApi.OwnChallenge>?> = _own.asStateFlow()

    fun loadDuels() = viewModelScope.launch {
        val r = withAccount { com.repwise.app.auth.IroncueApi.duels(it) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok) {
            _duels.value = r.value; pushScores()
            training?.let { t ->
                val now = System.currentTimeMillis()
                t.setBadgeFacts(r.value.list.filter { it.status == "done" }.fold(t.badgeFacts.value) { f, d -> f.plus(com.repwise.app.engine.BadgeKind.GOOD_SPORT, now, d.id) })
            }
        }
    }
    /** Sends progress for running duels and joined friends' challenges right away (the scores people look at). */
    private fun pushScores() = viewModelScope.launch {
        val rows = repo.completedSets.first()
        countedIds = competitionIds(rows)
        val now = System.currentTimeMillis()
        val d = _duels.value?.list.orEmpty().filter { it.status == "active" && it.startsAt != null }.associate { it.id to (countsSince(it.startsAt!!, rows)[it.metric] ?: 0) }
        val o = _own.value.orEmpty().filter { it.joined && it.endsAt > now }.associate { it.id to (countsSince(it.startsAt, rows)[it.metric] ?: 0) }
        if (d.isEmpty() && o.isEmpty()) return@launch
        withAccount { com.repwise.app.auth.IroncueApi.putStats(it, null, emptyMap(), d, o) }
    }
    fun loadOwnChallenges() = viewModelScope.launch {
        val r = withAccount { com.repwise.app.auth.IroncueApi.ownChallenges(it) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok) { _own.value = r.value; pushScores() }
    }
    /** Returns null on success, or a message to show. */
    suspend fun startDuel(username: String, metric: String, days: Int): String? {
        val r = withAccount { com.repwise.app.auth.IroncueApi.startDuel(it, username, metric, days) }
        return when (r) {
            is com.repwise.app.auth.IroncueApi.Result.Ok -> { loadDuels(); null }
            is com.repwise.app.auth.IroncueApi.Result.Rejected -> when (r.code) {
                409 -> tr("You already have a duel with this person.")
                429 -> tr("You can have 3 open duels at a time.")
                else -> tr("This person isn't taking duels from you.")
            }
            else -> tr("Couldn't reach Ironcue. Try again.")
        }
    }
    fun answerDuel(id: String, action: String) = viewModelScope.launch {
        withAccount { com.repwise.app.auth.IroncueApi.answerDuel(it, id, action) }
        loadDuels()
    }
    fun setDuelMode(mode: String) = viewModelScope.launch {
        val r = withAccount { com.repwise.app.auth.IroncueApi.setDuelMode(it, mode) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok) _duels.value = (_duels.value ?: com.repwise.app.auth.IroncueApi.Duels(emptyList(), mode)).copy(setting = mode)
    }
    suspend fun createOwnChallenge(title: String, metric: String, target: Int, days: Int): String? {
        val r = withAccount { com.repwise.app.auth.IroncueApi.createOwn(it, title, metric, target, days) }
        return when (r) {
            is com.repwise.app.auth.IroncueApi.Result.Ok -> { loadOwnChallenges(); null }
            is com.repwise.app.auth.IroncueApi.Result.Rejected -> when (r.code) {
                403 -> tr("Make a public profile first.")
                429 -> tr("You can run 3 challenges at a time.")
                else -> tr("Check the name (no links or bad words) and the goal.")
            }
            else -> tr("Couldn't reach Ironcue. Try again.")
        }
    }
    fun joinOwnChallenge(id: String, on: Boolean) = viewModelScope.launch {
        withAccount { com.repwise.app.auth.IroncueApi.joinOwn(it, id, on) }
        loadOwnChallenges()
    }
    fun deleteOwnChallenge(id: String) = viewModelScope.launch {
        withAccount { com.repwise.app.auth.IroncueApi.deleteOwn(it, id) }
        loadOwnChallenges()
    }

    /** Workouts and sets that count for competitions, done at or after [since]. */
    fun countsSince(since: Long, all: List<com.repwise.app.data.SetWithDate> = completedRows.value): Map<String, Int> {
        val counted = countedIds
        val rows = all.filter { it.startedAt >= since && it.set.reps > 0 && (counted == null || it.set.workoutId in counted) }
        return mapOf("workouts" to rows.map { it.set.workoutId }.distinct().size, "sets" to rows.size)
    }
    private var lastStatsSync = 0L

    private fun monthKey(t: Long = System.currentTimeMillis()): String =
        java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneOffset.UTC).let { "%04d-%02d".format(it.year, it.monthValue) }


    /** This month's workouts, sets and records, for the challenges you joined. */
    /** Workouts that count for boards, challenges and duels (see AntiCheat). */
    private suspend fun competitionIds(all: List<com.repwise.app.data.SetWithDate>): Set<Long> {
        val sets = all.groupBy { it.set.workoutId }.mapValues { it.value.size }
        val ws = repo.finishedWorkouts.first().map { w ->
            com.repwise.app.engine.AntiCheat.W(w.id, w.startedAt, (((w.finishedAt ?: w.startedAt) - w.startedAt) / 60_000L).toInt(), sets[w.id] ?: 0)
        }
        return com.repwise.app.engine.AntiCheat.competitionWorkouts(ws).mapTo(HashSet()) { it.id }
    }

    private var countedIds: Set<Long>? = null

    fun monthProgress(all: List<com.repwise.app.data.SetWithDate> = completedRows.value): Map<String, Int> {
        val start = java.time.YearMonth.now(java.time.ZoneOffset.UTC).atDay(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val counted = countedIds
        val rows = all.filter { it.startedAt >= start && it.set.reps > 0 && (counted == null || it.set.workoutId in counted) }
        // Records are recounted from history every time, so deleting a workout takes its records out too.
        val logged = RepWiseRepository.toLogged(all.filter { it.set.reps > 0 })
        val names = exercises.value.associate { it.id to it.name }
        var records = 0
        for ((wid, sets) in logged.filter { it.startedAt >= start }.groupBy { it.workoutId }) {
            val t = sets.first().startedAt
            records += Records.detect(sets, logged.filter { it.startedAt < t && it.workoutId != wid }, names, timedIds()).size
        }
        return mapOf("workouts" to rows.map { it.set.workoutId }.distinct().size, "sets" to rows.size, "records" to records)
    }

    fun loadChallenges() = viewModelScope.launch {
        val r = withAccount { com.repwise.app.auth.IroncueApi.challenges(it) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok) _challenges.value = r.value
    }

    fun joinChallenge(id: String, on: Boolean) = viewModelScope.launch {
        val r = withAccount { com.repwise.app.auth.IroncueApi.joinChallenge(it, id, on) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok) { _challenges.value = r.value; if (on) syncCommunity(force = true) }
    }

    /**
     * Sends the small totals: level, weekly goal, streak, 30-day strength change, program, and challenge counts.
     * Only when signed in; the server keeps only what the profile's switches allow. At most every 30 minutes unless [force].
     */
    fun syncCommunity(force: Boolean = false) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        if (!force && now - lastStatsSync < 30 * 60_000L) return@launch
        if (accounts?.sessionToken == null) return@launch
        lastStatsSync = now
        val profile = _socialProfile.value
        val challenges = _challenges.value
        val rowsNow = repo.completedSets.first() // straight from the database (right after a delete, too)
        countedIds = competitionIds(rowsNow)
        val progress = monthProgress(rowsNow)
        val joined = challenges?.list.orEmpty().filter { it.joined }.associate { it.id to (progress[it.kind] ?: 0) }
        val duelProgress = _duels.value?.list.orEmpty().filter { it.status == "active" && it.startsAt != null }
            .associate { it.id to (countsSince(it.startsAt!!, rowsNow)[it.metric] ?: 0) }
        val ownProgress = _own.value.orEmpty().filter { it.joined && it.endsAt > now }
            .associate { it.id to (countsSince(it.startsAt, rowsNow)[it.metric] ?: 0) }
        val stats = if (profile?.public == true) {
            val logged = RepWiseRepository.toLogged(rowsNow)
            // Only workouts that count for competitions: logged live, 10+ minutes, sets that fit the time, 2 a day at most.
            val counted = competitionIds(rowsNow)
            val workouts = repo.finishedWorkouts.first().filter { it.id in counted }
            val goal = (currentProfile?.daysPerWeek ?: 3).coerceIn(1, 7)
            val streak = com.repwise.app.engine.Streaks.compute(workouts.map { it.startedAt }, goal, now).weeks
            val history = repo.coachHistory()
            val improve = com.repwise.app.engine.FairFight.score(history, now - 30 * 86_400_000L, now).pct
            val recent = workouts.filter { it.startedAt > now - 28 * 86_400_000L }
            val zone = java.time.ZoneId.systemDefault()
            val dayCounts = recent.groupingBy { java.time.Instant.ofEpochMilli(it.startedAt).atZone(zone).dayOfWeek.value - 1 }.eachCount()
            val days = dayCounts.filter { it.value >= 2 }.keys.fold(0) { acc, d -> acc or (1 shl d) }
            org.json.JSONObject()
                .put("level", com.repwise.app.engine.Xp.level(com.repwise.app.engine.Xp.fromHistory(logged)).level.coerceIn(1, 500))
                .put("goal", goal).put("days", days).put("streak", streak.coerceIn(0, 520))
                .put("workouts30", workouts.count { it.startedAt > now - 30 * 86_400_000L }.coerceIn(0, 120))
                .put("experience", experience().name.lowercase())
                .put("improvePct", improve ?: org.json.JSONObject.NULL)
                .put("programId", activeProgram.value?.id ?: org.json.JSONObject.NULL)
                .put("musclesWeek", org.json.JSONObject().apply {
                    // This week's sets per muscle group, for the you-vs-friend radar.
                    val monday = com.repwise.app.engine.Radar.mondayOf(now)
                    com.repwise.app.engine.Radar.counts(logged.filter { it.workoutId in counted }, exercises.value.associate { it.id to it.muscle }, monday, monday + 7 * 86_400_000L)
                        .forEach { (g, n) -> put(g.name.lowercase(), n.coerceIn(0, 80)) }
                    // Which body friends see you on (crew side by side).
                    if (bodyFemale.value) put("female", 1)
                })
        } else null
        if (stats == null && joined.isEmpty() && duelProgress.isEmpty() && ownProgress.isEmpty()) return@launch
        withAccount { com.repwise.app.auth.IroncueApi.putStats(it, stats, joined, duelProgress, ownProgress) }
    }

    /** The heaviest set last time you did this exercise (weight kg, reps), for the typo check. */
    fun lastSetOf(exerciseId: Long): Pair<Double, Int>? =
        exerciseStats(exerciseId).sessions.maxByOrNull { it.at }?.sets?.maxByOrNull { it.weightKg }?.let { it.weightKg to it.reps }

    /** Your history with one exercise, for the exercise page. */
    fun exerciseStats(exerciseId: Long): com.repwise.app.engine.ExerciseStats =
        com.repwise.app.engine.ExerciseDetail.compute(RepWiseRepository.toLogged(completedRows.value), exerciseId)

    fun startCrewProgram(program: com.repwise.app.engine.TrainingProgram, daysPerWeek: Int) {
        partner?.setCrewProgram(program.id, daysPerWeek) {
            val cp = partner.state.value.crew?.program ?: return@setCrewProgram
            viewModelScope.launch { startProgram(program, daysPerWeek, together = true, startedAt = cp.startedAt) }
        }
    }

    /** Follows the program your crew picked, from week 1, with your own weights and level. */
    fun joinCrewProgram(): String? {
        val cp = partner?.state?.value?.crew?.program ?: return null
        val program = com.repwise.app.engine.ProgramCatalog.byId(cp.id) ?: return tr("Update Ironcue to follow this program.")
        return startProgram(program, cp.daysPerWeek, together = true, startedAt = cp.startedAt)
    }

    /** Stops the crew's program for everyone (your own program stays, now just yours). */
    fun stopCrewProgram() {
        partner?.setCrewProgram(null, 0)
        training?.program?.value?.takeIf { it.together }?.let { training.setProgram(it.copy(together = false)) }
    }

    /** Back to the coach picking each day. */
    fun stopProgram() {
        training?.setProgram(null)
        refreshPlan()
    }

    private suspend fun startTagged(p: WorkoutPlan): Long {
        val id = repo.startFromPlan(p)
        if (p.program != null) training?.programWorkoutId = id
        return id
    }

    fun refreshPlan() = viewModelScope.launch { _plan.value = repo.generatePlan(_choices.value.toOptions()) }

    // ---------------------------------------------------------------- profile & session options

    fun saveProfile(p: ProfileEntity) = viewModelScope.launch {
        repo.saveProfile(p)
        // The name changed in the training profile: change it on your public profile too.
        val n = p.displayName?.trim()?.take(40).orEmpty()
        val sp = _socialProfile.value
        if (n.isNotEmpty() && sp != null && sp.displayName != n) {
            val r = withAccount { com.repwise.app.auth.IroncueApi.setProfile(it, sp.copy(displayName = n)) }
            if (r is com.repwise.app.auth.IroncueApi.Result.Ok) _socialProfile.value = r.value
        }
    }

    private val _quickAnswers = MutableStateFlow<com.repwise.app.ui.QuickAnswers?>(null)
    /** The three setup answers, held until the backup check is done (a restored profile wins). */
    val quickAnswers: StateFlow<com.repwise.app.ui.QuickAnswers?> = _quickAnswers.asStateFlow()
    fun setQuickAnswers(a: com.repwise.app.ui.QuickAnswers) { _quickAnswers.value = a }

    /** Profile from the three answers. Name from the account; pounds in the US, Liberia and Myanmar. Rest stays empty until asked. */
    fun saveQuickProfile(a: com.repwise.app.ui.QuickAnswers, accountName: String?) = viewModelScope.launch {
        val country = java.util.Locale.getDefault().country
        val name = accountName?.trim()?.take(40)?.filter { !it.isISOControl() }?.takeIf { it.isNotBlank() }
        repo.saveProfile(ProfileEntity(goal = a.goal, experience = a.experience, daysPerWeek = a.daysPerWeek.coerceIn(2, 6), equipment = a.equipment,
            bodyweightKg = null, sessionMinutes = null, useLbs = country in setOf("US", "LR", "MM"), sex = null, age = null,
            displayName = name, createdAt = System.currentTimeMillis()))
        _quickAnswers.value = null
    }

    fun setSessionMinutes(minutes: Int?) = viewModelScope.launch {
        currentProfile?.let { repo.saveProfile(it.copy(sessionMinutes = minutes)) }
    }

    /** One-tap kg ⇄ lb switch. */
    /** Every completed set, for Pro advanced charts. */
    val loggedSets: StateFlow<List<com.repwise.app.engine.LoggedSet>> = repo.completedSets
        .map { RepWiseRepository.toLogged(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Coach hero ring: workouts this week against the days per week the user picked. */
    val weekGoal: StateFlow<com.repwise.app.engine.WeekGoal?> = combine(loggedSets, profile) { sets, p ->
        val days = (p as? ProfileLoad.Ready)?.profile?.daysPerWeek ?: return@combine null
        com.repwise.app.engine.WeekGoal.compute(sets, days, System.currentTimeMillis())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Every record you've set, newest first (Progress → Records). */
    val recordHistory: StateFlow<List<com.repwise.app.engine.DatedRecord>> = combine(loggedSets, localizedExercises) { sets, exs ->
        com.repwise.app.engine.RecordHistory.compute(sets, exs.associate { it.id to it.name }, timedIds())
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Exercise id → muscle, for the muscle-balance donut. */
    val muscleOf: StateFlow<Map<Long, com.repwise.app.model.Muscle>> = repo.exercises
        .map { list -> list.associate { it.id to it.muscle } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    // ---- 3D body screens (approved Dec 13)

    /** Your body on the 3D screens: the woman when your profile says F, the man otherwise. */
    val bodyFemale: StateFlow<Boolean> = profile.map { com.repwise.app.engine.BodyMaps.female((it as? ProfileLoad.Ready)?.profile?.sex) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** How often you've done each exercise (finished workouts), for "best first" lists. */
    val timesDone: StateFlow<Map<Long, Int>> = loggedSets.map { sets -> sets.groupBy { it.exerciseId }.mapValues { (_, v) -> v.map { it.workoutId }.distinct().size } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Exercises picked for the next workout (+ on the muscle sheet, "Fix the gap"). Kept on the phone. */
    private val _upNext = MutableStateFlow(training?.upNext ?: emptyList())
    val upNext: StateFlow<List<Long>> = _upNext.asStateFlow()

    /** Adds to the live workout, or queues it for the next one. False when it was already there (or the queue is full). */
    fun queueNext(id: Long): Boolean {
        if (exercises.value.none { it.id == id }) return false
        val w = activeWorkout.value
        if (w != null) {
            if (activeSets.value.any { it.exerciseId == id }) return false
            viewModelScope.launch { repo.addExercise(w.id, id) }; return true
        }
        val q = com.repwise.app.engine.UpNext.add(_upNext.value, id) ?: return false
        _upNext.value = q; training?.upNext = q; return true
    }

    fun unqueueNext(id: Long) { _upNext.value = _upNext.value - id; training?.upNext = _upNext.value }

    init {
        // A workout started: the queued exercises go into it, then the queue is cleared.
        viewModelScope.launch {
            activeWorkout.map { it?.id }.distinctUntilChanged().collect { id ->
                if (id == null || _upNext.value.isEmpty()) return@collect
                val queued = _upNext.value
                _upNext.value = emptyList(); training?.upNext = emptyList()
                val have = (kotlinx.coroutines.withTimeoutOrNull(1_500) { activeSets.first { s -> s.isNotEmpty() && s.first().workoutId == id } } ?: emptyList())
                    .map { it.exerciseId }.toSet()
                com.repwise.app.engine.UpNext.toAdd(queued, have).forEach { repo.addExercise(id, it) }
            }
        }
    }

    // ---- your own programs (free)

    val routines: StateFlow<List<com.repwise.app.engine.Routine>> = training?.routines ?: MutableStateFlow(emptyList())

    /** Returns null when saved, otherwise a message for the user. */
    fun saveRoutine(r: com.repwise.app.engine.Routine, known: Set<Long>): String? {
        if (r.id == 0L && !com.repwise.app.engine.Routines.canCreate(routines.value.size, pro.value)) {
            return tr("Free accounts can keep {0} routines. Go Pro to build as many as you like.", com.repwise.app.engine.Routines.FREE_LIMIT)
        }
        val (clean, error) = com.repwise.app.engine.Routines.validate(r, known)
        clean?.let { training?.saveRoutine(it) }
        return error
    }

    fun deleteRoutine(id: Long) { training?.deleteRoutine(id) }

    fun startRoutine(r: com.repwise.app.engine.Routine, then: () -> Unit) = viewModelScope.launch {
        if (activeWorkout.value == null) repo.startRoutine(r)
        then()
    }

    // ---- testing tools (BuildConfig.TEST_TOOLS)

    val hasSampleWorkouts: StateFlow<Boolean> = repo.sampleWorkoutCount.map { it > 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun addSampleWorkouts(onDone: (Int) -> Unit) = viewModelScope.launch { onDone(repo.addSampleWorkouts()) }

    fun removeSampleWorkouts() = viewModelScope.launch { repo.removeSampleWorkouts() }

    fun toggleUnits() = viewModelScope.launch {
        currentProfile?.let { repo.saveProfile(it.copy(useLbs = !it.useLbs)) }
    }

    fun setFeelingOff(on: Boolean) = _choices.update { it.copy(feelingOff = on) }

    fun resetChoices() = _choices.update { SessionChoices() }

    /** "Avoid an area today": session-only, never saved; cleared when the workout is finished. */
    fun toggleAvoid(joint: Joint) = _choices.update { c ->
        c.copy(avoid = if (joint in c.avoid) c.avoid - joint else c.avoid + joint)
    }

    fun setAvoid(areas: Set<Joint>) = _choices.update { it.copy(avoid = areas) }

    // ---------------------------------------------------------------- "why?" / push back

    fun giveFeedback(exerciseId: Long, kind: FeedbackKind) {
        _choices.update { c ->
            val delta = if (kind == FeedbackKind.TOO_HEAVY) -1 else 1
            val next = ((c.loadAdjust[exerciseId] ?: 0) + delta).coerceIn(-4, 4)
            c.copy(loadAdjust = c.loadAdjust + (exerciseId to next))
        }
        viewModelScope.launch { repo.addFeedback(exerciseId, kind) }
    }

    /** What a "Too heavy today" tap changed, so it can be undone. */
    data class TooHeavyResult(val weightKg: Double, val before: List<SetEntity>, val feedbackId: Long)

    /**
     * "Too heavy today" during a workout: the rest of this exercise's sets today go one step lighter (about 5%,
     * at least one plate/dumbbell step), and the tap is saved as feedback. After two of these in 30 days the coach
     * gets more careful with that exercise (it confirms the top of the rep range twice before adding weight).
     * Returns null when there's nothing to lower (holds, bodyweight, already at the lightest step).
     */
    suspend fun tooHeavyToday(exerciseOrder: Int): TooHeavyResult? {
        val open = activeSets.value.filter { it.exerciseOrder == exerciseOrder && !it.completed }
        val first = open.firstOrNull() ?: return null
        val info = exercises.value.firstOrNull { it.id == first.exerciseId }?.toInfo() ?: return null
        if (info.timed) return null
        val step = ProgressionEngine.stepOf(info)
        val changed = open.mapNotNull { s ->
            val current = if (s.weightKg > 0) s.weightKg else s.targetWeightKg ?: return@mapNotNull null
            if (current <= step) return@mapNotNull null
            val next = ProgressionEngine.lighterToday(current, step)
            s to s.copy(targetWeightKg = next, weightKg = if (s.weightKg > 0) next else s.weightKg)
        }
        if (changed.isEmpty()) return null
        changed.forEach { (_, after) -> repo.updateSet(after) }
        val id = repo.addFeedbackUndoable(first.exerciseId, FeedbackKind.TOO_HEAVY)
        val shown = changed.first().second.let { if (it.weightKg > 0) it.weightKg else it.targetWeightKg ?: 0.0 }
        return TooHeavyResult(shown, changed.map { it.first }, id)
    }

    /** Puts the sets back as they were (only those still not logged) and forgets the feedback. */
    fun undoTooHeavy(r: TooHeavyResult) = viewModelScope.launch {
        val now = activeSets.value.associateBy { it.id }
        // Only the weights go back, and only on sets you haven't logged since.
        r.before.forEach { old ->
            now[old.id]?.takeIf { !it.completed }?.let { repo.updateSet(it.copy(targetWeightKg = old.targetWeightKg, weightKg = old.weightKg)) }
        }
        repo.removeFeedback(r.feedbackId)
    }

    // ---------------------------------------------------------------- your own exercises that are now ours

    private val _joinOffers = MutableStateFlow<List<com.repwise.app.data.JoinOffer>>(emptyList())
    val joinOffers: StateFlow<List<com.repwise.app.data.JoinOffer>> = _joinOffers.asStateFlow()
    val joined: StateFlow<List<com.repwise.app.data.JoinedExercise>> = training?.joined ?: MutableStateFlow(emptyList())

    fun refreshJoinOffers() = viewModelScope.launch { _joinOffers.value = repo.joinOffers() }

    fun joinExercises(ids: Set<Long>, onDone: () -> Unit) = viewModelScope.launch {
        training?.let { repo.join(ids, it); _upNext.value = it.upNext }
        _joinOffers.value = repo.joinOffers()
        com.repwise.app.sync.BackupManager.instance?.changed()
        onDone()
    }

    fun undoJoin() = viewModelScope.launch {
        training?.let { repo.undoJoin(it) }
        _joinOffers.value = repo.joinOffers()
        com.repwise.app.sync.BackupManager.instance?.changed()
    }

    // ---------------------------------------------------------------- swaps

    private fun allInfos(): List<ExerciseInfo> = exercises.value.map { it.toInfo() }

    private fun previewFor(from: ExerciseInfo, to: ExerciseInfo, weight: Double?): String {
        val converted = SessionPlanner.convertLoad(from, to, weight)
        val equip = to.gear.label
        val load = when {
            to.timed -> tr("timed")
            converted == null -> tr("you pick the weight")
            converted == 0.0 -> tr("bodyweight")
            to.equipType == EquipType.DUMBBELL -> tr("≈ {0} per dumbbell", Units.w(converted))
            else -> "≈ ${Units.w(converted)}"
        }
        val match = if (to.pattern == from.pattern) tr("same movement") else tr("same muscle")
        return "$equip · $match · $load"
    }

    fun swapOptionsForPlan(item: PlannedExercise): List<SwapChoice> {
        val equipment = currentProfile?.equipment ?: Equipment.FULL_GYM
        val inPlan = _plan.value?.items?.map { it.exercise.id }?.toSet() ?: emptySet()
        val options = SessionPlanner.swapOptions(item.exercise, allInfos(), equipment, _choices.value.avoid, inPlan)
        return bestFirst(item.exercise, options) { previewFor(item.exercise, it, item.sets.firstOrNull()?.weightKg) }
    }

    /** The 3 best alternatives (marked), then everything else in the usual order. */
    private fun bestFirst(from: ExerciseInfo, options: List<ExerciseInfo>, preview: (ExerciseInfo) -> String): List<SwapChoice> {
        val timesDone = completedRows.value.groupBy { it.set.exerciseId }.mapValues { (_, rows) -> rows.map { it.set.workoutId }.distinct().size }
        val best = SessionPlanner.bestSwaps(from, options, timesDone)
        val bestIds = best.map { it.id }.toSet()
        return best.map { SwapChoice(it, preview(it), best = true) } + options.filter { it.id !in bestIds }.map { SwapChoice(it, preview(it)) }
    }

    fun swapPlanned(currentId: Long, newId: Long) = _choices.update { c ->
        val original = c.swaps.entries.firstOrNull { it.value == currentId }?.key ?: currentId
        val swaps = if (newId == original) c.swaps - original else c.swaps + (original to newId)
        c.copy(swaps = swaps, loadAdjust = c.loadAdjust - currentId)
    }

    fun swapOptionsForWorkout(exerciseId: Long, refWeight: Double?): List<SwapChoice> {
        val infos = allInfos()
        val from = infos.firstOrNull { it.id == exerciseId } ?: return emptyList()
        val equipment = currentProfile?.equipment ?: Equipment.FULL_GYM
        val inWorkout = activeSets.value.map { it.exerciseId }.toSet()
        val options = SessionPlanner.swapOptions(from, infos, equipment, _choices.value.avoid, inWorkout)
        return bestFirst(from, options) { previewFor(from, it, refWeight) }
    }

    fun swapInWorkout(order: Int, newExerciseId: Long) = viewModelScope.launch {
        activeWorkout.value?.let { repo.swapInWorkout(it.id, order, newExerciseId) }
    }

    // ---------------------------------------------------------------- workout logging

    fun startPlannedWorkout(onStarted: () -> Unit) = viewModelScope.launch {
        val p = _plan.value ?: return@launch
        if (activeWorkout.value == null) startTagged(p)
        onStarted()
    }

    fun startEmptyWorkout() = viewModelScope.launch { repo.startEmpty() }

    fun addExercise(exerciseId: Long) = viewModelScope.launch {
        activeWorkout.value?.let { repo.addExercise(it.id, exerciseId) }
    }

    /** Several at once, in the order you picked them. */
    fun addExercises(ids: List<Long>) = viewModelScope.launch {
        val w = activeWorkout.value ?: return@launch
        ids.distinct().forEach { repo.addExercise(w.id, it) }
    }

    /** "Coach's next" on the exercise page. */
    suspend fun coachNext(exerciseId: Long): com.repwise.app.engine.PlannedExercise? = repo.nextFor(exerciseId)

    /** Your recent numbers per exercise, for the exercise picker cards. */
    fun exerciseTrends(): Map<Long, com.repwise.app.engine.ExerciseTrend> =
        com.repwise.app.engine.ExerciseTrends.compute(RepWiseRepository.toLogged(completedRows.value))

    fun addSet(order: Int) = viewModelScope.launch {
        activeWorkout.value?.let { repo.addSet(it.id, order) }
    }

    fun removeLastSet(order: Int) = viewModelScope.launch {
        activeWorkout.value?.let { repo.removeLastSet(it.id, order) }
    }

    fun removeExercise(order: Int) = viewModelScope.launch {
        // Training live: a removed exercise you hadn't started counts as skipped for friends doing your workout.
        val block = activeSets.value.filter { it.exerciseOrder == order }
        if (liveState.value != null && block.isNotEmpty() && block.none { it.completed }) {
            canonicalName(block.first().exerciseId)?.let { partner?.sendSkip(it) }
        }
        activeWorkout.value?.let { repo.removeExercise(it.id, order) }
    }

    fun updateSet(set: SetEntity) = viewModelScope.launch { repo.updateSet(set) }

    /** Deletes a set; returns an undo action for the "Set deleted · Undo" bar. */
    fun deleteSetWithUndo(set: SetEntity): () -> Unit {
        viewModelScope.launch { repo.deleteSet(set) }
        return { viewModelScope.launch { repo.restoreSet(set) } }
    }

    fun moveSet(set: SetEntity, targetOrder: Int) = viewModelScope.launch { repo.moveSet(set, targetOrder) }

    fun moveSetToNewExercise(set: SetEntity, exerciseId: Long) = viewModelScope.launch { repo.moveSetToNewExercise(set, exerciseId) }

    private val _adjustNote = MutableStateFlow<Pair<Int, String>?>(null)
    /** (exercise position, message) after the coach changed the rest of an exercise mid-workout. */
    val adjustNote: StateFlow<Pair<Int, String>?> = _adjustNote.asStateFlow()

    /** First time doing this exercise (nothing logged in an earlier workout): its first set finds your weight. */
    fun isFindingWeight(exerciseId: Long, workoutId: Long): Boolean =
        completedRows.value.none { it.set.exerciseId == exerciseId && it.set.workoutId != workoutId }

    /** After a set: set the remaining sets of that exercise from how it went (only sets you haven't changed). */
    private suspend fun adjustRemaining(logged: SetEntity) {
        val tReps = logged.targetReps ?: return
        val tRir = logged.targetRir ?: 2
        val planned = logged.targetWeightKg ?: return
        val ex = exercises.value.firstOrNull { it.id == logged.exerciseId } ?: return
        val same = activeSets.value.filter { it.exerciseOrder == logged.exerciseOrder && it.id != logged.id }
        val finding = same.none { it.completed } && isFindingWeight(logged.exerciseId, logged.workoutId)
        val next = com.repwise.app.engine.InSession.nextWeight(
            logged.weightKg, logged.reps, logged.rir, tReps, tRir, planned, ProgressionEngine.stepOf(ex.toInfo()), finding,
        ) ?: return
        val todo = same.filter { !it.completed && it.targetWeightKg != null && it.weightKg == it.targetWeightKg }
        if (todo.isEmpty()) return
        todo.forEach { repo.updateSet(it.copy(weightKg = next, targetWeightKg = next)) }
        _adjustNote.value = logged.exerciseOrder to when (com.repwise.app.engine.InSession.why(next, logged.weightKg, finding)) {
            com.repwise.app.engine.InSession.Why.FOUND -> tr("Found your weight: next sets at {0}.", Units.w(next))
            com.repwise.app.engine.InSession.Why.LOWER -> tr("That looked hard, so I lowered your next sets to {0}.", Units.w(next))
            com.repwise.app.engine.InSession.Why.SAME_AS_YOURS -> tr("Nice set. Your next sets are {0} too.", Units.w(next))
            com.repwise.app.engine.InSession.Why.HIGHER -> tr("That looked easy, so I raised your next sets to {0}.", Units.w(next))
        }
    }

    data class RecordBreak(val n: Int = 0, val name: String = "", val from: Double = 0.0, val to: Double = 0.0, val reps: Int = 0)
    private val _recordBurst = MutableStateFlow(RecordBreak())
    /** Bumped when a set beats your best on that exercise (before this workout): the record burst plays. */
    val recordBurst: StateFlow<RecordBreak> = _recordBurst.asStateFlow()

    /** "How many more?" answered after the set was logged: kept with it, and the next sets are worked out again. */
    fun rateSet(setId: Long, rir: Int) = viewModelScope.launch {
        val s = activeSets.value.firstOrNull { it.id == setId && it.completed } ?: return@launch
        val rated = s.copy(rir = rir.coerceIn(0, 3))
        repo.updateSet(rated)
        val planned = s.targetWeightKg ?: return@launch
        val ex = exercises.value.firstOrNull { it.id == s.exerciseId } ?: return@launch
        val same = activeSets.value.filter { it.exerciseOrder == s.exerciseOrder && it.id != s.id }
        val finding = same.none { it.completed } && isFindingWeight(s.exerciseId, s.workoutId)
        fun next(r: Int?): Double? { return com.repwise.app.engine.InSession.nextWeight(s.weightKg, s.reps, r, s.targetReps ?: return null, s.targetRir ?: 2, planned, ProgressionEngine.stepOf(ex.toInfo()), finding) }
        val before = next(s.rir)
        if (before != null && next(rated.rir) == null) {
            // It went as planned after all: back to the coach's weight.
            same.filter { !it.completed && it.weightKg == before && it.targetWeightKg == before }.forEach { repo.updateSet(it.copy(weightKg = planned, targetWeightKg = planned)) }
            _adjustNote.value = null
        } else adjustRemaining(rated)
    }

    fun toggleSet(set: SetEntity, checked: Boolean) = viewModelScope.launch {
        val firstSet = checked && activeSets.value.none { it.completed } && !clockStarted.value
        if (checked && set.weightKg > 0 && set.reps > 0) {
            val before = loggedSets.value.filter { it.exerciseId == set.exerciseId && it.workoutId != set.workoutId }.maxOfOrNull { it.weightKg }
            if (before != null && set.weightKg > before && com.repwise.app.engine.AntiCheat.plausibleRecord(set.weightKg, set.reps, before)) {
                _recordBurst.value = RecordBreak(_recordBurst.value.n + 1, exercises.value.firstOrNull { it.id == set.exerciseId }?.name ?: "", before, set.weightKg, set.reps)
            }
        }
        repo.updateSet(set.copy(completed = checked))
        if (firstSet) startClockNow(logged = true)
        if (checked && set.weightKg > 0) adjustRemaining(set)
        if (liveState.value != null) canonicalName(set.exerciseId)?.let { name ->
            if (checked) partner?.sendSet(name, set.setIndex + 1, set.weightKg, set.reps) else partner?.sendUnset(name, set.setIndex + 1)
        }
        if (checked) {
            val rest = restAfterMs(set)
            restExercise = exercises.value.firstOrNull { it.id == set.exerciseId }?.name
            if (rest <= 0L) {
                // Superset partner or a drop is next: go straight on.
                _restEndsAt.value = null
            } else {
                _restEndsAt.value = System.currentTimeMillis() + rest
                _restTotalMs.value = rest
                if (liveState.value != null) partner?.sendRest((rest / 1000).toInt())
            }
        }
    }

    /** Logs a set from the workout focus card (completes it and starts the rest timer). */
    fun logSet(set: SetEntity) = toggleSet(set, true)

    /** Start the clock now (the Start button), or at the first logged set (minus about a minute). */
    fun startClockNow(logged: Boolean = false) = viewModelScope.launch {
        val w = activeWorkout.value ?: return@launch
        if (_clockStarted.value && !logged) return@launch
        val now = System.currentTimeMillis()
        repo.startClock(w.id, if (logged) com.repwise.app.engine.WorkoutClock.startFor(now, w.startedAt) else now)
        _clockStarted.value = true
        goLive()
    }

    /** Friends who may see you can now see you training. */
    private suspend fun goLive() {
        if (joiningFriend || liveState.value != null) return
        val plan = activeSets.value.groupBy { it.exerciseOrder }.toSortedMap().values.mapNotNull { g ->
            canonicalName(g.first().exerciseId)?.let { com.repwise.app.auth.IroncueApi.LivePlanItem(it, g.size) }
        }
        friends?.onWorkoutStarted(activeWorkout.value?.title ?: tr("Workout"), plan)
    }

    /** Leaving a workout with nothing logged: keep its exercises as a routine instead. */
    fun saveActiveAsRoutine(name: String): String? {
        val sets = activeSets.value
        if (sets.isEmpty()) return tr("Add an exercise first.")
        val items = sets.groupBy { it.exerciseOrder }.toSortedMap().values.map { g ->
            com.repwise.app.engine.RoutineItem(g.first().exerciseId, g.size.coerceIn(1, 10), (g.first().targetReps ?: g.first().reps).coerceIn(1, 50))
        }
        return saveRoutine(com.repwise.app.engine.Routine(0, name.trim().take(40).ifBlank { tr("My routine") }, items.take(com.repwise.app.engine.Routines.MAX_ITEMS)),
            exercises.value.map { it.id }.toSet())
    }

    fun extendRest(seconds: Int) {
        val now = System.currentTimeMillis()
        val add = seconds * 1000L
        _restEndsAt.update { (it?.coerceAtLeast(now) ?: now) + add }
        _restTotalMs.update { (it + add).coerceAtLeast(15_000L) }
        // Remember your own rest time for this exercise.
        restExercise?.let { training?.setRestOverride(it, (_restTotalMs.value / 1000).toInt()) }
    }

    /** The exercise whose rest is running (to remember a changed rest time). */
    private var restExercise: String? = null

    /** Rest after logging [set]: by exercise and reps, your own time if you set one, none inside a superset round or before a drop. */
    private fun restAfterMs(set: SetEntity): Long {
        val ex = exercises.value.firstOrNull { it.id == set.exerciseId }
        val name = ex?.name ?: ""
        val entry = com.repwise.app.engine.ExerciseCatalog.byName[name]
        val repsOnly = ex != null && com.repwise.app.engine.ExerciseCatalog.isRepsOnly(name, ex.equipType,
            com.repwise.app.engine.ExerciseCatalog.gear(name, ex.equipType))
        val base = com.repwise.app.engine.RestRules.seconds(name, ex?.isCompound == true, entry?.pattern, repsOnly,
            set.targetReps ?: set.reps, training?.restOverride(name))
        val slots = activeSets.value.map {
            com.repwise.app.engine.RestRules.Slot(it.exerciseOrder, it.setIndex, it.supersetGroup, it.dropSet, it.completed || it.id == set.id)
        }
        val done = com.repwise.app.engine.RestRules.Slot(set.exerciseOrder, set.setIndex, set.supersetGroup, set.dropSet, true)
        return com.repwise.app.engine.RestRules.restAfter(done, slots, base) * 1000L
    }

    fun supersetWithNext(order: Int) = viewModelScope.launch { activeWorkout.value?.let { repo.supersetWithNext(it.id, order) } }
    fun leaveSuperset(order: Int) = viewModelScope.launch { activeWorkout.value?.let { repo.leaveSuperset(it.id, order) } }
    fun addDrop(set: SetEntity) = viewModelScope.launch {
        repo.addDrop(set, exercises.value.firstOrNull { it.id == set.exerciseId }?.incrementKg ?: 2.5)
    }

    /** Whether "Add drop" fits this exercise (isolation, cable or machine moves). */
    fun dropAllowed(exerciseId: Long): Boolean {
        val ex = exercises.value.firstOrNull { it.id == exerciseId } ?: return false
        val gear = com.repwise.app.engine.ExerciseCatalog.gear(ex.name, ex.equipType)
        val machine = gear == com.repwise.app.model.Gear.MACHINE || gear == com.repwise.app.model.Gear.CABLE
        return com.repwise.app.engine.RestRules.dropAllowed(ex.name, ex.isCompound, machine) && ex.equipType != com.repwise.app.model.EquipType.BODYWEIGHT
    }

    fun skipRest() { _restEndsAt.value = null }

    /** The lock-screen workout (Android notification): what to show, from the active workout and rest timer. */
    val workoutNotice: StateFlow<com.repwise.app.notify.WorkoutNotice?> =
        combine(activeWorkout, activeSets, _restEndsAt, exercises, clockStarted) { w, sets, rest, exs, started ->
            if (w == null || !started) return@combine null
            val next = sets.firstOrNull { !it.completed }
            val name = next?.let { n -> exs.firstOrNull { it.id == n.exerciseId }?.name }
            val block = next?.let { n -> sets.filter { it.exerciseOrder == n.exerciseOrder } }
            com.repwise.app.notify.WorkoutNotice(
                workout = w.title,
                current = next?.let { tr("{0} · Set {1} of {2}", name ?: tr("Exercise"), block!!.indexOf(it) + 1, block.size) },
                target = next?.let { n ->
                    val reps = n.targetReps ?: n.reps
                    val kg = n.targetWeightKg ?: n.weightKg
                    if (kg > 0) "${Units.w(kg)} × $reps" else tr("{0} reps", reps)
                },
                restEndsAt = rest,
                canLog = next != null,
                done = sets.count { it.completed }, total = sets.size,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Buttons on the lock-screen workout. */
    fun onWorkoutAction(a: com.repwise.app.notify.WorkoutNotification.Action) {
        when (a) {
            com.repwise.app.notify.WorkoutNotification.Action.ADD30 -> extendRest(30)
            com.repwise.app.notify.WorkoutNotification.Action.SKIP -> skipRest()
            com.repwise.app.notify.WorkoutNotification.Action.DONE -> activeSets.value.firstOrNull { !it.completed }?.let { s ->
                // Logged as planned: the planned weight and reps.
                logSet(s.copy(weightKg = s.targetWeightKg ?: s.weightKg, reps = s.targetReps ?: s.reps, completed = true))
            }
        }
    }

    /** Counts for badges your sets can't tell: warm-ups, training live with someone, a lighter week or a whole program done. */
    private fun noteBadgeFacts(training: TrainingStore, workoutId: Long) {
        val now = System.currentTimeMillis()
        var f = training.badgeFacts.value
        if (com.repwise.app.engine.WarmupsDone.now) f = f.plus(com.repwise.app.engine.BadgeKind.WARMED_UP, now)
        val me = partnerState.value.myId ?: accounts?.userId
        val others = liveState.value?.events.orEmpty().any { it.userId != me && it.userId.isNotBlank() && it.type == "set" }
        if (others) f = f.plus(com.repwise.app.engine.BadgeKind.GYM_PARTNER, now)
        val a = activeProgram.value
        val p = com.repwise.app.engine.ProgramCatalog.byId(a?.id)
        if (a != null && p != null && workoutId == training.programWorkoutId) {
            val before = com.repwise.app.engine.ProgramCatalog.progress(p, a)
            val after = com.repwise.app.engine.ProgramCatalog.progress(p, com.repwise.app.engine.ProgramCatalog.advance(a))
            if (before.deload && (after.finished || after.week != before.week)) f = f.plus(com.repwise.app.engine.BadgeKind.EASY_WEEK, now)
            if (after.finished && !before.finished) {
                f = f.plus(com.repwise.app.engine.BadgeKind.FINISHER, now)
                training.addToShelf(listOf(com.repwise.app.engine.ShelfPiece(p.id, now, a.completed + 1)))
            }
        }
        training.setBadgeFacts(f)
    }

    /** A post's muscles for the small body; from its exercises when it doesn't say. */
    fun postHeat(w: com.repwise.app.auth.IroncueApi.FeedItem): Map<String, Double> =
        com.repwise.app.ui.heatOfMuscles(w.muscles).ifEmpty { heatOfNames(w.exercises.map { it.name }) }

    /** The plate for a post: sets per muscle, from the post itself or from its exercises (older posts). */
    fun postGrooves(w: com.repwise.app.auth.IroncueApi.FeedItem): List<Int> =
        com.repwise.app.engine.IronPlate.groovesOfKeys(w.muscles).takeIf { g -> g.any { it > 0 } }
            ?: com.repwise.app.engine.IronPlate.grooves(w.exercises.mapNotNull { e -> muscleNamed(e.name)?.let { it to e.sets } })
    /** The muscle an exercise (English name) trains. */
    fun muscleNamed(n: String): com.repwise.app.model.Muscle? = exercises.value.firstOrNull { (canonicalName(it.id) ?: it.name).equals(n, ignoreCase = true) }?.muscle

    /** The record a post can show as a broken number: the biggest weight jump of the workout. */
    private fun broken(sets: List<LoggedSet>, before: List<LoggedSet>): org.json.JSONObject? = sets.groupBy { it.exerciseId }.mapNotNull { (id, rows) ->
        val top = rows.maxWith(compareBy<LoggedSet>({ it.weightKg }, { it.reps }))
        val old = before.filter { it.exerciseId == id }.maxOfOrNull { it.weightKg } ?: 0.0
        if (old <= 0 || top.weightKg <= old || !com.repwise.app.engine.AntiCheat.plausibleRecord(top.weightKg, top.reps, old)) null else Triple(id, old, top)
    }.maxByOrNull { (_, old, top) -> (top.weightKg - old) / old }?.let { (id, old, top) ->
        org.json.JSONObject().put("name", canonicalName(id) ?: "").put("from", old).put("to", top.weightKg).put("reps", top.reps.coerceIn(1, 100))
    }
    private fun pieceJson(s: com.repwise.app.engine.ShelfPiece): org.json.JSONObject? {
        val w = com.repwise.app.engine.ProgramCatalog.byId(s.program)?.weeks ?: return null
        return org.json.JSONObject().put("kind", s.piece.key).put("weeks", w).put("workouts", s.workouts).put("program", s.program)
    }

    /** Finished programs' pieces, oldest first. */
    val shelf: StateFlow<List<com.repwise.app.engine.ShelfPiece>> = training?.shelf ?: MutableStateFlow(emptyList())

    /** The piece on Home as a picture name, for the widget. */
    fun forgeName(): String {
        val (p, stage) = com.repwise.app.ui.forgeOf(programView.value, history.value.size, currentProfile?.daysPerWeek ?: 3, currentProfile?.goal)
        return com.repwise.app.ui.IronArt.forge(p, stage)
    }
    /** The last workout's plate, for the widget. */
    val lastGrooves: StateFlow<List<Int>> = combine(repo.completedSets, localizedExercises) { rows, exs ->
        val sets = RepWiseRepository.toLogged(rows); val last = sets.maxOfOrNull { it.startedAt }; val byId = exs.associate { it.id to it.muscle }
        if (last == null) emptyList() else com.repwise.app.engine.IronPlate.grooves(sets.filter { it.startedAt == last }.groupBy { it.exerciseId }.mapNotNull { (id, s) -> byId[id]?.let { it to s.size } })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun noteCrewWeeks(weeks: Int) { training?.let { it.setBadgeFacts(it.badgeFacts.value.atLeast(com.repwise.app.engine.BadgeKind.CREW_GOAL, weeks, System.currentTimeMillis())) } }

    /** "Do it again": a new workout with the same exercises, sets and reps; your coach fills in the weights. */
    fun repeatWorkout(workoutId: Long, onStarted: () -> Unit) = viewModelScope.launch {
        if (activeWorkout.value == null) {
            val rows = repo.setsFor(workoutId).first().filter { it.completed }
            val items = rows.groupBy { it.exerciseOrder }.toSortedMap().values.map { b ->
                com.repwise.app.engine.RoutineItem(b.first().exerciseId, b.size.coerceIn(com.repwise.app.engine.Routines.SET_RANGE), b.map { it.reps }.sorted()[b.size / 2].coerceIn(com.repwise.app.engine.Routines.REP_RANGE))
            }.take(com.repwise.app.engine.Routines.MAX_ITEMS)
            if (items.isEmpty()) return@launch
            repo.startRoutine(com.repwise.app.engine.Routine(name = repo.workout(workoutId).first()?.title ?: tr("Workout"), items = items))
        }
        onStarted()
    }

    fun finishWorkout(onDone: () -> Unit) = viewModelScope.launch {
        activeWorkout.value?.let { w ->
            val done = activeSets.value.filter { it.completed }
            inviteWorkoutFinished(w.id, done.size)
            val names = exercises.value.associate { it.id to it.name }
            val logged = done.map { LoggedSet(it.exerciseId, w.id, it.weightKg, it.reps, it.rir, w.startedAt) }
            val history = RepWiseRepository.toLogged(completedRows.value)
            val records = Records.detect(logged, history, names, timedIds())
            val infos = allInfos().associateBy { it.id }
            val goal = currentProfile?.daysPerWeek ?: 3
            val factsBefore = training?.badgeFacts?.value ?: com.repwise.app.engine.BadgeFacts()
            if (done.isNotEmpty() && training != null) noteBadgeFacts(training, w.id)
            com.repwise.app.engine.WarmupsDone.now = false
            val newBadges = com.repwise.app.engine.Achievements.newlyEarned(
                com.repwise.app.engine.Achievements.compute(history, infos, goal, facts = factsBefore),
                com.repwise.app.engine.Achievements.compute(history + logged, infos, goal, facts = training?.badgeFacts?.value ?: factsBefore),
            )
            repo.finish(w.id)
            if (training != null && w.id == training.programWorkoutId) {
                training.programWorkoutId = -1
                if (done.isNotEmpty()) activeProgram.value?.let { training.setProgram(com.repwise.app.engine.ProgramCatalog.advance(it)) }
                // A workout of the program on trial uses up one of the free trial workouts.
                val t = training.trial.value
                if (done.isNotEmpty() && t != null && !pro.value && t.programId == activeProgram.value?.id && t.workouts < com.repwise.app.engine.ProgramCatalog.TRIAL_WORKOUTS)
                    training.setTrial(t.copy(workouts = t.workouts + 1))
            }
            if (done.isNotEmpty()) com.repwise.app.health.HealthSync.saveWorkout(w.title, w.startedAt, System.currentTimeMillis())
            if (done.isNotEmpty()) com.repwise.app.telemetry.Telemetry.workoutFinished()
            if (done.isNotEmpty()) {
                val minutes = (System.currentTimeMillis() - w.startedAt) / 60_000
                val lines = done.groupBy { it.exerciseOrder }.toSortedMap().values.map { g ->
                    val best = g.maxWith(compareBy<SetEntity>({ it.weightKg }, { it.reps }))
                    val bt = if (best.weightKg > 0) "${Units.w(best.weightKg)} × ${best.reps}" else "${best.reps} reps"
                    tr("{0} · {1} sets · {2}", names[g.first().exerciseId] ?: tr("Exercise"), g.size, bt)
                }
                val volume = done.sumOf { it.weightKg * it.reps }
                // Who was in the live session with you (before leaving it below).
                val togetherWith = liveState.value?.let { l ->
                    val ps = partnerState.value
                    val me = ps.myId ?: accounts?.userId
                    // Everyone who logged something in the session with you (crew or friends).
                    val names = l.events.filter { it.userId != me && it.name.isNotBlank() }.associate { it.userId to it.name }
                    (names.keys + l.online).filter { it != me }.distinct().mapNotNull { id ->
                        (ps.crew?.members?.firstOrNull { m -> m.id == id }?.name ?: names[id])?.split(" ")?.first()?.ifBlank { null }
                    }
                }.orEmpty()
                if (liveState.value != null) { partner?.sendFinish(done.size, volume); partner?.leaveAfterWorkout() }
                val facts = com.repwise.app.engine.WorkoutSummary.compute(logged, history, infos, records.size)
                val story = buildList {
                    val total = Units.whole(facts.volumeKg)
                    val pct = facts.changePct
                    when {
                        facts.volumeKg <= 0 -> add(tr("{0} sets done.", facts.sets))
                        pct == null -> add(tr("You lifted {0} in total.", total))
                        pct > 0 -> add(tr("You lifted {0} in total, {1}% more than last time.", total, pct))
                        pct < 0 -> add(tr("You lifted {0} in total, {1}% less than last time. Easier days are part of the plan.", total, -pct))
                        else -> add(tr("You lifted {0} in total, the same as last time.", total))
                    }
                    if (facts.topMuscles.isNotEmpty()) {
                        val m = facts.topMuscles.map { it.label.lowercase() }
                        add(tr("Most of the work: {0}.", m.joinToString(tr(" and "))))
                    }
                    if (togetherWith.isNotEmpty()) add(tr("You trained together with {0}.", togetherWith.joinToString(", ")))
                }
                val summaryJson = org.json.JSONObject()
                    .put("startedAt", w.startedAt).put("finishedAt", System.currentTimeMillis()).put("title", w.title)
                    .put("minutes", minutes).put("sets", done.size).put("volumeKg", volume)
                    .put("exercises", org.json.JSONArray(done.groupBy { it.exerciseOrder }.toSortedMap().values.take(20).map { g ->
                        val best = g.maxWith(compareBy<SetEntity>({ it.weightKg }, { it.reps }))
                        org.json.JSONObject().put("name", canonicalName(g.first().exerciseId) ?: "").put("sets", g.size)
                            .put("reps", g.map { it.targetReps ?: it.reps }.sorted()[g.size / 2].coerceIn(1, 100))
                            .put("best", bestText(g.first().exerciseId, best))
                    }))
                    .put("records", org.json.JSONArray(records.take(10).map { it.text })).put("unit", com.repwise.app.engine.PostUnits.mine)
                    .put("muscles", org.json.JSONArray(facts.muscleSets.map { (m, n) -> org.json.JSONObject().put("key", m.name.lowercase()).put("sets", n) }))
                    .apply { facts.changePct?.let { put("changePct", it) }; broken(logged, history)?.let { put("broken", it) } }
                val finishedPiece = training?.shelf?.value?.lastOrNull()?.takeIf { System.currentTimeMillis() - it.at in 0..60_000 }
                finishedPiece?.let { pieceJson(it) }?.let { summaryJson.put("piece", it) }
                partner?.postSummary(org.json.JSONObject()
                    .put("startedAt", w.startedAt).put("finishedAt", System.currentTimeMillis()).put("title", w.title)
                    .put("minutes", minutes).put("sets", done.size).put("volumeKg", volume)
                    .put("exercises", org.json.JSONArray(done.groupBy { it.exerciseOrder }.toSortedMap().values.take(20).map { g ->
                        val best = g.maxWith(compareBy<SetEntity>({ it.weightKg }, { it.reps }))
                        org.json.JSONObject().put("name", canonicalName(g.first().exerciseId) ?: "").put("sets", g.size)
                            .put("best", bestText(g.first().exerciseId, best))
                    }))
                    .put("records", org.json.JSONArray(records.take(10).map { it.text })).put("unit", com.repwise.app.engine.PostUnits.mine))
                syncCommunity(force = true)
                maybeAskReview(records.size, history.map { it.workoutId }.toSet().size + 1)
                _celebration.value = Celebration(
                    records,
                    ShareSummary(w.title, tr("{0} min · {1} sets · {2}", minutes, done.size, Units.whole(volume)), lines.take(6), records.map { it.text }),
                    newBadges,
                    story = story,
                    facts = facts,
                    post = summaryJson,
                    together = togetherWith,
                    finished = finishedPiece,
                    wins = buildList {
                        com.repwise.app.engine.Wins.week(history, logged, goal)?.let { add(it) }
                        // Strength goals are part of Pro.
                        if (pro.value) training?.goals?.value?.forEach { g ->
                            com.repwise.app.engine.Wins.strength(g, names[g.exerciseId] ?: tr("Exercise"), goalPoints(history, g.exerciseId), goalPoints(logged, g.exerciseId).firstOrNull(), System.currentTimeMillis())?.let { add(it) }
                        }
                        newBadges.maxByOrNull { it.def.tier }?.let { add(com.repwise.app.engine.Wins.badge(it)) }
                    },
                )
            }
        }
        _restEndsAt.value = null
        resetChoices()
        backup?.changed()
        refreshFairScore()
        onDone()
    }

    // ---------------------------------------------------------------- records, badges, body log

    /** Every badge earned so far, plus progress toward the next one of each kind. */
    val trophies: StateFlow<com.repwise.app.engine.Trophies?> = combine(repo.completedSets, localizedExercises, repo.profile, useLbs, training?.badgeFacts ?: MutableStateFlow(com.repwise.app.engine.BadgeFacts())) { rows, exs, p, lbs, facts ->
        com.repwise.app.engine.Achievements.compute(RepWiseRepository.toLogged(rows), exs.associate { it.id to it.toInfo() }, p?.daysPerWeek ?: 3, lbs, facts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** XP and level: every workout counts. */
    val xpLevel: StateFlow<com.repwise.app.engine.Xp.Level> = repo.completedSets
        .map { com.repwise.app.engine.Xp.level(com.repwise.app.engine.Xp.fromHistory(RepWiseRepository.toLogged(it))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.repwise.app.engine.Xp.level(0))

    /** Your best set on every exercise. */
    val bestLifts: StateFlow<List<com.repwise.app.engine.BestLift>> = combine(repo.completedSets, localizedExercises) { rows, exs ->
        com.repwise.app.engine.BestLifts.compute(RepWiseRepository.toLogged(rows), exs.associate { it.id to it.name })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _showTopLifts = MutableStateFlow(training?.showTopLifts == true)
    val showTopLifts: StateFlow<Boolean> = _showTopLifts.asStateFlow()

    /** Shows (or hides) your top 3 lifts on your public profile. Only the name, weight, reps and date are sent. */
    fun setShowTopLifts(on: Boolean) = viewModelScope.launch {
        val token = accounts?.sessionToken
        val lifts = com.repwise.app.engine.RecordsWall.top3(bestLifts.value).map {
            com.repwise.app.auth.IroncueApi.TopLift(com.repwise.app.engine.I18n.english(it.name), it.weightKg, it.reps, it.at)
        }
        if (token != null) com.repwise.app.auth.IroncueApi.setTopLifts(token, if (on && lifts.isNotEmpty()) lifts else null)
        training?.showTopLifts = on
        _showTopLifts.value = on
    }

    val bodyLog: StateFlow<List<com.repwise.app.engine.BodyEntry>> = repo.bodyLog
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** [shown] is in the unit on screen (kg/lb, cm/in or %). Returns an error message, or null when saved. */
    fun addBody(metric: com.repwise.app.engine.BodyMetric, shown: Double?, takenAt: Long, onSaved: (Long) -> Unit = {}): String? {
        val stored = shown?.let { metric.fromDisplay(it) } ?: return tr("Enter a number.")
        if (stored !in metric.validStored) return tr("That number looks off. Check it and try again.")
        viewModelScope.launch { onSaved(repo.addBody(metric, stored, takenAt)) }
        if (metric == com.repwise.app.engine.BodyMetric.WEIGHT) com.repwise.app.health.HealthSync.saveWeight(stored, takenAt)
        return null
    }

    fun deleteBody(id: Long) = viewModelScope.launch { repo.deleteBody(id) }

    // ---- the last deleted workout, kept for 24 hours
    private val _deleted = MutableStateFlow(com.repwise.app.data.DeletedWorkout.parse(training?.deletedWorkout)?.takeIf { it.open(System.currentTimeMillis()) })
    val deletedWorkout: StateFlow<com.repwise.app.data.DeletedWorkout?> = _deleted.asStateFlow()
    private fun keepDeleted(d: com.repwise.app.data.DeletedWorkout?) { _deleted.value = d; training?.deletedWorkout = d?.toJson() }
    /** Home checks this when it opens: after 24 hours the copy is erased. */
    fun checkDeleted() { if (_deleted.value?.open(System.currentTimeMillis()) == false) keepDeleted(null) }

    fun restoreWorkout() = viewModelScope.launch {
        val d = _deleted.value ?: return@launch
        val id = repo.restore(d, System.currentTimeMillis()) ?: return@launch
        if (d.program && activeProgram.value != null) training?.programWorkoutId = id
        keepDeleted(null)
    }

    fun discardWorkout() = viewModelScope.launch {
        activeWorkout.value?.let { w -> repo.copyForBin(w.id, w.id == training?.programWorkoutId, System.currentTimeMillis())?.let(::keepDeleted) }
        // A discarded workout also leaves the train-together session (and closes it if you were the last one in it).
        if (liveState.value != null) partner?.leaveAfterWorkout()
        activeWorkout.value?.let { repo.deleteWorkout(it.id); if (it.id == training?.programWorkoutId) training.programWorkoutId = -1 }
        _restEndsAt.value = null
    }

    /** Deletes the workout here, its crew summary and its public post, then updates goals, boards and challenges. */
    fun deleteWorkout(id: Long) = viewModelScope.launch {
        repo.deleteWorkout(id)?.let { partner?.deleteSummary(it) }
        syncCommunity(force = true)
    }
    // ---------------------------------------------------------------- v0.8: Pro, programs, goals, streaks, recap


    fun startBlock(weeks: Int) { training?.startBlock(weeks.coerceIn(4, 8)) }
    fun endBlock() { training?.endBlock() }

    /** The best estimated max of each workout with this exercise. */
    private fun goalPoints(sets: List<LoggedSet>, exerciseId: Long): List<E1rmPoint> = sets.filter { it.exerciseId == exerciseId }.groupBy { it.workoutId }.values
        .map { r -> E1rmPoint(r.first().startedAt, r.maxOf { ProgressionEngine.e1rm(it.weightKg, it.reps, it.rir) }) }.filter { it.value > 0 }

    /** Your three strongest lifts for the "My records" slab. */
    fun winRecords(): List<com.repwise.app.engine.WinRecord> =
        com.repwise.app.engine.Wins.records(RepWiseRepository.toLogged(completedRows.value), exercises.value.associate { it.id to it.name })

    val goals: StateFlow<List<GoalView>> = combine(
        training?.goals ?: MutableStateFlow(emptyList<StrengthGoal>()), repo.completedSets, localizedExercises, useLbs,
    ) { goals, rows, exs, _ ->
        val now = System.currentTimeMillis()
        goals.map { g ->
            val name = exs.firstOrNull { it.id == g.exerciseId }?.name ?: tr("Exercise")
            val pts = rows.filter { it.set.exerciseId == g.exerciseId }.groupBy { it.set.workoutId }.map { (_, r) ->
                E1rmPoint(r.first().startedAt, r.maxOf { ProgressionEngine.e1rm(it.set.weightKg, it.set.reps, it.set.rir) })
            }.filter { it.value > 0 }
            GoalView(g, name, Goals.status(g, name, pts, now))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** [targetDisplay] is in the unit the user sees; [deadline] is epoch ms. */
    fun addGoal(exerciseId: Long, targetDisplay: Double, deadline: Long) {
        training?.addGoal(StrengthGoal(exerciseId, Units.fromDisplay(targetDisplay), deadline, System.currentTimeMillis()))
    }

    fun removeGoal(exerciseId: Long) { training?.removeGoal(exerciseId) }

    val streak: StateFlow<Streak?> = combine(repo.finishedWorkouts, repo.profile) { ws, p ->
        if (ws.isEmpty()) null else Streaks.compute(ws.map { it.startedAt }, p?.daysPerWeek ?: 3, System.currentTimeMillis())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _planSeenWeek = MutableStateFlow(training?.planSeenWeek ?: Long.MIN_VALUE)

    /**
     * The Monday plan card on Today: shown on Monday and Tuesday until you close it. It's recomputed from your
     * history, profile, program and streak, so it always matches what the coach will do.
     */
    val weekPlan: StateFlow<com.repwise.app.engine.WeekPlan?> = combine(
        combine(completedRows, repo.profile, localizedExercises) { rows, p, exs -> Triple(rows, p, exs) },
        blockStatus, programView, streak, _planSeenWeek,
    ) { (rows, p, exs), block, pv, st, seen ->
        if (p == null) return@combine null
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val dow = java.time.Instant.ofEpochMilli(now).atZone(zone).dayOfWeek
        if (dow != java.time.DayOfWeek.MONDAY && dow != java.time.DayOfWeek.TUESDAY) return@combine null
        val week = Streaks.weekIndex(now)
        if (seen == week) return@combine null
        val muscleOf = exs.associate { it.id to it.muscle }
        val balance = com.repwise.app.engine.MuscleBalance.compute(RepWiseRepository.toLogged(rows), muscleOf, 14, now)
        com.repwise.app.engine.WeekPlanner.compute(
            week, p.daysPerWeek, balance, block, pv?.program?.name, pv?.progress, st,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // ---------------------------------------------------------------- invite a friend

    private val _invite = MutableStateFlow<com.repwise.app.auth.IroncueApi.InviteInfo?>(null)
    val invite: StateFlow<com.repwise.app.auth.IroncueApi.InviteInfo?> = _invite.asStateFlow()

    /** Loads your code and progress; also tells the app whether to have workouts timed for an invite. */
    suspend fun loadInvite(): com.repwise.app.auth.IroncueApi.Result<com.repwise.app.auth.IroncueApi.InviteInfo> {
        val r = withAccount { com.repwise.app.auth.IroncueApi.invite(it) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok) applyInvite(r.value)
        return r
    }

    suspend fun claimInvite(code: String): com.repwise.app.auth.IroncueApi.Result<com.repwise.app.auth.IroncueApi.InviteInfo> {
        val r = withAccount { com.repwise.app.auth.IroncueApi.claimInvite(it, code) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok) applyInvite(r.value)
        return r
    }

    private fun applyInvite(i: com.repwise.app.auth.IroncueApi.InviteInfo) {
        _invite.value = i
        // The server says whether workouts still need timing: an invite in progress, or a founding-member spot.
        training?.invitePending = i.timeWorkouts
    }

    /** Set to the founding-member number right after this account qualifies (shows the celebration once). */
    private val _founderCelebration = MutableStateFlow<Int?>(null)
    val founderCelebration: StateFlow<Int?> = _founderCelebration.asStateFlow()
    fun dismissFounderCelebration() { _founderCelebration.value = null }

    /** A workout started while an invite is pending: the server notes the time (the phone's clock isn't trusted). */
    private fun inviteWorkoutStarted(workoutId: Long) = viewModelScope.launch {
        if (training?.invitePending != true) return@launch
        if (training.inviteWorkout?.substringBefore(':') == workoutId.toString()) return@launch
        val r = withAccount { com.repwise.app.auth.IroncueApi.inviteStart(it) }
        val token = (r as? com.repwise.app.auth.IroncueApi.Result.Ok)?.value
        if (token == null) { if (r is com.repwise.app.auth.IroncueApi.Result.Ok) training.invitePending = false; return@launch }
        training.inviteWorkout = "$workoutId:$token"
    }

    /** The workout finished: send the set count; the server decides whether it counts. */
    private fun inviteWorkoutFinished(workoutId: Long, sets: Int) = viewModelScope.launch {
        val saved = training?.inviteWorkout ?: return@launch
        if (saved.substringBefore(':') != workoutId.toString()) return@launch
        training.inviteWorkout = null
        val wasFounder = _invite.value?.founder?.number
        val r = withAccount { com.repwise.app.auth.IroncueApi.inviteFinish(it, saved.substringAfter(':'), sets) }
        if (r is com.repwise.app.auth.IroncueApi.Result.Ok && r.value.counted) {
            val founder = r.value.founder
            if (founder != null && wasFounder == null) _founderCelebration.value = founder
            loadInvite()
        }
    }

    // A new active workout while an invite is pending: ask the server to time it.
    init {
        viewModelScope.launch { if (accounts?.sessionToken != null) runCatching { loadInvite() } }
        viewModelScope.launch {
            activeWorkout.map { it?.id }.distinctUntilChanged().collect { id -> if (id != null) inviteWorkoutStarted(id) }
        }
    }

    fun shouldShowPickToFollow(): Boolean = training?.pickToFollowShown != true
    fun markPickToFollowShown() { training?.pickToFollowShown = true }

    fun dismissWeekPlan() {
        val w = weekPlan.value?.week ?: return
        training?.planSeenWeek = w
        _planSeenWeek.value = w
    }

    val recap: StateFlow<MonthlyRecap?> = combine(repo.completedSets, localizedExercises, useLbs) { rows, exs, _ ->
        if (rows.isEmpty()) return@combine null
        val zone = ZoneId.systemDefault()
        val first = LocalDate.now(zone).withDayOfMonth(1)
        fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
        Recaps.month(RepWiseRepository.toLogged(rows), exs.map { it.toInfo() }, ms(first), ms(first.plusMonths(1)), ms(first.minusMonths(1)))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // ---- personal records after a workout

    private val _celebration = MutableStateFlow<Celebration?>(null)
    val celebration: StateFlow<Celebration?> = _celebration.asStateFlow()
    fun dismissCelebration() { _celebration.value = null }

    // ---- rating prompt: after a personal record or the 5th workout (the store decides whether it shows)

    private val _askReview = MutableStateFlow(false)
    val askReview: StateFlow<Boolean> = _askReview.asStateFlow()
    fun reviewAsked() { _askReview.value = false }

    private fun maybeAskReview(records: Int, workoutsDone: Int) {
        val t = training ?: return
        if (records <= 0 && workoutsDone != 5) return
        if (!com.repwise.app.engine.ReviewRules.shouldAsk(t.reviewAsks, t.reviewAskedAt, System.currentTimeMillis())) return
        t.reviewAsks = t.reviewAsks + 1
        t.reviewAskedAt = System.currentTimeMillis()
        _askReview.value = true
    }

    // ---- ask the coach (offline)

    private val _chat = MutableStateFlow<List<ChatLine>>(emptyList())
    val chat: StateFlow<List<ChatLine>> = _chat.asStateFlow()
    private val _chatSuggestions = MutableStateFlow(CoachQA.starters)
    val chatSuggestions: StateFlow<List<String>> = _chatSuggestions.asStateFlow()

    fun ask(question: String) {
        // Only the questions on screen can be asked: no free text anywhere in the coach.
        val q = question
        if (q !in _chatSuggestions.value) return
        val history = RepWiseRepository.buildHistory(completedRows.value)
        val a = CoachQA.answer(q, allInfos(), history, currentProfile?.toCoach(), System.currentTimeMillis())
        _chat.update { (it + ChatLine(true, q) + ChatLine(false, a.text)).takeLast(40) }
        _chatSuggestions.value = (a.suggestions + CoachQA.starters).distinct().filter { it != q }.take(6)
    }

    private var planLanguage = com.repwise.app.engine.I18n.lang

    /** Rebuilds texts made by the coach (plan, notes) after the phone's language changes. */
    fun onLanguageMaybeChanged() {
        val now = com.repwise.app.engine.I18n.lang
        if (now == planLanguage) return
        planLanguage = now
        language.value = now
        _choices.update { it.copy(language = now) }
        _chat.value = emptyList()
        _chatSuggestions.value = CoachQA.starters
    }

    fun clearChat() { _chat.value = emptyList(); _chatSuggestions.value = CoachQA.starters }

    // ---- custom exercises

    fun addCustomExercise(
        name: String, muscle: Muscle, equip: EquipType, compound: Boolean,
        onResult: (String?) -> Unit,
    ) = viewModelScope.launch {
        when (val r = repo.addCustomExercise(name, muscle, equip, compound)) {
            is RepWiseRepository.CustomResult.Added -> {
                activeWorkout.value?.let { repo.addExercise(it.id, r.id) }
                onResult(null)
            }
            is RepWiseRepository.CustomResult.Error -> onResult(r.message)
        }
    }

    // ---- past workouts

    fun workout(id: Long) = repo.workout(id)
    fun workoutSets(id: Long) = repo.setsFor(id)
    fun editSet(set: SetEntity) = viewModelScope.launch { repo.updateSet(set) }
    fun deleteSet(set: SetEntity) = viewModelScope.launch { repo.deleteSet(set) }
    fun renameWorkout(id: Long, title: String) = viewModelScope.launch { repo.renameWorkout(id, title) }

    fun shareSummaryFor(item: HistoryItem): ShareSummary =
        ShareSummary(item.workout.title, tr("{0} min · {1} sets · {2}", item.durationMin, item.setCount, Units.whole(item.volumeKg)), item.lines.take(6), emptyList())

    // ---- export

    fun exportCsv(onReady: (String) -> Unit) = viewModelScope.launch { onReady(CsvExport.build(repo.csvRows())) }

    /** Adds the workouts from a CSV import (nothing is overwritten; duplicates are skipped). */
    fun importCsv(p: com.repwise.app.engine.CsvImport.Parsed, mapping: Map<String, String?>, lbs: Boolean, onDone: (Int) -> Unit) = viewModelScope.launch {
        val b = com.repwise.app.engine.CsvImport.toBackup(p, mapping, lbs, System.currentTimeMillis())
        val n = backup?.import(b) ?: 0
        refreshPlan()
        onDone(n)
    }
}
