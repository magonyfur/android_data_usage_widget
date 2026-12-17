package com.pawbytes.tracker.theme

import android.content.Context
import android.content.res.Configuration
import android.os.Build

/** Light, dark, or whatever the phone is set to. */
enum class ThemeMode(val label: String) {
    SYSTEM("Auto"),
    LIGHT("Light"),
    DARK("Dark"),
}

/**
 * The few colours a coat is built from. Everything else (surfaces, outlines, the widget
 * background) is mixed from these, so a new coat only needs one of these per mode.
 * Colours are ARGB ints so the widget (which can't use Compose) shares them.
 */
data class Swatch(
    /** Wi-Fi, buttons and most accents. */
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    /** Mobile data. Always a clearly different hue from [primary]. */
    val mobile: Int,
    val onMobile: Int,
    /** Paw prints and little highlights. */
    val accent: Int,
    val accentContainer: Int,
    val onAccentContainer: Int,
    val background: Int,
    /** Text on [background]. */
    val ink: Int,
    /** Quieter text. */
    val inkSoft: Int,
    /** Where the widget's gradient ends up (bottom-right corner). */
    val glow: Int,
    val isDark: Boolean,
) {
    /** Widget background top-left colour. */
    val widgetBase: Int get() = if (isDark) Colors.mix(background, primary, 0.05f) else Colors.mix(background, 0xFFFFFFFF.toInt(), 0.45f)

    /** Faint "empty hour" dots in the widget chart. */
    val chartEmpty: Int get() = Colors.withAlpha(inkSoft, 0.28f)
}

/** A colour theme ("coat"), each with a light and a dark swatch. */
enum class Coat(
    val title: String,
    val emoji: String,
    val blurb: String,
    val light: Swatch,
    val dark: Swatch,
) {
    FOX(
        "Fox Den", "🦊", "Warm orange fur and cream",
        light = Swatch(
            primary = 0xFFD9722A.c, onPrimary = 0xFFFFFFFF.c, primaryContainer = 0xFFFFDCC0.c, onPrimaryContainer = 0xFF3D1C05.c,
            mobile = 0xFF5B7BE8.c, onMobile = 0xFFFFFFFF.c,
            accent = 0xFFC2557A.c, accentContainer = 0xFFFFD9E3.c, onAccentContainer = 0xFF3E0A1D.c,
            background = 0xFFFFF6EC.c, ink = 0xFF4A2C1D.c, inkSoft = 0xFF6E5243.c, glow = 0xFFFFDDBB.c, isDark = false,
        ),
        dark = Swatch(
            primary = 0xFFFFA35C.c, onPrimary = 0xFF4A2300.c, primaryContainer = 0xFF6B3A12.c, onPrimaryContainer = 0xFFFFDCC2.c,
            mobile = 0xFF94A9FF.c, onMobile = 0xFF14204F.c,
            accent = 0xFFF4A6B8.c, accentContainer = 0xFF6E2843.c, onAccentContainer = 0xFFFFD9E3.c,
            background = 0xFF1E1510.c, ink = 0xFFFFEBD8.c, inkSoft = 0xFFD9BEA9.c, glow = 0xFF3D2B1F.c, isDark = true,
        ),
    ),
    WOLF(
        "Wolf Moon", "🐺", "Silver-blue night with amber eyes",
        light = Swatch(
            primary = 0xFF4A6FA5.c, onPrimary = 0xFFFFFFFF.c, primaryContainer = 0xFFD6E3FF.c, onPrimaryContainer = 0xFF0F2A4F.c,
            mobile = 0xFFC7820F.c, onMobile = 0xFFFFFFFF.c,
            accent = 0xFF7E6BB8.c, accentContainer = 0xFFE6DEFF.c, onAccentContainer = 0xFF23164F.c,
            background = 0xFFF3F5FA.c, ink = 0xFF1F2633.c, inkSoft = 0xFF4F5869.c, glow = 0xFFD5DFF1.c, isDark = false,
        ),
        dark = Swatch(
            primary = 0xFF9DBBEF.c, onPrimary = 0xFF0E2A52.c, primaryContainer = 0xFF2C4570.c, onPrimaryContainer = 0xFFD6E3FF.c,
            mobile = 0xFFFFC266.c, onMobile = 0xFF432A00.c,
            accent = 0xFFC7B8FF.c, accentContainer = 0xFF463A75.c, onAccentContainer = 0xFFE6DEFF.c,
            background = 0xFF11151D.c, ink = 0xFFE3E8F2.c, inkSoft = 0xFFA9B3C4.c, glow = 0xFF232D40.c, isDark = true,
        ),
    ),
    KITTY(
        "Kitty Candy", "🐱", "Strawberry pink and mint",
        light = Swatch(
            primary = 0xFFD6457A.c, onPrimary = 0xFFFFFFFF.c, primaryContainer = 0xFFFFD9E4.c, onPrimaryContainer = 0xFF3F0620.c,
            mobile = 0xFF1F9A89.c, onMobile = 0xFFFFFFFF.c,
            accent = 0xFF9356C9.c, accentContainer = 0xFFF1DBFF.c, onAccentContainer = 0xFF2E0A4F.c,
            background = 0xFFFFF4F7.c, ink = 0xFF45202F.c, inkSoft = 0xFF72505E.c, glow = 0xFFFFD3E2.c, isDark = false,
        ),
        dark = Swatch(
            primary = 0xFFFF8FB5.c, onPrimary = 0xFF5C1131.c, primaryContainer = 0xFF7A2948.c, onPrimaryContainer = 0xFFFFD9E4.c,
            mobile = 0xFF6FD8C7.c, onMobile = 0xFF00382F.c,
            accent = 0xFFD7B0FF.c, accentContainer = 0xFF573480.c, onAccentContainer = 0xFFF1DBFF.c,
            background = 0xFF1D1216.c, ink = 0xFFFFE6EE.c, inkSoft = 0xFFD6B5C2.c, glow = 0xFF3D2029.c, isDark = true,
        ),
    ),
    DRAGON(
        "Dragon Hoard", "🐉", "Emerald scales and gold",
        light = Swatch(
            primary = 0xFF1F8A5B.c, onPrimary = 0xFFFFFFFF.c, primaryContainer = 0xFFB6F0D2.c, onPrimaryContainer = 0xFF00391F.c,
            mobile = 0xFFB97F0A.c, onMobile = 0xFFFFFFFF.c,
            accent = 0xFFC2452D.c, accentContainer = 0xFFFFDAD2.c, onAccentContainer = 0xFF410400.c,
            background = 0xFFF2F8F2.c, ink = 0xFF17301F.c, inkSoft = 0xFF45594B.c, glow = 0xFFCBEAD5.c, isDark = false,
        ),
        dark = Swatch(
            primary = 0xFF6FDCA6.c, onPrimary = 0xFF003920.c, primaryContainer = 0xFF145A3A.c, onPrimaryContainer = 0xFFB6F0D2.c,
            mobile = 0xFFF2C14E.c, onMobile = 0xFF3E2E00.c,
            accent = 0xFFFF9C84.c, accentContainer = 0xFF7A2A1A.c, onAccentContainer = 0xFFFFDAD2.c,
            background = 0xFF0F1712.c, ink = 0xFFDDF0E2.c, inkSoft = 0xFFA8BFAF.c, glow = 0xFF1D3326.c, isDark = true,
        ),
    ),
    OTTER(
        "Otter River", "🦦", "Cool river teal and coral",
        light = Swatch(
            primary = 0xFF0E7C86.c, onPrimary = 0xFFFFFFFF.c, primaryContainer = 0xFFB3ECF0.c, onPrimaryContainer = 0xFF002F33.c,
            mobile = 0xFFD9603F.c, onMobile = 0xFFFFFFFF.c,
            accent = 0xFF8A5A3C.c, accentContainer = 0xFFFFDCC6.c, onAccentContainer = 0xFF341100.c,
            background = 0xFFF0F8F8.c, ink = 0xFF15302F.c, inkSoft = 0xFF466260.c, glow = 0xFFC4E8EA.c, isDark = false,
        ),
        dark = Swatch(
            primary = 0xFF6ED3DC.c, onPrimary = 0xFF00363B.c, primaryContainer = 0xFF0E5157.c, onPrimaryContainer = 0xFFB3ECF0.c,
            mobile = 0xFFFF9E85.c, onMobile = 0xFF5A1A08.c,
            accent = 0xFFE2B595.c, accentContainer = 0xFF5E3A22.c, onAccentContainer = 0xFFFFDCC6.c,
            background = 0xFF0D1718.c, ink = 0xFFDCF1F1.c, inkSoft = 0xFFA3C2C1.c, glow = 0xFF173133.c, isDark = true,
        ),
    ),
    BUNNY(
        "Bunny Meadow", "🐰", "Lilac fluff and carrots",
        light = Swatch(
            primary = 0xFF7559C2.c, onPrimary = 0xFFFFFFFF.c, primaryContainer = 0xFFE8DDFF.c, onPrimaryContainer = 0xFF26105E.c,
            mobile = 0xFFDC6F1F.c, onMobile = 0xFFFFFFFF.c,
            accent = 0xFF3F8F4B.c, accentContainer = 0xFFC8EFC8.c, onAccentContainer = 0xFF00390F.c,
            background = 0xFFF8F5FC.c, ink = 0xFF2B2238.c, inkSoft = 0xFF5C536A.c, glow = 0xFFE1D6F5.c, isDark = false,
        ),
        dark = Swatch(
            primary = 0xFFCDB8FF.c, onPrimary = 0xFF3A1F7A.c, primaryContainer = 0xFF523C93.c, onPrimaryContainer = 0xFFE8DDFF.c,
            mobile = 0xFFFFAA6B.c, onMobile = 0xFF4E2300.c,
            accent = 0xFF9AD89E.c, accentContainer = 0xFF1E5128.c, onAccentContainer = 0xFFC8EFC8.c,
            background = 0xFF15121B.c, ink = 0xFFEAE3F4.c, inkSoft = 0xFFB7AEC6.c, glow = 0xFF2B2340.c, isDark = true,
        ),
    ),

    /** Material You: colours picked from the wallpaper (Android 12+). Falls back to [FOX] elsewhere. */
    WALLPAPER(
        "Wallpaper", "🎨", "Matches your wallpaper (Android 12+)",
        light = FOX.light,
        dark = FOX.dark,
    );

    companion object {
        val supportsWallpaper: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        /** The coats this phone can use, in picker order. */
        fun available(): List<Coat> = entries.filter { it != WALLPAPER || supportsWallpaper }

        fun fromName(name: String?): Coat {
            val coat = entries.firstOrNull { it.name == name } ?: FOX
            return if (coat == WALLPAPER && !supportsWallpaper) FOX else coat
        }
    }
}

/** Resolves a coat's swatch, including the wallpaper colours on Android 12+. */
object CoatColors {
    fun swatch(context: Context, coat: Coat, dark: Boolean): Swatch =
        if (coat == Coat.WALLPAPER && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            wallpaper(context, dark)
        } else if (dark) {
            coat.dark
        } else {
            coat.light
        }

    /** True when [mode] means dark right now, according to the phone's configuration. */
    fun isDark(context: Context, mode: ThemeMode): Boolean = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM ->
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun wallpaper(context: Context, dark: Boolean): Swatch {
        fun c(id: Int) = context.getColor(id)
        return if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            if (dark) Coat.FOX.dark else Coat.FOX.light
        } else if (dark) {
            Swatch(
                primary = c(android.R.color.system_accent1_200), onPrimary = c(android.R.color.system_accent1_800),
                primaryContainer = c(android.R.color.system_accent1_700), onPrimaryContainer = c(android.R.color.system_accent1_100),
                mobile = c(android.R.color.system_accent3_200), onMobile = c(android.R.color.system_accent3_800),
                accent = c(android.R.color.system_accent2_200), accentContainer = c(android.R.color.system_accent2_700),
                onAccentContainer = c(android.R.color.system_accent2_100),
                background = c(android.R.color.system_neutral1_900), ink = c(android.R.color.system_neutral1_100),
                inkSoft = c(android.R.color.system_neutral2_200), glow = c(android.R.color.system_accent1_800), isDark = true,
            )
        } else {
            Swatch(
                primary = c(android.R.color.system_accent1_600), onPrimary = c(android.R.color.system_accent1_0),
                primaryContainer = c(android.R.color.system_accent1_100), onPrimaryContainer = c(android.R.color.system_accent1_900),
                mobile = c(android.R.color.system_accent3_600), onMobile = c(android.R.color.system_accent3_0),
                accent = c(android.R.color.system_accent2_600), accentContainer = c(android.R.color.system_accent2_100),
                onAccentContainer = c(android.R.color.system_accent2_900),
                background = c(android.R.color.system_neutral1_10), ink = c(android.R.color.system_neutral1_900),
                inkSoft = c(android.R.color.system_neutral2_700), glow = c(android.R.color.system_accent1_100), isDark = false,
            )
        }
    }
}

/** Small ARGB helpers. */
object Colors {
    /** Linear mix: [t] = 0 gives [a], 1 gives [b]. Alpha is mixed too. */
    fun mix(a: Int, b: Int, t: Float): Int {
        val u = t.coerceIn(0f, 1f)
        fun ch(shift: Int): Int {
            val x = (a ushr shift) and 0xFF
            val y = (b ushr shift) and 0xFF
            return (x + (y - x) * u + 0.5f).toInt().coerceIn(0, 255)
        }
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun withAlpha(color: Int, alpha: Float): Int =
        ((alpha.coerceIn(0f, 1f) * 255 + 0.5f).toInt() shl 24) or (color and 0x00FFFFFF)
}

private val Long.c: Int get() = toInt()
