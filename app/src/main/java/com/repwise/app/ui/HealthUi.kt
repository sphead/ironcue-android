package com.repwise.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import com.repwise.app.engine.tr
import com.repwise.app.health.HealthSync
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

/** Account → Health Connect: off by default; turning it on asks Health Connect for write access. */
@Composable
fun HealthConnectRows() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(HealthSync.enabled(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    val status = remember { HealthSync.status(context) }
    val ask = rememberLauncherForActivityResult(HealthSync.permissionContract()) { granted ->
        val ok = granted.containsAll(HealthSync.permissions)
        HealthSync.setEnabled(context, ok)
        on = ok
        message = if (ok) tr("Connected. New workouts and bodyweight entries will be saved to Health Connect.")
        else tr("Health Connect access wasn't allowed. You can try again any time.")
    }
    // If access was removed in Health Connect, show it as off.
    LaunchedEffect(Unit) { if (on && !HealthSync.granted(context)) { HealthSync.setEnabled(context, false); on = false } }

    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(tr("Save my workouts"), style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
            Text(tr("Strength workouts and bodyweight, to Health Connect"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        Switch(
            checked = on,
            enabled = status != HealthConnectClient.SDK_UNAVAILABLE,
            onCheckedChange = { want ->
                if (!want) { HealthSync.setEnabled(context, false); on = false; message = null }
                else if (status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED || !HealthSync.available(context)) {
                    runCatching { context.startActivity(HealthSync.installIntent(context)) }
                } else scope.launch {
                    if (HealthSync.granted(context)) { HealthSync.setEnabled(context, true); on = true } else ask.launch(HealthSync.permissions)
                }
            },
        )
    }
    when {
        status == HealthConnectClient.SDK_UNAVAILABLE ->
            Text(tr("Health Connect isn't available on this phone."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
        status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
            Text(tr("Install or update the Health Connect app first."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            OutlinedButton(onClick = { runCatching { context.startActivity(HealthSync.installIntent(context)) } }) { Text(tr("Get Health Connect")) }
        }
        message != null -> Text(message!!, style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
    }
}

/**
 * Account → Health: "Count runs and rides" and this week's runs and rides from Health Connect (time and distance
 * only; they count toward the crew goal).
 */
@Composable
fun CardioRows(vm: com.repwise.app.MainViewModel) {
    val context = LocalContext.current
    if (!HealthSync.available(context)) return
    var on by remember { mutableStateOf(HealthSync.cardioEnabled(context)) }
    var week by remember { mutableStateOf<List<HealthSync.Cardio>?>(null) }
    val ask = rememberLauncherForActivityResult(HealthSync.permissionContract()) { granted ->
        val ok = granted.containsAll(HealthSync.cardioPermissions.take(1))
        HealthSync.setCardioEnabled(context, ok)
        on = ok
        if (ok) vm.syncCardio(context)
    }
    LaunchedEffect(on) {
        week = if (on) {
            vm.syncCardio(context)
            val monday = java.time.LocalDate.now().with(java.time.DayOfWeek.MONDAY).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            HealthSync.readCardio(context, monday).sortedBy { it.startMs }
        } else null
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(tr("Count runs and rides"), style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
            Text(tr("They count toward your crew goal. Time and distance only."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        Switch(checked = on, onCheckedChange = { want ->
            if (!want) { HealthSync.setCardioEnabled(context, false); on = false }
            else ask.launch(HealthSync.cardioPermissions)
        })
    }
    val list = week
    if (on && list != null) {
        Text(tr("THIS WEEK FROM HEALTH"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
        if (list.isEmpty()) Text(tr("No runs or rides yet this week."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        list.forEach { c ->
            val day = java.time.Instant.ofEpochMilli(c.startMs).atZone(java.time.ZoneId.systemDefault()).dayOfWeek
                .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.forLanguageTag(com.repwise.app.engine.I18n.lang))
            val minutes = ((c.endMs - c.startMs) / 60_000).toInt()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (c.sport == "ride") tr("Ride") else tr("Run"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(
                    listOfNotNull(day, tr("{0} min", minutes), c.distanceKm?.let { com.repwise.app.engine.Units.distance(it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }
        }
    }
}
