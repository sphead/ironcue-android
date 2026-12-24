package com.repwise.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.repwise.app.data.ProfileEntity
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.ui.theme.Brand
import kotlin.math.roundToInt

/**
 * Onboarding step 3, one question per page: name → goal → experience → days & equipment → about you (optional).
 * "Training settings" later uses the single-page [ProfileScreen].
 */
@Composable
fun OnboardingDetails(suggestedName: String?, onSave: (ProfileEntity) -> Unit, modifier: Modifier = Modifier, firstPage: Int = 0) {
    val pages = 5
    var page by rememberSaveable { mutableIntStateOf(firstPage) }
    var name by rememberSaveable { mutableStateOf(suggestedName?.trim().orEmpty()) }
    var goal by rememberSaveable { mutableStateOf(Goal.HYPERTROPHY) }
    var experience by rememberSaveable { mutableStateOf(Experience.BEGINNER) }
    var days by rememberSaveable { mutableIntStateOf(3) }
    var equipment by rememberSaveable { mutableStateOf(Equipment.FULL_GYM) }
    var lbs by rememberSaveable { mutableStateOf(false) }
    var sex by rememberSaveable { mutableStateOf<String?>(null) }
    var age by rememberSaveable { mutableStateOf("") }
    var bodyweight by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = page > 0) { if (ready) ready = false else page--; error = null }

    // The last page: what twelve weeks of this makes. The answers are checked before it shows.
    var ready by rememberSaveable { mutableStateOf(false) }
    var hits by rememberSaveable { mutableIntStateOf(0) }
    val view = androidx.compose.ui.platform.LocalView.current
    fun hit() { hits++; view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) }

    fun save(ageValue: Int?) {
        onSave(
            ProfileEntity(
                goal = goal,
                experience = experience,
                daysPerWeek = days,
                equipment = equipment,
                bodyweightKg = bodyweight.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { if (lbs) it * Units.KG_PER_LB else it },
                sessionMinutes = null,
                useLbs = lbs,
                sex = sex,
                age = ageValue,
                displayName = name.trim(),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    fun finish() {
        val ageValue = age.toIntOrNull()
        if (age.isNotBlank() && (ageValue == null || ageValue !in 18..99)) {
            error = tr("Ironcue is for adults 18 and over. Enter an age from 18 to 99, or leave it blank.")
            return
        }
        ready = true
    }

    fun next() {
        error = null
        when {
            page == 0 && name.isBlank() -> error = tr("Please enter your name.")
            page < pages - 1 -> page++
            else -> finish()
        }
    }

    if (ready) {
        ThisIsYours(com.repwise.app.engine.IronPiece.of(goal), modifier) { save(age.toIntOrNull()) }
        return
    }
    Column(modifier.fillMaxSize().background(Brand.Page)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) {
                IconButton(onClick = { page--; error = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) }
            }
            StepHeader(step = 3, title = tr("Your details"), modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IronShow(
                when (page) { 0 -> IronAct.Rock; 1, 2 -> IronAct.Shape(com.repwise.app.engine.IronPiece.of(goal)); else -> IronAct.Bar(days) },
                172.dp, Modifier.fillMaxWidth().height(150.dp), strikes = hits,
            )
            Text(tr("Question {0} of {1}", page + 1, pages), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
            when (page) {
                0 -> {
                    Title(tr("What should your coach call you?"))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it; error = null },
                        placeholder = { Text(tr("Alex")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                1 -> {
                    Title(tr("What's your main goal?"))
                    Goal.entries.forEach { g -> OptionCard(goal == g, g.label, g.blurb) { if (goal != g) { goal = g; hit() } } }
                }
                2 -> {
                    Title(tr("How long have you been lifting?"))
                    Experience.entries.forEach { e -> OptionCard(experience == e, e.label, e.blurb) { experience = e } }
                }
                3 -> {
                    Title(tr("How do you train?"))
                    Text(tr("Training days per week: {0}", days), style = MaterialTheme.typography.titleMedium)
                    Slider(value = days.toFloat(), onValueChange = { days = it.roundToInt() }, valueRange = 2f..6f, steps = 3)
                    Text(
                        when {
                            days <= 3 -> tr("Full-body sessions")
                            days == 4 -> tr("Upper / lower split")
                            else -> tr("Push / pull / legs split")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Brand.Muted,
                    )
                    Text(tr("One plate on each side for every training day."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    Text(tr("Equipment"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                    Equipment.entries.forEach { e -> OptionCard(equipment == e, e.label, e.blurb) { equipment = e } }
                }
                else -> {
                    Title(tr("About you"))
                    Text(
                        tr("Optional. Lets the coach suggest your first weights instead of asking you to guess. Stays on this phone."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Brand.Muted,
                    )
                    Text(tr("Sex"), style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("M" to tr("Male"), "F" to tr("Female"), null to tr("Skip")).forEach { (v, label) ->
                            Pill(label, sex == v, Modifier.weight(1f)) { sex = v }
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = bodyweight,
                            onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' || it == ',' }) bodyweight = v },
                            label = { Text(tr("Bodyweight")) },
                            suffix = { Text(if (lbs) "lb" else "kg") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        UnitSwitch(useLbs = lbs, onToggle = {
                            bodyweight = convertWeightText(bodyweight, toLbs = !lbs)
                            lbs = !lbs
                        }, dark = false)
                    }
                    Text(tr("kg or lb is used everywhere in the app. You can change it later."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
            }
        }
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) }
            Button(
                onClick = { next() },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(if (page == pages - 1) tr("Build my first plan") else tr("Continue"), style = MaterialTheme.typography.titleMedium) }
            if (page == pages - 1) {
                TextButton(onClick = { sex = null; age = ""; bodyweight = ""; finish() }) { Text(tr("Skip this step")) }
            }
        }
    }
}

/** "In 12 weeks, this is yours": the piece your goal makes, with one last hit, glowing red hot. */
@Composable
internal fun ThisIsYours(piece: com.repwise.app.engine.IronPiece, modifier: Modifier, onStart: () -> Unit) {
    var busy by androidx.compose.runtime.remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(Brand.Page).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IronShow(IronAct.Hot(piece), 330.dp, Modifier.fillMaxWidth().padding(vertical = 24.dp).height(360.dp))
        Text(tr("In 12 weeks, this is yours"), style = MaterialTheme.typography.headlineLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold, color = Brand.Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(tr("Every workout shapes your iron. Finish your plan and it goes on your shelf."), style = MaterialTheme.typography.bodyLarge, color = Brand.Muted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 22.dp))
        Button(onClick = { if (!busy) { busy = true; onStart() } }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(tr("Start shaping it"), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Keeps a typed weight meaning the same thing when the unit flips (80 kg ↔ 176.4 lb). Blank or invalid text is left alone. */
internal fun convertWeightText(text: String, toLbs: Boolean): String {
    val v = text.replace(',', '.').toDoubleOrNull() ?: return text
    val out = if (toLbs) v / Units.KG_PER_LB else v * Units.KG_PER_LB
    return ((out * 10).roundToInt() / 10.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, color = Brand.Ink, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
private fun OptionCard(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Brand.BlueSoft else Brand.Card,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Brand.Blue else Brand.Line),
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (selected) Brand.BlueInk else Brand.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Brand.Blue else Brand.Card,
        border = BorderStroke(1.dp, if (selected) Brand.Blue else Brand.Line),
        modifier = modifier.heightIn(min = 48.dp).selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) androidx.compose.ui.graphics.Color.White else Brand.Ink)
        }
    }
}
