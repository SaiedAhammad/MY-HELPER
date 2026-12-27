package com.myhelper.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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

// System mode dark keeps the original deep navy-blue look
val SystemDarkBg = Color(0xFF0C1230)
val SystemDarkCard = Color(0xFF17204A)
val SystemDarkSecondary = Color(0xFF9FB0D4)

// Explicit Dark mode is TRUE BLACK OLED with pure white text
val TrueBlackBg = Color(0xFF000000)
val TrueBlackCard = Color(0xFF0E0E0E)
val TrueBlackSecondary = Color(0xFFA3A3A3)

val LightBackground = Color(0xFFF2F8FA)
val LightCard = Color(0xFFFFFFFF)
val LightSecondaryText = Color(0xFF516283)

val BrandGradient = Brush.linearGradient(
    colors = listOf(BrandTeal, BrandNavy, BrandPurple)
)

private val TrueBlackColors = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color.Black,
    secondary = BrandTeal,
    background = TrueBlackBg,
    onBackground = Color.White,
    surface = TrueBlackCard,
    onSurface = Color.White,
    onSurfaceVariant = TrueBlackSecondary,
    outline = Color(0x26FFFFFF)
)

private val SystemDarkColors = darkColorScheme(
    primary = AccentCyan,
    onPrimary = SystemDarkBg,
    secondary = BrandTeal,
    background = SystemDarkBg,
    onBackground = Color.White,
    surface = SystemDarkCard,
    onSurface = Color.White,
    onSurfaceVariant = SystemDarkSecondary,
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
    themeMode: String = "system",
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        "dark" -> TrueBlackColors
        "light" -> LightColors
        else -> if (isSystemInDarkTheme()) SystemDarkColors else LightColors
    }

    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalContentColor provides scheme.onBackground,
            content = content
        )
    }
}
