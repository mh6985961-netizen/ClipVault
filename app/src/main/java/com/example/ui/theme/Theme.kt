package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalClipVaultExtendedColors = staticCompositionLocalOf { LightExtendedColors }
val LocalClipCardDensity = staticCompositionLocalOf { ClipCardDensity.BALANCED }

/**
 * Resolves whether the app should render in dark mode for a given [ThemeMode] and system night state.
 */
fun resolveEffectiveDarkTheme(
    themeMode: ThemeMode,
    isSystemDark: Boolean,
): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/**
 * Returns the exact initial window background ARGB color matching ClipVault's resolved theme mode
 * before the first Compose frame renders.
 */
fun resolveInitialWindowBackgroundArgb(
    themeMode: ThemeMode,
    isSystemDark: Boolean,
): Int = if (resolveEffectiveDarkTheme(themeMode, isSystemDark)) {
    0xFF0E1414.toInt()
} else {
    0xFFFBF9F5.toInt()
}

/**
 * Resolves the active Android Material You wallpaper-derived [ColorScheme] on Android 12+ (API 31+)
 * through official Material 3 APIs, with safe exception handling and null fallback on unsupported devices
 * or when system tonal resources are temporarily unavailable.
 */
fun resolveWallpaperColorSchemeOrNull(
    context: Context,
    darkTheme: Boolean,
): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    return runCatching {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }.getOrNull()
}

/**
 * Pure-logic color-source priority resolver shared between the live Compose theme and unit tests.
 */
fun resolveEffectiveColorScheme(
    colorSource: ColorSource,
    accentPalette: AccentPalette,
    customSeedHue: Float?,
    darkTheme: Boolean,
    wallpaperColorScheme: ColorScheme?,
): ColorScheme = when (colorSource) {
    ColorSource.WALLPAPER -> {
        wallpaperColorScheme ?: when {
            customSeedHue != null -> SeedPaletteEngine.generateColorScheme(
                seedHue = customSeedHue,
                darkTheme = darkTheme,
            )
            else -> colorSchemeFor(accentPalette, darkTheme)
        }
    }
    ColorSource.DEFAULT_THEME -> {
        colorSchemeFor(AccentPalette.ARCHIVAL_TEAL, darkTheme)
    }
    ColorSource.CUSTOM_ACCENT -> {
        if (customSeedHue != null) {
            SeedPaletteEngine.generateColorScheme(
                seedHue = customSeedHue,
                darkTheme = darkTheme,
            )
        } else {
            colorSchemeFor(accentPalette, darkTheme)
        }
    }
}

@Composable
fun ClipVaultTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorSource: ColorSource = ColorSource.CUSTOM_ACCENT,
    accentPalette: AccentPalette = AccentPalette.ARCHIVAL_TEAL,
    dynamicColor: Boolean = false,
    customSeedHue: Float? = null,
    cardDensity: ClipCardDensity = ClipCardDensity.BALANCED,
    content: @Composable () -> Unit,
) {
    val darkTheme = resolveEffectiveDarkTheme(
        themeMode = themeMode,
        isSystemDark = isSystemInDarkTheme(),
    )

    val effectiveSource = if (dynamicColor && colorSource == ColorSource.CUSTOM_ACCENT) {
        ColorSource.WALLPAPER
    } else {
        colorSource
    }

    // Observing LocalConfiguration ensures wallpaper & system night-mode updates trigger
    // immediate lifecycle-aware recomposition without background polling or restarting the app.
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val wallpaperScheme = remember(configuration, context, darkTheme, effectiveSource) {
        if (effectiveSource == ColorSource.WALLPAPER) {
            resolveWallpaperColorSchemeOrNull(context, darkTheme)
        } else {
            null
        }
    }

    val colorScheme = resolveEffectiveColorScheme(
        colorSource = effectiveSource,
        accentPalette = accentPalette,
        customSeedHue = customSeedHue,
        darkTheme = darkTheme,
        wallpaperColorScheme = wallpaperScheme,
    )

    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.setBackgroundDrawable(ColorDrawable(colorScheme.background.toArgb()))
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalClipVaultExtendedColors provides extendedColors,
        LocalClipCardDensity provides cardDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClipVaultTypography,
            shapes = ClipVaultShapes,
            content = content,
        )
    }
}

object ClipVaultThemeTokens {
    val extendedColors: ClipVaultExtendedColors
        @Composable get() = LocalClipVaultExtendedColors.current

    val cardDensity: ClipCardDensity
        @Composable get() = LocalClipCardDensity.current
}
