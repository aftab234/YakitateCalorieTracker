package com.aftab234.yakitate.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val CrustPrimary = Color(0xFFC85A17)
val HoneyContainer = Color(0xFFFFE2C2)
val MatchaSecondary = Color(0xFF3B7A4B)
val BakeryGold = Color(0xFFF59E0B)

// Semantic nutrition & alert colors
val ProteinColor = Color(0xFF3B7A4B)
val CarbsColor = Color(0xFFD97706)
val FatColor = Color(0xFFA83B5C)
val FiberColor = Color(0xFF0D9488)

val AmberWarning = Color(0xFFFFF3CD)
val AmberBorder = Color(0xFFD97706)
val AmberText = Color(0xFF78350F)

private val LightColors = lightColorScheme(
    primary = CrustPrimary,
    onPrimary = Color.White,
    primaryContainer = HoneyContainer,
    onPrimaryContainer = Color(0xFF421900),
    secondary = MatchaSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F0DA),
    onSecondaryContainer = Color(0xFF0B2E16),
    tertiary = Color(0xFFA83B5C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E2),
    onTertiaryContainer = Color(0xFF3E001A),
    background = Color(0xFFFFF9F0),
    onBackground = Color(0xFF281D14),
    surface = Color(0xFFFFFDFA),
    onSurface = Color(0xFF281D14),
    surfaceVariant = Color(0xFFF6ECDC),
    onSurfaceVariant = Color(0xFF6B5948),
    outline = Color(0xFFB59F87),
    outlineVariant = Color(0xFFE6D5BE)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB870),
    onPrimary = Color(0xFF4B2000),
    primaryContainer = Color(0xFF6D3004),
    onPrimaryContainer = Color(0xFFFFE2C2),
    secondary = Color(0xFF86D99A),
    onSecondary = Color(0xFF003919),
    secondaryContainer = Color(0xFF1F542E),
    onSecondaryContainer = Color(0xFFD6F0DA),
    tertiary = Color(0xFFFFB1C4),
    onTertiary = Color(0xFF5E112D),
    tertiaryContainer = Color(0xFF7D2442),
    onTertiaryContainer = Color(0xFFFFD9E2),
    background = Color(0xFF17120E),
    onBackground = Color(0xFFF5EAE0),
    surface = Color(0xFF211A14),
    onSurface = Color(0xFFF5EAE0),
    surfaceVariant = Color(0xFF2F251D),
    onSurfaceVariant = Color(0xFFD0C0AE),
    outline = Color(0xFF948270),
    outlineVariant = Color(0xFF47392E)
)

val YakitateShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun YakitateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = YakitateShapes,
        content = content
    )
}
