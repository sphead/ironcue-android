package com.repwise.app.ui

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Notifications
import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.repwise.app.engine.tr
import com.repwise.app.notify.Notifier
import com.repwise.app.notify.NotifySettings
import com.repwise.app.ui.theme.Brand
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/** Default reminder days for the number of training days the user picked. ISO numbers, Monday = 1. */
fun defaultReminderDays(daysPerWeek: Int?): Set<Int> = when (daysPerWeek) {
    1 -> setOf(3)
    2 -> setOf(1, 4)
    4 -> setOf(1, 2, 4, 5)
    5 -> setOf(1, 2, 3, 4, 5)
    6 -> setOf(1, 2, 3, 4, 5, 6)
    7 -> (1..7).toSet()
    else -> setOf(1, 3, 5)
}

/** Asks for Android 13+'s notification permission when needed, then runs `then(granted)`. */
@Composable
private fun rememberPermissionAsk(then: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { then(it) }
    return {
        if (Notifier.permitted(context)) then(true)
        else if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else then(true)
    }
}

private fun openAppNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** One-time Coach card: "Want a reminder on your training days?" */
@Composable
fun ReminderInviteCard(daysPerWeek: Int?, onDone: () -> Unit) {
    val context = LocalContext.current
    val ask = rememberPermissionAsk { granted ->
        Notifier.save(
            context,
            Notifier.settings(context).copy(
                reminders = granted, weeklyRecap = granted, comeback = granted,
                days = defaultReminderDays(daysPerWeek), asked = true,
            ),
        )
        onDone()
    }
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Want a nudge on training days?"), style = MaterialTheme.typography.titleSmall, color = Brand.BlueInk)
            Text(
                tr("I'll remind you at 6 pm on your training days, send a short recap on Sunday, and check in if you skip a few days. Change it any time in Account."),
                style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = ask) { Text(tr("Turn on")) }
                TextButton(onClick = {
                    Notifier.save(context, Notifier.settings(context).copy(asked = true))
                    onDone()
                }) { Text(tr("Not now")) }
            }
        }
    }
}

/** Account → Notifications. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun NotificationSettingsContent() {
    val context = LocalContext.current
    var s by remember { mutableStateOf(Notifier.settings(context)) }
    var permitted by remember { mutableStateOf(Notifier.permitted(context)) }
    fun update(n: NotifySettings) { s = n; Notifier.save(context, n) }
    var pending by remember { mutableStateOf<NotifySettings?>(null) }
    val ask = rememberPermissionAsk { granted ->
        permitted = granted
        pending?.let { update(if (granted) it else it.copy(reminders = false, weeklyRecap = false, comeback = false, weekPlan = false)) }
        pending = null
    }
    /** Turning something on asks for permission first (Android 13+). */
    fun enable(n: NotifySettings) { pending = n.copy(asked = true); ask() }

    if (!permitted && (s.reminders || s.weeklyRecap || s.comeback || s.restDone || s.weekPlan)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("Notifications are turned off for Ironcue on this phone."), style = MaterialTheme.typography.bodySmall, color = Brand.Down)
            OutlinedButton(onClick = { openAppNotificationSettings(context) }) { Text(tr("Open phone settings")) }
        }
        HorizontalDivider(color = Brand.Divider)
    }

    NotifyHead(tr("TRAINING"))
    NotifyCard {
    ToggleRow(tr("Training-day reminders"), tr("A nudge on the days you train"), s.reminders, androidx.compose.material.icons.Icons.Filled.Notifications) { on ->
        if (on) enable(s.copy(reminders = true)) else update(s.copy(reminders = false))
    }
    if (s.reminders) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { d ->
                    FilterChip(
                        selected = d in s.days,
                        onClick = { update(s.copy(days = if (d in s.days) s.days - d else s.days + d)) },
                        label = { Text(DayOfWeek.of(d).getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                    )
                }
            }
            val time = LocalTime.of(s.hour, s.minute).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
            OutlinedButton(onClick = {
                android.app.TimePickerDialog(context, { _, h, m -> update(s.copy(hour = h, minute = m)) }, s.hour, s.minute,
                    android.text.format.DateFormat.is24HourFormat(context)).show()
            }) { Text(tr("At {0}", time)) }
        }
    }
    HorizontalDivider(color = Brand.Divider)
    ToggleRow(tr("Weekly recap"), tr("Sunday evening: workouts, sets and how your week went"), s.weeklyRecap, androidx.compose.material.icons.Icons.Filled.CalendarMonth) { on ->
        if (on) enable(s.copy(weeklyRecap = true)) else update(s.copy(weeklyRecap = false))
    }
    HorizontalDivider(color = Brand.Divider)
    ToggleRow(tr("Monday plan"), tr("Monday morning: your workouts for the week, and your streak"), s.weekPlan, androidx.compose.material.icons.Icons.AutoMirrored.Filled.ViewList) { on ->
        if (on) enable(s.copy(weekPlan = true)) else update(s.copy(weekPlan = false))
    }
    HorizontalDivider(color = Brand.Divider)
    ToggleRow(tr("Check in after a break"), tr("If you haven't trained for {0} days", Notifier.COMEBACK_DAYS), s.comeback, androidx.compose.material.icons.Icons.Filled.Favorite) { on ->
        if (on) enable(s.copy(comeback = true)) else update(s.copy(comeback = false))
    }
    HorizontalDivider(color = Brand.Divider)
    ToggleRow(tr("Rest timer alert"), tr("When your rest ends and Ironcue is in the background"), s.restDone, androidx.compose.material.icons.Icons.Filled.Timer) { on ->
        if (on) enable(s.copy(restDone = true)) else update(s.copy(restDone = false))
    }
    }

    // Community: checked a few times a day by the phone itself (no push service).
    var c by remember { mutableStateOf(com.repwise.app.notify.CommunityCheck.settings(context)) }
    var pendingC by remember { mutableStateOf<com.repwise.app.notify.CommunityNotify?>(null) }
    val askC = rememberPermissionAsk { granted ->
        permitted = granted
        pendingC?.let { if (granted) { c = it; com.repwise.app.notify.CommunityCheck.save(context, it) } }
        pendingC = null
    }
    fun setC(n: com.repwise.app.notify.CommunityNotify, turningOn: Boolean) {
        if (turningOn && !permitted) { pendingC = n; askC() } else { c = n; com.repwise.app.notify.CommunityCheck.save(context, n) }
    }
    NotifyHead(tr("COMMUNITY"))
    Text(
        tr("Ironcue checks a few times a day, so these can arrive a few hours late. Never between 9 pm and 8 am."),
        style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
    NotifyCard {
    ToggleRow(tr("New followers"), tr("When someone follows you"), c.follows, androidx.compose.material.icons.Icons.Filled.PersonAdd) { setC(c.copy(follows = it), it) }
    ToggleRow(tr("Likes"), tr("Grouped: \"Maya and 4 others liked your Push day\""), c.likes, androidx.compose.material.icons.Icons.Filled.ThumbUp) { setC(c.copy(likes = it), it) }
    ToggleRow(tr("Challenges"), tr("Badges you earn and a nudge near the end of the month"), c.challenges, androidx.compose.material.icons.Icons.Filled.EmojiEvents) { setC(c.copy(challenges = it), it) }
    ToggleRow(tr("Posts from people you follow"), tr("Off by default: it can get busy"), c.posts, androidx.compose.material.icons.Icons.Filled.ChatBubble) { setC(c.copy(posts = it), it) }
    }
}

@Composable
internal fun ToggleRow(title: String, subtitle: String, checked: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Box(Modifier.padding(end = 14.dp)) { IconTile(icon) }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Brand.Ink, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
internal fun NotifyHead(t: String) = Text(t, style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp))

@Composable
internal fun NotifyCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp), color = Brand.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line)) { Column(Modifier.padding(vertical = 6.dp), content = content) }
