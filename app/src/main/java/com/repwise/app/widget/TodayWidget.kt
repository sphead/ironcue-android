package com.repwise.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.repwise.app.MainActivity
import com.repwise.app.engine.WeekGoal
import com.repwise.app.engine.WorkoutPlan
import com.repwise.app.engine.tr

/** What the home-screen widget shows. The app writes it when it goes to the background. */
data class WidgetSnapshot(
    val label: String,
    val title: String,
    val muscles: String,
    val workouts: Int,
    val target: Int,
    /** The piece you're forging, minutes per exercise, and the last workout's plate. */
    val piece: String, val minutes: List<Int>, val grooves: List<Int>,
)

object WidgetData {
    private const val NAME = "widget"

    fun save(ctx: Context, plan: WorkoutPlan?, goal: WeekGoal?, inProgress: Boolean, piece: String? = null, grooves: List<Int> = emptyList()) {
        val p = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        val e = p.edit()
        if (plan != null || inProgress) {
            e.putString("label", if (inProgress) tr("IN PROGRESS") else tr("TODAY · ABOUT {0} MIN", plan!!.estimatedMinutes))
            e.putString("title", when {
                inProgress -> tr("Continue workout")
                plan!!.items.isEmpty() -> tr("Rest day")
                else -> tr("{0} day", plan.day.label)
            })
            e.putString("muscles", plan?.day?.muscles?.take(3)?.joinToString(" · ") { it.label } ?: "")
        }
        if (plan != null) e.putString("minutes", com.repwise.app.engine.SessionPlanner.minutesEach(plan.items).take(12).joinToString(",") { maxOf(1, Math.round(it).toInt()).toString() })
        piece?.let { e.putString("piece", it) }
        e.putString("grooves", grooves.joinToString(","))
        goal?.let { e.putInt("workouts", it.workouts).putInt("target", it.target) }
        e.apply()
    }

    fun load(ctx: Context): WidgetSnapshot {
        val p = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        return WidgetSnapshot(
            p.getString("label", null) ?: tr("TODAY"),
            p.getString("title", null) ?: tr("Open Ironcue to plan today"),
            p.getString("muscles", "") ?: "",
            p.getInt("workouts", 0),
            p.getInt("target", 0),
            p.getString("piece", null)?.takeIf { Regex("^(kb|db|pl|hd)[0-9]{2}$").matches(it) } ?: "kb00",
            p.getString("minutes", null).orEmpty().split(',').mapNotNull { it.toIntOrNull() }.take(12), p.getString("grooves", null).orEmpty().split(',').mapNotNull { it.toIntOrNull() }.take(8),
        )
    }

    fun clear(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().clear().apply()

    suspend fun refresh(ctx: Context) = runCatching { TodayWidget().updateAll(ctx); PlateWidget().updateAll(ctx) }
}

private fun dark(ctx: Context) = ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES

/** The piece, small enough for a widget's memory limit. */
private fun piece(ctx: Context, name: String): Bitmap? = runCatching {
    ctx.assets.open("iron/$name.webp").use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }) }
}.getOrNull()

/** Today's workout as one bar: longer parts take more minutes. */
private fun strip(minutes: List<Int>): Bitmap? {
    if (minutes.isEmpty()) return null
    val w = 480f; val h = 48f; val gap = 9f; val b = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(b)
    val unit = (w - gap * (minutes.size - 1)) / minutes.sumOf { maxOf(it, 1) }; var x = 0f
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    minutes.forEachIndexed { i, m -> p.color = if (i == 0) 0xFFB82A43.toInt() else 0x80B82A43.toInt(); val pw = unit * maxOf(m, 1); c.drawRoundRect(x, 0f, x + pw, h, 12f, 12f, p); x += pw + gap }
    return b
}

private class Look(dark: Boolean) {
    val page = if (dark) Color(0xFF1B1C21) else Color.White
    val ink = ColorProvider(if (dark) Color(0xFFF5F5F7) else Color(0xFF17181C))
    val muted = ColorProvider(if (dark) Color(0xFFA8A9B2) else Color(0xFF5B5D67))
    val red = ColorProvider(if (dark) Color(0xFFF0637A) else Color(0xFFB3243E))
}

/** Today's workout: the strip, your week, and the piece you're forging. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetData.load(context); val art = piece(context, s.piece); val bar = strip(s.minutes); val look = Look(dark(context))
        provideContent {
            Box(GlanceModifier.fillMaxSize().background(look.page).cornerRadius(24.dp).clickable(actionStartActivity<MainActivity>()), contentAlignment = Alignment.CenterEnd) {
                if (art != null) Box(GlanceModifier.padding(end = 12.dp)) { Image(ImageProvider(art), contentDescription = null, modifier = GlanceModifier.size(96.dp)) }
                Column(GlanceModifier.fillMaxSize().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 116.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.label, style = TextStyle(color = look.red, fontSize = 11.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text(s.title, style = TextStyle(color = look.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                    if (bar != null) Box(GlanceModifier.padding(top = 5.dp, bottom = 5.dp)) { Image(ImageProvider(bar), contentDescription = null, modifier = GlanceModifier.fillMaxWidth().height(16.dp), contentScale = ContentScale.FillBounds) }
                    if (s.target > 0) Text(tr("{0} of {1} this week", s.workouts, s.target), style = TextStyle(color = look.muted, fontSize = 13.sp), maxLines = 1)
                    else if (s.muscles.isNotEmpty()) Text(s.muscles, style = TextStyle(color = look.muted, fontSize = 12.sp), maxLines = 1)
                }
            }
        }
    }
}

/** The plate from your last workout, with your week in the middle. */
class PlateWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetData.load(context); val look = Look(dark(context))
        val art = com.repwise.app.ui.plateBitmap(context, s.grooves, "${s.workouts}/${maxOf(s.target, s.workouts)}", tr("this week"), 360)
        provideContent {
            Box(GlanceModifier.fillMaxSize().background(look.page).cornerRadius(24.dp).padding(10.dp).clickable(actionStartActivity<MainActivity>()), contentAlignment = Alignment.Center) {
                Image(ImageProvider(art), contentDescription = tr("{0} of {1} this week", s.workouts, s.target), modifier = GlanceModifier.fillMaxSize())
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

class PlateWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PlateWidget()
}
