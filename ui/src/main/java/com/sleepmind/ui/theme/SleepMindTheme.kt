package com.sleepmind.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sleepmind.core.model.AppThemeMode

object SleepMindColors {
    val DeepMidnightNavy = Color(0xFF0B1020)
    val DarkCharcoal = Color(0xFF141A2E)
    val ElevatedNavy = Color(0xFF1C243D)
    val SoftLavender = Color(0xFFA78BFA)
    val MutedBlue = Color(0xFF60A5FA)
    val SubtleCyan = Color(0xFF22D3EE)
    val WarmOffWhite = Color(0xFFF8F7F4)
    val CrispWhite = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFEEECE6)
    val Emerald = Color(0xFF34D399)
    val SoftAmber = Color(0xFFFBBF24)
    val SoftCoral = Color(0xFFF87171)
}

private val DarkScheme = darkColorScheme(
    primary = SleepMindColors.SoftLavender,
    onPrimary = SleepMindColors.DeepMidnightNavy,
    primaryContainer = Color(0xFF2D2452),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = SleepMindColors.MutedBlue,
    onSecondary = SleepMindColors.DeepMidnightNavy,
    secondaryContainer = Color(0xFF1A2D4F),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = SleepMindColors.SubtleCyan,
    onTertiary = SleepMindColors.DeepMidnightNavy,
    background = SleepMindColors.DeepMidnightNavy,
    onBackground = Color(0xFFF1F5F9),
    surface = SleepMindColors.DarkCharcoal,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = SleepMindColors.ElevatedNavy,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF2B3554),
    error = SleepMindColors.SoftCoral
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF5B4B9E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    background = SleepMindColors.WarmOffWhite,
    onBackground = Color(0xFF0F172A),
    surface = SleepMindColors.CrispWhite,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = SleepMindColors.LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFD6D3CD),
    error = Color(0xFFDC2626)
)

private val SleepMindTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
)

@Composable
fun SleepMindTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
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
