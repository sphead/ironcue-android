package com.repwise.app.auth

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Your own profile page, kept on this phone so the You tab opens at once (and offline), then refreshed quietly.
 * Only ever your own page. The file is encrypted with a key that can't leave the phone, kept out of backups, belongs to
 * one sign-in, and is deleted when you sign out or delete your account. Same as iOS MyPage. Call it off the main thread.
 */
object MyPage {
    data class Saved(val profile: IroncueApi.Profile?, val page: IroncueApi.UserPage?)

    private const val MAX_CHARS = 2_000_000
    private fun file(context: Context) = File(context.noBackupFilesDir, "my_page")

    /** Ties the file to this sign-in without keeping the token itself. */
    private fun owner(token: String) = MessageDigest.getInstance("SHA-256").digest(token.toByteArray()).take(16).joinToString("") { "%02x".format(it) }

    @Synchronized
    private fun read(context: Context, token: String): JSONObject? = runCatching {
        val f = file(context)
        if (!f.exists() || f.length() > MAX_CHARS * 2L) return null
        val o = TokenSeal.open(f.readText())?.let { JSONObject(it) }
        if (o == null || o.optString("owner") != owner(token)) { f.delete(); null } else o
    }.getOrNull()

    fun load(context: Context, token: String): Saved? {
        val o = read(context, token) ?: return null
        val profile = runCatching { o.optJSONObject("profile")?.let { IroncueApi.profileOf(it) } }.getOrNull()
        val page = runCatching { o.optJSONObject("page")?.let { IroncueApi.userPageOf(it) } }.getOrNull()?.takeIf { it.mine && it.username == profile?.username }
        return Saved(profile, page)
    }

    /** Saves what the server just sent; null leaves that part as it was. A new username drops the old page. */
    @Synchronized
    fun keep(context: Context, token: String, profile: JSONObject? = null, page: JSONObject? = null) {
        runCatching {
            val o = read(context, token) ?: JSONObject().put("owner", owner(token))
            if (profile != null) {
                o.put("profile", profile)
                if (o.optJSONObject("page")?.optString("username") != profile.optString("username")) o.remove("page")
            }
            if (page != null && page.optBoolean("mine")) o.put("page", page)
            val text = o.toString()
            if (text.length > MAX_CHARS) return
            val sealed = TokenSeal.seal(text) ?: return   // no key store on this phone: nothing is kept
            val tmp = File(context.noBackupFilesDir, "my_page.tmp")
            tmp.writeText(sealed)
            if (!tmp.renameTo(file(context))) tmp.delete()
        }
    }

    @Synchronized
    fun clear(context: Context) { runCatching { file(context).delete() } }
}
