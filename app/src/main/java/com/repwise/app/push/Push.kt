package com.repwise.app.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.repwise.app.BuildConfig
import com.repwise.app.MainActivity
import com.repwise.app.R
import com.repwise.app.auth.AccountStore
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Push notifications for training with friends (Firebase Cloud Messaging). Off in builds without the Firebase
 * settings. Messages carry no workout data: a kind, a friend's name and a session id; the text is written here in
 * the app's language.
 */
object Push {
    const val CHANNEL = "friends"
    const val EXTRA_SESSION = "friend_session"
    const val EXTRA_POST = "open_post"
    const val EXTRA_COMMENTS = "open_comments"
    const val EXTRA_USER = "open_user"
    private const val PREFS = "push"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ready = false

    val configured: Boolean get() = BuildConfig.FIREBASE_APP_ID.isNotBlank() && BuildConfig.FIREBASE_PROJECT_ID.isNotBlank()

    fun init(context: Context) {
        if (!configured || ready) return
        ready = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                        .setApiKey(BuildConfig.FIREBASE_API_KEY)
                        .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                        .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                        .build(),
                )
            }
            true
        }.getOrDefault(false)
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(NotificationChannel(CHANNEL, tr("Friends training"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** Signed in: send this phone's token (and time zone, for quiet hours) to the server. */
    fun register(context: Context, accounts: AccountStore) {
        if (!ready) init(context)
        if (!ready) return
        val t = accounts.sessionToken ?: return
        scope.launch {
            val token = currentToken() ?: return@launch
            if (IroncueApi.savePushToken(t, token, java.util.TimeZone.getDefault().id) is IroncueApi.Result.Ok) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("token", token).apply()
            }
        }
    }

    private suspend fun currentToken(): String? = runCatching {
        suspendCancellableCoroutine<String?> { c ->
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task -> c.resume(if (task.isSuccessful) task.result else null) }
        }
    }.getOrNull()

    /** Signing out: this phone stops getting notifications for the account. */
    suspend fun unregister(context: Context, sessionToken: String?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val token = prefs.getString("token", null) ?: return
        if (sessionToken != null) IroncueApi.deletePushToken(sessionToken, token)
        prefs.edit().remove("token").apply()
        if (ready) runCatching { FirebaseMessaging.getInstance().deleteToken() }
    }

    /** Builds the notification for a message from the server. */
    fun show(context: Context, data: Map<String, String>) {
        val name = data["name"]?.take(40)?.ifBlank { null } ?: tr("A friend")
        val session = data["session"]?.takeIf { Regex("^[0-9a-f-]{36}$").matches(it) }
        val post = data["postId"]?.takeIf { Regex("^[0-9a-f-]{36}$").matches(it) }
        val user = data["username"]?.takeIf { Regex("^[A-Za-z0-9_.-]{3,40}$").matches(it) }
        val kind = data["kind"]
        val (title, body) = when (data["kind"]) {
            "friend_live" -> tr("{0} is training now", name) to tr("Tap to ask to join them.")
            "join_request" -> tr("{0} wants to train with you", name) to tr("Open Ironcue to accept or decline.")
            "join_accepted" -> tr("{0} said yes", name) to tr("Tap to start training together.")
            "friend_joined" -> tr("{0} joined your workout", name) to tr("You're training together now.")
            "comment" -> tr("{0} commented on your workout", name) to tr("Tap to read it.")
            "reply" -> tr("{0} also commented", name) to tr("Tap to see the conversation.")
            "reaction" -> tr("{0} reacted to your workout", name) to tr("Tap to see it.")
            "follow" -> tr("{0} started following you", name) to tr("Tap to see their profile.")
            "live_invite" -> tr("{0} invited you to train", name) to tr("Tap to join their workout.")
            "crew_cheer" -> tr("{0} cheered your crew", name) to tr("See how your week went together.")
            "crew_pick" -> tr("Your Pro has ended") to tr("In 7 days your crew goes back to 3 people. Pick who stays active with you.")
            "crew_pick_soon" -> tr("2 days left for your crew") to tr("Pick who stays active with you, or keep everyone with Pro.")
            "crew_smaller" -> tr("Your crew is getting smaller") to tr("In 7 days, 3 people can be active. The crew owner picks who.")
            "announce" -> tr("Ironcue") to tr("There is news. Tap to read it.")
            else -> return
        }
        val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply {
                session?.let { putExtra(EXTRA_SESSION, it) }
                post?.let { putExtra(EXTRA_POST, it); putExtra(EXTRA_COMMENTS, kind == "comment" || kind == "reply") }
                if (post == null && kind == "follow") user?.let { putExtra(EXTRA_USER, it) }
            }
        val pi = PendingIntent.getActivity(context, (data["tag"] ?: title).hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(data["tag"] ?: "ironcue", 7, n) }
    }
}
