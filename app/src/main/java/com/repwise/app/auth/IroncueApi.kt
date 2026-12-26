package com.repwise.app.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The Ironcue server (api.ironcue.app). Only used when the user signs in; the app works fully offline. */
object IroncueApi {
    /** Always the real server, except in the debug build made for the CI picture tour. */
    val TEST: Boolean = com.repwise.app.BuildConfig.TEST_TOOLS && com.repwise.app.BuildConfig.TEST_API.isNotEmpty()
    val BASE: String = if (TEST) com.repwise.app.BuildConfig.TEST_API else "https://api.ironcue.app"

    data class Session(val token: String, val userId: String, val name: String?, val email: String?, val termsVersion: String? = null)

    sealed interface Result<out T> {
        data class Ok<T>(val value: T) : Result<T>
        /** The server said no (for example an expired or rejected sign-in). */
        data class Rejected(val code: Int, val error: String = "") : Result<Nothing>
        /** No connection or the server couldn't be reached. */
        data object Offline : Result<Nothing>
    }

    /** Exchanges a Google ID token for an Ironcue session (creates the account the first time). */
    suspend fun signInWithGoogle(idToken: String, device: String): Result<Session> =
        call("POST", "/v1/auth/google", null, JSONObject().put("idToken", idToken).put("device", device)) { body ->
            val user = body.optJSONObject("user")
            Session(
                token = body.getString("token"),
                userId = user?.optString("id").orEmpty(),
                name = user?.optString("name")?.takeIf { it.isNotBlank() },
                email = user?.optString("email")?.takeIf { it.isNotBlank() && it != "null" },
                termsVersion = user?.takeIf { !it.isNull("termsVersion") }?.optString("termsVersion"),
            )
        }

    /** Records on the account that this version of the terms was accepted. */
    suspend fun acceptTerms(token: String, version: String): Result<Unit> =
        call("PUT", "/v1/me/terms", token, JSONObject().put("version", version)) { }

    suspend fun signOut(token: String): Result<Unit> = call("POST", "/v1/auth/signout", token, null) { }

    /** Every other phone is signed out; returns how many. */
    suspend fun signOutOthers(token: String): Result<Int> = call("POST", "/v1/auth/signout-others", token, JSONObject()) { it.optInt("ended") }

    /** Permanently deletes the account on the server. */
    suspend fun deleteAccount(token: String): Result<Unit> = call("DELETE", "/v1/account", token, null) { }

    // ---------------------------------------------------------------- crew (training partners)

    data class CrewSync(val split: String, val days: List<Int>, val anchor: String, val by: String?)
    /** The Ironcue program a crew follows together. */
    data class CrewProgram(val id: String, val daysPerWeek: Int, val startedAt: Long, val by: String?)
    /** [target], [back]: only for people who chose to show them to the crew. */
    data class Member(val id: String, val name: String, val since: Long, val target: Int? = null, val back: Boolean = false,
        /** Paused (the owner's Pro ended); [keep]: the owner picked them to stay, only the owner sees it. */
        val paused: Boolean = false, val keep: Boolean = false)
    data class Crew(
        val id: String, val ownerId: String, val createdAt: Long, val weeklyGoal: Int, val sync: CrewSync?,
        /** Everyone, you included, oldest member first. */
        val members: List<Member>, val maxMembers: Int,
        val program: CrewProgram? = null,
        /** The owner has Pro (bigger crew): members can follow Pro programs together. */
        val ownerPro: Boolean = false,
        /** During the 7 days' notice: when the crew goes back to 3 active people. [shrunk]: that has happened. */
        val shrinkAt: Long? = null, val shrunk: Boolean = false,
    ) {
        /** The people whose workouts count. */
        val active: List<Member> get() = members.filter { !it.paused }
        fun paused(me: String?): Boolean = members.any { it.id == me && it.paused }
        fun others(me: String?): List<Member> = members.filter { it.id != me }
        /** "Priya" for a pair, "Priya, Alex and Sam" for a crew. */
        fun othersLabel(me: String?): String {
            val names = others(me).map { it.name }
            return when (names.size) {
                0 -> ""
                1 -> names[0]
                else -> com.repwise.app.engine.tr("{0} and {1}", names.dropLast(1).joinToString(", "), names.last())
            }
        }
    }
    data class Score(val userId: String, val period: String, val pct: Double?, val lifts: Int, val sessions: Int)
    data class Feed(val items: List<FeedItem>, val scores: List<Score>)

    private fun crewOf(it: JSONObject) = Crew(
        id = it.getString("id"), ownerId = it.getString("ownerId"), createdAt = it.optLong("createdAt"), weeklyGoal = it.optInt("weeklyGoal", 6),
        sync = it.optJSONObject("sync")?.let { s ->
            CrewSync(s.getString("split"), s.getJSONArray("days").let { a -> (0 until a.length()).map { i -> a.getInt(i) } }, s.getString("anchor"), s.optString("by").takeIf { v -> v.isNotEmpty() && v != "null" })
        },
        members = it.optJSONArray("members")?.objects()?.map { m -> Member(m.getString("id"), m.optString("name"), m.optLong("since"), m.optInt("target").takeIf { n -> n in 1..7 }, m.optBoolean("back"), m.optBoolean("paused"), m.optBoolean("keep")) }.orEmpty(),
        maxMembers = it.optInt("maxMembers", 3),
        shrinkAt = it.optLong("shrinkAt").takeIf { t -> t > 0 }, shrunk = it.optBoolean("shrunk"),
        // Older servers didn't send ownerPro: free crews were 2 then.
        ownerPro = if (it.has("ownerPro")) it.optBoolean("ownerPro") else it.optInt("maxMembers", 2) > 2,
        program = it.optJSONObject("program")?.let { p ->
            CrewProgram(p.getString("id"), p.optInt("daysPerWeek", 3), p.optLong("startedAt"), p.optString("by").takeIf { v -> v.isNotEmpty() && v != "null" })
        },
    )

    /** programId = null stops following a program together. */
    suspend fun setCrewProgram(token: String, programId: String?, daysPerWeek: Int): Result<Unit> =
        call("PUT", "/v1/crew/program", token,
            if (programId == null) JSONObject().put("programId", JSONObject.NULL)
            else JSONObject().put("programId", programId).put("daysPerWeek", daysPerWeek)) { }

    /** split = null turns syncing off. */
    suspend fun setSync(token: String, split: String?, days: List<Int>, anchor: String): Result<Unit> =
        call("PUT", "/v1/crew/sync", token,
            if (split == null) JSONObject().put("split", JSONObject.NULL)
            else JSONObject().put("split", split).put("days", org.json.JSONArray(days)).put("anchor", anchor)) { }

    suspend fun putScore(token: String, period: String, pct: Double?, lifts: Int, sessions: Int): Result<Unit> =
        call("PUT", "/v1/scores", token, JSONObject().put("period", period).put("pct", pct ?: JSONObject.NULL).put("lifts", lifts).put("sessions", sessions)) { }
    data class Invite(val code: String, val expiresAt: Long, val url: String, val maxMembers: Int, val members: Int)
    data class FeedExercise(val name: String, val sets: Int, val best: String, val reps: Int = 0)
    data class FeedItem(
        val userId: String, val startedAt: Long, val finishedAt: Long, val title: String, val minutes: Int, val sets: Int,
        val volumeKg: Double, val exercises: List<FeedExercise>, val records: List<String>,
        /** % vs the last similar workout, and sets per main muscle (keys like "chest"), when the post has them. */
        val changePct: Int? = null, val muscles: List<Pair<String, Int>> = emptyList(),
        /** "cardio" for a run or ride from Health Connect (counts toward the crew goal); sport "run" | "ride". */
        val kind: String = "workout", val sport: String? = null, val distanceKm: Double? = null,
        /** Badge keys earned in this workout ("streak_4"), and whether it was logged live (false = added later). */
        val badges: List<String> = emptyList(), val live: Boolean = true, val watch: Boolean = false,
        /** The poster's unit ("kg" / "lb"): weights on the post are shown in it. Older posts: null. */
        val unit: String? = null,
        /** What the post shows on top ("plate", "number", "record", "program"), and the record or finished piece behind it. */
        val cover: String = "number", val broken: Broken? = null, val piece: Piece? = null,
    ) {
        val cardio: Boolean get() = kind == "cardio"
    }
    data class Broken(val name: String, val from: Double, val to: Double, val reps: Int)
    data class Piece(val kind: com.repwise.app.engine.IronPiece, val weeks: Int, val workouts: Int, val program: String)
    data class LivePlanItem(val exercise: String, val sets: Int)
    data class LiveSession(val id: String, val hostId: String, val hostName: String, val title: String, val plan: List<LivePlanItem>, val createdAt: Long)

    suspend fun me(token: String): Result<String> = call("GET", "/v1/me", token, null) { it.getJSONObject("user").getString("id") }

    /** Your crew (null until someone has joined you). */
    suspend fun crew(token: String): Result<Crew?> = call("GET", "/v1/crew", token, null) { body ->
        body.optJSONObject("crew")?.let(::crewOf)
    }

    /** The crew's invite link and code (starts a crew if you don't have one). 409 = the crew is full. */
    suspend fun createInvite(token: String, fresh: Boolean = false): Result<Invite> =
        call("POST", "/v1/crew/invite", token, JSONObject().put("fresh", fresh)) {
            Invite(it.getString("code"), it.getLong("expiresAt"), it.optString("url"), it.optInt("maxMembers", 2), it.optInt("members", 1))
        }

    /** Rejected errors: invalid_code, own_crew (400); already_in_crew, crew_full (409). */
    suspend fun joinCrew(token: String, code: String): Result<Crew> =
        call("POST", "/v1/crew/join", token, JSONObject().put("code", code)) { body -> crewOf(body.getJSONObject("crew")) }

    /** Cheers the whole crew (once a day; the server decides). */
    suspend fun cheerCrew(token: String): Result<Unit> = call("POST", "/v1/crew/cheer", token, JSONObject()) { }

    suspend fun leaveCrew(token: String): Result<Unit> = call("POST", "/v1/crew/leave", token, JSONObject()) { }

    /** Owner only. */
    suspend fun keepInCrew(token: String, ids: List<String>): Result<Crew?> =
        call("PUT", "/v1/crew/keep", token, JSONObject().put("ids", org.json.JSONArray(ids))) { body -> body.optJSONObject("crew")?.let(::crewOf) }

    suspend fun removeMember(token: String, memberId: String): Result<Unit> = call("DELETE", "/v1/crew/members/$memberId", token, null) { }

    suspend fun setWeeklyGoal(token: String, goal: Int): Result<Unit> =
        call("PUT", "/v1/crew/goal", token, JSONObject().put("weeklyGoal", goal)) { }

    /** Shows the crew your workouts left this week and that you're back after a break; null hides them. */
    suspend fun setCrewStatus(token: String, target: Int?): Result<Unit> =
        call("PUT", "/v1/crew/status", token, JSONObject().put("target", target ?: JSONObject.NULL)) { }

    suspend fun putActivity(token: String, summary: JSONObject): Result<Unit> = call("PUT", "/v1/activity", token, summary) { }

    suspend fun deleteActivity(token: String, startedAt: Long): Result<Unit> = call("DELETE", "/v1/activity/$startedAt", token, null) { }

    suspend fun feed(token: String): Result<Feed> = call("GET", "/v1/feed", token, null) { body ->
        Feed(body.getJSONArray("items").objects().map { o ->
            FeedItem(
                o.getString("userId"), o.getLong("startedAt"), o.optLong("finishedAt"), o.optString("title"), o.optInt("minutes"), o.optInt("sets"),
                o.optDouble("volumeKg", 0.0),
                o.optJSONArray("exercises")?.objects()?.map { FeedExercise(it.optString("name"), it.optInt("sets"), it.optString("best")) } ?: emptyList(),
                o.optJSONArray("records")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                kind = if (o.optString("kind") == "cardio") "cardio" else "workout",
                sport = o.optString("sport").takeIf { it == "run" || it == "ride" },
                distanceKm = o.optDouble("distanceKm").takeIf { o.has("distanceKm") && it.isFinite() && it > 0 },
                unit = o.optString("unit").takeIf { it == "kg" || it == "lb" },
            )
        }, body.optJSONArray("scores")?.objects()?.map { s ->
            Score(s.getString("userId"), s.getString("period"), if (s.isNull("pct")) null else s.optDouble("pct"), s.optInt("lifts"), s.optInt("sessions"))
        } ?: emptyList())
    }

    suspend fun startLive(token: String, title: String, plan: List<LivePlanItem>): Result<LiveSession> =
        call("POST", "/v1/live", token, JSONObject().put("title", title).put("plan", org.json.JSONArray(plan.map { JSONObject().put("exercise", it.exercise).put("sets", it.sets) }))) {
            liveSession(it.getJSONObject("session"))
        }

    suspend fun currentLive(token: String): Result<LiveSession?> = call("GET", "/v1/live/current", token, null) { body ->
        body.optJSONObject("session")?.let(::liveSession)
    }

    suspend fun endLive(token: String, id: String): Result<Unit> = call("POST", "/v1/live/$id/end", token, JSONObject()) { }

    // ---------------------------------------------------------------- training now with friends

    data class FriendSettings(val visibility: String, val notify: Boolean, val closeAuto: Boolean = false)
    /** [at]: when they asked (server time, ms). */
    /** [quiet]: arrived without an alert (you said no several times lately, or "don't ask again"). */
    data class FriendRequest(val userId: String, val name: String, val status: String, val at: Long = 0, val quiet: Boolean = false)
    /** [status]: null, "pending", "accepted" or "quiet" (not taking anyone right now). [invited]: the host invited you. */
    data class FriendLive(val session: LiveSession, val status: String?, val invited: Boolean = false)
    /** Someone you said "don't ask again" to (Privacy, to turn back on). */
    data class NotAsking(val userId: String, val name: String, val since: Long)
    data class Friend(val id: String, val name: String, val username: String?, val close: Boolean, val crew: Boolean, val live: FriendLive?)
    data class MyFriendSession(val session: LiveSession, val requests: List<FriendRequest>)
    data class FriendsPage(val settings: FriendSettings, val friends: List<Friend>, val mine: MyFriendSession?, val notAsking: List<NotAsking> = emptyList())
    data class FriendSessionView(val session: LiveSession, val role: String, val status: String?, val requests: List<FriendRequest>)

    private val UUID = Regex("^[0-9a-f-]{36}$")
    private fun requestsOf(a: org.json.JSONArray?) = a?.objects()?.mapNotNull { r ->
        val id = r.optString("userId").takeIf { UUID.matches(it) } ?: return@mapNotNull null
        FriendRequest(id, r.optString("name").take(60), r.optString("status"), r.optLong("at"), r.optBoolean("quiet"))
    }.orEmpty()
    private fun visibilityOf(v: String) = v.takeIf { it == "close" || it == "all" } ?: "nobody"

    suspend fun friends(token: String): Result<FriendsPage> = call("GET", "/v1/friends", token, null) { b ->
        val st = b.optJSONObject("settings")
        FriendsPage(
            FriendSettings(visibilityOf(st?.optString("visibility") ?: ""), st?.optBoolean("notify") ?: false, st?.optBoolean("closeAuto") ?: false),
            b.optJSONArray("friends")?.objects()?.mapNotNull { f ->
                val id = f.optString("id").takeIf { UUID.matches(it) } ?: return@mapNotNull null
                Friend(id, f.optString("name").take(60), f.str("username")?.takeIf { USERNAME.matches(it) }, f.optBoolean("close"), f.optBoolean("crew"),
                    f.optJSONObject("live")?.let { l -> FriendLive(liveSession(l), l.str("status"), l.optBoolean("invited")) })
            }.orEmpty(),
            b.optJSONObject("mine")?.let { m -> MyFriendSession(liveSession(m), requestsOf(m.optJSONArray("requests"))) },
            b.optJSONArray("notAsking")?.objects()?.mapNotNull { n ->
                val id = n.optString("userId").takeIf { UUID.matches(it) } ?: return@mapNotNull null
                NotAsking(id, n.optString("name").take(60), n.optLong("since"))
            } ?: emptyList(),
        )
    }
    suspend fun setFriendSettings(token: String, visibility: String? = null, notify: Boolean? = null, closeAuto: Boolean? = null): Result<Unit> =
        call("PUT", "/v1/friends/settings", token, JSONObject().apply {
            visibility?.let { put("visibility", visibilityOf(it)) }
            notify?.let { put("notify", it) }
            closeAuto?.let { put("closeAuto", it) }
        }) { }
    suspend fun setCloseFriend(token: String, userId: String, close: Boolean): Result<Unit> =
        if (!UUID.matches(userId)) Result.Rejected(400) else call("PUT", "/v1/friends/close", token, JSONObject().put("userId", userId).put("close", close)) { }
    /** null = you're hidden (nobody can see you train). */
    /** [invite]: start it to invite people (made even when you're hidden; then only invitees see it). */
    suspend fun startFriendLive(token: String, title: String, plan: List<LivePlanItem>, invite: Boolean = false): Result<LiveSession?> =
        call("POST", "/v1/friends/live", token, JSONObject().put("title", title).put("plan", org.json.JSONArray(plan.map { JSONObject().put("exercise", it.exercise).put("sets", it.sets) }))
            .apply { if (invite) put("invite", true) }) {
            it.optJSONObject("session")?.let(::liveSession)
        }
    suspend fun friendSession(token: String, id: String): Result<FriendSessionView> =
        if (!UUID.matches(id)) Result.Rejected(404) else call("GET", "/v1/friends/live/$id", token, null) { o ->
            FriendSessionView(liveSession(o.getJSONObject("session")), o.optString("role"), o.str("status"), requestsOf(o.optJSONArray("requests")))
        }
    /** "pending" or "accepted"; Rejected(409, "declined" | "full"). */
    suspend fun askToJoin(token: String, id: String): Result<String> =
        if (!UUID.matches(id)) Result.Rejected(404) else call("POST", "/v1/friends/live/$id/join", token, JSONObject()) { it.optString("status") }
    /** Accept (also after a no: "Let in") or decline; [undo] takes back a no (they're waiting again). */
    /** [never]: "No, and don't ask me again" (until you turn them back on in Privacy). */
    suspend fun answerJoin(token: String, id: String, userId: String, accept: Boolean, undo: Boolean = false, never: Boolean = false): Result<Unit> =
        if (!UUID.matches(id) || !UUID.matches(userId)) Result.Rejected(400)
        else call("POST", "/v1/friends/live/$id/answer", token, JSONObject().put("userId", userId).apply {
            if (undo) put("undo", true) else { put("accept", accept); put("never", !accept && never) }
        }) { }
    /** Invite friends to the workout you're doing (they join without asking). Returns how many were invited. */
    suspend fun inviteToLive(token: String, id: String, userIds: List<String>): Result<Int> {
        val ids = userIds.filter { UUID.matches(it) }.distinct().take(5)
        if (!UUID.matches(id) || ids.isEmpty()) return Result.Rejected(400)
        return call("POST", "/v1/friends/live/$id/invite", token, JSONObject().put("userIds", org.json.JSONArray(ids))) { it.optInt("invited") }
    }
    /** Turn someone you said "don't ask again" to back on. */
    suspend fun askAgain(token: String, userId: String): Result<Unit> =
        if (!UUID.matches(userId)) Result.Rejected(400) else call("PUT", "/v1/friends/ask-again", token, JSONObject().put("userId", userId)) { }
    /** The host ends the session; a guest leaves (or takes back a request). */
    suspend fun endFriendLive(token: String, id: String): Result<Unit> =
        if (!UUID.matches(id)) Result.Rejected(404) else call("POST", "/v1/friends/live/$id/end", token, JSONObject()) { }

    suspend fun savePushToken(token: String, pushToken: String, tz: String): Result<Unit> =
        call("POST", "/v1/push/token", token, JSONObject().put("token", pushToken).put("platform", "android").put("tz", tz)) { }
    suspend fun deletePushToken(token: String, pushToken: String): Result<Unit> =
        call("POST", "/v1/push/token/delete", token, JSONObject().put("token", pushToken)) { }

    private fun liveSession(o: JSONObject) = LiveSession(
        o.getString("id"), o.getString("hostId"), o.optString("hostName"), o.optString("title"),
        o.optJSONArray("plan")?.objects()?.map { LivePlanItem(it.getString("exercise"), it.optInt("sets", 3)) } ?: emptyList(),
        o.optLong("createdAt"),
    )

    private fun org.json.JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

    data class ProStatus(val pro: Boolean, val expiresAt: Long?, val plan: String? = null)

    suspend fun proStatus(token: String): Result<ProStatus> = call("GET", "/v1/pro", token, null) {
        ProStatus(it.optBoolean("pro"), if (it.isNull("expiresAt")) null else it.optLong("expiresAt"), it.optString("plan").takeIf { p -> p == "monthly" || p == "yearly" })
    }

    /** The server checks the purchase with Google Play and links it to this account. */
    suspend fun linkGooglePurchase(token: String, purchaseToken: String): Result<ProStatus> =
        call("POST", "/v1/pro/google", token, JSONObject().put("purchaseToken", purchaseToken)) {
            ProStatus(it.optBoolean("pro"), if (it.isNull("expiresAt")) null else it.optLong("expiresAt"), it.optString("plan").takeIf { p -> p == "monthly" || p == "yearly" })
        }

    suspend fun linkGoogleLifetime(token: String, purchaseToken: String, productId: String): Result<ProStatus> =
        call("POST", "/v1/pro/google", token, JSONObject().put("purchaseToken", purchaseToken).put("productId", productId)) {
            ProStatus(it.optBoolean("pro"), if (it.isNull("expiresAt")) null else it.optLong("expiresAt"), it.optString("plan").takeIf { p -> p == "monthly" || p == "yearly" })
        }

    // ---------------------------------------------------------------- public profile and feed (opt-in)

    data class Profile(
        val username: String, val displayName: String, val public: Boolean,
        val discoverable: Boolean = true, val onBoards: Boolean = false, val showProgram: Boolean = true, val gym: String? = null,
        val allowCopy: Boolean = true,
        /** Who can comment on all your posts: everyone | followers | close | off. */
        val commentsMode: String = "followers",
        /** The official Ironcue account (set by the server only). */
        val official: Boolean = false,
        /** Founding member number (set by the server only). */
        val founder: Int? = null,
    )
    data class SocialMe(val profile: Profile?, val blocked: List<String>)
    data class Post(
        val id: String, val username: String, val displayName: String, val mine: Boolean, val caption: String,
        val createdAt: Long, val likes: Int, val liked: Boolean, val workout: FeedItem,
        /** The author lets people copy this workout (the server leaves out reps otherwise). */
        val copyable: Boolean = false,
        /** "workout", "text" (official announcement) or "tip" (official weekly tip, by number). */
        val kind: String = "workout",
        val text: String? = null,
        val tip: Int? = null,
        /** Posted by the official Ironcue account. */
        val official: Boolean = false,
        /** strong / fire / clap counts, and the ones you gave. */
        val reactions: Map<String, Int> = emptyMap(), val myReactions: Set<String> = emptySet(),
        val comments: Int = 0, val canComment: Boolean = false, val saved: Boolean = false,
        /** Only on your own posts: who sees it and who can comment. */
        val audience: String? = null, val commentsMode: String? = null,
    )
    data class Comment(val id: String, val username: String, val displayName: String, val text: String, val at: Long, val mine: Boolean, val canDelete: Boolean, val official: Boolean = false)
    val REACTIONS = listOf("strong" to "💪", "fire" to "🔥", "clap" to "👏")
    data class UserPage(
        val username: String, val displayName: String, val mine: Boolean, val followers: Int, val following: Int,
        val isFollowing: Boolean, val posts: List<Post>,
        val level: Int? = null, val programId: String? = null, val streak: Int? = null, val gym: String? = null,
        val official: Boolean = false, val pinned: Post? = null, val founder: Int? = null,
        /** Their top 3 lifts, when they chose to show them. */
        val topLifts: List<TopLift> = emptyList(),
        /** Workouts per week from the posts you may see, oldest first (training rings). */
        val weeks: List<Int> = emptyList(),
    )

    data class TopLift(val name: String, val kg: Double, val reps: Int, val at: Long)

    /** Same rule as the server; anything else is never put into a URL. */
    val USERNAME = Regex("^[a-z0-9_.]{3,20}$")
    private val POST_ID = Regex("^[0-9a-f-]{36}$")
    private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).takeIf { it.isNotEmpty() }
    private fun JSONObject.intOrNull(k: String): Int? = if (has(k) && !isNull(k)) optInt(k) else null

    internal fun profileOf(o: JSONObject) = Profile(
        o.getString("username"), o.optString("displayName"), o.optBoolean("public"),
        o.optBoolean("discoverable", true), o.optBoolean("onBoards", false), o.optBoolean("showProgram", true), o.str("gym"),
        o.optBoolean("allowCopy", true), o.optString("commentsMode").takeIf { it in setOf("everyone", "followers", "close", "off") } ?: "followers",
        o.optBoolean("official", false), o.intOrNull("founder")?.takeIf { it in 1..1000 },
    )
    private fun feedItemOf(o: JSONObject) = FeedItem(
        o.optString("userId"), o.optLong("startedAt"), o.optLong("finishedAt"), o.optString("title"), o.optInt("minutes"), o.optInt("sets"),
        o.optDouble("volumeKg", 0.0),
        o.optJSONArray("exercises")?.objects()?.map { FeedExercise(it.optString("name"), it.optInt("sets"), it.optString("best"), it.optInt("reps", 0)) } ?: emptyList(),
        o.optJSONArray("records")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
        o.intOrNull("changePct"),
        o.optJSONArray("muscles")?.objects()?.map { it.optString("key") to it.optInt("sets") }?.filter { it.second > 0 } ?: emptyList(),
        badges = o.optJSONArray("badges")?.objects()?.mapNotNull { b -> b.optString("key").takeIf { BADGE_KEY.matches(it) } }?.take(5) ?: emptyList(),
        live = o.optBoolean("live", true), watch = o.optBoolean("watch", false),
        unit = o.optString("unit").takeIf { it == "kg" || it == "lb" },
        cover = o.optString("cover").takeIf { it in setOf("plate", "number", "record", "program") } ?: "number",
        broken = o.optJSONObject("broken")?.let { b ->
            val from = b.optDouble("from", 0.0); val to = b.optDouble("to", 0.0); val reps = b.optInt("reps"); val n = b.optString("name").take(80)
            if (n.isNotBlank() && from > 0 && to > from && to <= 1000 && reps in 1..100) Broken(n, from, to, reps) else null
        },
        piece = o.optJSONObject("piece")?.let { p ->
            val k = com.repwise.app.engine.IronPiece.byKey(p.optString("kind")); val w = p.optInt("weeks")
            if (k != null && w in 1..104) Piece(k, w, p.optInt("workouts").coerceIn(0, 2000), p.optString("program").take(40)) else null
        },
    )
    private val BADGE_KEY = Regex("^[a-z0-9_]{2,40}$")
    private fun postOf(o: JSONObject) = Post(
        o.getString("id"), o.optString("username"), o.optString("displayName"), o.optBoolean("mine"), o.optString("caption"),
        o.optLong("createdAt"), o.optInt("likes"), o.optBoolean("liked"), feedItemOf(o.optJSONObject("workout") ?: JSONObject()),
        o.optBoolean("copyable", false),
        kind = o.optString("kind", "workout").takeIf { it in setOf("workout", "text", "tip") } ?: "workout",
        text = o.str("text")?.take(600), tip = o.intOrNull("tip"), official = o.optBoolean("official", false),
        reactions = o.optJSONObject("reactions")?.let { r -> REACTIONS.associate { (k, _) -> k to r.optInt(k, 0).coerceAtLeast(0) } } ?: emptyMap(),
        myReactions = o.optJSONArray("myReactions")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { k -> REACTIONS.any { it.first == k } }.toSet() } ?: emptySet(),
        comments = o.optInt("comments", 0).coerceAtLeast(0), canComment = o.optBoolean("canComment", false), saved = o.optBoolean("saved", false),
        audience = o.str("audience"), commentsMode = o.str("commentsMode"),
    )

    /** [raw] gets your profile as the server sent it (null when you have none), for the copy on this phone. */
    suspend fun socialMe(token: String, raw: (JSONObject?) -> Unit = {}): Result<SocialMe> = call("GET", "/v1/social/profile", token, null) { b ->
        raw(b.optJSONObject("profile"))
        SocialMe(b.optJSONObject("profile")?.let { profileOf(it) }, b.optJSONArray("blocked")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList())
    }
    suspend fun setProfile(token: String, p: Profile): Result<Profile> =
        call("PUT", "/v1/social/profile", token, JSONObject().put("username", p.username).put("displayName", p.displayName).put("public", p.public)
            .put("discoverable", p.discoverable).put("onBoards", p.onBoards).put("showProgram", p.showProgram).put("gym", p.gym ?: "")
            .put("allowCopy", p.allowCopy).put("commentsMode", p.commentsMode)) {
            profileOf(it.getJSONObject("profile"))
        }
    /** Shows your top 3 lifts on your public profile, or hides them (null). */
    suspend fun setTopLifts(token: String, lifts: List<TopLift>?): Result<Unit> =
        call("PUT", "/v1/social/top-lifts", token, JSONObject().put("lifts", lifts?.let { l ->
            org.json.JSONArray(l.take(3).map { JSONObject().put("name", it.name.take(40)).put("kg", it.kg).put("reps", it.reps).put("at", it.at) })
        } ?: JSONObject.NULL)) { }
    suspend fun deleteProfile(token: String): Result<Unit> = call("DELETE", "/v1/social/profile", token, null) { }
    suspend fun createPost(token: String, summary: JSONObject, caption: String, audience: String = "everyone", comments: String = "followers"): Result<String> =
        call("POST", "/v1/social/posts", token, JSONObject().put("summary", summary).put("caption", caption).put("audience", audience).put("comments", comments)) { it.getString("id") }
    suspend fun react(token: String, postId: String, emoji: String, on: Boolean): Result<Unit> =
        if (!POST_ID.matches(postId) || REACTIONS.none { it.first == emoji }) Result.Rejected(400)
        else call(if (on) "PUT" else "DELETE", "/v1/social/posts/$postId/reactions/$emoji", token, null) { }
    /** Save (bookmark) a post or unsave it; only you see your saved posts. */
    suspend fun save(token: String, postId: String, on: Boolean): Result<Unit> =
        if (!POST_ID.matches(postId)) Result.Rejected(404) else call(if (on) "PUT" else "DELETE", "/v1/social/posts/$postId/save", token, null) { }
    suspend fun saved(token: String): Result<List<Post>> =
        call("GET", "/v1/social/saved", token, null) { o -> o.getJSONArray("posts").objects().take(100).mapNotNull { runCatching { postOf(it) }.getOrNull() } }

    /** Counts for one stamp; [names]: up to 3 people you may see. */
    data class Stamp(val key: String, val count: Int, val mine: Boolean, val names: List<String>)
    data class Talk(val comments: List<Comment>, val stamps: List<Stamp>)
    val STAMPS = setOf("huge", "beast", "clean", "respect", "nice", "strong")
    /** Stamp a post, or take your stamp back. */
    suspend fun stamp(token: String, postId: String, key: String, on: Boolean): Result<Unit> =
        if (!POST_ID.matches(postId) || key !in STAMPS) Result.Rejected(400)
        else call(if (on) "PUT" else "DELETE", "/v1/social/posts/$postId/stamps/$key", token, null) { }
    suspend fun comments(token: String, postId: String): Result<Talk> =
        if (!POST_ID.matches(postId)) Result.Rejected(404) else call("GET", "/v1/social/posts/$postId/comments", token, null) { o ->
            Talk(o.getJSONArray("comments").objects().take(200).map {
                Comment(it.getString("id"), it.optString("username"), it.optString("displayName"), it.optString("text").take(300),
                    it.optLong("at"), it.optBoolean("mine"), it.optBoolean("canDelete"), it.optBoolean("official"))
            }, o.optJSONArray("stamps")?.objects()?.take(6)?.mapNotNull { s ->
                val k = s.optString("stamp"); val n = s.optInt("count")
                if (k in STAMPS && n > 0) Stamp(k, n, s.optBoolean("mine"), s.optJSONArray("names")?.let { a -> (0 until a.length()).map { a.optString(it).take(40) }.take(3) } ?: emptyList()) else null
            } ?: emptyList())
        }
    suspend fun addComment(token: String, postId: String, text: String): Result<String> =
        if (!POST_ID.matches(postId)) Result.Rejected(404)
        else call("POST", "/v1/social/posts/$postId/comments", token, JSONObject().put("text", text.take(300))) { it.getString("id") }
    suspend fun deleteComment(token: String, id: String): Result<Unit> =
        if (!POST_ID.matches(id)) Result.Rejected(404) else call("DELETE", "/v1/social/comments/$id", token, null) { }
    suspend fun setPostComments(token: String, postId: String, mode: String): Result<Unit> =
        if (!POST_ID.matches(postId)) Result.Rejected(404) else call("PUT", "/v1/social/posts/$postId/settings", token, JSONObject().put("comments", mode)) { }
    suspend fun mute(token: String, username: String, on: Boolean): Result<Unit> =
        call("POST", if (on) "/v1/social/mute" else "/v1/social/unmute", token, JSONObject().put("username", username)) { }
    suspend fun mutedList(token: String): Result<List<String>> = call("GET", "/v1/social/muted", token, null) { o ->
        o.optJSONArray("muted")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { USERNAME.matches(it) } } ?: emptyList()
    }
    suspend fun reportComment(token: String, commentId: String, reason: String): Result<Unit> =
        call("POST", "/v1/social/report", token, JSONObject().put("reason", reason).put("commentId", commentId)) { }
    suspend fun deletePost(token: String, id: String): Result<Unit> =
        if (!POST_ID.matches(id)) Result.Rejected(400) else call("DELETE", "/v1/social/posts/$id", token, null) { }
    suspend fun socialFeed(token: String, discover: Boolean, before: Long?): Result<List<Post>> =
        call("GET", "/v1/social/feed?v=2&kind=${if (discover) "discover" else "following"}${before?.let { "&before=$it" } ?: ""}", token, null) { b ->
            b.getJSONArray("posts").objects().map { postOf(it) }
        }
    /** [raw] gets the page as the server sent it, for the copy of your own page on this phone. */
    suspend fun userPage(token: String, username: String, raw: (JSONObject) -> Unit = {}): Result<UserPage> =
        if (!USERNAME.matches(username)) Result.Rejected(404) else call("GET", "/v1/social/users/$username?v=2", token, null) { o -> userPageOf(o).also { raw(o) } }
    internal fun userPageOf(o: JSONObject): UserPage =
            UserPage(o.getString("username"), o.optString("displayName"), o.optBoolean("mine"), o.optInt("followers"), o.optInt("following"),
                o.optBoolean("isFollowing"), o.getJSONArray("posts").objects().map { postOf(it) },
                o.intOrNull("level"), o.str("programId"), o.intOrNull("streak"), o.str("gym"),
                o.optBoolean("official", false), o.optJSONObject("pinned")?.let { postOf(it) }, o.intOrNull("founder")?.takeIf { it in 1..1000 },
                o.optJSONArray("topLifts")?.objects()?.take(3)?.mapNotNull { t ->
                    val kg = t.optDouble("kg"); val reps = t.optInt("reps")
                    t.str("name")?.take(40)?.let { n -> if (kg in 0.0..450.0 && reps in 1..100) TopLift(n, kg, reps, t.optLong("at")) else null }
                } ?: emptyList(),
                o.optJSONArray("weeks")?.let { a -> (0 until a.length()).map { a.optInt(it).coerceIn(0, 14) }.takeLast(52) } ?: emptyList())
    suspend fun like(token: String, postId: String, on: Boolean): Result<Unit> =
        if (!POST_ID.matches(postId)) Result.Rejected(400) else call(if (on) "PUT" else "DELETE", "/v1/social/likes/$postId", token, null) { }
    suspend fun follow(token: String, username: String, on: Boolean): Result<Unit> =
        call("POST", if (on) "/v1/social/follow" else "/v1/social/unfollow", token, JSONObject().put("username", username)) { }
    suspend fun block(token: String, username: String, on: Boolean): Result<Unit> =
        call("POST", if (on) "/v1/social/block" else "/v1/social/unblock", token, JSONObject().put("username", username)) { }
    suspend fun report(token: String, postId: String?, username: String?, reason: String): Result<Unit> =
        call("POST", "/v1/social/report", token, JSONObject().put("reason", reason).apply {
            postId?.let { put("postId", it) }; username?.let { put("username", it) }
        }) { }

    // ---------------------------------------------------------------- the official account's tools (only it gets answers)

    data class UpcomingTip(val tip: Int, val english: String)
    data class OfficialTools(val upcoming: List<UpcomingTip>, val skipped: List<Int>, val nextAt: Long?, val lastPosted: Int?)

    private fun toolsOf(o: JSONObject) = OfficialTools(
        o.getJSONArray("upcoming").objects().map { UpcomingTip(it.optInt("tip"), it.optString("text")) }.filter { it.tip in 1..999 },
        o.optJSONArray("skipped")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList(),
        if (o.isNull("nextAt")) null else o.optLong("nextAt").takeIf { it > 0 },
        o.intOrNull("lastPosted"),
    )
    suspend fun officialTools(token: String): Result<OfficialTools> = call("GET", "/v1/official", token, null) { toolsOf(it) }
    suspend fun skipTip(token: String, tip: Int, skip: Boolean): Result<OfficialTools> =
        call("POST", "/v1/official/tips/skip", token, JSONObject().put("tip", tip).put("skip", skip)) { toolsOf(it) }
    suspend fun announce(token: String, text: String): Result<String> =
        call("POST", "/v1/official/announce", token, JSONObject().put("text", text.take(500))) { it.getString("id") }
    suspend fun pinPost(token: String, postId: String?): Result<Unit> =
        if (postId != null && !POST_ID.matches(postId)) Result.Rejected(400)
        else call("POST", "/v1/social/pin", token, JSONObject().put("postId", postId ?: JSONObject.NULL)) { }

    // ---------------------------------------------------------------- invite a friend

    data class InviteJoined(val progress: Int, val needed: Int, val qualified: Boolean)
    /** kind: friend | inviter1 | inviter3 | inviter6 | founder; days of Pro. */
    data class InviteReward(val kind: String, val days: Int, val code: String?, val platform: String?)
    data class Milestone(val friends: Int, val days: Int, val reached: Boolean)
    data class Founder(val number: Int?, val total: Int, val left: Int, val progress: Int, val needed: Int)
    data class InviteInfo(
        val code: String, val url: String, val friendsJoined: Int, val friendsQualified: Int, val inviterRewarded: Boolean,
        val joined: InviteJoined?, val rewards: List<InviteReward>,
        val milestones: List<Milestone> = emptyList(), val nextMilestone: Milestone? = null,
        val founder: Founder? = null, val timeWorkouts: Boolean = false,
    )
    private val INVITE_CODE = Regex("^[A-Z2-9]{8}$")
    private val REWARD_KINDS = setOf("friend", "inviter1", "inviter3", "inviter6", "founder")
    private val STORE_CODE = Regex("^[A-Za-z0-9-]{6,40}$")
    private fun rewardOf(o: JSONObject): InviteReward? {
        val kind = o.optString("kind").takeIf { it in REWARD_KINDS } ?: return null
        return InviteReward(kind, o.optInt("days", 14).coerceIn(1, 366), o.str("code")?.takeIf { STORE_CODE.matches(it) }, o.str("platform"))
    }
    private fun inviteOf(o: JSONObject): InviteInfo {
        val rewards = o.optJSONArray("rewards")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::rewardOf) } }.orEmpty()
        val milestones = o.optJSONArray("milestones")?.let { a ->
            (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Milestone(it.optInt("friends"), it.optInt("days"), it.optBoolean("reached")) } }
        }.orEmpty()
        return InviteInfo(
            o.getString("code").takeIf { INVITE_CODE.matches(it) } ?: throw org.json.JSONException("code"),
            o.optString("url").takeIf { it.startsWith("https://ironcue.app/") } ?: "https://ironcue.app/invite/?c=${o.getString("code")}",
            o.optInt("friendsJoined"), o.optInt("friendsQualified"), o.optBoolean("inviterRewarded"),
            o.optJSONObject("joined")?.let { InviteJoined(it.optInt("progress"), it.optInt("needed", 2), it.optBoolean("qualified")) },
            rewards, milestones,
            o.optJSONObject("nextMilestone")?.let { Milestone(it.optInt("friends"), it.optInt("days"), false) },
            o.optJSONObject("founder")?.let {
                Founder(it.intOrNull("number")?.takeIf { n -> n in 1..1000 }, it.optInt("total", 100), it.optInt("left").coerceAtLeast(0),
                    it.optInt("progress"), it.optInt("needed", 2))
            },
            o.optBoolean("timeWorkouts"),
        )
    }
    suspend fun invite(token: String): Result<InviteInfo> = call("GET", "/v1/invite", token, null) { inviteOf(it) }
    suspend fun claimInvite(token: String, code: String): Result<InviteInfo> =
        call("POST", "/v1/invite/claim", token, JSONObject().put("code", code.trim().uppercase().filter { it.isLetterOrDigit() }.take(8))) { inviteOf(it) }
    suspend fun inviteStart(token: String): Result<String?> = call("POST", "/v1/invite/start", token, JSONObject()) { it.str("token") }
    data class InviteFinish(val counted: Boolean, val progress: Int, val qualified: Boolean, val founder: Int?)
    suspend fun inviteFinish(token: String, workoutToken: String, sets: Int): Result<InviteFinish> =
        call("POST", "/v1/invite/finish", token, JSONObject().put("token", workoutToken).put("sets", sets.coerceIn(0, 500))) {
            InviteFinish(it.optBoolean("counted"), it.optInt("progress"), it.optBoolean("qualified"), it.intOrNull("founder"))
        }
    /** The store code for one reward (the server hands each out once). Rejected(409) = no codes uploaded yet. */
    suspend fun rewardCode(token: String, kind: String): Result<InviteReward> =
        call("POST", "/v1/invite/reward", token, JSONObject().put("platform", "android").put("kind", kind)) {
            rewardOf(it) ?: InviteReward(kind, it.optInt("days", 14), it.str("code")?.takeIf { c -> STORE_CODE.matches(c) }, it.str("platform"))
        }
    data class FounderSpots(val total: Int, val left: Int)
    suspend fun founderSpots(): Result<FounderSpots> =
        call("GET", "/v1/founders", null, null) { FounderSpots(it.optInt("total", 100), it.optInt("left").coerceAtLeast(0)) }

    // ---------------------------------------------------------------- community: search, suggestions, boards, challenges

    data class Person(val username: String, val displayName: String, val level: Int?, val isFollowing: Boolean = false,
                      val reason: String? = null, val programId: String? = null, val count: Int? = null, val official: Boolean = false)
    data class FoundRoutine(val code: String, val name: String, val exercises: Int, val by: String)
    data class BoardEntry(val rank: Int, val username: String, val displayName: String, val value: Double, val goal: Int, val mine: Boolean)
    /** [nextRank]/[nextValue]: the closest score above yours (to say what it takes to pass them), when there is one. */
    data class Board(val entries: List<BoardEntry>, val youRank: Int?, val youValue: Double?, val onBoards: Boolean,
                     val nextRank: Int? = null, val nextValue: Double? = null)
    data class Challenge(val id: String, val kind: String, val target: Int, val endsAt: Long, val members: Int,
                         val joined: Boolean, val progress: Int, val following: Int)
    data class Challenges(val month: String, val list: List<Challenge>, val badges: List<String>)

    private fun personOf(o: JSONObject) = Person(o.getString("username"), o.optString("displayName"), o.intOrNull("level"),
        o.optBoolean("isFollowing"), o.str("reason"), o.str("programId"), o.intOrNull("count"), o.optBoolean("official", false))
    private fun challengesOf(o: JSONObject) = Challenges(o.optString("month"), o.getJSONArray("challenges").objects().map {
        Challenge(it.getString("id"), it.optString("kind"), it.optInt("target"), it.optLong("endsAt"), it.optInt("members"),
            it.optBoolean("joined"), it.optInt("progress"), it.optInt("following"))
    }, o.optJSONArray("badges")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList())
    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    suspend fun searchPeople(token: String, q: String): Result<List<Person>> =
        call("GET", "/v1/social/search?q=${enc(q.take(40))}", token, null) { it.getJSONArray("people").objects().map { p -> personOf(p) } }
    suspend fun searchRoutines(token: String, q: String): Result<List<FoundRoutine>> =
        call("GET", "/v1/social/search?kind=routines&q=${enc(q.take(40))}", token, null) { b ->
            b.getJSONArray("routines").objects().map { FoundRoutine(it.getString("code"), it.optString("name"), it.optInt("exercises"), it.optString("by")) }
        }
    suspend fun suggestions(token: String): Result<List<Person>> =
        call("GET", "/v1/social/suggestions", token, null) { it.getJSONArray("people").objects().map { p -> personOf(p) } }
    suspend fun board(token: String, improvers: Boolean, scope: String): Result<Board> =
        call("GET", "/v1/social/boards?kind=${if (improvers) "improvers" else "consistent"}&scope=${enc(scope)}", token, null) { o ->
            val you = o.optJSONObject("you")
            Board(o.getJSONArray("entries").objects().map {
                BoardEntry(it.optInt("rank"), it.getString("username"), it.optString("displayName"), it.optDouble("value"), it.optInt("goal"), it.optBoolean("mine"))
            }, you?.optInt("rank"), you?.optDouble("value"), o.optBoolean("onBoards"),
                you?.optJSONObject("next")?.optInt("rank"), you?.optJSONObject("next")?.optDouble("value"))
        }
    suspend fun challenges(token: String): Result<Challenges> = call("GET", "/v1/social/challenges", token, null) { challengesOf(it) }
    suspend fun joinChallenge(token: String, id: String, on: Boolean): Result<Challenges> =
        call("POST", if (on) "/v1/social/challenges/join" else "/v1/social/challenges/leave", token, JSONObject().put("id", id)) { challengesOf(it) }

    /** One line in the activity inbox. kind: follow, likes, badge, post. */
    data class ActivityItem(
        val kind: String, val at: Long, val username: String? = null, val displayName: String? = null,
        val postId: String? = null, val title: String? = null, val count: Int = 0, val names: List<String> = emptyList(), val challengeId: String? = null,
        val muscles: List<String> = emptyList(), val users: List<String> = emptyList(), val following: Boolean = false,
    )
    suspend fun activity(token: String, since: Long?): Result<List<ActivityItem>> =
        call("GET", "/v1/social/activity${since?.let { "?since=$it" } ?: ""}", token, null) { b ->
            b.getJSONArray("items").objects().mapNotNull {
                val kind = it.optString("kind").takeIf { k -> k in setOf("follow", "likes", "badge", "post", "record", "comment") } ?: return@mapNotNull null
                ActivityItem(kind, it.optLong("at"), it.str("username"), it.str("displayName"), it.str("postId"), it.str("title"),
                    it.optInt("count"), it.optJSONArray("names")?.let { a -> (0 until a.length()).map { i -> a.optString(i) } } ?: emptyList(),
                    it.str("challengeId"), it.optJSONArray("muscles")?.let { m -> (0 until m.length()).map { i -> m.optString(i) } } ?: emptyList(),
                    it.optJSONArray("users")?.let { m -> (0 until m.length()).map { i -> m.optString(i) } } ?: emptyList(), it.optBoolean("following"))
            }
        }

    /** One post by id (what a notification opens). */
    suspend fun post(token: String, id: String): Result<Post> = call("GET", "/v1/social/post/$id", token, null) { postOf(it.getJSONObject("post")) }

    /** Which phone notifications are on: comments, reactions, follows, invites, announce, quiet. */
    suspend fun pushPrefs(token: String): Result<Map<String, Boolean>> = call("GET", "/v1/push/prefs", token, null) { prefsOf(it) }
    suspend fun setPushPrefs(token: String, key: String, on: Boolean): Result<Map<String, Boolean>> = call("PUT", "/v1/push/prefs", token, JSONObject().put(key, on)) { prefsOf(it) }
    private fun prefsOf(b: JSONObject): Map<String, Boolean> = b.getJSONObject("prefs").let { p -> p.keys().asSequence().associateWith { k -> p.optBoolean(k) } }

    /** A post built from a summary on the phone, for the composer's preview. */
    fun previewPost(summary: JSONObject, username: String, displayName: String, caption: String): Post =
        Post("preview", username, displayName, true, caption, System.currentTimeMillis(), 0, false, feedItemOf(summary))

    /** Small totals for suggestions, boards and challenges. [stats] null = only challenge progress. */
    suspend fun putStats(token: String, stats: JSONObject?, challenges: Map<String, Int>,
                         duels: Map<String, Int> = emptyMap(), own: Map<String, Int> = emptyMap()): Result<Unit> =
        call("PUT", "/v1/social/stats", token, JSONObject().apply {
            stats?.let { put("stats", it) }
            put("challenges", JSONObject().apply { challenges.forEach { (k, v) -> put(k, v) } })
            if (duels.isNotEmpty()) put("duels", JSONObject().apply { duels.forEach { (k, v) -> put(k, v) } })
            if (own.isNotEmpty()) put("own", JSONObject().apply { own.forEach { (k, v) -> put(k, v) } })
        }) { }

    // ---------------------------------------------------------------- duels, own challenges, compare

    val DUEL_MODES = listOf("everyone", "followers", "mutual", "off")
    /** status: pending | active | done. result: won | lost | tie when done. */
    data class Duel(val id: String, val metric: String, val days: Int, val status: String, val incoming: Boolean,
                    val username: String, val displayName: String, val startsAt: Long?, val endsAt: Long?,
                    val mine: Int, val theirs: Int, val result: String?)
    data class Duels(val list: List<Duel>, val setting: String)
    private fun duelOf(o: JSONObject) = Duel(o.getString("id"), o.optString("metric"), o.optInt("days"), o.optString("status"), o.optBoolean("incoming"),
        o.optString("username"), o.optString("displayName"), o.optLong("startsAt").takeIf { !o.isNull("startsAt") && it > 0 },
        o.optLong("endsAt").takeIf { !o.isNull("endsAt") && it > 0 }, o.optInt("mine"), o.optInt("theirs"), o.str("result"))

    suspend fun duels(token: String): Result<Duels> = call("GET", "/v1/social/duels", token, null) { o ->
        Duels(o.getJSONArray("duels").objects().map { duelOf(it) }, o.optString("setting", "followers"))
    }
    /** Errors: 404 can't duel this person, 409 already dueling, 429 too many open duels. */
    suspend fun startDuel(token: String, username: String, metric: String, days: Int): Result<String> =
        if (!USERNAME.matches(username)) Result.Rejected(404)
        else call("POST", "/v1/social/duels", token, JSONObject().put("username", username).put("metric", metric).put("days", days)) { it.getString("id") }
    suspend fun answerDuel(token: String, id: String, action: String): Result<Unit> =
        if (!UUID.matches(id) || action !in setOf("accept", "decline", "cancel")) Result.Rejected(400)
        else call("POST", "/v1/social/duels/$id/$action", token, JSONObject()) { }
    suspend fun setDuelMode(token: String, mode: String): Result<Unit> =
        if (mode !in DUEL_MODES) Result.Rejected(400) else call("PUT", "/v1/social/duel-setting", token, JSONObject().put("mode", mode)) { }

    data class OwnEntry(val username: String, val displayName: String, val progress: Int, val you: Boolean)
    data class OwnChallenge(val id: String, val title: String, val metric: String, val target: Int, val startsAt: Long, val endsAt: Long,
                            val ownerName: String, val ownerUsername: String, val mine: Boolean, val members: Int, val joined: Boolean,
                            val progress: Int, val top: List<OwnEntry>)
    suspend fun ownChallenges(token: String): Result<List<OwnChallenge>> = call("GET", "/v1/social/own-challenges", token, null) { o ->
        o.getJSONArray("challenges").objects().map { c ->
            val owner = c.optJSONObject("owner") ?: JSONObject()
            OwnChallenge(c.getString("id"), c.optString("title"), c.optString("metric"), c.optInt("target"), c.optLong("startsAt"), c.optLong("endsAt"),
                owner.optString("displayName"), owner.optString("username"), c.optBoolean("mine"), c.optInt("members"), c.optBoolean("joined"), c.optInt("progress"),
                c.optJSONArray("top")?.objects()?.map { OwnEntry(it.optString("username"), it.optString("displayName"), it.optInt("progress"), it.optBoolean("you")) }.orEmpty())
        }
    }
    /** Errors: 400 bad/unsafe title, 403 needs a public profile, 429 already running 3. */
    suspend fun createOwn(token: String, title: String, metric: String, target: Int, days: Int): Result<String> =
        call("POST", "/v1/social/own-challenges", token, JSONObject().put("title", title).put("metric", metric).put("target", target).put("days", days)) { it.getString("id") }
    suspend fun joinOwn(token: String, id: String, on: Boolean): Result<Unit> =
        if (!UUID.matches(id)) Result.Rejected(400) else call("POST", "/v1/social/own-challenges/$id/${if (on) "join" else "leave"}", token, JSONObject()) { }
    suspend fun deleteOwn(token: String, id: String): Result<Unit> =
        if (!UUID.matches(id)) Result.Rejected(400) else call("DELETE", "/v1/social/own-challenges/$id", token, null) { }

    /** This week's sets per muscle group, yours and theirs (keys: chest, back, shoulders, arms, legs, core). */
    data class Compare(val username: String, val displayName: String, val you: Map<String, Int>, val them: Map<String, Int>)
    suspend fun compare(token: String, username: String): Result<Compare> =
        if (!USERNAME.matches(username)) Result.Rejected(404)
        else call("GET", "/v1/social/compare/$username", token, null) { o ->
            fun m(k: String) = o.optJSONObject(k)?.let { j -> j.keys().asSequence().associateWith { j.optInt(it).coerceIn(0, 80) } }.orEmpty()
            Compare(o.optString("username"), o.optString("displayName"), m("you"), m("them"))
        }

    // ---------------------------------------------------------------- share links

    data class SharedRoutine(val name: String, val items: List<Triple<String, Int, Int>>, val by: String?)
    suspend fun shareRoutine(token: String, name: String, items: List<Triple<String, Int, Int>>): Result<String> =
        call("POST", "/v1/share", token, JSONObject().put("kind", "routine").put("data", JSONObject().put("name", name).put("items",
            org.json.JSONArray(items.map { (n, s, r) -> JSONObject().put("name", n).put("sets", s).put("reps", r) })))) { it.getString("url") }
    suspend fun shareProgram(token: String, programId: String, daysPerWeek: Int): Result<String> =
        call("POST", "/v1/share", token, JSONObject().put("kind", "program").put("data", JSONObject().put("id", programId).put("daysPerWeek", daysPerWeek))) {
            it.getString("url")
        }
    /** Opening a link needs no account. Returns a routine, or a program as (id, days) in the second slot. */
    suspend fun openShare(code: String): Result<Pair<SharedRoutine?, Pair<String, Int>?>> = call("GET", "/v1/share/$code", null, null) { o ->
        val d = o.getJSONObject("data")
        if (o.optString("kind") == "routine") SharedRoutine(d.optString("name"), d.getJSONArray("items").objects().map {
            Triple(it.optString("name"), it.optInt("sets", 3), it.optInt("reps", 10))
        }, if (o.isNull("by")) null else o.optString("by")) to null
        else null to (d.optString("id") to d.optInt("daysPerWeek", 3))
    }

    data class BackupMeta(val version: Int, val updatedAt: Long)

    /** null = no backup yet. */
    suspend fun backupMeta(token: String): Result<BackupMeta?> = call("GET", "/v1/backup/meta", token, null) { body ->
        body.optJSONObject("backup")?.let { BackupMeta(it.getInt("version"), it.getLong("updatedAt")) }
    }

    /** The gzip backup and its version. */
    suspend fun downloadBackup(token: String): Result<Pair<Int, ByteArray>> = withContext(Dispatchers.IO) {
        val conn = open("GET", "/v1/backup", token)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = runCatching { conn.errorStream?.use { JSONObject(it.readBytes().decodeToString()).optString("error") } }.getOrNull().orEmpty()
                return@withContext Result.Rejected(code, err)
            }
            val version = conn.getHeaderField("x-backup-version")?.toIntOrNull() ?: return@withContext Result.Rejected(-1)
            Result.Ok(version to conn.inputStream.use { it.readBytes() })
        } catch (e: IOException) {
            Result.Offline
        } finally {
            conn.disconnect()
        }
    }

    sealed interface Upload {
        data class Saved(val version: Int) : Upload
        /** Another phone uploaded first; merge [current] and try again. */
        data class Conflict(val current: Int) : Upload
    }

    suspend fun uploadBackup(token: String, base: Int, gz: ByteArray, device: String): Result<Upload> = withContext(Dispatchers.IO) {
        val conn = open("PUT", "/v1/backup", token)
        try {
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(gz.size)
            conn.setRequestProperty("content-type", "application/gzip")
            conn.setRequestProperty("x-backup-base", base.toString())
            conn.setRequestProperty("x-platform", "android")
            conn.setRequestProperty("x-device", device.filter { it.code in 32..126 }.take(60))
            conn.outputStream.use { it.write(gz) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { it.readBytes().decodeToString() } ?: ""
            when (code) {
                in 200..299 -> Result.Ok(Upload.Saved(JSONObject(text).getInt("version")))
                409 -> Result.Ok(Upload.Conflict(JSONObject(text).optInt("version")))
                else -> Result.Rejected(code)
            }
        } catch (e: IOException) {
            Result.Offline
        } catch (e: org.json.JSONException) {
            Result.Rejected(-1)
        } finally {
            conn.disconnect()
        }
    }

    private fun open(method: String, path: String, token: String?): HttpURLConnection =
        (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            useCaches = false
            instanceFollowRedirects = false
            token?.let { setRequestProperty("authorization", "Bearer $it") }
        }

    // ---------------------------------------------------------------- profile photos

    /** Photo keys by username, for people whose photo you may see. */
    suspend fun photoKeys(token: String, usernames: List<String>): Result<Map<String, String>> {
        val u = usernames.filter { USERNAME.matches(it) }.take(50)
        if (u.isEmpty()) return Result.Ok(emptyMap())
        return call("GET", "/v1/photos?u=" + u.joinToString(","), token, null) { o ->
            val p = o.getJSONObject("photos"); p.keys().asSequence().associateWith { p.optString(it) }.filterValues { PHOTO_KEY.matches(it) }
        }
    }
    private val PHOTO_KEY = Regex("^[0-9a-f]{32}$")
    suspend fun reportPhoto(token: String, username: String): Result<Unit> =
        call("POST", "/v1/social/report", token, JSONObject().put("reason", "offensive").put("username", username).put("photo", true)) { }
    suspend fun removePhoto(token: String): Result<Unit> = call("DELETE", "/v1/me/photo", token, null) { }

    /** The picture itself (at most 60 kB); null when it's gone or offline. */
    suspend fun photo(token: String, key: String): ByteArray? = withContext(Dispatchers.IO) {
        if (!PHOTO_KEY.matches(key)) return@withContext null
        val c = (URL("$BASE/v1/photo?k=$key").openConnection() as HttpURLConnection)
        try {
            c.connectTimeout = 15_000; c.readTimeout = 20_000; c.instanceFollowRedirects = false
            c.setRequestProperty("authorization", "Bearer $token")
            if (c.responseCode != 200) null else c.inputStream.use { it.readNBytesCompat(60_001) }?.takeIf { it.size <= 60_000 }
        } catch (e: IOException) { null } finally { c.disconnect() }
    }

    suspend fun setPhoto(token: String, jpeg: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        val c = (URL("$BASE/v1/me/photo").openConnection() as HttpURLConnection)
        try {
            c.requestMethod = "PUT"; c.connectTimeout = 15_000; c.readTimeout = 30_000; c.instanceFollowRedirects = false; c.doOutput = true
            c.setRequestProperty("authorization", "Bearer $token"); c.setRequestProperty("content-type", "image/jpeg")
            c.setFixedLengthStreamingMode(jpeg.size)
            c.outputStream.use { it.write(jpeg) }
            val code = c.responseCode
            if (code !in 200..299) return@withContext Result.Rejected(code, runCatching { c.errorStream?.use { JSONObject(it.readBytes().decodeToString()).optString("error") } }.getOrNull().orEmpty())
            Result.Ok(JSONObject(c.inputStream.use { it.readBytes().decodeToString() }).optString("key"))
        } catch (e: IOException) { Result.Offline } catch (e: org.json.JSONException) { Result.Rejected(-1) } finally { c.disconnect() }
    }

    /** Reads at most [max] bytes, so a wrong server answer can't fill the memory. */
    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8_192)
        while (out.size() < max) { val n = read(buf, 0, minOf(buf.size, max - out.size())); if (n < 0) break; out.write(buf, 0, n) }
        return out.toByteArray().takeIf { it.isNotEmpty() }
    }

    private suspend fun <T> call(
        method: String,
        path: String,
        token: String?,
        body: JSONObject?,
        parse: (JSONObject) -> T,
    ): Result<T> = withContext(Dispatchers.IO) {
        val conn = (URL(BASE + path).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 20_000
            conn.useCaches = false
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("accept", "application/json")
            token?.let { conn.setRequestProperty("authorization", "Bearer $it") }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("content-type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = runCatching { conn.errorStream?.use { JSONObject(it.readBytes().decodeToString()).optString("error") } }.getOrNull().orEmpty()
                return@withContext Result.Rejected(code, err)
            }
            val text = conn.inputStream.use { it.readBytes().decodeToString() }
            Result.Ok(parse(JSONObject(text.ifBlank { "{}" })))
        } catch (e: IOException) {
            Result.Offline
        } catch (e: org.json.JSONException) {
            Result.Rejected(-1)
        } finally {
            conn.disconnect()
        }
    }
}
