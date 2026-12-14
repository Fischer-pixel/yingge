package com.yingge.frame.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = Violet,
    onPrimary = TextPrimary,
    primaryContainer = Surface3,
    onPrimaryContainer = TextPrimary,
    secondary = Cyan,
    onSecondary = Ink,
    tertiary = Pink,
    onTertiary = Ink,
    background = Ink,
    onBackground = TextPrimary,
    surface = InkElevated,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    outline = Stroke,
    outlineVariant = Surface3,
    error = Red,
    onError = Ink
)

@Composable
fun YinggeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = YinggeTypography,
        content = content
    )
}
