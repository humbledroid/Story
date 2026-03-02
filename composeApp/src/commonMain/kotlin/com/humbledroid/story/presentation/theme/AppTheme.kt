package com.humbledroid.story.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Neutral, calm palette — no bright colors
private val StoryLightColors = lightColorScheme(
    primary = Color(0xFF1A1A1A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF2F0ED),
    onPrimaryContainer = Color(0xFF1A1A1A),
    secondary = Color(0xFF6B6B6B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8E5E0),
    onSecondaryContainer = Color(0xFF3A3A3A),
    background = Color(0xFFFAF9F7),
    onBackground = Color(0xFF1A1A1A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFEFEDE8),
    onSurfaceVariant = Color(0xFF6B6B6B),
    outline = Color(0xFFD0CCC4),
    error = Color(0xFF8B3A3A)
)

private val StoryDarkColors = darkColorScheme(
    primary = Color(0xFFE8E5E0),
    onPrimary = Color(0xFF1A1A1A),
    primaryContainer = Color(0xFF2A2A2A),
    onPrimaryContainer = Color(0xFFE8E5E0),
    secondary = Color(0xFFA0A0A0),
    onSecondary = Color(0xFF1A1A1A),
    secondaryContainer = Color(0xFF303030),
    onSecondaryContainer = Color(0xFFD0CCC4),
    background = Color(0xFF141414),
    onBackground = Color(0xFFE8E5E0),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFE8E5E0),
    surfaceVariant = Color(0xFF282828),
    onSurfaceVariant = Color(0xFFA0A0A0),
    outline = Color(0xFF404040),
    error = Color(0xFFCF8080)
)

private val StoryTypography = Typography(
    displayLarge = TextStyle(
        fontWeight = FontWeight.Light,
        fontSize = 48.sp,
        letterSpacing = (-1).sp
    ),
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Light,
        fontSize = 32.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun StoryAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) StoryDarkColors else StoryLightColors
    MaterialTheme(
        colorScheme = colors,
        typography = StoryTypography,
        content = content
    )
}
