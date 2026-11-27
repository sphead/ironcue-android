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

    data class Session(val token: String, val name: String?, val email: String?)

    sealed interface Result<out T> {
        data class Ok<T>(val value: T) : Result<T>
        /** The server said no (for example an expired or rejected sign-in). */
        data class Rejected(val code: Int) : Result<Nothing>
        /** No connection or the server couldn't be reached. */
        data object Offline : Result<Nothing>
    }

    /** Exchanges a Google ID token for an Ironcue session (creates the account the first time). */
    suspend fun signInWithGoogle(idToken: String, device: String): Result<Session> =
        call("POST", "/v1/auth/google", null, JSONObject().put("idToken", idToken).put("device", device)) { body ->
            val user = body.optJSONObject("user")
            Session(
                token = body.getString("token"),
                name = user?.optString("name")?.takeIf { it.isNotBlank() },
                email = user?.optString("email")?.takeIf { it.isNotBlank() && it != "null" },
            )
        }

    suspend fun signOut(token: String): Result<Unit> = call("POST", "/v1/auth/signout", token, null) { }

    /** Permanently deletes the account on the server. */
    suspend fun deleteAccount(token: String): Result<Unit> = call("DELETE", "/v1/account", token, null) { }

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
            if (code !in 200..299) return@withContext Result.Rejected(code)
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
            if (code !in 200..299) return@withContext Result.Rejected(code)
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
