package com.repwise.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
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

/** The weekly ring as a bitmap (Glance can't draw arcs itself). */
private fun ringBitmap(progress: Float, px: Int = 180): Bitmap {
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val stroke = px * 0.11f
    val rect = RectF(stroke / 2, stroke / 2, px - stroke / 2, px - stroke / 2)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
    p.color = 0x40FFFFFF
    c.drawArc(rect, 0f, 360f, false, p)
    if (progress > 0f) {
        p.color = android.graphics.Color.WHITE
        c.drawArc(rect, -90f, 360f * progress.coerceIn(0f, 1f), false, p)
    }
    return bmp
}

class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = WidgetData.load(context)
        provideContent { Content(s) }
    }

    @Composable
    private fun Content(s: WidgetSnapshot) {
        val white = ColorProvider(Color.White)
        val pale = ColorProvider(Color(0xFFC9DAFF))
        Row(
            GlanceModifier.fillMaxSize().background(Color(0xFF2563EB)).cornerRadius(22.dp).padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(GlanceModifier.defaultWeight()) {
                Text(s.label, style = TextStyle(color = pale, fontSize = 11.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text(s.title, style = TextStyle(color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                if (s.muscles.isNotEmpty()) Text(s.muscles, style = TextStyle(color = pale, fontSize = 12.sp), maxLines = 1)
            }
            if (s.target > 0) {
                Spacer(GlanceModifier.width(10.dp))
                Box(GlanceModifier.size(64.dp), contentAlignment = Alignment.Center) {
                    Image(ImageProvider(ringBitmap(s.workouts.toFloat() / s.target)), contentDescription = tr("{0} of {1} workouts this week", s.workouts, s.target), modifier = GlanceModifier.size(64.dp))
                    Text("${s.workouts}/${s.target}", style = TextStyle(color = white, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}
