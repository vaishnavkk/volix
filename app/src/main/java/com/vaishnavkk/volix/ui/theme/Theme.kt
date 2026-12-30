package com.vaishnavkk.volix.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.vaishnavkk.volix.data.model.AppThemeMode

private val LightColors = lightColorScheme(
    primary = SignalOrangeLight,
    onPrimary = SignalOrangeOnPrimaryLight,
    primaryContainer = LightActivePill,
    onPrimaryContainer = Color.White,
    secondary = LightActivePill,
    onSecondary = Color.White,
    secondaryContainer = LightSegTrack,
    onSecondaryContainer = LightTextPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightCardSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSegTrack,
    onSurfaceVariant = LightTextSecondary,
    outline = LightCardBorder,
    outlineVariant = LightCardBorder,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val OledDarkColors = darkColorScheme(
    primary = SignalOrangeOled,
    onPrimary = SignalOrangeOnPrimaryOled,
    primaryContainer = OledActivePill,
    onPrimaryContainer = Color.White,
    secondary = OledActivePill,
    onSecondary = Color.White,
    secondaryContainer = OledSegTrack,
    onSecondaryContainer = OledTextPrimary,
    background = OledBackground,
    onBackground = OledTextPrimary,
    surface = OledCardSurface,
    onSurface = OledTextPrimary,
    surfaceVariant = OledSegTrack,
    onSurfaceVariant = OledTextSecondary,
    outline = OledCardBorder,
    outlineVariant = OledCardBorder,
    error = ErrorOled,
    errorContainer = ErrorContainerOled,
    onErrorContainer = OnErrorContainerOled
)

@Composable
fun VolixTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.OLED -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) OledDarkColors else LightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VolixTypography,
        content = content
    )
}
