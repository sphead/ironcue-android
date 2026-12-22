package com.repwise.app.ui.theme

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Modifier
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.repwise.app.R

/*
 * Ironcue design: "Coach chat" for planning screens (light, friendly, plain language)
 * and "Instrument panel" focus mode for the live workout (dark, big numbers, big buttons).
 * Fonts: Plus Jakarta Sans (UI) and Barlow Condensed (big numbers), both SIL OFL.
 */

val Jakarta = FontFamily(
    Font(R.font.jakarta_400, FontWeight.Normal),
    Font(R.font.jakarta_600, FontWeight.SemiBold),
    Font(R.font.jakarta_700, FontWeight.Bold),
    Font(R.font.jakarta_800, FontWeight.ExtraBold),
)

val Condensed = FontFamily(
    Font(R.font.barlow_condensed_400, FontWeight.Normal),
    Font(R.font.barlow_condensed_600, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_700, FontWeight.Bold),
    Font(R.font.barlow_condensed_800, FontWeight.ExtraBold),
)

/** The app's appearance setting: follow the phone, or always light / dark. */
enum class AppTheme { SYSTEM, LIGHT, DARK }

object ThemePrefs {
    private const val KEY = "theme"
    var current by mutableStateOf(AppTheme.SYSTEM)
        private set
    /** The phone's own dark mode, set by MainActivity (the activity is recreated when it changes). */
    var systemDark by mutableStateOf(false)
    val isDark: Boolean get() = when (current) {
        AppTheme.SYSTEM -> systemDark
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }

    fun load(context: Context) {
        val name = context.getSharedPreferences("display", Context.MODE_PRIVATE).getString(KEY, null)
        current = AppTheme.entries.firstOrNull { it.name == name } ?: AppTheme.SYSTEM
    }

    fun set(context: Context, theme: AppTheme) {
        context.getSharedPreferences("display", Context.MODE_PRIVATE).edit().putString(KEY, theme.name).apply()
        current = theme
    }
}

/**
 * The colour chosen in Account → Appearance: buttons, links, highlights and progress bars. Green for "done" and red
 * for warnings never change. Each preset is checked for contrast (white on the main colour, ink on the soft colour,
 * links on cards, dark text on the workout accent: 4.5:1 or more).
 */
enum class AccentColor(
    private val labelEn: String,
    val main: Long, val softL: Long, val softD: Long, val borderL: Long, val borderD: Long,
    val inkL: Long, val inkD: Long, val linkL: Long, val linkD: Long, val focus: Long,
) {
    /** The Ironcue red (approved Dec 21): what everyone gets unless they picked a colour. */
    IRON("Iron red", 0xFFB82A43, 0xFFFFF1F3, 0xFF2C1A20, 0xFFEFB4C0, 0xFF7A2436, 0xFF8E1B31, 0xFFFFC2CB, 0xFFB3243E, 0xFFF0637A, 0xFFF0637A),
    BLUE("Blue", 0xFF2563EB, 0xFFEEF2FF, 0xFF1C2742, 0xFFC7D2FE, 0xFF2E3D66, 0xFF1E3A8A, 0xFFC3D4FF, 0xFF1D4ED8, 0xFF8AB4FF, 0xFF6EA8FF),
    TEAL("Teal", 0xFF0F766E, 0xFFF0FDFA, 0xFF132B2A, 0xFF99F6E4, 0xFF1F4A47, 0xFF134E4A, 0xFFA7F3E4, 0xFF0F766E, 0xFF5EEAD4, 0xFF2DD4BF),
    PURPLE("Purple", 0xFF7C3AED, 0xFFF5F3FF, 0xFF251C3D, 0xFFDDD6FE, 0xFF3E2E66, 0xFF4C1D95, 0xFFDDD6FE, 0xFF6D28D9, 0xFFC4B5FD, 0xFFA78BFA),
    ORANGE("Orange", 0xFFC2410C, 0xFFFFF7ED, 0xFF3A2414, 0xFFFED7AA, 0xFF5C3519, 0xFF7C2D12, 0xFFFED7AA, 0xFFC2410C, 0xFFFDBA74, 0xFFFB923C),
    GREEN("Green", 0xFF15803D, 0xFFF0FDF4, 0xFF15291C, 0xFFBBF7D0, 0xFF1F4A2C, 0xFF14532D, 0xFFBBF7D0, 0xFF15803D, 0xFF86EFAC, 0xFF4ADE80),
    ROSE("Rose", 0xFFBE123C, 0xFFFFF1F2, 0xFF3A1A22, 0xFFFECDD3, 0xFF5C2433, 0xFF881337, 0xFFFECDD3, 0xFFBE123C, 0xFFFDA4AF, 0xFFFB7185);

    val label: String get() = com.repwise.app.engine.tr(labelEn)
}

object AccentPrefs {
    private const val KEY = "accent"
    var current by mutableStateOf(AccentColor.IRON)
        private set

    fun load(context: Context) {
        val name = context.getSharedPreferences("display", Context.MODE_PRIVATE).getString(KEY, null)
        current = AccentColor.entries.firstOrNull { it.name == name } ?: AccentColor.IRON
    }

    fun set(context: Context, accent: AccentColor) {
        context.getSharedPreferences("display", Context.MODE_PRIVATE).edit().putString(KEY, accent.name).apply()
        current = accent
    }
}

/** The language setting in Account: "system" (follow the phone) or "en" / "fr" / "es". */
object LanguagePrefs {
    private const val KEY = "lang"
    val options = listOf("system", "en", "fr", "es")

    fun get(context: Context): String =
        context.getSharedPreferences("display", Context.MODE_PRIVATE).getString(KEY, "system") ?: "system"

    fun set(context: Context, code: String) {
        context.getSharedPreferences("display", Context.MODE_PRIVATE).edit().putString(KEY, code).apply()
    }
}

/** "Coach chat" palette for the planning screens, light or dark depending on the theme setting. */
object Brand {
    private val d get() = ThemePrefs.isDark
    // The accent ("Blue" in names, whatever colour is chosen in Appearance).
    private val a get() = AccentPrefs.current
    val Blue get() = Color(a.main)
    val BlueSoft get() = Color(if (d) a.softD else a.softL)
    val BlueBorder get() = Color(if (d) a.borderD else a.borderL)
    val BlueInk get() = Color(if (d) a.inkD else a.inkL)
    val Link get() = Color(if (d) a.linkD else a.linkL)
    val Page get() = if (d) Color(0xFF111216) else Color(0xFFF4F2F5)
    val Card get() = if (d) Color(0xFF1B1C21) else Color(0xFFFFFFFF)
    val Line get() = if (d) Color(0xFF2B2C33) else Color(0xFFE4E1E7)
    val Divider get() = if (d) Color(0xFF26272E) else Color(0xFFECE9EE)
    /** Second buttons, the lines round sheets and quiet switches, round choices, and the empty part of bars and rings. */
    val Quiet get() = if (d) Color(0xFF26272E) else Color(0xFFE8E5EB)
    val Edge get() = if (d) Color(0xFF3A3B44) else Color(0xFFCBC8D0)
    val Chip get() = if (d) Color(0xFF1F2026) else Color(0xFFFFFFFF)
    val Track get() = if (d) Color(0xFF2B2C33) else Color(0xFFE4E1E7)
    val Gold get() = if (d) Color(0xFFFDBA5C) else Color(0xFF8F5200)
    val Ink get() = if (d) Color(0xFFF5F5F7) else Color(0xFF17181C)
    val Muted get() = if (d) Color(0xFFA8A9B2) else Color(0xFF5B5D67)
    val Up get() = if (d) Color(0xFF4ADE80) else Color(0xFF15803D)
    val Down get() = if (d) Color(0xFFF87171) else Color(0xFFB91C1C)
    /** Below target / behind (orange), readable on both themes. */
    val Warn get() = if (d) Color(0xFFFB923C) else Color(0xFFC2410C)
    val PainBg get() = if (d) Color(0xFF3A1D1D) else Color(0xFFFEE2E2)
    /** The soft red light at the top of the main screens. */
    val Glow get() = if (d) Color(0xFFB02840).copy(alpha = 0.34f) else Color(0xFFC42A45).copy(alpha = 0.15f)
    val PainInk get() = if (d) Color(0xFFFCA5A5) else Color(0xFF7F1D1D)
}

/**
 * Workout screen options (Look and units): follow the app's light or dark look, or always dark (easier to read
 * under bright gym lights); and whether beginners and first-timers see how-to pictures on the card.
 */
object WorkoutPrefs {
    private const val DARK = "workoutAlwaysDark"
    private const val HOWTO = "howToCards"
    var alwaysDark by mutableStateOf(false)
        private set
    var howToCards by mutableStateOf(true)
        private set

    fun load(context: Context) {
        val p = context.getSharedPreferences("display", Context.MODE_PRIVATE)
        alwaysDark = p.getBoolean(DARK, false)
        howToCards = p.getBoolean(HOWTO, true)
    }

    fun setAlwaysDark(context: Context, on: Boolean) {
        context.getSharedPreferences("display", Context.MODE_PRIVATE).edit().putBoolean(DARK, on).apply()
        alwaysDark = on
    }

    fun setHowToCards(context: Context, on: Boolean) {
        context.getSharedPreferences("display", Context.MODE_PRIVATE).edit().putBoolean(HOWTO, on).apply()
        howToCards = on
    }
}

/** The live workout's palette: light or dark like the rest of the app, or always dark (WorkoutPrefs). */
object Focus {
    private val d get() = WorkoutPrefs.alwaysDark || ThemePrefs.isDark
    val isDark get() = d
    val Bg get() = if (d) Color(0xFF111216) else Color(0xFFF6F5F7)
    val Card get() = if (d) Color(0xFF1B1C21) else Color(0xFFFFFFFF)
    val Control get() = if (d) Color(0xFF2B2C33) else Color(0xFFEEF0F3)
    val Track get() = if (d) Color(0xFF2B2C33) else Color(0xFFE2E5EA)
    val Border get() = if (d) Color(0xFF2E2F37) else Color(0xFFD7DAE0)
    val Text get() = if (d) Color(0xFFF2F3F5) else Color(0xFF111318)
    val Muted get() = if (d) Color(0xFFA3A7AF) else Color(0xFF5B616B)
    /** Dark: the accent's bright workout shade with dark text on it. Light: the main accent with white text. */
    val Accent get() = Color(if (d) AccentPrefs.current.focus else AccentPrefs.current.main)
    val OnAccent get() = if (d) Color(0xFF0E0F11) else Color(0xFFFFFFFF)
    /** Buttons and progress: the accent itself with white text, in both looks. */
    val Fill get() = Color(AccentPrefs.current.main)
    val OnFill get() = Color.White
    val Soft get() = Fill.copy(alpha = if (d) 0.28f else 0.12f)
    val Done get() = if (d) Color(0xFF4ADE80) else Color(0xFF16A34A)
    val Warn get() = if (d) Color(0xFFFDE68A) else Color(0xFFB45309)
}

private fun scheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = Brand.Blue,
        onPrimary = Color.White,
        primaryContainer = Brand.BlueSoft,
        onPrimaryContainer = Brand.Ink,   // words and numbers on a red card are white (or black), as designed
        secondaryContainer = Brand.BlueSoft,
        onSecondaryContainer = Brand.BlueInk,
        background = Brand.Page,
        onBackground = Brand.Ink,
        surface = Brand.Card,
        onSurface = Brand.Ink,
        surfaceVariant = Brand.Page,
        onSurfaceVariant = Brand.Muted,
        surfaceContainer = Brand.Card,
        surfaceContainerLow = Brand.Card,
        surfaceContainerHigh = Brand.Card,
        surfaceContainerHighest = Brand.Card,
        outline = Brand.Line,
        outlineVariant = Brand.Divider,
        error = Brand.Down,
        errorContainer = Brand.PainBg,
        onErrorContainer = Brand.PainInk,
    )
}

private fun t(size: Int, weight: FontWeight, line: Int = (size * 1.35).toInt()) =
    TextStyle(fontFamily = Jakarta, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val AppType = Typography(
    headlineLarge = t(30, FontWeight.ExtraBold),
    headlineMedium = t(26, FontWeight.ExtraBold),
    headlineSmall = t(22, FontWeight.ExtraBold),
    titleLarge = t(20, FontWeight.ExtraBold),
    titleMedium = t(16, FontWeight.Bold),
    titleSmall = t(15, FontWeight.Bold),
    bodyLarge = t(16, FontWeight.Normal, 23),
    bodyMedium = t(15, FontWeight.Normal, 21),
    bodySmall = t(13, FontWeight.Normal, 18),
    labelLarge = t(15, FontWeight.Bold),
    labelMedium = t(13, FontWeight.SemiBold),
    labelSmall = t(12, FontWeight.Bold),
)

/** Big condensed numbers (weights, timers). */
fun numberStyle(size: Int, weight: FontWeight = FontWeight.ExtraBold) =
    // A roomier line with no trimming: the condensed digits' tops were cut off ("0" looked like "U").
    TextStyle(fontFamily = Condensed, fontWeight = weight, fontSize = size.sp, lineHeight = (size * 1.2).sp,
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
            androidx.compose.ui.text.style.LineHeightStyle.Trim.None))

@Composable
fun RepWiseTheme(content: @Composable () -> Unit) {
    // Planning screens follow the theme setting; the live workout uses its own dark focus palette (see Focus).
    val dark = ThemePrefs.isDark
    MaterialTheme(colorScheme = scheme(dark), typography = AppType, content = content)
}

/** The page with the soft light at the top (main tabs and first screens). It follows the chosen colour. */
fun Modifier.brandPage(): Modifier = this.drawBehind {
    drawRect(Brand.Page)
    val glow = if (AccentPrefs.current == AccentColor.IRON) Brand.Glow else Brand.Blue.copy(alpha = if (ThemePrefs.isDark) 0.28f else 0.12f)
    val r = size.width * 0.95f
    drawRect(
        androidx.compose.ui.graphics.Brush.radialGradient(listOf(glow, glow.copy(alpha = 0f)), center = androidx.compose.ui.geometry.Offset(size.width * 0.3f, 0f), radius = r),
        size = androidx.compose.ui.geometry.Size(size.width, r),
    )
}
