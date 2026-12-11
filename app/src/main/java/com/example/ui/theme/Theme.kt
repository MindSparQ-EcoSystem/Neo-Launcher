package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import java.util.Calendar

enum class NeoThemeMode {
    OBSIDIAN_DARK,
    SOFT_LIGHT,
    AUTO_SCHEDULE,
    SYSTEM
}

@Immutable
data class NeoDesignTokens(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceInset: Color,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val highlightShadow: Color,
    val darkShadow: Color,
    val outline: Color,
    val success: Color,
    val warning: Color,
    val error: Color
) {
    val elevatedSurface: Color get() = surfaceElevated
    val outlineSubtle: Color get() = outline.copy(alpha = if (isDark) 0.48f else 0.58f)
}

val ObsidianTokens = NeoDesignTokens(
    isDark = true,
    background = ObsidianBackground,
    surface = ObsidianCard,
    surfaceElevated = ObsidianCardElevated,
    surfaceInset = ObsidianInset,
    primary = ObsidianPrimary,
    secondary = ObsidianSecondary,
    accent = ObsidianAccent,
    textPrimary = ObsidianTextPrimary,
    textSecondary = ObsidianTextSecondary,
    highlightShadow = ObsidianHighlight,
    darkShadow = ObsidianShadow,
    outline = ObsidianOutline,
    success = ObsidianSuccess,
    warning = ObsidianWarning,
    error = ObsidianError
)

val SoftLightTokens = NeoDesignTokens(
    isDark = false,
    background = SoftLightBackground,
    surface = SoftLightCard,
    surfaceElevated = SoftLightCardElevated,
    surfaceInset = SoftLightInset,
    primary = SoftLightPrimary,
    secondary = SoftLightSecondary,
    accent = SoftLightAccent,
    textPrimary = SoftLightTextPrimary,
    textSecondary = SoftLightTextSecondary,
    highlightShadow = SoftLightHighlight,
    darkShadow = SoftLightShadow,
    outline = SoftLightOutline,
    success = SoftLightSuccess,
    warning = SoftLightWarning,
    error = SoftLightError
)

val LocalNeoTokens = staticCompositionLocalOf { ObsidianTokens }

private val ObsidianColorScheme = darkColorScheme(
    primary = ObsidianPrimary,
    onPrimary = Color(0xFF0B081B),
    primaryContainer = Color(0xFF241D4B),
    onPrimaryContainer = ObsidianTextPrimary,
    secondary = ObsidianSecondary,
    onSecondary = Color(0xFF031C1E),
    secondaryContainer = Color(0xFF11353D),
    onSecondaryContainer = ObsidianTextPrimary,
    tertiary = ObsidianAccent,
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianCard,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianCardElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianInset,
    surfaceContainerLow = ObsidianBackground,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardElevated,
    surfaceContainerHighest = Color(0xFF202B4A),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF1A2238),
    error = ObsidianError,
    onError = Color(0xFF2A050E)
)

private val SoftLightColorScheme = lightColorScheme(
    primary = SoftLightPrimary,
    onPrimary = Color(0xFFFDFDFF),
    primaryContainer = Color(0xFFDCE3F6),
    onPrimaryContainer = SoftLightPrimary,
    secondary = SoftLightSecondary,
    onSecondary = Color(0xFF1A1400),
    secondaryContainer = Color(0xFFF6ECC4),
    onSecondaryContainer = Color(0xFF3A2D00),
    tertiary = SoftLightAccent,
    background = SoftLightBackground,
    onBackground = SoftLightTextPrimary,
    surface = SoftLightCard,
    onSurface = SoftLightTextPrimary,
    surfaceVariant = SoftLightCardElevated,
    onSurfaceVariant = SoftLightTextSecondary,
    surfaceContainerLowest = SoftLightInset,
    surfaceContainerLow = SoftLightBackground,
    surfaceContainer = SoftLightCard,
    surfaceContainerHigh = SoftLightCardElevated,
    surfaceContainerHighest = Color(0xFFF8F9FD),
    outline = SoftLightOutline,
    outlineVariant = Color(0xFFD8DDF0),
    error = SoftLightError,
    onError = Color.White
)

fun resolveIsDarkTheme(
    mode: NeoThemeMode,
    dayStartHour: Int,
    nightStartHour: Int,
    systemDark: Boolean,
    currentHour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
): Boolean = when (mode) {
    NeoThemeMode.OBSIDIAN_DARK -> true
    NeoThemeMode.SOFT_LIGHT -> false
    NeoThemeMode.SYSTEM -> systemDark
    NeoThemeMode.AUTO_SCHEDULE -> {
        if (dayStartHour < nightStartHour) {
            currentHour < dayStartHour || currentHour >= nightStartHour
        } else {
            currentHour >= nightStartHour && currentHour < dayStartHour
        }
    }
}

@Composable
fun NeoLauncherTheme(
    themeMode: NeoThemeMode = NeoThemeMode.OBSIDIAN_DARK,
    dayStartHour: Int = 6,
    nightStartHour: Int = 18,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = resolveIsDarkTheme(themeMode, dayStartHour, nightStartHour, systemDark)
    val tokens = if (useDark) ObsidianTokens else SoftLightTokens
    val colorScheme = if (useDark) ObsidianColorScheme else SoftLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalNeoTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NeoTypography,
            content = content
        )
    }
}
