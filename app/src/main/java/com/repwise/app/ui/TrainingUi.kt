package com.repwise.app.ui

import com.repwise.app.engine.tr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.repwise.app.R
import com.repwise.app.ShareSummary
import com.repwise.app.Celebration
import com.repwise.app.engine.ExerciseHowTo
import com.repwise.app.engine.Plates
import com.repwise.app.engine.Units
import com.repwise.app.engine.WarmupSet
import com.repwise.app.model.EquipType
import com.repwise.app.model.Muscle
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Focus
import com.repwise.app.ui.theme.numberStyle
import java.io.File

// ---------------------------------------------------------------- warm-ups (workout focus card)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarmupStrip(warmups: List<WarmupSet>, key: Long) {
    val done = remember(key) { mutableStateListOf<Int>() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(tr("WARM-UP FIRST · doesn't count toward your sets"), color = Focus.Muted, style = MaterialTheme.typography.labelSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            warmups.forEachIndexed { i, w ->
                val on = i in done
                val label = (if (i == 0 && w.weightKg <= 21.0 && w.reps == 10) tr("Bar") else Units.num(w.weightKg)) + " × ${w.reps}"
                Surface(
                    onClick = { if (on) done.remove(i) else done.add(i) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (on) Focus.Done else Focus.Control,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .semantics { contentDescription = tr("Warm-up {0}{1}", label, if (on) tr(", done") else "") },
                ) {
                    Text(
                        (if (on) "✓ " else "") + label,
                        color = if (on) Focus.Bg else Focus.Text,
                        style = numberStyle(18),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- how-to

/** res/raw file name for an exercise clip: "Barbell Bench Press" → ex_barbell_bench_press (same rule as iOS). */
fun exerciseClipName(englishName: String): String =
    "ex_" + englishName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

/** Looping, muted exercise demo if a clip is bundled in res/raw; nothing otherwise.
 *  Clips are Ironcue's own animations (shared/media/anim). Some exercises also ship a front view (…_front). */
@Composable
fun ExerciseClip(name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val english = com.repwise.app.engine.I18n.english(name)
    @Suppress("DiscouragedApi")
    fun raw(file: String) = context.resources.getIdentifier(file, "raw", context.packageName)
    val sideId = remember(english) { raw(exerciseClipName(english)) }
    val frontId = remember(english) { raw(exerciseClipName(english) + "_front") }
    if (sideId == 0 && frontId == 0) return
    var front by rememberSaveable(english) { mutableStateOf(false) }
    val resId = if ((front && frontId != 0) || sideId == 0) frontId else sideId
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        key(resId) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    android.widget.VideoView(ctx).apply {
                        setVideoURI(android.net.Uri.parse("android.resource://${ctx.packageName}/$resId"))
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            mp.setVolume(0f, 0f)
                            start()
                        }
                        contentDescription = tr("Demonstration of {0}", name)
                    }
                },
                modifier = Modifier.size(240.dp),
                onRelease = { it.stopPlayback() },
            )
        }
        if (sideId != 0 && frontId != 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !front, onClick = { front = false }, label = { Text(tr("Side view")) })
                FilterChip(selected = front, onClick = { front = true }, label = { Text(tr("Front view")) })
            }
        }
    }
}

@Composable
fun HowToDialog(name: String, onDismiss: () -> Unit) {
    val h = ExerciseHowTo.forName(name)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExerciseClip(name)
                if (h == null) {
                    Text(tr("This is your own exercise, so there are no instructions. Move with control and stop if anything hurts."))
                } else {
                    Text(tr("Set up"), style = MaterialTheme.typography.titleSmall)
                    Text(h.setup)
                    Text(tr("Key points"), style = MaterialTheme.typography.titleSmall)
                    h.cues.forEach { Text("• $it") }
                    Text(tr("Avoid"), style = MaterialTheme.typography.titleSmall)
                    Text(h.mistake)
                }
                Text(
                    tr("General guidance only, not a substitute for in-person coaching. Stop if you feel pain."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Got it")) } },
    )
}

// ---------------------------------------------------------------- plate calculator

@Composable
fun PlatesDialog(weightKg: Double, onDismiss: () -> Unit) {
    val load = Plates.load(weightKg)
    val unit = Units.label
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Load {0} {1}", fmtKg(load.total), unit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Bar {0} {1} + on EACH side:", fmtKg(load.bar), unit), style = MaterialTheme.typography.bodyMedium)
                if (load.perSide.isEmpty()) {
                    Text(tr("No plates: just the bar."), style = MaterialTheme.typography.titleMedium)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        load.perSide.forEach { p ->
                            val h = (40 + p / (if (Units.lbs) 45.0 else 25.0) * 60).dp
                            Surface(shape = RoundedCornerShape(6.dp), color = Brand.Blue, modifier = Modifier.size(width = 30.dp, height = h)) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                    Text(fmtKg(p), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Text(load.perSide.joinToString(" + ") { fmtKg(it) } + " $unit", style = MaterialTheme.typography.titleMedium)
                }
                if (!load.exact) {
                    Text(
                        tr("Can't make exactly {0} {1} with standard plates; {2} {3} short. Use the closest you can.", fmtKg(load.total), unit, fmtKg(load.remainder), unit),
                        style = MaterialTheme.typography.bodySmall,
                        color = Brand.Down,
                    )
                }
                Text(
                    if (Units.lbs) tr("Assumes a 45 lb bar and 45/35/25/10/5/2.5 lb plates.")
                    else tr("Assumes a 20 kg bar and 25/20/15/10/5/2.5/1.25 kg plates."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Brand.Muted,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } },
    )
}

// ---------------------------------------------------------------- custom exercises

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomExerciseDialog(
    onSave: (name: String, muscle: Muscle, equip: EquipType, compound: Boolean, onError: (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf(Muscle.CHEST) }
    var equip by remember { mutableStateOf(EquipType.DUMBBELL) }
    var compound by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Create an exercise")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text(tr("Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(tr("Main muscle"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Muscle.entries.forEach { m -> FilterChip(selected = muscle == m, onClick = { muscle = m }, label = { Text(m.label) }) }
                }
                Text(tr("Equipment"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EquipType.entries.forEach { e ->
                        FilterChip(selected = equip == e, onClick = { equip = e }, label = { Text(e.name.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Uses several joints"), style = MaterialTheme.typography.bodyMedium)
                        Text(tr("Like a press, row or squat (not a curl or raise)"), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                    }
                    Switch(checked = compound, onCheckedChange = { compound = it })
                }
                error?.let { Text(it, color = Brand.Down, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, muscle, equip, compound) { error = it } }) { Text(tr("Add")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}

// ---------------------------------------------------------------- personal-record celebration + share

@Composable
fun CelebrationDialog(c: Celebration, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (c.records.isEmpty()) tr("Workout saved") else tr("🎉 New personal {0}!", if (c.records.size == 1) tr("record") else tr("records"))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (c.records.isEmpty()) {
                    Text("${c.share.title} · ${c.share.subtitle}")
                    Text(tr("Nice work. Your coach has updated the next session."), color = Brand.Muted)
                } else {
                    c.records.forEach { Text("★ ${it.text}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
                    Text(tr("Your coach has updated the next session."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } },
        dismissButton = { TextButton(onClick = { shareWorkout(context, c.share) }) { Text(tr("Share")) } },
    )
}

/** Draws a branded summary card and opens the Android share sheet (Instagram, WhatsApp, …). */
fun shareWorkout(context: Context, s: ShareSummary) {
    val w = 1080
    val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(Brand.Blue.toArgb())
    fun font(id: Int) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    val heavy = font(R.font.jakarta_800)
    val regular = font(R.font.jakarta_400)
    val numbers = font(R.font.barlow_condensed_700)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }

    // Logo mark
    val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    c.drawRoundRect(RectF(80f, 80f, 200f, 200f), 34f, 34f, mark)
    // Dumbbell, same shape as the launcher icon (108-unit grid), scaled into the 120 px tile.
    val blue = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Brand.Blue.toArgb() }
    val k = 120f / 108f
    listOf(
        floatArrayOf(24f, 40f, 32f, 68f), floatArrayOf(34f, 34f, 42f, 74f), floatArrayOf(66f, 34f, 74f, 74f),
        floatArrayOf(76f, 40f, 84f, 68f), floatArrayOf(42f, 50f, 66f, 58f),
    ).forEach { r -> c.drawRect(80f + r[0] * k, 80f + r[1] * k, 80f + r[2] * k, 80f + r[3] * k, blue) }
    p.typeface = heavy
    p.color = android.graphics.Color.WHITE; p.textSize = 60f
    c.drawText(tr("Ironcue"), 230f, 162f, p)

    var y = 340f
    p.textSize = 92f; p.typeface = heavy
    c.drawText(s.title.take(22), 80f, y, p)
    y += 80f
    p.typeface = numbers; p.textSize = 64f; p.alpha = 220
    c.drawText(s.subtitle, 80f, y, p)
    p.alpha = 255
    y += 90f

    p.typeface = regular; p.textSize = 44f
    s.lines.forEach { line ->
        c.drawText(line.take(42), 80f, y, p)
        y += 64f
    }
    if (s.records.isNotEmpty()) {
        y += 30f
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(40, 255, 255, 255) }
        val boxH = 90f + s.records.size.coerceAtMost(4) * 60f
        c.drawRoundRect(RectF(60f, y - 60f, (w - 60).toFloat(), y - 60f + boxH), 30f, 30f, box)
        p.typeface = heavy; p.textSize = 46f
        c.drawText(tr("★ New personal records"), 90f, y, p)
        y += 64f
        p.typeface = regular; p.textSize = 38f
        s.records.take(4).forEach { r -> c.drawText(r.take(48), 90f, y, p); y += 60f }
    }
    p.typeface = regular; p.textSize = 34f; p.alpha = 200
    c.drawText(tr("Planned by my AI coach · Ironcue"), 80f, (h - 80).toFloat(), p)

    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, "ironcue-workout.png")
    file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, tr("Share workout")))
}

// ---------------------------------------------------------------- small shared bits

@Composable
fun ProBadge(modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = Brand.BlueSoft, border = BorderStroke(1.dp, Brand.BlueBorder), modifier = modifier) {
        Text("PRO", color = Brand.BlueInk, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}
