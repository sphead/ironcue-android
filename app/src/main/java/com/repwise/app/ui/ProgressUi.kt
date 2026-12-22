package com.repwise.app.ui

import com.repwise.app.ui.theme.brandPage
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

internal fun fmtDay(ms: Long): String =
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

    Column(Modifier.fillMaxSize().brandPage()) {
        TopAppBar(
            title = {},
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            BarbellPicture("face", Modifier.fillMaxWidth().height(230.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (pro) tr("You have Pro") else tr("Ironcue Pro"), style = MaterialTheme.typography.headlineLarge)
                Text(tr("Plans, charts and forecasts that grow with you."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            }
            if (!pro && teaser != null) {
                Surface(shape = RoundedCornerShape(12.dp), color = Brand.BlueSoft) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Brand.Link)
                        Text(teaser, style = MaterialTheme.typography.bodySmall, color = Brand.BlueInk)
                    }
                }
            }
            RedCard {
                proBenefits().forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Brand.Link)
                        Text(b, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            if (pro) {
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(
                        "https://play.google.com/store/account/subscriptions?sku=${com.repwise.app.billing.ProBilling.PRODUCT_ID}&package=${context.packageName}",
                    )))
                }, modifier = Modifier.fillMaxWidth()) { Text(tr("Manage or cancel subscription")) }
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
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSel) Brand.BlueSoft else Brand.Card,
                                border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) Brand.Blue else Brand.Line),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(Modifier.padding(vertical = 14.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(if (save >= 10) tr("Save {0}%", save) else " ", style = MaterialTheme.typography.labelSmall, color = Brand.Up)
                                    Text(if (p.months == 12) tr("Yearly") else tr("Monthly"), style = MaterialTheme.typography.titleSmall)
                                    Text(p.price, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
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
    val list = rememberLazyListState()
    LaunchedEffect(chat.size) { if (chat.isNotEmpty()) list.animateScrollToItem(chat.size - 1) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Brand.Page) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                suggestions.forEach { s -> FilterChip(selected = false, onClick = { vm.ask(s) }, label = { Text(s) }) }
            }
        }
    }
}

// ============================================================================ Edit a past workout

