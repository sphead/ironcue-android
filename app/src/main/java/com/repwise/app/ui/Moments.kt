package com.repwise.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.repwise.app.engine.Achievements
import com.repwise.app.engine.EarnedBadge
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

/** A big plate that spins in, and again when you tap it. */
@Composable
fun SpinPlate(tier: Int, text: String, size: Dp, ring: Float? = null) {
    val still = motionOff()
    val turn = remember { Animatable(if (still) 0f else -720f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val ease = CubicBezierEasing(0.1f, 0.7f, 0.2f, 1f)
    LaunchedEffect(Unit) { turn.animateTo(0f, tween(1400, easing = ease)) }
    val plate = @Composable {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.graphicsLayer { rotationZ = turn.value }) { HexMedal("", tier, true, size) }
            Text(text, style = com.repwise.app.ui.theme.numberStyle((size.value * (if (text.length <= 2) 0.27f else if (text.length == 3) 0.2f else 0.15f)).toInt()), color = Color.White)
        }
    }
    Box(Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = tr("Spin")) {
        if (!still) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); scope.launch { turn.snapTo(-720f); turn.animateTo(0f, tween(1400, easing = ease)) } }
    }, contentAlignment = Alignment.Center) { if (ring != null) Ring(ring, size * 1.14f, width = 12.dp) { plate() } else plate() }
}

/** A full page for something you earned: the plate, what it is, and what to do with it. */
@Composable
fun Moment(plate: @Composable () -> Unit, label: String, labelColor: Color = Brand.Link, title: String, sub: String?, onDismiss: () -> Unit, extra: (@Composable () -> Unit)? = null, buttons: @Composable ColumnScope.() -> Unit) =
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Page {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 24.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                    plate()
                    Spacer(Modifier.height(8.dp))
                    Label(label, labelColor)
                    Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
                    if (sub != null) Small(sub, center = true)
                    extra?.invoke()
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
            }
        }
    }

/** One badge: its plate, how it was earned, and where it sits in its row (earned and still to come). */
@Composable
fun BadgeDialog(b: EarnedBadge, onShare: () -> Unit, earned: Set<String> = emptySet(), onDismiss: () -> Unit) {
    val family = remember(b.def.kind) { Achievements.all.filter { it.kind == b.def.kind } }
    val at = family.indexOf(b.def)
    val next = family.getOrNull(at + 1)?.takeIf { it.id !in earned }
    Moment(
        plate = { SpinPlate(b.def.tier, b.def.medal(), 230.dp) }, label = tr("Badge"), title = b.def.title(),
        sub = b.def.description() + "\n" + tr("Earned {0}", java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(b.earnedAt))), onDismiss = onDismiss,
        extra = {
            if (family.size > 1) {
                val from = (at - 2).coerceIn(0, maxOf(0, family.size - 5))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    family.drop(from).take(5).forEach { d -> Box(Modifier.semantics { contentDescription = d.title() }) { HexMedal(d.medal(), d.tier, d.id in earned || family.indexOf(d) <= at, 54.dp) } }
                }
                if (next != null) Small(tr("Next: {0}", next.title()))
            }
        },
    ) { BigButton(tr("Share"), onClick = onShare); LineButton(tr("Close"), onClick = onDismiss) }
}

/** A new level: the plate with your number and the ring to the next one. */
@Composable
fun LevelUpDialog(level: Int, part: Float, sub: String, onShare: (() -> Unit)?, onDismiss: () -> Unit) =
    Moment(plate = { SpinPlate(3, "$level", 210.dp, ring = part.coerceIn(0.03f, 1f)) }, label = tr("Level up"), title = tr("Level {0}", level), sub = sub, onDismiss = onDismiss) {
        if (onShare != null) BigButton(tr("Share"), onClick = onShare)
        BigButton(tr("Continue"), quiet = onShare != null, onClick = onDismiss)
    }
