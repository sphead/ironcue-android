package com.repwise.app.partner

import android.content.Context
import com.repwise.app.auth.AccountStore
import com.repwise.app.auth.IroncueApi
import com.repwise.app.auth.IroncueApi.Result
import com.repwise.app.engine.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class PartnerState(
    val signedIn: Boolean = false,
    val loading: Boolean = false,
    val myId: String? = null,
    /** Your crew (a partner is a crew of two). Null until someone has joined. */
    val crew: IroncueApi.Crew? = null,
    val invite: IroncueApi.Invite? = null,
    val feed: List<IroncueApi.FeedItem> = emptyList(),
    /** Fair-fight scores (everyone's), newest month first. */
    val scores: List<IroncueApi.Score> = emptyList(),
    /** An open "train together" session you can join (started by anyone in the crew). */
    val liveAvailable: IroncueApi.LiveSession? = null,
    val message: String? = null,
    val busy: Boolean = false,
    /** A code from an invite link, waiting for you to confirm joining. */
    val pendingCode: String? = null,
    /** You're Pro (crews of up to 6). */
    val pro: Boolean = false,
    /** You just joined a crew: show the welcome screen once. */
    val justJoined: Boolean = false,
    /** Share a summary of each finished workout with the crew (your choice; on by default). */
    val shareSummaries: Boolean = true,
) {
    val isOwner: Boolean get() = crew != null && crew.ownerId == myId
    val hasRoom: Boolean get() = crew == null || crew.members.size < crew.maxMembers
}

/** Something that happened in a live session (a set logged, a cheer…), from either person. */
data class LiveEvent(
    val type: String, val userId: String, val name: String, val at: Long,
    val exercise: String? = null, val set: Int? = null, val weightKg: Double? = null, val reps: Int? = null,
    val seconds: Int? = null, val sets: Int? = null, val volumeKg: Double? = null, val emoji: String? = null,
    /** For a reaction to someone's set: who it's for. */
    val to: String? = null,
    /** For "exercise": its place in the sender's workout. */
    val index: Int? = null,
)

data class LiveState(
    val session: IroncueApi.LiveSession,
    /** A session with friends (not your crew): its host ends it when they finish; guests just leave. */
    val friend: Boolean = false,
    val connected: Boolean = false,
    val online: Set<String> = emptySet(),
    val events: List<LiveEvent> = emptyList(),
)

/**
 * Crews (training partners) on this phone: invites, the shared feed and goal, and live "train together"
 * sessions (a WebSocket to api.ironcue.app that reconnects on its own if the gym Wi-Fi drops).
 */
class PartnerManager(context: Context, private val accounts: AccountStore) {
    private val prefs = context.getSharedPreferences("partner", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).connectTimeout(15, TimeUnit.SECONDS).build()

    private val _state = MutableStateFlow(PartnerState(shareSummaries = prefs.getBoolean("share_summaries", true)))
    val state: StateFlow<PartnerState> = _state.asStateFlow()

    private val _live = MutableStateFlow<LiveState?>(null)
    val live: StateFlow<LiveState?> = _live.asStateFlow()

    private var socket: WebSocket? = null
    private var reconnect: Job? = null
    private var poller: Job? = null

    private val token get() = accounts.sessionToken

    fun refresh() = scope.launch { load() }

    private var lastLoad = 0L
    @Volatile private var focused = false

    /** On app resume: skip the 3 server calls if we loaded less than a minute ago. */
    fun refreshIfStale() { if (System.currentTimeMillis() - lastLoad > 60_000) refresh() }

    /** The Together tab is on screen: check for sessions every 30 s instead of every 2 min. */
    fun setFocused(on: Boolean) {
        val was = focused; focused = on
        if (on && !was) { refreshIfStale(); if (poller != null) { stopPolling(); startPolling() } }
    }

    private suspend fun load() {
        val t = token
        lastLoad = System.currentTimeMillis()
        if (t == null) { _state.update { PartnerState(signedIn = false, pendingCode = it.pendingCode) }; return }
        _state.update { it.copy(signedIn = true, loading = true) }
        val myId = accounts.userId ?: (IroncueApi.me(t) as? Result.Ok)?.value?.also { accounts.userId = it }
        val crewR = IroncueApi.crew(t)
        if (crewR is Result.Rejected && crewR.code == 401) {
            _state.update { it.copy(loading = false, message = tr("Sign in again to use partner mode.")) }
            return
        }
        val crew = (crewR as? Result.Ok)?.value
        val feed = if (crew != null) (IroncueApi.feed(t) as? Result.Ok)?.value else IroncueApi.Feed(emptyList(), emptyList())
        val current = if (crew != null) (IroncueApi.currentLive(t) as? Result.Ok)?.value else null
        _state.update {
            it.copy(
                loading = false, myId = myId, crew = if (crewR is Result.Ok) crew else it.crew,
                invite = if (crew != null && crew.members.size >= crew.maxMembers) null else it.invite,
                feed = feed?.items ?: it.feed, scores = feed?.scores ?: it.scores, liveAvailable = current,
                message = if (crewR == Result.Offline) tr("No connection. Partner updates will show when you're back online.") else null,
            )
        }
        if (crew != null) prefs.edit().putLong("linkedAt", crew.members.firstOrNull { m -> m.id == myId }?.since ?: crew.createdAt).apply()
        // Rejoin a session you were in (app restarted, phone locked…).
        if (current != null && _live.value == null && prefs.getString("joined", null) == current.id) join(current)
        if (current == null && _live.value != null && _live.value?.friend != true) leave(end = false)
    }

    /** While the app is open: look for a new crew session (30 s on the Together tab, 2 min elsewhere,
     *  never while connected to a live session — the socket already pushes updates). */
    fun startPolling() {
        if (poller?.isActive == true || token == null) return
        poller = scope.launch {
            delay(if (focused) 30_000 else 120_000)
            while (isActive) {
                if (_state.value.crew != null && _live.value == null) {
                    token?.let { t -> (IroncueApi.currentLive(t) as? Result.Ok)?.let { r -> _state.update { it.copy(liveAvailable = r.value) } } }
                }
                delay(if (focused) 30_000 else 120_000)
            }
        }
    }

    fun stopPolling() { poller?.cancel(); poller = null }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun setPro(pro: Boolean) = _state.update { it.copy(pro = pro) }

    /** From an invite link (ironcue://join/CODE or ironcue.app/join/?c=CODE). */
    fun setPendingCode(code: String?) = _state.update { it.copy(pendingCode = code?.uppercase()?.filter { c -> c.isLetterOrDigit() }?.takeIf { c -> c.length == 8 }) }

    fun createInvite(fresh: Boolean = false) = action { t ->
        when (val r = IroncueApi.createInvite(t, fresh)) {
            is Result.Ok -> _state.update { it.copy(invite = r.value) }
            is Result.Rejected -> if (r.code == 409) {
                _state.update { it.copy(message = tr("Your crew is full. Ironcue Pro lets the crew's owner have up to 6 people.")) }
                load()
            } else fail()
            Result.Offline -> offline()
        }
    }

    fun join(code: String) = action { t ->
        when (val r = IroncueApi.joinCrew(t, code.trim())) {
            is Result.Ok -> { _state.update { it.copy(crew = r.value, invite = null, pendingCode = null, justJoined = true) }; load() }
            is Result.Rejected -> _state.update {
                it.copy(message = when (r.error) {
                    "already_in_crew" -> tr("You're already in a crew. Leave it first, then try again.")
                    "crew_full" -> tr("That crew is full.")
                    "own_crew" -> tr("That's your own invite. Share it with the people you train with.")
                    else -> tr("That code didn't work. Check it, or ask for a new link (codes last 7 days).")
                }, pendingCode = null)
            }
            Result.Offline -> offline()
        }
    }

    fun leaveCrew() = action { t ->
        when (IroncueApi.leaveCrew(t)) {
            is Result.Ok, is Result.Rejected -> { leave(end = false); _state.update { it.copy(crew = null, invite = null, feed = emptyList(), scores = emptyList(), liveAvailable = null) }; load() }
            Result.Offline -> offline()
        }
    }

    fun keep(ids: List<String>) = action { t ->
        when (val r = IroncueApi.keepInCrew(t, ids)) {
            is Result.Ok -> { _state.update { it.copy(crew = r.value ?: it.crew) }; load() }
            is Result.Rejected -> { if (r.code == 409) load() else fail() }
            Result.Offline -> offline()
        }
    }

    fun startOwn() = action { t ->
        when (IroncueApi.leaveCrew(t)) {
            is Result.Ok, is Result.Rejected -> { leave(end = false); _state.update { it.copy(crew = null, invite = null, feed = emptyList(), scores = emptyList(), liveAvailable = null) } }
            Result.Offline -> { offline(); return@action }
        }
        (IroncueApi.createInvite(t, false) as? Result.Ok)?.let { r -> _state.update { it.copy(invite = r.value) } }
        load()
    }

    fun removeMember(memberId: String) = action { t ->
        when (IroncueApi.removeMember(t, memberId)) {
            is Result.Ok -> load()
            is Result.Rejected -> fail()
            Result.Offline -> offline()
        }
    }

    fun setCrewStatus(target: Int?) = action { t ->
        val c = _state.value.crew ?: return@action
        val me = _state.value.myId
        _state.update { s -> s.copy(crew = c.copy(members = c.members.map { if (it.id == me) it.copy(target = target, back = it.back && target != null) else it })) }
        if (IroncueApi.setCrewStatus(t, target) !is Result.Ok) { _state.update { it.copy(crew = c) }; fail() }
    }

    fun setWeeklyGoal(goal: Int) = action { t ->
        val c = _state.value.crew ?: return@action
        val g = goal.coerceIn(1, 42)
        _state.update { it.copy(crew = c.copy(weeklyGoal = g)) }
        if (IroncueApi.setWeeklyGoal(t, g) !is Result.Ok) { _state.update { it.copy(crew = c) }; fail() }
    }

    /** Synced program: [split] null turns it off. The rotation starts on this week's Monday. */
    /** Picks the crew's program (everyone starts at week 1), or null to stop. */
    fun setCrewProgram(programId: String?, daysPerWeek: Int, onDone: () -> Unit = {}) = action { t ->
        if (_state.value.crew == null) return@action
        when (IroncueApi.setCrewProgram(t, programId, daysPerWeek)) {
            is Result.Ok -> { load(); onDone() }
            is Result.Rejected -> fail()
            Result.Offline -> offline()
        }
    }

    fun setSync(split: String?, days: List<Int>) = action { t ->
        if (_state.value.crew == null) return@action
        val anchor = com.repwise.app.engine.SyncedSchedule.mondayOf(java.time.LocalDate.now()).toString()
        when (IroncueApi.setSync(t, split, days.sorted(), anchor)) {
            is Result.Ok -> load()
            is Result.Rejected -> fail()
            Result.Offline -> offline()
        }
    }

    /** Sends your fair-fight score for a month (only kept while you're in a crew). */
    fun postScore(period: String, pct: Double?, lifts: Int, sessions: Int) {
        if (_state.value.crew == null) return
        val t = token ?: return
        scope.launch {
            if (IroncueApi.putScore(t, period, pct, lifts, sessions) is Result.Ok) {
                (IroncueApi.feed(t) as? Result.Ok)?.value?.let { f -> _state.update { it.copy(scores = f.scores, feed = f.items) } }
            }
        }
    }

    fun dismissWelcome() = _state.update { it.copy(justJoined = false) }

    /** Turning sharing off stops new summaries; what was shared stays until you delete it or leave. */
    fun setShareSummaries(on: Boolean) {
        prefs.edit().putBoolean("share_summaries", on).apply()
        _state.update { it.copy(shareSummaries = on) }
    }

    /** Shares a finished workout's summary with your crew (only stored while you're in one, and only if you allow it). */
    fun postSummary(summary: JSONObject) {
        if (_state.value.crew == null || !_state.value.shareSummaries) return
        val t = token ?: return
        scope.launch { if (IroncueApi.putActivity(t, summary) is Result.Ok) load() }
    }

    /** Also removes the workout's public post, so it runs whenever you're signed in (crew or not). */
    fun deleteSummary(startedAt: Long) {
        val t = token ?: return
        scope.launch { IroncueApi.deleteActivity(t, startedAt) }
    }

    // ---------------------------------------------------------------- live

    fun startLive(title: String, plan: List<IroncueApi.LivePlanItem>, onStarted: (IroncueApi.LiveSession) -> Unit = {}) = action { t ->
        when (val r = IroncueApi.startLive(t, title, plan)) {
            is Result.Ok -> { _state.update { it.copy(liveAvailable = r.value) }; join(r.value); onStarted(r.value) }
            is Result.Rejected -> fail()
            Result.Offline -> offline()
        }
    }

    fun join(session: IroncueApi.LiveSession, friend: Boolean = false, onOpen: () -> Unit = {}) {
        val t = token ?: return
        if (_live.value?.session?.id == session.id && socket != null) return
        socket?.close(1000, "switch")
        if (friend) prefs.edit().remove("joined").apply() else prefs.edit().putString("joined", session.id).apply()
        _live.value = LiveState(session, friend = friend)
        connect(session, t, attempt = 0, onOpen)
    }

    private fun connect(session: IroncueApi.LiveSession, t: String, attempt: Int, onOpen: () -> Unit = {}) {
        val req = Request.Builder().url("${IroncueApi.BASE.replace("https", "wss")}/v1/live/${session.id}/ws")
            .header("authorization", "Bearer $t").build()
        socket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _live.update { it?.copy(connected = true) }
                onOpen()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text == "pong") return
                val o = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (o.optString("type")) {
                    "snapshot" -> {
                        val evs = o.optJSONArray("events")
                        val list = if (evs == null) emptyList() else (0 until evs.length()).mapNotNull { evs.optJSONObject(it)?.let(::event) }
                        _live.update { it?.copy(events = list, online = online(o)) }
                    }
                    "event" -> o.optJSONObject("event")?.let(::event)?.let { e -> _live.update { it?.copy(events = (it.events + e).takeLast(3000)) } }
                    "presence" -> _live.update { it?.copy(online = online(o)) }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = dropped(webSocket, session, t, attempt, code)
            override fun onFailure(webSocket: WebSocket, t2: Throwable, response: Response?) =
                dropped(webSocket, session, t, attempt, response?.code ?: 0)
        })
    }

    private fun dropped(ws: WebSocket, session: IroncueApi.LiveSession, t: String, attempt: Int, code: Int) {
        if (ws != socket) return            // an old socket we replaced
        _live.update { it?.copy(connected = false) }
        if (_live.value?.session?.id != session.id) return
        if (code == 404 || code == 410 || code == 401 || code == 4001) {   // session over or not ours
            leave(end = false)
            _state.update { it.copy(liveAvailable = it.liveAvailable?.takeIf { s -> s.id != session.id }) }
            return
        }
        reconnect?.cancel()
        reconnect = scope.launch {
            delay(listOf(1_000L, 2_000L, 5_000L, 10_000L)[attempt.coerceAtMost(3)])
            if (_live.value?.session?.id == session.id) connect(session, t, attempt + 1)
        }
    }

    /**
     * Your workout is over (finished or discarded): leave the session. If nobody else is still in it,
     * close it too, so it doesn't linger and block a new one.
     */
    fun leaveAfterWorkout() {
        val l = _live.value ?: return
        if (l.friend) { leave(end = true); return }
        val me = _state.value.myId
        val othersHere = l.online.any { it != me }
        leave(end = !othersHere)
    }

    /** Leaves the session on this phone; [end] also closes it for everyone (when the host finishes). */
    fun leave(end: Boolean) {
        val s = _live.value?.session
        val wasFriend = _live.value?.friend == true
        prefs.edit().remove("joined").apply()
        reconnect?.cancel()
        val ws = socket
        socket = null
        _live.value = null
        ws?.close(1000, "bye")
        // A friend session: the host ends it (nothing is kept), a guest leaves it. Either way the server forgets it now.
        if (wasFriend && s != null) { token?.let { t -> scope.launch { IroncueApi.endFriendLive(t, s.id) } }; return }
        if (end && s != null) token?.let { t -> scope.launch { IroncueApi.endLive(t, s.id); _state.update { it.copy(liveAvailable = null) } } }
    }

    /** You moved on to an exercise (friends doing your workout follow), or skipped one. */
    fun sendExercise(exercise: String, index: Int) = send(JSONObject().put("type", "exercise").put("exercise", exercise).put("index", index))
    fun sendSkip(exercise: String) = send(JSONObject().put("type", "skip").put("exercise", exercise))

    fun sendSet(exercise: String, set: Int, weightKg: Double, reps: Int) =
        send(JSONObject().put("type", "set").put("exercise", exercise).put("set", set).put("weightKg", weightKg).put("reps", reps))

    fun sendUnset(exercise: String, set: Int) = send(JSONObject().put("type", "unset").put("exercise", exercise).put("set", set))
    fun sendRest(seconds: Int) = send(JSONObject().put("type", "rest").put("seconds", seconds))
    fun sendFinish(sets: Int, volumeKg: Double) = send(JSONObject().put("type", "finish").put("sets", sets).put("volumeKg", volumeKg))
    /** A cheer for everyone, or (with [to]) a reaction to someone's exercise or set. */
    fun cheer(emoji: String, to: String? = null, exercise: String? = null, set: Int? = null) = send(
        JSONObject().put("type", "cheer").put("emoji", emoji).apply {
            if (to != null) put("to", to)
            if (to != null && exercise != null) put("exercise", exercise)
            if (to != null && exercise != null && set != null) put("set", set)
        },
    )

    private fun send(o: JSONObject) { socket?.send(o.toString()) }

    // ---------------------------------------------------------------- helpers

    private fun action(block: suspend (String) -> Unit) {
        val t = token ?: return
        scope.launch {
            _state.update { it.copy(busy = true, message = null) }
            try { block(t) } finally { _state.update { it.copy(busy = false) } }
        }
    }

    private fun fail() = _state.update { it.copy(message = tr("Something went wrong. Please try again.")) }
    private fun offline() = _state.update { it.copy(message = tr("No connection. Try again when you're online.")) }

    private fun online(o: JSONObject): Set<String> = o.optJSONArray("online")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()

    private fun event(o: JSONObject) = LiveEvent(
        type = o.optString("type"), userId = o.optString("userId"), name = o.optString("name"), at = o.optLong("at"),
        exercise = o.optString("exercise").takeIf { it.isNotEmpty() }, set = o.optInt("set").takeIf { o.has("set") },
        weightKg = o.optDouble("weightKg").takeIf { o.has("weightKg") }, reps = o.optInt("reps").takeIf { o.has("reps") },
        seconds = o.optInt("seconds").takeIf { o.has("seconds") }, sets = o.optInt("sets").takeIf { o.has("sets") },
        index = o.optInt("index").takeIf { o.has("index") },
        volumeKg = o.optDouble("volumeKg").takeIf { o.has("volumeKg") }, emoji = o.optString("emoji").takeIf { it.isNotEmpty() },
        to = o.optString("to").takeIf { it.isNotEmpty() },
    )

    val linkedAt: Long get() = prefs.getLong("linkedAt", 0)

    /** Sign out / account deleted. */
    fun reset() {
        leave(end = false)
        stopPolling()
        prefs.edit().clear().apply()
        _state.value = PartnerState()
    }

    companion object {
        val CHEERS = listOf("🔥", "💪", "👏", "😅", "⏱️", "❤️", "🎉", "😮")
        /** Reactions offered on someone's set. */
        val REACTIONS = listOf("🔥", "💪", "👏", "❤️", "🎉", "😮")
    }
}
