package com.example.ui.design

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.UserPreferences
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.state.ClipVaultEvent
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ClipCardDensity
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ColorSource
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.VaultSurfaceStyle
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveTick

/**
 * Interactive Material 3 Expressive Visual Theme Studio Sheet.
 * Provides live frame-by-frame visual previews as users sculpt their seed hue,
 * curated palette, surface atmosphere, card density, and theme polarity.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStudioModalSheet(
    preferences: UserPreferences,
    onEvent: (ClipVaultEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var wheelHue by remember(preferences.customSeedHue) {
        mutableFloatStateOf(preferences.customSeedHue ?: 180f)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = ExpressiveShapes.BottomSheetTop,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("theme_studio_sheet"),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Studio Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.09f))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Atelier Customization",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Visual Theme Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Live Interactive Stage Preview
            LiveThemeStagePreview(preferences = preferences)

            // 1. Theme Polarity
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveSectionHeader(title = "Lighting Mode")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = preferences.themeMode == mode,
                            onClick = {
                                haptics.performExpressiveTick()
                                onEvent(ClipVaultEvent.SetThemeMode(mode))
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "System"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.DARK -> "Dark"
                                    },
                                )
                            },
                            modifier = Modifier.testTag("studio_mode_${mode.name.lowercase()}"),
                        )
                    }
                }
            }

            // 2. Material You Dynamic Toggle
            if (supportsDynamic) {
                val wallpaperActive = preferences.colorSource == ColorSource.WALLPAPER
                ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEvent(ClipVaultEvent.SetDynamicColor(!wallpaperActive)) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(SoftCloverShape())
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dynamic Wallpaper Colors", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Automatically adapt ClipVault's colors to your device wallpaper.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = wallpaperActive,
                            onCheckedChange = { onEvent(ClipVaultEvent.SetDynamicColor(it)) },
                            modifier = Modifier.testTag("studio_dynamic_toggle"),
                        )
                    }
                }
            }

            // 3. Curated Designer Palettes (2-column grid of sculpted cards)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveSectionHeader(title = "Curated Studio Palettes")
                val rows = AccentPalette.entries.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { palette ->
                                val isSelected = preferences.colorSource == ColorSource.CUSTOM_ACCENT &&
                                    preferences.customSeedHue == null &&
                                    preferences.accentPalette == palette
                                CuratedPaletteCard(
                                    palette = palette,
                                    selected = isSelected,
                                    onClick = {
                                        haptics.performExpressiveTick()
                                        onEvent(ClipVaultEvent.SetAccentPalette(palette))
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Interactive 360° Custom Seed Color Wheel
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveSectionHeader(
                    title = "Custom Seed Synthesizer",
                    trailing = if (preferences.customSeedHue != null) {
                        {
                            FilledTonalButton(
                                onClick = {
                                    haptics.performExpressiveTick()
                                    onEvent(ClipVaultEvent.SetCustomSeedHue(null))
                                },
                                shape = ExpressiveShapes.Pill,
                                modifier = Modifier.testTag("studio_reset_seed"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset")
                            }
                        }
                    } else {
                        null
                    },
                )

                ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InteractiveSeedColorWheel(
                            currentHue = wheelHue,
                            isCustomActive = preferences.customSeedHue != null &&
                                preferences.colorSource == ColorSource.CUSTOM_ACCENT,
                            onHueChanged = { hue ->
                                wheelHue = hue
                                onEvent(ClipVaultEvent.SetCustomSeedHue(hue))
                            },
                        )
                        Text(
                            text = "Drag around the chromatic ring to synthesize a complete Light & Dark Material 3 tonal palette in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 5. Surface Atmosphere Picker (2×2 live Canvas previews)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveSectionHeader(title = "Canvas Atmosphere")
                val styleRows = VaultSurfaceStyle.entries.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    styleRows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { style ->
                                val selected = preferences.surfaceStyle == style
                                val borderColor by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                    animationSpec = ExpressiveMotion.effectsSpring(),
                                    label = "surface_style_border",
                                )
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
                                    modifier = Modifier
                                        .weight(1f)
                                        .expressivePressScale()
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            haptics.performExpressiveTick()
                                            onEvent(ClipVaultEvent.SetSurfaceStyle(style))
                                        }
                                        .testTag("studio_surface_${style.key}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SurfaceStylePreviewCanvas(style = style)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = style.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = style.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Card Ergonomics & Density
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveSectionHeader(title = "Card Rhythm & Density")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ClipCardDensity.entries.forEachIndexed { index, density ->
                        SegmentedButton(
                            selected = preferences.cardDensity == density,
                            onClick = {
                                haptics.performExpressiveTick()
                                onEvent(ClipVaultEvent.SetCardDensity(density))
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, ClipCardDensity.entries.size),
                            label = { Text(density.label) },
                            modifier = Modifier.testTag("studio_density_${density.key}"),
                        )
                    }
                }
            }

            // 7. Live Tonal Token Ramp (tap any swatch to copy hex)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpressiveSectionHeader(title = "Active M3 Token Ramp")
                Text(
                    text = "Tap any token swatch to copy its hex code to your clipboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TonalTokenStrip(
                    onCopyHex = { label, hex ->
                        haptics.performExpressiveTick()
                        onEvent(ClipVaultEvent.CopyRawText("Theme Token ($label)", hex))
                    },
                )
            }
        }
    }
}

@Composable
private fun LiveThemeStagePreview(
    preferences: UserPreferences,
) {
    val density = preferences.cardDensity
    val extended = ClipVaultThemeTokens.extendedColors

    Surface(
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_studio_live_stage"),
    ) {
        VaultAmbientBackdrop(
            reducedMotion = preferences.reducedMotionEnabled,
            surfaceStyle = preferences.surfaceStyle,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "LIVE STAGE PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        shape = ExpressiveShapes.Pill,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "${preferences.surfaceStyle.label} · ${density.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Miniature Pinned Clip Card using real ArchivalNotchCardShape & live density
                Surface(
                    shape = ArchivalNotchCardShape(cornerRadius = 22.dp, notchRadius = 5.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = (density.cardPaddingDp - 2).coerceAtLeast(10).dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.1f))
                                    .background(extended.pinAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = extended.pinAccent,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                            Text(
                                text = "Release Checklist · Snippet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = extended.favoriteAccent,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        Text(
                            text = "Every color token, surface halo, and spacing rhythm updates live across ClipVault without reloading.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = density.previewMaxLines.coerceAtMost(3),
                            overflow = TextOverflow.Ellipsis,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Copy",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                            Text(
                                text = "Just now",
                                style = ClipVaultTextStyles.TabularMetricSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CuratedPaletteCard(
    palette: AccentPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "curated_palette_border",
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
        else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .expressivePressScale()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("studio_palette_${palette.key}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Dual-tone sculpted medallion preview
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.08f))
                    .background(palette.swatchLight)
                    .border(1.5.dp, palette.swatchDark, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = palette.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (selected) "Active" else "Preset",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
