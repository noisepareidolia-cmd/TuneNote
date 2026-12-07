package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val NotebookInkColorScheme = lightColorScheme(
    primary = InkBlack,
    onPrimary = PaperCream,
    primaryContainer = PaperWarm,
    onPrimaryContainer = InkBlack,
    secondary = InkCharcoal,
    onSecondary = PaperCream,
    secondaryContainer = PaperWarm,
    onSecondaryContainer = InkBlack,
    tertiary = InkHitGreen,
    onTertiary = PaperCream,
    background = PaperCream,
    onBackground = InkBlack,
    surface = PaperCream,
    onSurface = InkBlack,
    surfaceVariant = PaperWarm,
    onSurfaceVariant = InkMuted,
    outline = InkBlack,
    outlineVariant = PaperLine
)

@Composable
fun VocalTunerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NotebookInkColorScheme,
        typography = Typography,
        content = content
    )
}
