package com.masap.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF128C7E),
    onPrimary = Color.White,
    secondary = Color(0xFF25D366),
    onSecondary = Color(0xFF00382A),
    background = Color(0xFFF6F7F9),
    surface = Color.White,
    onSurface = Color(0xFF1B1F23),
    surfaceVariant = Color(0xFFE8F0EE),
    onSurfaceVariant = Color(0xFF3F4A47),
    outline = Color(0xFFB5C2BF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4FD1B5),
    onPrimary = Color(0xFF00382F),
    secondary = Color(0xFF25D366),
    onSecondary = Color(0xFF00382A),
    background = Color(0xFF101413),
    surface = Color(0xFF171D1B),
    onSurface = Color(0xFFE2E8E6),
    surfaceVariant = Color(0xFF26302D),
    onSurfaceVariant = Color(0xFFBCC9C5),
    outline = Color(0xFF4A5A56)
)

@Composable
fun MasapTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
