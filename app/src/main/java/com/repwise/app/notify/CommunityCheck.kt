package com.repwise.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.repwise.app.MainActivity
import com.repwise.app.R
import com.repwise.app.auth.AccountStore
import com.repwise.app.auth.IroncueApi
import com.repwise.app.engine.tr
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Which community notifications you want (Account → Notifications). Stored on the phone only. */
data class CommunityNotify(val follows: Boolean = true, val likes: Boolean = true, val challenges: Boolean = true, val posts: Boolean = false) {
    val any: Boolean get() = challenges || posts
}

/**
 * The phone checks the activity inbox a few times a day (no push service, no third parties) and shows
 * one notification for anything new. Nothing between 21:00 and 08:00: it waits for the next check.
 */
object CommunityCheck {
    private const val PREFS = "notify"
    private const val CHANNEL = "community"
    private const val ID = 50
    private const val ID_CHALLENGE = 51
    const val EXTRA_OPEN = "open"
    const val OPEN_COMMUNITY = "community"

    fun settings(ctx: Context): CommunityNotify {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return CommunityNotify(p.getBoolean("c_follows", true), p.getBoolean("c_likes", true), p.getBoolean("c_challenges", true), p.getBoolean("c_posts", false))
    }

    fun save(ctx: Context, s: CommunityNotify) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("c_follows", s.follows).putBoolean("c_likes", s.likes)
            .putBoolean("c_challenges", s.challenges).putBoolean("c_posts", s.posts).apply()
    }

    /** About every 4 hours, only with a network. Safe to call on every app start. */
    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<CommunityWorker>(4, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        runCatching { WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("community", ExistingPeriodicWorkPolicy.KEEP, req) }
    }

    internal fun line(i: IroncueApi.ActivityItem): String = when (i.kind) {
        "follow" -> tr("{0} started following you.", i.displayName ?: "@${i.username}")
        "likes" -> when {
            i.count <= 1 -> tr("{0} liked your {1}.", i.names.firstOrNull() ?: tr("Someone"), i.title.orEmpty().ifBlank { tr("workout") })
            else -> tr("{0} and {1} others liked your {2}.", i.names.firstOrNull() ?: tr("Someone"), i.count - 1, i.title.orEmpty().ifBlank { tr("workout") })
        }
        "badge" -> tr("You finished a monthly challenge and earned its badge.")
        "record" -> tr("{0} set a record: {1}. Send kudos?", i.displayName ?: "@${i.username}", i.title.orEmpty())
        "comment" -> tr("{0} commented on your {1}.", i.displayName ?: "@${i.username}", i.title.orEmpty().ifBlank { tr("workout") })
        else -> tr("{0} posted {1}.", i.displayName ?: "@${i.username}", i.title.orEmpty().ifBlank { tr("a workout") })
    }

    private fun channel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, tr("Community"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = tr("New followers, likes and challenge updates")
                },
            )
        }
    }

    internal fun show(ctx: Context, id: Int, title: String, lines: List<String>) {
        if (!Notifier.permitted(ctx) || lines.isEmpty()) return
        channel(ctx)
        val open = PendingIntent.getActivity(
            ctx, id, Intent(ctx, MainActivity::class.java).putExtra(EXTRA_OPEN, OPEN_COMMUNITY)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val style = NotificationCompat.InboxStyle().also { st -> lines.take(5).forEach { st.addLine(it) } }
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFB82A43.toInt())
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(if (lines.size > 1) style else NotificationCompat.BigTextStyle().bigText(lines.first()))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }

    /** One check. Returns quietly on any problem; the next check tries again. */
    suspend fun run(ctx: Context, now: Long = System.currentTimeMillis()) {
        val s = settings(ctx)
        if (!s.any || !Notifier.permitted(ctx)) return
        val hour = LocalTime.now().hour
        if (hour < 8 || hour >= 21) return
        val token = AccountStore(ctx).sessionToken ?: return
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = p.getLong("c_last", 0L)
        if (last == 0L) { p.edit().putLong("c_last", now).apply(); return } // first run: don't announce old news

        val r = IroncueApi.activity(token, last)
        if (r is IroncueApi.Result.Ok) {
            val fresh = r.value.filter { it.at > last }
            val wanted = fresh.filter {
                when (it.kind) {
                    // Sent straight away by the server (Notifications, From people), not twice.
                    "follow", "likes" -> false
                    "badge" -> s.challenges
                    else -> s.posts
                }
            }
            if (wanted.isNotEmpty()) {
                val title = if (wanted.size == 1) tr("Ironcue community") else tr("{0} new in Community", wanted.size)
                show(ctx, ID, title, wanted.map { line(it) })
            }
            fresh.maxOfOrNull { it.at }?.let { p.edit().putLong("c_last", maxOf(last, it)).apply() }
        }

        // Challenge nudge, at most every 3 days: "3 workouts to go, 9 days left".
        if (s.challenges && now - p.getLong("c_nudge", 0L) > 3 * 86_400_000L) {
            val c = IroncueApi.challenges(token)
            if (c is IroncueApi.Result.Ok) {
                val w = c.value.list.firstOrNull { it.kind == "workouts" && it.joined && it.progress < it.target }
                val daysLeft = w?.let { ((it.endsAt - now) / 86_400_000L).toInt() } ?: -1
                if (w != null && daysLeft in 1..10) {
                    show(ctx, ID_CHALLENGE, tr("This month's challenge"), listOf(tr("{0} workouts to go, {1} days left.", w.target - w.progress, daysLeft)))
                    p.edit().putLong("c_nudge", now).apply()
                }
            }
        }
    }
}

class CommunityWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        runCatching { CommunityCheck.run(applicationContext) }
        return Result.success()
    }
}
