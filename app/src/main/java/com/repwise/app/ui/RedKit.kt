package com.repwise.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.repwise.app.ui.theme.Brand

/** Parts of the approved look (Dec 21) used on many screens. */

/** A soft red square with an icon. */
@Composable
fun IconTile(icon: ImageVector, size: Dp = 44.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = Brand.Link, modifier = Modifier.size(size * 0.5f))
    }
}

/** One choice in a list: icon, title, line, and a round tick. */
@Composable
fun ChoiceCard(icon: ImageVector, title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(20.dp), color = if (selected) Brand.BlueSoft else Brand.Card,
        border = BorderStroke(1.dp, if (selected) Brand.BlueBorder else Brand.Line),
        modifier = Modifier.fillMaxWidth().semantics { this.selected = selected; role = Role.RadioButton },
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(icon)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            if (selected) Box(Modifier.size(28.dp).clip(CircleShape).background(Brand.Blue), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            } else Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(2.dp, Brand.Muted.copy(alpha = 0.6f)), modifier = Modifier.size(28.dp)) {}
        }
    }
}

/** A row of short options in one capsule (days, Yes/No). */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T?, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { (v, label) ->
                val on = v == selected
                Surface(onClick = { onSelect(v) }, shape = RoundedCornerShape(12.dp), color = if (on) Brand.BlueSoft else Color.Transparent,
                    border = if (on) BorderStroke(1.dp, Brand.BlueBorder) else null,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { this.selected = on; role = Role.RadioButton }) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, fontWeight = FontWeight.Bold, color = if (on) Brand.BlueInk else Brand.Muted, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

/** Progress line for the setup questions. */
@Composable
fun StepLine(step: Int, of: Int, modifier: Modifier = Modifier) {
    Box(modifier.height(6.dp).clip(CircleShape).background(Brand.Line)) {
        Box(Modifier.fillMaxWidth(step.toFloat() / of).height(6.dp).clip(CircleShape).background(Brand.Blue))
    }
}
