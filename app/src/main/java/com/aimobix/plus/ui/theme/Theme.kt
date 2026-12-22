package com.aimobix.plus.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private fun darkScheme(accent: Color) = darkColorScheme(
    primary = accent,
    onPrimary = Color.White,
    secondary = accent.copy(alpha = 0.6f),
    background = DarkBackground,
    onBackground = Color(0xFFE7ECF5),
    surface = DarkSurface,
    onSurface = Color(0xFFE7ECF5),
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = Color(0xFF9FB0CB),
    error = Color(0xFFF87171),
    outline = Color(0xFF2A3854)
)

private fun lightScheme(accent: Color) = lightColorScheme(
    primary = accent,
    onPrimary = Color.White,
    secondary = accent.copy(alpha = 0.6f),
    background = LightBackground,
    onBackground = Color(0xFF14213B),
    surface = LightSurface,
    onSurface = Color(0xFF14213B),
    surfaceVariant = Color(0xFFE7EDF7),
    onSurfaceVariant = Color(0xFF5B6B8C),
    error = Color(0xFFDC2626),
    outline = Color(0xFFD4DEEE)
)

@Composable
fun AimobixTheme(
    themeMode: String,   // system | dark | light
    accentKey: String,   // blue | teal | purple | green | orange | pink
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val accent = Accents[accentKey] ?: AccentBlue
    MaterialTheme(
        colorScheme = if (darkTheme) darkScheme(accent) else lightScheme(accent),
        typography = AimobixTypography,
        content = content
    )
}
