package com.repwise.app.ui

import com.repwise.app.engine.tr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.repwise.app.legal.LegalText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.numberStyle

/** First-launch screen: what Ironcue does, then sign in with Google or continue without an account. */
@Composable
fun WelcomeScreen(
    message: String?,
    onGoogle: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var legalDoc by remember { mutableStateOf<Pair<String, String>?>(null) }
    Column(modifier.fillMaxSize().background(Brand.Page)) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brand.Blue)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StepHeader(step = 1, title = tr("Sign in"), onDark = true)
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Color.White),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Brand.Blue, modifier = Modifier.size(34.dp)) }
            Text(tr("Ironcue"), color = Color.White, style = MaterialTheme.typography.headlineLarge)
            Text(
                tr("A coach in your pocket that sets every weight, rep and rest for you, and adapts to how you actually lift."),
                color = Color(0xFFDBE6FF),
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        Column(
            Modifier
                .weight(1f)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Point(tr("Tells you exactly what to lift today, and why"))
            Point(tr("Adjusts to tiredness, busy gyms and short on time"))
            Point(tr("Tracks your progress and predicts your next milestone"))
        }

        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (message != null) {
                Text(message, color = Brand.Down, style = MaterialTheme.typography.bodySmall)
            }
            run {
                Button(
                    onClick = onGoogle,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Card, contentColor = Brand.Ink),
                    border = BorderStroke(1.dp, Brand.Line),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    GoogleMark()
                    Spacer(Modifier.size(10.dp))
                    Text(tr("Continue with Google"), style = MaterialTheme.typography.titleMedium)
                }
            }
            OutlinedButton(
                onClick = onSkip,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Brand.Line),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(tr("Continue without an account"), style = MaterialTheme.typography.titleMedium, color = Brand.Ink)
            }
            Text(
                tr("Sign in to link your workouts to your Google account, ready for backup and sync. Without an account, everything stays on this phone."),
                style = MaterialTheme.typography.bodySmall,
                color = Brand.Muted,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("By continuing you agree to the"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                TextButton(onClick = { legalDoc = tr("Terms of Use") to LegalText.terms }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(tr("Terms"), style = MaterialTheme.typography.bodySmall)
                }
                Text("and", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                TextButton(onClick = { legalDoc = tr("Privacy Policy") to LegalText.privacy }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(tr("Privacy Policy"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    legalDoc?.let { (title, body) -> LegalDocDialog(title, body) { legalDoc = null } }
}

@Composable
private fun Point(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(Brand.BlueSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = Brand.Blue, modifier = Modifier.size(18.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Simple multi-colour "G" (not the official asset). */
@Composable
private fun GoogleMark() {
    Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        Text("G", color = Color(0xFF4285F4), style = MaterialTheme.typography.titleMedium)
    }
}
