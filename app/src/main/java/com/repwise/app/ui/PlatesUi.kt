package com.repwise.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.repwise.app.engine.PlateLoad
import com.repwise.app.engine.PlateSetup
import com.repwise.app.engine.Plates
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand

/** The user's bar and plates, kept on the phone. */
object PlatePrefs {
    private const val NAME = "plates"

    fun load(ctx: Context): PlateSetup {
        val p = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        fun set(key: String, def: List<Double>) = p.getString(key, null)?.split(',')?.mapNotNull { it.toDoubleOrNull() }?.toSet() ?: def.toSet()
        return PlateSetup(
            barKg = p.getFloat("barKg", 20f).toDouble(),
            barLb = p.getFloat("barLb", 45f).toDouble(),
            plateKg = set("plateKg", Plates.KG),
            plateLb = set("plateLb", Plates.LB),
        )
    }

    fun save(ctx: Context, s: PlateSetup) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putFloat("barKg", s.barKg.toFloat()).putFloat("barLb", s.barLb.toFloat())
            .putString("plateKg", s.plateKg.joinToString(",")).putString("plateLb", s.plateLb.joinToString(","))
            .apply()
        Plates.setup = s
    }

    fun clear(ctx: Context) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().clear().apply()
        Plates.setup = PlateSetup()
    }
}

private fun n(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else v.toString()

/** Plates drawn to scale, one side of the bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateLoadView(load: PlateLoad) {
    val unit = Units.label
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("Bar {0} {1} + on EACH side:", n(load.bar), unit), style = MaterialTheme.typography.bodyMedium)
        if (load.perSide.isEmpty()) {
            Text(tr("No plates: just the bar."), style = MaterialTheme.typography.titleMedium)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val biggest = if (Units.lbs) 45.0 else 25.0
                load.perSide.forEach { p ->
                    Surface(shape = RoundedCornerShape(6.dp), color = Brand.Blue, modifier = Modifier.size(width = 32.dp, height = (40 + p / biggest * 60).dp)) {
                        Box(contentAlignment = Alignment.Center) { Text(n(p), color = Color.White, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
            Text(load.perSide.joinToString(" + ") { n(it) } + " $unit", style = MaterialTheme.typography.titleMedium)
        }
        if (!load.exact) {
            Text(
                tr("Can't make exactly {0} {1} with your plates; {2} {3} short. Use the closest you can.", n(load.total), unit, n(load.remainder), unit),
                style = MaterialTheme.typography.bodySmall, color = Brand.Down,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlateCalculatorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var setup by remember { mutableStateOf(PlatePrefs.load(context)) }
    val lbs = Units.lbs
    var text by remember { mutableStateOf(if (lbs) "135" else "60") }
    fun update(s: PlateSetup) { setup = s; PlatePrefs.save(context, s) }
    val shown = text.replace(',', '.').toDoubleOrNull()

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(tr("Plate calculator")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' || it == ',' }) text = v },
                label = { Text(tr("Total weight ({0})", Units.label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Card(Modifier.fillMaxWidth()) {
                Box(Modifier.padding(16.dp)) {
                    if (shown != null && shown > 0) PlateLoadView(Plates.load(Units.fromDisplay(shown), lbs, setup.bar(lbs), setup.plates(lbs)))
                    else Text(tr("Enter a weight."), color = Brand.Muted)
                }
            }
            Text(tr("YOUR BAR"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (lbs) Plates.BARS_LB else Plates.BARS_KG).forEach { b ->
                    FilterChip(
                        selected = setup.bar(lbs) == b,
                        onClick = { update(if (lbs) setup.copy(barLb = b) else setup.copy(barKg = b)) },
                        label = { Text("${n(b)} ${Units.label}") },
                    )
                }
            }
            Text(tr("YOUR PLATES"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (lbs) Plates.LB else Plates.KG).forEach { p ->
                    val have = p in (if (lbs) setup.plateLb else setup.plateKg)
                    FilterChip(
                        selected = have,
                        onClick = {
                            update(
                                if (lbs) setup.copy(plateLb = if (have) setup.plateLb - p else setup.plateLb + p)
                                else setup.copy(plateKg = if (have) setup.plateKg - p else setup.plateKg + p),
                            )
                        },
                        label = { Text("${n(p)} ${Units.label}") },
                    )
                }
            }
            Text(
                tr("Your bar and plates are also used for warm-ups and the plate helper during workouts."),
                style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
            )
        }
    }
}
