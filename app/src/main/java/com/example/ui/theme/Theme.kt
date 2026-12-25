package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.domain.engine.ThemeMode

val LocalPourlyColors = staticCompositionLocalOf { DarkPourlyColors }

private val DarkMaterialScheme = darkColorScheme(
    primary = DarkPourlyColors.accentPrimary,
    onPrimary = DarkPourlyColors.inkPrimary,
    secondary = DarkPourlyColors.accentCoral,
    onSecondary = DarkPourlyColors.canvas,
    tertiary = DarkPourlyColors.success,
    background = DarkPourlyColors.canvas,
    onBackground = DarkPourlyColors.inkPrimary,
    surface = DarkPourlyColors.surface,
    onSurface = DarkPourlyColors.inkPrimary,
    surfaceVariant = DarkPourlyColors.elevated,
    onSurfaceVariant = DarkPourlyColors.inkSecondary,
    error = DarkPourlyColors.danger,
    outline = DarkPourlyColors.borderSubtle
)

private val LightMaterialScheme = lightColorScheme(
    primary = LightPourlyColors.accentPrimary,
    onPrimary = LightPourlyColors.surface,
    secondary = LightPourlyColors.accentCoral,
    onSecondary = LightPourlyColors.surface,
    tertiary = LightPourlyColors.success,
    background = LightPourlyColors.canvas,
    onBackground = LightPourlyColors.inkPrimary,
    surface = LightPourlyColors.surface,
    onSurface = LightPourlyColors.inkPrimary,
    surfaceVariant = LightPourlyColors.elevated,
    onSurfaceVariant = LightPourlyColors.inkSecondary,
    error = LightPourlyColors.danger,
    outline = LightPourlyColors.borderSubtle
)

private val PourlyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun PourlyTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (isDark) DarkPourlyColors else LightPourlyColors
    val scheme = if (isDark) DarkMaterialScheme else LightMaterialScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalPourlyColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = PourlyTypography,
            shapes = PourlyShapes,
            content = content
        )
    }
}
