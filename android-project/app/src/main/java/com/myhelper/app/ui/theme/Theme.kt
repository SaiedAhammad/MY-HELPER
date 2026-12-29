package com.myhelper.app.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val BrandTeal = Color(0xFF1B8A8F)
val BrandNavy = Color(0xFF16224A)
val BrandPurple = Color(0xFF22103F)
val AccentCyan = Color(0xFF7FF0E8)
val AccentTeal = Color(0xFF147D83)

// Refined High-Contrast Slate-Obsidian Dark Palette (replaces dull flat #000000)
val DarkBg = Color(0xFF090E1A)
val DarkCard = Color(0xFF121A2C)
val DarkElevated = Color(0xFF1B253D)
val DarkTextPrimary = Color(0xFFF8FAFC)
val DarkTextSecondary = Color(0xFF94A3B8)

val LightBackground = Color(0xFFF2F8FA)
val LightCard = Color(0xFFFFFFFF)
val LightSecondaryText = Color(0xFF516283)

val BrandGradient = Brush.linearGradient(
    colors = listOf(BrandTeal, BrandNavy, BrandPurple)
)

private val RefinedDarkColors = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color(0xFF061018),
    secondary = BrandTeal,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0x28FFFFFF)
)

private val LightColors = lightColorScheme(
    primary = AccentTeal,
    onPrimary = Color.White,
    secondary = BrandTeal,
    background = LightBackground,
    onBackground = BrandNavy,
    surface = LightCard,
    onSurface = BrandNavy,
    onSurfaceVariant = LightSecondaryText,
    outline = Color(0x1F16224A)
)

@Composable
fun MyHelperTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit
) {
    val scheme = if (themeMode == "light") LightColors else RefinedDarkColors

    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalContentColor provides scheme.onBackground,
            content = content
        )
    }
}
