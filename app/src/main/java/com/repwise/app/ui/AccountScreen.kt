package com.repwise.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Check
import com.repwise.app.engine.tr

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(
    profile: ProfileEntity,
    account: Account?,
    useLbs: Boolean,
    authMessage: String?,
    onBack: () -> Unit,
    onTrainingSettings: () -> Unit,
    onPlateCalculator: () -> Unit = {},
    onPartner: () -> Unit = {},
    onToggleUnits: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    backup: com.repwise.app.sync.BackupStatus? = null,
    onBackupEnabled: (Boolean) -> Unit = {},
    onBackupNow: () -> Unit = {},
    onRetakeHealthCheck: () -> Unit,
    onDeleteAll: () -> Unit,
    onOpenPro: () -> Unit = {},
    onInvite: () -> Unit = {},
    /** Founding-member spots left, shown while this account can still get one. */
    founderSpotsLeft: Int? = null,
    onExportCsv: ((String) -> Unit) -> Unit = {},
    /** Runs and rides from Health Connect (needs the view model). */
    cardio: (@Composable () -> Unit)? = null,
    onImportCsv: () -> Unit = {},
    /** "Restore workouts from my posts" (signed in only). */
    postRestore: (@Composable () -> Unit)? = null,
    // Testing tools: only passed in test builds (BuildConfig.TEST_TOOLS).
    testTools: Boolean = false,
    hasSampleWorkouts: Boolean = false,
    onAddSampleWorkouts: ((Int) -> Unit) -> Unit = {},
    onRemoveSampleWorkouts: () -> Unit = {},
    pro: Boolean = false,
    onSetPro: (Boolean) -> Unit = {},
    section: AccountSection = AccountSection.ALL,
) {
    val all = section == AccountSection.ALL
    val context = LocalContext.current
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val saveCsv = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            onExportCsv { csv ->
                exportMessage = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }
                    tr("Saved. Open it in Sheets, Excel or Numbers.")
                }.getOrElse { tr("Couldn't save the file. Try another folder.") }
            }
        }
    }
    var legalDoc by remember { mutableStateOf<Pair<String, String>?>(null) }
    var sampleMessage by remember { mutableStateOf<String?>(null) }
    var showSafety by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val name = profile.displayName?.takeIf { it.isNotBlank() } ?: account?.name ?: tr("Lifter")
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = { Text(section.title()) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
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
            if (all || section == AccountSection.ACCOUNT) Surface(shape = RoundedCornerShape(18.dp), color = Brand.Card, border = BorderStroke(1.dp, Brand.Line)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(Brand.Blue), contentAlignment = Alignment.Center) {
                        Text(name.first().uppercase(), color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    }
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            account?.email ?: tr("Not signed in · data on this phone only"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Brand.Muted,
                        )
                        Text(
                            buildString {
                                append(if (account != null) tr("Signed in with Google") else tr("Local account"))
                                profile.createdAt?.let { append(tr(" · Member since {0}", memberSince(it))) }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Brand.Blue,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            authMessage?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }

            if (section == AccountSection.PRO) Group(tr("Your plan")) {
                NavRow(if (pro) tr("Ironcue Pro is on") else tr("Ironcue Pro"), tr("Plans, what's included, manage or restore"), onOpenPro)
            }
            if (all) Group(tr("Training")) {
                NavRow(tr("Training settings"), tr("Goal, experience, days, equipment, about you"), onTrainingSettings)
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("Plate calculator"), tr("Your bar and plates"), onPlateCalculator)
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("Ironcue Pro"), tr("Programs, training blocks, goals, ask the coach, forecasts"), onOpenPro)
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("Invite friends"),
                    founderSpotsLeft?.let { tr("Founding members: {0} of {1} spots left", it, 100) } ?: tr("Earn Pro when friends train with Ironcue; they get 2 weeks"), if (account != null) onInvite else onSignIn)
            }

            if (all || section == AccountSection.LOOK) Group(if (all) tr("App") else tr("Look and units")) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(tr("Weight units"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    UnitSwitch(useLbs = useLbs, onToggle = onToggleUnits, dark = false)
                }
                HorizontalDivider(color = Brand.Divider)
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Appearance"), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val themes = listOf(
                            com.repwise.app.ui.theme.AppTheme.SYSTEM to tr("Follow phone"),
                            com.repwise.app.ui.theme.AppTheme.LIGHT to tr("Light"),
                            com.repwise.app.ui.theme.AppTheme.DARK to tr("Dark"),
                        )
                        themes.forEach { (t, label) ->
                            FilterChip(
                                selected = com.repwise.app.ui.theme.ThemePrefs.current == t,
                                onClick = { com.repwise.app.ui.theme.ThemePrefs.set(context, t) },
                                label = { Text(label) },
                            )
                        }
                    }
                    // ---- workout screen: follow the look above, or always dark (easier under bright gym lights)
                    Text(tr("Workout screen"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to tr("Match phone"), true to tr("Always dark")).forEach { (dark, label) ->
                            FilterChip(
                                selected = com.repwise.app.ui.theme.WorkoutPrefs.alwaysDark == dark,
                                onClick = { com.repwise.app.ui.theme.WorkoutPrefs.setAlwaysDark(context, dark) },
                                label = { Text(label) },
                            )
                        }
                    }
                    Text(tr("Dark can be easier to read under bright gym lights."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(tr("How-to pictures for new exercises"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(
                            checked = com.repwise.app.ui.theme.WorkoutPrefs.howToCards,
                            onCheckedChange = { com.repwise.app.ui.theme.WorkoutPrefs.setHowToCards(context, it) },
                        )
                    }
                    // ---- colour
                    Text(tr("Colour"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        com.repwise.app.ui.theme.AccentColor.entries.forEach { c ->
                            val on = com.repwise.app.ui.theme.AccentPrefs.current == c
                            androidx.compose.material3.Surface(
                                onClick = { com.repwise.app.ui.theme.AccentPrefs.set(context, c) },
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = androidx.compose.ui.graphics.Color(c.main),
                                border = if (on) androidx.compose.foundation.BorderStroke(3.dp, Brand.Ink) else null,
                                modifier = Modifier.size(44.dp).semantics {
                                    contentDescription = c.label
                                    selected = on
                                },
                            ) {
                                if (on) Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White)
                                }
                            }
                        }
                    }
                    // ---- app icon
                    Text(tr("App icon"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    var icon by remember { mutableStateOf(com.repwise.app.ui.theme.AppIcons.current(context)) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        com.repwise.app.ui.theme.AppIcons.Icon.entries.forEach { ic ->
                            val on = icon == ic
                            Column(
                                Modifier.clip(RoundedCornerShape(14.dp))
                                    .clickable(onClickLabel = ic.label) { com.repwise.app.ui.theme.AppIcons.set(context, ic); icon = ic }
                                    .semantics { selected = on }
                                    .padding(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                androidx.compose.foundation.Image(
                                    painter = androidx.compose.ui.res.painterResource(ic.preview),
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                                        .then(if (on) Modifier.border(3.dp, Brand.Blue, RoundedCornerShape(14.dp)) else Modifier),
                                )
                                Text(ic.label, style = MaterialTheme.typography.labelSmall, color = if (on) Brand.Blue else Brand.Muted, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    Text(tr("Your home screen may take a moment to show the new icon."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                HorizontalDivider(color = Brand.Divider)
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Language"), style = MaterialTheme.typography.bodyLarge)
                    val current = remember { com.repwise.app.ui.theme.LanguagePrefs.get(context) }
                    // Language names stay in their own language so people can always find theirs.
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("system" to tr("Follow phone"), "en" to "English", "fr" to "Français", "es" to "Español").forEach { (code, label) ->
                            FilterChip(
                                selected = current == code,
                                onClick = {
                                    if (code != current) {
                                        com.repwise.app.ui.theme.LanguagePrefs.set(context, code)
                                        (context as? android.app.Activity)?.recreate()   // rebuilds every screen in the new language
                                    }
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                if (all) {
                    HorizontalDivider(color = Brand.Divider)
                    NotificationSettingsContent()
                }
            }
            if (all || section == AccountSection.DATA) Group(tr("Health and sharing")) {
                HealthConnectRows()
                cardio?.invoke()
                HorizontalDivider(color = Brand.Divider)
                ShareUsageRow()
            }

            if (all || section == AccountSection.PRO) Group(tr("Backup")) {
                if (account == null) {
                    NavRow(tr("Sign in to back up"), tr("Keep your workouts safe if you lose or change your phone"), onSignIn)
                } else {
                    val b = backup ?: com.repwise.app.sync.BackupStatus(enabled = false)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Back up automatically"), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                when {
                                    !b.enabled -> tr("Off. Your workouts are only on this phone.")
                                    b.running -> tr("Backing up…")
                                    b.problem != null -> b.problem
                                    b.lastSyncAt != null -> tr("Backed up {0}", backupTime(b.lastSyncAt))
                                    else -> tr("Your workouts will be backed up to your account.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (b.enabled && b.problem != null && !b.running) Brand.Down else Brand.Muted,
                            )
                        }
                        Switch(checked = b.enabled, onCheckedChange = onBackupEnabled)
                    }
                    if (b.enabled) {
                        HorizontalDivider(color = Brand.Divider)
                        NavRow(tr("Back up now"), tr("Also brings in workouts from your other phones"), { if (!b.running) onBackupNow() })
                    }
                    if (b.restoredWorkouts > 0) {
                        Text(
                            tr("Restored {0} workouts from your backup.", b.restoredWorkouts),
                            style = MaterialTheme.typography.bodySmall,
                            color = Brand.Up,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            if (all || section == AccountSection.DATA) Group(tr("Export and import")) {
                NavRow(tr("Export my workouts (CSV)"), tr("Every set you've logged, for Sheets or Excel"), {
                    saveCsv.launch("ironcue-workouts-${java.time.LocalDate.now()}.csv")
                })
                exportMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Up, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("Import workouts (CSV)"), tr("From another app's export, or an Ironcue export"), onImportCsv)
                if (account != null && postRestore != null) {
                    HorizontalDivider(color = Brand.Divider)
                    postRestore()
                }
            }
            if (section == AccountSection.DATA) Group(tr("Health check")) {
                NavRow(tr("Retake health check"), tr("Update your answers if your health has changed"), onRetakeHealthCheck)
            }
            if (all || section == AccountSection.ACCOUNT) Group(tr("Session")) {
                if (account != null) NavRow(tr("Sign out"), tr("Your workouts stay on this phone"), { confirmSignOut = true })
                else NavRow(tr("Sign in"), tr("Back up your workouts and use Community"), onSignIn)
            }

            if (all || section == AccountSection.HELP) Group(tr("Help, safety and legal")) {
                val ctx = LocalContext.current
                NavRow(tr("Help and FAQ"), "ironcue.app/support", {
                    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://ironcue.app/support/"))) }
                })
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("Email support"), com.repwise.app.legal.LegalText.CONTACT, {
                    runCatching {
                        ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:" + com.repwise.app.legal.LegalText.CONTACT))
                            .putExtra(android.content.Intent.EXTRA_SUBJECT, "Ironcue $version"))
                    }
                })
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("When to stop"), tr("Warning signs during exercise"), { showSafety = true })
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("Retake health check"), tr("Update your answers if your health has changed"), onRetakeHealthCheck)
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("Terms of Use"), null, { legalDoc = tr("Terms of Use") to LegalText.terms })
                HorizontalDivider(color = Brand.Divider)
                NavRow(tr("Privacy Policy"), null, { legalDoc = tr("Privacy Policy") to LegalText.privacy })
            }

            if (testTools && (all || section == AccountSection.ACCOUNT)) {
                Group(tr("Testing")) {
                    NavRow(
                        if (hasSampleWorkouts) tr("Replace sample workouts") else tr("Add sample workouts"),
                        tr("8 weeks of past sessions to try the charts, records and forecasts"),
                        { onAddSampleWorkouts { n -> sampleMessage = tr("Added {0} sample workouts over the last 8 weeks. See Progress and History.", n) } },
                    )
                    if (hasSampleWorkouts) {
                        HorizontalDivider(color = Brand.Divider)
                        NavRow(tr("Remove sample workouts"), tr("Your own workouts are kept"), {
                            onRemoveSampleWorkouts(); sampleMessage = tr("Sample workouts removed.")
                        })
                    }
                    sampleMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Up, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    HorizontalDivider(color = Brand.Divider)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Pro (testing)"), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = pro, onCheckedChange = onSetPro)
                    }
                    Text(
                        tr("Only in test builds; hidden in the store version. Logging your own workouts works as usual."),
                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            if (all || section == AccountSection.ACCOUNT) Group(tr("Danger zone")) {
                NavRow(
                    tr("Delete account and all data"),
                    tr("Permanently erases everything Ironcue stores and signs you out"),
                    { confirmDelete = true },
                    danger = true,
                )
            }

            if (all || section == AccountSection.HELP) Text(
                tr("Ironcue {0} · Not medical advice", version),
                style = MaterialTheme.typography.labelSmall,
                color = Brand.Muted,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
            // Required by the RepDB Free Tier License: a visible link in the app's credits.
            if (all || section == AccountSection.HELP) TextButton(
                onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://repdb.co"))) } },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) { Text(tr("Exercise data by RepDB (repdb.co)"), style = MaterialTheme.typography.labelSmall, color = Brand.Link) }
            // Required by the BodyParts3D licence (CC BY 4.0): the 3D muscle outlines come from it.
            if (all || section == AccountSection.HELP) TextButton(
                onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://dbarchive.biosciencedbc.jp/en/bodyparts3d/lic.html"))) } },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) { Text("3D muscles: BodyParts3D, © The Database Center for Life Science, licensed under CC Attribution 4.0 International", style = MaterialTheme.typography.labelSmall, color = Brand.Link) }
        }
    }

    legalDoc?.let { (title, body) -> LegalDocDialog(title, body) { legalDoc = null } }
    if (showSafety) SafetyDialog { showSafety = false }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(tr("Sign out?")) },
            text = { Text(tr("Your workouts stay on this phone. You'll go back to the sign-in screen.")) },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text(tr("Sign out")) } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(tr("Cancel")) } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Delete your account and all data?")) },
            text = {
                Text(
                    tr("This permanently deletes your profile, workouts and feedback from this phone, ") +
                        tr("removes your consents and signs you out. It can't be undone.") +
                        (if (account != null) "\n\n" + tr("Your Ironcue account (your name and email on our server) is deleted too.") else ""),
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDeleteAll() }) {
                    Text(tr("Delete everything"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel")) } },
        )
    }
}

private fun backupTime(ts: Long): String {
    val mins = (System.currentTimeMillis() - ts) / 60_000
    return when {
        mins < 1 -> tr("just now")
        mins < 60 -> tr("{0} min ago", mins)
        mins < 24 * 60 -> tr("{0} h ago", mins / 60)
        else -> DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()))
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


/** Which part of settings a page shows (each row on You opens one); ALL is the old single page. */
enum class AccountSection { ALL, LOOK, PRO, DATA, HELP, ACCOUNT;
    fun title(): String = when (this) {
        ALL -> tr("Settings"); LOOK -> tr("Look and units"); PRO -> tr("Pro and backup"); DATA -> tr("Your data")
        HELP -> tr("Help and legal"); ACCOUNT -> tr("Account")
    }
    companion object { fun of(s: String?): AccountSection = entries.firstOrNull { it.name.equals(s, ignoreCase = true) } ?: ALL }
}

/**
 * TEMPORARY (testing only): remove before the production release, with PostRestore and its strings.
 * "Restore from my posts": brings back workouts you posted that are no longer in your history
 * (for example after reinstalling before they were backed up). Shows what it found and asks first.
 */
@Composable
fun PostRestoreRow(vm: com.repwise.app.MainViewModel) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<List<com.repwise.app.engine.PostRestore.PostWorkout>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    NavRow(
        tr("Restore workouts from my posts"),
        if (loading) tr("Looking…") else tr("Adds workouts you posted that aren't in your history"),
        {
            if (!loading) scope.launch {
                loading = true
                val (list, err) = vm.postsMissingFromHistory()
                loading = false
                when {
                    err != null -> message = err
                    list.isEmpty() -> message = tr("All your posted workouts are already in your history.")
                    else -> found = list
                }
            }
        },
    )
    if (found.isNotEmpty()) {
        val fmt = java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
        AlertDialog(
            onDismissRequest = { found = emptyList() },
            title = { Text(tr("Add {0} workouts to your history?", found.size)) },
            text = {
                Text(
                    found.joinToString("\n") {
                        java.time.Instant.ofEpochMilli(it.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().format(fmt) + " · " + it.title
                    } + "\n\n" + tr("Each comes back with the right exercises and number of sets. Every set uses that exercise's best set from the post, so totals may be a little higher than what you lifted."),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val list = found
                    found = emptyList()
                    vm.restoreFromPosts(list) { n -> message = tr("Added {0} workouts to your history.", n) }
                }) { Text(tr("Add {0} workouts", found.size)) }
            },
            dismissButton = { TextButton(onClick = { found = emptyList() }) { Text(tr("Cancel")) } },
        )
    }
    message?.let { m ->
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { message = null }) { Text(tr("OK")) } },
        )
    }
}
