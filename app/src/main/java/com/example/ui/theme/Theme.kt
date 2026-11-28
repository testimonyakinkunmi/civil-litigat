package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color as ComposeColor

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkHighlight,
    onPrimaryContainer = DarkTextPrimary,
    secondary = ComposeColor(0xFFF59E0B),
    onSecondary = DarkBg,
    tertiary = ComposeColor(0xFF38BDF8),
    onTertiary = DarkBg,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    error = ComposeColor(0xFFF87171),
    onError = DarkBg
)

private val LightColorScheme = lightColorScheme(
    primary = LightAccent,
    onPrimary = LightOnPrimary,
    primaryContainer = ComposeColor(0xFFE0E7FF),
    onPrimaryContainer = ComposeColor(0xFF1E1B4B),
    secondary = ComposeColor(0xFFB45309),
    onSecondary = ComposeColor.White,
    tertiary = ComposeColor(0xFF0369A1),
    onTertiary = ComposeColor.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = ComposeColor(0xFFDC2626),
    onError = ComposeColor.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalThemeIsDark provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
