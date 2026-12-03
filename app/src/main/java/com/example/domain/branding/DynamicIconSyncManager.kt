package com.example.domain.branding

import androidx.compose.runtime.Immutable
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ColorSource
import com.example.ui.theme.SeedPaletteEngine
import com.example.ui.theme.ThemeMode
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Exhaustive manifest-backed launcher activity-alias variants for ClipVault.
 * Every alias targets `com.example.MainActivity` and carries an Adaptive Icon with
 * safe-zone foreground, dimensional background, and Android 13+ monochrome themed layer.
 */
enum class LauncherIconVariant(
    val key: String,
    val aliasClassName: String,
    val displayName: String,
    val isDarkAppearance: Boolean,
    val usesSystemNightResource: Boolean,
    val associatedPalette: AccentPalette?,
) {
    DEFAULT(
        key = "default_system",
        aliasClassName = "com.example.LauncherDefault",
        displayName = "ClipVault Adaptive (System Light/Dark)",
        isDarkAppearance = false,
        usesSystemNightResource = true,
        associatedPalette = null,
    ),
    LIGHT(
        key = "signature_light",
        aliasClassName = "com.example.LauncherLight",
        displayName = "ClipVault Light Signature",
        isDarkAppearance = false,
        usesSystemNightResource = false,
        associatedPalette = null,
    ),
    DARK(
        key = "signature_dark",
        aliasClassName = "com.example.LauncherDark",
        displayName = "ClipVault Dark Graphite",
        isDarkAppearance = true,
        usesSystemNightResource = false,
        associatedPalette = null,
    ),
    TEAL(
        key = "light_teal",
        aliasClassName = "com.example.LauncherTeal",
        displayName = "Light · Archival Teal",
        isDarkAppearance = false,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.ARCHIVAL_TEAL,
    ),
    TERRACOTTA(
        key = "light_terracotta",
        aliasClassName = "com.example.LauncherTerracotta",
        displayName = "Light · Terracotta Ember",
        isDarkAppearance = false,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.TERRACOTTA_EMBER,
    ),
    SAGE(
        key = "light_sage",
        aliasClassName = "com.example.LauncherSage",
        displayName = "Light · Forest Sage",
        isDarkAppearance = false,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.FOREST_SAGE,
    ),
    COBALT(
        key = "light_cobalt",
        aliasClassName = "com.example.LauncherCobalt",
        displayName = "Light · Cobalt Ink",
        isDarkAppearance = false,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.COBALT_INK,
    ),
    PLUM(
        key = "light_plum",
        aliasClassName = "com.example.LauncherPlum",
        displayName = "Light · Midnight Plum",
        isDarkAppearance = false,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.MIDNIGHT_AMETHYST,
    ),
    OCHRE(
        key = "light_ochre",
        aliasClassName = "com.example.LauncherOchre",
        displayName = "Light · Ochre Atelier",
        isDarkAppearance = false,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.OCHRE_STUDIO,
    ),
    DARK_TEAL(
        key = "dark_teal",
        aliasClassName = "com.example.LauncherDarkTeal",
        displayName = "Dark Graphite · Archival Teal",
        isDarkAppearance = true,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.ARCHIVAL_TEAL,
    ),
    DARK_TERRACOTTA(
        key = "dark_terracotta",
        aliasClassName = "com.example.LauncherDarkTerracotta",
        displayName = "Dark Graphite · Terracotta Ember",
        isDarkAppearance = true,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.TERRACOTTA_EMBER,
    ),
    DARK_SAGE(
        key = "dark_sage",
        aliasClassName = "com.example.LauncherDarkSage",
        displayName = "Dark Graphite · Forest Sage",
        isDarkAppearance = true,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.FOREST_SAGE,
    ),
    DARK_COBALT(
        key = "dark_cobalt",
        aliasClassName = "com.example.LauncherDarkCobalt",
        displayName = "Dark Graphite · Cobalt Ink",
        isDarkAppearance = true,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.COBALT_INK,
    ),
    DARK_PLUM(
        key = "dark_plum",
        aliasClassName = "com.example.LauncherDarkPlum",
        displayName = "Dark Graphite · Midnight Plum",
        isDarkAppearance = true,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.MIDNIGHT_AMETHYST,
    ),
    DARK_OCHRE(
        key = "dark_ochre",
        aliasClassName = "com.example.LauncherDarkOchre",
        displayName = "Dark Graphite · Ochre Atelier",
        isDarkAppearance = true,
        usesSystemNightResource = false,
        associatedPalette = AccentPalette.OCHRE_STUDIO,
    );

    companion object {
        fun fromKey(key: String?): LauncherIconVariant? =
            entries.firstOrNull { it.key == key }

        fun forAccent(palette: AccentPalette, darkAppearance: Boolean): LauncherIconVariant =
            when (palette) {
                AccentPalette.ARCHIVAL_TEAL -> if (darkAppearance) DARK_TEAL else TEAL
                AccentPalette.TERRACOTTA_EMBER -> if (darkAppearance) DARK_TERRACOTTA else TERRACOTTA
                AccentPalette.FOREST_SAGE -> if (darkAppearance) DARK_SAGE else SAGE
                AccentPalette.COBALT_INK -> if (darkAppearance) DARK_COBALT else COBALT
                AccentPalette.MIDNIGHT_AMETHYST -> if (darkAppearance) DARK_PLUM else PLUM
                AccentPalette.OCHRE_STUDIO -> if (darkAppearance) DARK_OCHRE else OCHRE
            }
    }
}

@Immutable
data class DynamicIconInput(
    val themeMode: ThemeMode,
    val isSystemDark: Boolean,
    val colorSource: ColorSource,
    val accentPalette: AccentPalette,
    val customSeedHue: Float?,
    val adaptiveIconSyncEnabled: Boolean,
    val sdkInt: Int,
) {
    val effectiveDarkTheme: Boolean
        get() = when (themeMode) {
            ThemeMode.SYSTEM -> isSystemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
}

@Immutable
data class DynamicIconDecision(
    val targetVariant: LauncherIconVariant,
    val previewLightPalette: AccentPalette?,
    val previewDarkPalette: AccentPalette?,
    val isExactAccentMatch: Boolean,
    val supportsWallpaperDynamicColor: Boolean,
    val supportsMonochromeThemedIcon: Boolean,
    val statusTitle: String,
    val statusSubtitle: String,
    val limitationNote: String?,
)

data class NearestPaletteMatch(
    val palette: AccentPalette,
    val angularDistanceDegrees: Float,
)

/**
 * Pure-Kotlin centralized resolver determining the optimal Android launcher icon configuration
 * from theme polarity, color source priority, custom accent / seed hue, sync toggle, and Android API level.
 */
object DynamicIconResolver {

    const val ANDROID_12_API = 31
    const val ANDROID_13_API = 33
    private const val EXACT_HUE_TOLERANCE_DEGREES = 10f

    fun circularHueDistance(hueA: Float, hueB: Float): Float {
        val a = SeedPaletteEngine.normalizeHue(hueA)
        val b = SeedPaletteEngine.normalizeHue(hueB)
        val diff = abs(a - b)
        return min(diff, 360f - diff)
    }

    fun nearestAccentPalette(seedHue: Float): NearestPaletteMatch {
        val normalized = SeedPaletteEngine.normalizeHue(seedHue)
        var bestPalette = AccentPalette.ARCHIVAL_TEAL
        var bestDistance = Float.MAX_VALUE
        for (palette in AccentPalette.entries) {
            val distance = circularHueDistance(normalized, palette.representativeHue)
            if (distance < bestDistance) {
                bestDistance = distance
                bestPalette = palette
            }
        }
        return NearestPaletteMatch(
            palette = bestPalette,
            angularDistanceDegrees = bestDistance,
        )
    }

    fun resolve(input: DynamicIconInput): DynamicIconDecision {
        val supportsWallpaper = input.sdkInt >= ANDROID_12_API
        val supportsMonochrome = input.sdkInt >= ANDROID_13_API

        // When user disables dynamic icon synchronization, return cleanly to default adaptive icon
        if (!input.adaptiveIconSyncEnabled) {
            return DynamicIconDecision(
                targetVariant = LauncherIconVariant.DEFAULT,
                previewLightPalette = null,
                previewDarkPalette = null,
                isExactAccentMatch = true,
                supportsWallpaperDynamicColor = supportsWallpaper,
                supportsMonochromeThemedIcon = supportsMonochrome,
                statusTitle = "Standard Adaptive Icon",
                statusSubtitle = "Automatic launcher icon syncing is paused. Follows system Light/Dark via Android adaptive resources.",
                limitationNote = null,
            )
        }

        return when (input.colorSource) {
            ColorSource.WALLPAPER -> resolveWallpaperMode(
                input = input,
                supportsWallpaper = supportsWallpaper,
                supportsMonochrome = supportsMonochrome,
            )
            ColorSource.DEFAULT_THEME -> resolveDefaultThemeMode(
                input = input,
                supportsWallpaper = supportsWallpaper,
                supportsMonochrome = supportsMonochrome,
            )
            ColorSource.CUSTOM_ACCENT -> resolveCustomAccentMode(
                input = input,
                supportsWallpaper = supportsWallpaper,
                supportsMonochrome = supportsMonochrome,
            )
        }
    }

    private fun resolveWallpaperMode(
        input: DynamicIconInput,
        supportsWallpaper: Boolean,
        supportsMonochrome: Boolean,
    ): DynamicIconDecision {
        if (!supportsWallpaper) {
            // Android < 12 gracefully falls back to user's saved custom accent behavior
            val fallback = resolveCustomAccentMode(
                input = input,
                supportsWallpaper = false,
                supportsMonochrome = false,
            )
            return fallback.copy(
                limitationNote = "Dynamic Wallpaper Colors require Android 12 or newer (API 31+). Falling back to your saved ClipVault palette.",
            )
        }

        val target = when (input.themeMode) {
            ThemeMode.SYSTEM -> LauncherIconVariant.DEFAULT
            ThemeMode.LIGHT -> LauncherIconVariant.LIGHT
            ThemeMode.DARK -> LauncherIconVariant.DARK
        }

        val subtitle = when {
            supportsMonochrome ->
                "Synced with Material You. Enable Themed Icons in your launcher to tint ClipVault's monochrome emblem with your wallpaper."
            else ->
                "Wallpaper colors adapt inside ClipVault on Android 12; Android 13+ is required for monochrome launcher icon tinting."
        }

        return DynamicIconDecision(
            targetVariant = target,
            previewLightPalette = null,
            previewDarkPalette = null,
            isExactAccentMatch = true,
            supportsWallpaperDynamicColor = true,
            supportsMonochromeThemedIcon = supportsMonochrome,
            statusTitle = target.displayName,
            statusSubtitle = subtitle,
            limitationNote = if (!supportsMonochrome) {
                "Android 13+ is required for wallpaper-tinted monochrome launcher icons. Using ClipVault's signature adaptive Light/Dark icon."
            } else {
                null
            },
        )
    }

    private fun resolveDefaultThemeMode(
        input: DynamicIconInput,
        supportsWallpaper: Boolean,
        supportsMonochrome: Boolean,
    ): DynamicIconDecision {
        val target = when (input.themeMode) {
            ThemeMode.SYSTEM -> LauncherIconVariant.DEFAULT
            ThemeMode.LIGHT -> LauncherIconVariant.LIGHT
            ThemeMode.DARK -> LauncherIconVariant.DARK
        }
        val subtitle = when (input.themeMode) {
            ThemeMode.SYSTEM -> "Automatically mirrors system Light & Dark appearance via native adaptive icon resources."
            ThemeMode.LIGHT -> "Locked to ClipVault's signature Light icon appearance."
            ThemeMode.DARK -> "Locked to ClipVault's signature Dark Graphite icon appearance."
        }
        return DynamicIconDecision(
            targetVariant = target,
            previewLightPalette = null,
            previewDarkPalette = null,
            isExactAccentMatch = true,
            supportsWallpaperDynamicColor = supportsWallpaper,
            supportsMonochromeThemedIcon = supportsMonochrome,
            statusTitle = target.displayName,
            statusSubtitle = subtitle,
            limitationNote = null,
        )
    }

    private fun resolveCustomAccentMode(
        input: DynamicIconInput,
        supportsWallpaper: Boolean,
        supportsMonochrome: Boolean,
    ): DynamicIconDecision {
        val effectiveDark = input.effectiveDarkTheme
        val customHue = input.customSeedHue

        if (customHue != null) {
            val normalizedHue = SeedPaletteEngine.normalizeHue(customHue)
            val nearest = nearestAccentPalette(normalizedHue)
            val isExact = nearest.angularDistanceDegrees <= EXACT_HUE_TOLERANCE_DEGREES
            val target = LauncherIconVariant.forAccent(nearest.palette, effectiveDark)
            val limitation = if (isExact) {
                null
            } else {
                "Android launchers require pre-packaged icon variants. ClipVault keeps your exact ${normalizedHue.roundToInt()}° hue in-app and pairs it with the closest launcher emblem (${nearest.palette.displayName})."
            }
            return DynamicIconDecision(
                targetVariant = target,
                previewLightPalette = nearest.palette,
                previewDarkPalette = nearest.palette,
                isExactAccentMatch = isExact,
                supportsWallpaperDynamicColor = supportsWallpaper,
                supportsMonochromeThemedIcon = supportsMonochrome,
                statusTitle = target.displayName,
                statusSubtitle = if (isExact) {
                    "Matched to your ${normalizedHue.roundToInt()}° custom hue (${if (effectiveDark) "Dark" else "Light"} appearance)."
                } else {
                    "Closest brand icon (${nearest.palette.displayName}) for your ${normalizedHue.roundToInt()}° custom hue."
                },
                limitationNote = limitation,
            )
        }

        val target = LauncherIconVariant.forAccent(input.accentPalette, effectiveDark)
        return DynamicIconDecision(
            targetVariant = target,
            previewLightPalette = input.accentPalette,
            previewDarkPalette = input.accentPalette,
            isExactAccentMatch = true,
            supportsWallpaperDynamicColor = supportsWallpaper,
            supportsMonochromeThemedIcon = supportsMonochrome,
            statusTitle = target.displayName,
            statusSubtitle = "Synchronized with ${input.accentPalette.displayName} in ${if (effectiveDark) "Dark Graphite" else "Light"} appearance.",
            limitationNote = null,
        )
    }
}
