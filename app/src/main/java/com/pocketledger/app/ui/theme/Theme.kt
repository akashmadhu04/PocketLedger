package com.pocketledger.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Anti-Halation Charcoal Dark Palette (60-30-10 calm fintech ergonomics)
val CharcoalBg = Color(0xFF121212)
val CharcoalCard = Color(0xFF1E1E1E)
val CharcoalElevated = Color(0xFF252529)
val CharcoalBorder = Color(0xFF2F2F35)
val SoftWhite = Color(0xFFEAEAEA)
val MutedGray = Color(0xFFA0A0AA)

val TealAccent = Color(0xFF26A69A)
val TealDeep = Color(0xFF16302D)
val SoftGreen = Color(0xFF66BB6A)
val CalmAmber = Color(0xFFFFB74D)
val AmberBg = Color(0xFF332613)
val CalmCoral = Color(0xFFEF5350)
val CoralBg = Color(0xFF321A1B)

// Light Palette
val LightBg = Color(0xFFF6F7F9)
val LightCard = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFE1E5EC)
val LightInk = Color(0xFF1A1C20)
val LightMuted = Color(0xFF5D6472)
val LightTeal = Color(0xFF00796B)
val LightTealSoft = Color(0xFFE0F2F1)

private val DarkColors = darkColorScheme(
    primary = TealAccent,
    onPrimary = Color(0xFF0B1F1C),
    primaryContainer = TealDeep,
    onPrimaryContainer = Color(0xFF80CBC4),
    secondary = SoftGreen,
    onSecondary = Color(0xFF0D2010),
    background = CharcoalBg,
    onBackground = SoftWhite,
    surface = CharcoalCard,
    onSurface = SoftWhite,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = MutedGray,
    outline = CharcoalBorder,
    error = CalmCoral,
    errorContainer = CoralBg,
    onErrorContainer = Color(0xFFFFB4AB)
)

private val LightColors = lightColorScheme(
    primary = LightTeal,
    onPrimary = Color.White,
    primaryContainer = LightTealSoft,
    onPrimaryContainer = Color(0xFF004D40),
    secondary = Color(0xFF2E7D32),
    onSecondary = Color.White,
    background = LightBg,
    onBackground = LightInk,
    surface = LightCard,
    onSurface = LightInk,
    surfaceVariant = Color(0xFFEDF0F5),
    onSurfaceVariant = LightMuted,
    outline = LightBorder,
    error = Color(0xFFC62828),
    errorContainer = Color(0xFFFFEBEE),
    onErrorContainer = Color(0xFFB71C1C)
)

/** Tabular numeral text style helper for perfectly aligned currency columns. */
fun TextStyle.tnum(): TextStyle = this.copy(fontFeatureSettings = "tnum")

val AppTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
)

@Composable
fun PocketLedgerTheme(
    themeMode: String = "DARK",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        isDark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        content = content
    )
}
