package com.careear.analyzer.ui.theme

import androidx.compose.runtime.getValue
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careear.analyzer.R

// Calm, flat palette after the chosen dark design: near-black background, slightly lighter
// borderless cards, one vivid blue for actions, and purple/pink/amber/green accents for icon tiles.
private val Blue = Color(0xFF2F6BFF)

private val LightColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE6FF),
    onPrimaryContainer = Color(0xFF0B2A73),
    secondary = Color(0xFF3D63C9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE6FF),
    onSecondaryContainer = Color(0xFF0B2A73),
    tertiary = Color(0xFF1E9E55),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3F5DF),
    onTertiaryContainer = Color(0xFF07391C),
    error = Color(0xFFD64545),
    onError = Color.White,
    errorContainer = Color(0xFFFFE0DD),
    onErrorContainer = Color(0xFF5C1111),
    background = Color(0xFFF3F4F8),
    onBackground = Color(0xFF15161D),
    surface = Color(0xFFF3F4F8),
    onSurface = Color(0xFF15161D),
    surfaceVariant = Color(0xFFE6E7EE),
    onSurfaceVariant = Color(0xFF6B6D7C),
    outline = Color(0xFF9A9CAA),
    outlineVariant = Color(0xFFE1E2EA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9F9FC),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFECEDF3),
    surfaceContainerHighest = Color(0xFFE4E5EC),
)

private val DarkColors = darkColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1C3577),
    onPrimaryContainer = Color(0xFFDCE5FF),
    secondary = Color(0xFF8FB0FF),
    onSecondary = Color(0xFF0B2A73),
    secondaryContainer = Color(0xFF1F3B85),
    onSecondaryContainer = Color(0xFFDCE5FF),
    tertiary = Color(0xFF52C77A),
    onTertiary = Color(0xFF052912),
    tertiaryContainer = Color(0xFF1B3F28),
    onTertiaryContainer = Color(0xFFC9F2D6),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3B0907),
    errorContainer = Color(0xFF4F1E1E),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF16171E),
    onBackground = Color(0xFFF2F3F7),
    surface = Color(0xFF16171E),
    onSurface = Color(0xFFF2F3F7),
    surfaceVariant = Color(0xFF2A2B36),
    onSurfaceVariant = Color(0xFF8F91A3),
    outline = Color(0xFF5C5E6E),
    outlineVariant = Color(0xFF2C2D39),
    surfaceContainerLowest = Color(0xFF111218),
    surfaceContainerLow = Color(0xFF1C1D26),
    surfaceContainer = Color(0xFF22232D),
    surfaceContainerHigh = Color(0xFF2A2B36),
    surfaceContainerHighest = Color(0xFF33343F),
)

/** Rounded, soft corners everywhere; buttons stay pill-shaped (Material's default). */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Vazirmatn (SIL OFL 1.1; licence in assets/licenses). */
private val Vazir = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

/**
 * Material's scale in Vazirmatn, with a little more line height for Persian. Every paragraph takes
 * its direction from its own first letter: English text reads left to right, aligned left, with its
 * punctuation in place, while Persian stays right to left.
 */
private val AppTypography: Typography = Typography().run {
    fun TextStyle.n(grow: Int = 0) = copy(
        fontFamily = Vazir,
        fontSize = (fontSize.value + grow).sp,
        lineHeight = (lineHeight.value + grow + 2).sp,
        letterSpacing = 0.sp,
        textDirection = TextDirection.Content,
    )
    Typography(
        displayLarge = displayLarge.n(0), displayMedium = displayMedium.n(0), displaySmall = displaySmall.n(0),
        headlineLarge = headlineLarge.n(), headlineMedium = headlineMedium.n(), headlineSmall = headlineSmall.n(),
        titleLarge = titleLarge.n().copy(fontWeight = FontWeight.Bold), titleMedium = titleMedium.n().copy(fontWeight = FontWeight.Bold),
        titleSmall = titleSmall.n().copy(fontWeight = FontWeight.Bold),
        bodyLarge = bodyLarge.n(), bodyMedium = bodyMedium.n(), bodySmall = bodySmall.n(),
        labelLarge = labelLarge.n().copy(fontWeight = FontWeight.Bold), labelMedium = labelMedium.n(), labelSmall = labelSmall.n(),
    )
}

/** Colors for ratings (1–5): low = error, mid = amber, high = success; always shown with the number. */
@Immutable
data class RatingColors(val low: Color, val mid: Color, val high: Color, val onRating: Color)

private val LightRating = RatingColors(Color(0xFFBA1A1A), Color(0xFF8A5100), Color(0xFF1B6C3A), Color.White)
private val DarkRating = RatingColors(Color(0xFFFF8A80), Color(0xFFFFC94D), Color(0xFF52C77A), Color(0xFF16171E))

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

/** The user's choice in the profile; [System] follows the phone. */
enum class ThemeMode(val label: String) { System("خودکار"), Light("روشن"), Dark("تیره") }

/** Whether the app is drawn dark right now, whatever decided it (the phone or the user). */
val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun CareearAnalyzerTheme(
    mode: ThemeMode = ThemeMode.System,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    // Switching themes fades every color across instead of flashing: a fixed brand palette, blended.
    val t by androidx.compose.animation.core.animateFloatAsState(
        if (darkTheme) 1f else 0f, androidx.compose.animation.core.tween(450), label = "theme",
    )
    val colorScheme: ColorScheme = when (t) {
        0f -> LightColors
        1f -> DarkColors
        else -> blend(LightColors, DarkColors, t)
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalRatingColors provides if (darkTheme) DarkRating else LightRating,
        LocalDarkTheme provides darkTheme,
    ) {
        MaterialTheme(colorScheme = colorScheme, shapes = AppShapes, typography = AppTypography, content = content)
    }
}

private fun blend(a: ColorScheme, b: ColorScheme, t: Float): ColorScheme {
    fun m(x: Color, y: Color) = androidx.compose.ui.graphics.lerp(x, y, t)
    return a.copy(
        primary = m(a.primary, b.primary), onPrimary = m(a.onPrimary, b.onPrimary),
        primaryContainer = m(a.primaryContainer, b.primaryContainer), onPrimaryContainer = m(a.onPrimaryContainer, b.onPrimaryContainer),
        secondary = m(a.secondary, b.secondary), onSecondary = m(a.onSecondary, b.onSecondary),
        secondaryContainer = m(a.secondaryContainer, b.secondaryContainer), onSecondaryContainer = m(a.onSecondaryContainer, b.onSecondaryContainer),
        tertiary = m(a.tertiary, b.tertiary), onTertiary = m(a.onTertiary, b.onTertiary),
        background = m(a.background, b.background), onBackground = m(a.onBackground, b.onBackground),
        surface = m(a.surface, b.surface), onSurface = m(a.onSurface, b.onSurface),
        surfaceVariant = m(a.surfaceVariant, b.surfaceVariant), onSurfaceVariant = m(a.onSurfaceVariant, b.onSurfaceVariant),
        surfaceContainerLowest = m(a.surfaceContainerLowest, b.surfaceContainerLowest), surfaceContainerLow = m(a.surfaceContainerLow, b.surfaceContainerLow),
        surfaceContainer = m(a.surfaceContainer, b.surfaceContainer), surfaceContainerHigh = m(a.surfaceContainerHigh, b.surfaceContainerHigh),
        surfaceContainerHighest = m(a.surfaceContainerHighest, b.surfaceContainerHighest),
        outline = m(a.outline, b.outline), outlineVariant = m(a.outlineVariant, b.outlineVariant),
        error = m(a.error, b.error), onError = m(a.onError, b.onError),
        inverseSurface = m(a.inverseSurface, b.inverseSurface), inverseOnSurface = m(a.inverseOnSurface, b.inverseOnSurface),
    )
}
