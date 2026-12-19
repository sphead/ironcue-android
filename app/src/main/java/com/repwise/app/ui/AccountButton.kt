package com.repwise.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand

/** Your initial for the top-right button (set by RepWiseRoot from your profile). */
object AccountInitial {
    var letter by mutableStateOf("?")
    /** True while the live workout is on screen: it sets the status bar icons itself. */
    var workoutOwnsBars by mutableStateOf(false)
}

/** The same button at the top of every main screen: your initial, as on Home. Opens the You tab. */
@Composable
fun AccountButton(onClick: () -> Unit, @Suppress("UNUSED_PARAMETER") tint: Color = Brand.Ink) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = tr("You") }) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Brand.Blue), contentAlignment = Alignment.Center) {
            Text(AccountInitial.letter, color = Color.White, fontWeight = FontWeight.ExtraBold)
        }
    }
}


/** The bell on every main screen (approved Dec 19): unread count and what it opens, set by RepWiseRoot. */
object ActivityBell {
    var unseen by mutableStateOf(0)
    var signedIn by mutableStateOf(false)
    var open: () -> Unit = {}
}

/** The bell with a number badge, next to your avatar at the top of every main screen. */
@Composable
fun BellButton() {
    if (!ActivityBell.signedIn) return
    val n = ActivityBell.unseen
    IconButton(onClick = { ActivityBell.open() }, modifier = Modifier.semantics { contentDescription = if (n > 0) tr("Activity, {0} new", n) else tr("Activity") }) {
        androidx.compose.material3.BadgedBox(badge = {
            if (n > 0) androidx.compose.material3.Badge(containerColor = Brand.Blue, contentColor = Color.White) { Text(if (n > 9) "9+" else "$n") }
        }) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Notifications, contentDescription = null, tint = Brand.Ink) }
    }
}
