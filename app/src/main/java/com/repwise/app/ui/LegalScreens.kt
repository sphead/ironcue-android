package com.repwise.app.ui

import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.FavoriteBorder
import com.repwise.app.engine.tr

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.repwise.app.legal.LegalText
import com.repwise.app.ui.theme.Brand

/** The health and safety notice, the Terms and the Privacy Policy in one small box that scrolls on its own. */
@Composable
fun LegalScrollBox(modifier: Modifier = Modifier, showSafety: Boolean = true) {
    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line), modifier = modifier) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showSafety) {
                Text(tr("Health and safety"), style = MaterialTheme.typography.titleSmall)
                LegalText.healthSafetySummary.forEach { (title, body) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.labelLarge)
                        Text(body, style = MaterialTheme.typography.bodySmall, color = Brand.Ink)
                    }
                }
            }
            Text(tr("Terms of Use"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
            Text(LegalText.terms, style = MaterialTheme.typography.bodySmall, color = Brand.Ink)
            Text(tr("Privacy Policy"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
            Text(LegalText.privacy, style = MaterialTheme.typography.bodySmall, color = Brand.Ink)
        }
    }
}

/** First launch: three things to know, one tick (with the full texts one tap away) and one button. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ConsentScreen(onAccept: () -> Unit, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    var agree by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hits by remember { mutableStateOf(0) }
    val view = androidx.compose.ui.platform.LocalView.current
    var doc by remember { mutableStateOf<Pair<String, String>?>(null) }
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    val safety = { doc = tr("Health and safety") to LegalText.healthSafetySummary.joinToString("\n\n") { (t, b) -> t + "\n" + b } }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        IronShow(IronAct.Rock, 172.dp, Modifier.fillMaxWidth().height(150.dp), strikes = hits)
        Text(tr("Before you start"), style = MaterialTheme.typography.headlineMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
        Text(tr("Three things, then you're in."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
        Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                ConsentRow(Icons.Outlined.FavoriteBorder, tr("Not medical advice"), tr("Suggestions are estimates. You decide what to lift. Lifting has real risks: stop if something feels wrong."), safety)
                HorizontalDivider(color = Brand.Divider)
                ConsentRow(Icons.Outlined.Lock, tr("Your workouts are private"), tr("No ads. We only back them up if you sign in and say yes."), null)
                HorizontalDivider(color = Brand.Divider)
                ConsentRow(Icons.Outlined.Person, tr("For people {0} and over", LegalText.MIN_AGE), null, null)
            }
        }
        Surface(shape = RoundedCornerShape(20.dp), color = if (agree) Brand.BlueSoft else Brand.Card, border = BorderStroke(1.dp, if (agree) Brand.BlueBorder else Brand.Line)) {
            Column(Modifier.padding(8.dp)) {
                CheckRow(agree, { agree = it; error = null; if (it) { hits++; view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) } },
                    tr("I've read the health and safety notice, I agree to the Terms of Use and Privacy Policy, and I am {0} or older.", LegalText.MIN_AGE))
                androidx.compose.foundation.layout.FlowRow(Modifier.padding(start = 4.dp)) {
                    TextButton(onClick = safety) { Text(tr("Health and safety")) }
                    TextButton(onClick = { doc = tr("Terms of Use") to LegalText.terms }) { Text(tr("Terms of Use")) }
                    TextButton(onClick = { doc = tr("Privacy Policy") to LegalText.privacy }) { Text(tr("Privacy Policy")) }
                }
            }
        }
        error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp)) }
        Button(
            onClick = { if (agree) onAccept() else error = tr("Please tick the box to continue.") },
            shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(tr("Agree and continue"), style = MaterialTheme.typography.titleMedium) }
        if (onBack != null) OutlinedButton(onClick = onBack, shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(tr("Back to sign-in"), color = Brand.Ink, style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("Saved with your account if you sign in, so you're asked again only when the terms change."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    doc?.let { (t, b) -> LegalDocDialog(t, b) { doc = null } }
}

@Composable
private fun ConsentRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String?, onClick: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconTile(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
        }
    }
}

/** The terms changed after you accepted an earlier version: accept here, on the main screen. */
@Composable
fun TermsUpdateDialog(onAccept: () -> Unit, onManageData: () -> Unit) {
    var agree by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(tr("We updated our terms")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Please read the new Terms of Use and Privacy Policy. Your workouts and settings stay as they are."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                LegalScrollBox(Modifier.fillMaxWidth().heightIn(max = 300.dp), showSafety = false)
                CheckRow(agree, { agree = it }, tr("I agree to the updated Terms of Use and Privacy Policy."))
            }
        },
        confirmButton = { Button(onClick = onAccept, enabled = agree) { Text(tr("Accept")) } },
        dismissButton = { TextButton(onClick = onManageData) { Text(tr("Export or delete my data")) } },
    )
}

/** Step 2 of onboarding: a one-question pre-exercise health check. Only the outcome is stored, never the answer.
 *  With onCancel set it is the "Update health check" screen from Account: no step header, Save + Cancel. */
@Composable
fun HealthCheckScreen(
    onDone: (clearanceAdvised: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
    lastClearanceAdvised: Boolean = false,
) {
    val updating = onCancel != null
    var applies by remember { mutableStateOf<Boolean?>(if (updating) lastClearanceAdvised else null) }
    var acknowledged by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxSize().background(Brand.Page)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (updating) {
                TextButton(onClick = onCancel!!) { Text(tr("Cancel")) }
            } else {
                StepHeader(step = 2, title = tr("Health check"))
            }
            Text(tr("Does any of this apply to you?"), style = MaterialTheme.typography.headlineMedium)
            Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegalText.healthSigns.forEach { sign ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("•", style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                            Text(sign, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YesNo(tr("No, none of these"), applies == false, Modifier.weight(1f)) { applies = false; error = null }
                YesNo(tr("Yes, at least one"), applies == true, Modifier.weight(1f)) { applies = true; error = null }
            }
            if (applies == true) {
                Surface(shape = RoundedCornerShape(14.dp), color = Brand.PainBg) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = Brand.PainInk)
                            Text(tr("Please talk to a doctor first"), style = MaterialTheme.typography.titleSmall, color = Brand.PainInk)
                        }
                        Text(
                            tr("Based on your answers, get medical clearance before starting a strength program or training hard. ") +
                                tr("Show your doctor what you plan to do. Until then, keep effort light and stop if you feel unwell."),
                            style = MaterialTheme.typography.bodySmall,
                            color = Brand.PainInk,
                        )
                        CheckRow(acknowledged, { acknowledged = it; error = null }, tr("I understand and will talk to a doctor before training hard."))
                    }
                }
            }
            Text(
                tr("Your answer isn't saved or sent anywhere; Ironcue only remembers whether it recommended seeing a doctor."),
                style = MaterialTheme.typography.bodySmall,
                color = Brand.Muted,
            )
        }
        Surface(color = Brand.Card) {
            Column(Modifier.padding(16.dp)) {
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp)) }
                Button(
                    onClick = {
                        when {
                            applies == null -> error = tr("Please choose Yes or No.")
                            applies == true && !acknowledged -> error = tr("Please confirm you'll talk to a doctor.")
                            else -> onDone(applies == true)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text(if (updating) tr("Save") else tr("Continue"), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

@Composable
private fun YesNo(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Brand.Blue else Brand.Card,
        border = BorderStroke(1.dp, if (selected) Brand.Blue else Brand.Line),
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) Color.White else Brand.Ink, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun CheckRow(checked: Boolean, onChange: (Boolean) -> Unit, label: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

/** Full legal document in a scrollable dialog. */
@Composable
fun LegalDocDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Box(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text(body, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } },
    )
}

/** "When to stop" panel, reachable from every workout. */
@Composable
fun SafetyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(28.dp)) },
        title = { Text(tr("When to stop")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(LegalText.STOP_SIGNS, style = MaterialTheme.typography.bodyMedium)
                Text(
                    tr("Use safety arms, pins or a spotter on heavy barbell lifts. Weights in Ironcue are suggestions; ") +
                        tr("you decide what's safe. Ironcue is not medical advice."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Got it")) } },
    )
}
