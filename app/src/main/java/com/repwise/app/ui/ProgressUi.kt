package com.repwise.app.ui

import com.repwise.app.engine.tr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.filled.Groups
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.GoalView
import com.repwise.app.HistoryItem
import com.repwise.app.MainViewModel
import com.repwise.app.data.SetEntity
import com.repwise.app.engine.BlockPhase
import com.repwise.app.engine.BlockStatus
import com.repwise.app.engine.GoalState
import com.repwise.app.engine.MonthlyRecap
import com.repwise.app.engine.Streak
import com.repwise.app.engine.Units
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.numberStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.RadioButton
import com.repwise.app.engine.ProTeasers
import com.repwise.app.legal.LegalText
import java.text.NumberFormat
import java.util.Currency

// ============================================================================ Progress cards

@Composable
fun StreakCard(s: Streak) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🔥", style = MaterialTheme.typography.headlineMedium)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    if (s.weeks == 0) tr("Start a streak this week") else tr("{0}-week streak", s.weeks),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    tr("This week {0}/{1} sessions", s.thisWeek, s.target) +
                        (if (s.thisWeekDone) " ✓" else "") + tr(" · Best {0} weeks", s.best),
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
                Text(
                    tr("Weeks count, not days: hit your {0} sessions any time this week.", s.target),
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
            }
        }
    }
}

@Composable
fun LockedCard(title: String, blurb: String, onUnlock: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onUnlock)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Brand.Blue)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    ProBadge(Modifier.padding(start = 8.dp))
                }
                Text(blurb, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
    }
}

@Composable
fun RecapCard(r: MonthlyRecap) {
    val month = LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("{0} so far", month), style = MaterialTheme.typography.titleMedium)
            Text(r.headline(), style = MaterialTheme.typography.bodyMedium)
            if (r.records > 0) Text(tr("★ {0} personal {1}", r.records, if (r.records == 1) tr("record") else tr("records")), style = MaterialTheme.typography.bodyMedium, color = Brand.Up)
            r.bestLift?.let { Text(tr("Biggest gain: {0}, +{1}% estimated max", it.name, it.pct.roundToInt()), style = MaterialTheme.typography.bodySmall) }
            r.topMuscle?.let { Text(tr("Most trained: {0}", it.label.lowercase()), style = MaterialTheme.typography.bodySmall, color = Brand.Muted) }
        }
    }
}

/** Free summary at the top of Progress: this month at a glance. */
@Composable
fun HighlightsCard(r: MonthlyRecap) {
    val month = LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    Surface(shape = RoundedCornerShape(18.dp), color = Brand.Blue, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("THIS MONTH").uppercase(), style = MaterialTheme.typography.labelSmall, color = Color(0xFFC9DAFF))
            Text(
                listOfNotNull(
                    tr("{0} workouts", r.workouts),
                    if (r.records > 0) tr("{0} records", r.records) else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.titleLarge, color = Color.White,
            )
            r.bestLift?.takeIf { it.now > it.before }?.let {
                Text(tr("+{0} estimated max on {1}", Units.w(it.now - it.before), it.name), style = MaterialTheme.typography.bodyMedium, color = Color.White)
            }
            Text(month, style = MaterialTheme.typography.bodySmall, color = Color(0xFFDBE6FF))
        }
    }
}

@Composable
fun ProgramCard(status: BlockStatus?, onStart: (Int) -> Unit, onEnd: () -> Unit) {
    var choose by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Training block"), style = MaterialTheme.typography.titleMedium)
            if (status == null) {
                Text(
                    tr("Run a 4–8 week block: build weeks, a planned lighter week to recover, then a test week to set new bests."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
                Button(onClick = { choose = true }) { Text(tr("Start a program")) }
            } else {
                Text(tr("Week {0} of {1} · ", status.week, status.weeks) + when (status.phase) {
                    BlockPhase.BUILD -> tr("building")
                    BlockPhase.LIGHTER -> tr("lighter week")
                    BlockPhase.TEST -> tr("test week")
                }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..status.weeks).forEach { w ->
                        val color = when {
                            w < status.week -> Brand.Blue
                            w == status.week -> Brand.BlueBorder
                            else -> Brand.Line
                        }
                        Box(Modifier.weight(1f).height(8.dp).background(color, RoundedCornerShape(4.dp)))
                    }
                }
                Text(tr("Your coach adjusts each session to the week you're in."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                TextButton(onClick = { confirmEnd = true }) { Text(tr("End program")) }
            }
        }
    }
    if (choose) {
        AlertDialog(
            onDismissRequest = { choose = false },
            title = { Text(tr("How long?")) },
            text = {
                Column {
                    listOf(4 to tr("4 weeks · 2 build, lighter, test"), 6 to tr("6 weeks · recommended"), 8 to tr("8 weeks · longest build")).forEach { (w, l) ->
                        TextButton(onClick = { onStart(w); choose = false }, modifier = Modifier.fillMaxWidth()) { Text(l) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choose = false }) { Text(tr("Cancel")) } },
        )
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text(tr("End this program?")) },
            text = { Text(tr("Your workouts are kept. The coach goes back to normal week-to-week planning.")) },
            confirmButton = { TextButton(onClick = { onEnd(); confirmEnd = false }) { Text(tr("End program")) } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text(tr("Keep going")) } },
        )
    }
}

@Composable
fun GoalsCard(goals: List<GoalView>, onAdd: () -> Unit, onRemove: (Long) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Goals"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onAdd) { Text(tr("+ Add goal")) }
            }
            if (goals.isEmpty()) {
                Text(tr("Set a target like \"Bench 100 kg by June\" and I'll tell you each week if you're on track."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
            goals.forEach { g ->
                val color = when (g.status.state) {
                    GoalState.ACHIEVED, GoalState.ON_TRACK -> Brand.Up
                    GoalState.BEHIND, GoalState.MISSED -> Brand.Down
                    GoalState.NEED_DATA -> Brand.Muted
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${g.name} ${Units.w(g.goal.targetKg)}", style = MaterialTheme.typography.titleSmall)
                            Text("by ${fmtDay(g.goal.deadline)}", style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        IconButton(onClick = { onRemove(g.goal.exerciseId) }) { Icon(Icons.Filled.Delete, contentDescription = tr("Remove goal"), tint = Brand.Muted) }
                    }
                    val cur = g.status.currentKg
                    if (cur != null && g.goal.targetKg > 0) {
                        val f = (cur / g.goal.targetKg).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().height(8.dp).background(Brand.Line, RoundedCornerShape(4.dp))) {
                            Box(Modifier.fillMaxWidth(f).height(8.dp).background(color, RoundedCornerShape(4.dp)))
                        }
                    }
                    Text(g.status.message, style = MaterialTheme.typography.bodySmall, color = color)
                }
                HorizontalDivider(color = Brand.Divider)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddGoalDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val stats by vm.stats.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val options: List<com.repwise.app.engine.ExerciseInfo> = stats.tracked.map { it.toInfo() }.ifEmpty {
        exercises.map { it.toInfo() }.filter { it.isCompound && it.equipType != com.repwise.app.model.EquipType.BODYWEIGHT }
    }
    var exId by remember { mutableStateOf<Long?>(options.firstOrNull()?.id) }
    var menu by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("") }
    val defaultDeadline = LocalDate.now().plusWeeks(12)
    var deadline by remember { mutableStateOf(defaultDeadline) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("New strength goal")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box {
                    OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(options.firstOrNull { it.id == exId }?.name ?: tr("Pick an exercise"))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        options.forEach { e -> DropdownMenuItem(text = { Text(e.name) }, onClick = { exId = e.id; menu = false }) }
                    }
                }
                OutlinedTextField(
                    value = target,
                    onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' || it == ',' }) target = v },
                    label = { Text(tr("Target estimated max ({0})", Units.label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                exId?.let { id -> stats.e1rmSeries[id] }?.lastOrNull()?.let { pt ->
                    Text(tr("Your current estimated max: {0}", Units.w(pt.value)), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                }
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("By {0}", deadline.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))) }
                Text(tr("Estimated max is what you could lift once, worked out from your sets. You never need to actually test it."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val t: Double = target.replace(',', '.').toDoubleOrNull() ?: 0.0
                val id: Long? = exId
                if (id == null) {
                    error = tr("Pick an exercise.")
                } else if (t <= 0) {
                    error = tr("Enter a target weight.")
                } else if (!deadline.isAfter(LocalDate.now())) {
                    error = tr("Pick a date in the future.")
                } else {
                    vm.addGoal(id, t, deadline.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
                    onDismiss()
                }
            }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
    if (picking) {
        val state = rememberDatePickerState(initialSelectedDateMillis = deadline.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { deadline = Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate() }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(tr("Cancel")) } },
        ) { DatePicker(state) }
    }
}

private fun fmtDay(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy"))

// ============================================================================ Pro screen

/** Short benefit lines for the Pro screen (same on iOS). */
fun proBenefits(): List<String> = listOf(
    tr("Advanced charts and rep maxes"),
    tr("Unlimited programs (3 on the free plan)"),
    tr("Training blocks with lighter and test weeks"),
    tr("Goals and plateau forecasts"),
    tr("Monthly recap"),
    tr("Ask the coach about your training"),
    tr("Training crews of up to 6 (members join free)"),
)

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun money(micros: Long, currency: String): String = runCatching {
    NumberFormat.getCurrencyInstance().apply { this.currency = Currency.getInstance(currency) }.format(micros / 1_000_000.0)
}.getOrDefault("")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProScreen(vm: MainViewModel, onBack: () -> Unit) {
    val pro by vm.pro.collectAsStateWithLifecycle()
    val plans by vm.proPlans.collectAsStateWithLifecycle()
    val lifetime by vm.proLifetime.collectAsStateWithLifecycle()
    val status by vm.proStoreStatus.collectAsStateWithLifecycle()
    val message by vm.proMessage.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val recap by vm.recap.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selected by remember { mutableStateOf("yearly") }
    var legalDoc by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(Unit) { vm.loadProStore() }
    val month = LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault())
    val teaser = ProTeasers.forecast(stats) ?: ProTeasers.recap(recap, month)
    val plan = plans.firstOrNull { it.basePlanId == selected } ?: plans.firstOrNull()

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = {},
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (pro) tr("You have Pro") else tr("Ironcue Pro"), style = MaterialTheme.typography.headlineLarge)
                Text(tr("Plans, charts and forecasts that grow with you."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            }
            if (!pro && teaser != null) {
                Surface(shape = RoundedCornerShape(12.dp), color = Brand.BlueSoft) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Brand.Blue)
                        Text(teaser, style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                proBenefits().forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Brand.Up)
                        Text(b, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            if (pro) {
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(
                        "https://play.google.com/store/account/subscriptions?sku=${com.repwise.app.billing.ProBilling.PRODUCT_ID}&package=${context.packageName}",
                    )))
                }, modifier = Modifier.fillMaxWidth()) { Text(tr("Manage subscription")) }
            } else when (status) {
                com.repwise.app.billing.ProBilling.Status.LOADING ->
                    Text(tr("Loading prices…"), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                com.repwise.app.billing.ProBilling.Status.UNAVAILABLE ->
                    Text(tr("Subscriptions can't be bought right now. Check that Google Play is signed in, then try again."),
                        style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                com.repwise.app.billing.ProBilling.Status.READY -> {
                    val monthly = plans.firstOrNull { it.months == 1 }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        plans.forEach { p ->
                            val isSel = p == plan
                            val save = if (p.months == 12 && monthly != null && monthly.priceMicros > 0)
                                (100 - p.priceMicros * 100 / (monthly.priceMicros * 12)).toInt() else 0
                            Surface(
                                onClick = { selected = p.basePlanId },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSel) Brand.BlueSoft else Brand.Card,
                                border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) Brand.Blue else Brand.Line),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(Modifier.padding(vertical = 14.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(if (save >= 10) tr("Save {0}%", save) else " ", style = MaterialTheme.typography.labelSmall, color = Brand.Up)
                                    Text(if (p.months == 12) tr("Yearly") else tr("Monthly"), style = MaterialTheme.typography.titleSmall)
                                    Text(p.price, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        if (p.months == 12) tr("{0} a month", money(p.priceMicros / 12, p.currencyCode)) else tr("per month"),
                                        style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                                    )
                                }
                            }
                        }
                    }
                    plan?.let { p ->
                        val period = if (p.months == 12) tr("year") else tr("month")
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { context.findActivity()?.let { vm.buyPro(it, p) } },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                            ) {
                                Text(if (p.trialDays != null) tr("Start {0}-day free trial", p.trialDays) else tr("Subscribe"), style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                if (p.trialDays != null) tr("{0} days free, then {1} a {2}. Cancel anytime.", p.trialDays, p.price, period)
                                else tr("{0} a {1}. Cancel anytime.", p.price, period),
                                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                            )
                        }
                    }
                    lifetime?.let { l ->
                        OutlinedButton(
                            onClick = { context.findActivity()?.let { vm.buyLifetime(it, l) } },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) { Text(tr("Pro for life · {0}", l.price), style = MaterialTheme.typography.titleSmall) }
                        Text(tr("Pay once, no subscription."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                            modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }

            message?.let {
                val text = when (it) {
                    com.repwise.app.billing.ProBilling.RESTORED -> tr("Pro restored on this phone.")
                    com.repwise.app.billing.ProBilling.NOTHING_TO_RESTORE -> tr("No Ironcue Pro subscription found for this Google account.")
                    com.repwise.app.billing.ProBilling.STORE_UNREACHABLE -> tr("Couldn't reach Google Play. Check your connection and try again.")
                    else -> tr("The purchase didn't go through. You weren't charged.")
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = Brand.Up)
                LaunchedEffect(it) { kotlinx.coroutines.delay(5_000); vm.clearProMessage() }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = { vm.restorePro() }) { Text(tr("Restore")) }
                TextButton(onClick = { legalDoc = tr("Terms of Use") to LegalText.terms }) { Text(tr("Terms")) }
                TextButton(onClick = { legalDoc = tr("Privacy Policy") to LegalText.privacy }) { Text(tr("Privacy")) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr("Logging, the coach and your basic charts stay free."), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
                Text(
                    tr("Payment is charged to your Google Play account. The subscription renews automatically unless you cancel at least 24 hours before the end of the current period. You can manage or cancel it any time in Google Play > Payments & subscriptions."),
                    style = MaterialTheme.typography.labelSmall, color = Brand.Muted,
                )
            }
        }
    }
    legalDoc?.let { (title, body) -> LegalDocDialog(title, body) { legalDoc = null } }
}

// ============================================================================ Ask the coach

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AskCoachSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val chat by vm.chat.collectAsStateWithLifecycle()
    val suggestions by vm.chatSuggestions.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(chat.size) { if (chat.isNotEmpty()) list.animateScrollToItem(chat.size - 1) }
    fun send(q: String) { vm.ask(q); text = "" }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Brand.Page) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Ask the coach"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (chat.isNotEmpty()) TextButton(onClick = { vm.clearChat() }) { Text(tr("Clear")) }
            }
            Text(tr("Answers come from your own logs, on your phone. I can't assess pain or give diet plans."),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            LazyColumn(state = list, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chat) { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (line.fromUser) Brand.Blue else Brand.Card,
                            border = if (line.fromUser) null else BorderStroke(1.dp, Brand.Line),
                            modifier = Modifier.widthIn(max = 300.dp),
                        ) {
                            Text(line.text, color = if (line.fromUser) Color.White else Brand.Ink,
                                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.forEach { s -> FilterChip(selected = false, onClick = { send(s) }, label = { Text(s) }) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(200) },
                    placeholder = { Text(tr("Ask about your training…")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send(text) }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { send(text) }, enabled = text.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = tr("Send"), tint = Brand.Blue)
                }
            }
        }
    }
}

// ============================================================================ Edit a past workout

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDetailScreen(vm: MainViewModel, workoutId: Long, onBack: () -> Unit) {
    val workout by remember(workoutId) { vm.workout(workoutId) }.collectAsStateWithLifecycle(null)
    val sets by remember(workoutId) { vm.workoutSets(workoutId) }.collectAsStateWithLifecycle(emptyList())
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val names = remember(exercises) { exercises.associate { it.id to it.name } }
    val timedIds = remember(exercises) { exercises.filter { it.toInfo().timed }.mapTo(HashSet()) { it.id } }
    val context = LocalContext.current
    var moving by remember { mutableStateOf<SetEntity?>(null) }
    var movingToNew by remember { mutableStateOf<SetEntity?>(null) }
    var editing by remember { mutableStateOf<SetEntity?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Post this workout to the community (any past workout, not only right after finishing).
    val account by vm.account.collectAsStateWithLifecycle()
    val socialProfile by vm.socialProfile.collectAsStateWithLifecycle()
    var composing by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var setUpFirst by remember { mutableStateOf<org.json.JSONObject?>(null) }
    val postScope = rememberCoroutineScope()
    LaunchedEffect(account) { if (account != null) vm.loadSocial() }
    composing?.let { PostComposer(vm, it) { composing = null } }
    setUpFirst?.let { pending -> ProfileEditor(vm) { setUpFirst = null; if (vm.socialProfile.value?.public == true) composing = pending } }

    Column(Modifier.fillMaxSize().background(Brand.Page)) {
        TopAppBar(
            title = { Text(workout?.title ?: tr("Workout")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            actions = {
                history.firstOrNull { it.workout.id == workoutId }?.let { item ->
                    IconButton(onClick = { shareWorkout(context, vm.shareSummaryFor(item)) }) { Icon(Icons.Filled.Share, contentDescription = tr("Share")) }
                }
                if (account != null && workout?.finishedAt != null) IconButton(onClick = {
                    postScope.launch {
                        val sum = vm.postSummaryFor(workoutId) ?: return@launch
                        if (socialProfile?.public == true) composing = sum else setUpFirst = sum
                    }
                }) { Icon(Icons.Filled.Groups, contentDescription = tr("Post to feed")) }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = tr("Delete workout")) }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        val w = workout
        if (w == null) {
            Text(tr("This workout was deleted."), modifier = Modifier.padding(20.dp))
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(tr("{0} · tap a set to fix it", fmtDate(w.startedAt)), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                TextButton(onClick = { renaming = true }) { Text(tr("Rename workout")) }
            }
            sets.groupBy { it.exerciseOrder }.toSortedMap().values.forEach { block ->
                item(key = block.first().id) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(names[block.first().exerciseId] ?: tr("Exercise"), style = MaterialTheme.typography.titleSmall)
                            block.forEachIndexed { i, s ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { editing = s },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = Brand.Muted, modifier = Modifier.padding(end = 12.dp))
                                    Text(
                                        (if (s.exerciseId in timedIds) tr("{0} s", s.reps) else if (s.weightKg > 0) "${Units.w(s.weightKg)} × ${s.reps}" else "${s.reps} reps") +
                                            (s.rir?.let { tr("  ·  {0} left", it) } ?: ""),
                                        style = numberStyle(20, FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(tr("Edit"), color = Brand.Link, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(tr("Changes update your stats and your coach's next plan."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
    }

    editing?.let { s ->
        EditSetDialog(
            set = s,
            timed = s.exerciseId in timedIds,
            canDelete = sets.size > 1,
            onSave = { vm.editSet(it); editing = null },
            onDelete = { vm.deleteSet(s); editing = null },
            onDismiss = { editing = null },
            onMove = { moving = s; editing = null },
        )
    }
    moving?.let { s ->
        val blocksHere = sets.groupBy { it.exerciseOrder }.toSortedMap().values.toList()
        MoveSetDialog(
            current = s,
            blocks = blocksHere,
            names = names,
            onPick = { order -> vm.moveSet(s, order); moving = null },
            onOther = { movingToNew = s; moving = null },
            onDismiss = { moving = null },
        )
    }
    movingToNew?.let { s ->
        ExercisePickerDialog(
            equipment = vm.equipment(),
            exercises = exercises,
            onPick = { vm.moveSetToNewExercise(s, it.id); movingToNew = null },
            onCreate = null,
            onDismiss = { movingToNew = null },
            title = tr("Move set to…"),
        )
    }
    if (renaming) {
        var title by remember { mutableStateOf(workout?.title ?: "") }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(tr("Rename workout")) },
            text = { OutlinedTextField(title, { title = it.take(40) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.renameWorkout(workoutId, title); renaming = false }) { Text(tr("Save")) } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text(tr("Cancel")) } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Delete workout?")) },
            text = { Text(tr("This also removes it from your stats and the coach's history.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteWorkout(workoutId)
                    onBack()
                }) { Text(tr("Delete"), color = Brand.Down) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel")) } },
        )
    }
}

@Composable
private fun EditSetDialog(set: SetEntity, timed: Boolean = false, canDelete: Boolean, onSave: (SetEntity) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit, onMove: (() -> Unit)? = null) {
    var weight by remember { mutableStateOf(if (set.weightKg > 0) Units.num(set.weightKg) else "0") }
    var reps by remember { mutableStateOf(set.reps.toString()) }
    var left by remember { mutableStateOf(set.rir?.toString() ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Edit set")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!timed) OutlinedTextField(weight, { weight = it.take(6) }, label = { Text(tr("Weight ({0})", Units.label)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(reps, { reps = it.filter(Char::isDigit).take(4) }, label = { Text(if (timed) tr("Seconds") else tr("Reps")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (!timed) OutlinedTextField(left, { left = it.filter(Char::isDigit).take(1) }, label = { Text(tr("Reps left (optional)")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
                onMove?.let { TextButton(onClick = it) { Text(tr("Move to another exercise")) } }
                if (canDelete) TextButton(onClick = onDelete) { Text(tr("Delete this set"), color = Brand.Down) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val w = if (timed) 0.0 else weight.replace(',', '.').toDoubleOrNull()
                val r = reps.toIntOrNull()
                if (timed) {
                    if (r == null || r <= 0 || r > 3600) error = tr("Enter the time in seconds.")
                    else onSave(set.copy(weightKg = 0.0, reps = r, rir = null))
                } else if (w == null || w < 0 || r == null || r <= 0 || r > 200) {
                    error = tr("Enter a weight (0 for bodyweight) and at least 1 rep.")
                } else {
                    onSave(set.copy(weightKg = Units.fromDisplay(w), reps = r, rir = left.toIntOrNull()))
                }
            }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}
