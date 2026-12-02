package com.pary.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.roundToInt

class ThemeStatusContrastTest {
    @Test
    fun lightStatusColorsMeetAaOnThemeSurfacesAndTintedBadges() {
        val surfaces = listOf(
            0xFFF7F1F3L, // background
            0xFFFDF8FAL, // surface
            0xFFF0E4E9L, // surfaceVariant
        )
        val statusColors = listOf(
            "success" to LightSuccessArgb,
            "warning" to LightWarningArgb,
            "danger" to LightDangerArgb,
        )

        statusColors.forEach { (name, foreground) ->
            surfaces.forEach { background ->
                assertTrue(
                    "$name contrast on #${background.toString(16)}",
                    contrastRatio(foreground, background) >= 4.5,
                )
                val tintedBackground = composite(foreground, background, alpha = 0.16)
                assertTrue(
                    "$name contrast on tinted #${background.toString(16)}",
                    contrastRatio(foreground, tintedBackground) >= 4.5,
                )
            }
        }
    }

    @Test
    fun everyLightAccentMeetsAaOnSurfacesAndHasReadableButtonText() {
        val surfaces = listOf(
            0xFFF7F1F3L, // background
            0xFFFDF8FAL, // surface
            0xFFF0E4E9L, // surfaceVariant
        )

        LightAccentArgb.forEachIndexed { index, foreground ->
            surfaces.forEach { background ->
                assertTrue(
                    "accent ${AccentNames[index]} contrast on #${background.toString(16)}",
                    contrastRatio(foreground, background) >= 4.5,
                )
            }
            assertTrue(
                "white text contrast on accent ${AccentNames[index]}",
                contrastRatio(0xFFFFFFFFL, foreground) >= 4.5,
            )
        }
    }

    private fun composite(foreground: Long, background: Long, alpha: Double): Long {
        fun channel(shift: Int): Long {
            val front = (foreground shr shift) and 0xFF
            val back = (background shr shift) and 0xFF
            return (front * alpha + back * (1.0 - alpha)).roundToInt().toLong()
        }

        return 0xFF000000L or
            (channel(16) shl 16) or
            (channel(8) shl 8) or
            channel(0)
    }

    private fun contrastRatio(first: Long, second: Long): Double {
        val firstLuminance = luminance(first)
        val secondLuminance = luminance(second)
        val lighter = maxOf(firstLuminance, secondLuminance)
        val darker = minOf(firstLuminance, secondLuminance)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun luminance(argb: Long): Double {
        val red = linear(((argb shr 16) and 0xFF).toDouble() / 255.0)
        val green = linear(((argb shr 8) and 0xFF).toDouble() / 255.0)
        val blue = linear((argb and 0xFF).toDouble() / 255.0)
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue
    }

    private fun linear(channel: Double): Double =
        if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}
