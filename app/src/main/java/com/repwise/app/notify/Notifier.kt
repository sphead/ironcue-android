package com.repwise.app.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.repwise.app.MainActivity
import com.repwise.app.R
import com.repwise.app.RepWiseApp
import com.repwise.app.data.RepWiseRepository
import com.repwise.app.engine.WeekGoal
import com.repwise.app.engine.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** What the user chose in Account → Notifications. Stored on the phone only. */
data class NotifySettings(
    val reminders: Boolean = false,
    /** ISO day numbers, Monday = 1. */
    val days: Set<Int> = setOf(1, 3, 5),
    val hour: Int = 18,
    val minute: Int = 0,
    val weeklyRecap: Boolean = false,
    val comeback: Boolean = false,
    val restDone: Boolean = true,
    /** Monday morning: this week's plan (and whether a rest week kept your streak). */
    val weekPlan: Boolean = false,
    /** The "Want reminders?" card on the Coach was answered or dismissed. */
    val asked: Boolean = false,
)

/**
 * Local notifications: training-day reminders, rest-timer done (when the app is in the background),
 * a Sunday-evening weekly recap, and a nudge after a few days off. No server involved; everything is
 * scheduled on the phone with AlarmManager and re-scheduled after a reboot.
 */
object Notifier {
    private const val PREFS = "notify"
    private const val CH_REMIND = "reminders"
    private const val CH_REST = "rest"
    private const val CH_RECAP = "recap"
    const val COMEBACK_DAYS = 4

    private const val ID_REMIND = 1
    private const val ID_RECAP = 2
    private const val ID_COMEBACK = 3
    private const val ID_REST = 4
    private const val ID_PLAN = 5
    private const val ID_PRO = 6
    const val EXTRA_KIND = "kind"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // ---------------------------------------------------------------- settings

    fun settings(ctx: Context): NotifySettings {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return NotifySettings(
            reminders = p.getBoolean("reminders", false),
            days = p.getString("days", "1,3,5")!!.split(',').mapNotNull { it.toIntOrNull() }.toSet(),
            hour = p.getInt("hour", 18),
            minute = p.getInt("minute", 0),
            weeklyRecap = p.getBoolean("recap", false),
            comeback = p.getBoolean("comeback", false),
            restDone = p.getBoolean("rest", true),
            weekPlan = p.getBoolean("week_plan", false),
            asked = p.getBoolean("asked", false),
        )
    }

    fun save(ctx: Context, s: NotifySettings) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("reminders", s.reminders)
            .putString("days", s.days.sorted().joinToString(","))
            .putInt("hour", s.hour).putInt("minute", s.minute)
            .putBoolean("recap", s.weeklyRecap).putBoolean("comeback", s.comeback)
            .putBoolean("rest", s.restDone).putBoolean("week_plan", s.weekPlan).putBoolean("asked", s.asked)
            .apply()
        refresh(ctx)
    }

    /** Android 13+ needs the user's OK before any notification shows. */
    fun permitted(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    // ---------------------------------------------------------------- scheduling

    /** Re-plan every scheduled notification from the latest data. Cheap; call it whenever the app goes to the background. */
    fun refresh(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch {
            runCatching {
                val repo = (app as RepWiseApp).repository
                val sets = RepWiseRepository.toLogged(repo.completedSetsOnce())
                val days = repo.profile.first()?.daysPerWeek ?: 3
                val now = System.currentTimeMillis()
                val goal = WeekGoal.compute(sets, days, now)
                val last = sets.maxOfOrNull { it.startedAt }
                // The streak as it will stand next Monday morning (for the Monday plan notification).
                val monday = nextMonday(LocalDateTime.now(ZoneId.systemDefault()))
                val streak = com.repwise.app.engine.Streaks.compute(sets.map { it.startedAt }.distinct(), days, monday)
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putInt("goal_workouts", goal.workouts).putInt("goal_target", goal.target).putInt("goal_sets", goal.sets)
                    .putLong("goal_week", weekStart(now)).putLong("last_workout", last ?: 0L)
                    .putLong("plan_for", monday).putBoolean("plan_rest", streak.restWeekLastWeek).putInt("plan_streak", streak.weeks)
                    .apply()
                schedule(app)
            }
        }
    }

    /** Schedule from the saved snapshot (also used after a reboot, when the database may not be ready yet). */
    fun schedule(ctx: Context) {
        val s = settings(ctx)
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)

        cancel(ctx, ID_REMIND)
        if (s.reminders && s.days.isNotEmpty()) {
            val next = (0..7).asSequence()
                .map { now.toLocalDate().plusDays(it.toLong()).atTime(s.hour, s.minute) }
                .first { it.isAfter(now) && it.dayOfWeek.value in s.days }
            set(ctx, ID_REMIND, "remind", next.atZone(zone).toInstant().toEpochMilli(), exact = false)
        }

        cancel(ctx, ID_RECAP)
        if (s.weeklyRecap) {
            var sunday = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(19, 0)
            if (!sunday.isAfter(now)) sunday = sunday.plusWeeks(1)
            set(ctx, ID_RECAP, "recap", sunday.atZone(zone).toInstant().toEpochMilli(), exact = false)
        }

        cancel(ctx, ID_PLAN)
        if (s.weekPlan) set(ctx, ID_PLAN, "plan", nextMonday(now), exact = false)

        // Pro is about to renew: always on, it's about money.
        cancel(ctx, ID_PRO)
        p.getLong("pro_at", 0L).takeIf { it > System.currentTimeMillis() }?.let { set(ctx, ID_PRO, "pro", it, exact = false) }

        cancel(ctx, ID_COMEBACK)
        val last = p.getLong("last_workout", 0L)
        if (s.comeback && last > 0) {
            val lastDay = java.time.Instant.ofEpochMilli(last).atZone(zone).toLocalDate()
            val at = lastDay.plusDays(COMEBACK_DAYS.toLong()).atTime(s.hour, s.minute)
            if (at.isAfter(now)) set(ctx, ID_COMEBACK, "comeback", at.atZone(zone).toInstant().toEpochMilli(), exact = false)
        }
    }

    /** Remembers (and schedules) the "Pro renews on…" reminder; null cancels it. */
    fun scheduleProRenewal(ctx: Context, at: Long?, title: String, body: String) {
        val e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (at == null) e.remove("pro_at").remove("pro_title").remove("pro_body")
        else e.putLong("pro_at", at).putString("pro_title", title).putString("pro_body", body)
        e.apply()
        cancel(ctx, ID_PRO)
        if (at != null) set(ctx, ID_PRO, "pro", at, exact = false)
    }

    /** Rest timer running while the app goes to the background → ping when it ends. */
    fun scheduleRest(ctx: Context, endsAt: Long?) {
        cancel(ctx, ID_REST)
        if (endsAt != null && endsAt > System.currentTimeMillis() + 1_000 && settings(ctx).restDone) {
            set(ctx, ID_REST, "rest", endsAt, exact = true)
        }
    }

    /** Account → Delete account and all data: forget settings, unschedule everything, clear shown notifications. */
    fun clear(ctx: Context) {
        listOf(ID_REMIND, ID_RECAP, ID_COMEBACK, ID_REST, ID_PLAN, ID_PRO).forEach { cancel(ctx, it) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        NotificationManagerCompat.from(ctx).cancelAll()
    }

    fun cancelRest(ctx: Context) {
        cancel(ctx, ID_REST)
        NotificationManagerCompat.from(ctx).cancel(ID_REST)
    }

    private fun pending(ctx: Context, id: Int, kind: String): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, id, Intent(ctx, NotifyReceiver::class.java).putExtra(EXTRA_KIND, kind),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun set(ctx: Context, id: Int, kind: String, at: Long, exact: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(ctx, id, kind)
        // Rest alerts want to be on time: a short window is allowed without the exact-alarm permission.
        if (exact) am.setWindow(AlarmManager.RTC_WAKEUP, at, 5_000, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun cancel(ctx: Context, id: Int) {
        ctx.getSystemService(AlarmManager::class.java)?.cancel(pending(ctx, id, ""))
    }

    /** Next Monday at 08:00 local time (today if it's Monday before 8). */
    private fun nextMonday(now: LocalDateTime): Long {
        val zone = ZoneId.systemDefault()
        var at = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(8, 0)
        if (!at.isAfter(now)) at = at.plusWeeks(1)
        return at.atZone(zone).toInstant().toEpochMilli()
    }

    private fun weekStart(now: Long): Long {
        val zone = ZoneId.systemDefault()
        return java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    // ---------------------------------------------------------------- posting

    private fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CH_REMIND, tr("Workout reminders"), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_REST, tr("Rest timer"), NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_RECAP, tr("Weekly recap"), NotificationManager.IMPORTANCE_LOW))
    }

    internal fun fire(ctx: Context, kind: String) {
        // The app may not be running: use the language the user picked.
        val lang = com.repwise.app.ui.theme.LanguagePrefs.get(ctx)
        com.repwise.app.engine.I18n.setLanguage(if (lang == "system") ctx.resources.configuration.locales[0].language else lang)
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val last = p.getLong("last_workout", 0L)
        val trainedToday = last > 0 && java.time.Instant.ofEpochMilli(last).atZone(zone).toLocalDate() == today
        val sameWeek = p.getLong("goal_week", 0L) == weekStart(System.currentTimeMillis())
        val done = if (sameWeek) p.getInt("goal_workouts", 0) else 0
        val target = p.getInt("goal_target", 3)

        val (id, channel, title, body) = when (kind) {
            "remind" -> {
                schedule(ctx) // line up the next training day
                if (trainedToday) return
                Quad(ID_REMIND, CH_REMIND, tr("Your workout is ready"),
                    if (done >= target) tr("You've hit your goal this week. Fancy a bonus session?")
                    else tr("Today's plan is set for how you've been lifting. {0} of {1} workouts done this week.", done, target))
            }
            "recap" -> {
                schedule(ctx)
                Quad(ID_RECAP, CH_RECAP, tr("Your week in Ironcue"),
                    if (done == 0) tr("No workouts logged this week. A short session on Monday gets you going again.")
                    else tr("{0} of {1} workouts and {2} sets this week. Open Progress to see the shape of your week and share it.", done, target, if (sameWeek) p.getInt("goal_sets", 0) else 0))
            }
            "plan" -> {
                schedule(ctx) // next Monday
                // The snapshot is only trusted if it was made for this Monday.
                val fresh = kotlin.math.abs(p.getLong("plan_for", 0L) - System.currentTimeMillis()) < 6 * 3_600_000L
                val rest = fresh && p.getBoolean("plan_rest", false)
                val weeks = p.getInt("plan_streak", 0)
                Quad(ID_PLAN, CH_RECAP, tr("Your week"),
                    (if (rest) tr("Last week was your rest week for this month, so your {0}-week streak is safe. ", weeks) else "") +
                        tr("{0} workouts this week. Open Ironcue to see your focus.", target))
            }
            "comeback" -> Quad(ID_COMEBACK, CH_REMIND, tr("Ready when you are"),
                tr("It's been {0} days. Your plan is ready, and even a short session keeps your progress going.", COMEBACK_DAYS))
            "pro" -> Quad(ID_PRO, CH_REMIND, p.getString("pro_title", null) ?: return, p.getString("pro_body", null) ?: return)
            "rest" -> Quad(ID_REST, CH_REST, tr("Rest's over"), tr("Time for your next set."))
            else -> return
        }
        if (!permitted(ctx)) return
        channels(ctx)
        val open = PendingIntent.getActivity(
            ctx, id, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFB82A43.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(if (kind == "rest") NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }

    private data class Quad(val id: Int, val channel: String, val title: String, val body: String)
}

class NotifyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIMEZONE_CHANGED ->
                Notifier.schedule(context)
            else -> Notifier.fire(context, intent.getStringExtra(Notifier.EXTRA_KIND) ?: return)
        }
    }
}
