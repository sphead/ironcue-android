package com.repwise.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One tab in the floating bar. [shortcuts] show on a long press (label to action). */
class BarTab(
    val key: String,
    val label: String,
    val icon: ImageVector?,
    val selected: Boolean,
    val onClick: () -> Unit,
    val shortcuts: List<Pair<String, () -> Unit>> = emptyList(),
    val lift: Boolean = false,
    val initial: String? = null,
)

/** Tracks scrolling in the tabs: down makes the bar compact, up brings it back. */
class TabBarScroll : NestedScrollConnection {
    var compact by mutableStateOf(false)
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y < -6f) compact = true else if (available.y > 6f) compact = false
        return Offset.Zero
    }
}

/** Glow behind the main tabs: a soft accent light at the top of the page. */
fun Modifier.tabGlow(on: Boolean, accent: Color): Modifier =
    if (!on) this else background(Brush.radialGradient(listOf(accent.copy(alpha = 0.30f), Color.Transparent), center = Offset(300f, 0f), radius = 900f))

/** Floating pill tab bar: shrinks while scrolling, icons move when chosen, long press opens shortcuts. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingTabBar(tabs: List<BarTab>, compact: Boolean, card: Color, line: Color, accent: Color, muted: Color, selectedBg: Color) {
    val off = motionOff()
    val side by animateDpAsState(if (compact) 56.dp else 12.dp, if (off) tween(0) else spring(stiffness = 500f), label = "side")
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = side, end = side, bottom = 8.dp, top = 6.dp)) {
        // One drop behind the tabs: its front edge runs ahead and the back follows.
        val spots = remember { androidx.compose.runtime.mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
        val at = tabs.indexOfFirst { it.selected }
        val left = remember { Animatable(-1f) }; val right = remember { Animatable(-1f) }
        val goal = spots[at]
        LaunchedEffect(at, goal) {
            val g = goal ?: return@LaunchedEffect
            if (off || left.value < 0) { left.snapTo(g.left); right.snapTo(g.right); return@LaunchedEffect }
            val lead = tween<Float>(200, easing = FluidEase); val follow = spring<Float>(.78f, 260f); val ahead = g.left > left.value
            launch { left.animateTo(g.left, if (ahead) follow else lead) }; launch { right.animateTo(g.right, if (ahead) lead else follow) }
        }
        Row(
            Modifier.fillMaxWidth().background(card, RoundedCornerShape(32.dp)).border(1.dp, line, RoundedCornerShape(32.dp))
                .drawBehind { goal?.let { g -> if (left.value >= 0) { val o = 6.dp.toPx(); drawRoundRect(selectedBg, Offset(left.value + o, g.top + 5.dp.toPx()), androidx.compose.ui.geometry.Size((right.value - left.value).coerceAtLeast(0f), g.height), androidx.compose.ui.geometry.CornerRadius(24.dp.toPx())) } } }
                .padding(horizontal = 6.dp, vertical = 5.dp).then(if (off) Modifier else Modifier.animateContentSize()),
            horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, t ->
                var menu by remember { mutableStateOf(false) }
                val haptic = LocalHapticFeedback.current
                val c = if (t.selected) accent else muted
                Box(Modifier.onPlaced { c -> val p = c.positionInParent(); spots[i] = androidx.compose.ui.geometry.Rect(p, androidx.compose.ui.geometry.Size(c.size.width.toFloat(), c.size.height.toFloat())) }) {
                    Column(
                        Modifier.widthIn(min = 56.dp).clip(RoundedCornerShape(24.dp))
                            .combinedClickable(
                                role = Role.Tab,
                                onClick = t.onClick,
                                onLongClick = if (t.shortcuts.isEmpty()) null else { { haptic.performHapticFeedback(HapticFeedbackType.LongPress); menu = true } },
                            )
                            .semantics { if (t.shortcuts.isNotEmpty()) onLongClick(label = "Shortcuts") { menu = true; true } }
                            .padding(horizontal = 8.dp, vertical = if (compact) 8.dp else 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Chosen: the lifter lifts, the others give a small bounce.
                        val b = remember { Animatable(1f) }
                        LaunchedEffect(t.selected) { if (t.selected && !off) { b.snapTo(0.8f); b.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 600f)) } }
                        val mod = Modifier.size(24.dp).graphicsLayer {
                            if (t.lift) { translationY = (b.value - 1f) * 40f } else { scaleX = b.value; scaleY = b.value }
                        }
                        if (t.initial != null) {
                            Box(mod.border(2.dp, c, CircleShape), contentAlignment = Alignment.Center) {
                                Text(t.initial, color = c, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                            }
                        } else if (t.icon != null) {
                            Icon(t.icon, contentDescription = if (compact) t.label else null, tint = c, modifier = mod)
                        }
                        if (!compact) Text(t.label, color = c, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        t.shortcuts.forEach { (label, act) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; act() })
                        }
                    }
                }
            }
        }
    }
}
