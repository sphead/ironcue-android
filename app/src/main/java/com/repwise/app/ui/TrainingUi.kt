package com.repwise.app.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.EmojiEvents
import com.repwise.app.ui.theme.brandPage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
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
import androidx.core.content.ContextCompat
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
                        color = if (on) (if (Focus.isDark) Focus.Bg else androidx.compose.ui.graphics.Color.White) else Focus.Text,
                        style = numberStyle(18),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

/** Warm-ups folded into one row ("Warm-up · 3 sets, not counted"); tap to show the chips. */
@Composable
fun WarmupToggle(warmups: List<WarmupSet>, key: Long) {
    var open by remember(key) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = { open = !open },
            shape = RoundedCornerShape(12.dp),
            color = Focus.Control,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                .semantics { contentDescription = tr("Warm-up") + ", " + tr("{0} sets, not counted", warmups.size) + ". " + if (open) tr("Hides the warm-up sets") else tr("Shows the warm-up sets") },
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Warm-up"), color = Focus.Text, style = MaterialTheme.typography.labelLarge)
                Text(" · " + tr("{0} sets, not counted", warmups.size), color = Focus.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text(if (open) "▴" else "▾", color = Focus.Muted)
            }
        }
        if (open) WarmupStrip(warmups, key)
    }
}

// ---------------------------------------------------------------- how-to

/** File name for an exercise's pictures: "Barbell Bench Press" → ex_barbell_bench_press (same rule as iOS). */
fun exerciseClipName(englishName: String): String =
    "ex_" + englishName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

/**
 * The exercise's start and peak positions, switching every second so you see the movement.
 * Pictures are RepDB's (downloaded at build time into assets/exercise_images; credit shown under them).
 * Nothing is shown for exercises without pictures (your own exercises).
 */
@Composable
fun ExerciseClip(name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val base = remember(name) { exerciseClipName(com.repwise.app.engine.I18n.english(name)) }
    val frames = remember(base) {
        listOf("start", "peak").mapNotNull { pose ->
            runCatching {
                context.assets.open("exercise_images/${base}_$pose.webp").use { android.graphics.BitmapFactory.decodeStream(it) }
            }.getOrNull()?.asImageBitmap()
        }
    }
    if (frames.isEmpty()) return
    var i by remember(base) { mutableStateOf(0) }
    LaunchedEffect(base, frames.size) {
        while (frames.size > 1) { kotlinx.coroutines.delay(1000); i = (i + 1) % frames.size }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        androidx.compose.animation.Crossfade(targetState = i, animationSpec = androidx.compose.animation.core.tween(350), label = "pose") { k ->
            androidx.compose.foundation.Image(
                frames[k], contentDescription = tr("Demonstration of {0}", name),
                modifier = Modifier.size(240.dp).clip(RoundedCornerShape(14.dp)),
            )
        }
        Text(tr("Illustration: RepDB (repdb.co)"), style = MaterialTheme.typography.labelSmall, color = Brand.Muted)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Load {0} {1}", fmtKg(load.total), Units.label)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PlateLoadView(load)
                Text(tr("Uses your bar and plates from Account → Plate calculator."), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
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
fun CelebrationDialog(c: Celebration, onPost: (() -> Unit)? = null, vm: com.repwise.app.MainViewModel? = null, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val title = when {
        c.facts?.leveledUp == true -> tr("🎉 Level {0}!", c.facts.levelAfter.level)
        c.badges.isNotEmpty() && c.records.isNotEmpty() -> tr("🎉 New records and badges!")
        c.badges.isNotEmpty() -> if (c.badges.size == 1) tr("🎉 New badge!") else tr("🎉 New badges!")
        c.records.isNotEmpty() -> tr("🎉 New personal {0}!", if (c.records.size == 1) tr("record") else tr("records"))
        else -> tr("Workout done")
    }
    val goal = vm?.weekGoal?.collectAsStateWithLifecycle()?.value
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().brandPage()) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val plates = goal?.let { com.repwise.app.engine.PlateCount.on(it.workouts, it.target) }
                    BarbellPicture("l%02d".format(java.util.Locale.ROOT, (plates ?: 4) * 9), Modifier.fillMaxWidth().height(190.dp).padding(top = 20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = Brand.Link, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (plates != null) Text(tr("{0} of 4 plates on", plates), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Brand.Card).padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                    Column {
                        Text(c.share.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                        Text(c.share.subtitle, style = MaterialTheme.typography.bodyMedium, color = Brand.Muted)
                    }
                    // Summary count-up: the totals count up from zero.
                    c.facts?.takeIf { it.sets > 0 }?.let { f ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SummaryStat(f.sets.toDouble(), tr("sets"), Modifier.weight(1f))
                            if (f.volumeKg > 0) SummaryStat(com.repwise.app.engine.Units.toDisplay(f.volumeKg), tr("{0} lifted", com.repwise.app.engine.Units.label), Modifier.weight(1.4f))
                        }
                    }
                    c.records.forEach {
                        Surface(shape = RoundedCornerShape(20.dp), color = Brand.Card, border = BorderStroke(1.dp, Color(0xFF8A6A1E)), modifier = Modifier.fillMaxWidth().dropIn()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                IconTile(Icons.Filled.EmojiEvents)
                                Column(Modifier.weight(1f)) {
                                    Text(tr("New personal record"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(it.text, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                            }
                        }
                    }
                    c.badges.forEach { b ->
                        RedCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Box(Modifier.dropIn()) { HexMedal(b.def.medal(), b.def.tier, true, 72.dp) }
                                Column(Modifier.weight(1f)) {
                                    Text(b.def.title(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(b.def.description(), style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
                                }
                                IconButton(onClick = { ShareCards.shareBadge(context, b) }) { Icon(Icons.Filled.Share, contentDescription = tr("Share {0}", b.def.title()), tint = Brand.Link) }
                            }
                        }
                    }
                    // What you just trained fills in on the 3D body (3D-4).
                    RedCard {
                        c.facts?.muscleSets?.takeIf { it.isNotEmpty() }?.let { ms ->
                            if (vm != null) WorkoutReveal(vm, ms)
                            else MuscleReveal(ms.associate { it.first to com.repwise.app.engine.MuscleWeek.Level.DONE })
                        }
                        c.story.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Text(tr("Your coach has updated the next session."), color = Brand.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    c.facts?.let { f -> LevelCard(f.levelAfter, gained = f.xpGained) }
                    if (c.together.isNotEmpty()) androidx.compose.material3.OutlinedButton(onClick = { ShareCards.shareTogether(context, c.together, c.share.title, c.share.subtitle) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Share \"Trained together\""))
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val canPost = onPost != null && c.post != null
                    if (canPost) Button(onClick = onPost!!, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp)) { Text(tr("Post to feed"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold) }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { shareWorkout(context, c.share.copy(lines = (c.story + c.share.lines).take(6))) }, shape = RoundedCornerShape(18.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Brand.Line, contentColor = Brand.Ink), modifier = Modifier.weight(1f).heightIn(min = 54.dp)) { Text(tr("Share image"), fontWeight = FontWeight.Bold) }
                        androidx.compose.material3.OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f).heightIn(min = 54.dp)) { Text(tr("Done"), fontWeight = FontWeight.Bold, color = Brand.Ink) }
                    }
                }
            }
            ConfettiBurst(if (c.records.isEmpty() && c.badges.isEmpty()) 0 else 1, Modifier.matchParentSize())
        }
    }
}

/** Draws a branded summary card and opens the Android share sheet (Instagram, WhatsApp, …). */
fun shareWorkout(context: Context, s: ShareSummary) {
    val w = 1080
    val h = 1350
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawPaint(Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF5A1626.toInt(), 0xFF16090D.toInt(), android.graphics.Shader.TileMode.CLAMP) })
    BarbellArt.load(context, "face")?.asAndroidBitmap()?.let { m -> c.drawBitmap(m, null, RectF(420f, -120f, 1400f, -120f + 980f * m.height / m.width), Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 130 }) }
    fun font(id: Int) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    val heavy = font(R.font.jakarta_800)
    val regular = font(R.font.jakarta_400)
    val numbers = font(R.font.barlow_condensed_700)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }

    // Logo mark: the white Ironcue hex, drawn from the same vector as the splash.
    ContextCompat.getDrawable(context, R.drawable.ic_mark)?.let { d -> d.setBounds(68, 68, 212, 212); d.draw(c) }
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
    c.drawText(tr("Planned by my AI coach · Ironcue"), 80f, (h - 124).toFloat(), p)
    p.typeface = heavy; p.alpha = 255
    c.drawText("ironcue.app", 80f, (h - 76).toFloat(), p)
    // QR code to ironcue.app, bottom right (only where the content leaves room).
    if (y < h - 260f) drawShareQr(c, w - 80f - 160f, h - 80f - 160f, 160)

    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val file = File(dir, "ironcue-workout.png")
    file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, tr("Tracked with Ironcue · ironcue.app"))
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


@androidx.compose.runtime.Composable
private fun SummaryStat(v: Double, label: String, modifier: Modifier) {
    val shown = countUp(v.toFloat())
    Column(modifier) {
        Text(String.format(java.util.Locale.US, "%,d", Math.round(shown)), style = com.repwise.app.ui.theme.numberStyle(48))
        Text(label, style = MaterialTheme.typography.bodySmall, color = Brand.Muted)
    }
}

/** Muscle reveal after a workout: the muscles you just trained colour in from the bottom up (front and back). */
@androidx.compose.runtime.Composable
private fun MuscleReveal(levels: Map<com.repwise.app.model.Muscle, com.repwise.app.engine.MuscleWeek.Level>) {
    val off = motionOff()
    val p = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (off) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { if (!off) { kotlinx.coroutines.delay(300); p.animateTo(1f, androidx.compose.animation.core.tween(1100)) } }
    Row(Modifier.fillMaxWidth().height(200.dp)) {
        listOf(false, true).forEach { back ->
            Box(Modifier.weight(1f).fillMaxHeight()) {
                MuscleWeekPicture(emptyMap(), back, Modifier.fillMaxSize())
                MuscleWeekPicture(levels, back, Modifier.fillMaxSize().drawWithContent {
                    clipRect(top = size.height * (1 - p.value)) { this@drawWithContent.drawContent() }
                })
            }
        }
    }
}
