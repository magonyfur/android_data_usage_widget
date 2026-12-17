package com.pawbytes.tracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.pawbytes.tracker.R

val FoxOrange = Color(0xFFE8833A)
val FoxOrangeLight = Color(0xFFFFA35C)
val Cream = Color(0xFFFFF6EC)
val Bark = Color(0xFF4A2C1D)
val BeanPink = Color(0xFFF4A6B8)
val BerryBlue = Color(0xFF5B7BE8)
val BerryBlueLight = Color(0xFF94A9FF)

private val LightFur = lightColorScheme(
    primary = Color(0xFFD9722A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC0),
    onPrimaryContainer = Color(0xFF3D1C05),
    secondary = BerryBlue,
    onSecondary = Color.White,
    // Chips, the nav-bar pill and tonal buttons use this: keep them fox-peach, not mobile-blue.
    secondaryContainer = Color(0xFFFFE0C7),
    onSecondaryContainer = Color(0xFF3D1C05),
    tertiary = Color(0xFFC2557A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9E3),
    onTertiaryContainer = Color(0xFF3E0A1D),
    background = Cream,
    onBackground = Bark,
    surface = Color(0xFFFFFAF4),
    onSurface = Bark,
    surfaceVariant = Color(0xFFF5E3D3),
    onSurfaceVariant = Color(0xFF6E5243),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF3E7),
    surfaceContainer = Color(0xFFFCEDDF),
    surfaceContainerHigh = Color(0xFFF8E6D6),
    surfaceContainerHighest = Color(0xFFF3DFCC),
    outline = Color(0xFFA88A76),
    outlineVariant = Color(0xFFE3CBB8),
    error = Color(0xFFB3261E),
)

private val DarkFur = darkColorScheme(
    primary = FoxOrangeLight,
    onPrimary = Color(0xFF4A2300),
    primaryContainer = Color(0xFF6B3A12),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = BerryBlueLight,
    onSecondary = Color(0xFF14204F),
    secondaryContainer = Color(0xFF5A3A22),
    onSecondaryContainer = Color(0xFFFFDCC2),
    tertiary = BeanPink,
    onTertiary = Color(0xFF4F1329),
    tertiaryContainer = Color(0xFF6E2843),
    onTertiaryContainer = Color(0xFFFFD9E3),
    background = Color(0xFF1E1510),
    onBackground = Color(0xFFFFEBD8),
    surface = Color(0xFF241A14),
    onSurface = Color(0xFFFFEBD8),
    surfaceVariant = Color(0xFF3A2B21),
    onSurfaceVariant = Color(0xFFD9BEA9),
    surfaceContainerLowest = Color(0xFF170F0B),
    surfaceContainerLow = Color(0xFF261B15),
    surfaceContainer = Color(0xFF2C2019),
    surfaceContainerHigh = Color(0xFF37291F),
    surfaceContainerHighest = Color(0xFF433227),
    outline = Color(0xFF9F8573),
    outlineVariant = Color(0xFF55433A),
    error = Color(0xFFFFB4AB),
)

val Fredoka = FontFamily(
    Font(R.font.fredoka_regular, FontWeight.Normal),
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)

private val PawTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        displayMedium = displayMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        displaySmall = displaySmall.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        headlineLarge = headlineLarge.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        headlineMedium = headlineMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = Fredoka, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(fontFamily = Fredoka),
        bodyMedium = bodyMedium.copy(fontFamily = Fredoka),
        bodySmall = bodySmall.copy(fontFamily = Fredoka),
        labelLarge = labelLarge.copy(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.copy(fontFamily = Fredoka, fontWeight = FontWeight.Medium),
        labelSmall = labelSmall.copy(fontFamily = Fredoka, fontWeight = FontWeight.Medium),
    )
}

@Composable
fun PawTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkFur else LightFur,
        typography = PawTypography,
        content = content,
    )
}
