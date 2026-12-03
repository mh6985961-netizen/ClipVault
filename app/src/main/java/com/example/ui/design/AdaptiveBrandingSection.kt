package com.example.ui.design

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AppShortcut
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.preferences.UserPreferences
import com.example.domain.branding.DynamicIconDecision
import com.example.domain.branding.DynamicIconInput
import com.example.domain.branding.DynamicIconResolver
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ColorSource
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.performExpressiveTick
import com.example.ui.theme.resolveWallpaperColorSchemeOrNull
import kotlin.math.roundToInt

/**
 * Accent Source selector block (Custom Accent · Wallpaper Colors · Default ClipVault).
 * Communicates non-destructive accent preservation whenever Wallpaper or Default is active.
 */
@Composable
fun AccentSourceSelectorBlock(
    preferences: UserPreferences,
    onSelectColorSource: (ColorSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val supportsWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val savedManualLabel = remember(preferences.customSeedHue, preferences.accentPalette) {
        if (preferences.customSeedHue != null) {
            "Custom ${preferences.customSeedHue.roundToInt()}° hue"
        } else {
            preferences.accentPalette.displayName
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Accent Source", style = MaterialTheme.typography.titleSmall)
            Surface(
                shape = ExpressiveShapes.Pill,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            ) {
                Text(
                    text = preferences.colorSource.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ColorSource.entries.forEachIndexed { index, source ->
                val enabled = source != ColorSource.WALLPAPER || supportsWallpaper
                SegmentedButton(
                    selected = preferences.colorSource == source,
                    enabled = enabled,
                    onClick = {
                        haptics.performExpressiveTick()
                        onSelectColorSource(source)
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = ColorSource.entries.size,
                    ),
                    label = {
                        Text(
                            text = source.shortLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.testTag("color_source_${source.key}"),
                )
            }
        }

        Text(
            text = when (preferences.colorSource) {
                ColorSource.CUSTOM_ACCENT -> "Active manual accent: $savedManualLabel."
                ColorSource.WALLPAPER -> "Your saved custom accent ($savedManualLabel) is paused and preserved if you switch back."
                ColorSource.DEFAULT_THEME -> "Showing ClipVault's original Archival Teal theme. Your saved custom accent ($savedManualLabel) stays preserved."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Dynamic Wallpaper Colors setting block with switch, live Material You tonal swatch preview,
 * and honest Android 12+ compatibility indicator.
 */
@Composable
fun DynamicWallpaperColorsBlock(
    preferences: UserPreferences,
    onToggleWallpaperColors: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val haptics = LocalHapticFeedback.current
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val supportsWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isChecked = preferences.colorSource == ColorSource.WALLPAPER && supportsWallpaper

    val detectedWallpaperScheme: ColorScheme? = remember(configuration, context, effectiveDark) {
        resolveWallpaperColorSchemeOrNull(context, effectiveDark)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = supportsWallpaper) {
                    haptics.performExpressiveTick()
                    onToggleWallpaperColors(!isChecked)
                }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveSettingsRowMedallion(
                icon = Icons.Rounded.Wallpaper,
                isDestructive = false,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Dynamic Wallpaper Colors",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (supportsWallpaper) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f),
                )
                Text(
                    text = "Automatically adapt ClipVault's colors to your device wallpaper.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = isChecked,
                enabled = supportsWallpaper,
                onCheckedChange = {
                    haptics.performExpressiveTick()
                    onToggleWallpaperColors(it)
                },
                modifier = Modifier.testTag("setting_dynamic_wallpaper_colors"),
            )
        }

        // Detected Wallpaper Theme Preview & Android Version Compatibility Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                1.dp,
                if (isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wallpaper_theme_preview_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (detectedWallpaperScheme != null) {
                            "Detected Wallpaper Palette (${if (effectiveDark) "Dark" else "Light"})"
                        } else {
                            "Android Version Compatibility"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = if (supportsWallpaper) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    ) {
                        Text(
                            text = if (supportsWallpaper) "Android ${Build.VERSION.RELEASE} · Ready"
                            else "Android 12+ Required",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = if (supportsWallpaper) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                if (detectedWallpaperScheme != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WallpaperSwatchChip(
                            label = "Primary",
                            color = detectedWallpaperScheme.primary,
                            onColor = detectedWallpaperScheme.onPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        WallpaperSwatchChip(
                            label = "Secondary",
                            color = detectedWallpaperScheme.secondary,
                            onColor = detectedWallpaperScheme.onSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        WallpaperSwatchChip(
                            label = "Tertiary",
                            color = detectedWallpaperScheme.tertiary,
                            onColor = detectedWallpaperScheme.onTertiary,
                            modifier = Modifier.weight(1f),
                        )
                        WallpaperSwatchChip(
                            label = "Surface",
                            color = detectedWallpaperScheme.surfaceContainerHighest,
                            onColor = detectedWallpaperScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = if (isChecked) {
                            "Active via Android Material You. Updates automatically when your system wallpaper or theme changes."
                        } else {
                            "Preview of your current wallpaper's Material You tokens. Turn on above to apply across ClipVault."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "Your device runs Android API ${Build.VERSION.SDK_INT}. Wallpaper dynamic color extraction requires Android 12 (API 31) or later; ClipVault safely falls back to your chosen accent palette.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperSwatchChip(
    label: String,
    color: Color,
    onColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.height(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = onColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Adaptive App Icon control block:
 * - Enable/disable automatic launcher icon synchronization
 * - Live Light, Dark, and Monochrome Themed icon previews
 * - Current launcher icon status + honest custom-hue / launcher-refresh notices
 */
@Composable
fun AdaptiveAppIconSectionBlock(
    preferences: UserPreferences,
    onToggleIconSync: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val decision: DynamicIconDecision = remember(
        preferences.themeMode,
        systemDark,
        preferences.colorSource,
        preferences.accentPalette,
        preferences.customSeedHue,
        preferences.adaptiveIconSyncEnabled,
    ) {
        DynamicIconResolver.resolve(
            DynamicIconInput(
                themeMode = preferences.themeMode,
                isSystemDark = systemDark,
                colorSource = preferences.colorSource,
                accentPalette = preferences.accentPalette,
                customSeedHue = preferences.customSeedHue,
                adaptiveIconSyncEnabled = preferences.adaptiveIconSyncEnabled,
                sdkInt = Build.VERSION.SDK_INT,
            ),
        )
    }

    val lightPreviewDrawable = remember(decision.previewLightPalette) {
        previewDrawableForPalette(decision.previewLightPalette)
    }
    val darkPreviewDrawable = remember(decision.previewDarkPalette) {
        darkPreviewDrawableForPalette(decision.previewDarkPalette)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header Switch Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    haptics.performExpressiveTick()
                    onToggleIconSync(!preferences.adaptiveIconSyncEnabled)
                }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveSettingsRowMedallion(
                icon = Icons.Rounded.AppShortcut,
                isDestructive = false,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Adaptive App Icon",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Sync home screen icon with Light/Dark appearance and active accent",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = preferences.adaptiveIconSyncEnabled,
                onCheckedChange = {
                    haptics.performExpressiveTick()
                    onToggleIconSync(it)
                },
                modifier = Modifier.testTag("setting_adaptive_icon_sync"),
            )
        }

        // 3-Column Adaptive Icon Preview Gallery: Light · Dark · Monochrome Themed
        val galleryAlpha by animateFloatAsState(
            targetValue = if (preferences.adaptiveIconSyncEnabled) 1f else 0.72f,
            animationSpec = ExpressiveMotion.effectsSpring(),
            label = "icon_gallery_alpha",
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = galleryAlpha }
                .testTag("adaptive_icon_preview_gallery"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val previewContext = LocalContext.current
            val lightPreviewRequest = remember(previewContext, lightPreviewDrawable) {
                ImageRequest.Builder(previewContext)
                    .data(lightPreviewDrawable)
                    .size(240, 240)
                    .precision(Precision.INEXACT)
                    .crossfade(false)
                    .build()
            }
            val darkPreviewRequest = remember(previewContext, darkPreviewDrawable) {
                ImageRequest.Builder(previewContext)
                    .data(darkPreviewDrawable)
                    .size(240, 240)
                    .precision(Precision.INEXACT)
                    .crossfade(false)
                    .build()
            }

            // 1. Light Icon Preview
            IconPreviewTile(
                title = "Light Icon",
                subtitle = decision.previewLightPalette?.displayName ?: "Signature",
                isActive = !effectiveDark,
                activeBadge = "Active",
                modifier = Modifier.weight(1f),
            ) {
                AsyncImage(
                    model = lightPreviewRequest,
                    contentDescription = "ClipVault Light Adaptive App Icon Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // 2. Dark Icon Preview
            IconPreviewTile(
                title = "Dark Icon",
                subtitle = decision.previewDarkPalette?.displayName ?: "Graphite",
                isActive = effectiveDark,
                activeBadge = "Active",
                modifier = Modifier.weight(1f),
            ) {
                AsyncImage(
                    model = darkPreviewRequest,
                    contentDescription = "ClipVault Dark Adaptive App Icon Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // 3. Themed Monochrome Icon Preview (Android 13+ Material You)
            IconPreviewTile(
                title = "Monochrome",
                subtitle = if (decision.supportsMonochromeThemedIcon) "Themed" else "Android 13+",
                isActive = preferences.colorSource == ColorSource.WALLPAPER && decision.supportsMonochromeThemedIcon,
                activeBadge = "You",
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                        contentDescription = "ClipVault Monochrome Themed Icon Preview",
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                        modifier = Modifier.fillMaxSize(0.92f),
                    )
                }
            }
        }

        // Current Launcher Icon Status Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("launcher_icon_status_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = decision.statusTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    ) {
                        Text(
                            text = if (preferences.adaptiveIconSyncEnabled) "Synced" else "Default",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }

                Text(
                    text = decision.statusSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (decision.limitationNote != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(15.dp),
                            )
                            Text(
                                text = decision.limitationNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Text(
                    text = "Note: Some Android launchers may take a few seconds to refresh home screen and app drawer icons after switching.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun IconPreviewTile(
    title: String,
    subtitle: String,
    isActive: Boolean,
    activeBadge: String,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit,
) {
    val borderColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "icon_preview_border",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                iconContent()
            }

            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            Surface(
                shape = ExpressiveShapes.Pill,
                color = if (isActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Text(
                    text = if (isActive) activeBadge else subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@DrawableRes
private fun previewDrawableForPalette(palette: AccentPalette?): Int = when (palette) {
    null -> R.drawable.ic_preview_light_ref
    AccentPalette.ARCHIVAL_TEAL -> R.drawable.ic_preview_teal
    AccentPalette.TERRACOTTA_EMBER -> R.drawable.ic_preview_terracotta
    AccentPalette.FOREST_SAGE -> R.drawable.ic_preview_sage
    AccentPalette.COBALT_INK -> R.drawable.ic_preview_cobalt
    AccentPalette.MIDNIGHT_AMETHYST -> R.drawable.ic_preview_plum
    AccentPalette.OCHRE_STUDIO -> R.drawable.ic_preview_ochre
}

@DrawableRes
private fun darkPreviewDrawableForPalette(palette: AccentPalette?): Int = when (palette) {
    null -> R.drawable.ic_preview_dark_ref
    AccentPalette.ARCHIVAL_TEAL -> R.drawable.ic_brand_dark_teal_fg
    AccentPalette.TERRACOTTA_EMBER -> R.drawable.ic_brand_dark_terracotta_fg
    AccentPalette.FOREST_SAGE -> R.drawable.ic_brand_dark_sage_fg
    AccentPalette.COBALT_INK -> R.drawable.ic_brand_dark_cobalt_fg
    AccentPalette.MIDNIGHT_AMETHYST -> R.drawable.ic_brand_dark_plum_fg
    AccentPalette.OCHRE_STUDIO -> R.drawable.ic_brand_dark_ochre_fg
}
