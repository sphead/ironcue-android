package com.repwise.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.Radar
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Focus
import com.repwise.app.ui.theme.numberStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.health.connect.client.HealthConnectClient
import com.repwise.app.ProfileLoad
import com.repwise.app.auth.Account
import com.repwise.app.auth.IroncueApi
import com.repwise.app.data.ProfileEntity
import com.repwise.app.engine.*
import com.repwise.app.health.HealthSync
import com.repwise.app.legal.LegalText
import com.repwise.app.model.Equipment
import com.repwise.app.model.Experience
import com.repwise.app.model.Goal
import com.repwise.app.ui.theme.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

/*
 * Settings and the pages behind it, as approved on Dec 21. Same as iOS SettingsPages.swift.
 */

private fun loc() = Locale(I18n.lang)
private fun dayMonth(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", loc()))

@Composable
private fun SettingsPage(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize()) {
    TopAppBar(title = { Text(title) }, navigationIcon = { BackKey(onBack) }, actions = actions, windowInsets = WindowInsets(0, 0, 0, 0))
    PageBody(Modifier.weight(1f), content = content)
}

private fun backupTime(ts: Long): String {
    val mins = (System.currentTimeMillis() - ts) / 60_000
    return when { mins < 1 -> tr("just now"); mins < 60 -> tr("{0} min ago", mins); mins < 24 * 60 -> tr("{0} h ago", mins / 60); else -> dayMonth(ts) }
}

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onTraining: () -> Unit, onNotifications: () -> Unit, onPrivacy: () -> Unit, onPro: () -> Unit, onLook: () -> Unit, onInvite: () -> Unit, onData: () -> Unit, onHealth: () -> Unit, onHelp: () -> Unit, onAccount: () -> Unit, onPlates: () -> Unit) {
    val load by vm.profile.collectAsStateWithLifecycle()
    val profile = (load as? ProfileLoad.Ready)?.profile
    val social by vm.socialProfile.collectAsStateWithLifecycle()
    val xp by vm.xpLevel.collectAsStateWithLifecycle()
    val pro by vm.pro.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val backup by vm.backupStatus.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var mine by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(account != null) { if (account != null) vm.loadSocial() }
    val name = social?.displayName ?: profile?.displayName ?: account?.name ?: tr("You")
    SettingsPage(tr("Settings"), onBack) {
        RedCard(Modifier.clip(RoundedCornerShape(20.dp)).clickable { social?.username?.let { mine = it } ?: onAccount() }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PersonAvatar(name, 56, social?.username)
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Small(listOfNotNull(tr("Level {0}", xp.level), social?.let { if (it.public) tr("public profile") else tr("private profile") }, if (pro) tr("Pro") else null).joinToString(" · "))
                }
                RowArrow()
            }
        }
        QuickPanel(vm, profile, social, account != null, onAccount) { mine = null; onPrivacy() }
        Label(tr("TRAINING"))
        Rows(
            { CardRow(Icons.Filled.Tune, tr("Training"), profile?.let { listOf(tr("{0} days", it.daysPerWeek), it.goal.label.lowercase()).joinToString(" · ") } ?: tr("Goal, experience, days, equipment, about you"), onTraining) },
            { CardRow(Icons.Filled.FitnessCenter, tr("Plates"), Plates.setup.bar(Units.lbs).let { tr("{0} bar", trimNum(it) + " " + Units.label) }, onPlates) },
            { CardRow(Icons.Filled.FavoriteBorder, tr("Health"), if (HealthSync.enabled(context)) tr("Connected") else tr("Not connected"), onHealth) },
        )
        Label(tr("APP"))
        Rows(
            { CardRow(Icons.Filled.Brush, tr("Look and units"), listOf(when (ThemePrefs.current) { AppTheme.SYSTEM -> tr("Follow phone"); AppTheme.LIGHT -> tr("Light"); AppTheme.DARK -> tr("Dark") }, Units.label, when (I18n.lang) { "fr" -> "Français"; "es" -> "Español"; else -> "English" }).joinToString(" · "), onLook) },
            { CardRow(Icons.Filled.Notifications, tr("Notifications"), tr("Reminders and recap"), onNotifications) },
            { CardRow(Icons.Filled.Lock, tr("Privacy"), social?.let { listOf(if (it.public) tr("Public profile") else tr("Private profile"), if (it.onBoards) tr("on boards") else tr("not on boards")).joinToString(" · ") } ?: tr("Nothing shared"), onPrivacy) },
            { CardRow(Icons.Filled.CloudQueue, tr("Your data"), backup.lastSyncAt?.takeIf { backup.enabled }?.let { tr("Backed up {0}", backupTime(it)) } ?: tr("Backup, export and import"), onData) },
        )
        Label(tr("MORE"))
        Rows(
            { CardRow(Icons.Filled.AutoAwesome, tr("Pro"), if (pro) tr("Pro is on") else tr("Free · see what Pro adds"), onPro) },
            { CardRow(Icons.Filled.CardGiftcard, tr("Invite friends"), null, onInvite) },
            { CardRow(Icons.AutoMirrored.Filled.HelpOutline, tr("Help and legal"), null, onHelp) },
            { CardRow(Icons.Filled.Person, tr("Account"), null, onAccount) },
        )
    }
    mine?.let { u -> UserPageDialog(vm, u, onOpenPrograms = {}, onGoToWorkout = {}, onDismiss = { mine = null }) }
}

/** The four things people change most: pounds or kilos, reminders, days a week, and whether your profile is public. */
@Composable
private fun QuickPanel(vm: MainViewModel, profile: ProfileEntity?, social: IroncueApi.Profile?, signedIn: Boolean, onAccount: () -> Unit, onSetUp: () -> Unit) {
    val context = LocalContext.current
    val useLbs by vm.useLbs.collectAsStateWithLifecycle()
    var n by remember { mutableStateOf(com.repwise.app.notify.Notifier.settings(context)) }
    var asking by remember { mutableStateOf(false) }
    val days = profile?.daysPerWeek ?: 3
    fun remind(on: Boolean) { val s = com.repwise.app.notify.Notifier.settings(context).copy(reminders = on, asked = true).let { if (on && it.days.isEmpty()) it.copy(days = defaultReminderDays(days)) else it }; com.repwise.app.notify.Notifier.save(context, s); n = s }
    val ask = rememberPermissionAsk { granted -> remind(granted) }
    @Composable fun tile(icon: ImageVector, title: String, m: Modifier, end: @Composable () -> Unit) = Surface(m, shape = RoundedCornerShape(20.dp), color = Brand.Card, contentColor = Brand.Ink, border = BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.heightIn(min = 158.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { IconTile(icon); Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold); end() }
    }
    fun setDays(d: Int) { if (profile != null && d in 2..6) vm.saveProfile(profile.copy(daysPerWeek = d)) }
    @Composable fun step(sign: String, label: String, on: Boolean, go: () -> Unit) = Surface(onClick = go, enabled = on, shape = RoundedCornerShape(12.dp), color = Brand.Quiet, contentColor = if (on) Brand.Ink else Brand.Muted, modifier = Modifier.size(44.dp).semantics { contentDescription = label }) {
        Box(contentAlignment = Alignment.Center) { Text(sign, style = MaterialTheme.typography.titleLarge) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        tile(Icons.Filled.FitnessCenter, tr("Weight"), Modifier.weight(1f)) { Segments(listOf(true to "lb", false to "kg"), useLbs) { if (it != useLbs) vm.toggleUnits() } }
        tile(Icons.Filled.Notifications, tr("Reminders"), Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Small(if (n.reminders) java.time.LocalTime.of(n.hour.coerceIn(0, 23), n.minute.coerceIn(0, 59)).format(DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(loc())) else tr("No reminders"), Modifier.weight(1f))
                Switch(n.reminders, { if (it) ask() else remind(false) }, Modifier.semantics { contentDescription = tr("Reminders") })
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        tile(Icons.Filled.Tune, tr("Days a week"), Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                step("−", tr("Fewer days"), days > 2) { setDays(days - 1) }
                Text("$days", Modifier.weight(1f), style = numberStyle(32), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                step("+", tr("More days"), days < 6) { setDays(days + 1) }
            }
        }
        tile(Icons.Filled.Lock, tr("Profile"), Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Small(if (social == null) tr("Not set up") else if (social.public) tr("Public") else tr("Private"), Modifier.weight(1f))
                Switch(social?.public == true, { if (!signedIn) onAccount() else if (social == null) onSetUp() else asking = true }, Modifier.semantics { contentDescription = tr("Public profile") })
            }
        }
    }
    if (asking && social != null) AskPublic(vm, social) { asking = false }
}

/** Asked before a profile goes public and before it goes private. */
@Composable
private fun AskPublic(vm: MainViewModel, p: IroncueApi.Profile, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDone, title = { Text(if (p.public) tr("Make your profile private?") else tr("Make your profile public?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (p.public) tr("Your posts, likes and follows are hidden until you turn it back on.") else tr("Anyone on Ironcue can see your name, your posts and your training rings. Your body and health data are never shown."))
                error?.let { Small(it, color = Brand.Down) }
            }
        },
        confirmButton = { Button(enabled = !busy, onClick = {
            busy = true; error = null
            scope.launch {
                val r = vm.withAccount { IroncueApi.setProfile(it, p.copy(public = !p.public)) }
                busy = false
                if (r is IroncueApi.Result.Ok) { vm.setSocialProfile(r.value); vm.syncCommunity(force = true); onDone() } else error = tr("Couldn't save. Try again.")
            }
        }) { Text(if (p.public) tr("Make it private") else tr("Make it public")) } },
        dismissButton = { TextButton(onClick = onDone) { Text(tr("Cancel")) } })
}

/** "Sign out on other phones": asks first, then says how many were signed out. */
@Composable
private fun SignOutOthers(run: suspend () -> Int?) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var ask by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf<String?>(null) }
    BigButton(tr("Sign out on other phones"), quiet = true, enabled = !busy) { ask = true }
    said?.let { Small(it, Modifier.fillMaxWidth(), center = true) }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, title = { Text(tr("Sign out on other phones?")) }, text = { Text(tr("Use this if you lost a phone or signed in on someone else's. This phone stays signed in.")) },
        confirmButton = { Button(onClick = { ask = false; busy = true; scope.launch { val n = run(); busy = false; said = when (n) { null -> tr("Couldn't do that. Check your connection and try again."); 0 -> tr("No other phone was signed in."); 1 -> tr("1 other phone was signed out."); else -> tr("{0} other phones were signed out.", n) } } }) { Text(tr("Sign out")) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text(tr("Cancel")) } })
}

/** One page of settings: look, health, your data, help or account. */
@Composable
fun AccountScreen(
    profile: ProfileEntity, account: Account?, useLbs: Boolean, authMessage: String?, onBack: () -> Unit, onToggleUnits: () -> Unit, onSignIn: () -> Unit, onSignOut: () -> Unit,
    /** Signs the other phones out; gives back how many (null = it didn't work). */
    onSignOutOthers: (suspend () -> Int?)? = null,
    backup: com.repwise.app.sync.BackupStatus? = null, onBackupEnabled: (Boolean) -> Unit = {}, onBackupNow: () -> Unit = {}, onRetakeHealthCheck: () -> Unit, onDeleteAll: () -> Unit, onOpenPro: () -> Unit = {},
    onExportCsv: ((String) -> Unit) -> Unit = {},
    /** Runs and rides from Health Connect (needs the view model). */
    cardio: (@Composable () -> Unit)? = null,
    onImportCsv: () -> Unit = {},
    /** Your own exercises that Ironcue now has too (hidden when there are none). */
    joinExercises: (@Composable () -> Unit)? = null,
    /** "Restore workouts from my posts" (signed in only). */
    postRestore: (@Composable () -> Unit)? = null,
    // Testing tools: only passed in test builds (BuildConfig.TEST_TOOLS).
    testTools: Boolean = false, hasSampleWorkouts: Boolean = false, onAddSampleWorkouts: ((Int) -> Unit) -> Unit = {}, onRemoveSampleWorkouts: () -> Unit = {}, pro: Boolean = false, onSetPro: (Boolean) -> Unit = {},
    section: AccountSection = AccountSection.LOOK,
) {
    val context = LocalContext.current
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val saveCsv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
        if (uri != null) onExportCsv { csv ->
            exportMessage = runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) }; tr("Saved. Open it in Sheets, Excel or Numbers.") }.getOrElse { tr("Couldn't save the file. Try another folder.") }
        }
    }
    val export = { saveCsv.launch("ironcue-workouts-${java.time.LocalDate.now()}.csv") }
    var legal by remember { mutableStateOf<Pair<String, String>?>(null) }
    var safety by remember { mutableStateOf(false) }
    var signingOut by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "" }
    fun open(i: Intent) { runCatching { context.startActivity(i) } }
    SettingsPage(section.title(), onBack) {
        when (section) {
            AccountSection.LOOK -> LookSection(useLbs, onToggleUnits)
            AccountSection.HEALTH -> {
                RingIcon(Icons.Filled.FavoriteBorder)
                Rows({ HealthConnectRows() }, cardio, { StepsRow() })
                Rows({ CardRow(Icons.Filled.HealthAndSafety, tr("Retake health check"), tr("Update your answers if your health has changed"), onRetakeHealthCheck) })
                Small(tr("Ironcue only saves and reads what you turn on here."), Modifier.fillMaxWidth(), center = true)
            }
            AccountSection.DATA -> {
                RedCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val b = backup ?: com.repwise.app.sync.BackupStatus(enabled = false)
                        val ok = account != null && b.enabled && b.problem == null && b.lastSyncAt != null
                        RingIcon(if (ok) Icons.Filled.CloudQueue else Icons.Filled.CloudOff, color = if (ok) Brand.Up else Brand.Muted, size = 112.dp)
                        Text(when {
                            account == null -> tr("Not backed up"); !b.enabled -> tr("Backup is off"); b.running -> tr("Backing up…"); b.problem != null -> tr("Backup didn't finish")
                            b.lastSyncAt != null -> tr("Backed up {0}", backupTime(b.lastSyncAt)); else -> tr("Ready to back up")
                        }, style = MaterialTheme.typography.titleLarge)
                        Small(when {
                            account == null -> tr("Keep your workouts safe if you lose or change your phone"); !b.enabled -> tr("Off. Your workouts are only on this phone.")
                            b.problem != null && !b.running -> b.problem; b.restoredWorkouts > 0 -> tr("Restored {0} workouts from your backup.", b.restoredWorkouts); else -> tr("Your workouts are safe if you change phone.")
                        }, center = true)
                        if (account == null) BigButton(tr("Sign in to back up"), onClick = onSignIn) else if (b.enabled) BigButton(tr("Back up now"), quiet = true, enabled = !b.running, onClick = onBackupNow)
                    }
                }
                Rows(
                    if (account != null) ({ SwitchRow(Icons.Filled.CloudQueue, tr("Back up automatically"), null, backup?.enabled == true, onChange = onBackupEnabled) }) else null,
                    { CardRow(Icons.Filled.IosShare, tr("Export my workouts (CSV)"), exportMessage ?: tr("Every set you've logged, for Sheets or Excel"), export) },
                    { CardRow(Icons.Filled.Add, tr("Import workouts (CSV)"), tr("From another app's export, or an Ironcue export"), onImportCsv) },
                    joinExercises,
                    if (account != null) postRestore else null,
                )
                Rows({ val choice by com.repwise.app.telemetry.Telemetry.choice.collectAsState()
                    SwitchRow(Icons.Filled.BarChart, tr("Share usage and crash reports"), tr("Anonymous. Turning it off deletes what was sent."), choice == com.repwise.app.telemetry.Telemetry.Choice.YES) { com.repwise.app.telemetry.Telemetry.setChoice(it) } })
                Label(tr("Danger zone"), Brand.Down)
                Rows({ CardRow(Icons.Filled.Delete, tr("Delete account and all data"), tr("Permanently erases everything"), { deleting = true }) })
            }
            AccountSection.HELP -> {
                Rows(
                    { CardRow(Icons.AutoMirrored.Filled.HelpOutline, tr("Help and FAQ"), "ironcue.app/support", { open(Intent(Intent.ACTION_VIEW, Uri.parse("https://ironcue.app/support/"))) }) },
                    { CardRow(Icons.Filled.MailOutline, tr("Email support"), LegalText.CONTACT, { open(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + LegalText.CONTACT)).putExtra(Intent.EXTRA_SUBJECT, "Ironcue $version")) }) },
                    { CardRow(Icons.Filled.WarningAmber, tr("When to stop"), tr("Warning signs during exercise"), { safety = true }) },
                    { CardRow(Icons.Filled.Description, tr("Terms of Use"), null, { legal = tr("Terms of Use") to LegalText.terms }) },
                    { CardRow(Icons.Filled.Lock, tr("Privacy Policy"), null, { legal = tr("Privacy Policy") to LegalText.privacy }) },
                )
                Small(tr("Ironcue {0} · Not medical advice", version), Modifier.fillMaxWidth(), center = true)
            }
            AccountSection.ACCOUNT -> {
                val name = profile.displayName?.takeIf { it.isNotBlank() } ?: account?.name ?: tr("Lifter")
                RedCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        PersonAvatar(name, 56)
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleLarge)
                            Small(if (account != null) tr("Signed in with Google") else tr("Not signed in · data on this phone only"))
                            account?.email?.let { Small(maskEmail(it)) }
                        }
                    }
                }
                authMessage?.let { Small(it, color = Brand.Down) }
                Rows(
                    { CardRow(Icons.Filled.AutoAwesome, tr("Your plan"), if (pro) tr("Pro is on") else tr("Free"), onOpenPro) },
                    { CardRow(Icons.Filled.FavoriteBorder, tr("Retake health check"), tr("Update your answers if your health has changed"), onRetakeHealthCheck) },
                )
                if (account != null) { BigButton(tr("Sign out"), quiet = true) { signingOut = true }; if (onSignOutOthers != null) SignOutOthers(onSignOutOthers) } else BigButton(tr("Sign in"), onClick = onSignIn)
                if (testTools) TestingRows(hasSampleWorkouts, onAddSampleWorkouts, onRemoveSampleWorkouts, pro, onSetPro)
                Label(tr("Danger zone"), Brand.Down)
                Rows({ CardRow(Icons.Filled.Delete, tr("Delete account and all data"), tr("Permanently erases everything"), { deleting = true }) })
            }
        }
    }
    legal?.let { (t, b) -> LegalDocDialog(t, b) { legal = null } }
    if (safety) SafetyDialog { safety = false }
    if (signingOut) AlertDialog(onDismissRequest = { signingOut = false }, title = { Text(tr("Sign out?")) }, text = { Text(tr("Your workouts stay on this phone. You'll go back to the sign-in screen.")) },
        confirmButton = { Button(onClick = { signingOut = false; onSignOut() }) { Text(tr("Sign out")) } }, dismissButton = { TextButton(onClick = { signingOut = false }) { Text(tr("Cancel")) } })
    if (deleting) FullPage(tr("Delete account"), { deleting = false }, bottom = {
        BigButton(tr("Export my workouts first"), quiet = true, onClick = export)
        BigButton(tr("Delete everything")) { deleting = false; onDeleteAll() }
        LineButton(tr("Keep my account")) { deleting = false }
    }) {
        RingIcon(Icons.Filled.DeleteOutline)
        Text(tr("Delete everything?"), Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        @Composable fun line(i: ImageVector, t: String) = Row(Modifier.heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { IconTile(i); Text(t, style = MaterialTheme.typography.titleSmall) }
        Rows({ line(Icons.Filled.FitnessCenter, tr("All workouts and records")) }, if (account != null) ({ line(Icons.Filled.Group, tr("Your profile, posts and crew place")) }) else null, if (account != null) ({ line(Icons.Filled.CloudQueue, tr("Your backup, name and email")) }) else null)
        Small(tr("This can't be undone. A Pro subscription is cancelled in your phone's store, not here."), Modifier.fillMaxWidth(), center = true)
        exportMessage?.let { Small(it, Modifier.fillMaxWidth(), color = Brand.Up, center = true) }
    }
}

@Composable
private fun TestingRows(has: Boolean, onAdd: ((Int) -> Unit) -> Unit, onRemove: () -> Unit, pro: Boolean, onSetPro: (Boolean) -> Unit) {
    var message by remember { mutableStateOf<String?>(null) }
    Label(tr("Testing"))
    Rows(
        { CardRow(Icons.Filled.BarChart, if (has) tr("Replace sample workouts") else tr("Add sample workouts"), message ?: tr("8 weeks of past sessions to try the charts, records and forecasts"), { onAdd { n -> message = tr("Added {0} sample workouts over the last 8 weeks. See Progress and History.", n) } }) },
        if (has) ({ CardRow(Icons.Filled.Close, tr("Remove sample workouts"), tr("Your own workouts are kept"), { onRemove(); message = tr("Sample workouts removed.") }) }) else null,
        { SwitchRow(Icons.Filled.AutoAwesome, tr("Pro (testing)"), tr("Only in test builds; hidden in the store version. Logging your own workouts works as usual."), pro, onChange = onSetPro) },
    )
}

/** Look: a live example on top, then theme, units, workout screen, colour, icon and language. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookSection(useLbs: Boolean, onToggleUnits: () -> Unit) {
    val context = LocalContext.current
    RedCard(hot = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(tr("Leg Press"), style = MaterialTheme.typography.titleLarge); Small("5 × 6"); Small(tr("Preview")) }
            Text(Units.w(34.0194), style = numberStyle(46))
        }
    }
    Label(tr("Appearance"))
    Segments(listOf(AppTheme.SYSTEM to tr("Follow phone"), AppTheme.LIGHT to tr("Light"), AppTheme.DARK to tr("Dark")), ThemePrefs.current) { ThemePrefs.set(context, it) }
    Label(tr("Weight units"))
    Segments(listOf(true to "lb", false to "kg"), useLbs) { if (it != useLbs) onToggleUnits() }
    Rows(
        { SwitchRow(Icons.Filled.PhoneAndroid, tr("Workout screen always dark"), tr("Easier under bright gym lights"), WorkoutPrefs.alwaysDark) { WorkoutPrefs.setAlwaysDark(context, it) } },
        { SwitchRow(Icons.AutoMirrored.Filled.MenuBook, tr("How-to pictures"), tr("For new exercises"), WorkoutPrefs.howToCards) { WorkoutPrefs.setHowToCards(context, it) } },
    )
    Label(tr("Language"))
    // Language names stay in their own language so people can always find theirs.
    val lang = remember { LanguagePrefs.get(context) }
    Chips(listOf("system" to tr("Follow phone"), "en" to "English", "fr" to "Français", "es" to "Español"), { it == lang }) { code ->
        if (code != lang) { LanguagePrefs.set(context, code); (context as? android.app.Activity)?.recreate() }
    }
}

// ---------------------------------------------------------------- Training settings

@Composable
fun TrainingSettingsScreen(p: ProfileEntity, program: com.repwise.app.engine.TrainingProgram?, onSave: (ProfileEntity) -> Unit, onBack: () -> Unit) {
    var goal by remember { mutableStateOf(p.goal) }
    var days by remember { mutableIntStateOf(p.daysPerWeek) }
    var equipment by remember { mutableStateOf(p.equipment) }
    var experience by remember { mutableStateOf(p.experience) }
    var name by remember { mutableStateOf(p.displayName ?: "") }
    var sex by remember { mutableStateOf(p.sex) }
    var age by remember { mutableStateOf(p.age?.toString() ?: "") }
    var body by remember { mutableStateOf(p.bodyweightKg?.let { Units.num(it) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    fun save() {
        val a = age.toIntOrNull(); val w = body.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..1500.0 }
        error = when {
            name.isBlank() -> tr("Please enter your name.")
            age.isNotBlank() && (a == null || a !in 18..99) -> tr("Ironcue is for adults 18 and over. Enter an age from 18 to 99, or leave it blank.")
            body.isNotBlank() && w == null -> tr("Check your bodyweight, or leave it blank.")
            else -> null
        }
        if (error == null) onSave(p.copy(goal = goal, experience = experience, daysPerWeek = days, equipment = equipment, bodyweightKg = w?.let { Units.fromDisplay(it) }, sex = sex, age = a, displayName = name.trim()))
    }
    SettingsPage(tr("Training settings"), onBack, actions = { Button(onClick = { save() }) { Text(tr("Save")) } }) {
        error?.let { NoteCard(Icons.Filled.WarningAmber, it) }
        // Your week with these answers: the program you follow, or the split the coach would use.
        val q = program?.takeIf { days in it.dayOptions }
        val split = if (days <= 3) tr("Full-body sessions") to List(3) { tr("Full body").take(1) } else if (days == 4) tr("Upper / lower split") to listOf("Upper", "Lower", "Upper", "Lower").map { tr(it).removePrefix("Tren ").take(1).uppercase() } else tr("Push / pull / legs split") to listOf("Push", "Pull", "Legs", "Push", "Pull", "Legs").map { tr(it).take(1) }
        TicketCard(q?.name ?: split.first, tr("Your week with these answers"), if (q != null) ProgramTicket.week(q, days) else ProgramTicket.spread(split.second, days), com.repwise.app.engine.IronPiece.of(q?.id), on = true)
        Label(tr("Main goal"))
        Segments(listOf(Goal.STRENGTH to tr("Stronger"), Goal.HYPERTROPHY to tr("Muscle"), Goal.ENDURANCE to tr("Fit")), goal) { goal = it }
        Label(tr("Days a week"))
        Segments((2..6).map { it to "$it" }, days) { days = it }
        Label(tr("Where you train"))
        listOf(Triple(Equipment.FULL_GYM, Icons.Filled.FitnessCenter, tr("Gym") to tr("Full equipment")), Triple(Equipment.DUMBBELLS, Icons.Filled.Home, tr("At home") to tr("Dumbbells")), Triple(Equipment.BODYWEIGHT, Icons.Filled.AccessibilityNew, tr("No gear") to tr("Bodyweight")))
            .forEach { (e, i, t) -> Rows({ CardRow(i, t.first, t.second, { equipment = e }) { Tick(equipment == e) } }, hot = equipment == e) }
        Label(tr("Experience"))
        Segments(listOf(Experience.BEGINNER to tr("New"), Experience.INTERMEDIATE to tr("Some"), Experience.ADVANCED to tr("Experienced")), experience) { experience = it }
        Small(experience.blurb)
        Label(tr("Your name"))
        OutlinedTextField(name, { name = it.filter { c -> !c.isISOControl() }.take(40); error = null }, Modifier.fillMaxWidth(), singleLine = true)
        Label(tr("About you (optional)"))
        Small(tr("Lets the coach suggest your first weights instead of asking you to guess. Stays on this phone."))
        Segments(listOf<Pair<String?, String>>("M" to tr("Male"), "F" to tr("Female"), null to tr("Skip")), sex) { sex = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(age, { v -> age = v.filter(Char::isDigit).take(2); error = null }, Modifier.weight(1f), label = { Text(tr("Age")) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(body, { v -> body = v.filter { it.isDigit() || it == '.' || it == ',' }.take(6); error = null }, Modifier.weight(1f), label = { Text(tr("Bodyweight") + " (${Units.label})") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
    }
}

// ---------------------------------------------------------------- Health

/** Off by default; turning it on asks Health Connect for access. */
@Composable
fun HealthConnectRows() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(HealthSync.enabled(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    val status = remember { HealthSync.status(context) }
    val ask = rememberLauncherForActivityResult(HealthSync.permissionContract()) { granted ->
        val ok = granted.containsAll(HealthSync.permissions)
        HealthSync.setEnabled(context, ok); on = ok
        message = if (ok) tr("Connected. New workouts and bodyweight entries will be saved to Health Connect.") else tr("Health Connect access wasn't allowed. You can try again any time.")
    }
    // If access was removed in Health Connect, show it as off.
    LaunchedEffect(Unit) { if (on && !HealthSync.granted(context)) { HealthSync.setEnabled(context, false); on = false } }
    val sub = message ?: when (status) {
        HealthConnectClient.SDK_UNAVAILABLE -> tr("Health Connect isn't available on this phone.")
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> tr("Install or update the Health Connect app first.")
        else -> tr("Strength workouts and bodyweight, to Health Connect")
    }
    SwitchRow(Icons.Filled.FitnessCenter, tr("Save my workouts"), sub, on, enabled = status != HealthConnectClient.SDK_UNAVAILABLE) { want ->
        if (!want) { HealthSync.setEnabled(context, false); on = false; message = null }
        else if (status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED || !HealthSync.available(context)) runCatching { context.startActivity(HealthSync.installIntent(context)) }
        else scope.launch { if (HealthSync.granted(context)) { HealthSync.setEnabled(context, true); on = true } else ask.launch(HealthSync.permissions) }
    }
}

/** "Show my steps": off by default. */
@Composable
private fun StepsRow() {
    val context = LocalContext.current
    var on by remember { mutableStateOf(HealthSync.stepsEnabled(context)) }
    var refused by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(HealthSync.permissionContract()) { granted ->
        val ok = granted.containsAll(HealthSync.stepsPermissions); HealthSync.setStepsEnabled(context, ok); on = ok; refused = !ok
    }
    // If access was removed in Health Connect, show it as off.
    LaunchedEffect(Unit) { if (on && !HealthSync.stepsGranted(context)) { HealthSync.setStepsEnabled(context, false); on = false } }
    SwitchRow(Icons.AutoMirrored.Filled.DirectionsWalk, tr("Show my steps"),
        if (refused) tr("Health Connect access wasn't allowed. You can try again any time.") else tr("On Home, only for you. They stay on this phone and don't count toward your crew goal."),
        on, enabled = HealthSync.available(context)) { want -> if (!want) { HealthSync.setStepsEnabled(context, false); on = false } else ask.launch(HealthSync.stepsPermissions) }
}

/** "Count runs and rides", and this week's from Health Connect (time and distance only). */
@Composable
fun CardioRows(vm: MainViewModel) {
    val context = LocalContext.current
    if (!HealthSync.available(context)) { Small(tr("Runs and rides need Health Connect."), Modifier.padding(vertical = 14.dp)); return }
    var on by remember { mutableStateOf(HealthSync.cardioEnabled(context)) }
    var week by remember { mutableStateOf<List<HealthSync.Cardio>?>(null) }
    val ask = rememberLauncherForActivityResult(HealthSync.permissionContract()) { granted ->
        val ok = granted.containsAll(HealthSync.cardioPermissions.take(1))
        HealthSync.setCardioEnabled(context, ok); on = ok
        if (ok) vm.syncCardio(context)
    }
    LaunchedEffect(on) {
        week = if (on) {
            vm.syncCardio(context)
            HealthSync.readCardio(context, java.time.LocalDate.now().with(java.time.DayOfWeek.MONDAY).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()).sortedBy { it.startMs }
        } else null
    }
    Column {
        SwitchRow(Icons.AutoMirrored.Filled.DirectionsRun, tr("Count runs and rides"), tr("They count toward your crew goal. Time and distance only."), on) { want -> if (!want) { HealthSync.setCardioEnabled(context, false); on = false } else ask.launch(HealthSync.cardioPermissions) }
        val list = week
        if (on && list != null) {
            HorizontalDivider(color = Brand.Line)
            Box(Modifier.padding(top = 12.dp)) { Label(tr("THIS WEEK FROM HEALTH")) }
            if (list.isEmpty()) Small(tr("No runs or rides yet this week."), Modifier.padding(vertical = 10.dp))
            list.forEach { c ->
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IconTile(if (c.sport == "ride") Icons.AutoMirrored.Filled.DirectionsBike else Icons.AutoMirrored.Filled.DirectionsRun)
                    Column(Modifier.weight(1f)) {
                        Text(if (c.sport == "ride") tr("Ride") else tr("Run"), style = MaterialTheme.typography.titleSmall)
                        Small(listOfNotNull(Instant.ofEpochMilli(c.startMs).atZone(ZoneId.systemDefault()).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, loc()), c.distanceKm?.let { Units.distance(it) }).joinToString(" · "))
                    }
                    Text(tr("{0} min", ((c.endMs - c.startMs) / 60_000).toInt()), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Body

@Composable
fun BodyScreen(vm: MainViewModel, onBack: () -> Unit) {
    val log by vm.bodyLog.collectAsStateWithLifecycle()
    var metricName by rememberSaveable { mutableStateOf(BodyMetric.WEIGHT.name) }
    val metric = BodyMetric.entries.firstOrNull { it.name == metricName } ?: BodyMetric.WEIGHT
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Long?>(null) }
    val series = BodyLog.series(log, metric)
    SettingsPage(tr("Body"), onBack) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { BodyMetric.entries.forEach { m -> PillChip(m.label, m == metric) { metricName = m.name } } }
        RedCard {
            val last = series.lastOrNull()
            if (last == null) { Text(tr("Nothing logged yet"), style = MaterialTheme.typography.titleLarge); Small(tr("Log your bodyweight and measurements to see the trend.")) }
            else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(trimNum(metric.toDisplay(last.value)), style = numberStyle(68))
                    Column { Text(metric.unit(), style = MaterialTheme.typography.titleSmall); Small(dayMonth(last.takenAt)) }
                }
                changeText(metric, BodyLog.change(log, metric, 30, System.currentTimeMillis()))?.let { Small(it) }
                if (series.size >= 2) {
                    val shown = series.takeLast(30)
                    BodyTrend(shown.map { metric.toDisplay(it.value) }, Modifier.fillMaxWidth().height(150.dp))
                    Row { Small(dayMonth(shown.first().takenAt), Modifier.weight(1f)); Small(dayMonth(shown.last().takenAt)) }
                } else Small(tr("Log one more to see the trend."))
            }
        }
        BigButton(tr("Log {0}", metric.label.lowercase())) { adding = true }
        if (series.isNotEmpty()) {
            Label(tr("HISTORY"))
            Rows(*series.reversed().take(60).map { e -> @Composable {
                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(BodyLog.format(metric, e.value), style = MaterialTheme.typography.titleSmall); Small(dayMonth(e.takenAt)) }
                    IconButton(onClick = { removing = e.id }) { Icon(Icons.Filled.Close, tr("Delete"), tint = Brand.Muted) }
                }
            } }.toTypedArray())
        }
        Small(tr("Stays on your phone. Only you see it. Logging a bodyweight also keeps your starting weights current."))
    }
    if (adding) AddBodyDialog(vm, metric, series.lastOrNull()?.let { metric.toDisplay(it.value) }) { adding = false }
    removing?.let { id -> AlertDialog(onDismissRequest = { removing = null }, title = { Text(tr("Delete this entry?")) }, confirmButton = { Button(onClick = { vm.deleteBody(id); removing = null }) { Text(tr("Delete")) } }, dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("Cancel")) } }) }
}

@Composable
private fun BodyTrend(v: List<Double>, modifier: Modifier) {
    val c = Brand.Link
    Canvas(modifier.clearAndSetSemantics {}) { val lo = v.min(); val span = (v.max() - lo).takeIf { it > 0 } ?: 1.0; drawTrend(v.map { (size.height * 0.88f - (it - lo) / span * size.height * 0.72f).toFloat() }, c) }
}

@Composable
private fun AddBodyDialog(vm: MainViewModel, metric: BodyMetric, last: Double?, onDone: () -> Unit) {
    val context = LocalContext.current
    var value by remember { mutableStateOf(last) }
    var typing by remember { mutableStateOf(last == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var at by remember { mutableLongStateOf(System.currentTimeMillis()) }
    AlertDialog(onDismissRequest = onDone, title = { Text(tr("Log {0}", metric.label.lowercase())) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BigStepper(null, value?.let { trimNum(it) } ?: "–", unit = metric.unit(), less = tr("Less"), more = tr("More"), onLess = { value = value?.let { (it - 0.1).coerceAtLeast(0.0) } }, onMore = { value = value?.let { it + 0.1 } }, onTap = { typing = true })
            error?.let { Small(it, color = Brand.Down) }
            Rows({ CardRow(Icons.Filled.CalendarMonth, dayMonth(at), tr("Tap to pick another day"), {
                val c = Calendar.getInstance().apply { timeInMillis = at }
                android.app.DatePickerDialog(context, { _, y, m, d -> at = Calendar.getInstance().apply { set(y, m, d, 9, 0) }.timeInMillis }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).apply { datePicker.maxDate = System.currentTimeMillis() }.show()
            }) })
        }
    }, confirmButton = { Button(onClick = { error = vm.addBody(metric, value, at); if (error == null) onDone() }, enabled = value != null) { Text(tr("Save")) } }, dismissButton = { TextButton(onClick = onDone) { Text(tr("Cancel")) } })
    if (typing) NumberDialog("${metric.label} (${metric.unit()})", value?.let { trimNum(it) } ?: "", true, onDone = { t -> t.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..2000.0 }?.let { value = it }; typing = false }, onDismiss = { typing = false })
}

// ---------------------------------------------------------------- Import

@Composable
internal fun ImportReview(p: CsvImport.Parsed, defaultLbs: Boolean, onImport: (Map<String, String?>, Boolean) -> Unit, onCancel: () -> Unit) {
    val match = remember(p) { mutableStateMapOf<String, String?>().apply { p.exercises.forEach { put(it, CsvImport.match(it)) } } }
    var lbs by remember(p) { mutableStateOf(defaultLbs) }
    var picking by remember { mutableStateOf<String?>(null) }
    FullPage(tr("Import your workouts"), onCancel, bottom = {
        BigButton(tr("Import {0} workouts", p.workouts.size)) { onImport(match.toMap(), lbs) }
        LineButton(tr("Cancel"), onClick = onCancel)
    }) {
        RedCard {
            Label(tr("Found"), Brand.Link)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(p.workouts.size to tr("workouts"), p.setCount to tr("sets")).forEach { (n, l) -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("%,d".format(loc(), n), style = numberStyle(54)); Small(l) } }
            }
            Small(tr("From {0} to {1}", dayMonth(p.workouts.first().startedAt), dayMonth(p.workouts.last().startedAt)))
            if (p.skippedRows > 0) Small(tr("{0} rows skipped (warm-ups, cardio or empty sets).", p.skippedRows))
        }
        if (p.lbs == null) { Label(tr("WEIGHTS IN THIS FILE ARE IN")); Segments(listOf(true to "lb", false to "kg"), lbs) { lbs = it } }
        Label(tr("EXERCISES"))
        val open = p.exercises.count { match[it] == null }
        Small(if (open == 0) tr("All exercises matched. Tap one to change it.") else tr("{0} not recognised: they'll be added as your own exercises, or tap to pick one of ours.", open))
        Rows(*p.exercises.map { n -> @Composable { CardRow(if (match[n] == null) Icons.Filled.Add else Icons.Filled.FitnessCenter, n, match[n]?.let { "→ " + tr(it) } ?: tr("Add as my own exercise"), { picking = n }) } }.toTypedArray())
        Small(tr("Workouts already in Ironcue aren't added twice."))
    }
    picking?.let { n ->
        var q by remember(n) { mutableStateOf("") }
        val all = remember { ExerciseCatalog.byName.keys.sortedBy { tr(it) } }
        FullPage(n, { picking = null }) {
            OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth(), placeholder = { Text(tr("Bench, squat, row…")) }, leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true)
            Rows({ CardRow(Icons.Filled.Add, tr("Add as my own exercise"), null, { match[n] = null; picking = null }) { Tick(match[n] == null) } },
                *all.filter { ExerciseSearch.fold(tr(it) + " " + it).contains(ExerciseSearch.fold(q.trim())) }.take(60).map { o -> @Composable { CardRow(Icons.Filled.FitnessCenter, tr(o), null, { match[n] = o; picking = null }) { Tick(match[n] == o) } } }.toTypedArray())
        }
    }
}

// ---------------------------------------------------------------- Privacy and notifications

@Composable
fun NotificationsScreen(vm: MainViewModel, onBack: () -> Unit) = SettingsPage(tr("Notifications"), onBack) { CommunityPushSettings(vm); NotificationSettingsContent() }

@Composable
fun PrivacyScreen(vm: MainViewModel, onBack: () -> Unit, onSetUpProfile: () -> Unit) {
    val social by vm.socialProfile.collectAsStateWithLifecycle()
    val blocked by vm.blockedUsers.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val fs by vm.friendsState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf<List<String>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var people by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    social?.takeIf { asking }?.let { AskPublic(vm, it) { asking = false } }
    LaunchedEffect(reload) {
        vm.refreshFriends(); vm.loadSocial()
        val r = vm.withAccount { IroncueApi.mutedList(it) }
        if (r is IroncueApi.Result.Ok) muted = r.value
    }
    fun save(p: IroncueApi.Profile) {
        if (busy) return
        busy = true; error = null
        scope.launch {
            val r = vm.withAccount { IroncueApi.setProfile(it, p) }
            busy = false
            if (r is IroncueApi.Result.Ok) { vm.setSocialProfile(r.value); vm.syncCommunity(force = true) } else error = tr("Couldn't save. Try again.")
        }
    }
    SettingsPage(tr("Privacy and safety"), onBack) {
        val s = social
        if (account == null || s == null) {
            EmptyState(tr("Nothing shared"), if (account == null) tr("Sign in to use Community. Until then nothing about you is shared.") else tr("You don't have a public profile, so nothing about you is shared."), action = if (account != null) tr("Set up a profile") else null, onAction = onSetUpProfile)
            return@SettingsPage
        }
        RedCard(hot = true) {
            Small(tr("Right now"))
            Text(listOf(if (s.public) tr("Public profile") else tr("Private profile"), if (s.onBoards) tr("on boards") else tr("not on boards"), if (s.discoverable) tr("findable") else tr("not findable")).joinToString(" · "), style = MaterialTheme.typography.titleSmall)
        }
        error?.let { Small(it, color = Brand.Down) }
        Rows(
            { SwitchRow(Icons.Filled.Person, tr("Public profile"), tr("Off hides your posts, likes and follows."), s.public, !busy) { asking = true } },
            { SwitchRow(Icons.Filled.Search, tr("Show up in search"), tr("People can find you by name, program or gym."), s.discoverable, !busy && s.public) { save(s.copy(discoverable = it)) } },
            { SwitchRow(Icons.Filled.EmojiEvents, tr("Show me on boards"), tr("Your rank appears on leaderboards."), s.onBoards, !busy && s.public) { save(s.copy(onBoards = it)) } },
            { SwitchRow(Icons.Filled.CalendarMonth, tr("Show my program"), tr("Lets people see and start the program you follow."), s.showProgram, !busy && s.public) { save(s.copy(showProgram = it)) } },
            { SwitchRow(Icons.Filled.ContentCopy, tr("Let people copy my workouts"), tr("Shows Copy workout on your posts."), s.allowCopy, !busy && s.public) { save(s.copy(allowCopy = it)) } },
        )
        if (s.public) {
            Label(tr("Who can comment"))
            Segments(listOf("everyone" to tr("Everyone"), "followers" to tr("Followers"), "close" to tr("Close"), "off" to tr("Off")), s.commentsMode) { if (!busy) save(s.copy(commentsMode = it)) }
            Small(tr("Applies to all your posts, old and new."))
            DuelSettingRows(vm)
        }
        Rows(
            { CardRow(Icons.Filled.Group, tr("Show when I'm training"), when (fs.settings.visibility) { "nobody" -> tr("Nobody · only people you invite"); "close" -> tr("Close friends"); else -> tr("My crew and people I follow back") }, { vm.showFriends(true) }) },
            { CardRow(Icons.Filled.Block, tr("Blocked and muted"), if (blocked.isEmpty() && muted.isEmpty() && fs.notAsking.isEmpty()) tr("Nobody blocked or muted.") else tr("{0} people", blocked.size + muted.size + fs.notAsking.size), { people = true }) },
        )
    }
    if (people) FullPage(tr("Blocked and muted"), { people = false }) {
        if (blocked.isEmpty() && muted.isEmpty()) Small(tr("Nobody blocked or muted."))
        else Rows(
            *blocked.map { u -> @Composable { PersonLine(u, tr("blocked"), tr("Unblock")) { scope.launch { vm.withAccount { IroncueApi.block(it, u, false) }; reload++ } } } }.toTypedArray(),
            *muted.map { u -> @Composable { PersonLine(u, tr("muted"), tr("Unmute")) { scope.launch { vm.withAccount { IroncueApi.mute(it, u, false) }; reload++ } } } }.toTypedArray(),
        )
        // People you said "No, and don't ask me again" to. They can still follow you and see your posts.
        Label(tr("NOT ASKING ME TO TRAIN"))
        if (fs.notAsking.isEmpty()) Small(tr("Nobody. When you say \"No, and don't ask me again\" to a request, they show up here."))
        else { Rows(*fs.notAsking.map { n -> @Composable { PersonLine(n.name, tr("Since {0}", dayMonth(n.since)), tr("Turn back on")) { vm.askAgain(n.userId) } } }.toTypedArray()); Small(tr("They can still follow you and see your posts. To stop everything, block them instead.")) }
    }
}

@Composable
private fun PersonLine(name: String, sub: String, action: String, go: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    PersonAvatar(name, 40)
    Column(Modifier.weight(1f)) { Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis); Small(sub) }
    OutlinedButton(onClick = go) { Text(action) }
}

/** Who can duel and compare with you. */
@Composable
fun DuelSettingRows(vm: MainViewModel) {
    val data by vm.duels.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadDuels() }
    val now = data?.setting ?: "followers"
    Label(tr("Who can duel and compare with me"))
    Rows(*listOf("everyone" to tr("Everyone"), "followers" to tr("People who follow me"), "mutual" to tr("Only friends (we follow each other)"), "off" to tr("No one")).map { (k, l) -> @Composable {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { vm.setDuelMode(k) }.heightIn(min = 56.dp).semantics { selected = now == k }, verticalAlignment = Alignment.CenterVertically) { Text(l, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Tick(now == k) }
    } }.toTypedArray())
}

// ---------------------------------------------------------------- Ask the coach

/** Questions you can tap, and answers from your own logs. No typing: the coach only answers what it knows. */
@Composable
fun AskCoachSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val chat by vm.chat.collectAsStateWithLifecycle()
    val ideas by vm.chatSuggestions.collectAsStateWithLifecycle()
    FullPage(tr("Ask the coach"), onDismiss, actions = { if (chat.isNotEmpty()) TextButton(onClick = { vm.clearChat() }) { Text(tr("Clear")) } }, bottom = {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { ideas.forEach { q -> PillChip(q, false) { vm.ask(q) } } }
    }) {
        if (chat.isEmpty()) EmptyState(tr("What do you want to know?"), tr("Answers come from your own logs, on your phone. I can't assess pain or give diet plans."))
        chat.takeLast(40).forEach { l ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (l.fromUser) Arrangement.End else Arrangement.Start) {
                Surface(shape = RoundedCornerShape(20.dp), color = if (l.fromUser) Brand.Blue else Brand.Card, contentColor = if (l.fromUser) Color.White else Brand.Ink, border = if (l.fromUser) null else BorderStroke(1.dp, Brand.Line), modifier = Modifier.widthIn(max = 300.dp)) { Text(l.text, Modifier.padding(horizontal = 16.dp, vertical = 13.dp), style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}
