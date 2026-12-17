package com.pawbytes.tracker.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorsTest {
    @Test
    fun mixEndsAndMiddle() {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        assertEquals(black, Colors.mix(black, white, 0f))
        assertEquals(white, Colors.mix(black, white, 1f))
        assertEquals(0xFF808080.toInt(), Colors.mix(black, white, 0.5f))
    }

    @Test
    fun withAlphaKeepsColour() {
        assertEquals(0x80123456.toInt(), Colors.withAlpha(0xFF123456.toInt(), 128 / 255f))
    }

    /** WCAG relative luminance contrast ratio. */
    private fun contrast(a: Int, b: Int): Double {
        fun lum(c: Int): Double {
            fun ch(v: Int): Double {
                val s = v / 255.0
                return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * ch((c shr 16) and 0xFF) + 0.7152 * ch((c shr 8) and 0xFF) + 0.0722 * ch(c and 0xFF)
        }
        val (hi, lo) = listOf(lum(a), lum(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun everyCoatIsReadableAndKeepsWifiAndMobileApart() {
        for (coat in Coat.entries.filter { it != Coat.WALLPAPER }) {
            for (s in listOf(coat.light, coat.dark)) {
                val where = "${coat.name} ${if (s.isDark) "dark" else "light"}"
                assertTrue("$where ink", contrast(s.ink, s.background) >= 7.0)
                assertTrue("$where soft ink", contrast(s.inkSoft, s.background) >= 4.5)
                assertTrue("$where wifi on widget", contrast(s.primary, s.widgetBase) >= 3.0)
                assertTrue("$where mobile on widget", contrast(s.mobile, s.widgetBase) >= 2.6)
                assertTrue("$where on-primary", contrast(s.onPrimary, s.primary) >= 3.0)
                assertNotEquals("$where wifi vs mobile", s.primary, s.mobile)
                // Hue difference between Wi-Fi and mobile, so the stacked bars stay distinguishable.
                val hw = hue(s.primary)
                val hm = hue(s.mobile)
                val d = minOf(abs(hw - hm), 360 - abs(hw - hm))
                assertTrue("$where hue gap $d", d >= 60)
            }
        }
    }

    private fun hue(c: Int): Float {
        val hsv = FloatArray(3)
        val r = ((c shr 16) and 0xFF) / 255f
        val g = ((c shr 8) and 0xFF) / 255f
        val b = (c and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        if (d == 0f) return 0f
        val h = when (max) {
            r -> 60 * (((g - b) / d) % 6)
            g -> 60 * (((b - r) / d) + 2)
            else -> 60 * (((r - g) / d) + 4)
        }
        hsv[0] = if (h < 0) h + 360 else h
        return hsv[0]
    }

    @Test
    fun unknownOrUnsupportedCoatFallsBackToFox() {
        assertEquals(Coat.FOX, Coat.fromName("NOPE"))
        assertEquals(Coat.FOX, Coat.fromName(null))
        assertEquals(Coat.DRAGON, Coat.fromName("DRAGON"))
    }
}
