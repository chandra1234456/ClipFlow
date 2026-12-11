package com.chandra.clipflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.remember
import com.chandra.clipflow.core.AppFont
import com.chandra.clipflow.core.ThemeMode

// Fixed brand palette (not dynamic color): purple UI accent, red kept for the record affordance.
private val Dark = darkColorScheme(
    primary = PurpleLight, onPrimary = Color(0xFF1B0F4D),
    secondary = Violet, tertiary = Amber,
    secondaryContainer = Color(0xFF2D2650), onSecondaryContainer = Color(0xFFE6DEFF),
    background = Ink, onBackground = Color(0xFFEDEEF5),
    surface = Ink, onSurface = Color(0xFFEDEEF5),
    surfaceContainer = InkRaised, surfaceContainerHigh = InkHigh, surfaceVariant = InkHigh,
    onSurfaceVariant = Color(0xFF9EA3B8), outline = Color(0xFF3A3E52),
)

private val Light = lightColorScheme(
    primary = Purple, onPrimary = Color.White,
    secondary = Violet, tertiary = Color(0xFFB87400),
    secondaryContainer = PurpleSoft, onSecondaryContainer = Color(0xFF2B1A8A),
    background = Color(0xFFF4F1FF), onBackground = Ink,
    surface = Color(0xFFF4F1FF), onSurface = Ink,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFEFEAFF), surfaceVariant = Color(0xFFEFEAFF),
    onSurfaceVariant = Color(0xFF5B6076), outline = Color(0xFFD3CCEE),
)

@Composable
fun ClipFlowTheme(mode: ThemeMode = ThemeMode.SYSTEM, font: AppFont = AppFont.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = remember(font) { typographyFor(font) }, content = content)
}

/** The soft lavender wash behind every screen (deep indigo-to-ink in dark mode). */
@Composable
fun appBackgroundBrush(): Brush =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f)
        Brush.verticalGradient(listOf(Color(0xFF1C1640), Ink))
    else
        Brush.verticalGradient(listOf(Color(0xFFE4DBFF), Color(0xFFF4F1FF), Color(0xFFFFFFFF)))
