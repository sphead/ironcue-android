package com.repwise.app.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The Ironcue server (api.ironcue.app). Only used when the user signs in; the app works fully offline. */
object IroncueApi {
    const val BASE = "https://api.ironcue.app"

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

    /** Permanently deletes the account on the server. */
    suspend fun deleteAccount(token: String): Result<Unit> = call("DELETE", "/v1/account", token, null) { }

    // ---------------------------------------------------------------- crew (training partners)

    data class CrewSync(val split: String, val days: List<Int>, val anchor: String, val by: String?)
    /** The Ironcue program a crew follows together. */
    data class CrewProgram(val id: String, val daysPerWeek: Int, val startedAt: Long, val by: String?)
    data class Member(val id: String, val name: String, val since: Long)
    data class Crew(
        val id: String, val ownerId: String, val createdAt: Long, val weeklyGoal: Int, val sync: CrewSync?,
        /** Everyone, you included, oldest member first. */
        val members: List<Member>, val maxMembers: Int,
        val program: CrewProgram? = null,
    ) {
        /** The owner has Pro (crews bigger than 2): members can follow Pro programs together. */
        val ownerPro: Boolean get() = maxMembers > 2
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
        members = it.optJSONArray("members")?.objects()?.map { m -> Member(m.getString("id"), m.optString("name"), m.optLong("since")) }.orEmpty(),
        maxMembers = it.optInt("maxMembers", 2),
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
    data class FeedExercise(val name: String, val sets: Int, val best: String)
    data class FeedItem(
        val userId: String, val startedAt: Long, val finishedAt: Long, val title: String, val minutes: Int, val sets: Int,
        val volumeKg: Double, val exercises: List<FeedExercise>, val records: List<String>,
    )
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

    suspend fun leaveCrew(token: String): Result<Unit> = call("POST", "/v1/crew/leave", token, JSONObject()) { }

    /** Owner only. */
    suspend fun removeMember(token: String, memberId: String): Result<Unit> = call("DELETE", "/v1/crew/members/$memberId", token, null) { }

    suspend fun setWeeklyGoal(token: String, goal: Int): Result<Unit> =
        call("PUT", "/v1/crew/goal", token, JSONObject().put("weeklyGoal", goal)) { }

    suspend fun putActivity(token: String, summary: JSONObject): Result<Unit> = call("PUT", "/v1/activity", token, summary) { }

    suspend fun deleteActivity(token: String, startedAt: Long): Result<Unit> = call("DELETE", "/v1/activity/$startedAt", token, null) { }

    suspend fun feed(token: String): Result<Feed> = call("GET", "/v1/feed", token, null) { body ->
        Feed(body.getJSONArray("items").objects().map { o ->
            FeedItem(
                o.getString("userId"), o.getLong("startedAt"), o.optLong("finishedAt"), o.optString("title"), o.optInt("minutes"), o.optInt("sets"),
                o.optDouble("volumeKg", 0.0),
                o.optJSONArray("exercises")?.objects()?.map { FeedExercise(it.optString("name"), it.optInt("sets"), it.optString("best")) } ?: emptyList(),
                o.optJSONArray("records")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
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

    private fun liveSession(o: JSONObject) = LiveSession(
        o.getString("id"), o.getString("hostId"), o.optString("hostName"), o.optString("title"),
        o.optJSONArray("plan")?.objects()?.map { LivePlanItem(it.getString("exercise"), it.optInt("sets", 3)) } ?: emptyList(),
        o.optLong("createdAt"),
    )

    private fun org.json.JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

    data class ProStatus(val pro: Boolean, val expiresAt: Long?)

    suspend fun proStatus(token: String): Result<ProStatus> = call("GET", "/v1/pro", token, null) {
        ProStatus(it.optBoolean("pro"), if (it.isNull("expiresAt")) null else it.optLong("expiresAt"))
    }

    /** The server checks the purchase with Google Play and links it to this account. */
    suspend fun linkGooglePurchase(token: String, purchaseToken: String): Result<ProStatus> =
        call("POST", "/v1/pro/google", token, JSONObject().put("purchaseToken", purchaseToken)) {
            ProStatus(it.optBoolean("pro"), if (it.isNull("expiresAt")) null else it.optLong("expiresAt"))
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
