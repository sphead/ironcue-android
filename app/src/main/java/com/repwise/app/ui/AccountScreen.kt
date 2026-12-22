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
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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


/** Which part of settings a page shows (each row on Settings opens one). */
enum class AccountSection { LOOK, HEALTH, DATA, HELP, ACCOUNT;
    fun title(): String = when (this) {
        LOOK -> tr("Look and units"); HEALTH -> tr("Health"); DATA -> tr("Your data"); HELP -> tr("Help and legal"); ACCOUNT -> tr("Account")
    }
    companion object { fun of(s: String?): AccountSection = entries.firstOrNull { it.name.equals(s, ignoreCase = true) } ?: LOOK }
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
    CardRow(
        Icons.Filled.Replay, tr("Restore workouts from my posts"),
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
