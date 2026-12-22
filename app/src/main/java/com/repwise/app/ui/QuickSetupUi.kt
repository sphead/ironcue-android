package com.repwise.app.ui

import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.Icons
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repwise.app.engine.tr
import com.repwise.app.legal.LegalText
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.ui.theme.Brand

/** The three answers that matter for the first workout; everything else starts with a sensible default. */
data class QuickAnswers(val goal: Goal, val daysPerWeek: Int, val equipment: Equipment, val experience: Experience)

/**
 * First launch after the terms: three short questions, then the first workout. The health check is the
 * last question on screen 3 (one yes/no; "yes" asks to see a doctor first). Only the outcome is kept.
 */
@Composable
fun QuickSetup(onDone: (QuickAnswers, clearanceAdvised: Boolean) -> Unit, modifier: Modifier = Modifier) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var goal by rememberSaveable { mutableStateOf<Goal?>(null) }
    var days by rememberSaveable { mutableIntStateOf(3) }
    var equipment by rememberSaveable { mutableStateOf<Equipment?>(null) }
    var experience by rememberSaveable { mutableStateOf<Experience?>(null) }
    var health by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var understood by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = page > 0) { page--; error = null }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 18.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (page > 0) androidx.compose.material3.IconButton(onClick = { page--; error = null }) {
                androidx.compose.material3.Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back"), tint = Brand.Ink)
            } else Box(Modifier.size(12.dp))
            StepLine(page + 1, 3, Modifier.weight(1f))
            Text(tr("{0} of 3", page + 1), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (page) {
                0 -> {
                    Title(tr("What's your main goal?"), tr("The coach plans around it. You can change it any time."))
                    ChoiceCard(Icons.Outlined.FitnessCenter, tr("Get stronger"), tr("Heavier lifts, lower reps"), goal == Goal.STRENGTH) { goal = Goal.STRENGTH; error = null }
                    ChoiceCard(Icons.Outlined.Bolt, tr("Build muscle"), tr("More volume, moderate weights"), goal == Goal.HYPERTROPHY) { goal = Goal.HYPERTROPHY; error = null }
                    ChoiceCard(Icons.Outlined.FavoriteBorder, tr("Get fit and healthy"), tr("Lighter weights, more reps, a bit of everything"), goal == Goal.ENDURANCE) { goal = Goal.ENDURANCE; error = null }
                }
                1 -> {
                    Title(tr("How often, and where?"), tr("Pick what fits a normal week."))
                    Text(tr("DAYS A WEEK"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                    Segments((2..6).map { it to "$it" }, days) { days = it }
                    Text(tr("WHERE YOU TRAIN"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                    ChoiceCard(Icons.Outlined.FitnessCenter, tr("At a gym"), tr("Barbells, dumbbells, machines, cables"), equipment == Equipment.FULL_GYM) { equipment = Equipment.FULL_GYM; error = null }
                    ChoiceCard(Icons.Outlined.Home, tr("At home with dumbbells"), tr("Adjustable dumbbells and a bench helps"), equipment == Equipment.DUMBBELLS) { equipment = Equipment.DUMBBELLS; error = null }
                    ChoiceCard(Icons.Outlined.Accessibility, tr("At home, no equipment"), tr("Bodyweight; a pull-up bar helps"), equipment == Equipment.BODYWEIGHT) { equipment = Equipment.BODYWEIGHT; error = null }
                }
                else -> {
                    Title(tr("Have you lifted before?"), tr("So the first weights are about right."))
                    ChoiceCard(Icons.Outlined.StarBorder, tr("New to it"), tr("Less than a year, or a long break"), experience == Experience.BEGINNER) { experience = Experience.BEGINNER; error = null }
                    ChoiceCard(Icons.AutoMirrored.Outlined.TrendingUp, tr("Some experience"), tr("1 to 3 years"), experience == Experience.INTERMEDIATE) { experience = Experience.INTERMEDIATE; error = null }
                    ChoiceCard(Icons.Outlined.EmojiEvents, tr("Experienced"), tr("3+ years of steady training"), experience == Experience.ADVANCED) { experience = Experience.ADVANCED; error = null }
                    Text(tr("ONE SAFETY QUESTION"), style = MaterialTheme.typography.labelMedium, color = Brand.Muted, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                    Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Does any of this apply to you?"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            LegalText.healthSigns.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
                            Segments(listOf(false to tr("No"), true to tr("Yes")), health) { health = it; error = null }
                            if (health == true) {
                                Surface(shape = RoundedCornerShape(12.dp), color = Brand.PainBg) {
                                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Surface(shape = androidx.compose.foundation.shape.CircleShape, color = Color.Transparent, border = BorderStroke(5.dp, Color(0xFFFFB454)), modifier = Modifier.align(Alignment.CenterHorizontally).size(84.dp)) {
                                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = Brand.Link, modifier = Modifier.size(36.dp)) }
                                        }
                                        Text(tr("Please talk to a doctor first"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Brand.PainInk, modifier = Modifier.align(Alignment.CenterHorizontally))
                                        Text(tr("Based on your answers, get medical clearance before starting a strength program or training hard. ") +
                                            tr("Show your doctor what you plan to do. Until then, keep effort light and stop if you feel unwell."), color = Brand.PainInk, style = MaterialTheme.typography.bodySmall)
                                        CheckRow(understood, { understood = it; error = null }, tr("I understand and will talk to a doctor before training hard."))
                                    }
                                }
                            }
                            Text(tr("Your answer isn't saved or sent anywhere; Ironcue only remembers whether it recommended seeing a doctor."),
                                style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                        }
                    }
                }
            }
            error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp)) }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Button(
                onClick = {
                    when (page) {
                        0 -> if (goal == null) error = tr("Pick one to continue.") else page = 1
                        1 -> if (equipment == null) error = tr("Pick where you train.") else page = 2
                        else -> when {
                            experience == null -> error = tr("Pick one to continue.")
                            health == null -> error = tr("Please answer the safety question.")
                            health == true && !understood -> error = tr("Please confirm you'll talk to a doctor.")
                            else -> onDone(QuickAnswers(goal!!, days.coerceIn(2, 6), equipment!!, experience!!), health == true)
                        }
                    }
                },
                shape = RoundedCornerShape(17.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(if (page < 2) tr("Continue") else tr("See my first workout"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold) }
            if (page == 0) Text(tr("Next: days per week, then experience. Then your first workout."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun Title(title: String, sub: String) {
    Column(Modifier.padding(start = 4.dp, bottom = 6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text(sub, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
    }
}
