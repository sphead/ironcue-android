package com.repwise.app.ui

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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

private data class Slide(val icon: ImageVector, val title: String, val body: String)

@Composable
private fun IntroSlides(modifier: Modifier, onDone: () -> Unit) {
    val slides = listOf(
        Slide(Icons.Filled.FitnessCenter, tr("Your coach suggests every weight"), tr("Ironcue suggests what to lift today, how many reps, and how long to rest. And why.")),
        Slide(Icons.Filled.Tune, tr("Adapts to your day"), tr("Tired, short on time or the gym is packed? Today's workout adjusts, and your progress keeps going.")),
        Slide(Icons.Filled.Groups, tr("Train together, see progress"), tr("Link up with your training partner, share a weekly goal, and watch your strength climb.")),
    )
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == slides.lastIndex

    Column(modifier.fillMaxSize().background(Brand.Blue)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDone) { Text(tr("Skip"), color = Color.White) }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i ->
            val s = slides[i]
            Column(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(120.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(s.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(60.dp))
                }
                Text(s.title, color = Color.White, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(s.body, color = Color(0xFFDBE6FF), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.Center) {
            repeat(slides.size) { i ->
                val on = i == pager.currentPage
                Box(
                    Modifier.padding(horizontal = 4.dp).height(8.dp).width(if (on) 22.dp else 8.dp)
                        .clip(CircleShape).background(if (on) Color.White else Color.White.copy(alpha = 0.4f)),
                )
            }
        }
        Button(
            onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Brand.Blue),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).height(56.dp),
        ) { Text(if (last) tr("Get started") else tr("Next"), style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun SignInPanel(message: String?, onGoogle: () -> Unit, onSkip: () -> Unit, signingIn: Boolean, modifier: Modifier) {
    var legalDoc by remember { mutableStateOf<Pair<String, String>?>(null) }
    Column(
        modifier.fillMaxSize().background(Brand.Page).padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Rising bars: getting stronger, one workout at a time.
            Row(Modifier.height(130.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                listOf(40 to 0xFF1E3A8A, 58 to 0xFF1E40AF, 72 to 0xFF2563EB, 96 to 0xFF3B82F6, 124 to 0xFF6EA8FF).forEach { (h, c) ->
                    Box(Modifier.width(22.dp).height(h.dp).clip(RoundedCornerShape(6.dp)).background(Color(c)))
                }
            }
            Text(
                tr("A coach that picks your weights"),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                color = Brand.Ink,
                textAlign = TextAlign.Center,
            )
            Text(
                tr("Log your sets. Ironcue tells you what to lift next time, so you keep getting stronger."),
                style = MaterialTheme.typography.bodyLarge,
                color = Brand.Muted,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            message?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth()) }
            Button(
                onClick = onGoogle,
                enabled = !signingIn,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Card, contentColor = Brand.Ink),
                border = BorderStroke(1.dp, Brand.Line),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                GoogleMark()
                Spacer(Modifier.size(10.dp))
                Text(if (signingIn) tr("Signing in…") else tr("Continue with Google"), style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(tr("Continue without an account"), color = Brand.Link, style = MaterialTheme.typography.titleSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("By continuing you agree to the"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                TextButton(onClick = { legalDoc = tr("Terms of Use") to LegalText.terms }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(tr("Terms"), style = MaterialTheme.typography.bodySmall)
                }
                Text(tr("and"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                TextButton(onClick = { legalDoc = tr("Privacy Policy") to LegalText.privacy }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(tr("Privacy Policy"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    legalDoc?.let { (title, body) -> LegalDocDialog(title, body) { legalDoc = null } }
}

/** Simple multi-colour "G" (not the official asset). */
@Composable
private fun GoogleMark() {
    Box(Modifier.size(24.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
        Text("G", color = Color(0xFF4285F4), style = MaterialTheme.typography.titleMedium)
    }
}
