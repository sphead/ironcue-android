package com.repwise.app.ui

import com.repwise.app.engine.tr

import com.repwise.app.engine.Units
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.E1rmPoint
import com.repwise.app.engine.Forecast
import com.repwise.app.engine.WeeklyReview
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val shortDate get() = DateTimeFormatter.ofPattern(dayPattern(), Locale(com.repwise.app.engine.I18n.lang)).withZone(ZoneId.systemDefault())

internal fun pctChange(now: Double, before: Double): String {
    if (before <= 0) return ""
    val pct = ((now - before) / before * 100).roundToInt()
    return if (pct >= 0) "+$pct%" else "$pct%"
}

@Composable
internal fun ForecastText(f: Forecast) {
    val rate = String.format(Locale.US, "%+.1f", Units.toDisplay(f.kgPerWeek)) + " " + Units.label
    val text = when {
        f.flat -> tr("Trend is flat. If it stays this way the coach will deload; you can also swap to a variation for a few weeks.")
        f.milestone != null && f.etaMillis != null ->
            tr("At this pace ({0}/week): {1} estimated max around {2}.", rate, Units.w(f.milestone), shortDate.format(Instant.ofEpochMilli(f.etaMillis)))
        f.milestone != null -> tr("At this pace ({0}/week), {1} is more than a year away.", rate, Units.w(f.milestone))
        else -> tr("Trend: {0}/week.", rate)
    }
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (f.flat) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Estimated max over time. */
@Composable
internal fun LineChart(points: List<E1rmPoint>, modifier: Modifier = Modifier) = TrendChart(points.map { it.value }, modifier)
