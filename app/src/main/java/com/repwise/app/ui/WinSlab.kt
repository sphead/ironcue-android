package com.repwise.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.repwise.app.R
import com.repwise.app.engine.Win
import com.repwise.app.engine.WinKind
import com.repwise.app.engine.WinRecord
import com.repwise.app.engine.tr
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// The slab of iron a win is written on, drawn once as pictures, then only moved and masked. Same on iOS (WinSlab.swift).

/** What a slab shows: the win itself, your badges, or your records. */
internal enum class SlabPage { WIN, BADGES, RECORDS }

internal class SlabContent(val win: Win, val page: SlabPage, val hide: Boolean, val badges: List<Pair<Int, String>>, val records: List<WinRecord>)

/** The still pictures of one slab. Sizes are in points; each point is [scale] pixels. */
internal class SlabArt(val w: Float, val h: Float, val scale: Float, val cold: Bitmap, val after: Bitmap, val hot: Bitmap, val glow: Bitmap, val top: Float, val bottom: Float) {
    val box = RectF(0f, 0f, w, h)
}

internal object Slab {
    private fun font(ctx: Context, id: Int): Typeface = runCatching { ResourcesCompat.getFont(ctx, id) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    private fun asset(ctx: Context, path: String): Bitmap? = runCatching { ctx.assets.open(path).use { BitmapFactory.decodeStream(it) } }.getOrNull()

    private class Line(val text: String, val x: Float, val y: Float, val size: Float, val big: Boolean)

    private fun metal(kind: WinKind, top: Float, bottom: Float): Shader = when (kind) {
        WinKind.WEEK -> LinearGradient(0f, top, 0f, bottom, intArrayOf(0xFFFFF3C0.toInt(), 0xFFFFD766.toInt(), 0xFFFFB02E.toInt(), 0xFFFF8420.toInt(), 0xFFFFC04A.toInt()), floatArrayOf(0f, .16f, .5f, .8f, 1f), Shader.TileMode.CLAMP)
        WinKind.STRENGTH -> LinearGradient(0f, top, 0f, bottom, intArrayOf(0xFFFFE0A0.toInt(), 0xFFFF9A3E.toInt(), 0xFFFF5328.toInt(), 0xFFD42A3C.toInt()), floatArrayOf(0f, .38f, .78f, 1f), Shader.TileMode.CLAMP)
        WinKind.BADGE -> LinearGradient(0f, top, 0f, bottom, intArrayOf(0xFFFFFFFF.toInt(), 0xFFCFD3DA.toInt(), 0xFF8E939D.toInt(), 0xFFF4F5F7.toInt(), 0xFFA9ADB6.toInt()), floatArrayOf(0f, .42f, .5f, .56f, 1f), Shader.TileMode.CLAMP)
    }

    /** [insetTop] and [insetBottom]: space kept free for the clock at the top and the buttons at the bottom. */
    fun build(ctx: Context, c: SlabContent, w: Float, h: Float, scale: Float, insetTop: Float, insetBottom: Float): SlabArt {
        val kind = c.win.kind
        val number = font(ctx, R.font.barlow_condensed_700); val heavy = font(ctx, R.font.jakarta_800)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textAlign = Paint.Align.CENTER }
        val pw = max(1, (w * scale).toInt()); val ph = max(1, (h * scale).toInt())
        fun layer(draw: (Canvas) -> Unit) = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888).also { Canvas(it).apply { scale(scale, scale); draw(this) } }
        fun fit(t: String, face: Typeface, size: Float, room: Float): Float { p.typeface = face; p.textSize = size; val m = p.measureText(t); return if (m > room) size * room / m else size }

        val pad = 22f; val room = w - pad * 2
        val top = insetTop + 60f; val bottom = h - insetBottom
        val lines = mutableListOf<Line>()
        class Medal(val tier: Int, val text: String, val cx: Float, val cy: Float, val side: Float)
        val medals = mutableListOf<Medal>()
        fun words(t: String, y: Float, size: Float) { lines += Line(t, w / 2, y, fit(t, heavy, size, room), false) }

        when (c.page) {
            SlabPage.WIN -> if (kind == WinKind.BADGE) {
                val side = min(w - 90f, bottom - top - 130f); val cy = top + 44f + (bottom - top - 84f) / 2
                medals += Medal(c.win.tier, c.win.medal.orEmpty(), w / 2, cy, side)
                words(c.win.top, top + 20f, 17f); words(c.win.sub, cy + side / 2 + 36f, 28f)
            } else {
                val text = if (c.hide) c.win.hiddenLines else c.win.lines
                p.typeface = number; p.textSize = 100f
                val sizes = text.map { 100f * room / max(1f, p.measureText(it)) }
                val gap = 16f; val cap = .7f
                val tall = sizes.sum() * cap + gap * (text.size - 1); val space = bottom - top - 84f; val q = min(1f, space / tall)
                var y = top + 44f + (space - tall * q) / 2
                text.forEachIndexed { i, t -> y += sizes[i] * q * cap; lines += Line(t, w / 2, y, sizes[i] * q, true); y += gap * q }
                words(c.win.top, top + 20f, 17f); words(if (c.hide) c.win.hiddenSub else c.win.sub, y - gap * q + 32f, 21f)
            }
            SlabPage.BADGES -> {
                words(tr("My badges"), top + 28f, 30f)
                val rows = (c.badges.size + 1) / 2; val side = min(148f, min(room / 2.15f, (bottom - top - 60f) / 3.05f))
                val start = top + 66f + max(0f, (bottom - top - 66f - side * 1.05f * rows) / 2)
                c.badges.forEachIndexed { i, b ->
                    val alone = i == c.badges.lastIndex && i % 2 == 0
                    medals += Medal(b.first, b.second, w / 2 + (if (alone) 0f else if (i % 2 == 1) .57f else -.57f) * side, start + side * (.5f + (i / 2) * 1.05f), side)
                }
            }
            SlabPage.RECORDS -> {
                words(tr("My records"), top + 28f, 30f)
                val step = min(170f, (bottom - top - 50f) / max(1, c.records.size)); val start = top + 60f + max(0f, (bottom - top - 50f - step * c.records.size) / 2)
                c.records.forEachIndexed { i, r ->
                    val y = start + step * i + step * .72f; val t = if (c.hide) r.hidden else r.shown
                    lines += Line(t, w / 2, y, fit(t, number, min(120f, step * .8f), room), true); words(r.name, y + 24f, 17f)
                }
            }
        }

        val sheet = asset(ctx, "bar/med.webp")
        val hot = layer { g ->
            medals.forEach { m ->
                if (sheet != null) { val s = sheet.width / 5; val t = m.tier.coerceIn(0, 4); g.drawBitmap(sheet, android.graphics.Rect(s * t, 0, s * t + s, sheet.height), RectF(m.cx - m.side / 2, m.cy - m.side / 2, m.cx + m.side / 2, m.cy + m.side / 2), p) }
                p.color = 0xFFFFFFFF.toInt()
                val size = fit(m.text, number, m.side * .3f, m.side * .42f)
                p.typeface = number; p.textSize = size; p.setShadowLayer(m.side * .04f, 0f, 0f, 0xB0000000.toInt())
                g.drawText(m.text, m.cx - m.side * .025f, m.cy + size * .33f, p); p.clearShadowLayer()
            }
            lines.forEach { l ->
                p.typeface = if (l.big) number else heavy; p.textSize = l.size
                if (l.big) p.shader = metal(kind, l.y - l.size * .72f, l.y) else p.color = if (kind == WinKind.BADGE) 0xFFFFFFFF.toInt() else 0xFFFFE3CF.toInt()
                g.drawText(l.text, l.x, l.y, p); p.shader = null
            }
            // The lower edge in shadow and the upper one lit, so the letters look cast.
            p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND; p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP); p.typeface = number
            lines.filter { it.big }.forEach { l ->
                p.textSize = l.size
                p.color = when (kind) { WinKind.WEEK -> 0x99A13000.toInt(); WinKind.STRENGTH -> 0x995A0A14.toInt(); WinKind.BADGE -> 0x9930343C.toInt() }
                p.strokeWidth = 7f; g.drawText(l.text, l.x, l.y + 3f, p)
                p.color = if (kind == WinKind.BADGE) 0xCCFFB27A.toInt() else 0x66FFF0C0; p.strokeWidth = 2f; g.drawText(l.text, l.x, l.y - 1f, p)
            }
            p.style = Paint.Style.FILL; p.xfermode = null
        }

        fun metalOf(name: String) = asset(ctx, "iron/slab_$name.webp")
        val dark = metalOf("iron")
        val base = when (kind) { WinKind.WEEK -> metalOf("red"); WinKind.STRENGTH -> dark; WinKind.BADGE -> metalOf("steel") }
        fun ground(g: Canvas, b: Bitmap?) {
            g.drawColor(0xFF1B1417.toInt())
            if (b != null) { val k = max(w / b.width, h / b.height); g.drawBitmap(b, null, RectF(0f, 0f, b.width * k, b.height * k), p) }
        }
        val mark = ResourcesCompat.getDrawable(ctx.resources, R.drawable.ic_logo_tile, null)
        fun logo(g: Canvas) {
            p.typeface = heavy; p.textSize = 17f; val half = (34f + p.measureText("Ironcue")) / 2; val x = w / 2 - half; val y = insetTop + 8f
            mark?.let { it.setBounds(0, 0, 104, 104); g.save(); g.translate(x, y); g.scale(.25f, .25f); it.draw(g); g.restore() }
            p.textAlign = Paint.Align.LEFT; p.color = 0xFFF3E6E8.toInt(); g.drawText("Ironcue", x + 34f, y + 19f, p); p.textAlign = Paint.Align.CENTER
        }
        val after = layer { ground(it, base); logo(it) }
        val cold = layer { g ->
            ground(g, if (kind == WinKind.BADGE) dark else base)
            // The week's letters are an empty mould you can see before the metal runs in.
            if (kind == WinKind.WEEK) lines.filter { it.big }.forEach { l ->
                p.typeface = number; p.textSize = l.size
                p.color = 0x4DFF9AA8; g.drawText(l.text, l.x, l.y + 2f, p)
                p.color = 0xD91C0208.toInt(); g.drawText(l.text, l.x, l.y, p)
            }
            logo(g)
        }
        val small = Bitmap.createScaledBitmap(hot, max(1, (w / 3).toInt()), max(1, (h / 3).toInt()), true)
        val off = IntArray(2)
        val soft = small.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.NORMAL) }, off)
        val glow = Bitmap.createBitmap(small.width, small.height, Bitmap.Config.ARGB_8888)
        Canvas(glow).drawBitmap(soft, off[0].toFloat(), off[1].toFloat(), Paint().apply { color = when (kind) { WinKind.WEEK -> 0xFFFF9A28.toInt(); WinKind.STRENGTH -> 0xFFFF5A2C.toInt(); WinKind.BADGE -> 0xFF8A7466.toInt() } })
        return SlabArt(w, h, scale, cold, after, hot, glow, top - 10f, bottom)
    }

    /** The finished slab as a picture for Stories, 1080 × 1920. */
    fun picture(ctx: Context, c: SlabContent): Bitmap {
        val art = build(ctx, c, 360f, 640f, 3f, 24f, 48f)
        val fx = SlabFx(c.win.kind, true).apply { finish(); t = 9f }
        return Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888).also { fx.draw(Canvas(it), art) }
    }
}

/** Everything that moves on a slab. [step] moves it on, [draw] paints it. The same code draws the screen and the video. */
internal class SlabFx(val kind: WinKind, val still: Boolean) {
    private class Spark(var x: Float, var y: Float, val vx: Float, var vy: Float, var life: Float, val size: Float)
    private class Crack(val points: List<Pair<Float, Float>>, val width: Float, val born: Float)
    private class Piece(val shape: Path, val x: Float, val y: Float, val vx: Float, val vy: Float, val spin: Float, val wait: Float)

    var part = 0f; var done = false; var t = 0f; var holding = false; var auto = false; var taps = 0
    var onDone: () -> Unit = {}
    /** A small buzz; true for the big one at the end. */
    var onBuzz: (Boolean) -> Unit = {}
    private var clock = 0f; private var autoAt = 0f; private var shake = 0f
    private var x = 0f; private var y = 0f
    private var sparks = mutableListOf<Spark>(); private var cracks = mutableListOf<Crack>(); private var pieces = emptyList<Piece>()
    private val rubbed = Path(); private var rubs = 0; private val cells = HashSet<Int>()
    private val rnd = Random(System.nanoTime())
    private fun r() = rnd.nextFloat()

    val moving: Boolean get() = holding || auto || sparks.isNotEmpty() || shake > 0f || (done && t < 3f) || (!done && cracks.any { clock - it.born < .5f })

    fun press(px: Float, py: Float, art: SlabArt) {
        if (done || auto) return
        x = px; y = py
        if (still) { finish(); return }
        when (kind) {
            WinKind.STRENGTH -> tap(px, py, art)
            WinKind.BADGE -> { holding = true; rub(px, py, px, py, art) }
            WinKind.WEEK -> { holding = true; onBuzz(false) }
        }
    }
    fun move(px: Float, py: Float, art: SlabArt) { if (!holding || done) return; if (kind == WinKind.BADGE) rub(px, py, x, y, art); x = px; y = py }
    fun lift() { holding = false }
    /** Plays by itself: for screen readers, and for the video. */
    fun play(art: SlabArt) { if (done || auto) return; if (still) finish() else { auto = true; x = art.w / 2; y = art.h / 2 } }
    /** Another slab was swiped in: a short flash, no cracks. */
    fun swap(art: SlabArt) { cracks.clear(); pieces = emptyList(); t = if (still) 9f else .25f; if (!still) burst(26, art.w / 2, art.h * .4f, 340f) }

    fun finish() { if (done) return; done = true; holding = false; auto = false; t = if (still) 9f else 0f; onBuzz(true); onDone() }

    private fun burst(n: Int, px: Float, py: Float, force: Float) {
        if (still) return
        repeat(n) { if (sparks.size < 150) { val a = r() * 2 * PI.toFloat(); val f = force * (.3f + r()); sparks += Spark(px, py, cos(a) * f, sin(a) * f - force * .4f, 1f, 1f + r() * 2f) } }
    }

    private fun tap(px: Float, py: Float, art: SlabArt) {
        x = px; y = py; taps++; onBuzz(false); crack(px, py); burst(26, px, py, 340f); shake = 7f
        if (taps >= 3) { shatter(art); finish(); celebrate(art) }
    }

    private fun crack(px: Float, py: Float) {
        val n = 6 + rnd.nextInt(3)
        repeat(n) { i ->
            var a = i.toFloat() / n * 6.283f + r() * .7f; var cx = px; var cy = py; val line = mutableListOf(px to py)
            repeat(9 + rnd.nextInt(7)) { j ->
                a += (r() - .5f) * 1.1f; val d = 18f + r() * 26f; cx += cos(a) * d; cy += sin(a) * d; line += cx to cy
                if (r() < .22f) {
                    var b = a + (if (r() < .5f) 1 else -1) * .9f; var bx = cx; var by = cy; val twig = mutableListOf(bx to by)
                    repeat(4) { b += (r() - .5f) * .9f; bx += cos(b) * 20f; by += sin(b) * 20f; twig += bx to by }
                    cracks += Crack(twig, 2.2f, clock + j * .014f)
                }
            }
            cracks += Crack(line, 4f, clock)
        }
    }

    private fun shatter(art: SlabArt) {
        val nx = 5; val ny = 8
        val pts = List(ny + 1) { j -> List(nx + 1) { i ->
            (i + if (i in 1 until nx) (r() - .5f) * .7f else 0f) * art.w / nx to (j + if (j in 1 until ny) (r() - .5f) * .7f else 0f) * art.h / ny
        } }
        pieces = (0 until ny).flatMap { j -> (0 until nx).map { i ->
            val q = listOf(pts[j][i], pts[j][i + 1], pts[j + 1][i + 1], pts[j + 1][i])
            val cx = q.sumOf { it.first.toDouble() }.toFloat() / 4; val cy = q.sumOf { it.second.toDouble() }.toFloat() / 4; val d = max(1f, hypot(cx - x, cy - y))
            Piece(Path().apply { moveTo(q[0].first - cx, q[0].second - cy); for (k in 1..3) lineTo(q[k].first - cx, q[k].second - cy); close() },
                cx, cy, (cx - x) / d * (120f + r() * 200f), (cy - y) / d * 160f - 160f - r() * 160f, (r() - .5f) * 285f, d / 2600f)
        } }
    }

    private fun rub(px: Float, py: Float, fromX: Float, fromY: Float, art: SlabArt) {
        if (rubs++ == 0 || (px == fromX && py == fromY)) { rubbed.moveTo(px, py); rubbed.lineTo(px + .1f, py) } else { if (rubs == 2) rubbed.moveTo(fromX, fromY); rubbed.lineTo(px, py) }
        val n = max(1, ceil(hypot(px - fromX, py - fromY) / 20f).toInt()); val tall = art.bottom - art.top
        for (i in 0..n) { val a = fromX + (px - fromX) * i / n; val b = fromY + (py - fromY) * i / n
            for (cx in 0 until 8) for (cy in 0 until 10) if (hypot((cx + .5f) * art.w / 8 - a, art.top + (cy + .5f) * tall / 10 - b) < 46f) cells += cx * 10 + cy }
        part = min(1f, cells.size / 80f / .62f)
        if (!still) { val dir = atan2(py - fromY, px - fromX) + PI.toFloat(); repeat(5) { if (sparks.size < 150) { val a = dir + (r() - .5f) * 1.1f; val f = 160f + r() * 330f; sparks += Spark(px, py, cos(a) * f, sin(a) * f - 60f, .9f, 1f + r() * 1.6f) } } }
        if (part >= 1f) { finish(); celebrate(art) }
    }

    private fun celebrate(art: SlabArt) { for (i in 0 until 9) burst(if (kind == WinKind.STRENGTH) 6 else 12, art.w * (.1f + i * .1f), art.h * .4f, 430f) }

    fun step(dt: Float, art: SlabArt) {
        clock += dt; if (done) t += dt
        if (shake > 0f) shake = if (shake < .5f) 0f else shake * exp(-7.6f * dt)
        if (!done && auto && kind != WinKind.WEEK) {
            autoAt += dt
            if (kind == WinKind.STRENGTH) { if (autoAt > .3f + taps * .55f) tap(art.w * listOf(.35f, .7f, .5f)[taps], art.h * listOf(.35f, .5f, .4f)[taps], art) }
            else {
                val q = autoAt * 4.2f; val i = floor(q).toInt(); val u = q - i; val px = art.w * if (i % 2 == 1) 1 - u else u; val py = art.top + (art.bottom - art.top) / 5 * (i + .5f)
                if (i < 5) { if (rubs == 0) { x = px; y = py }; rub(px, py, x, y, art); x = px; y = py } else { finish(); celebrate(art) }
            }
        }
        if (!done && kind == WinKind.WEEK && (holding || auto)) {
            part += dt / 2.3f; burst(2, x, level(art), 200f)
            if (part >= 1f) { finish(); celebrate(art) }
        }
        val it = sparks.iterator()
        while (it.hasNext()) { val s = it.next(); s.x += s.vx * dt; s.y += s.vy * dt; s.vy += 620f * dt; s.life -= dt * 1.35f; if (s.life <= 0f) it.remove() }
    }

    private fun level(a: SlabArt) = a.bottom - (a.bottom - a.top) * part

    private val img = Paint(Paint.FILTER_BITMAP_FLAG); private val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val over = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
    private val keep = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }

    /** Paints on a canvas of art.w × art.h points. */
    fun draw(c: Canvas, a: SlabArt) {
        c.save(); c.scale(a.scale, a.scale)
        val jolt = if (done && !still) max(shake, max(0f, 1 - t / .35f) * 7f) else shake
        if (jolt > 0f) c.translate((r() - .5f) * jolt, (r() - .5f) * jolt)
        c.drawBitmap(if (done) a.after else a.cold, null, a.box, img)
        if (cracks.isNotEmpty()) paintCracks(c, if (done) max(.15f, 1 - t * 1.2f) else 1f)
        if (done) {
            var g = (if (still) .4f else .42f + 1.1f * exp(-t * 2.2f)) * when (kind) { WinKind.WEEK -> .8f; WinKind.STRENGTH -> 1f; WinKind.BADGE -> .5f }
            while (g > 0f) { add.alpha = (min(1f, g) * 255).toInt(); c.drawBitmap(a.glow, null, a.box, add); g -= 1f }
            c.drawBitmap(a.hot, null, a.box, img)
            if (t < .5f && !still) { add.alpha = 255; val f = (1 - t * 2) * .55f; c.drawRect(a.box, Paint().apply { xfermode = add.xfermode; color = if (kind == WinKind.BADGE) 0xFFCFD6E4.toInt() else 0xFFFF8A4A.toInt(); alpha = (f * 255).toInt() }) }
            paintPieces(c, a)
        } else if (kind == WinKind.WEEK && part > 0f) pour(c, a) else if (kind == WinKind.BADGE && rubs > 0) polish(c, a)
        add.alpha = 255
        sparks.forEach { s ->
            pen.xfermode = add.xfermode; pen.strokeCap = Paint.Cap.ROUND; pen.color = if (s.life > .6f) 0xFFFFE9B8.toInt() else 0xFFFF8A3A.toInt(); pen.alpha = (s.life.coerceIn(0f, 1f) * 255).toInt(); pen.strokeWidth = s.size
            c.drawLine(s.x, s.y, s.x - s.vx * .035f, s.y - s.vy * .035f, pen)
        }
        pen.xfermode = null; pen.alpha = 255
        c.restore()
    }

    private fun pour(c: Canvas, a: SlabArt) {
        val y0 = level(a)
        fun wave(px: Float) = y0 + sin(px / a.w * 9 + clock * 5.9f) * 5 + sin(px / a.w * 17 - clock * 4.2f) * 3
        val heat = Paint().apply { xfermode = add.xfermode; shader = LinearGradient(0f, y0 - 70, 0f, y0 + 240, intArrayOf(0x00FF781E, 0x57FF781E, 0x1AFF5014), floatArrayOf(0f, .25f, 1f), Shader.TileMode.CLAMP) }
        c.drawRect(0f, y0 - 70, a.w, a.h, heat)
        val top = Path(); var px = 0f; top.moveTo(0f, wave(0f)); while (px < a.w) { px += 12f; top.lineTo(px, wave(px)) }
        val full = Path(top).apply { lineTo(px, a.h); lineTo(0f, a.h); close() }
        val n = c.saveLayer(a.box, null)
        c.save(); c.clipPath(full); c.drawBitmap(a.hot, null, a.box, img); c.restore()
        pen.xfermode = over.xfermode; pen.color = 0xFFFFFBE0.toInt(); pen.strokeWidth = 12f; c.drawPath(top, pen); pen.xfermode = null
        c.restoreToCount(n)
        if (holding || auto) {
            val stream = Path().apply { moveTo(x + sin(clock * 5) * 4, -20f); quadTo(x + sin(clock * 7.7f) * 5, y0 / 2, x, y0) }
            pen.strokeCap = Paint.Cap.ROUND
            for ((w, col) in listOf(34f to 0x40FF6E14, 15f to 0xFFFF9A2A.toInt(), 6f to 0xFFFFF2B8.toInt())) { pen.color = col; pen.strokeWidth = w * (1 + sin(clock * 16) * .08f); c.drawPath(stream, pen) }
        }
    }

    private fun polish(c: Canvas, a: SlabArt) {
        val n = c.saveLayer(a.box, null)
        pen.strokeCap = Paint.Cap.ROUND
        pen.color = 0x73000000; pen.strokeWidth = 100f; c.drawPath(rubbed, pen)
        pen.color = 0xFF000000.toInt(); pen.strokeWidth = 86f; c.drawPath(rubbed, pen)
        val m = c.saveLayer(a.box, keep)
        c.drawBitmap(a.after, null, a.box, img); c.drawBitmap(a.hot, null, a.box, img)
        c.restoreToCount(m); c.restoreToCount(n)
        if (holding || auto) c.drawCircle(x, y, 80f, Paint().apply { xfermode = add.xfermode; shader = RadialGradient(x, y, 80f, 0xAAFFB060.toInt(), 0x00FFB060, Shader.TileMode.CLAMP) })
    }

    private fun paintCracks(c: Canvas, strength: Float) {
        pen.strokeCap = Paint.Cap.BUTT
        val shown = cracks.mapNotNull { k ->
            val n = min(k.points.size, 1 + floor((clock - k.born) / .016f).toInt())
            if (n < 2) null else k.width to Path().apply { moveTo(k.points[0].first, k.points[0].second); for (i in 1 until n) lineTo(k.points[i].first, k.points[i].second) }
        }
        for ((wide, col, alpha) in listOf(Triple(5f, 0xFFFF5A1E.toInt(), .22f), Triple(1.5f, 0xFFFF7A2C.toInt(), .95f), Triple(.6f, 0xFFFFEDB0.toInt(), 1f))) {
            pen.color = col; pen.alpha = (alpha * strength * 255).toInt()
            shown.forEach { (w, path) -> pen.strokeWidth = w * wide; c.drawPath(path, pen) }
        }
        pen.alpha = 255
    }

    private fun paintPieces(c: Canvas, a: SlabArt) {
        if (pieces.isEmpty()) return
        if (t > 1.5f) { pieces = emptyList(); return }
        pen.color = 0xFFFF8A3A.toInt(); pen.strokeWidth = 2.5f
        pieces.forEach { p ->
            val u = max(0f, t - p.wait); val fall = p.vy * u + 900 * u * u
            if (p.y + fall > a.h + 120) return@forEach
            c.save(); c.translate(p.x + p.vx * u, p.y + fall); c.rotate(p.spin * u); val k = 1 + u * .25f; c.scale(k, k)
            c.drawPath(p.shape, pen); c.clipPath(p.shape)
            c.drawBitmap(a.cold, null, RectF(-p.x, -p.y, a.w - p.x, a.h - p.y), img); c.restore()
        }
    }
}
