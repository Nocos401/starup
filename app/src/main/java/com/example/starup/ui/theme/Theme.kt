package com.example.starup.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*

private val Scheme = darkColorScheme(
    primary = Purple,
    secondary = Violet,
    tertiary = Pink,
    background = Bg,
    surface = BgCard,
    surfaceVariant = BgCard2,
    onPrimary = TextPrimary,
    onSecondary = TextPrimary,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    error = Red
)

@Composable
fun StarUpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        typography = StarTypography,
        content = content
    )
}
