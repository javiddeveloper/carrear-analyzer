package com.careear.analyzer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Job-board palette: professional blue, success green, neutral surfaces.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1D5FAE),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF545F71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E3F8),
    onSecondaryContainer = Color(0xFF111C2B),
    tertiary = Color(0xFF1B6C3A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFA4F4B4),
    onTertiaryContainer = Color(0xFF00210C),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF8F9FC),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF8F9FC),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF44474E),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF2F3F7),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE6E8EC),
    surfaceContainerHighest = Color(0xFFE1E2E6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C7FF),
    onPrimary = Color(0xFF003063),
    primaryContainer = Color(0xFF00468C),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFBCC7DB),
    onSecondary = Color(0xFF263141),
    secondaryContainer = Color(0xFF3C4758),
    onSecondaryContainer = Color(0xFFD8E3F8),
    tertiary = Color(0xFF89D89A),
    onTertiary = Color(0xFF00391A),
    tertiaryContainer = Color(0xFF005228),
    onTertiaryContainer = Color(0xFFA4F4B4),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE1E2E8),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE1E2E8),
    surfaceVariant = Color(0xFF44474E),
    onSurfaceVariant = Color(0xFFC4C6D0),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474E),
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C20),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282A2F),
    surfaceContainerHighest = Color(0xFF33353A),
)

/** Colors for ratings (1–5): low = error, mid = amber, high = success; always shown with the number. */
@Immutable
data class RatingColors(val low: Color, val mid: Color, val high: Color, val onRating: Color)

private val LightRating = RatingColors(Color(0xFFBA1A1A), Color(0xFF8A5100), Color(0xFF1B6C3A), Color.White)
private val DarkRating = RatingColors(Color(0xFFFFB4AB), Color(0xFFFFB95C), Color(0xFF89D89A), Color(0xFF111318))

private val LocalRatingColors = staticCompositionLocalOf { LightRating }

object AppTheme {
    val rating: RatingColors
        @Composable @ReadOnlyComposable get() = LocalRatingColors.current
}

fun RatingColors.forRating(rating: Float): Color = when {
    rating < 2.5f -> low
    rating < 3.5f -> mid
    else -> high
}

@Composable
fun CareearAnalyzerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // A fixed brand palette instead of wallpaper colors, so ratings and states read the same everywhere.
    val colorScheme: ColorScheme = if (darkTheme) DarkColors else LightColors
    androidx.compose.runtime.CompositionLocalProvider(LocalRatingColors provides if (darkTheme) DarkRating else LightRating) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
