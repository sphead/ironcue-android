package com.repwise.app.ui

import com.repwise.app.ui.theme.brandPage
import androidx.compose.material.icons.outlined.Language
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.repwise.app.R
import com.repwise.app.engine.tr
import com.repwise.app.legal.LegalText
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.launch

/** First launch: three short intro slides (once per install), then a minimal sign-in screen. */
@Composable
fun WelcomeScreen(
    message: String?,
    onGoogle: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    signingIn: Boolean = false,
) {
    // One screen: the message and sign-in together (no slides to swipe through).
    SignInPanel(message, onGoogle, onSkip, signingIn, modifier)
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SignInPanel(message: String?, onGoogle: () -> Unit, onSkip: () -> Unit, signingIn: Boolean, modifier: Modifier) {
    var legalDoc by remember { mutableStateOf<Pair<String, String>?>(null) }
    Box(Modifier.fillMaxSize().brandPage()) {
        BarbellPicture("low", Modifier.fillMaxWidth(1f).offset(y = 24.dp).graphicsLayer { scaleX = 1.22f; scaleY = 1.22f; translationX = -size.width * 0.02f })
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(0.28f to Brand.Page.copy(alpha = 0f), 0.52f to Brand.Page, 1f to Brand.Page),
            ),
        )
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.Bottom) {
            Spacer(Modifier.height(230.dp))
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.repwise.app.R.drawable.ic_logo_tile), contentDescription = "Ironcue", modifier = Modifier.fillMaxSize())
            }
            Text(tr("Keep your training safe"), style = MaterialTheme.typography.headlineLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                color = Brand.Ink, modifier = Modifier.padding(top = 14.dp))
            Text(tr("Sign in so you can back up your workouts and train with friends. It's optional."), style = MaterialTheme.typography.bodyLarge, color = Brand.Muted,
                modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
            message?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) }
            Button(
                onClick = onGoogle, enabled = !signingIn, shape = RoundedCornerShape(17.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF111216), disabledContainerColor = Color.White.copy(alpha = 0.7f), disabledContentColor = Color(0xFF111216)),
                border = BorderStroke(1.dp, Brand.Line), modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                GoogleMark()
                Spacer(Modifier.size(10.dp))
                Text(if (signingIn) tr("Signing in…") else tr("Continue with Google"), style = MaterialTheme.typography.titleMedium)
            }
            androidx.compose.material3.OutlinedButton(onClick = onSkip, shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Brand.Muted.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(56.dp)) {
                Text(tr("Continue without an account"), color = Brand.Ink, style = MaterialTheme.typography.titleMedium)
            }
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.Center) {
                Text(tr("By continuing you agree to the"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(vertical = 14.dp))
                TextButton(onClick = { legalDoc = tr("Terms of Use") to LegalText.terms }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(tr("Terms"), style = MaterialTheme.typography.bodySmall) }
                Text(tr("and"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(vertical = 14.dp))
                TextButton(onClick = { legalDoc = tr("Privacy Policy") to LegalText.privacy }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(tr("Privacy Policy"), style = MaterialTheme.typography.bodySmall) }
            }
        }
        Box(modifier.fillMaxWidth().padding(top = 8.dp, end = 18.dp), contentAlignment = Alignment.TopEnd) { LanguageButton() }
    }
    legalDoc?.let { (title, body) -> LegalDocDialog(title, body) { legalDoc = null } }
}

/** The app's language, changeable before signing in. Names stay in their own language so people can find theirs. */
@Composable
fun LanguageButton() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var open by remember { mutableStateOf(false) }
    val names = listOf("en" to "English", "fr" to "Français", "es" to "Español")
    Box {
        androidx.compose.material3.Surface(onClick = { open = true }, shape = CircleShape, color = Brand.Card.copy(alpha = 0.85f), border = BorderStroke(1.dp, Brand.Line)) {
            Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(androidx.compose.material.icons.Icons.Outlined.Language, contentDescription = tr("Language"), tint = Brand.Ink, modifier = Modifier.size(18.dp))
                Text(names.firstOrNull { it.first == com.repwise.app.engine.I18n.lang }?.second ?: "English", style = MaterialTheme.typography.labelLarge, color = Brand.Ink)
            }
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            names.forEach { (code, label) ->
                androidx.compose.material3.DropdownMenuItem(text = { Text(label) }, onClick = {
                    open = false
                    if (code != com.repwise.app.engine.I18n.lang) {
                        com.repwise.app.ui.theme.LanguagePrefs.set(context, code)
                        (context as? android.app.Activity)?.recreate()
                    }
                })
            }
        }
    }
}

/** Simple multi-colour "G" (not the official asset). */
@Composable
private fun GoogleMark() {
    Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        Text("G", color = Color(0xFF4285F4), style = MaterialTheme.typography.titleMedium)
    }
}
