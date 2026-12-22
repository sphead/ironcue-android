package com.repwise.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.I18n
import com.repwise.app.engine.ProReminder
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Right after the first sign-in: nothing is backed up until this is answered. Both answers look the same on purpose. */
@Composable
fun BackupChoiceScreen(onAnswer: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().background(Brand.Page).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(tr("Back up your workouts?"), style = MaterialTheme.typography.headlineMedium)
        Text(tr("We can keep a copy in your Ironcue account, so you don't lose your workouts if you lose or change your phone. If you've backed up before, this also brings them back."),
            style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("What we'd keep"), style = MaterialTheme.typography.titleSmall)
                listOf(
                    tr("Your workouts, sets, routines and weight feedback"),
                    tr("Your training profile, with your name, sex, age and bodyweight if you entered them"),
                ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                Text(tr("Never: your body measurements or health check answers."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
        Spacer(Modifier.heightIn(min = 4.dp))
        OutlinedButton(onClick = { onAnswer(true) }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(tr("Yes, back up"), style = MaterialTheme.typography.titleMedium)
        }
        OutlinedButton(onClick = { onAnswer(false) }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(tr("No, keep them on this phone"), style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("You can change this any time in Account → Backup."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
    }
}

/** Title and text of the renewal reminder (the card and the notification say the same). */
fun proReminderText(p: ProReminder.Plan): Pair<String, String> {
    val date = Instant.ofEpochMilli(p.endsAt).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale(I18n.lang)))
    val body = p.price?.let {
        tr("Your current Pro period ends on {0}. After that it's {1} a {2}, unless you cancel before.", date, it, if (p.yearly) tr("year") else tr("month"))
    } ?: tr("Your current Pro period ends on {0}. It then renews, unless you cancel before. Google Play shows the price.", date)
    return tr("Pro renews on {0}", date) to body
}

/** Home: Pro is about to renew. Also keeps the phone notification up to date. */
@Composable
fun ProRenewalCard(vm: MainViewModel) {
    val plan by vm.proRenewal.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pro", android.content.Context.MODE_PRIVATE) }
    var closed by remember { mutableStateOf(prefs.getString("reminderClosed", null)) }
    LaunchedEffect(plan) {
        val p = plan
        val at = ProReminder.notifyAt(p, System.currentTimeMillis())
        val (title, body) = if (p != null && at != null) proReminderText(p) else "" to ""
        com.repwise.app.notify.Notifier.scheduleProRenewal(context.applicationContext, at, title, body)
    }
    val p = plan ?: return
    if (!ProReminder.due(p, System.currentTimeMillis()) || closed == ProReminder.key(p)) return
    val (title, body) = proReminderText(p)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(
                            "https://play.google.com/store/account/subscriptions?sku=${com.repwise.app.billing.ProBilling.PRODUCT_ID}&package=${context.packageName}",
                        )))
                    }
                }) { Text(tr("Manage or cancel")) }
                TextButton(onClick = { closed = ProReminder.key(p); prefs.edit().putString("reminderClosed", closed).apply() }) { Text(tr("Got it")) }
            }
        }
    }
}
