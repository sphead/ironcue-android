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
import kotlinx.coroutines.launch

/** What the Friends screen and the workout show about training now with friends. */
data class FriendsState(
    val loaded: Boolean = false,
    val settings: IroncueApi.FriendSettings = IroncueApi.FriendSettings("nobody", false),
    val friends: List<IroncueApi.Friend> = emptyList(),
    /** Your own session while you train (friends may ask to join). */
    val mine: IroncueApi.MyFriendSession? = null,
    /** Hide this workout from friends (cleared when it ends). */
    val invisible: Boolean = false,
    /** A request you sent: session id → "pending" | "accepted" | "quiet" (they aren't taking anyone right now). */
    val asked: Map<String, String> = emptyMap(),
    val message: String? = null,
    /** Requests whose banner you closed (they still wait on the Requests screen). */
    val hidden: Set<String> = emptySet(),
    /** The last person you said no to, for "Undo" (cleared after [FriendsManager.UNDO_SECONDS]). */
    val lastNo: IroncueApi.FriendRequest? = null,
    val lastNoAt: Long = 0,
    /** People you said "don't ask again" to (Privacy). */
    val notAsking: List<IroncueApi.NotAsking> = emptyList(),
) {
    val pendingRequests: List<IroncueApi.FriendRequest> get() = mine?.requests?.filter { it.status == "pending" }.orEmpty()
    /** Waiting requests whose banner is still showing. */
    val bannerRequests: List<IroncueApi.FriendRequest> get() = pendingRequests.filter { it.userId !in hidden }
    /** People you said no to in this workout ("Let in" still works). */
    val declinedRequests: List<IroncueApi.FriendRequest> get() = mine?.requests?.filter { it.status == "declined" }.orEmpty()
    val trainingNow: List<IroncueApi.Friend> get() = friends.filter { it.live != null }
}

/**
 * Training now with friends: who can see you, close friends, your session while you train, and requests to join
 * (sent and received). The live channel itself is the crew's [PartnerManager] socket.
 */
class FriendsManager(context: Context, private val accounts: AccountStore, private val partner: PartnerManager) {
    companion object { const val UNDO_SECONDS = 10 }
    private val prefs = context.getSharedPreferences("friends", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(FriendsState(invisible = prefs.getBoolean("invisible", false)))
    val state: StateFlow<FriendsState> = _state.asStateFlow()
    private var poller: Job? = null
    private val token get() = accounts.sessionToken

    fun refresh() = scope.launch { load() }

    private suspend fun load() {
        val t = token ?: run { _state.value = FriendsState(); return }
        when (val r = IroncueApi.friends(t)) {
            is Result.Ok -> {
                _state.update {
                    it.copy(loaded = true, settings = r.value.settings, friends = r.value.friends, mine = r.value.mine, message = null, notAsking = r.value.notAsking,
                        asked = it.asked + r.value.friends.mapNotNull { f -> f.live?.let { l -> l.status?.let { st -> l.session.id to st } } })
                }
                // A close friend came in without asking: open the live channel for them.
                val m = r.value.mine
                if (m != null && m.requests.any { it.status == "accepted" } && partner.live.value?.session?.id != m.session.id && partner.live.value == null) {
                    partner.join(m.session, friend = true, onOpen = {})
                }
            }
            Result.Offline -> _state.update { it.copy(message = tr("No connection. Try again when you're online.")) }
            is Result.Rejected -> Unit
        }
    }

    fun setVisibility(v: String) = act { t ->
        if (IroncueApi.setFriendSettings(t, visibility = v) is Result.Ok) {
            _state.update { it.copy(settings = it.settings.copy(visibility = v), mine = if (v == "nobody") null else it.mine) }
            if (v == "nobody") endMineLocally()
        }
    }

    fun setNotify(on: Boolean) = act { t ->
        if (IroncueApi.setFriendSettings(t, notify = on) is Result.Ok) _state.update { it.copy(settings = it.settings.copy(notify = on)) }
    }

    fun setCloseAuto(on: Boolean) = act { t ->
        if (IroncueApi.setFriendSettings(t, closeAuto = on) is Result.Ok) _state.update { it.copy(settings = it.settings.copy(closeAuto = on)) }
    }

    fun setClose(friendId: String, close: Boolean) = act { t ->
        if (IroncueApi.setCloseFriend(t, friendId, close) is Result.Ok) {
            _state.update { s -> s.copy(friends = s.friends.map { if (it.id == friendId) it.copy(close = close) else it }) }
        }
    }

    /** "Go invisible" for this workout: friends can't see it (your session ends if one is open). */
    fun setInvisible(on: Boolean) {
        prefs.edit().putBoolean("invisible", on).apply()
        _state.update { it.copy(invisible = on) }
        if (on) {
            val m = _state.value.mine ?: return
            _state.update { it.copy(mine = null) }
            if (partner.live.value?.session?.id == m.session.id) partner.leave(end = true)
            else token?.let { t -> scope.launch { IroncueApi.endFriendLive(t, m.session.id) } }
        }
    }

    /** A workout started: open your session if friends may see you (not when hidden, invisible or already live). */
    fun onWorkoutStarted(title: String, plan: List<IroncueApi.LivePlanItem>) = scope.launch {
        val t = token ?: return@launch
        if (!_state.value.loaded) load()
        val s = _state.value
        if (s.settings.visibility == "nobody" || s.invisible || partner.live.value != null || s.mine != null) return@launch
        val r = IroncueApi.startFriendLive(t, title, plan)
        if (r is Result.Ok && r.value != null) {
            _state.update { it.copy(mine = IroncueApi.MyFriendSession(r.value!!, emptyList())) }
            startPolling()
        }
    }

    /** The workout finished or was discarded: your session ends, and "invisible" resets for next time. */
    fun onWorkoutEnded() {
        prefs.edit().putBoolean("invisible", false).apply()
        endMineLocally()
        _state.update { it.copy(invisible = false, asked = emptyMap(), hidden = emptySet(), lastNo = null, lastNoAt = 0) }
    }

    private fun endMineLocally() {
        val m = _state.value.mine ?: return
        _state.update { it.copy(mine = null) }
        stopPolling()
        if (partner.live.value?.session?.id == m.session.id) partner.leave(end = true)
        else token?.let { t -> scope.launch { IroncueApi.endFriendLive(t, m.session.id) } }
    }

    /** Ask to join a friend's session. [onAccepted] runs once they say yes (checked every few seconds while waiting). */
    fun ask(session: IroncueApi.LiveSession, onAccepted: (IroncueApi.LiveSession) -> Unit) = act { t ->
        when (val r = IroncueApi.askToJoin(t, session.id)) {
            is Result.Ok -> {
                _state.update { it.copy(asked = it.asked + (session.id to r.value)) }
                if (r.value == "accepted") onAccepted(session) else waitForAnswer(session, onAccepted)
            }
            is Result.Rejected -> _state.update {
                it.copy(asked = it.asked - session.id, message = if (r.error == "full") tr("Their workout is full right now.") else tr("They aren't training any more."))
            }
            Result.Offline -> _state.update { it.copy(message = tr("No connection. Try again when you're online.")) }
        }
    }

    private fun waitForAnswer(session: IroncueApi.LiveSession, onAccepted: (IroncueApi.LiveSession) -> Unit) = scope.launch {
        val t = token ?: return@launch
        repeat(120) {           // about 10 minutes
            delay(5_000)
            val st = _state.value.asked[session.id]
            if (st != "pending" && st != "quiet") return@launch
            when (val r = IroncueApi.friendSession(t, session.id)) {
                is Result.Ok -> when (val v = r.value.status) {
                    "accepted" -> { _state.update { it.copy(asked = it.asked + (session.id to "accepted")) }; onAccepted(r.value.session); return@launch }
                    // Not taking anyone right now: keep listening, they can still let you in. You're never told "no".
                    "pending", "quiet" -> _state.update { it.copy(asked = it.asked + (session.id to v)) }
                }
                is Result.Rejected -> if (r.code == 404) { _state.update { it.copy(asked = it.asked - session.id, message = tr("They aren't training any more.")) }; return@launch }
                Result.Offline -> Unit
            }
        }
    }

    /** Take back a request that wasn't answered. */
    fun cancelAsk(sessionId: String) = act { t ->
        IroncueApi.endFriendLive(t, sessionId)
        _state.update { it.copy(asked = it.asked - sessionId) }
    }

    /**
     * Host: accept (also someone you said no to: "Let in") or say no. Accepting opens the live channel; [onOpen] runs
     * when it's connected. Saying no can be undone for a few seconds ([undoNo]).
     */
    fun answer(userId: String, accept: Boolean, never: Boolean = false, onOpen: () -> Unit = {}) = act { t ->
        val m = _state.value.mine ?: return@act
        val before = m.requests.firstOrNull { it.userId == userId } ?: return@act
        when (val r = IroncueApi.answerJoin(t, m.session.id, userId, accept, never = never)) {
            is Result.Ok -> {
                setStatus(userId, if (accept) "accepted" else "declined")
                if (accept) {
                    _state.update { it.copy(lastNo = null) }
                    if (partner.live.value?.session?.id != m.session.id) partner.join(m.session, friend = true, onOpen = onOpen)
                } else {
                    val at = System.currentTimeMillis()
                    _state.update { it.copy(lastNo = before, lastNoAt = at) }
                    if (never) load()
                    scope.launch { delay(UNDO_SECONDS * 1000L); _state.update { s -> if (s.lastNoAt == at) s.copy(lastNo = null, lastNoAt = 0) else s } }
                }
            }
            is Result.Rejected -> {
                _state.update { it.copy(message = if (accept && before.status == "declined") tr("Your workout is full (5 friends at most).") else null) }
                load()
            }
            Result.Offline -> _state.update { it.copy(message = tr("No connection. Try again when you're online.")) }
        }
    }

    /** Take back a no: they're waiting again. */
    fun undoNo(userId: String) = act { t ->
        val m = _state.value.mine ?: return@act
        _state.update { it.copy(lastNo = null, lastNoAt = 0) }
        if (IroncueApi.answerJoin(t, m.session.id, userId, accept = false, undo = true) is Result.Ok) {
            setStatus(userId, "pending")
            _state.update { it.copy(hidden = it.hidden - userId) }
            load()
        }
    }

    /** Privacy: turn someone you said "don't ask again" to back on. */
    fun askAgain(userId: String) = act { t ->
        if (IroncueApi.askAgain(t, userId) is Result.Ok) _state.update { s -> s.copy(notAsking = s.notAsking.filter { it.userId != userId }) }
    }

    /**
     * Invite friends to the workout you're doing (it opens a session for them if there isn't one, even when you're
     * hidden from everyone else). They join without asking.
     */
    fun invite(userIds: List<String>, title: String, plan: List<IroncueApi.LivePlanItem>) = act { t ->
        if (userIds.isEmpty()) return@act
        if (_state.value.mine == null) {
            val r = IroncueApi.startFriendLive(t, title, plan, invite = true)
            val s = (r as? Result.Ok)?.value
            if (s == null) { _state.update { it.copy(message = tr("Couldn't send the invite. Try again.")) }; return@act }
            _state.update { it.copy(mine = IroncueApi.MyFriendSession(s, emptyList())) }
            startPolling()
        }
        val m = _state.value.mine ?: return@act
        when (IroncueApi.inviteToLive(t, m.session.id, userIds)) {
            is Result.Ok -> _state.update { it.copy(message = null) }
            Result.Offline -> _state.update { it.copy(message = tr("No connection. Try again when you're online.")) }
            is Result.Rejected -> _state.update { it.copy(message = tr("Couldn't send the invite. Try again.")) }
        }
    }

    /** Close a request's banner: it keeps waiting on the Requests screen. */
    fun hideRequest(userId: String) = _state.update { it.copy(hidden = it.hidden + userId) }

    private fun setStatus(userId: String, status: String) = _state.update { s ->
        s.copy(mine = s.mine?.let { mm -> mm.copy(requests = mm.requests.map { if (it.userId == userId) it.copy(status = status) else it }) })
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    /** While your session is open: look for requests (a push also arrives when they're set up). */
    private fun startPolling() {
        if (poller != null) return
        poller = scope.launch {
            while (_state.value.mine != null) {
                delay(15_000)
                load()
            }
            poller = null
        }
    }

    private fun stopPolling() { poller?.cancel(); poller = null }

    private fun act(block: suspend (String) -> Unit) {
        val t = token ?: return
        scope.launch { block(t) }
    }

    fun reset() {
        stopPolling()
        prefs.edit().clear().apply()
        _state.value = FriendsState()
    }
}
