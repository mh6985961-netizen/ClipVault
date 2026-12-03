package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class ColorSource(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String,
) {
    CUSTOM_ACCENT(
        key = "custom_accent",
        label = "Custom Accent",
        shortLabel = "Custom",
        description = "Use your chosen ClipVault preset palette or 360° custom hue",
    ),
    WALLPAPER(
        key = "wallpaper",
        label = "Wallpaper Colors",
        shortLabel = "Wallpaper",
        description = "Automatically adapt ClipVault's colors to your device wallpaper",
    ),
    DEFAULT_THEME(
        key = "default_theme",
        label = "Default ClipVault",
        shortLabel = "Default",
        description = "Use ClipVault's original signature Archival Teal color scheme",
    );

    companion object {
        fun fromKey(key: String?): ColorSource? =
            entries.firstOrNull { it.key == key }
    }
}

enum class AccentPalette(
    val key: String,
    val displayName: String,
    val swatchLight: Color,
    val swatchDark: Color,
    val representativeHue: Float,
) {
    ARCHIVAL_TEAL("archival_teal", "Archival Teal", Color(0xFF006A6A), Color(0xFF67DBCF), 180f),
    TERRACOTTA_EMBER("terracotta_ember", "Terracotta Ember", Color(0xFF9C4418), Color(0xFFFFB596), 20f),
    FOREST_SAGE("forest_sage", "Forest Sage", Color(0xFF1F6A4A), Color(0xFF83D9AD), 152f),
    COBALT_INK("cobalt_ink", "Cobalt Ink", Color(0xFF1E539B), Color(0xFFA7C8FF), 216f),
    MIDNIGHT_AMETHYST("midnight_amethyst", "Midnight Plum", Color(0xFF7B3F8C), Color(0xFFE7B6F5), 286f),
    OCHRE_STUDIO("ochre_studio", "Ochre Atelier", Color(0xFF8E5B00), Color(0xFFFFC86B), 39f),
}

@Immutable
data class ClipVaultExtendedColors(
    val linkContainer: Color,
    val onLinkContainer: Color,
    val emailContainer: Color,
    val onEmailContainer: Color,
    val phoneContainer: Color,
    val onPhoneContainer: Color,
    val imageContainer: Color,
    val onImageContainer: Color,
    val codeContainer: Color,
    val onCodeContainer: Color,
    val sensitiveContainer: Color,
    val onSensitiveContainer: Color,
    val pinAccent: Color,
    val favoriteAccent: Color,
    val toastFavoriteAccent: Color = Color(0xFFF5A524),
    val captureOnline: Color,
    val capturePaused: Color,
    val successAccent: Color,
    val onSuccessAccent: Color,
    val warningAccent: Color,
    val diffAddedContainer: Color,
    val diffRemovedContainer: Color,
) {
    val semanticSuccess: Color get() = successAccent
    val onSemanticSuccess: Color get() = onSuccessAccent
    val semanticWarning: Color get() = warningAccent
}

val LightExtendedColors = ClipVaultExtendedColors(
    linkContainer = Color(0xFFD6E9FF),
    onLinkContainer = Color(0xFF0B3B6B),
    emailContainer = Color(0xFFE9DDFF),
    onEmailContainer = Color(0xFF3E1F78),
    phoneContainer = Color(0xFFD2F4E2),
    onPhoneContainer = Color(0xFF0C4A2F),
    imageContainer = Color(0xFFFFE0CE),
    onImageContainer = Color(0xFF6B2B0B),
    codeContainer = Color(0xFFE3E9EC),
    onCodeContainer = Color(0xFF23373E),
    sensitiveContainer = Color(0xFFFFDAD6),
    onSensitiveContainer = Color(0xFF690005),
    pinAccent = Color(0xFF9C4418),
    favoriteAccent = Color(0xFFB85D00),
    captureOnline = Color(0xFF0F7A54),
    capturePaused = Color(0xFF777774),
    successAccent = Color(0xFF168A5B),
    onSuccessAccent = Color(0xFFFFFFFF),
    warningAccent = Color(0xFFD97706),
    diffAddedContainer = Color(0x24168A5B),
    diffRemovedContainer = Color(0x28BA1A1A),
)

val DarkExtendedColors = ClipVaultExtendedColors(
    linkContainer = Color(0xFF133659),
    onLinkContainer = Color(0xFFADD4FF),
    emailContainer = Color(0xFF35215E),
    onEmailContainer = Color(0xFFD6C2FF),
    phoneContainer = Color(0xFF113E2A),
    onPhoneContainer = Color(0xFF98E8BD),
    imageContainer = Color(0xFF532510),
    onImageContainer = Color(0xFFFFC8A8),
    codeContainer = Color(0xFF233036),
    onCodeContainer = Color(0xFFBDD4DC),
    sensitiveContainer = Color(0xFF5C1111),
    onSensitiveContainer = Color(0xFFFFB4AB),
    pinAccent = Color(0xFFFFB596),
    favoriteAccent = Color(0xFFFFC168),
    captureOnline = Color(0xFF5CE1AF),
    capturePaused = Color(0xFF9DA3A1),
    successAccent = Color(0xFF22A06B),
    onSuccessAccent = Color(0xFFFFFFFF),
    warningAccent = Color(0xFFF59E0B),
    diffAddedContainer = Color(0x3322A06B),
    diffRemovedContainer = Color(0x33FF6B6B),
)

/**
 * Curated, high-contrast collection swatch colors (stored as ARGB Long in Room).
 */
val CuratedCollectionColors: List<Long> = listOf(
    0xFF006A6A, // Archival Teal
    0xFF9C4418, // Terracotta
    0xFF1F6A4A, // Forest Sage
    0xFF1E539B, // Cobalt Ink
    0xFF7B3F8C, // Plum Archive
    0xFFB36B00, // Ochre Gold
    0xFF9E2B4B, // Crimson Clay
    0xFF2D5D7B, // Slate Fjord
    0xFF556B2F, // Olive Leaf
    0xFF5C4B8A, // Dusk Indigo
    0xFF8C4A32, // Cedar
    0xFF385A56, // Deep Pine
)

// 1. Archival Teal (Default) — Warm parchment canvas + deep archival teal + burnished amber
val ArchivalTealLightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF006A6A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB4EFEA),
    onPrimaryContainer = Color(0xFF002020),
    secondary = Color(0xFF476362),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE8E6),
    onSecondaryContainer = Color(0xFF042020),
    tertiary = Color(0xFF9C4418),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBCD),
    onTertiaryContainer = Color(0xFF370E00),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF9F5),
    onBackground = Color(0xFF181D1C),
    surface = Color(0xFFFBF9F5),
    onSurface = Color(0xFF181D1C),
    surfaceVariant = Color(0xFFDCE5E3),
    onSurfaceVariant = Color(0xFF3F4948),
    outline = Color(0xFF6F7978),
    outlineVariant = Color(0xFFCFD8D6),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2C3231),
    inverseOnSurface = Color(0xFFEDF2F0),
    inversePrimary = Color(0xFF67DBCF),
    surfaceDim = Color(0xFFDBD9D4),
    surfaceBright = Color(0xFFFBF9F5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F3EE),
    surfaceContainer = Color(0xFFEFECE6),
    surfaceContainerHigh = Color(0xFFE8E5DE),
    surfaceContainerHighest = Color(0xFFE1DDD5),
)

val ArchivalTealDarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF67DBCF),
    onPrimary = Color(0xFF003737),
    primaryContainer = Color(0xFF005050),
    onPrimaryContainer = Color(0xFFB4EFEA),
    secondary = Color(0xFFB0CCC9),
    onSecondary = Color(0xFF1A3534),
    secondaryContainer = Color(0xFF304B4B),
    onSecondaryContainer = Color(0xFFCDE8E6),
    tertiary = Color(0xFFFFB596),
    onTertiary = Color(0xFF5A1D00),
    tertiaryContainer = Color(0xFF7D2E05),
    onTertiaryContainer = Color(0xFFFFDBCD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1414),
    onBackground = Color(0xFFE0E5E4),
    surface = Color(0xFF0E1414),
    onSurface = Color(0xFFE0E5E4),
    surfaceVariant = Color(0xFF3A4544),
    onSurfaceVariant = Color(0xFFBFC9C7),
    outline = Color(0xFF899391),
    outlineVariant = Color(0xFF2B3535),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE0E5E4),
    inverseOnSurface = Color(0xFF2B3231),
    inversePrimary = Color(0xFF006A6A),
    surfaceDim = Color(0xFF0E1414),
    surfaceBright = Color(0xFF333B3B),
    surfaceContainerLowest = Color(0xFF090F0F),
    surfaceContainerLow = Color(0xFF151C1C),
    surfaceContainer = Color(0xFF1A2222),
    surfaceContainerHigh = Color(0xFF232C2C),
    surfaceContainerHighest = Color(0xFF2D3737),
)

// 2. Terracotta Ember — Warm sandstone + burnt sienna + deep teal contrast
val TerracottaEmberLightScheme: ColorScheme = ArchivalTealLightScheme.copy(
    primary = Color(0xFF9C4418),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBCD),
    onPrimaryContainer = Color(0xFF380E00),
    secondary = Color(0xFF75574B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDBD0),
    onSecondaryContainer = Color(0xFF2B160D),
    tertiary = Color(0xFF006A6A),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB4EFEA),
    onTertiaryContainer = Color(0xFF002020),
    inversePrimary = Color(0xFFFFB596),
)

val TerracottaEmberDarkScheme: ColorScheme = ArchivalTealDarkScheme.copy(
    primary = Color(0xFFFFB596),
    onPrimary = Color(0xFF5A1D00),
    primaryContainer = Color(0xFF7C2E05),
    onPrimaryContainer = Color(0xFFFFDBCD),
    secondary = Color(0xFFE5BEB0),
    onSecondary = Color(0xFF422A20),
    secondaryContainer = Color(0xFF5B4035),
    onSecondaryContainer = Color(0xFFFFDBD0),
    tertiary = Color(0xFF67DBCF),
    onTertiary = Color(0xFF003737),
    tertiaryContainer = Color(0xFF005050),
    onTertiaryContainer = Color(0xFFB4EFEA),
    inversePrimary = Color(0xFF9C4418),
)

// 3. Forest Sage — Soft botanical linen + deep sage emerald + warm amber
val ForestSageLightScheme: ColorScheme = ArchivalTealLightScheme.copy(
    primary = Color(0xFF1F6A4A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA8F2CA),
    onPrimaryContainer = Color(0xFF002113),
    secondary = Color(0xFF4D6356),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFE9D8),
    onSecondaryContainer = Color(0xFF0A2016),
    tertiary = Color(0xFF8C5A16),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB7),
    onTertiaryContainer = Color(0xFF2D1700),
    inversePrimary = Color(0xFF83D9AD),
)

val ForestSageDarkScheme: ColorScheme = ArchivalTealDarkScheme.copy(
    primary = Color(0xFF83D9AD),
    onPrimary = Color(0xFF003823),
    primaryContainer = Color(0xFF005235),
    onPrimaryContainer = Color(0xFFA8F2CA),
    secondary = Color(0xFFB4CCBC),
    onSecondary = Color(0xFF20352A),
    secondaryContainer = Color(0xFF364B3F),
    onSecondaryContainer = Color(0xFFCFE9D8),
    tertiary = Color(0xFFFFBA68),
    onTertiary = Color(0xFF4A2A00),
    tertiaryContainer = Color(0xFF6B3E00),
    onTertiaryContainer = Color(0xFFFFDDB7),
    inversePrimary = Color(0xFF1F6A4A),
)

// 4. Cobalt Ink — Editorial crisp paper + architectural cobalt + warm coral
val CobaltInkLightScheme: ColorScheme = ArchivalTealLightScheme.copy(
    primary = Color(0xFF1E539B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF535F70),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD7E3F8),
    onSecondaryContainer = Color(0xFF101C2B),
    tertiary = Color(0xFFA64332),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDAD3),
    onTertiaryContainer = Color(0xFF3E0902),
    inversePrimary = Color(0xFFA7C8FF),
)

val CobaltInkDarkScheme: ColorScheme = ArchivalTealDarkScheme.copy(
    primary = Color(0xFFA7C8FF),
    onPrimary = Color(0xFF003064),
    primaryContainer = Color(0xFF00468D),
    onPrimaryContainer = Color(0xFFD5E3FF),
    secondary = Color(0xFFBBC7DB),
    onSecondary = Color(0xFF253141),
    secondaryContainer = Color(0xFF3B4758),
    onSecondaryContainer = Color(0xFFD7E3F8),
    tertiary = Color(0xFFFFB4A6),
    onTertiary = Color(0xFF621509),
    tertiaryContainer = Color(0xFF852B1D),
    onTertiaryContainer = Color(0xFFFFDAD3),
    inversePrimary = Color(0xFF1E539B),
)

// 5. Midnight Plum — Warm ivory/obsidian + deep plum violet + warm gold accent
val MidnightAmethystLightScheme: ColorScheme = ArchivalTealLightScheme.copy(
    primary = Color(0xFF7B3F8C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFAD8FF),
    onPrimaryContainer = Color(0xFF310042),
    secondary = Color(0xFF66586B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDDCF2),
    onSecondaryContainer = Color(0xFF211626),
    tertiary = Color(0xFF945714),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC0),
    onTertiaryContainer = Color(0xFF301600),
    inversePrimary = Color(0xFFE7B6F5),
)

val MidnightAmethystDarkScheme: ColorScheme = ArchivalTealDarkScheme.copy(
    primary = Color(0xFFE7B6F5),
    onPrimary = Color(0xFF49125A),
    primaryContainer = Color(0xFF612773),
    onPrimaryContainer = Color(0xFFFAD8FF),
    secondary = Color(0xFFD1C0D6),
    onSecondary = Color(0xFF372B3C),
    secondaryContainer = Color(0xFF4E4153),
    onSecondaryContainer = Color(0xFFEDDCF2),
    tertiary = Color(0xFFFFB978),
    onTertiary = Color(0xFF4F2800),
    tertiaryContainer = Color(0xFF723E00),
    onTertiaryContainer = Color(0xFFFFDCC0),
    inversePrimary = Color(0xFF7B3F8C),
)

// 6. Ochre Atelier — Sunlit cream/charcoal + burnished ochre gold + deep ocean teal
val OchreStudioLightScheme: ColorScheme = ArchivalTealLightScheme.copy(
    primary = Color(0xFF8E5B00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDFA6),
    onPrimaryContainer = Color(0xFF2E1A00),
    secondary = Color(0xFF6D5C43),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E0C0),
    onSecondaryContainer = Color(0xFF251A07),
    tertiary = Color(0xFF1A6866),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFB3EEEB),
    onTertiaryContainer = Color(0xFF00201F),
    inversePrimary = Color(0xFFFFC86B),
)

val OchreStudioDarkScheme: ColorScheme = ArchivalTealDarkScheme.copy(
    primary = Color(0xFFFFC86B),
    onPrimary = Color(0xFF4B2E00),
    primaryContainer = Color(0xFF6C4400),
    onPrimaryContainer = Color(0xFFFFDFA6),
    secondary = Color(0xFFD9C4A5),
    onSecondary = Color(0xFF3C2F19),
    secondaryContainer = Color(0xFF54452E),
    onSecondaryContainer = Color(0xFFF6E0C0),
    tertiary = Color(0xFF7BDAD6),
    onTertiary = Color(0xFF003736),
    tertiaryContainer = Color(0xFF00504E),
    onTertiaryContainer = Color(0xFFB3EEEB),
    inversePrimary = Color(0xFF8E5B00),
)

fun colorSchemeFor(palette: AccentPalette, darkTheme: Boolean): ColorScheme = when (palette) {
    AccentPalette.ARCHIVAL_TEAL -> if (darkTheme) ArchivalTealDarkScheme else ArchivalTealLightScheme
    AccentPalette.TERRACOTTA_EMBER -> if (darkTheme) TerracottaEmberDarkScheme else TerracottaEmberLightScheme
    AccentPalette.FOREST_SAGE -> if (darkTheme) ForestSageDarkScheme else ForestSageLightScheme
    AccentPalette.COBALT_INK -> if (darkTheme) CobaltInkDarkScheme else CobaltInkLightScheme
    AccentPalette.MIDNIGHT_AMETHYST -> if (darkTheme) MidnightAmethystDarkScheme else MidnightAmethystLightScheme
    AccentPalette.OCHRE_STUDIO -> if (darkTheme) OchreStudioDarkScheme else OchreStudioLightScheme
}
