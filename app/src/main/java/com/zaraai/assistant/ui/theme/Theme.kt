package com.zaraai.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ZaraDarkScheme = darkColorScheme(
    primary = ZaraCyan,
    onPrimary = ObsidianBg,
    secondary = ZaraViolet,
    onSecondary = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    error = StatusOffline,
    onError = ObsidianBg
)

@Composable
fun ZaraAITheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZaraDarkScheme,
        typography = ZaraTypography,
        content = content
    )
}
