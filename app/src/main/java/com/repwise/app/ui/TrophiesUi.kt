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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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

private fun dateText(ms: Long) = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

/** Progress tab: badges earned and your best lifts, one tap away. */
@Composable
fun TrophiesCard(vm: MainViewModel, onOpen: () -> Unit) {
    val trophies by vm.trophies.collectAsStateWithLifecycle()
    val t = trophies ?: return
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val latest = t.earned.firstOrNull()
            if (latest != null) HexMedal(latest.def.medal(), latest.def.tier, true, 56.dp)
            else HexMedal("1", 0, false, 56.dp)
            Column(Modifier.weight(1f)) {
                Text(tr("Records and badges"), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (latest == null) tr("Finish a workout to earn your first badge.")
                    else tr("{0} badges · latest: {1}", t.earned.size, latest.def.title()),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }
            Text("›", style = MaterialTheme.typography.headlineSmall, color = Brand.Muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TrophiesScreen(vm: MainViewModel, onBack: (() -> Unit)?) {
    val trophies by vm.trophies.collectAsStateWithLifecycle()
    val best by vm.bestLifts.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<EarnedBadge?>(null) }
    val context = LocalContext.current
    var group by remember { mutableStateOf<com.repwise.app.engine.MuscleGroup?>(null) }
    val exs by vm.exercises.collectAsStateWithLifecycle()
    val muscleOf = remember(exs) { exs.associate { it.id to it.muscle } }

    Column(Modifier.fillMaxSize()) {
        if (onBack != null) TopAppBar(
            title = { Text(tr("Records and badges")) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back")) } },
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val t = trophies
            if (t != null) {
                item { Text(tr("BADGES"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted) }
                if (t.earned.isEmpty()) {
                    item { Text(tr("Finish a workout to earn your first badge."), color = Brand.Muted) }
                } else {
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            t.earned.forEach { b ->
                                Column(
                                    Modifier.width(96.dp).clickable { open = b }.semantics { contentDescription = b.def.title() },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    HexMedal(b.def.medal(), b.def.tier, true, 92.dp)
                                    Spacer(Modifier.size(6.dp))
                                    Text(b.def.title(), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
                                }
                            }
                        }
                    }
                }
                if (t.next.isNotEmpty()) {
                    item { Text(tr("UP NEXT"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(top = 8.dp)) }
                    items(t.next, key = { it.def.id }) { NextBadgeRow(it) }
                }
            }
            item { Text(tr("RECORDS WALL · {0}", best.size), style = MaterialTheme.typography.labelSmall, color = Brand.Muted, modifier = Modifier.padding(top = 8.dp)) }
            if (best.isEmpty()) item { Text(tr("Your best set on every exercise shows up here."), color = Brand.Muted) }
            else {
                val top = com.repwise.app.engine.RecordsWall.top3(best)
                if (top.isNotEmpty()) item(key = "top3") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        top.forEach { r ->
                            Surface(
                                onClick = { ShareCards.shareRecord(context, r) },
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                                color = Color(0xFF2A2312), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF5A4718)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(r.name.uppercase(), color = Color(0xFFF5B83D), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    Text(Units.w(r.weightKg), color = Color.White, style = com.repwise.app.ui.theme.numberStyle(24), maxLines = 1)
                                    Text("× ${r.reps}", color = Color(0xFFA3A7AF), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                item(key = "showTop") {
                    val showTop by vm.showTopLifts.collectAsStateWithLifecycle()
                    LaunchedEffect(best) { if (showTop) vm.setShowTopLifts(true) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Show my top 3 on my public profile"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        androidx.compose.material3.Switch(checked = showTop, onCheckedChange = { vm.setShowTopLifts(it) })
                    }
                }
                item(key = "groups") {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.FilterChip(selected = group == null, onClick = { group = null }, label = { Text(tr("All")) })
                        com.repwise.app.engine.Radar.axes.forEach { g ->
                            androidx.compose.material3.FilterChip(selected = group == g, onClick = { group = g }, label = { Text(g.label) })
                        }
                    }
                }
                val now = System.currentTimeMillis()
                items(com.repwise.app.engine.RecordsWall.list(best, muscleOf, group), key = { it.exerciseId }) { r ->
                    BestLiftRow(r, com.repwise.app.engine.RecordsWall.isNew(r, now)) { ShareCards.shareRecord(context, r) }
                }
            }
        }
    }
    open?.let { b -> BadgeDialog(b, onShare = { ShareCards.shareBadge(context, b) }, onDismiss = { open = null }) }
}

@Composable
private fun NextBadgeRow(p: BadgeProgress) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HexMedal(p.def.medal(), p.def.tier, false, 68.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(p.def.title(), style = MaterialTheme.typography.bodyLarge)
                LinearProgressIndicator(progress = { p.fraction }, modifier = Modifier.fillMaxWidth())
                Text(progressText(p), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
            }
        }
    }
}

private fun progressText(p: BadgeProgress): String = when (p.def.kind) {
    com.repwise.app.engine.BadgeKind.VOLUME, com.repwise.app.engine.BadgeKind.PLATE_CLUB ->
        tr("{0} of {1}", Units.whole(p.current), Units.whole(p.target))
    else -> tr("{0} of {1}", p.current.toLong(), p.target.toLong())
}

@Composable
private fun BestLiftRow(r: BestLift, isNew: Boolean = false, onShare: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (isNew) "★ " + r.name + " · " + tr("New") else r.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (r.bodyweightOnly) tr("{0} reps · {1}", r.reps, dateText(r.at))
                    else tr("{0} × {1} · est. max {2} · {3}", Units.w(r.weightKg), r.reps, Units.w(r.bestMaxKg), dateText(r.at)),
                    style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                )
            }
            IconButton(onClick = onShare) { Icon(Icons.Filled.Share, contentDescription = tr("Share {0}", r.name), tint = Brand.Link) }
        }
    }
}

@Composable
fun BadgeDialog(b: EarnedBadge, onShare: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { HexMedal(b.def.medal(), b.def.tier, true, 150.dp) },
        title = { Text(b.def.title(), textAlign = TextAlign.Center) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(b.def.description(), textAlign = TextAlign.Center)
                Spacer(Modifier.size(8.dp))
                Text(tr("Earned {0}", dateText(b.earnedAt)), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onShare) { Icon(Icons.Filled.Share, contentDescription = null); Spacer(Modifier.size(6.dp)); Text(tr("Share")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } },
    )
}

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
