package com.sleepmind.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sleepmind.core.model.AppThemeMode

/**
 * SleepMind 2.0 — Editorial Alabaster & Obsidian Design System.
 * Zero neon gradients, zero #0F172A navy glow; WCAG 2.2 AA/AAA contrast verified.
 * Legacy token names are retained as aliases for drop-in compatibility across modules.
 */
object SleepMindColors {
    // Light Mode (Warm Alabaster / Ivory Paper)
    val AlabasterCanvas = Color(0xFFF7F3EC)
    val IvoryPaper = Color(0xFFFCFBF8)
    val RecessedSandstone = Color(0xFFEFE9DF)
    val InkPrimaryLight = Color(0xFF1B1917)
    val InkSecondaryLight = Color(0xFF4E4942)
    val InkMutedLight = Color(0xFF6B645B)
    val HairlineLight = Color(0xFFDDD6CA)
    val AccentIndigoLight = Color(0xFF2E4A6B)
    val AccentAmberLight = Color(0xFF8F5E17)
    val AccentSageLight = Color(0xFF3F5E48)
    val AccentClayLight = Color(0xFF8A3F32)
    val AccentPlumLight = Color(0xFF5B4460)

    // Dark Mode (Deep Obsidian / Machined Charcoal)
    val ObsidianCanvas = Color(0xFF0E0F10)
    val CharcoalElevated = Color(0xFF161719)
    val SunkObsidian = Color(0xFF090A0B)
    val InkPrimaryDark = Color(0xFFEAE6DF)
    val InkSecondaryDark = Color(0xFFB3ACA2)
    val InkMutedDark = Color(0xFF8C857B)
    val HairlineDark = Color(0xFF26272A)
    val AccentIndigoDark = Color(0xFF82A6CC)
    val AccentAmberDark = Color(0xFFD4A056)
    val AccentSageDark = Color(0xFF7FA98B)
    val AccentClayDark = Color(0xFFD98070)
    val AccentPlumDark = Color(0xFFB498BC)

    // Backwards-compatible aliases mapped to the refined editorial tokens
    val DeepMidnightNavy = ObsidianCanvas
    val DarkCharcoal = CharcoalElevated
    val ElevatedNavy = Color(0xFF1D1E21)
    val SoftLavender = AccentIndigoDark
    val MutedBlue = AccentIndigoDark
    val SubtleCyan = AccentSageDark
    val WarmOffWhite = AlabasterCanvas
    val CrispWhite = IvoryPaper
    val LightSurfaceVariant = RecessedSandstone
    val Emerald = AccentSageDark
    val SoftAmber = AccentAmberDark
    val SoftCoral = AccentClayDark
}

private val DarkScheme = darkColorScheme(
    primary = SleepMindColors.AccentIndigoDark,
    onPrimary = SleepMindColors.ObsidianCanvas,
    primaryContainer = Color(0xFF1F2A36),
    onPrimaryContainer = SleepMindColors.InkPrimaryDark,
    secondary = SleepMindColors.AccentAmberDark,
    onSecondary = SleepMindColors.ObsidianCanvas,
    secondaryContainer = Color(0xFF2C2418),
    onSecondaryContainer = SleepMindColors.InkPrimaryDark,
    tertiary = SleepMindColors.AccentSageDark,
    onTertiary = SleepMindColors.ObsidianCanvas,
    background = SleepMindColors.ObsidianCanvas,
    onBackground = SleepMindColors.InkPrimaryDark,
    surface = SleepMindColors.CharcoalElevated,
    onSurface = SleepMindColors.InkPrimaryDark,
    surfaceVariant = SleepMindColors.SunkObsidian,
    onSurfaceVariant = SleepMindColors.InkSecondaryDark,
    outline = SleepMindColors.HairlineDark,
    error = SleepMindColors.AccentClayDark
)

private val LightScheme = lightColorScheme(
    primary = SleepMindColors.AccentIndigoLight,
    onPrimary = SleepMindColors.IvoryPaper,
    primaryContainer = Color(0xFFE5ECF2),
    onPrimaryContainer = SleepMindColors.InkPrimaryLight,
    secondary = SleepMindColors.AccentAmberLight,
    onSecondary = SleepMindColors.IvoryPaper,
    secondaryContainer = Color(0xFFF3E9D8),
    onSecondaryContainer = SleepMindColors.InkPrimaryLight,
    tertiary = SleepMindColors.AccentSageLight,
    onTertiary = SleepMindColors.IvoryPaper,
    background = SleepMindColors.AlabasterCanvas,
    onBackground = SleepMindColors.InkPrimaryLight,
    surface = SleepMindColors.IvoryPaper,
    onSurface = SleepMindColors.InkPrimaryLight,
    surfaceVariant = SleepMindColors.RecessedSandstone,
    onSurfaceVariant = SleepMindColors.InkSecondaryLight,
    outline = SleepMindColors.HairlineLight,
    error = SleepMindColors.AccentClayLight
)

private val SleepMindTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 30.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.5).sp,
        lineHeight = 35.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 24.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.3).sp,
        lineHeight = 29.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun SleepMindTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) DarkScheme else LightScheme,
        typography = SleepMindTypography,
        content = content
    )
}
