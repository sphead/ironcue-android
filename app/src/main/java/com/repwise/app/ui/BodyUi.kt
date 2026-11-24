package com.repwise.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.BodyLog
import com.repwise.app.engine.BodyMetric
import com.repwise.app.engine.ChartPoint
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private fun day(ms: Long) = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

private fun changeText(metric: BodyMetric, change: Double?): String? = change?.let {
    val sign = if (it > 0) "+" else if (it < 0) "−" else "±"
    tr("{0} in 30 days", sign + BodyLog.format(metric, kotlin.math.abs(it)))
}

/** Progress tab: latest bodyweight (or an invitation to log it). */
@Composable
fun BodyCard(vm: MainViewModel, onOpen: () -> Unit) {
    val log by vm.bodyLog.collectAsStateWithLifecycle()
    val latest = BodyLog.latest(log, BodyMetric.WEIGHT)
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Body"), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (latest == null) tr("Log your bodyweight and measurements to see the trend.")
                    else listOfNotNull(BodyLog.format(BodyMetric.WEIGHT, latest.value), changeText(BodyMetric.WEIGHT, BodyLog.change(log, BodyMetric.WEIGHT, 30, System.currentTimeMillis()))).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }
            Text("›", style = MaterialTheme.typography.headlineSmall, color = Brand.Muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BodyScreen(vm: MainViewModel, onBack: () -> Unit) {
    val log by vm.bodyLog.collectAsStateWithLifecycle()
    var metricName by rememberSaveable { mutableStateOf(BodyMetric.WEIGHT.name) }
    val metric = BodyMetric.valueOf(metricName)
    var adding by remember { mutableStateOf(false) }
    val series = BodyLog.series(log, metric)

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(tr("Body")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BodyMetric.entries.forEach { m -> FilterChip(selected = m == metric, onClick = { metricName = m.name }, label = { Text(m.label) }) }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val last = series.lastOrNull()
                        Text(metric.label, style = MaterialTheme.typography.labelLarge, color = Brand.Muted)
                        Text(last?.let { BodyLog.format(metric, it.value) } ?: tr("Nothing logged yet"), style = MaterialTheme.typography.headlineMedium)
                        changeText(metric, BodyLog.change(log, metric, 30, System.currentTimeMillis()))?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                        }
                        if (series.size >= 2) {
                            ValueChart(
                                series.takeLast(30).map { ChartPoint(it.takenAt, metric.toDisplay(it.value)) },
                                bars = false, target = null, modifier = Modifier.fillMaxWidth().height(160.dp), fromZero = false,
                            )
                        } else if (series.size == 1) {
                            Text(tr("Log one more to see the trend."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                        }
                        Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Text(tr("Log {0}", metric.label.lowercase()), Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
            if (series.isNotEmpty()) item { Text(tr("HISTORY"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted) }
            items(series.reversed(), key = { it.id }) { e ->
                Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(day(e.takenAt), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(BodyLog.format(metric, e.value), style = MaterialTheme.typography.bodyLarge)
                    IconButton(onClick = { vm.deleteBody(e.id) }) { Icon(Icons.Filled.Delete, contentDescription = tr("Delete"), tint = Brand.Muted) }
                }
            }
            item {
                Text(
                    tr("Stays on your phone. Logging a bodyweight also keeps your starting-weight estimates current."),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
    if (adding) AddBodyDialog(vm, metric) { adding = false }
}

@Composable
private fun AddBodyDialog(vm: MainViewModel, metric: BodyMetric, onDone: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var takenAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(tr("Log {0}", metric.label.lowercase())) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' || it == ',' }) { text = v; error = null } },
                    label = { Text("${metric.label} (${metric.unit()})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                )
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = takenAt }
                    android.app.DatePickerDialog(context, { _, y, m, d ->
                        takenAt = Calendar.getInstance().apply { set(y, m, d, 9, 0) }.timeInMillis
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).apply {
                        datePicker.maxDate = System.currentTimeMillis()
                    }.show()
                }) { Text(day(takenAt)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = vm.addBody(metric, text.replace(',', '.').toDoubleOrNull(), takenAt)
                if (error == null) onDone()
            }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(tr("Cancel")) } },
    )
}
