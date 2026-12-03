package com.example

import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.ClipCardDensity
import com.example.ui.theme.SeedPaletteEngine
import com.example.ui.theme.VaultSurfaceStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedPaletteEngineTest {

    @Test
    fun `normalizeHue wraps negative and overflow angles into 0 to 360`() {
        assertEquals(0f, SeedPaletteEngine.normalizeHue(0f), 0.001f)
        assertEquals(330f, SeedPaletteEngine.normalizeHue(-30f), 0.001f)
        assertEquals(45f, SeedPaletteEngine.normalizeHue(405f), 0.001f)
        assertEquals(0f, SeedPaletteEngine.normalizeHue(720f), 0.001f)
    }

    @Test
    fun `light and dark generated schemes maintain readable contrast across full hue wheel`() {
        val sampleHues = listOf(0f, 35f, 80f, 145f, 195f, 240f, 290f, 340f)
        sampleHues.forEach { hue ->
            val light = SeedPaletteEngine.generateColorScheme(seedHue = hue, darkTheme = false)
            val dark = SeedPaletteEngine.generateColorScheme(seedHue = hue, darkTheme = true)

            // Polarity checks
            assertTrue("Light background must be bright for hue=$hue", light.background.luminance() > 0.7f)
            assertTrue("Dark background must be dark for hue=$hue", dark.background.luminance() < 0.15f)

            // Contrast checks (WCAG AA >= 4.5 for primary text & surfaces)
            assertTrue(
                "Light onSurface/surface contrast failed for hue=$hue",
                SeedPaletteEngine.contrastRatio(light.onSurface, light.surface) >= 7.0f,
            )
            assertTrue(
                "Dark onSurface/surface contrast failed for hue=$hue",
                SeedPaletteEngine.contrastRatio(dark.onSurface, dark.surface) >= 7.0f,
            )
            assertTrue(
                "Light onPrimaryContainer/primaryContainer contrast failed for hue=$hue",
                SeedPaletteEngine.contrastRatio(light.onPrimaryContainer, light.primaryContainer) >= 4.5f,
            )
            assertTrue(
                "Dark onPrimaryContainer/primaryContainer contrast failed for hue=$hue",
                SeedPaletteEngine.contrastRatio(dark.onPrimaryContainer, dark.primaryContainer) >= 4.5f,
            )
        }
    }

    @Test
    fun `formatHex outputs canonical 6-digit uppercase hex string`() {
        val color = SeedPaletteEngine.hslToColor(0f, 1f, 0.5f)
        assertEquals("#FF0000", SeedPaletteEngine.formatHex(color))
    }

    @Test
    fun `surface style and card density enums round-trip cleanly with fallback`() {
        VaultSurfaceStyle.entries.forEach { style ->
            assertEquals(style, VaultSurfaceStyle.fromKey(style.key))
        }
        assertEquals(VaultSurfaceStyle.EDITORIAL_PAPER, VaultSurfaceStyle.fromKey("unknown_key"))

        ClipCardDensity.entries.forEach { density ->
            assertEquals(density, ClipCardDensity.fromKey(density.key))
        }
        assertEquals(ClipCardDensity.BALANCED, ClipCardDensity.fromKey(null))
    }
}
