package com.repwise.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.repwise.app.engine.tr
import com.repwise.app.health.HealthSync
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.numberStyle
import java.time.LocalDate
import java.time.format.TextStyle
import kotlinx.coroutines.launch

/** Pictures for checking the look. Never set in the app. */
internal var sampleSteps: List<Long>? = null

private fun loc() = java.util.Locale(com.repwise.app.engine.I18n.lang)
private fun stepCount(n: Long) = "%,d".format(loc(), n)
private fun stepsOf(n: Long) = if (n == 1L) tr("1 step today") else tr("{0} steps today", stepCount(n))

/** One line in "This week": today's steps. Only when "Show my steps" is on. Same as iOS StepsViews.swift. */
@Composable
internal fun StepsLine() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var days by remember { mutableStateOf(sampleSteps) }
    var open by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { scope.launch { days = sampleSteps ?: HealthSync.readSteps(context) } }
    val d = days ?: return
    HorizontalDivider(color = Brand.Line)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = true }.heightIn(min = 44.dp).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.AutoMirrored.Filled.DirectionsWalk, null, tint = Brand.Link, modifier = Modifier.size(22.dp))
        Text(stepsOf(d.last()), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        RowArrow()
    }
    if (open) StepsPage(d, { open = false }) { HealthSync.setStepsEnabled(context, false); days = null; open = false }
}

/** Today's steps and the last 7 days. Tap a bar for that day. */
@Composable
internal fun StepsPage(days: List<Long>, onBack: () -> Unit, onOff: () -> Unit) = FullPage(tr("Steps"), onBack) {
    var at by remember { mutableIntStateOf(days.lastIndex) }
    val today = LocalDate.now()
    fun day(i: Int) = today.minusDays((days.lastIndex - i).toLong()).dayOfWeek
    val top = maxOf(1L, days.max())
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stepCount(days[at]), style = numberStyle(76))
        Text(if (at == days.lastIndex) tr("steps today") else tr("steps on {0}", day(at).getDisplayName(TextStyle.FULL, loc())), style = MaterialTheme.typography.bodyLarge, color = Brand.Muted)
    }
    RedCard {
        Row { Text(tr("Last 7 days"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Small(tr("{0} a day", stepCount(days.sum() / days.size))) }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            days.forEachIndexed { i, n ->
                val on = i == at; val label = day(i).getDisplayName(TextStyle.FULL, loc()) + ", " + tr("{0} steps", stepCount(n))
                Column(
                    Modifier.weight(1f).height(204.dp).clip(RoundedCornerShape(12.dp)).clickable { at = i }.clearAndSetSemantics { contentDescription = label; selected = on; onClick { at = i; true } },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
                ) {
                    Box(Modifier.width(26.dp).height((12 + 150f * n / top).dp).clip(RoundedCornerShape(9.dp)).background(if (on) Brand.Blue else Brand.BlueBorder))
                    Text(day(i).getDisplayName(TextStyle.NARROW, loc()), Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.labelLarge, color = if (on) Brand.Link else Brand.Muted)
                }
            }
        }
    }
    Small(tr("Read from Health Connect. Your steps stay on this phone."), Modifier.fillMaxWidth(), center = true)
    TextButton(onClick = onOff, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(tr("Turn steps off"), color = Brand.Link, fontWeight = FontWeight.Bold) }
}
