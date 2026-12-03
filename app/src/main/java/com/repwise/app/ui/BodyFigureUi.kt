package com.repwise.app.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.repwise.app.engine.BodyArea
import com.repwise.app.engine.BodyMap
import com.repwise.app.engine.tr
import com.repwise.app.ui.theme.ThemePrefs

/** Woman or man body on the program pictures. Saved on the phone; defaults from the profile's sex. */
object BodyPrefs {
    private const val KEY = "body_figure"
    fun woman(context: Context, profileSex: String?): Boolean =
        when (context.getSharedPreferences("display", Context.MODE_PRIVATE).getString(KEY, null)) {
            "woman" -> true
            "man" -> false
            else -> profileSex == "F"
        }

    fun set(context: Context, woman: Boolean) {
        context.getSharedPreferences("display", Context.MODE_PRIVATE).edit().putString(KEY, if (woman) "woman" else "man").apply()
    }
}

/** Shared outlines (100 × 214 units), also used by the iPhone app. */
internal object BodyShapes {
    const val MALE = "M50 4 C57 4 61 9 61 16 C61 23 57 28 53 29 L53 33 C60 34 69 35 73 39 C77 43 78 50 79 58 L82 84 C83 92 84 100 84 106 C84 110 81 111 80 107 L76 88 C75 82 73 70 72 62 L71 74 C70 84 70 92 71 100 C73 112 72 126 70 140 L68 170 C67 184 67 196 68 206 C68 211 62 212 61 207 L58 172 C57 162 54 140 51 120 L50 118 L49 120 C46 140 43 162 42 172 L39 207 C38 212 32 211 32 206 C33 196 33 184 32 170 L30 140 C28 126 27 112 29 100 C30 92 30 84 29 74 L28 62 C27 70 25 82 24 88 L20 107 C19 111 16 110 16 106 C16 100 17 92 18 84 L21 58 C22 50 23 43 27 39 C31 35 40 34 47 33 L47 29 C43 28 39 23 39 16 C39 9 43 4 50 4 Z"
    const val FEMALE = "M50 5 C56.5 5 60.5 9.5 60.5 16 C60.5 22.5 56.5 27.5 52.5 28.5 L52.5 33 C58 34 65 35 68 39 C72 43 73 50 74 58 L77 84 C78 92 79 100 79 106 C79 110 76 111 75 107 L71 88 C70 82 68 70 67 62 C66.5 69 65 75 64.5 80 C66.5 89 72 97 72 108 C72 122 70 132 69 140 L67 170 C66 184 66 196 67 206 C67 211 61 212 60 207 L57 172 C56 162 54 140 51 122 L50 120 L49 122 C46 140 44 162 43 172 L40 207 C39 212 33 211 33 206 C34 196 34 184 33 170 L31 140 C30 132 28 122 28 108 C28 97 33.5 89 35.5 80 C35 75 33.5 69 33 62 C32 70 30 82 29 88 L25 107 C24 111 21 110 21 106 C21 100 22 92 23 84 L26 58 C27 50 28 43 32 39 C35 35 42 34 47.5 33 L47.5 28.5 C43.5 27.5 39.5 22.5 39.5 16 C39.5 9.5 43.5 5 50 5 Z"
    const val HAIR = "M38.5 17 C37 7 43 2.5 50 2.5 C57.5 2.5 63 7 61.5 17 C61 13 58 9 50 9 C43 9 39.5 12.5 38.5 17 Z M59 10 C66 13 67 24 63.5 33 C62.5 27 61 21 59.5 17 Z"

    data class Spot(val area: BodyArea, val x: Float, val y: Float, val rx: Float, val ry: Float)

    val FRONT = listOf(
        Spot(BodyArea.SHOULDERS, 29.5f, 42f, 7.5f, 6.5f), Spot(BodyArea.SHOULDERS, 70.5f, 42f, 7.5f, 6.5f),
        Spot(BodyArea.CHEST, 42f, 50f, 8.5f, 6.5f), Spot(BodyArea.CHEST, 58f, 50f, 8.5f, 6.5f),
        Spot(BodyArea.ARMS, 23.5f, 63f, 5f, 11f), Spot(BodyArea.ARMS, 76.5f, 63f, 5f, 11f),
        Spot(BodyArea.CORE, 50f, 74f, 9f, 15f),
        Spot(BodyArea.LEGS, 39.5f, 128f, 8.5f, 24f), Spot(BodyArea.LEGS, 60.5f, 128f, 8.5f, 24f),
        Spot(BodyArea.CALVES, 37.5f, 186f, 5f, 13f), Spot(BodyArea.CALVES, 62.5f, 186f, 5f, 13f),
    )
    val BACK = listOf(
        Spot(BodyArea.SHOULDERS, 29.5f, 42f, 7.5f, 6.5f), Spot(BodyArea.SHOULDERS, 70.5f, 42f, 7.5f, 6.5f),
        Spot(BodyArea.UPPER_BACK, 50f, 42f, 14f, 7f), Spot(BodyArea.BACK, 50f, 62f, 15f, 13f),
        Spot(BodyArea.ARMS_BACK, 23.5f, 63f, 5f, 11f), Spot(BodyArea.ARMS_BACK, 76.5f, 63f, 5f, 11f),
        Spot(BodyArea.GLUTES, 43f, 108f, 8.5f, 9f), Spot(BodyArea.GLUTES, 57f, 108f, 8.5f, 9f),
        Spot(BodyArea.LEGS_BACK, 39.5f, 138f, 8f, 20f), Spot(BodyArea.LEGS_BACK, 60.5f, 138f, 8f, 20f),
        Spot(BodyArea.CALVES, 37.5f, 182f, 5.5f, 13f), Spot(BodyArea.CALVES, 62.5f, 182f, 5.5f, 13f),
    )
}

private val MAIN = Color(0xFF3B82F6)
private val ALSO = Color(0xFF6EA8FF)

/**
 * A soft body outline (front or back) with the worked areas glowing blue: bright for the main focus, lighter for
 * the rest. [levels]: 0 little, 1 also worked, 2 main focus.
 */
@Composable
fun BodyFigure(levels: Map<BodyArea, Int>, back: Boolean, woman: Boolean, modifier: Modifier = Modifier) {
    val outline = remember(woman) { PathParser().parsePathString(if (woman) BodyShapes.FEMALE else BodyShapes.MALE).toPath() }
    val hair = remember(woman) { if (woman) PathParser().parsePathString(BodyShapes.HAIR).toPath() else Path() }
    val dark = ThemePrefs.isDark
    val base = if (dark) Color(0xFF3A4150) else Color(0xFFD3D9E3)
    val hairColor = if (dark) Color(0xFF2A2F39) else Color(0xFFB7C0CE)
    val main = BodyMap.mainText(levels)
    val desc = (if (back) tr("Back of the body") else tr("Front of the body")) + ": " +
        (main?.let { tr("works {0}", it) } ?: tr("works the whole body"))
    Canvas(modifier.semantics { contentDescription = desc }) {
        // Fit the 100 × 214 drawing inside the canvas, centred.
        val s = minOf(size.width / 100f, size.height / 214f)
        val dx = (size.width - 100f * s) / 2f
        val dy = (size.height - 214f * s) / 2f
        translate(dx, dy) {
            scale(s, s, pivot = Offset.Zero) {
                drawPath(outline, base)
                if (woman) drawPath(hair, hairColor)
                clipPath(outline) {
                    (if (back) BodyShapes.BACK else BodyShapes.FRONT).forEach { spot ->
                        val lv = levels[spot.area] ?: 0
                        if (lv <= 0) return@forEach
                        val c = if (lv >= 2) MAIN else ALSO.copy(alpha = 0.75f)
                        val center = Offset(spot.x, spot.y)
                        val r = spot.ry * 1.3f
                        // A soft-edged oval: a round glow squeezed sideways.
                        scale(spot.rx / spot.ry, 1f, pivot = center) {
                            drawCircle(Brush.radialGradient(0f to c, 0.55f to c, 1f to c.copy(alpha = 0f), center = center, radius = r), radius = r, center = center)
                        }
                    }
                }
            }
        }
    }
}
