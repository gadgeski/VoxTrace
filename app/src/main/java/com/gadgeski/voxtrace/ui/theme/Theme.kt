package com.gadgeski.voxtrace.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val colors = darkColorScheme(
    primary = Cyan,
    onPrimary = Background,
    secondary = Cyan,
    background = Background,
    onBackground = TextPrimary,
    surface = Panel,
    onSurface = TextPrimary,
    surfaceVariant = Raised,
    onSurfaceVariant = TextSecondary,
    outline = TextSecondary,
    outlineVariant = Border,
    surfaceTint = Cyan,
)

@Composable
fun VoxTraceTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = Typography, content = content)
}
