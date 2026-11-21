package com.repwise.app.ui

import com.repwise.app.engine.tr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Focus

/**
 * One-tap kg | lb switch. Tapping anywhere on it flips the unit for the whole app.
 * [dark] = workout focus-mode colors.
 */
@Composable
fun UnitSwitch(useLbs: Boolean, onToggle: () -> Unit, dark: Boolean, modifier: Modifier = Modifier) {
    val track = if (dark) Focus.Control else Brand.Page
    val border = if (dark) Focus.Border else Brand.Line
    val thumb = if (dark) Focus.Accent else Brand.Blue
    val onThumb = if (dark) Focus.OnAccent else Color.White
    val idle = if (dark) Focus.Muted else Brand.Muted
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = track,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = useLbs, role = Role.Switch, onValueChange = { onToggle() })
            .semantics { contentDescription = if (useLbs) tr("Units: pounds. Tap for kilograms") else tr("Units: kilograms. Tap for pounds") },
    ) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(false to "kg", true to "lb").forEach { (isLb, label) ->
                val on = isLb == useLbs
                Box(
                    Modifier
                        .width(38.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .then(if (on) Modifier.padding(0.dp) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(shape = RoundedCornerShape(9.dp), color = if (on) thumb else Color.Transparent) {
                        Box(Modifier.width(38.dp).height(34.dp), contentAlignment = Alignment.Center) {
                            Text(label, color = if (on) onThumb else idle, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

/** "Step 2 of 4 · Health check" with a 4-segment progress bar, shown on every onboarding step. */
const val ONBOARDING_STEPS = 4

@Composable
fun StepHeader(step: Int, title: String, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val active = if (onDark) Color.White else Brand.Blue
    val idle = if (onDark) Color.White.copy(alpha = 0.35f) else Brand.Line
    val label = if (onDark) Color(0xFFDBE6FF) else Brand.Muted
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
            .semantics { contentDescription = tr("Step {0} of {1}: {2}", step, ONBOARDING_STEPS, title) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(tr("Step {0} of {1} · {2}", step, ONBOARDING_STEPS, title), color = label, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(ONBOARDING_STEPS) { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (i < step) active else idle),
                )
            }
        }
    }
}
