package com.repwise.app.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.repwise.app.MainViewModel
import com.repwise.app.engine.BadgeProgress
import com.repwise.app.engine.BestLift
import com.repwise.app.engine.EarnedBadge
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin

private var medalSheet: androidx.compose.ui.graphics.ImageBitmap? = null

/** A badge as a weight plate: iron, bronze, steel, red, gold. Not earned yet: grey and faded. */
@Composable
fun HexMedal(text: String, tier: Int, earned: Boolean, size: Dp = 64.dp) {
    val ctx = LocalContext.current
    val sheet = remember { medalSheet ?: BarbellArt.load(ctx, "med").also { medalSheet = it } }
    val grey = remember { androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) }) }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (sheet != null) Canvas(Modifier.size(size)) {
            val w = sheet.width / 5
            drawImage(sheet, androidx.compose.ui.unit.IntOffset(w * tier.coerceIn(0, 4), 0), androidx.compose.ui.unit.IntSize(w, sheet.height),
                dstSize = androidx.compose.ui.unit.IntSize(this.size.width.toInt(), this.size.height.toInt()),
                alpha = if (earned) 1f else 0.4f, colorFilter = if (earned) null else grey)
        }
        Text(
            text, color = if (earned) Color.White else Brand.Muted,
            style = com.repwise.app.ui.theme.numberStyle((size.value * if (text.length <= 2) 0.25f else if (text.length == 3) 0.19f else 0.15f).toInt().coerceAtLeast(9)),
            textAlign = TextAlign.Center, maxLines = 1,
            modifier = Modifier.offset(x = -size * 0.025f, y = -size * 0.015f),
        )
    }
}

internal fun dateText(ms: Long) = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

/** Your newest badges in one row, on You. */
@Composable
fun BadgeShelf(vm: MainViewModel, onAll: () -> Unit) {
    val trophies by vm.trophies.collectAsStateWithLifecycle()
    val t = trophies ?: return
    RedCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Badges"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onAll) { Text(tr("See all"), fontWeight = FontWeight.Bold) }
        }
        if (t.earned.isEmpty()) Text(tr("Finish a workout to earn your first badge."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
        else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            t.earned.take(5).forEach { b ->
                Box(Modifier.semantics { contentDescription = b.def.title() }) { HexMedal(b.def.medal(), b.def.tier, true, 56.dp) }
            }
        }
    }
}
