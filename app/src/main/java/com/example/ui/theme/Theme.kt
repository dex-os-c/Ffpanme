package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val SlateDarkPrimary = TacticalCyan

private val DarkColorScheme = darkColorScheme(
    primary = TacticalCyan,
    secondary = TacticalEmerald,
    tertiary = TacticalCrimson,
    background = SlateDarkBackground,
    surface = SlateDarkCard,
    onPrimary = SlateDarkBackground,
    onSecondary = SlateDarkBackground,
    onTertiary = SlateDarkPrimary,
    onBackground = SlateTextPrimary,
    onSurface = SlateTextPrimary,
    surfaceVariant = SlateEdgeHighlight,
    onSurfaceVariant = SlateTextSecondary,
    outline = SlateDivider
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Force dark theme for tactical stealth aesthetic
    dynamicColor: Boolean = false, // Disable dynamic colors to preserve tactical dark theme identity
    content: @Composable () -> Unit
) {
    val colorScheme = DarkColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = SlateDarkBackground.toArgb()
            window.navigationBarColor = SlateDarkBackground.toArgb()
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
