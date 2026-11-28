package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color as ComposeColor

val LocalThemeIsDark = staticCompositionLocalOf { true }

// Explicit always-white color for text on solid filled accent/status buttons
val PureWhite = ComposeColor.White

// Dark Bento Tokens (Deep Ink Charcoal + Crisp Legal Lavender + Amber)
val DarkBg = ComposeColor(0xFF0F1117)
val DarkSurface = ComposeColor(0xFF181B23)
val DarkSurfaceVariant = ComposeColor(0xFF232734)
val DarkBorder = ComposeColor(0xFF2E3446)
val DarkAccent = ComposeColor(0xFFC4B5FD)
val DarkOnPrimary = ComposeColor(0xFF1E1633)
val DarkHighlight = ComposeColor(0xFF312E81)
val DarkTextPrimary = ComposeColor(0xFFF1F5F9)
val DarkTextSecondary = ComposeColor(0xFF94A3B8)

// Light Bento Tokens (Soft Cool Stone + Paper White + High-Contrast Royal Indigo)
val LightBg = ComposeColor(0xFFF4F5F8)
val LightSurface = ComposeColor(0xFFFFFFFF)
val LightSurfaceVariant = ComposeColor(0xFFE8EBF2)
val LightBorder = ComposeColor(0xFFD4D8E3)
val LightAccent = ComposeColor(0xFF4F46E5)
val LightOnPrimary = ComposeColor(0xFFFFFFFF)
val LightHighlight = ComposeColor(0xFF3730A3)
val LightTextPrimary = ComposeColor(0xFF0F172A)
val LightTextSecondary = ComposeColor(0xFF475569)

// Adaptive Bento Semantic Accessors
val BentoBg: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkBg else LightBg

val BentoSurface: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkSurface else LightSurface

val BentoSurfaceVariant: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkSurfaceVariant else LightSurfaceVariant

val BentoBorder: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkBorder else LightBorder

val BentoAccent: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkAccent else LightAccent

val BentoOnAccent: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkOnPrimary else LightOnPrimary

val BentoHighlight: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkHighlight else LightHighlight

val BentoDarkAccent: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkSurfaceVariant else LightSurfaceVariant

val BentoSubtext: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkTextSecondary else LightTextSecondary

val BentoText: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkTextPrimary else LightTextPrimary

// Adaptive Status Colors (WCAG AA legible in both dark and light mode)
val CorrectGreen: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) ComposeColor(0xFF22C55E) else ComposeColor(0xFF15803D)

val IncorrectRed: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) ComposeColor(0xFFF87171) else ComposeColor(0xFFDC2626)

val WarmAmber: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) ComposeColor(0xFFF59E0B) else ComposeColor(0xFFB45309)

val InfoCyan: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) ComposeColor(0xFF38BDF8) else ComposeColor(0xFF0369A1)

val SoftGreen: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) ComposeColor(0xFF14532D).copy(alpha = 0.45f) else ComposeColor(0xFFDCFCE7)

val SoftRed: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) ComposeColor(0xFF7F1D1D).copy(alpha = 0.45f) else ComposeColor(0xFFFEE2E2)

val SoftAmber: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) ComposeColor(0xFF78350F).copy(alpha = 0.40f) else ComposeColor(0xFFFEF3C7)

val SoftAccent: ComposeColor
    @Composable
    @ReadOnlyComposable
    get() = if (LocalThemeIsDark.current) DarkAccent.copy(alpha = 0.14f) else LightAccent.copy(alpha = 0.10f)
