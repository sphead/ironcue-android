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
            Text(tr("Save to Health Connect"), style = MaterialTheme.typography.bodyLarge, color = Brand.Ink)
            Text(tr("Workouts and bodyweight, so other health apps can see them"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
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
