package com.repwise.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.repwise.app.engine.tr
import com.repwise.app.telemetry.Telemetry
import com.repwise.app.ui.theme.Brand

/** Asked once on the Today screen. Nothing is sent until the user says yes. */
@Composable
fun ShareUsageCard() {
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Help make Ironcue better?"), style = MaterialTheme.typography.titleSmall, color = Brand.BlueInk)
            Text(
                tr("Share anonymous usage numbers (which days you open the app and how many workouts you finish) and crash reports. Never your workouts, weights, body or health data, and never linked to your account. Change it any time in Account."),
                style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { Telemetry.setChoice(true) }) { Text(tr("Yes, share")) }
                TextButton(onClick = { Telemetry.setChoice(false) }) { Text(tr("No thanks")) }
            }
        }
    }
}

/** Account → App. */
@Composable
fun ShareUsageRow() {
    val choice by Telemetry.choice.collectAsState()
    ToggleRow(
        tr("Share usage and crash reports"),
        tr("Anonymous. Turning it off deletes what was sent."),
        choice == Telemetry.Choice.YES,
    ) { Telemetry.setChoice(it) }
}
