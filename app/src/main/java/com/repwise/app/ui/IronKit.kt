package com.repwise.app.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repwise.app.engine.Forge
import com.repwise.app.engine.IronPiece
import com.repwise.app.engine.IronPlate
import com.repwise.app.engine.LiftRace
import com.repwise.app.engine.Units
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.Brand
import com.repwise.app.ui.theme.Condensed
import com.repwise.app.ui.theme.ThemePrefs
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// The iron pictures (approved Dec 22). Everything is a still drawing or picture; the few that move do it once, for about
// two seconds, then nothing runs. Same drawings on iOS (IronKit.swift).

object IronArt {
    private val cache = LruCache<String, ImageBitmap>(12)
    /** Read at once: small files, and share pictures can't wait for one to load. */
    fun now(ctx: Context, name: String): ImageBitmap? = cache.get(name) ?: runCatching {
        ctx.assets.open("iron/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
    }.getOrNull()?.also { cache.put(name, it) }

    fun forge(p: IronPiece, stage: Int) = p.key + "%02d".format(java.util.Locale.ROOT, stage.coerceIn(0, Forge.STAGES))

    val ember = Brush.verticalGradient(listOf(Color(0xFFF79A45), Color(0xFFE2452C), Color(0xFFAA3847)))
    val steel = Brush.verticalGradient(0.18f to Color(0xFFC9C9D2), 0.48f to Color(0xFF777883), 0.56f to Color(0xFFBCBCC6), 0.84f to Color(0xFF50515B))
    val night = Brush.verticalGradient(listOf(Color(0xFF5A1624), Color(0xFF2A0C14), Color(0xFF1D090E)))
    /** The dark pieces need a little more light on a dark page. */
    val lift: ColorFilter get() = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, 20f, 0f, 1f, 0f, 0f, 20f, 0f, 0f, 1f, 0f, 20f, 0f, 0f, 0f, 1f, 0f)))
}

/** Still pictures when animations are off or the phone is saving battery. */
@Composable
fun ironStill(): Boolean {
    val ctx = LocalContext.current
    val saving = remember { (ctx.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)?.isPowerSaveMode == true }
    return motionOff() || saving
}

/** The same "random" numbers every time, so a drawing never changes between two looks. */
class Dice(seed: Long) {
    private var x = Math.floorMod(seed, 2_147_483_646L) + 1
    constructor(s: String) : this(s.fold(7L) { a, c -> (a * 31 + c.code) % 2_147_483_646L })
    fun next(): Float { x = x * 16_807 % 2_147_483_647L; return (x / 2_147_483_647.0).toFloat() }
}

@Composable
fun IronImage(name: String, modifier: Modifier = Modifier, bright: Boolean = false) {
    val ctx = LocalContext.current
    val i = remember(name) { IronArt.now(ctx, name) }
    if (i == null) Box(modifier) else Image(i, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, colorFilter = if (bright || ThemePrefs.isDark) IronArt.lift else null)
}

/** True while the splash still covers the app. */
val LocalSplashUp = androidx.compose.runtime.compositionLocalOf { false }

/** The piece you're forging. It turns into place once; when a workout changed it, the old shape gives way to the new one. */
@Composable
fun ForgeView(piece: IronPiece, stage: Int, modifier: Modifier = Modifier, keepsMoving: Boolean = false) {
    val ctx = LocalContext.current
    val still = ironStill()
    val turn = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    var old by remember { mutableStateOf<Int?>(null) }
    var tap by remember { mutableStateOf(0) }
    val splashUp = LocalSplashUp.current
    LaunchedEffect(piece, stage, splashUp) {
        if (splashUp) return@LaunchedEffect
        val p = ctx.getSharedPreferences("display", Context.MODE_PRIVATE)
        val seen = p.getString("forgeSeen", null)?.split(":")
        p.edit().putString("forgeSeen", "${piece.key}:$stage").apply()
        if (still) return@LaunchedEffect
        val was = if (seen?.size == 2 && seen[0] == piece.key) seen[1].toIntOrNull() else null
        if (was != null && was < stage) { old = was; fade.snapTo(1f); fade.animateTo(0f, tween(900, delayMillis = 500)); old = null }
    }
    LaunchedEffect(piece, stage, tap, splashUp) {
        // Under the splash nobody would see it move, so it starts when the splash has gone.
        if (still || splashUp) return@LaunchedEffect
        if (keepsMoving) {
            turn.animateTo(-34f, tween(1300))
            turn.animateTo(34f, infiniteRepeatable(tween(2600, easing = CubicBezierEasing(.42f, 0f, .58f, 1f)), RepeatMode.Reverse))
        }
        turn.snapTo(if (tap == 0) -38f else -24f)
        turn.animateTo(0f, tween(1700, easing = CubicBezierEasing(.15f, .85f, .25f, 1f)))
    }
    val label = if (stage >= Forge.STAGES) tr("Your finished piece") else if (stage == 0) tr("Raw iron, not shaped yet") else tr("Your iron, {0}% shaped", stage * 100 / Forge.STAGES)
    Box(
        modifier.clickable(remember { MutableInteractionSource() }, indication = null) { if (!keepsMoving) tap++ }.clearAndSetSemantics { contentDescription = label }
            .graphicsLayer { rotationY = turn.value; cameraDistance = 14f * density },
        contentAlignment = Alignment.Center,
    ) {
        IronImage(IronArt.forge(piece, stage), Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fade.value })
        old?.let { IronImage(IronArt.forge(piece, it), Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) }
    }
}

// The plate: eight muscle parts, a groove per set.

private fun DrawScope.disc(c: Offset, r: Float) = Rect(c.x - r, c.y - r, c.x + r, c.y + r)
private const val DEG = (180 / PI).toFloat()

fun DrawScope.plateFace(q: List<Int>, lit: Int?) {
    val k = min(size.width, size.height) / 400f
    val o = Offset(size.width / 2, size.height / 2)
    drawCircle(Color(0xFF7D1A2B), 190 * k, o)
    drawCircle(Color(0xFF26090F), 158 * k, o)
    val red = Brush.linearGradient(listOf(Color(0xFFE2506A), Color(0xFFB02A40), Color(0xFF6D1424)), Offset(o.x - 140 * k, o.y - 160 * k), Offset(o.x + 140 * k, o.y + 160 * k))
    for (i in 0 until 8) {
        val n = (q.getOrNull(i) ?: 0).coerceIn(0, IronPlate.MAX_GROOVES)
        val a = (i * PI.toFloat() / 4 + .035f) * DEG
        val sweep = 45f - .07f * DEG
        val p = Path().apply {
            arcTo(disc(o, 152 * k), a, sweep, true)
            arcTo(disc(o, 92 * k), a + sweep, -sweep, false)
            close()
        }
        val al = if (lit == null || lit == i) 1f else .28f
        if (n > 0) drawPath(p, red, alpha = al) else drawPath(p, Color(0xFF4D4950), alpha = al)
        for (g in 0 until n) {
            val r = 92 + (g + .5f) * 60 / n
            val t = min(9f, 34f / n)
            fun line(r: Float, c: Color, w: Float) = drawArc(c, a + .03f * DEG, sweep - .06f * DEG, false, Offset(o.x - r * k, o.y - r * k), Size(2 * r * k, 2 * r * k), al, Stroke(w * k))
            line(r + t * .45f, Color(0xBFFF8B9B), 1.6f)
            line(r, Color(0xFF4A0D18), t)
        }
    }
}

fun DrawScope.plateRim() {
    val k = min(size.width, size.height) / 400f
    val o = Offset(size.width / 2, size.height / 2)
    val shine = Brush.linearGradient(0f to Color(0xFFFF97A6), .3f to Color(0xFFB52C43), .62f to Color(0xFF5C0F1D), 1f to Color(0xFFCF4057), start = Offset(o.x - 190 * k, o.y - 190 * k), end = Offset(o.x + 190 * k, o.y + 190 * k))
    drawCircle(shine, 173 * k, o, style = Stroke(33 * k))
    drawCircle(Color(0xFF1A070B), 84 * k, o)
    drawCircle(shine, 84 * k, o, style = Stroke(5 * k))
}

/** Text that ignores the phone's font size, for numbers inside drawings of a fixed size. */
@Composable
fun fixedSp(px: Float): TextUnit = with(LocalDensity.current) { px.toSp() }

@Composable
fun BoxScope.PlateCentre(big: String, small: String, sidePx: Float) = Column(Modifier.align(Alignment.Center).width(with(LocalDensity.current) { (sidePx * .37f).toDp() }), horizontalAlignment = Alignment.CenterHorizontally) {
    if (big.isNotEmpty()) Text(big, color = Color.White, fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = fixedSp(sidePx * if (big.length > 5) .115f else if (big.length > 4) .135f else .175f), maxLines = 1, softWrap = false, lineHeight = fixedSp(sidePx * .16f))
    if (small.isNotEmpty()) Text(small, color = Color.White, fontWeight = FontWeight.Bold, fontSize = fixedSp(max(sidePx * .052f, 1f)), maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = fixedSp(sidePx * .064f))
}

/** The plate a workout makes. `lit` shows one part and dims the rest. */
@Composable
fun PlateView(grooves: List<Int>, modifier: Modifier = Modifier, big: String = "", small: String = "", lit: Int? = null, turns: Boolean = false) {
    val still = ironStill()
    val a = remember { Animatable(if (turns && !still) -540f else 0f) }
    if (turns && !still) LaunchedEffect(Unit) { a.animateTo(0f, tween(1900, easing = CubicBezierEasing(.12f, .8f, .2f, 1f))) }
    val label = tr("Workout plate") + if (big.isEmpty()) "" else ", $big $small"
    BoxWithConstraints(modifier.aspectRatio(1f, matchHeightConstraintsFirst = true).clearAndSetSemantics { contentDescription = label }) {
        val side = min(constraints.maxWidth, constraints.maxHeight).toFloat()
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = a.value }) { plateFace(grooves, lit) }
        Canvas(Modifier.fillMaxSize()) { plateRim() }
        PlateCentre(big, small, side)
    }
}

/**
 * Training rings behind a profile card: one per week, thicker the more you trained; a week off is thin and grey. The seed gives
 * each person their own shape. Rings and the shade that keeps the words readable are drawn once into one picture, so
 * scrolling or turning the card never draws them again.
 */
@Composable
fun RingsView(weeks: List<Int>, seed: String, card: Color, modifier: Modifier = Modifier) {
    val label = tr("Training rings: {0} weeks", weeks.size)
    Spacer(modifier.clearAndSetSemantics { contentDescription = label }.drawWithCache {
        val img = ImageBitmap(max(1, size.width.roundToInt()), max(1, size.height.roundToInt()))
        CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(img), size) {
            val r = 165.dp.toPx(); val x = size.width - 93.dp.toPx(); val y = 128.dp.toPx()
            inset(x - r, y - r, size.width - x - r, size.height - y - r) { drawRings(weeks, seed) }
            drawRect(Brush.horizontalGradient(.22f to card, .75f to card.copy(alpha = .2f)))
            drawRect(Brush.verticalGradient(.4f to card.copy(alpha = 0f), .95f to card))
        }
        onDrawBehind { drawImage(img) }
    })
}

private fun DrawScope.drawRings(weeks: List<Int>, seed: String) {
    val dice = Dice(seed)
    val ph = List(3) { dice.next() * 6 }
    val am = listOf(2 + dice.next() * 3, 1.5f + dice.next() * 2, 1 + dice.next())
    val hue = (.94f + dice.next() * .035f) * 360
    val k = min(size.width, size.height) / 340f
    val o = Offset(size.width / 2, size.height / 2)
    val few = weeks.size < 4
    val widths = weeks.map { if (few) 4f + min(it, 6) else 1f + min(it, 6) * .62f }
    val gap = if (few) 3f else 1.1f
    val fit = min(1.6f, 122f / max(widths.sumOf { (it + gap).toDouble() }.toFloat(), 1f))
    var rad = 36f
    widths.forEachIndexed { i, w ->
        rad += (w / 2 + gap) * fit
        val p = Path()
        for (s in 0..72) {
            val f = s / 72f * 2 * PI.toFloat()
            val r = (rad + (am[0] * sin(2 * f + ph[0]) + am[1] * sin(3 * f + ph[1] + i * .03f) + am[2] * sin(5 * f + ph[2])) * rad / 110) * k
            val q = Offset(o.x + r * cos(f), o.y + r * sin(f))
            if (s == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y)
        }
        p.close()
        val n = min(weeks[i], 6)
        drawPath(p, if (n == 0) Color(0xFF5C5C5C) else Color.hsv(hue, .72f - n * .05f, min(1f, .58f + n * .075f)), style = Stroke(max(.8f, w * fit) * k))
        rad += w / 2 * fit
    }
}

// Numbers

private fun numberStyle(size: TextUnit) = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = size)

/** A record: the old number breaks and falls, the new one drops in. About two seconds, once. */
/** [at]: one still moment, for checking the look. */
@Composable
fun BreakNumber(old: String, new: String, modifier: Modifier = Modifier, size: Dp = 150.dp, at: Float? = null) {
    val still = ironStill() || at != null
    var t by remember { mutableFloatStateOf(at ?: if (still) END else 0f) }
    if (!still) LaunchedEffect(Unit) { val s = withFrameNanos { it }; while (t < END) t = min(END, (withFrameNanos { it } - s) / 1e9f) }
    val m = rememberTextMeasurer()
    val style = numberStyle(with(LocalDensity.current) { size.toSp() })
    val a = remember(old) { m.measure(old, style) }
    val b = remember(new) { m.measure(new, style) }
    val label = tr("New record: {0}, before {1}", new, old)
    Canvas(modifier.fillMaxWidth().height(size * 1.35f).clearAndSetSemantics { contentDescription = label }) {
        val w = this.size.width; val h = this.size.height
        fun pos(l: androidx.compose.ui.text.TextLayoutResult) = Offset((w - l.size.width) / 2, (h - l.size.height) / 2)
        val drop = ((t - 1.2f) / .5f).coerceIn(0f, 1f)
        if (drop > 0) {
            val after = max(0f, t - 1.7f)
            val y = -(1 - drop * drop) * h * .95f - exp(-after * 9) * abs(sin(after * 14)) * 14.dp.toPx()
            drawText(b, IronArt.ember, pos(b) + Offset(0f, y))
        }
        val q = t - .75f
        if (q < 0) { drawText(a, IronArt.steel, pos(a) + Offset(if (t > .55f) sin(t * 90) * 4.dp.toPx() else 0f, 0f)); return@Canvas }
        if (t >= 2.2f) return@Canvas
        val dice = Dice(77); val cw = w / 7; val ch = h / 4; val d = density
        for (y in 0 until 4) for (x in 0 until 7) for (half in 0 until 2) {
            val p = Path().apply {
                val l = x * cw; val u = y * ch
                if (half == 0) { moveTo(l, u); lineTo(l + cw, u); lineTo(l, u + ch) } else { moveTo(l + cw, u); lineTo(l + cw, u + ch); lineTo(l, u + ch) }
                close()
            }
            val dx = (dice.next() - .5f) * 190; val spin = (dice.next() - .5f) * 3.4f; val u = max(0f, q - dice.next() * .12f)
            withTransform({ translate(dx * u * d, (-60 * u + 620 * u * u) * d); rotate(spin * u * DEG, Offset(x * cw + cw / 2, y * ch + ch / 2)) }) { clipPath(p) { drawText(a, IronArt.steel, pos(a)) } }
        }
    }
}
private const val END = 2.4f

/** A goal's number in steel, with more cracks the closer you are. `behind`: the colour the cracks show. */
@Composable
fun CrackedNumber(text: String, cracks: Int, modifier: Modifier = Modifier, size: Dp = 170.dp, behind: Color = Brand.Card) {
    val m = rememberTextMeasurer()
    val style = numberStyle(with(LocalDensity.current) { size.toSp() })
    val l = remember(text, style) { m.measure(text, style) }
    Canvas(modifier.fillMaxWidth().height(size * 1.12f).clearAndSetSemantics { contentDescription = text }) {
        drawText(l, IronArt.steel, Offset((this.size.width - l.size.width) / 2, (this.size.height - l.size.height) / 2))
        val dice = Dice(77); val s = size.toPx(); val h = this.size.height
        val span = min(this.size.width, l.size.width.toFloat()); val left = (this.size.width - span) / 2
        repeat(cracks.coerceIn(0, 24)) {
            var x = left + dice.next() * span
            val top = dice.next() < .5f; val dir = if (top) 1 else -1
            var y = if (top) h * .04f else h * .96f
            val p = Path().apply { moveTo(x, y) }
            repeat(5) {
                x += (dice.next() - .5f) * s * .3f; y += dir * s * (.09f + dice.next() * .12f)
                p.lineTo(x, y)
                if (dice.next() > .5f) { p.lineTo(x + (dice.next() - .5f) * s * .35f, y + dir * dice.next() * s * .15f); p.moveTo(x, y) }
            }
            drawPath(p, behind, style = Stroke(s * (.012f + dice.next() * .014f), join = StrokeJoin.Round))
        }
    }
}

/** Your next level number, filling with hot metal. */
@Composable
fun LevelPour(level: Int, part: Float, modifier: Modifier = Modifier, size: Dp = 200.dp) {
    val still = ironStill()
    val a = remember { Animatable(if (still) part else 0f) }
    LaunchedEffect(part) { if (still) a.snapTo(part) else a.animateTo(part, tween(1400)) }
    val m = rememberTextMeasurer()
    val style = numberStyle(with(LocalDensity.current) { size.toSp() })
    val l = remember(level, style) { m.measure("$level", style) }
    val empty = Brand.Line
    val label = tr("Level {0}, {1}% there", level, (part.coerceIn(0f, 1f) * 100).roundToInt())
    Canvas(modifier.fillMaxWidth().height(size * .95f).clearAndSetSemantics { contentDescription = label }) {
        val at = Offset((this.size.width - l.size.width) / 2, (this.size.height - l.size.height) / 2)
        drawText(l, empty, at)
        val full = l.size.height.toFloat(); val top = at.y + full * (1 - (.14f + .72f * a.value.coerceIn(0f, 1f)))
        clipPath(Path().apply { addRect(Rect(0f, top, this@Canvas.size.width, this@Canvas.size.height)) }) { drawText(l, IronArt.ember, at) }
    }
}

/** Heat from the bottom of the screen: rises with sets, sinks while you rest. */
@Composable
fun BoxScope.HeatFill(part: Float) {
    val h by animateFloatAsState(part.coerceIn(0f, 1f), if (ironStill()) tween(0) else tween(1000), label = "heat")
    val b = Brush.verticalGradient(0f to Color(0x00E0662B), .3f to Color(0xF0D9552C), .55f to Color(0xFFB92D3A), 1f to Color(0xFF8C1F30))
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(h).background(b))
}

// Workout and progress

/** Today's workout as one bar: longer parts take more minutes. */
@Composable
fun WorkoutStrip(minutes: List<Int>, selected: Int, names: List<String>, onSelect: (Int) -> Unit) = Row(Modifier.fillMaxWidth().height(104.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    minutes.forEachIndexed { i, m ->
        val on = i == selected
        val w by animateFloatAsState(max(m, 1) * if (on) 1.25f else 1f, tween(250), label = "part")
        val label = names.getOrNull(i)?.let { "$it, " }.orEmpty() + tr("{0} min", m)
        Box(
            Modifier.weight(w).fillMaxHeight().clip(RoundedCornerShape(if (minutes.size > 9) 6.dp else 12.dp)).background(if (on) Brand.Blue else Brand.BlueBorder.copy(alpha = .75f))
                .selectable(on) { onSelect(i) }.semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { Text("$m", Modifier.clearAndSetSemantics { }, color = if (on) Color.White else Brand.BlueInk, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1, softWrap = false) }
    }
}

/** A lift a month ago and today, on the way to a goal. */
@Composable
fun RaceLane(name: String, then: Double, now: Double, goal: Double) {
    val label = tr("{0}: {1} a month ago, {2} today, goal {3}", name, Units.w(then), Units.w(now), Units.w(goal))
    Column(Modifier.clearAndSetSemantics { contentDescription = label }) {
        Row { Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis); Small(tr("Goal {0}", Units.w(goal))) }
        BoxWithConstraints(Modifier.fillMaxWidth().height(46.dp)) {
            val r = 21.dp; val w = maxWidth - r * 2
            val b = r + w * LiftRace.at(now, then, goal).toFloat(); val raw = r + w * LiftRace.at(then, then, goal).toFloat()
            // Side by side when they'd cover each other.
            val a = if (abs((b - raw).value) < 44) (if (now >= then) maxOf(r, b - 44.dp) else minOf(maxWidth - r, b + 44.dp)) else raw
            Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(6.dp).clip(CircleShape).background(Brand.Line))
            Box(Modifier.align(Alignment.CenterStart).offset(x = minOf(a, b)).width(abs((b - a).value).dp).height(6.dp).background(Brand.Blue))
            RaceDot(then, false, Modifier.align(Alignment.CenterStart).offset(x = a - r))
            RaceDot(now, true, Modifier.align(Alignment.CenterStart).offset(x = b - r))
        }
    }
}

@Composable
private fun RaceDot(kg: Double, me: Boolean, modifier: Modifier) {
    val dash = Brand.Muted
    Box(modifier.size(42.dp).clip(CircleShape).background(if (me) Brand.Blue else Brand.Card).drawWithContent {
        drawContent()
        if (!me) drawCircle(dash, size.width / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
    }, contentAlignment = Alignment.Center) { val t = Units.num(kg); Text(t, color = if (me) Color.White else Brand.Muted, fontWeight = FontWeight.ExtraBold, fontSize = if (t.length > 4) 9.sp else 12.sp, maxLines = 1, softWrap = false) }
}

/** Every workout with this lift is a step up the mountain; the flag is your best. */
@Composable
fun ClimbChart(kg: List<Double>, next: Double? = null) {
    if (kg.size < 2) return
    val m = rememberTextMeasurer()
    val hi = kg.max(); val lo = kg.min()
    val label = remember(hi) { m.measure(Units.w(hi), TextStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp)) }
    val far = Brand.BlueBorder.copy(alpha = .3f); val red = Brand.Blue; val ink = Brand.Ink; val card = Brand.Card
    val desc = tr("{0} workouts, from {1} to {2}", kg.size, Units.w(kg.first()), Units.w(hi))
    Canvas(Modifier.fillMaxWidth().height(200.dp).clearAndSetSemantics { contentDescription = desc }) {
        val span = maxOf(hi - lo, hi * .05, .1); val top = 58.dp.toPx(); val right = 46.dp.toPx(); val w = size.width; val h = size.height
        fun y(v: Double) = top + (h - top) * (.12f + .62f * (1 - ((v - lo) / span).toFloat()))
        fun x(i: Int) = (w - right) * i / (kg.size - 1)
        drawPath(Path().apply { moveTo(0f, h); for ((a, b) in listOf(0f to .62f, .18f to .36f, .31f to .52f, .5f to .24f, .7f to .5f, .84f to .32f, 1f to .5f, 1f to 1f)) lineTo(w * a, h * b); close() }, far)
        fun Path.ridge() {
            moveTo(0f, y(kg[0]))
            for (i in 1 until kg.size) {
                // A little dip before each step, so it reads as a ridge and not a chart line.
                lineTo((x(i - 1) + x(i)) / 2, (y(kg[i - 1]) + y(kg[i])) / 2 + min(7.dp.toPx(), w / kg.size * .3f)); lineTo(x(i), y(kg[i]))
            }
        }
        drawPath(Path().apply { ridge(); lineTo(w, h); lineTo(0f, h); close() }, red)
        drawPath(Path().apply { ridge() }, Color(0xFF6D1424), style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
        val best = kg.lastIndexOf(hi); val f = Offset(x(best), y(hi)); val d = density
        drawLine(ink, f, Offset(f.x, f.y - 38 * d), 3 * d)
        val dir = if (best < kg.size / 4) 1 else -1
        drawPath(Path().apply { moveTo(f.x, f.y - 38 * d); lineTo(f.x + dir * 26 * d, f.y - 29 * d); lineTo(f.x, f.y - 20 * d); close() }, ink)
        drawText(label, ink, Offset((f.x - label.size.width / 2).coerceIn(0f, max(0f, w - label.size.width)), f.y - 40 * d - label.size.height))
        if (next != null) {
            val e = Offset(min(w - 10 * d, x(kg.size - 1) + 32 * d), max(12 * d, y(kg.last()) - 26 * d))
            drawLine(red, Offset(x(kg.size - 1), y(kg.last())), e, 3 * d, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(3 * d, 7 * d)))
            drawCircle(card, 7 * d, e); drawCircle(red, 7 * d, e, style = Stroke(3 * d))
        }
    }
}

data class House(val day: String, val kg: Double, val sets: Int)

/** Each workout is a building: taller for more weight, a lit window for every set. Newest on the right. */
@Composable
fun Skyline(houses: List<House>) {
    val m = rememberTextMeasurer()
    val shown = houses.takeLast(9)
    val days = remember(shown) { shown.map { m.measure(it.day, TextStyle(fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)) } }
    val desc = if (houses.isEmpty()) tr("An empty city, waiting for your first workout") else tr("{0} workouts as buildings", shown.size)
    Canvas(
        Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(0f to Color(0xFF1C1230), .62f to Color(0xFF5B1F3C), 1f to Color(0xFFB8434F))).clearAndSetSemantics { contentDescription = desc },
    ) {
        val d = density; val w = size.width; val h = size.height; val ground = h - 20 * d
        drawCircle(Color(0xFFF6E3C6), 15 * d, Offset(w * .66f + 15 * d, 33 * d))
        var bx = 6 * d; while (bx < w - 6 * d) { drawRect(Color(0xFF2A1626), Offset(bx, ground - 8 * d), Size(8 * d, 8 * d)); bx += 11 * d }
        if (shown.isEmpty()) drawRect(Color(0xFFFFCB6B), Offset(w / 2 - 25 * d, ground - 120 * d), Size(50 * d, 120 * d), style = Stroke(2.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * d, 6 * d))))
        val top = maxOf(shown.maxOfOrNull { it.kg } ?: 1.0, 1.0); val slot = min(52 * d, (w - 20 * d) / max(shown.size, 1)); val start = (w - slot * shown.size) / 2
        shown.forEachIndexed { i, s ->
            val bw = slot - 7 * d; val tall = max(34 * d, (h - 74 * d) * (if (s.kg > 0) (s.kg / top).toFloat() else .25f)); val x = start + slot * i + 3.5f * d
            drawRect(Color(0xFF140B17), Offset(x, ground - tall), Size(bw, tall))
            val cols = max(2, ((bw / d - 6) / 10).toInt()); val rows = max(1, ((tall / d - 16) / 13).toInt()); val step = (bw - 8 * d) / cols
            for (k in 0 until min(s.sets, cols * rows)) drawRect(Color(0xFFFFCB6B), Offset(x + 4 * d + (k % cols) * step + (step - 6 * d) / 2, ground - tall + 8 * d + (k / cols) * 13 * d), Size(6 * d, 8 * d))
            drawText(days[i], topLeft = Offset(x + bw / 2 - days[i].size.width / 2, ground - tall - 3 * d - days[i].size.height))
        }
        drawRect(Color(0xFF0D070F), Offset(0f, ground), Size(w, 20 * d))
    }
}

data class BannerInfo(val name: String, val value: String, val unit: String, val day: String)

private object BannerTail : Shape {
    override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) = androidx.compose.ui.graphics.Outline.Generic(Path().apply {
        moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width / 2, size.height - 34 * density.density); lineTo(0f, size.height); close()
    })
}

/** Records as banners hanging from the roof. */
@Composable
fun RecordBanners(banners: List<BannerInfo>) = Column {
    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(if (ThemePrefs.isDark) Color(0xFF6A6C78) else Color(0xFF3B3C45)))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        banners.take(3).forEachIndexed { i, b ->
            Column(
                Modifier.weight(1f).clip(BannerTail).background(Brush.verticalGradient(if (i == 1) (if (ThemePrefs.isDark) listOf(Color(0xFF565864), Color(0xFF3A3B44)) else listOf(Color(0xFF2B2C33), Color(0xFF17181C))) else listOf(Color(0xFFAA3847), Color(0xFF8C2435))))
                    .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 52.dp).semantics(mergeDescendants = true) { },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(b.name, Modifier.heightIn(min = 52.dp), color = Color.White, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(b.value, Modifier.padding(top = 6.dp), color = Color.White, fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = if (b.value.length > 4) 38.sp else 56.sp, maxLines = 1, softWrap = false)
                Text(b.unit, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(b.day, Modifier.padding(top = 12.dp), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
        repeat(3 - banners.take(3).size) { Box(Modifier.weight(1f)) }
    }
}

/** A program as a ticket: your week (seven days, a letter on training days), how many days, and the piece it makes. */
@Composable
fun TicketCard(title: String, sub: String, week: List<String?>, piece: IronPiece?, on: Boolean = false, onClick: (() -> Unit)? = null) {
    val ink = if (on) Color.White else Brand.Ink; val soft = if (on) Color.White else Brand.Muted; val days = week.count { it != null }; val line = if (on) Color.White.copy(alpha = .6f) else Brand.Line
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(shape).background(if (on) Brand.Blue else Brand.Card).then(if (on) Modifier else Modifier.border(1.dp, Brand.Line, shape))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).semantics(mergeDescendants = true) { },
    ) {
        Column(Modifier.weight(1f).padding(15.dp)) {
            Text(title, color = ink, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
            Text(sub, color = soft, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.padding(top = 10.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { d ->
                    Box(Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(8.dp)).background(if (d == null) (if (on) Color.White.copy(alpha = .2f) else Brand.Line.copy(alpha = .6f)) else if (on) Color.White else Color(0xFFF7E3E7)), contentAlignment = Alignment.Center) {
                        Text(d ?: "·", color = if (d == null) soft else Color(0xFF8A2636), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        Column(
            Modifier.width(88.dp).fillMaxHeight().drawWithContent { drawContent(); drawLine(line, Offset(1f, 6.dp.toPx()), Offset(1f, size.height - 6.dp.toPx()), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))) }.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            if (piece != null) IronImage(IronArt.forge(piece, Forge.STAGES), Modifier.size(56.dp))
            Text("$days", color = ink, fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 32.sp)
            Text(if (days == 1) tr("day") else tr("days"), color = ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

/** Things on a shelf. */
@Composable
fun ShelfRow(content: @Composable RowScope.() -> Unit) = Column {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom, content = content)
    Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(3.dp)).background(if (ThemePrefs.isDark) Color(0xFF44454F) else Color(0xFFC9C9D1)))
}

// Together

/** The crew's plate this week: one part each. A part is rough and small until its owner has done their week. */
@Composable
fun CrewPlateView(parts: List<Float>, modifier: Modifier = Modifier) {
    val label = tr("Crew plate: {0} of {1} parts finished", parts.count { it >= 1f }, parts.size)
    Canvas(modifier.aspectRatio(1f, matchHeightConstraintsFirst = true).clearAndSetSemantics { contentDescription = label }) {
        val n = parts.size.coerceIn(1, 8); val rr = min(size.width, size.height) / 2 * .97f; val o = Offset(size.width / 2, size.height / 2); val pi = PI.toFloat()
        for (i in 0 until min(n, parts.size)) {
            val v = parts[i].coerceIn(0f, 1f); val rough = 1 - v; val dice = Dice(91L + i * 37)
            val pad = if (n == 1) 0f else .045f + .06f * rough
            val a0 = -pi / 2 + i * 2 * pi / n + pad; val a1 = -pi / 2 + (i + 1) * 2 * pi / n - pad
            fun shape(inner: Float, outer: Float, bump: Float) = Path().apply {
                val steps = 26
                for (k in 0..steps) { val a = a0 + (a1 - a0) * k / steps; val r = outer * (1 - bump * dice.next()); val x = o.x + r * cos(a); val y = o.y + r * sin(a); if (k == 0) moveTo(x, y) else lineTo(x, y) }
                for (k in steps downTo 0) { val a = a0 + (a1 - a0) * k / steps; val r = inner * (1 + bump * .6f * dice.next()); lineTo(o.x + r * cos(a), o.y + r * sin(a)) }
                close()
            }
            val hi = androidx.compose.ui.graphics.lerp(Color(0xFF6B6166), Color(0xFFE85C73), v); val lo = androidx.compose.ui.graphics.lerp(Color(0xFF1F1A1C), Color(0xFF731426), v)
            drawPath(shape(rr * .24f, rr * (.76f + .24f * v), .17f * rough), Brush.linearGradient(listOf(hi, lo), Offset(o.x - rr * .6f, o.y - rr), Offset(o.x + rr * .6f, o.y + rr)))
            if (v >= 1f) {
                drawPath(shape(rr * .80f, rr * .99f, 0f), Brush.linearGradient(listOf(Color(0xFFFF8B9B), Color(0xFF8C1F33), Color(0xFFC63A50)), Offset(o.x - rr, o.y - rr), Offset(o.x + rr, o.y + rr)))
                drawPath(shape(rr * .27f, rr * .34f, 0f), Color(0xFF5C0F1D), style = Stroke(2.dp.toPx()))
            }
        }
    }
}

/** Two halves of a plate: yours, and the one a friend brings. */
@Composable
fun HalvesView(modifier: Modifier = Modifier, joined: Boolean = false) {
    val p by animateFloatAsState(if (joined) 1f else 0f, if (ironStill()) tween(0) else spring(stiffness = 200f), label = "halves")
    val label = if (joined) tr("Two halves of a plate, joined") else tr("Your half of a plate, waiting for a friend's")
    Box(modifier.clearAndSetSemantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        IronImage("hl", Modifier.fillMaxSize().graphicsLayer { translationX = (-10 + 24 * p) * density; alpha = 1 - p })
        IronImage("hr", Modifier.fillMaxSize().graphicsLayer { translationX = (10 - 24 * p) * density; alpha = 1 - p })
        IronImage("h1", Modifier.fillMaxSize().graphicsLayer { alpha = p })
    }
}

val FriendViolet = Color(0xFF7C4DBC)

/** Training together: each set puts a plate on your side; the bar leans to whoever is ahead. */
@Composable
fun TiltBar(left: Int, right: Int) {
    val lean by animateFloatAsState((right - left).coerceIn(-4, 4) * 2.6f, if (ironStill()) tween(0) else spring(dampingRatio = .6f, stiffness = 120f), label = "lean")
    val label = tr("{0} sets on their side, {1} on yours", left, right)
    Canvas(Modifier.fillMaxWidth().height(150.dp).graphicsLayer { rotationZ = lean }.clearAndSetSemantics { contentDescription = label }) {
        val d = density; val mid = size.height / 2
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFE9E9EE), Color(0xFF8B8C96), Color(0xFF5C5D67)), mid - 5 * d, mid + 5 * d), Offset(10 * d, mid - 5 * d), Size(size.width - 20 * d, 10 * d), CornerRadius(5 * d))
        fun side(n: Int, c: Color, sign: Int) = repeat(min(n, 6)) { i ->
            val h = (124 - i * 13) * d; val x = if (sign < 0) 24 * d + (min(n, 6) - 1 - i) * 19 * d else size.width - 24 * d - 15 * d - (min(n, 6) - 1 - i) * 19 * d
            val dark = androidx.compose.ui.graphics.lerp(c, Color.Black, .4f)
            drawRoundRect(Brush.horizontalGradient(listOf(dark, c, dark), x, x + 15 * d), Offset(x, mid - h / 2), Size(15 * d, h), CornerRadius(6 * d))
        }
        side(left, FriendViolet, -1); side(right, Color(0xFFC43A50), 1)
    }
}

/** Plates stacked by workouts done. */
@Composable
fun PlateStack(count: Int, most: Int, mine: Boolean, modifier: Modifier = Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    val h = min(13f, 190f / min(most, 24).coerceAtLeast(1) - 3).coerceAtLeast(3f)
    Text("$count", fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 30.sp)
    val b = Brush.horizontalGradient(if (mine) listOf(Color(0xFF6D1424), Color(0xFFD2465A), Color(0xFF5A101D)) else listOf(Color(0xFF4D4E58), Color(0xFFB9BAC4), Color(0xFF43444D)))
    repeat(min(count, 24)) { Box(Modifier.fillMaxWidth().height(h.dp).clip(CircleShape).background(b)) }
}

/** A duel: whoever does more pushes the plate toward the other side. `part`: your share, 0 to 1. */
@Composable
fun DuelLane(part: Float) {
    val still = ironStill()
    val a = remember { Animatable(if (still) part else .5f) }
    LaunchedEffect(part) { if (still) a.snapTo(part) else a.animateTo(part, spring(dampingRatio = .7f, stiffness = 90f)) }
    BoxWithConstraints(Modifier.fillMaxWidth().height(80.dp).clearAndSetSemantics { }) {
        val x = 40.dp + (maxWidth - 80.dp) * a.value.coerceIn(.06f, .94f)
        Row(Modifier.align(Alignment.Center).fillMaxWidth().height(8.dp).clip(CircleShape)) { Box(Modifier.width(x).fillMaxHeight().background(Color(0xFFAA3847))); Box(Modifier.weight(1f).fillMaxHeight().background(FriendViolet)) }
        PlateView(listOf(3, 2, 4, 1, 3, 2, 4, 2), Modifier.offset(x = x - 40.dp).size(80.dp))
    }
}

/** Two people side by side: longer is more. */
@Composable
fun MirrorRow(title: String, a: Double, b: Double, textA: String, textB: String) {
    val top = maxOf(a, b, .0001)
    val label = "$title: " + tr("You") + " $textA, $textB"
    Column(Modifier.clearAndSetSemantics { contentDescription = label }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, color = Brand.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        BoxWithConstraints(Modifier.fillMaxWidth().height(32.dp)) {
            val half = (maxWidth - 3.dp) / 2
            @Composable fun bar(t: String, part: Float, c: Color, m: Modifier, end: Boolean) = Box(m.width(maxOf(half * part, 52.dp)).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(c).padding(horizontal = 9.dp), contentAlignment = if (end) Alignment.CenterEnd else Alignment.CenterStart) {
                Text(t, color = Color.White, fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, softWrap = false)
            }
            Box(Modifier.align(Alignment.CenterStart).width(half), contentAlignment = Alignment.CenterEnd) { bar(textA, (a / top).toFloat(), Brand.Blue, Modifier, false) }
            Box(Modifier.align(Alignment.CenterEnd).width(half), contentAlignment = Alignment.CenterStart) { bar(textB, (b / top).toFloat(), Color(0xFF6A3DB0), Modifier, true) }
        }
    }
}

/** A jar with a ball for each step done. */
@Composable
fun JarView(filled: Int, total: Int) {
    val dark = ThemePrefs.isDark
    val label = tr("{0} of {1} balls in the jar", filled, total)
    Canvas(Modifier.fillMaxWidth().height(250.dp).clearAndSetSemantics { contentDescription = label }) {
        val k = min(size.width / 300, size.height / 300); val ox = (size.width - 300 * k) / 2
        fun p(x: Float, y: Float) = Offset(ox + x * k, y * k)
        val jar = Path().apply {
            fun m(x: Float, y: Float) = p(x, y).let { moveTo(it.x, it.y) }
            fun l(x: Float, y: Float) = p(x, y).let { lineTo(it.x, it.y) }
            fun q(a: Float, b: Float, x: Float, y: Float) { val c = p(a, b); val e = p(x, y); quadraticTo(c.x, c.y, e.x, e.y) }
            m(70f, 52f); l(70f, 74f); q(44f, 88f, 44f, 118f); l(44f, 262f); q(44f, 288f, 70f, 288f); l(230f, 288f); q(256f, 288f, 256f, 262f); l(256f, 118f); q(256f, 88f, 230f, 74f); l(230f, 52f); close()
        }
        drawPath(jar, if (dark) Color(0xFF25262D) else Color(0xFFF4F6FA)); drawPath(jar, Color(0xFFA9AAB5), style = Stroke(4 * k))
        // The balls get smaller when there are more to fit.
        val n = total.coerceIn(1, 40); val cols = if (n <= 12) 4 else if (n <= 24) 6 else 8; val rows = (n + cols - 1) / cols
        val d = min(196f / cols, 190f / rows); val colors = listOf(Color(0xFFAA3847), Color(0xFFC9596A), Color(0xFF8C2435))
        for (i in 0 until filled.coerceIn(0, n)) {
            val o = p(52 + d * (i % cols + .5f) + (196 - d * cols) / 2, 282 - d * (i / cols + .5f)); val r = d / 2 * .96f * k
            drawCircle(colors[i * 7 % 3], r, o); drawCircle(Color.White.copy(alpha = .45f), r * .25f, Offset(o.x - r * .3f, o.y - r * .35f))
        }
        drawRoundRect(if (dark) Color(0xFF5A5B66) else Color(0xFF3B3C45), p(60f, 26f), Size(180 * k, 28 * k), CornerRadius(8 * k))
    }
}

// Posts

private val stripShades = listOf(Color(0xFF8C2435), Color(0xFFAA3847), Color(0xFFC05A68), Color(0xFFD58793), Color(0xFFE6B3BB))

/** Sets per muscle as one bar with names under it. */
@Composable
fun MuscleStrip(muscles: List<Pair<String, Int>>) {
    val m = muscles.filter { it.second > 0 }.take(5)
    if (m.isEmpty()) return
    val label = m.joinToString { "${it.first} ${it.second}" }
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label }, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        m.forEachIndexed { i, x ->
            Column(Modifier.weight(x.second.toFloat())) {
                Box(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(5.dp)).background(stripShades[i]))
                Text(x.first, Modifier.padding(top = 4.dp), color = Brand.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

enum class StampWord(val key: String, private val en: String, private val light: Long, private val dark: Long, val tilt: Float) {
    HUGE("huge", "HUGE", 0xFFAA3847, 0xFFF0637A, -5f), BEAST("beast", "BEAST", 0xFF17181C, 0xFFF5F5F7, 3f), CLEAN("clean", "CLEAN", 0xFFAA3847, 0xFFF0637A, -2f),
    RESPECT("respect", "RESPECT", 0xFF6A3DB0, 0xFFB794F0, 4f), NICE("nice", "NICE LIFT", 0xFF17181C, 0xFFF5F5F7, 2f), STRONG("strong", "SO STRONG", 0xFF6A3DB0, 0xFFB794F0, -3f);
    val word: String get() = tr(en)
    val color: Color get() = Color(if (ThemePrefs.isDark) dark else light)
    companion object { fun of(k: String?) = entries.firstOrNull { it.key == k } }
}

@Composable
fun StampView(s: StampWord, count: Int) {
    val label = "${s.word}, $count"
    Row(Modifier.graphicsLayer { rotationZ = s.tilt }.border(4.dp, s.color, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 2.dp).clearAndSetSemantics { contentDescription = label }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(s.word, color = s.color, fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 36.sp)
        if (count > 1) Text("×$count", color = s.color, fontFamily = Condensed, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}
