package com.example.catchcheck.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val CatchCheckColorScheme = darkColorScheme(
    primary = Teal500,
    onPrimary = Navy800,
    primaryContainer = Teal500.copy(alpha = 0.20f),
    onPrimaryContainer = Teal300,
    secondary = Teal400,
    onSecondary = Navy800,
    secondaryContainer = Teal500.copy(alpha = 0.15f),
    onSecondaryContainer = Teal200,
    tertiary = Teal300,
    onTertiary = Navy800,
    background = Navy800,
    onBackground = OnSurface,
    surface = SurfaceDark,
    onSurface = OnSurface,
    surfaceVariant = SurfaceContainer,
    onSurfaceVariant = OnSurfaceVariant,
    surfaceContainerHigh = SurfaceContainerHigh,
    outline = Navy600,
    error = StatusBelow,
    onError = OnPrimary,
)

@Composable
fun CatchCheckTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = CatchCheckColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}