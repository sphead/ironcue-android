package com.repwise.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.repwise.app.MainViewModel
import com.repwise.app.engine.CsvImport
import com.repwise.app.engine.ExerciseCatalog
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Import workout history from a CSV (another app's export, or Ironcue's own). Returns a function that opens
 * the file picker; the review (units, exercise matches) and the import itself happen here.
 */
@Composable
fun rememberCsvImport(vm: MainViewModel, onFinished: (Int) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var parsed by remember { mutableStateOf<CsvImport.Parsed?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Int?>(null) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { s ->
                        val out = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(64 * 1024)
                        while (true) {
                            val n = s.read(chunk)
                            if (n < 0) break
                            out.write(chunk, 0, n)
                            if (out.size() > CsvImport.MAX_BYTES) throw CsvImport.ImportError(CsvImport.Reason.TOO_BIG)
                        }
                        out.toByteArray()
                    } ?: throw CsvImport.ImportError(CsvImport.Reason.EMPTY)
                    CsvImport.parse(String(bytes, Charsets.UTF_8), ZoneId.systemDefault())
                }
            }
            busy = false
            result.onSuccess { parsed = it }.onFailure { e ->
                error = when ((e as? CsvImport.ImportError)?.reason) {
                    CsvImport.Reason.TOO_BIG -> tr("That file is too big to import.")
                    CsvImport.Reason.EMPTY -> tr("That file is empty.")
                    else -> tr("That file doesn't look like a workout export. Export your workouts as CSV from your other app, then try again.")
                }
            }
        }
    }

    parsed?.let { p ->
        ImportReview(
            p, defaultLbs = vm.useLbs.value,
            onImport = { mapping, lbs ->
                busy = true
                parsed = null
                vm.importCsv(p, mapping, lbs) { n -> busy = false; done = n; onFinished(n) }
            },
            onCancel = { parsed = null },
        )
    }
    if (busy) {
        Dialog(onDismissRequest = {}) {
            Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card) {
                Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.height(28.dp))
                    Text(tr("Reading your workouts…"), Modifier.padding(start = 16.dp))
                }
            }
        }
    }
    error?.let {
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text(tr("Couldn't import")) },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { error = null }) { Text(tr("OK")) } },
        )
    }
    done?.let { n ->
        AlertDialog(
            onDismissRequest = { done = null },
            title = { Text(tr("Import finished")) },
            text = {
                Text(if (n > 0) tr("Added {0} workouts. Your coach now uses them for your weights.", n)
                else tr("Nothing new to add. These workouts are already in Ironcue."))
            },
            confirmButton = { TextButton(onClick = { done = null }) { Text(tr("OK")) } },
        )
    }
    return { pick.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/csv", "application/vnd.ms-excel", "*/*")) }
}

/** First-time setup: offer to bring in history from another app before the setup questions. */
@Composable
fun ImportOffer(vm: MainViewModel, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val launch = rememberCsvImport(vm) { onContinue() }
    Column(modifier.fillMaxSize().background(Brand.Page).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(tr("Coming from another app?"), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))
        Text(
            tr("Import your workout history from a CSV export, and your coach starts with your real weights instead of guessing."),
            style = MaterialTheme.typography.bodyLarge, color = Brand.Muted,
        )
        Spacer(Modifier.height(8.dp))
        Text(tr("Most workout apps can export a CSV in their settings."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        Spacer(Modifier.height(28.dp))
        Button(onClick = launch, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Import a CSV file")) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Skip for now")) }
        Text(tr("You can also import later in Account → Your data."), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
    }
}
