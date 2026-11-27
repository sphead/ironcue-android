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
