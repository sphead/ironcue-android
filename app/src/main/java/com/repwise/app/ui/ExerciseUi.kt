package com.repwise.app.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.repwise.app.MainViewModel
import com.repwise.app.data.ExerciseEntity
import com.repwise.app.engine.ExerciseDetail
import com.repwise.app.engine.ExerciseHowTo
import com.repwise.app.engine.I18n
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand

// ---------------------------------------------------------------- pictures

/** Decoded exercise pictures, kept small (thumbnails are decoded at 1/4 size). */
private object PoseCache {
    private val cache = LruCache<String, ImageBitmap>(120)
    fun get(context: android.content.Context, base: String, pose: String, small: Boolean): ImageBitmap? {
        val key = "$base/$pose/$small"
        cache.get(key)?.let { return it }
        val bmp = runCatching {
            context.assets.open("exercise_images/${base}_$pose.webp").use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = if (small) 4 else 1 })
            }
        }.getOrNull()?.asImageBitmap() ?: return null
        cache.put(key, bmp)
        return bmp
    }
}

/** Small start-position picture; your own exercises get their first letter instead. */
@Composable
fun ExerciseThumb(name: String, size: Dp = 44.dp) {
    val context = LocalContext.current
    val base = remember(name) { exerciseClipName(I18n.english(name)) }
    val img = remember(base) { PoseCache.get(context, base, "start", small = true) }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(Brand.Page),
        contentAlignment = Alignment.Center,
    ) {
        if (img != null) Image(img, contentDescription = null, modifier = Modifier.fillMaxSize())
        else Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = Brand.Muted)
    }
}

/** Start and end position side by side. */
@Composable
fun ExercisePoses(name: String) {
    val context = LocalContext.current
    val base = remember(name) { exerciseClipName(I18n.english(name)) }
    val start = remember(base) { PoseCache.get(context, base, "start", small = false) }
    val end = remember(base) { PoseCache.get(context, base, "peak", small = false) }
    if (start == null && end == null) return
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Holds (plank, carries) have a single picture: shown smaller and without a Start/End label.
        val single = start == null || end == null
        Row(Modifier.fillMaxWidth(if (single) 0.6f else 1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(tr("Start") to start, tr("End") to end).forEach { (label, img) ->
                if (img != null) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        img, contentDescription = if (single) tr("Demonstration of {0}", name) else tr("{0}: {1} position", name, label),
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)),
                    )
                    if (!single) Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Muted, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Text(tr("Illustration: RepDB (repdb.co)"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
    }
}

// ---------------------------------------------------------------- exercise page

/** Everything about one exercise: how to do it and your history with it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePage(vm: MainViewModel, exercise: ExerciseEntity, onDismiss: () -> Unit) {
    val st = remember(exercise.id) { vm.exerciseStats(exercise.id) }
    val how = remember(exercise.name) { ExerciseHowTo.forName(exercise.name) }
    var range by rememberSaveable { mutableStateOf(1) }   // 0 = 1M, 1 = 3M, 2 = 1Y, 3 = All
    val name = exercise.displayName
    val info = remember(exercise.id, exercise.name) { exercise.toInfo() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Brand.Page) {
            Column {
                TopAppBar(
                    title = { Text(name, maxLines = 1) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } },
                )
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            "${exercise.muscle.label} · ${info.gear.label}" + (if (info.timed) " · " + tr("Logged in seconds") else ""),
                            style = MaterialTheme.typography.bodyMedium, color = Brand.Muted,
                        )
                    }
                    item { ExercisePoses(exercise.name) }

                    // How to
                    item {
                        PageCard {
                            if (how == null) {
                                Text(tr("This is your own exercise, so there are no instructions. Move with control and stop if anything hurts."), style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Caps(tr("How to do it"))
                                Text(how.setup, style = MaterialTheme.typography.bodyMedium)
                                how.cues.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                                Text(tr("Avoid: {0}", how.mistake), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                            }
                        }
                    }

                    if (st.totalSets == 0) {
                        item {
                            PageCard {
                                Caps(tr("Your history"))
                                Text(tr("You haven't done this exercise yet. Your records and charts will show here."), style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                            }
                        }
                    } else {
                        // Numbers
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!st.bodyweightOnly) {
                                    Tile(tr("Best estimated max"), Units.w(st.bestMaxKg), Modifier.weight(1f))
                                    Tile(tr("Heaviest set"), st.heaviest?.let { "${Units.w(it.weightKg)} × ${it.reps}" } ?: "–", Modifier.weight(1f))
                                } else {
                                    Tile(
                                        if (info.timed) tr("Longest") else tr("Most reps"),
                                        st.mostReps?.reps?.let { if (info.timed) tr("{0} s", it) else it.toString() } ?: "–", Modifier.weight(1f),
                                    )
                                    Tile(tr("Sets done"), st.totalSets.toString(), Modifier.weight(1f))
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Tile(tr("Workouts"), st.sessions.size.toString(), Modifier.weight(1f))
                                if (!st.bodyweightOnly) Tile(tr("Total lifted"), Units.whole(st.totalVolumeKg), Modifier.weight(1f))
                                else Tile(tr("Last done"), fmtDate(st.sessions.first().at), Modifier.weight(1f))
                            }
                        }

                        // Chart
                        if (st.maxSeries.size >= 2) item {
                            PageCard {
                                Caps(tr("Estimated max over time"))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(tr("1M"), tr("3M"), tr("1Y"), tr("All")).forEachIndexed { i, l ->
                                        FilterChip(selected = range == i, onClick = { range = i }, label = { Text(l) })
                                    }
                                }
                                val pts = ExerciseDetail.window(st.maxSeries, System.currentTimeMillis(), listOf(30, 90, 365, null)[range])
                                if (pts.size >= 2) {
                                    LineChart(pts, Modifier.fillMaxWidth().height(170.dp))
                                    val first = pts.first().value
                                    val last = pts.last().value
                                    val diff = last - first
                                    Text(
                                        tr("{0} → {1} ({2})", Units.w(first), Units.w(last), (if (diff >= 0) "+" else "−") + Units.w(kotlin.math.abs(diff))),
                                        style = MaterialTheme.typography.labelLarge, color = Brand.Blue,
                                    )
                                } else {
                                    Text(tr("Not enough sessions in this period."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                            }
                        }

                        // Records by reps
                        if (st.repRecords.isNotEmpty()) item {
                            PageCard {
                                Caps(tr("Your records"))
                                st.repRecords.forEach { r ->
                                    Row(Modifier.fillMaxWidth()) {
                                        Text(tr("{0} reps", r.reps), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        Text(Units.w(r.weightKg), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Spacer(Modifier.size(12.dp))
                                        Text(fmtDate(r.startedAt), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                    }
                                }
                            }
                        }

                        // Past sessions
                        item { Caps(tr("Past workouts")) }
                        items(st.sessions.take(50), key = { it.workoutId }) { d ->
                            PageCard {
                                Row(Modifier.fillMaxWidth()) {
                                    Text(fmtDate(d.at), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    if (d.bestMaxKg > 0) Text(tr("est. max {0}", Units.w(d.bestMaxKg)), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                                Text(
                                    d.sets.joinToString("   ") {
                                        if (info.timed) tr("{0} s", it.reps) else if (it.weightKg > 0) "${Units.w(it.weightKg)} × ${it.reps}" else tr("{0} reps", it.reps)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                    item {
                        Text(
                            tr("General guidance only, not a substitute for in-person coaching. Stop if you feel pain."),
                            style = MaterialTheme.typography.bodySmall, color = Brand.Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Brand.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
private fun Caps(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(16.dp), color = Brand.Card, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Brand.Muted)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Brand.Ink)
        }
    }
}

/** Sets or reps: label, value, and well-spaced − / + buttons. */
@Composable
fun StepperRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, minusEnabled: Boolean = true, plusEnabled: Boolean = true) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted, modifier = Modifier.weight(1f))
        StepButton("−", tr("Less"), minusEnabled, onMinus)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp))
        StepButton("+", tr("More"), plusEnabled, onPlus)
    }
}

@Composable
private fun StepButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, enabled = enabled, shape = CircleShape,
        color = Brand.Page, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.Line),
        modifier = Modifier.size(44.dp).semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, style = MaterialTheme.typography.titleLarge, color = if (enabled) Brand.Ink else Brand.Muted)
        }
    }
}
