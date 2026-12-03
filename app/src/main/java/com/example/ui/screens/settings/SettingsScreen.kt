package com.example.ui.screens.settings

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MotionPhotosOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.security.BiometricAvailability
import com.example.data.security.BiometricLockHelper
import com.example.domain.model.AutoDeletePolicy
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.DuplicatePolicy
import com.example.domain.model.SensitivePolicy
import com.example.domain.tools.AutoRoutingEngine
import com.example.ui.components.ExpressiveMetricTile
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.components.formatByteSize
import com.example.ui.design.AccentSourceSelectorBlock
import com.example.ui.design.AdaptiveAppIconSectionBlock
import com.example.ui.design.DynamicWallpaperColorsBlock
import com.example.ui.design.ExpressiveHeaderCircleButton
import com.example.ui.design.ExpressiveOptionBottomSheet
import com.example.ui.design.ExpressiveScreenHeader
import com.example.ui.design.ExpressiveSettingsRowMedallion
import com.example.ui.design.ScallopedMedallionShape
import com.example.ui.design.SettingsVaultIdentityHeroCard
import com.example.ui.design.ThemeStudioModalSheet
import com.example.ui.design.VaultStorageCompositionBar
import com.example.ui.motion.SpringPhysicsLabModalSheet
import com.example.ui.screens.tools.AutoRoutingRulesModalSheet
import com.example.ui.state.ClipVaultEvent
import com.example.ui.state.ClipVaultUiState
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ColorSource
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.ThemeMode
import androidx.compose.material.icons.rounded.BubbleChart
import com.example.data.quickbubble.QuickBubbleRuntimeState
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.ui.quickbubble.QuickBubbleCustomizeSectionsSheet
import com.example.ui.quickbubble.QuickBubbleSettingsActions
import com.example.ui.quickbubble.QuickBubbleSettingsInlineContent
import com.example.ui.quickbubble.QuickBubbleSettingsModalSheet
import com.example.ui.theme.expressivePressScale
import com.example.ui.theme.performExpressiveTick
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: ClipVaultUiState,
    onEvent: (ClipVaultEvent) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    autoRoutingEngine: AutoRoutingEngine = remember { AutoRoutingEngine() },
    quickBubblePreferences: QuickBubblePreferences = QuickBubblePreferences(),
    quickBubbleRuntimeState: QuickBubbleRuntimeState = QuickBubbleRuntimeState(),
    hasOverlayPermission: Boolean = false,
    hasNotificationPermission: Boolean = true,
    quickBubbleActions: QuickBubbleSettingsActions? = null,
    initialOpenQuickBubbleSheet: Boolean = false,
    onConsumedOpenQuickBubbleSheet: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = uiState.preferences
    val biometricAvailability = remember(context) { BiometricLockHelper.checkAvailability(context) }

    var showDuplicateSheet by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showDefaultCollectionSheet by remember { mutableStateOf(false) }
    var showSensitivePolicySheet by remember { mutableStateOf(false) }
    var showAutoDeleteSheet by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showThemeStudioSheet by remember { mutableStateOf(false) }
    var showAutoRoutingSheet by remember { mutableStateOf(false) }
    var showSpringLabSheet by remember { mutableStateOf(false) }
    var showQuickBubbleCustomizeSheet by remember { mutableStateOf(false) }
    var showQuickBubbleControlsSheet by remember(initialOpenQuickBubbleSheet) {
        mutableStateOf(initialOpenQuickBubbleSheet)
    }
    if (initialOpenQuickBubbleSheet) {
        onConsumedOpenQuickBubbleSheet()
    }
    var sliderHistoryLimit by remember(prefs.maxHistoryItems) {
        mutableFloatStateOf(prefs.maxHistoryItems.toFloat())
    }

    val activePaletteLabel = remember(prefs.colorSource, prefs.customSeedHue, prefs.accentPalette) {
        when (prefs.colorSource) {
            ColorSource.WALLPAPER -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Wallpaper Colors" else prefs.accentPalette.displayName
            ColorSource.DEFAULT_THEME -> "Default ClipVault"
            ColorSource.CUSTOM_ACCENT -> if (prefs.customSeedHue != null) "Custom ${prefs.customSeedHue.roundToInt()}°" else prefs.accentPalette.displayName
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .statusBarsPadding()
                .testTag("settings_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Calm Editorial Header
            item(key = "settings_header", contentType = "settings_header") {
                ExpressiveScreenHeader(
                    title = stringResource(R.string.nav_settings),
                    subtitle = "Appearance, privacy & local vault preferences",
                    trailing = {
                        ExpressiveHeaderCircleButton(
                            icon = Icons.Rounded.AutoAwesome,
                            contentDescription = "Open Visual Theme Studio",
                            highlighted = true,
                            onClick = {
                                haptics.performExpressiveTick()
                                showThemeStudioSheet = true
                            },
                            testTag = "settings_header_theme_button",
                        )
                    },
                )
            }

            // 2. Developer Information Tile (First item on Settings page)
            item(key = "settings_developer_info", contentType = "settings_hero") {
                DeveloperInformationCard(
                    onCopyWebsiteLink = {
                        onEvent(ClipVaultEvent.CopyRawText("Developer Website", "https://mahim.qzz.io"))
                    },
                )
            }

            // 2B. QUICK BUBBLE (System-Wide Floating Clipboard Workspace)
            if (quickBubbleActions != null) {
                item(key = "section_quick_bubble", contentType = "settings_group") {
                    SettingsGroupCard(title = "Quick Bubble", icon = Icons.Rounded.BubbleChart) {
                        QuickBubbleSettingsInlineContent(
                            bubblePrefs = quickBubblePreferences,
                            runtimeState = quickBubbleRuntimeState,
                            hasOverlayPermission = hasOverlayPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            actions = quickBubbleActions,
                            onOpenCustomizeSections = { showQuickBubbleCustomizeSheet = true },
                            onOpenAdvancedSettings = { showQuickBubbleControlsSheet = true },
                        )
                    }
                }
            }

            // 3. GENERAL
            item(key = "section_general", contentType = "settings_group") {
                SettingsGroupCard(title = "General", icon = Icons.Rounded.Tune) {
                    SettingsSwitchRow(
                        title = "Automatic Foreground Capture",
                        subtitle = "Capture new clipboard entries whenever ClipVault is open",
                        icon = Icons.Rounded.ContentPasteGo,
                        checked = prefs.autoCaptureEnabled,
                        onCheckedChange = { onEvent(ClipVaultEvent.SetAutoCapture(it)) },
                        testTag = "setting_auto_capture",
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Duplicate Handling",
                        subtitle = prefs.duplicatePolicy.label,
                        icon = Icons.Rounded.FilterNone,
                        onClick = { showDuplicateSheet = true },
                        testTag = "setting_duplicate_policy",
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Default Sorting",
                        subtitle = prefs.defaultSortOrder.label,
                        icon = Icons.AutoMirrored.Rounded.Sort,
                        onClick = { showSortSheet = true },
                        testTag = "setting_default_sort",
                    )
                    SettingsRowDivider()
                    val defaultColName = uiState.collections
                        .firstOrNull { it.id == prefs.defaultCollectionId }
                        ?.name ?: "None (Unassigned)"
                    SettingsActionRow(
                        title = "Default Collection",
                        subtitle = defaultColName,
                        icon = Icons.Outlined.Folder,
                        onClick = { showDefaultCollectionSheet = true },
                        testTag = "setting_default_collection",
                    )
                    SettingsRowDivider()
                    val enabledRuleCount = uiState.routingRules.count { it.enabled }
                    SettingsActionRow(
                        title = "Smart Auto-Routing Rules",
                        subtitle = if (enabledRuleCount == 0) "Auto-sort clips by domain, type, keyword, or regex"
                        else "$enabledRuleCount active ${if (enabledRuleCount == 1) "rule" else "rules"}",
                        icon = Icons.AutoMirrored.Rounded.AltRoute,
                        onClick = { showAutoRoutingSheet = true },
                        testTag = "setting_auto_routing_rules",
                    )
                    SettingsRowDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("History Limit", style = MaterialTheme.typography.titleSmall)
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    text = "${sliderHistoryLimit.roundToInt()} clips",
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Text(
                            text = "Pinned and favorited clips are always preserved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = sliderHistoryLimit,
                            onValueChange = { sliderHistoryLimit = it },
                            onValueChangeFinished = {
                                val snapped = (sliderHistoryLimit / 50f).roundToInt() * 50
                                onEvent(ClipVaultEvent.SetMaxHistoryItems(snapped.coerceIn(50, 2000)))
                            },
                            valueRange = 50f..2000f,
                            steps = 38,
                        )
                    }
                    SettingsRowDivider()
                    SettingsVaultIdentityHeroCard(
                        stats = uiState.storageStats,
                        maxHistoryItems = prefs.maxHistoryItems,
                        appLockEnabled = prefs.appLockEnabled,
                        autoCaptureEnabled = prefs.autoCaptureEnabled,
                        activeThemeLabel = activePaletteLabel,
                        reducedMotion = prefs.reducedMotionEnabled,
                        onOpenThemeStudio = {
                            haptics.performExpressiveTick()
                            showThemeStudioSheet = true
                        },
                        onExportBackup = onExportBackup,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
                    )
                }
            }

            // 4. APPEARANCE & PERSONALIZATION
            item(key = "section_appearance", contentType = "settings_group") {
                SettingsGroupCard(title = "Appearance & Personalization", icon = Icons.Rounded.Palette) {
                    val studioMedallionShape = remember {
                        ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.09f)
                    }
                    // Featured Visual Theme Studio Showcase Row
                    Surface(
                        onClick = {
                            haptics.performExpressiveTick()
                            showThemeStudioSheet = true
                        },
                        shape = ExpressiveShapes.ClipCard,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)
                            .expressivePressScale(pressedScale = 0.985f)
                            .testTag("setting_open_theme_studio"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(studioMedallionShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Visual Theme Studio",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "$activePaletteLabel · ${prefs.surfaceStyle.label} · ${prefs.cardDensity.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Open Theme Studio",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    // 4A. Theme Mode (Light / Dark / Follow System)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Theme Mode", style = MaterialTheme.typography.titleSmall)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = prefs.themeMode == mode,
                                    onClick = {
                                        haptics.performExpressiveTick()
                                        onEvent(ClipVaultEvent.SetThemeMode(mode))
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ThemeMode.entries.size,
                                    ),
                                    label = {
                                        Text(
                                            when (mode) {
                                                ThemeMode.SYSTEM -> "Follow System"
                                                ThemeMode.LIGHT -> "Light"
                                                ThemeMode.DARK -> "Dark"
                                            },
                                            maxLines = 1,
                                        )
                                    },
                                    modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    SettingsRowDivider()

                    // 4B. Accent Source (Custom Accent / Wallpaper Colors / Default ClipVault)
                    AccentSourceSelectorBlock(
                        preferences = prefs,
                        onSelectColorSource = { source ->
                            onEvent(ClipVaultEvent.SetColorSource(source))
                        },
                    )

                    SettingsRowDivider()

                    // 4C. Custom Accent Swatches & Studio Hue Picker (preserved non-destructively when paused)
                    val isCustomAccentActive = prefs.colorSource == ColorSource.CUSTOM_ACCENT
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Custom Accent", style = MaterialTheme.typography.titleSmall)
                            TextButton(
                                onClick = {
                                    haptics.performExpressiveTick()
                                    showThemeStudioSheet = true
                                },
                                modifier = Modifier.testTag("setting_custom_hue_wheel_link"),
                            ) {
                                Text(
                                    text = if (prefs.customSeedHue != null) "Hue ${prefs.customSeedHue.roundToInt()}°" else "360° Wheel",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }

                        if (!isCustomAccentActive) {
                            Text(
                                text = "Temporarily paused while ${prefs.colorSource.label} is active. Tap any swatch below to switch back to Custom Accent.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AccentPalette.entries.forEach { palette ->
                                val isSavedPreset = prefs.accentPalette == palette && prefs.customSeedHue == null
                                val selected = isCustomAccentActive && isSavedPreset
                                val pillBg by animateColorAsState(
                                    targetValue = when {
                                        selected -> MaterialTheme.colorScheme.primaryContainer
                                        isSavedPreset -> MaterialTheme.colorScheme.surfaceContainerHighest
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    animationSpec = ExpressiveMotion.effectsSpring(),
                                    label = "palette_pill_bg",
                                )
                                val pillFg by animateColorAsState(
                                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = ExpressiveMotion.effectsSpring(),
                                    label = "palette_pill_fg",
                                )
                                Surface(
                                    onClick = {
                                        haptics.performExpressiveTick()
                                        onEvent(ClipVaultEvent.SetAccentPalette(palette))
                                    },
                                    shape = ExpressiveShapes.Pill,
                                    color = pillBg,
                                    border = if (isSavedPreset && !selected) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .expressivePressScale(pressedScale = 0.95f)
                                        .testTag("accent_${palette.key}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isCustomAccentActive) palette.swatchLight
                                                    else palette.swatchLight.copy(alpha = 0.65f),
                                                )
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant,
                                                    CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(11.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = palette.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = pillFg,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SettingsRowDivider()

                    // 4D. Dynamic Wallpaper Colors (Toggle + Detected Preview + Android Compatibility)
                    DynamicWallpaperColorsBlock(
                        preferences = prefs,
                        onToggleWallpaperColors = { enabled ->
                            onEvent(ClipVaultEvent.SetDynamicColor(enabled))
                        },
                    )

                    SettingsRowDivider()

                    // 4E. Adaptive App Icon (Sync Toggle + Light/Dark/Monochrome Previews + Status)
                    AdaptiveAppIconSectionBlock(
                        preferences = prefs,
                        onToggleIconSync = { enabled ->
                            onEvent(ClipVaultEvent.SetAdaptiveIconSync(enabled))
                        },
                    )

                    SettingsRowDivider()

                    SettingsSwitchRow(
                        title = "Reduced Motion",
                        subtitle = "Prefer subtler transitions across screens",
                        icon = Icons.Rounded.MotionPhotosOff,
                        checked = prefs.reducedMotionEnabled,
                        onCheckedChange = { onEvent(ClipVaultEvent.SetReducedMotion(it)) },
                        testTag = "setting_reduced_motion",
                    )

                    SettingsRowDivider()

                    SettingsActionRow(
                        title = "Spring Physics Lab",
                        subtitle = "Inspect harmonic curves & test 2D magnetic spring physics",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = {
                            haptics.performExpressiveTick()
                            showSpringLabSheet = true
                        },
                        testTag = "setting_spring_physics_lab",
                    )
                }
            }

            // 5. PRIVACY & SECURITY
            item(key = "section_privacy", contentType = "settings_group") {
                SettingsGroupCard(title = "Privacy & Security", icon = Icons.Rounded.PrivacyTip) {
                    val canUseBiometric = biometricAvailability == BiometricAvailability.AVAILABLE
                    SettingsSwitchRow(
                        title = "Biometric / Device App Lock",
                        subtitle = when (biometricAvailability) {
                            BiometricAvailability.AVAILABLE -> "Require fingerprint, face, or device PIN when reopening ClipVault"
                            BiometricAvailability.NOT_ENROLLED -> "Enroll a screen lock or biometric in Android Settings to enable"
                            BiometricAvailability.UNAVAILABLE -> "Not supported on this device"
                        },
                        icon = Icons.Rounded.Fingerprint,
                        checked = prefs.appLockEnabled && canUseBiometric,
                        enabled = canUseBiometric,
                        onCheckedChange = { onEvent(ClipVaultEvent.SetAppLockEnabled(it)) },
                        testTag = "setting_app_lock",
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Sensitive Content Handling",
                        subtitle = prefs.sensitivePolicy.label,
                        icon = Icons.Rounded.Shield,
                        onClick = { showSensitivePolicySheet = true },
                        testTag = "setting_sensitive_policy",
                    )
                    SettingsRowDivider()
                    SettingsSwitchRow(
                        title = "Mask Sensitive Previews",
                        subtitle = "Redact passwords, OTPs, keys, and card numbers until revealed",
                        icon = Icons.Rounded.VisibilityOff,
                        checked = prefs.maskSensitivePreviews,
                        onCheckedChange = { onEvent(ClipVaultEvent.SetMaskSensitivePreviews(it)) },
                        testTag = "setting_mask_sensitive",
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Automatic Deletion",
                        subtitle = prefs.autoDeletePolicy.label,
                        icon = Icons.Rounded.AutoDelete,
                        onClick = { showAutoDeleteSheet = true },
                        testTag = "setting_auto_delete",
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Clear Clipboard History",
                        subtitle = "Delete unpinned clips or wipe the entire vault",
                        icon = Icons.Outlined.DeleteForever,
                        isDestructive = true,
                        onClick = { showClearHistoryDialog = true },
                        testTag = "setting_clear_history",
                    )
                }
            }

            // 6. STORAGE & BACKUP
            item(key = "section_storage", contentType = "settings_group") {
                SettingsGroupCard(title = "Storage & Local Backup", icon = Icons.Rounded.Storage) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ExpressiveMetricTile(
                                value = uiState.storageStats.totalClips.toString(),
                                label = "Total Clips",
                                icon = Icons.Rounded.Inventory2,
                                modifier = Modifier.weight(1f),
                            )
                            ExpressiveMetricTile(
                                value = formatByteSize(uiState.storageStats.estimatedBytes),
                                label = "Local Data",
                                icon = Icons.Rounded.Storage,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        VaultStorageCompositionBar(clips = uiState.clips)

                        Text(
                            text = "${uiState.storageStats.totalCollections} collections · ${uiState.storageStats.pinnedClips} pinned · ${uiState.storageStats.favoriteClips} favorites",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onExportBackup,
                                shape = ExpressiveShapes.Pill,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setting_export_backup"),
                            ) {
                                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export JSON")
                            }
                            FilledTonalButton(
                                onClick = onImportBackup,
                                shape = ExpressiveShapes.Pill,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setting_import_backup"),
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Import JSON")
                            }
                        }
                    }
                }
            }

            // 7. ABOUT
            item(key = "section_about", contentType = "settings_group") {
                SettingsGroupCard(title = "About ClipVault", icon = Icons.Outlined.Info) {
                    SettingsActionRow(
                        title = "App Version",
                        subtitle = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Material 3 Expressive",
                        icon = Icons.Outlined.Info,
                        showChevron = false,
                        onClick = { },
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Privacy & Platform Architecture",
                        subtitle = "100% offline Room storage · Android 10+ foreground clipboard policy",
                        icon = Icons.Outlined.Policy,
                        onClick = { showPrivacyDialog = true },
                        testTag = "setting_privacy_policy",
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Open-Source Licenses",
                        subtitle = "Jetpack Compose, Room, DataStore, Coil, Moshi, ZXing, Biometric",
                        icon = Icons.Outlined.Description,
                        onClick = { showLicensesDialog = true },
                        testTag = "setting_licenses",
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Replay Welcome Tour",
                        subtitle = "Revisit ClipVault's interactive onboarding and quick styling",
                        icon = Icons.Rounded.PlayCircleOutline,
                        onClick = { onEvent(ClipVaultEvent.ReplayOnboarding) },
                        testTag = "setting_replay_onboarding",
                    )
                    SettingsRowDivider()
                    SettingsActionRow(
                        title = "Copy Diagnostic Info for Feedback",
                        subtitle = "Copies app version & Android SDK version only (never clipboard data)",
                        icon = Icons.Outlined.Feedback,
                        onClick = {
                            val diagnostics = "ClipVault v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android API ${Build.VERSION.SDK_INT}"
                            onEvent(ClipVaultEvent.CopyRawText("ClipVault Diagnostics", diagnostics))
                        },
                        testTag = "setting_feedback",
                    )
                }
            }
        }
    }

    if (showThemeStudioSheet) {
        ThemeStudioModalSheet(
            preferences = prefs,
            onEvent = onEvent,
            onDismiss = { showThemeStudioSheet = false },
        )
    }

    if (showAutoRoutingSheet) {
        AutoRoutingRulesModalSheet(
            rules = uiState.routingRules,
            collections = uiState.collections,
            autoRoutingEngine = autoRoutingEngine,
            onEvent = onEvent,
            onDismiss = { showAutoRoutingSheet = false },
        )
    }

    if (showQuickBubbleCustomizeSheet && quickBubbleActions != null) {
        QuickBubbleCustomizeSectionsSheet(
            preferences = quickBubblePreferences,
            onUpdateOrder = quickBubbleActions.onSetSectionOrder,
            onUpdateEnabled = quickBubbleActions.onSetEnabledSections,
            onSelectDefaultSection = quickBubbleActions.onSetDefaultSection,
            onRestoreDefaults = quickBubbleActions.onRestoreDefaultSections,
            onDismiss = { showQuickBubbleCustomizeSheet = false },
        )
    }

    if (showQuickBubbleControlsSheet && quickBubbleActions != null) {
        QuickBubbleSettingsModalSheet(
            bubblePrefs = quickBubblePreferences,
            hasOverlayPermission = hasOverlayPermission,
            actions = quickBubbleActions,
            onOpenCustomizeSections = { showQuickBubbleCustomizeSheet = true },
            onDismiss = { showQuickBubbleControlsSheet = false },
        )
    }

    // Tactile Material 3 Expressive Modal Bottom Sheets
    if (showDuplicateSheet) {
        ExpressiveOptionBottomSheet(
            title = "Duplicate Handling",
            subtitle = "Choose how ClipVault handles text already saved in your vault",
            options = DuplicatePolicy.entries,
            selected = prefs.duplicatePolicy,
            labelOf = { it.label },
            descriptionOf = { it.description },
            onSelect = { onEvent(ClipVaultEvent.SetDuplicatePolicy(it)) },
            onDismiss = { showDuplicateSheet = false },
        )
    }

    if (showSortSheet) {
        ExpressiveOptionBottomSheet(
            title = "Default Sort Order",
            subtitle = "Applied automatically when browsing your main Vault feed",
            options = ClipSortOrder.entries,
            selected = prefs.defaultSortOrder,
            labelOf = { it.label },
            descriptionOf = { null },
            onSelect = { onEvent(ClipVaultEvent.SetDefaultSortOrder(it)) },
            onDismiss = { showSortSheet = false },
        )
    }

    if (showDefaultCollectionSheet) {
        val options: List<Long?> = listOf(null) + uiState.collections.map { it.id }
        ExpressiveOptionBottomSheet(
            title = "Default Collection",
            subtitle = "Automatically file newly captured clips into a chosen folder",
            options = options,
            selected = prefs.defaultCollectionId,
            labelOf = { id ->
                if (id == null) "None (Unassigned)"
                else uiState.collections.firstOrNull { it.id == id }?.name ?: "Collection"
            },
            descriptionOf = { id ->
                if (id == null) "Keep new clips in your main feed without folder assignment"
                else {
                    val col = uiState.collections.firstOrNull { it.id == id }
                    col?.let { "${it.clipCount} ${if (it.clipCount == 1) "clip" else "clips"} currently inside" }
                }
            },
            onSelect = { onEvent(ClipVaultEvent.SetDefaultCollection(it)) },
            onDismiss = { showDefaultCollectionSheet = false },
        )
    }

    if (showSensitivePolicySheet) {
        ExpressiveOptionBottomSheet(
            title = "Sensitive Content Protection",
            subtitle = "Detect passwords, API keys, tokens, OTPs, and card numbers locally",
            options = SensitivePolicy.entries,
            selected = prefs.sensitivePolicy,
            labelOf = { it.label },
            descriptionOf = { it.description },
            onSelect = { onEvent(ClipVaultEvent.SetSensitivePolicy(it)) },
            onDismiss = { showSensitivePolicySheet = false },
        )
    }

    if (showAutoDeleteSheet) {
        ExpressiveOptionBottomSheet(
            title = "Automatic History Cleanup",
            subtitle = "Pinned and favorited clips are never removed automatically",
            options = AutoDeletePolicy.entries,
            selected = prefs.autoDeletePolicy,
            labelOf = { it.label },
            descriptionOf = {
                if (it == AutoDeletePolicy.NEVER) "Keep all clips until manually deleted or history limit is reached"
                else "Remove unpinned & non-favorited clips older than ${it.label.lowercase()}"
            },
            onSelect = { onEvent(ClipVaultEvent.SetAutoDeletePolicy(it)) },
            onDismiss = { showAutoDeleteSheet = false },
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            shape = ExpressiveShapes.HeroBanner,
            title = { Text("Clear Clipboard History") },
            text = {
                Text("Choose whether to keep your pinned clips or erase every clip stored in ClipVault.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEvent(ClipVaultEvent.ClearHistory(includePinned = true))
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = ExpressiveShapes.Pill,
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showClearHistoryDialog = false }) {
                        Text("Cancel")
                    }
                    OutlinedButton(
                        onClick = {
                            onEvent(ClipVaultEvent.ClearHistory(includePinned = false))
                            showClearHistoryDialog = false
                        },
                        shape = ExpressiveShapes.Pill,
                    ) {
                        Text("Keep Pinned")
                    }
                }
            },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            shape = ExpressiveShapes.HeroBanner,
            title = { Text("Privacy & Platform Policy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.privacy_policy_summary))
                    Text(stringResource(R.string.platform_clipboard_notice))
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyDialog = false },
                    shape = ExpressiveShapes.Pill,
                ) {
                    Text("Close")
                }
            },
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            shape = ExpressiveShapes.HeroBanner,
            title = { Text("Open-Source Licenses") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• AndroidX Jetpack Compose & Material 3 — Apache 2.0")
                    Text("• AndroidX Room, DataStore & Biometric — Apache 2.0")
                    Text("• Coil Image Loading — Apache 2.0")
                    Text("• Square Moshi JSON — Apache 2.0")
                    Text("• ZXing Core QR Engine — Apache 2.0")
                    Text("• Google Fonts (Space Grotesk, Plus Jakarta Sans, JetBrains Mono) — SIL OFL 1.1")
                }
            },
            confirmButton = {
                Button(
                    onClick = { showLicensesDialog = false },
                    shape = ExpressiveShapes.Pill,
                ) {
                    Text("Close")
                }
            },
        )
    }

    if (showSpringLabSheet) {
        SpringPhysicsLabModalSheet(
            onDismiss = { showSpringLabSheet = false },
        )
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ExpressiveSettingsRowMedallion(
            icon = icon,
            accentColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    icon: ImageVector,
    isDestructive: Boolean = false,
    showChevron: Boolean = true,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ExpressiveSettingsRowMedallion(
            icon = icon,
            isDestructive = isDestructive,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isDestructive) MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
