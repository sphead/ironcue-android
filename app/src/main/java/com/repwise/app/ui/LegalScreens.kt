package com.repwise.app.ui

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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

/** Step 0 on first launch (and again whenever the terms change): health & safety notice + terms + age. */
@Composable
fun ConsentScreen(onAccept: () -> Unit, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    var readSafety by remember { mutableStateOf(false) }
    var agreeTerms by remember { mutableStateOf(false) }
    var adult by remember { mutableStateOf(false) }
    var showDoc by remember { mutableStateOf<Pair<String, String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = onBack != null) { onBack?.invoke() }

    Column(modifier.fillMaxSize().background(Brand.Page)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StepHeader(step = 2, title = tr("Health and safety"))
            Text(tr("Before you start"), style = MaterialTheme.typography.headlineMedium)
            Text(tr("Please read this health and safety notice. It matters."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            LegalText.healthSafetySummary.forEach { (title, body) ->
                Surface(shape = RoundedCornerShape(14.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(body, style = MaterialTheme.typography.bodySmall, color = Brand.Ink)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { showDoc = tr("Terms of Use") to LegalText.terms }) {
                    Text(tr("Read the Terms of Use"), textDecoration = TextDecoration.Underline)
                }
                TextButton(onClick = { showDoc = tr("Privacy Policy") to LegalText.privacy }) {
                    Text(tr("Privacy Policy"), textDecoration = TextDecoration.Underline)
                }
            }
        }

        Surface(color = Brand.Card) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                CheckRow(readSafety, { readSafety = it; error = null }, tr("I've read the health and safety notice and understand that exercise carries risk."))
                CheckRow(agreeTerms, { agreeTerms = it; error = null }, tr("I agree to the Terms of Use and Privacy Policy."))
                CheckRow(adult, { adult = it; error = null }, tr("I am {0} or older.", LegalText.MIN_AGE))
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp)) }
                Button(
                    onClick = {
                        if (readSafety && agreeTerms && adult) onAccept()
                        else error = tr("Please tick all three boxes to continue.")
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 4.dp),
                ) { Text(tr("Agree and continue"), style = MaterialTheme.typography.titleMedium) }
                if (onBack != null) {
                    TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(tr("Back to sign-in")) }
                }
            }
        }
    }

    showDoc?.let { (title, body) -> LegalDocDialog(title, body) { showDoc = null } }
}

/** Step 3 of onboarding: a short pre-exercise health check. Only the outcome is stored, never the answers.
 *  With onCancel set it is the "Retake health check" screen from Account: no step header, Save + Cancel. */
@Composable
fun HealthCheckScreen(
    onDone: (clearanceAdvised: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
    lastClearanceAdvised: Boolean = false,
) {
    val updating = onCancel != null
    // Answers are never stored, but a last result of "no doctor needed" means every answer was No.
    val answers = remember {
        mutableStateListOf<Boolean?>().apply {
            repeat(LegalText.healthQuestions.size) { add(if (updating && !lastClearanceAdvised) false else null) }
        }
    }
    var acknowledged by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val anyYes = answers.any { it == true }

    Column(modifier.fillMaxSize().background(Brand.Page)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (updating) {
                TextButton(onClick = onCancel!!) { Text(tr("Cancel")) }
                Text(tr("Update your health check"), style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (lastClearanceAdvised) tr("Last time, RepWise recommended seeing a doctor. Answer again to update that.")
                    else tr("Your last answers were all No. Change only what's different now."),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                StepHeader(step = 3, title = tr("Health check"))
                Text(tr("Quick health check"), style = MaterialTheme.typography.headlineMedium)
            }
            Text(
                tr("Answer honestly. Your answers aren't saved or sent anywhere; RepWise only remembers whether it recommended seeing a doctor."),
                style = MaterialTheme.typography.bodySmall,
                color = Brand.Muted,
            )
            LegalText.healthQuestions.forEachIndexed { i, q ->
                Surface(shape = RoundedCornerShape(14.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(q, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YesNo(tr("No"), answers[i] == false) { answers[i] = false; error = null }
                            YesNo(tr("Yes"), answers[i] == true) { answers[i] = true; error = null }
                        }
                    }
                }
            }
            if (anyYes) {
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
        }
        Surface(color = Brand.Card) {
            Column(Modifier.padding(16.dp)) {
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp)) }
                Button(
                    onClick = {
                        when {
                            answers.any { it == null } -> error = tr("Please answer every question.")
                            anyYes && !acknowledged -> error = tr("Please confirm you'll talk to a doctor.")
                            else -> onDone(anyYes)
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
private fun YesNo(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Brand.Blue else Brand.Card,
        border = BorderStroke(1.dp, if (selected) Brand.Blue else Brand.Line),
        modifier = Modifier.heightIn(min = 44.dp),
    ) {
        Box(Modifier.padding(horizontal = 22.dp, vertical = 11.dp), contentAlignment = Alignment.Center) {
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
                    tr("Use safety arms, pins or a spotter on heavy barbell lifts. Weights in RepWise are suggestions; ") +
                        tr("you decide what's safe. RepWise is not medical advice."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Got it")) } },
    )
}
