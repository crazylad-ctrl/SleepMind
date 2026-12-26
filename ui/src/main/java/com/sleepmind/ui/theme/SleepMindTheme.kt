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
 * SleepMind Native Nocturnal Obsidian & Apple Daylight Design System.
 * Calibrated tokens matching the native mobile app shell (zero drop shadows, tabular numerals).
 */
object SleepMindColors {
    // Nocturnal Obsidian Dark (Default)
    val ObsidianCanvas = Color(0xFF0B0D12)
    val CharcoalElevated = Color(0xFF141821)
    val SunkObsidian = Color(0xFF1B202C)
    val InkPrimaryDark = Color(0xFFF5F7FA)
    val InkSecondaryDark = Color(0xFF9AA4B2)
    val InkMutedDark = Color(0xFF687385)
    val HairlineDark = Color(0xFF232938)
    val AccentIndigoDark = Color(0xFF6E9EFF)
    val AccentAmberDark = Color(0xFFF6AD55)
    val AccentSageDark = Color(0xFF4FD1C5)
    val AccentClayDark = Color(0xFFFC8181)
    val AccentPlumDark = Color(0xFFB498BC)

    // Apple Daylight Light
    val AlabasterCanvas = Color(0xFFF2F4F8)
    val IvoryPaper = Color(0xFFFFFFFF)
    val RecessedSandstone = Color(0xFFEEF1F6)
    val InkPrimaryLight = Color(0xFF0F172A)
    val InkSecondaryLight = Color(0xFF475569)
    val InkMutedLight = Color(0xFF64748B)
    val HairlineLight = Color(0xFFE2E8F0)
    val AccentIndigoLight = Color(0xFF2563EB)
    val AccentAmberLight = Color(0xFFD97706)
    val AccentSageLight = Color(0xFF0D9488)
    val AccentClayLight = Color(0xFFDC2626)
    val AccentPlumLight = Color(0xFF5B4460)

    // Braun Industrial Mode (Optional)
    val BraunGround = Color(0xFFEAE6DF)
    val BraunPaper = Color(0xFFF4F1EB)
    val BraunSunk = Color(0xFFDFDBD3)
    val BraunInk = Color(0xFF1A1918)
    val BraunInkSecondary = Color(0xFF4A4640)
    val BraunHairline = Color(0xFFCFCAC0)
    val BraunSignalOrange = Color(0xFFD9531E)

    // Backwards compatible aliases
    val DeepMidnightNavy = ObsidianCanvas
    val DarkCharcoal = CharcoalElevated
    val ElevatedNavy = SunkObsidian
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
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1B263B),
    onPrimaryContainer = SleepMindColors.InkPrimaryDark,
    secondary = SleepMindColors.AccentAmberDark,
    onSecondary = SleepMindColors.ObsidianCanvas,
    secondaryContainer = Color(0xFF2A241A),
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
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0ECFF),
    onPrimaryContainer = SleepMindColors.InkPrimaryLight,
    secondary = SleepMindColors.AccentAmberLight,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = SleepMindColors.InkPrimaryLight,
    tertiary = SleepMindColors.AccentSageLight,
    onTertiary = Color(0xFFFFFFFF),
    background = SleepMindColors.AlabasterCanvas,
    onBackground = SleepMindColors.InkPrimaryLight,
    surface = SleepMindColors.IvoryPaper,
    onSurface = SleepMindColors.InkPrimaryLight,
    surfaceVariant = SleepMindColors.RecessedSandstone,
    onSurfaceVariant = SleepMindColors.InkSecondaryLight,
    outline = SleepMindColors.HairlineLight,
    error = SleepMindColors.AccentClayLight
)

private val BraunScheme = lightColorScheme(
    primary = SleepMindColors.BraunSignalOrange,
    onPrimary = SleepMindColors.BraunPaper,
    primaryContainer = Color(0xFFF2DDD4),
    onPrimaryContainer = SleepMindColors.BraunInk,
    secondary = SleepMindColors.AccentIndigoLight,
    onSecondary = SleepMindColors.BraunPaper,
    secondaryContainer = Color(0xFFE4E6E8),
    onSecondaryContainer = SleepMindColors.BraunInk,
    tertiary = SleepMindColors.AccentSageLight,
    onTertiary = SleepMindColors.BraunPaper,
    background = SleepMindColors.BraunGround,
    onBackground = SleepMindColors.BraunInk,
    surface = SleepMindColors.BraunPaper,
    onSurface = SleepMindColors.BraunInk,
    surfaceVariant = SleepMindColors.BraunSunk,
    onSurfaceVariant = SleepMindColors.BraunInkSecondary,
    outline = SleepMindColors.BraunHairline,
    error = SleepMindColors.AccentClayLight
)

private val SleepMindTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
        lineHeight = 36.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        lineHeight = 29.sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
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
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun SleepMindTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        AppThemeMode.DARK -> DarkScheme
        AppThemeMode.LIGHT -> LightScheme
        AppThemeMode.BRAUN -> BraunScheme
        AppThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DarkScheme else LightScheme
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = SleepMindTypography,
        content = content
    )
}
