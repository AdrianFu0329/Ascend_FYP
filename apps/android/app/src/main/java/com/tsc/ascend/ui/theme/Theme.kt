package com.tsc.ascend.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AscendColors = darkColorScheme(
    primary = AccentRed,
    onPrimary = Cream,
    secondary = Gold,
    onSecondary = Background,
    background = Background,
    onBackground = Cream,
    surface = Background,
    onSurface = Cream,
    surfaceVariant = Card,
    onSurfaceVariant = Muted,
    surfaceContainer = Surface,
    error = AccentRed,
)

/** Ascend is dark-only, as in the Flutter app. */
@Composable
fun AscendTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AscendColors, typography = AscendTypography, content = content)
}
