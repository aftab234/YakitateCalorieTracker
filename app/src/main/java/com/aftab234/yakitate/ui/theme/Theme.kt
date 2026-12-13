package com.aftab234.yakitate.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val EmeraldPrimary = Color(0xFF1B6B3A)
val EmeraldContainer = Color(0xFFD6F5DF)
val AmberWarning = Color(0xFFFFF3CD)
val AmberBorder = Color(0xFFD97706)
val AmberText = Color(0xFF78350F)

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = Color(0xFF06210E),
    secondary = Color(0xFF4C6353),
    secondaryContainer = Color(0xFFCFE9D4),
    tertiary = Color(0xFFB45309),
    background = Color(0xFFF7FAF7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEAF0EB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AD899),
    onPrimary = Color(0xFF00391A),
    primaryContainer = Color(0xFF0E5229),
    onPrimaryContainer = Color(0xFFD6F5DF),
    secondary = Color(0xFFB4CCB9),
    secondaryContainer = Color(0xFF354B3C),
    tertiary = Color(0xFFFBBF24),
    background = Color(0xFF101511),
    surface = Color(0xFF161C17),
    surfaceVariant = Color(0xFF222B24)
)

@Composable
fun YakitateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
