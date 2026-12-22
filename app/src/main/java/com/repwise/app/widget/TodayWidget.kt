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
import androidx.glance.layout.fillMaxSize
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
)

object WidgetData {
    private const val NAME = "widget"

    fun save(ctx: Context, plan: WorkoutPlan?, goal: WeekGoal?, inProgress: Boolean) {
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
        )
    }

    fun clear(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().clear().apply()

    suspend fun refresh(ctx: Context) = runCatching { TodayWidget().updateAll(ctx) }
}

/** The barbell on the right side of the widget, small enough for a widget's memory limit. */
private fun barbell(ctx: Context): Bitmap? = runCatching {
    ctx.assets.open("bar/face.webp").use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }) }
}.getOrNull()

class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetData.load(context)
        val bar = barbell(context)
        provideContent { Content(s, bar) }
    }

    @Composable
    private fun Content(s: WidgetSnapshot, bar: Bitmap?) {
        val white = ColorProvider(Color.White)
        val rose = ColorProvider(Color(0xFFF0637A))
        val muted = ColorProvider(Color(0xFFA8A9B2))
        Box(
            GlanceModifier.fillMaxSize().background(Color(0xFF16171B)).cornerRadius(24.dp).clickable(actionStartActivity<MainActivity>()),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (bar != null) Image(ImageProvider(bar), contentDescription = null, modifier = GlanceModifier.size(width = 150.dp, height = 135.dp))
            Column(GlanceModifier.fillMaxSize().padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 96.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.label, style = TextStyle(color = rose, fontSize = 11.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text(s.title, style = TextStyle(color = white, fontSize = 21.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                if (s.target > 0) Text(tr("{0} of {1} this week", s.workouts, s.target), style = TextStyle(color = muted, fontSize = 13.sp), maxLines = 1)
                else if (s.muscles.isNotEmpty()) Text(s.muscles, style = TextStyle(color = muted, fontSize = 12.sp), maxLines = 1)
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}
