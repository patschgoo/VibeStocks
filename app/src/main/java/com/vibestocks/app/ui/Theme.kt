package com.vibestocks.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibestocks.app.R

// Brand palette: a calm green for growth on cool grey (light) or pure black (dark).
private val Ink = Color(0xFF0F172A)
private val Emerald = Color(0xFF0A7F5F)
private val Mint = Color(0xFF3DDC97)

private val LightColors = lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F2E9),
    onPrimaryContainer = Color(0xFF06402F),
    secondary = Ink,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E7EE),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF2B3FBF),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDEE3FB),
    onTertiaryContainer = Color(0xFF1B2A8F),
    background = Color(0xFFF3F5F9),
    onBackground = Ink,
    surface = Color(0xFFF3F5F9),
    onSurface = Ink,
    surfaceVariant = Color(0xFFE3E7EE),
    onSurfaceVariant = Color(0xFF5B6577),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    outline = Color(0xFF9AA3B2),
    outlineVariant = Color(0xFFE3E7EE),
    error = Color(0xFFC0362C),
)

private val DarkColors = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF06281C),
    primaryContainer = Color(0xFF0F3D2E),
    onPrimaryContainer = Color(0xFFB9F3DA),
    secondary = Color(0xFFEEF2F8),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF263247),
    onSecondaryContainer = Color(0xFFEEF2F8),
    tertiary = Color(0xFF9DB0FF),
    onTertiary = Color(0xFF0B111C),
    tertiaryContainer = Color(0xFF263247),
    onTertiaryContainer = Color(0xFFDEE3FB),
    // Pure black behind everything: saves battery on OLED screens.
    background = Color.Black,
    onBackground = Color(0xFFEEF2F8),
    surface = Color.Black,
    onSurface = Color(0xFFEEF2F8),
    surfaceVariant = Color(0xFF222C3D),
    onSurfaceVariant = Color(0xFF9AA6BA),
    surfaceContainerLowest = Color(0xFF0E131C),
    surfaceContainerLow = Color(0xFF0E131C),
    surfaceContainer = Color(0xFF0E131C),
    surfaceContainerHigh = Color(0xFF182131),
    surfaceContainerHighest = Color(0xFF182131),
    outline = Color(0xFF5B6577),
    outlineVariant = Color(0xFF263247),
    error = Color(0xFFFF8A7A),
)

/** Space Grotesk (SIL Open Font License) for titles and big numbers; the system font for everything else. */
val Display = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

private val Base = Typography()
private val VibeTypography = Base.copy(
    headlineLarge = Base.headlineLarge.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    headlineMedium = Base.headlineMedium.copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = Base.headlineSmall.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    titleMedium = Base.titleMedium.copy(fontFamily = Display, fontWeight = FontWeight.Bold),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
)

private val VibeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Whether the app is drawn dark right now (the user's choice, or the phone's setting). */
val LocalDark = staticCompositionLocalOf { false }

@Composable
fun VibeTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = VibeTypography,
            shapes = VibeShapes,
            content = content,
        )
    }
}
