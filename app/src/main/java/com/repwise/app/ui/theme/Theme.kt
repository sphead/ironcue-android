package com.repwise.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.repwise.app.R

/*
 * RepWise design: "Coach chat" for planning screens (light, friendly, plain language)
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

/** Light "coach chat" palette. */
object Brand {
    val Blue = Color(0xFF2563EB)
    val BlueSoft = Color(0xFFEEF2FF)
    val BlueBorder = Color(0xFFC7D2FE)
    val BlueInk = Color(0xFF1E3A8A)
    val Link = Color(0xFF1D4ED8)
    val Page = Color(0xFFF4F6FA)
    val Card = Color(0xFFFFFFFF)
    val Line = Color(0xFFE5E8EF)
    val Divider = Color(0xFFEEF0F4)
    val Ink = Color(0xFF111827)
    val Muted = Color(0xFF4B5563)
    val Up = Color(0xFF15803D)
    val Down = Color(0xFFB91C1C)
    val PainBg = Color(0xFFFEE2E2)
    val PainInk = Color(0xFF7F1D1D)
}

/** Dark "instrument panel" palette for the live workout. */
object Focus {
    val Bg = Color(0xFF0E0F11)
    val Card = Color(0xFF17191C)
    val Control = Color(0xFF24272C)
    val Track = Color(0xFF2A2D33)
    val Border = Color(0xFF33363D)
    val Text = Color(0xFFF2F3F5)
    val Muted = Color(0xFFA3A7AF)
    val Accent = Color(0xFF6EA8FF)
    val OnAccent = Color(0xFF0E0F11)
    val Done = Color(0xFF4ADE80)
}

private val Light = lightColorScheme(
    primary = Brand.Blue,
    onPrimary = Color.White,
    primaryContainer = Brand.BlueSoft,
    onPrimaryContainer = Brand.BlueInk,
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
    TextStyle(fontFamily = Condensed, fontWeight = weight, fontSize = size.sp, lineHeight = (size * 1.05).sp)

@Composable
fun RepWiseTheme(content: @Composable () -> Unit) {
    // Light by design: the planning screens are meant to read like a clear chat.
    // The live workout switches to its own dark focus palette (see Focus).
    MaterialTheme(colorScheme = Light, typography = AppType, content = content)
}
