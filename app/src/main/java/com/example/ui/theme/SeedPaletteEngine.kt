package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Controls the procedural Canvas atmosphere rendered behind ClipVault screens.
 */
enum class VaultSurfaceStyle(
    val key: String,
    val label: String,
    val subtitle: String,
) {
    EDITORIAL_PAPER(
        key = "editorial_paper",
        label = "Editorial",
        subtitle = "Soft drifting tonal halos + upper dot matrix",
    ),
    AURORA_GLASS(
        key = "aurora_glass",
        label = "Aurora",
        subtitle = "Layered multi-hue radial depth waves",
    ),
    ARCHITECTURAL_GRID(
        key = "architectural_grid",
        label = "Blueprint",
        subtitle = "Fine precision drafting lines + corner accent",
    ),
    MINIMAL_ZEN(
        key = "minimal_zen",
        label = "Zen",
        subtitle = "Pure calm tonal surface with subtle vignette",
    );

    companion object {
        fun fromKey(key: String?): VaultSurfaceStyle =
            entries.firstOrNull { it.key == key } ?: EDITORIAL_PAPER
    }
}

/**
 * Controls clip card vertical rhythm and content preview depth.
 */
enum class ClipCardDensity(
    val key: String,
    val label: String,
    val previewMaxLines: Int,
    val cardPaddingDp: Int,
) {
    COMPACT("compact", "Compact", previewMaxLines = 2, cardPaddingDp = 11),
    BALANCED("balanced", "Balanced", previewMaxLines = 4, cardPaddingDp = 15),
    COZY("cozy", "Cozy", previewMaxLines = 6, cardPaddingDp = 19);

    companion object {
        fun fromKey(key: String?): ClipCardDensity =
            entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

/**
 * Pure-Kotlin perceptual HSL/tonal Material 3 ColorScheme generator.
 * Synthesizes balanced, accessible Light and Dark ColorSchemes from any user-selected
 * seed hue (0f..360f) and vibrancy factor (0.35f..1.0f), with warm neutral surface ramps
 * subtly tinted toward the seed hue.
 */
object SeedPaletteEngine {

    fun generateColorScheme(
        seedHue: Float,
        darkTheme: Boolean,
        vibrancy: Float = 0.78f,
    ): ColorScheme {
        val h = normalizeHue(seedHue)
        val sat = vibrancy.coerceIn(0.35f, 1.0f)
        val secondaryHue = normalizeHue(h + 14f)
        val tertiaryHue = normalizeHue(h + 58f)

        return if (darkTheme) {
            val primary = hslToColor(h, (sat * 0.78f).coerceIn(0.38f, 0.84f), 0.76f)
            val onPrimary = hslToColor(h, (sat * 0.85f).coerceIn(0.45f, 0.90f), 0.14f)
            val primaryContainer = hslToColor(h, (sat * 0.72f).coerceIn(0.35f, 0.78f), 0.24f)
            val onPrimaryContainer = hslToColor(h, (sat * 0.85f).coerceIn(0.42f, 0.92f), 0.90f)

            val secondary = hslToColor(secondaryHue, (sat * 0.34f).coerceIn(0.16f, 0.42f), 0.76f)
            val onSecondary = hslToColor(secondaryHue, 0.36f, 0.16f)
            val secondaryContainer = hslToColor(secondaryHue, 0.28f, 0.26f)
            val onSecondaryContainer = hslToColor(secondaryHue, 0.45f, 0.89f)

            val tertiary = hslToColor(tertiaryHue, (sat * 0.72f).coerceIn(0.38f, 0.82f), 0.78f)
            val onTertiary = hslToColor(tertiaryHue, 0.75f, 0.16f)
            val tertiaryContainer = hslToColor(tertiaryHue, 0.58f, 0.27f)
            val onTertiaryContainer = hslToColor(tertiaryHue, 0.80f, 0.91f)

            val neutralSat = (sat * 0.14f).coerceIn(0.05f, 0.14f)
            val background = hslToColor(h, neutralSat, 0.07f)
            val surface = hslToColor(h, neutralSat, 0.07f)
            val onSurface = hslToColor(h, 0.08f, 0.90f)
            val onSurfaceVariant = hslToColor(h, 0.10f, 0.74f)

            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer,
                onTertiaryContainer = onTertiaryContainer,
                error = Color(0xFFFFB4AB),
                onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A),
                onErrorContainer = Color(0xFFFFDAD6),
                background = background,
                onBackground = onSurface,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = hslToColor(h, neutralSat + 0.04f, 0.22f),
                onSurfaceVariant = onSurfaceVariant,
                outline = hslToColor(h, 0.10f, 0.55f),
                outlineVariant = hslToColor(h, neutralSat + 0.03f, 0.21f),
                scrim = Color(0xFF000000),
                inverseSurface = hslToColor(h, 0.08f, 0.90f),
                inverseOnSurface = hslToColor(h, neutralSat, 0.18f),
                inversePrimary = hslToColor(h, sat * 0.82f, 0.36f),
                surfaceDim = hslToColor(h, neutralSat, 0.06f),
                surfaceBright = hslToColor(h, neutralSat, 0.22f),
                surfaceContainerLowest = hslToColor(h, neutralSat, 0.05f),
                surfaceContainerLow = hslToColor(h, neutralSat, 0.10f),
                surfaceContainer = hslToColor(h, neutralSat, 0.13f),
                surfaceContainerHigh = hslToColor(h, neutralSat, 0.17f),
                surfaceContainerHighest = hslToColor(h, neutralSat, 0.21f),
            )
        } else {
            val primary = hslToColor(h, (sat * 0.84f).coerceIn(0.45f, 0.88f), 0.32f)
            val onPrimary = Color.White
            val primaryContainer = hslToColor(h, (sat * 0.76f).coerceIn(0.42f, 0.86f), 0.87f)
            val onPrimaryContainer = hslToColor(h, (sat * 0.88f).coerceIn(0.50f, 0.92f), 0.12f)

            val secondary = hslToColor(secondaryHue, (sat * 0.32f).coerceIn(0.16f, 0.38f), 0.36f)
            val onSecondary = Color.White
            val secondaryContainer = hslToColor(secondaryHue, 0.34f, 0.88f)
            val onSecondaryContainer = hslToColor(secondaryHue, 0.42f, 0.14f)

            val tertiary = hslToColor(tertiaryHue, (sat * 0.78f).coerceIn(0.42f, 0.84f), 0.35f)
            val onTertiary = Color.White
            val tertiaryContainer = hslToColor(tertiaryHue, 0.78f, 0.89f)
            val onTertiaryContainer = hslToColor(tertiaryHue, 0.84f, 0.14f)

            val neutralSat = (sat * 0.16f).coerceIn(0.06f, 0.16f)
            val background = hslToColor(h, neutralSat, 0.975f)
            val surface = hslToColor(h, neutralSat, 0.975f)
            val onSurface = hslToColor(h, 0.10f, 0.11f)
            val onSurfaceVariant = hslToColor(h, 0.11f, 0.30f)

            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer,
                onTertiaryContainer = onTertiaryContainer,
                error = Color(0xFFBA1A1A),
                onError = Color.White,
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF410002),
                background = background,
                onBackground = onSurface,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = hslToColor(h, neutralSat + 0.04f, 0.89f),
                onSurfaceVariant = onSurfaceVariant,
                outline = hslToColor(h, 0.10f, 0.46f),
                outlineVariant = hslToColor(h, neutralSat + 0.03f, 0.83f),
                scrim = Color(0xFF000000),
                inverseSurface = hslToColor(h, neutralSat, 0.18f),
                inverseOnSurface = hslToColor(h, 0.08f, 0.94f),
                inversePrimary = hslToColor(h, sat * 0.78f, 0.76f),
                surfaceDim = hslToColor(h, neutralSat, 0.86f),
                surfaceBright = hslToColor(h, neutralSat, 0.985f),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = hslToColor(h, neutralSat, 0.955f),
                surfaceContainer = hslToColor(h, neutralSat, 0.935f),
                surfaceContainerHigh = hslToColor(h, neutralSat, 0.91f),
                surfaceContainerHighest = hslToColor(h, neutralSat, 0.885f),
            )
        }
    }

    fun previewSwatchForHue(seedHue: Float, darkTheme: Boolean): Color {
        val h = normalizeHue(seedHue)
        return if (darkTheme) hslToColor(h, 0.72f, 0.74f) else hslToColor(h, 0.76f, 0.36f)
    }

    fun normalizeHue(hue: Float): Float {
        val mod = hue % 360f
        return if (mod < 0f) mod + 360f else mod
    }

    fun formatHex(color: Color): String {
        val rgb = color.toArgb() and 0x00FFFFFF
        return "#%06X".format(rgb)
    }

    /**
     * WCAG 2.1 contrast ratio helper for testing and verifying readable token pairs.
     */
    fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = foreground.luminance()
        val l2 = background.luminance()
        val brighter = max(l1, l2)
        val darker = min(l1, l2)
        return ((brighter + 0.05f) / (darker + 0.05f))
    }

    fun hslToColor(hueDegrees: Float, saturation: Float, lightness: Float): Color {
        val h = normalizeHue(hueDegrees)
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)

        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f

        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f,
        )
    }
}
