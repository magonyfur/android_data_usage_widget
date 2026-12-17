package com.pawbytes.tracker.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.pawbytes.tracker.R
import com.pawbytes.tracker.theme.Coat
import com.pawbytes.tracker.theme.CoatColors
import com.pawbytes.tracker.theme.Colors
import com.pawbytes.tracker.theme.Swatch
import com.pawbytes.tracker.theme.ThemeMode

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

/** Builds a full Material colour scheme from a coat's few key colours. */
fun Swatch.toColorScheme(): ColorScheme {
    fun c(argb: Int) = Color(argb)
    fun mix(a: Int, b: Int, t: Float) = Color(Colors.mix(a, b, t))
    val white = 0xFFFFFFFF.toInt()
    val black = 0xFF000000.toInt()
    // Surfaces lean slightly towards the coat's main colour, a bit more at each level.
    val steps = if (isDark) floatArrayOf(0.03f, 0.06f, 0.10f, 0.14f) else floatArrayOf(0.025f, 0.05f, 0.08f, 0.11f)
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c(primary),
        onPrimary = c(onPrimary),
        primaryContainer = c(primaryContainer),
        onPrimaryContainer = c(onPrimaryContainer),
        inversePrimary = c(if (isDark) Colors.mix(primary, black, 0.35f) else Colors.mix(primary, white, 0.45f)),
        secondary = c(mobile),
        onSecondary = c(onMobile),
        // Chips, the nav-bar pill and tonal buttons use this: keep them in the coat's own colour.
        secondaryContainer = mix(primaryContainer, background, if (isDark) 0.25f else 0.35f),
        onSecondaryContainer = c(onPrimaryContainer),
        tertiary = c(accent),
        onTertiary = c(if (isDark) Colors.mix(accent, black, 0.7f) else white),
        tertiaryContainer = c(accentContainer),
        onTertiaryContainer = c(onAccentContainer),
        background = c(background),
        onBackground = c(ink),
        surface = if (isDark) mix(background, primary, 0.02f) else mix(background, white, 0.45f),
        onSurface = c(ink),
        surfaceVariant = mix(background, primary, if (isDark) 0.12f else 0.09f),
        onSurfaceVariant = c(inkSoft),
        surfaceTint = c(primary),
        inverseSurface = c(ink),
        inverseOnSurface = c(background),
        surfaceBright = if (isDark) mix(background, primary, 0.16f) else mix(background, white, 0.6f),
        surfaceDim = if (isDark) mix(background, black, 0.2f) else mix(background, primary, 0.12f),
        surfaceContainerLowest = if (isDark) mix(background, black, 0.25f) else Color.White,
        surfaceContainerLow = mix(background, primary, steps[0]),
        surfaceContainer = mix(background, primary, steps[1]),
        surfaceContainerHigh = mix(background, primary, steps[2]),
        surfaceContainerHighest = mix(background, primary, steps[3]),
        outline = mix(inkSoft, background, 0.25f),
        outlineVariant = mix(background, inkSoft, if (isDark) 0.28f else 0.22f),
        scrim = Color.Black,
    )
}

/** Resolves [ThemeMode] to light or dark for the current composition. */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun PawTheme(coat: Coat = Coat.FOX, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scheme = remember(coat, dark) {
        if (coat == Coat.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Material You, with mobile data on the tertiary hue so it stays distinct from Wi-Fi.
            val dyn = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            dyn.copy(
                secondary = dyn.tertiary,
                onSecondary = dyn.onTertiary,
                tertiary = dyn.secondary,
                onTertiary = dyn.onSecondary,
                tertiaryContainer = dyn.secondaryContainer,
                onTertiaryContainer = dyn.onSecondaryContainer,
            )
        } else {
            CoatColors.swatch(context, coat, dark).toColorScheme()
        }
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = PawTypography,
        content = content,
    )
}
