package com.repwise.app.ui

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.draw.drawBehind
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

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

/** Text that stays on one line: long words (French, Spanish) get a little smaller instead of breaking. */
@Composable
fun OneLine(text: String, style: androidx.compose.ui.text.TextStyle, color: Color, modifier: Modifier = Modifier) {
    var k by androidx.compose.runtime.remember(text) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    Text(text, modifier, color = color, style = style.copy(fontSize = style.fontSize * k), maxLines = 1, softWrap = false, onTextLayout = { if (it.hasVisualOverflow && k > .62f) k -= .06f })
}

/** The red mark behind the chosen option: it stretches over to the next one like a drop. */
@Composable
private fun Modifier.slidingMark(count: Int, at: Int): Modifier {
    val still = motionOff()
    val left = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(at.toFloat()) }
    val right = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(at.toFloat()) }
    androidx.compose.runtime.LaunchedEffect(at) {
        val to = at.toFloat()
        if (still || at < 0 || left.value < 0) { left.snapTo(to); right.snapTo(to); return@LaunchedEffect }
        val lead = androidx.compose.animation.core.tween<Float>(200, easing = FluidEase); val follow = androidx.compose.animation.core.spring<Float>(.75f, 260f)
        val ahead = to > left.value
        launch { left.animateTo(to, if (ahead) follow else lead) }; launch { right.animateTo(to, if (ahead) lead else follow) }
    }
    val fill = Brand.BlueSoft; val line = Brand.BlueBorder
    return drawBehind {
        if (left.value < -.5f || count < 1) return@drawBehind
        val gap = 4.dp.toPx(); val w = (size.width - gap * (count - 1)) / count
        val x = left.value * (w + gap); val e = right.value * (w + gap) + w; val r = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
        drawRoundRect(fill, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size((e - x).coerceAtLeast(0f), size.height), r)
        drawRoundRect(line, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Size((e - x).coerceAtLeast(0f), size.height), r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    }
}

/** A row of short options in one capsule (days, Yes/No). */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T?, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp).slidingMark(options.size, options.indexOfFirst { it.first == selected }), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { (v, label) ->
                val on = v == selected
                Surface(onClick = { onSelect(v) }, shape = RoundedCornerShape(12.dp), color = Color.Transparent,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { this.selected = on; role = Role.RadioButton }) {
                    Box(contentAlignment = Alignment.Center) {
                        val ink = if (on) Brand.BlueInk else Brand.Muted
                        // One long word shrinks a little; it's never cut in two.
                        if (' ' in label.trim()) Text(label, fontWeight = FontWeight.Bold, color = ink, style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        else OneLine(label, MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), ink)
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

/** One row in a card: icon tile, title, line, and what's at the end (an arrow by default). */
@Composable
fun CardRow(icon: ImageVector, title: String, sub: String?, onClick: () -> Unit, end: @Composable () -> Unit = { RowArrow() }) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).heightIn(min = 64.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconTile(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (!sub.isNullOrBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        end()
    }
}

@Composable
fun RowArrow() = Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Muted)

/** A titled card holding rows, with a thin line between them. */
@Composable
fun RowGroup(title: String?, vararg rows: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Text(title, style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold)
        Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                rows.forEachIndexed { i, r -> if (i > 0) androidx.compose.material3.HorizontalDivider(color = Brand.Divider); r() }
            }
        }
    }
}

/** A plain card in the approved shape. */
@Composable
fun RedCard(modifier: Modifier = Modifier, hot: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    Surface(shape = RoundedCornerShape(20.dp), color = if (hot) Brand.BlueSoft else Brand.Card, contentColor = Brand.Ink, border = BorderStroke(1.dp, if (hot) Brand.BlueBorder else Brand.Line), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
