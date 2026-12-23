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

