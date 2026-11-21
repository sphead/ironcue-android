package com.repwise.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.repwise.app.auth.Account
import com.repwise.app.data.ProfileEntity
import com.repwise.app.legal.LegalText
import com.repwise.app.ui.theme.Brand
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    profile: ProfileEntity,
    account: Account?,
    useLbs: Boolean,
    authMessage: String?,
    onBack: () -> Unit,
    onTrainingSettings: () -> Unit,
    onToggleUnits: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onRetakeHealthCheck: () -> Unit,
    onDeleteAll: () -> Unit,
    onOpenPro: () -> Unit = {},
    onExportCsv: ((String) -> Unit) -> Unit = {},
) {
    val context = LocalContext.current
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val saveCsv = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            onExportCsv { csv ->
                exportMessage = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
                    "Saved. Open it in Sheets, Excel or Numbers."
                }.getOrElse { "Couldn't save the file. Try another folder." }
            }
        }
    }
    var legalDoc by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showSafety by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val name = profile.displayName?.takeIf { it.isNotBlank() } ?: account?.name ?: "Lifter"
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = { Text("Account") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---- identity
            Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(Brand.Blue), contentAlignment = Alignment.Center) {
                        Text(name.first().uppercase(), color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    }
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            account?.email ?: "Not signed in · data on this phone only",
                            style = MaterialTheme.typography.bodySmall,
                            color = Brand.Muted,
                        )
                        Text(
                            buildString {
                                append(if (account != null) "Signed in with Google" else "Local account")
                                profile.createdAt?.let { append(" · Member since ${memberSince(it)}") }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Brand.Blue,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            authMessage?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }

            Group("Training") {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Weight units", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    UnitSwitch(useLbs = useLbs, onToggle = onToggleUnits, dark = false)
                }
                HorizontalDivider(color = Brand.Divider)
                NavRow("Training settings", "Goal, experience, days, equipment, about you", onTrainingSettings)
                HorizontalDivider(color = Brand.Divider)
                NavRow("RepWise Pro", "Programs, goals, ask the coach, forecasts", onOpenPro)
            }

            Group("Your data") {
                NavRow("Export my workouts (CSV)", "Every set you've logged, for Sheets or Excel", {
                    saveCsv.launch("repwise-workouts-${java.time.LocalDate.now()}.csv")
                })
                exportMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Up, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            }

            Group("Sign-in") {
                if (account != null) {
                    NavRow("Sign out", "Your workouts stay on this phone", { confirmSignOut = true })
                } else {
                    NavRow("Sign in with Google", "Link your workouts to your Google account", onSignIn)
                }
            }

            Group("Safety and legal") {
                NavRow("When to stop", "Warning signs during exercise", { showSafety = true })
                HorizontalDivider(color = Brand.Divider)
                NavRow("Retake health check", "Update your answers if your health has changed", onRetakeHealthCheck)
                HorizontalDivider(color = Brand.Divider)
                NavRow("Terms of Use", null, { legalDoc = "Terms of Use" to LegalText.terms })
                HorizontalDivider(color = Brand.Divider)
                NavRow("Privacy Policy", null, { legalDoc = "Privacy Policy" to LegalText.privacy })
            }

            Group("Danger zone") {
                NavRow(
                    "Delete account and all data",
                    "Permanently erases everything RepWise stores and signs you out",
                    { confirmDelete = true },
                    danger = true,
                )
            }

            Text(
                "RepWise $version · Not medical advice",
                style = MaterialTheme.typography.labelSmall,
                color = Brand.Muted,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }

    legalDoc?.let { (title, body) -> LegalDocDialog(title, body) { legalDoc = null } }
    if (showSafety) SafetyDialog { showSafety = false }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("Your workouts stay on this phone. You'll go back to the sign-in screen.") },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete your account and all data?") },
            text = {
                Text(
                    "This permanently deletes your profile, workouts and feedback from this phone, " +
                        "removes your consents and signs you out. It can't be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDeleteAll() }) {
                    Text("Delete everything", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

private fun memberSince(ts: Long): String =
    DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ts))

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(start = 4.dp))
        Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
            Column { content() }
        }
    }
}

@Composable
private fun NavRow(title: String, subtitle: String?, onClick: () -> Unit, danger: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (danger) Brand.Down else Brand.Ink)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Brand.Muted)
    }
}
