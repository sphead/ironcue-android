package com.repwise.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.repwise.app.MainActivity
import com.repwise.app.R
import com.repwise.app.engine.tr
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** What the lock screen shows during a workout. */
data class WorkoutNotice(
    val workout: String,
    /** "Bench press · Set 3 of 4", or null when every set is logged. */
    val current: String?,
    /** "80 kg × 8" */
    val target: String?,
    val restEndsAt: Long?,
    /** Sets done and planned, for the heat bar. */
    val done: Int = 0, val total: Int = 0,
    val canLog: Boolean,
)

/**
 * The workout on the lock screen (and on a paired watch, as a notification): next set, rest countdown,
 * and buttons for Done, +30 s and Skip rest. Silent and ongoing while a workout is in progress.
 */
object WorkoutNotification {
    private const val CHANNEL = "workout"
    private const val ID = 40
    const val ACTION = "com.repwise.app.WORKOUT_ACTION"
    const val EXTRA = "action"

    enum class Action { DONE, ADD30, SKIP }

    private val _actions = MutableSharedFlow<Action>(extraBufferCapacity = 4)
    /** Taps on the notification's buttons; the app (when running) does them. */
    val actions: SharedFlow<Action> = _actions.asSharedFlow()

    private var last: WorkoutNotice? = null

    fun update(ctx: Context, n: WorkoutNotice?) {
        if (n == last) return
        last = n
        val nm = NotificationManagerCompat.from(ctx)
        if (n == null) { nm.cancel(ID); return }
        if (!Notifier.permitted(ctx)) return
        ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, tr("Workout in progress"), NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
        val open = PendingIntent.getActivity(
            ctx, ID, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(a: Action) = PendingIntent.getBroadcast(
            ctx, 100 + a.ordinal, Intent(ctx, WorkoutActionReceiver::class.java).setAction(ACTION).putExtra(EXTRA, a.name),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val resting = n.restEndsAt != null && n.restEndsAt > System.currentTimeMillis()
        val title = if (resting) tr("Resting") + (n.current?.let { " · $it" } ?: "") else n.current ?: tr("All sets logged")
        val text = when {
            resting -> tr("Next: {0}", n.target ?: "")
            n.target != null -> n.target
            else -> tr("Open Ironcue to finish {0}.", n.workout)
        }
        val b = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(if (resting) 0xFFD0522A.toInt() else 0xFFB82A43.toInt())
            .setLargeIcon(plate(ctx))
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(n.workout)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
        if (resting) {
            b.setWhen(n.restEndsAt!!).setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true)
            b.addAction(0, tr("+30 s"), action(Action.ADD30))
            b.addAction(0, tr("Skip rest"), action(Action.SKIP))
        } else {
            b.setShowWhen(false)
        }
        if (n.total > 0 && !resting) b.setProgress(n.total, n.done.coerceIn(0, n.total), false)
        if (n.canLog) b.addAction(0, tr("Log set"), action(Action.DONE))
        runCatching { NotificationManagerCompat.from(ctx).notify(ID, b.build()) }
    }

    /** The red weight plate, cut from the badge picture once. */
    private var plateIcon: android.graphics.Bitmap? = null
    private fun plate(ctx: Context): android.graphics.Bitmap? = plateIcon ?: runCatching {
        ctx.assets.open("bar/med.webp").use { android.graphics.BitmapFactory.decodeStream(it) }?.let { m -> val w = m.width / 5; android.graphics.Bitmap.createBitmap(m, w * 3, 0, w, m.height) }
    }.getOrNull()?.also { plateIcon = it }

    internal fun hasListener(): Boolean = _actions.subscriptionCount.value > 0
    internal fun emit(a: Action) { _actions.tryEmit(a) }
}

class WorkoutActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val a = runCatching { WorkoutNotification.Action.valueOf(intent.getStringExtra(WorkoutNotification.EXTRA) ?: return) }.getOrNull() ?: return
        // Nobody listening (the app was closed): open it instead.
        if (!WorkoutNotification.hasListener()) {
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        WorkoutNotification.emit(a)
    }
}
