package com.repwise.app.ui

import com.repwise.app.engine.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.repwise.app.data.ProfileEntity
import com.repwise.app.engine.Units
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import kotlin.math.roundToInt

/**
 * "Your details" (onboarding step 4, when [initial] is null) and "Training settings" (later).
 * Account, sign-in and legal items live on the Account screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    initial: ProfileEntity?,
    onSave: (ProfileEntity) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    suggestedName: String? = null,
) {
    val onboarding = initial == null
    var name by remember { mutableStateOf(initial?.displayName ?: suggestedName ?: "") }
    var goal by remember { mutableStateOf(initial?.goal ?: Goal.HYPERTROPHY) }
    var experience by remember { mutableStateOf(initial?.experience ?: Experience.BEGINNER) }
    var days by remember { mutableIntStateOf(initial?.daysPerWeek ?: 3) }
    var equipment by remember { mutableStateOf(initial?.equipment ?: Equipment.FULL_GYM) }
    var lbs by remember { mutableStateOf(initial?.useLbs ?: false) }
    var sex by remember { mutableStateOf(initial?.sex) }
    var age by remember { mutableStateOf(initial?.age?.toString() ?: "") }
    // Units.num shows kg in the app's current unit (the profile's); converted back to kg on save.
    var bodyweight by remember { mutableStateOf(initial?.bodyweightKg?.let { Units.num(it) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(if (onboarding) tr("Your details") else tr("Training settings")) },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) }
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        if (onboarding) StepHeader(step = 4, title = tr("Your details"), modifier = Modifier.padding(horizontal = 16.dp))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (onboarding) {
                Text(
                    (suggestedName?.substringBefore(' ')?.takeIf { it.isNotBlank() }?.let { tr("Hi {0}! ", it) } ?: "") +
                        tr("Last step. Tell your coach a little about you and your training so it can build today's workout."),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (onboarding) Section(tr("Your name")) { NameField(name) { name = it; error = null } }
            // Same cards as setup, so it looks familiar.
            Section(tr("Main goal")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Goal.STRENGTH to (tr("Stronger") to tr("Heavy, low reps")), Goal.HYPERTROPHY to (tr("Muscle") to tr("Moderate weights")),
                        Goal.ENDURANCE to (tr("Fit") to tr("Lighter, more reps"))).forEach { (g, t) ->
                        MiniCard(t.first, t.second, goal == g, Modifier.weight(1f)) { goal = g }
                    }
                }
            }
            Section(tr("Days a week")) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (2..6).forEach { d -> MiniCard("$d", null, days == d, Modifier.weight(1f)) { days = d } }
                }
                Text(
                    when {
                        days <= 3 -> tr("Full-body sessions")
                        days == 4 -> tr("Upper / lower split")
                        else -> tr("Push / pull / legs split")
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Section(tr("Where you train")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Equipment.FULL_GYM to (tr("Gym") to tr("Full equipment")), Equipment.DUMBBELLS to (tr("Home") to tr("Dumbbells")),
                        Equipment.BODYWEIGHT to (tr("No gear") to tr("Bodyweight"))).forEach { (e, t) ->
                        MiniCard(t.first, t.second, equipment == e, Modifier.weight(1f)) { equipment = e }
                    }
                }
            }
            Section(tr("Experience")) {
                Experience.entries.forEach { e -> ChoiceRow(experience == e, e.label, e.blurb) { experience = e } }
            }
            Section(tr("Weight units")) {
                UnitSwitch(useLbs = lbs, onToggle = {
                    bodyweight = convertWeightText(bodyweight, toLbs = !lbs)
                    lbs = !lbs
                }, dark = false)
            }
            if (!onboarding) Section(tr("Your name")) { NameField(name) { name = it; error = null } }
            Section(tr("About you (optional)")) {
                Text(
                    tr("Lets the coach suggest your first weights instead of asking you to guess. Stays on this phone."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("M" to "Male", "F" to "Female", null to "Skip").forEach { (v, label) ->
                        FilterChip(
                            selected = sex == v,
                            onClick = { sex = v },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 44.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = age,
                    onValueChange = { v -> if (v.length <= 2 && v.all { it.isDigit() }) age = v; error = null },
                    label = { Text(tr("Age")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bodyweight,
                    onValueChange = { v -> if (v.all { it.isDigit() || it == '.' || it == ',' }) bodyweight = v },
                    label = { Text(tr("Bodyweight")) },
                    suffix = { Text(if (lbs) "lb" else "kg") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Column(Modifier.padding(16.dp)) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp)) }
            Button(
                onClick = {
                    val ageValue = age.toIntOrNull()
                    when {
                        name.isBlank() -> error = tr("Please enter your name.")
                        age.isNotBlank() && (ageValue == null || ageValue !in 18..99) ->
                            error = tr("Ironcue is for adults 18 and over. Enter an age from 18 to 99, or leave it blank.")
                        else -> onSave(
                            ProfileEntity(
                                goal = goal,
                                experience = experience,
                                daysPerWeek = days,
                                equipment = equipment,
                                bodyweightKg = bodyweight.replace(',', '.').toDoubleOrNull()?.let { if (lbs) it * Units.KG_PER_LB else it },
                                sessionMinutes = initial?.sessionMinutes,
                                useLbs = lbs,
                                sex = sex,
                                age = ageValue,
                                displayName = name.trim(),
                                createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                            ),
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(if (onboarding) tr("Build my first plan") else tr("Save"), style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun ChoiceRow(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null)
            Column(Modifier.padding(start = 8.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}


@Composable
private fun NameField(name: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = { if (it.length <= 40) onChange(it.filter { c -> !c.isISOControl() }) },
        placeholder = { Text(tr("Alex")) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** A small selectable card (training settings): title, optional line, blue when picked. */
@Composable
private fun MiniCard(title: String, sub: String?, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) com.repwise.app.ui.theme.Brand.BlueSoft else com.repwise.app.ui.theme.Brand.Card,
        border = androidx.compose.foundation.BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) com.repwise.app.ui.theme.Brand.Blue else com.repwise.app.ui.theme.Brand.Line),
        modifier = modifier.heightIn(min = if (sub == null) 48.dp else 64.dp),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), horizontalAlignment = if (sub == null) androidx.compose.ui.Alignment.CenterHorizontally else androidx.compose.ui.Alignment.Start) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
            sub?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = com.repwise.app.ui.theme.Brand.Muted, maxLines = 2) }
        }
    }
}
