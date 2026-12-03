package com.example

import com.example.domain.branding.DynamicIconInput
import com.example.domain.branding.DynamicIconResolver
import com.example.domain.branding.LauncherIconVariant
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ArchivalTealDarkScheme
import com.example.ui.theme.ArchivalTealLightScheme
import com.example.ui.theme.CobaltInkLightScheme
import com.example.ui.theme.ColorSource
import com.example.ui.theme.SeedPaletteEngine
import com.example.ui.theme.TerracottaEmberLightScheme
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.resolveEffectiveColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicIconResolverTest {

    @Test
    fun allManifestAliasesHaveUniqueKeysAndValidComponentNames() {
        val keys = LauncherIconVariant.entries.map { it.key }.toSet()
        val classNames = LauncherIconVariant.entries.map { it.aliasClassName }.toSet()

        assertEquals(LauncherIconVariant.entries.size, keys.size)
        assertEquals(LauncherIconVariant.entries.size, classNames.size)
        assertTrue(LauncherIconVariant.entries.all { it.aliasClassName.startsWith("com.example.Launcher") })
    }

    @Test
    fun customAccentPresetsResolveExactLightAndDarkVariants() {
        val expectedLight = mapOf(
            AccentPalette.ARCHIVAL_TEAL to LauncherIconVariant.TEAL,
            AccentPalette.TERRACOTTA_EMBER to LauncherIconVariant.TERRACOTTA,
            AccentPalette.FOREST_SAGE to LauncherIconVariant.SAGE,
            AccentPalette.COBALT_INK to LauncherIconVariant.COBALT,
            AccentPalette.MIDNIGHT_AMETHYST to LauncherIconVariant.PLUM,
            AccentPalette.OCHRE_STUDIO to LauncherIconVariant.OCHRE,
        )
        val expectedDark = mapOf(
            AccentPalette.ARCHIVAL_TEAL to LauncherIconVariant.DARK_TEAL,
            AccentPalette.TERRACOTTA_EMBER to LauncherIconVariant.DARK_TERRACOTTA,
            AccentPalette.FOREST_SAGE to LauncherIconVariant.DARK_SAGE,
            AccentPalette.COBALT_INK to LauncherIconVariant.DARK_COBALT,
            AccentPalette.MIDNIGHT_AMETHYST to LauncherIconVariant.DARK_PLUM,
            AccentPalette.OCHRE_STUDIO to LauncherIconVariant.DARK_OCHRE,
        )

        for (palette in AccentPalette.entries) {
            val lightDecision = DynamicIconResolver.resolve(
                DynamicIconInput(
                    themeMode = ThemeMode.LIGHT,
                    isSystemDark = false,
                    colorSource = ColorSource.CUSTOM_ACCENT,
                    accentPalette = palette,
                    customSeedHue = null,
                    adaptiveIconSyncEnabled = true,
                    sdkInt = 35,
                ),
            )
            assertEquals(expectedLight[palette], lightDecision.targetVariant)
            assertTrue(lightDecision.isExactAccentMatch)
            assertNull(lightDecision.limitationNote)

            val darkDecision = DynamicIconResolver.resolve(
                DynamicIconInput(
                    themeMode = ThemeMode.DARK,
                    isSystemDark = false,
                    colorSource = ColorSource.CUSTOM_ACCENT,
                    accentPalette = palette,
                    customSeedHue = null,
                    adaptiveIconSyncEnabled = true,
                    sdkInt = 35,
                ),
            )
            assertEquals(expectedDark[palette], darkDecision.targetVariant)
            assertTrue(darkDecision.isExactAccentMatch)
            assertNull(darkDecision.limitationNote)
        }
    }

    @Test
    fun arbitraryCustomSeedHueMapsToClosestBrandIconWithHonestLimitationNote() {
        // 358° wraps around 0°/360° -> closest to Terracotta Ember (20°, distance 22°)
        val crimsonWrap = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.LIGHT,
                isSystemDark = false,
                colorSource = ColorSource.CUSTOM_ACCENT,
                accentPalette = AccentPalette.ARCHIVAL_TEAL,
                customSeedHue = 358f,
                adaptiveIconSyncEnabled = true,
                sdkInt = 35,
            ),
        )
        assertEquals(LauncherIconVariant.TERRACOTTA, crimsonWrap.targetVariant)
        assertFalse(crimsonWrap.isExactAccentMatch)
        assertNotNull(crimsonWrap.limitationNote)
        assertTrue(crimsonWrap.limitationNote!!.contains("358°"))

        // 284° is within 2° of Midnight Plum (286°) -> considered exact match
        val nearPlumDark = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.DARK,
                isSystemDark = true,
                colorSource = ColorSource.CUSTOM_ACCENT,
                accentPalette = AccentPalette.ARCHIVAL_TEAL,
                customSeedHue = 284f,
                adaptiveIconSyncEnabled = true,
                sdkInt = 35,
            ),
        )
        assertEquals(LauncherIconVariant.DARK_PLUM, nearPlumDark.targetVariant)
        assertTrue(nearPlumDark.isExactAccentMatch)
        assertNull(nearPlumDark.limitationNote)
    }

    @Test
    fun systemThemeModeFollowsDeviceLightAndDarkAppearance() {
        val systemLightCustom = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.SYSTEM,
                isSystemDark = false,
                colorSource = ColorSource.CUSTOM_ACCENT,
                accentPalette = AccentPalette.COBALT_INK,
                customSeedHue = null,
                adaptiveIconSyncEnabled = true,
                sdkInt = 34,
            ),
        )
        assertEquals(LauncherIconVariant.COBALT, systemLightCustom.targetVariant)

        val systemDarkCustom = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.SYSTEM,
                isSystemDark = true,
                colorSource = ColorSource.CUSTOM_ACCENT,
                accentPalette = AccentPalette.COBALT_INK,
                customSeedHue = null,
                adaptiveIconSyncEnabled = true,
                sdkInt = 34,
            ),
        )
        assertEquals(LauncherIconVariant.DARK_COBALT, systemDarkCustom.targetVariant)

        // In Default / Wallpaper + Follow System, native -night adaptive icon handles Light/Dark
        val defaultSystem = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.SYSTEM,
                isSystemDark = true,
                colorSource = ColorSource.DEFAULT_THEME,
                accentPalette = AccentPalette.COBALT_INK,
                customSeedHue = null,
                adaptiveIconSyncEnabled = true,
                sdkInt = 34,
            ),
        )
        assertEquals(LauncherIconVariant.DEFAULT, defaultSystem.targetVariant)
        assertTrue(defaultSystem.targetVariant.usesSystemNightResource)
    }

    @Test
    fun wallpaperSourceRespectsAndroidVersionCapabilitiesAndFallbacks() {
        // Android 11 (API 30): no Material You -> safely falls back to user's saved accent
        val api30 = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.LIGHT,
                isSystemDark = false,
                colorSource = ColorSource.WALLPAPER,
                accentPalette = AccentPalette.FOREST_SAGE,
                customSeedHue = null,
                adaptiveIconSyncEnabled = true,
                sdkInt = 30,
            ),
        )
        assertFalse(api30.supportsWallpaperDynamicColor)
        assertFalse(api30.supportsMonochromeThemedIcon)
        assertEquals(LauncherIconVariant.SAGE, api30.targetVariant)
        assertNotNull(api30.limitationNote)

        // Android 12 (API 31): Material You supported in-app, monochrome launcher icon needs Android 13
        val api31 = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.DARK,
                isSystemDark = true,
                colorSource = ColorSource.WALLPAPER,
                accentPalette = AccentPalette.FOREST_SAGE,
                customSeedHue = null,
                adaptiveIconSyncEnabled = true,
                sdkInt = 31,
            ),
        )
        assertTrue(api31.supportsWallpaperDynamicColor)
        assertFalse(api31.supportsMonochromeThemedIcon)
        assertEquals(LauncherIconVariant.DARK, api31.targetVariant)
        assertNotNull(api31.limitationNote)

        // Android 13+ (API 33+): full Material You + monochrome themed icon support
        val api34 = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.SYSTEM,
                isSystemDark = false,
                colorSource = ColorSource.WALLPAPER,
                accentPalette = AccentPalette.FOREST_SAGE,
                customSeedHue = null,
                adaptiveIconSyncEnabled = true,
                sdkInt = 34,
            ),
        )
        assertTrue(api34.supportsWallpaperDynamicColor)
        assertTrue(api34.supportsMonochromeThemedIcon)
        assertEquals(LauncherIconVariant.DEFAULT, api34.targetVariant)
        assertNull(api34.limitationNote)
    }

    @Test
    fun disablingIconSyncRevertsToStandardDefaultAdaptiveIcon() {
        val paused = DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = ThemeMode.DARK,
                isSystemDark = true,
                colorSource = ColorSource.CUSTOM_ACCENT,
                accentPalette = AccentPalette.TERRACOTTA_EMBER,
                customSeedHue = null,
                adaptiveIconSyncEnabled = false,
                sdkInt = 35,
            ),
        )
        assertEquals(LauncherIconVariant.DEFAULT, paused.targetVariant)
        assertTrue(paused.statusTitle.contains("Standard"))
    }

    @Test
    fun colorSourcePriorityResolvesWallpaperDefaultAndRestoredCustomAccent() {
        val fakeWallpaperScheme = SeedPaletteEngine.generateColorScheme(seedHue = 110f, darkTheme = false)
        val savedCustomHue = 312f
        val expectedCustomScheme = SeedPaletteEngine.generateColorScheme(seedHue = savedCustomHue, darkTheme = false)

        // 1. Wallpaper active with valid scheme -> uses wallpaper scheme
        val wallpaperActive = resolveEffectiveColorScheme(
            colorSource = ColorSource.WALLPAPER,
            accentPalette = AccentPalette.COBALT_INK,
            customSeedHue = savedCustomHue,
            darkTheme = false,
            wallpaperColorScheme = fakeWallpaperScheme,
        )
        assertEquals(fakeWallpaperScheme.primary, wallpaperActive.primary)

        // 2. Wallpaper unavailable (null) -> falls back gracefully to saved custom accent
        val wallpaperFallback = resolveEffectiveColorScheme(
            colorSource = ColorSource.WALLPAPER,
            accentPalette = AccentPalette.COBALT_INK,
            customSeedHue = savedCustomHue,
            darkTheme = false,
            wallpaperColorScheme = null,
        )
        assertEquals(expectedCustomScheme.primary, wallpaperFallback.primary)

        // 3. Default ClipVault theme -> always uses Archival Teal regardless of saved custom accent
        val defaultLight = resolveEffectiveColorScheme(
            colorSource = ColorSource.DEFAULT_THEME,
            accentPalette = AccentPalette.TERRACOTTA_EMBER,
            customSeedHue = savedCustomHue,
            darkTheme = false,
            wallpaperColorScheme = fakeWallpaperScheme,
        )
        assertEquals(ArchivalTealLightScheme.primary, defaultLight.primary)

        val defaultDark = resolveEffectiveColorScheme(
            colorSource = ColorSource.DEFAULT_THEME,
            accentPalette = AccentPalette.TERRACOTTA_EMBER,
            customSeedHue = savedCustomHue,
            darkTheme = true,
            wallpaperColorScheme = fakeWallpaperScheme,
        )
        assertEquals(ArchivalTealDarkScheme.primary, defaultDark.primary)

        // 4. Returning to Custom Accent restores exact custom hue or preset cleanly
        val restoredHue = resolveEffectiveColorScheme(
            colorSource = ColorSource.CUSTOM_ACCENT,
            accentPalette = AccentPalette.COBALT_INK,
            customSeedHue = savedCustomHue,
            darkTheme = false,
            wallpaperColorScheme = fakeWallpaperScheme,
        )
        assertEquals(expectedCustomScheme.primary, restoredHue.primary)

        val restoredPreset = resolveEffectiveColorScheme(
            colorSource = ColorSource.CUSTOM_ACCENT,
            accentPalette = AccentPalette.TERRACOTTA_EMBER,
            customSeedHue = null,
            darkTheme = false,
            wallpaperColorScheme = fakeWallpaperScheme,
        )
        assertEquals(TerracottaEmberLightScheme.primary, restoredPreset.primary)

        val restoredCobalt = resolveEffectiveColorScheme(
            colorSource = ColorSource.CUSTOM_ACCENT,
            accentPalette = AccentPalette.COBALT_INK,
            customSeedHue = null,
            darkTheme = false,
            wallpaperColorScheme = fakeWallpaperScheme,
        )
        assertEquals(CobaltInkLightScheme.primary, restoredCobalt.primary)
    }
}
