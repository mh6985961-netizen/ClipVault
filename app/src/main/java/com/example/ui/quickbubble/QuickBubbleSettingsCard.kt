package com.example.ui.quickbubble

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.quickbubble.QuickBubbleRuntimeState
import com.example.domain.quickbubble.QuickBubbleAnimationIntensity
import com.example.domain.quickbubble.QuickBubbleEdge
import com.example.domain.quickbubble.QuickBubblePanelSize
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.domain.quickbubble.QuickBubbleSection
import com.example.domain.quickbubble.QuickBubbleSize
import com.example.domain.quickbubble.QuickBubbleStartBehavior
import com.example.ui.design.ExpressiveSettingsRowMedallion
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveTick
import kotlin.math.roundToInt

/**
 * Callbacks bridging the Quick Bubble Settings UI cleanly to `ClipVaultViewModel` + Android permission launchers.
 */
data class QuickBubbleSettingsActions(
    val onToggleEnabled: (Boolean) -> Unit,
    val onRequestOverlayPermission: () -> Unit,
    val onRequestAccessibilityPermission: () -> Unit,
    val onRequestNotificationPermission: () -> Unit,
    val onLaunchExpandedPreview: () -> Unit,
    val onTogglePaused: (Boolean) -> Unit,
    val onSetStartBehavior: (QuickBubbleStartBehavior) -> Unit,
    val onSetDefaultSection: (QuickBubbleSection) -> Unit,
    val onSetSectionOrder: (List<QuickBubbleSection>) -> Unit,
    val onSetEnabledSections: (Set<QuickBubbleSection>) -> Unit,
    val onRestoreDefaultSections: () -> Unit,
    val onSetBubbleSize: (QuickBubbleSize) -> Unit,
    val onSetPanelSize: (QuickBubblePanelSize) -> Unit,
    val onSetPanelOpacity: (Float) -> Unit,
    val onSetAnimationIntensity: (QuickBubbleAnimationIntensity) -> Unit,
    val onSetShowTimestamps: (Boolean) -> Unit,
    val onSetRememberPosition: (Boolean) -> Unit,
    val onSetDockedEdge: (QuickBubbleEdge) -> Unit,
    val onResetPosition: () -> Unit,
    val onSetLongPressDurationMs: (Long) -> Unit,
    val onSetHapticsEnabled: (Boolean) -> Unit,
    val onSetAutoHideAfterCopy: (Boolean) -> Unit,
    val onSetAutoHideIdleSeconds: (Int) -> Unit,
    val onSetHideWhileInClipVault: (Boolean) -> Unit,
)

/**
 * Embedded Quick Bubble Settings section placed directly inside `SettingsScreen`.
 * Every control is live and connected to DataStore + `QuickBubbleOverlayService`.
 */
@Composable
fun QuickBubbleSettingsInlineContent(
    bubblePrefs: QuickBubblePreferences,
    runtimeState: QuickBubbleRuntimeState,
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    actions: QuickBubbleSettingsActions,
    onOpenCustomizeSections: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var showOverlayRationaleDialog by remember { mutableStateOf(false) }
    var showAccessibilityRationaleDialog by remember { mutableStateOf(false) }
    val quickPasteEnabled = runtimeState.isQuickPasteAccessibilityEnabled

    Column(modifier = Modifier.fillMaxWidth()) {
        // Master Enable Switch Row
        val featureEnabled = bubblePrefs.isFeatureEnabled
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    haptics.performExpressiveTick()
                    if (!featureEnabled && !hasOverlayPermission) {
                        showOverlayRationaleDialog = true
                    } else {
                        actions.onToggleEnabled(!featureEnabled)
                    }
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveSettingsRowMedallion(
                icon = Icons.Rounded.BubbleChart,
                accentColor = if (featureEnabled && hasOverlayPermission) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable Quick Bubble",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (featureEnabled && hasOverlayPermission) {
                        "Tap floating bubble to expand · Hold to save · Drag to X to hide"
                    } else {
                        "Floating clipboard companion accessible above other apps"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = featureEnabled && hasOverlayPermission,
                onCheckedChange = { wantEnable ->
                    haptics.performExpressiveTick()
                    if (wantEnable && !hasOverlayPermission) {
                        showOverlayRationaleDialog = true
                    } else {
                        actions.onToggleEnabled(wantEnable)
                    }
                },
                modifier = Modifier.testTag("setting_qb_enable"),
            )
        }

        // Overlay Permission Status Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (hasOverlayPermission) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.50f)
            } else {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("setting_qb_permission_status"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (hasOverlayPermission) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (hasOverlayPermission) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasOverlayPermission) "Overlay: Granted" else "Overlay Needed",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (hasOverlayPermission) {
                            if (runtimeState.isOverlayServiceRunning) "Quick Bubble service is active"
                            else "Ready to launch above other apps"
                        } else {
                            "Required by Android to display the floating clipboard handle"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!hasOverlayPermission) {
                    FilledTonalButton(
                        onClick = { showOverlayRationaleDialog = true },
                        shape = ExpressiveShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("setting_qb_grant_overlay"),
                    ) {
                        Text("Grant", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (bubblePrefs.enabled) {
                    FilledTonalButton(
                        onClick = {
                            haptics.performExpressiveTick()
                            actions.onLaunchExpandedPreview()
                        },
                        shape = ExpressiveShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("setting_qb_open_now"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Open", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Quick Paste (1-Tap Direct Paste) Accessibility Status Banner
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (quickPasteEnabled) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.50f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("setting_qb_quick_paste_status"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (quickPasteEnabled) Icons.Rounded.ContentPasteGo else Icons.Outlined.Info,
                    contentDescription = null,
                    tint = if (quickPasteEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (quickPasteEnabled) {
                            "Quick Paste (1-Tap Paste): Active"
                        } else {
                            "Quick Paste (1-Tap Direct Paste)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (quickPasteEnabled) {
                            "Single tap a clip to paste · Long press to copy only"
                        } else {
                            "Enable Accessibility so single-tapping a clip pastes directly (long press always copies)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = {
                        haptics.performExpressiveTick()
                        if (quickPasteEnabled) {
                            actions.onRequestAccessibilityPermission()
                        } else {
                            showAccessibilityRationaleDialog = true
                        }
                    },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.testTag("setting_qb_quick_paste_action"),
                ) {
                    Text(
                        text = if (quickPasteEnabled) "Manage" else "Enable",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // Optional Notification Permission Helper on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission && bubblePrefs.enabled) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Allow notifications for quick Pause/Stop controls",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = actions.onRequestNotificationPermission) {
                        Text("Allow")
                    }
                }
            }
        }

        // Quick Pause Toggle when enabled
        if (bubblePrefs.enabled && hasOverlayPermission) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 66.dp, end = 16.dp, top = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.performExpressiveTick()
                        actions.onTogglePaused(!bubblePrefs.temporarilyPaused)
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveSettingsRowMedallion(icon = Icons.Rounded.PauseCircleOutline)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Temporarily Pause Bubble", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Hide the floating icon without turning off Quick Bubble",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = bubblePrefs.temporarilyPaused,
                    onCheckedChange = {
                        haptics.performExpressiveTick()
                        actions.onTogglePaused(it)
                    },
                    modifier = Modifier.testTag("setting_qb_pause"),
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(start = 66.dp, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        )

        // Customize Sections Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    haptics.performExpressiveTick()
                    onOpenCustomizeSections()
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("setting_qb_customize_sections"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveSettingsRowMedallion(icon = Icons.Rounded.Reorder)
            Column(modifier = Modifier.weight(1f)) {
                Text("Customize Sections", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = bubblePrefs.activeRailSections.joinToString(" · ") { it.label },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Customize Sections",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(start = 66.dp, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        )

        // Appearance, Behavior & Start Preferences Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    haptics.performExpressiveTick()
                    onOpenAdvancedSettings()
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("setting_qb_advanced_controls"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ExpressiveSettingsRowMedallion(icon = Icons.Rounded.Tune)
            Column(modifier = Modifier.weight(1f)) {
                Text("Appearance, Gestures & Startup", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${bubblePrefs.bubbleSize.label} · ${bubblePrefs.panelSize.label} panel · ${bubblePrefs.longPressDurationMs}ms hold",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open Quick Bubble controls",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // Explicit, transparent overlay permission explanation dialog
    if (showOverlayRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showOverlayRationaleDialog = false },
            shape = ExpressiveShapes.HeroBanner,
            icon = { Icon(Icons.Rounded.Layers, contentDescription = null) },
            title = { Text("Allow Display Over Other Apps") },
            text = {
                Text(
                    "ClipVault Quick Bubble uses Android's overlay permission solely to show a compact floating handle above other apps so you can hold to save or tap to browse clips.\n\n" +
                        "All clips stay strictly offline on your device. Optional 1-tap Direct Paste uses a separate, user-authorized Accessibility setting that you control.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOverlayRationaleDialog = false
                        actions.onRequestOverlayPermission()
                    },
                    shape = ExpressiveShapes.Pill,
                ) {
                    Text("Open Android Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayRationaleDialog = false }) {
                    Text("Not Now")
                }
            },
        )
    }

    // Explicit, transparent Quick Paste Accessibility disclosure dialog
    if (showAccessibilityRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showAccessibilityRationaleDialog = false },
            shape = ExpressiveShapes.HeroBanner,
            icon = { Icon(Icons.Rounded.ContentPasteGo, contentDescription = null) },
            title = { Text("Enable Quick Paste Accessibility") },
            text = {
                Text(
                    "ClipVault Quick Paste uses Android's Accessibility service strictly on demand when you single-tap a clip inside Quick Bubble:\n\n" +
                        "• Single tap: Verifies the focused text field and inserts the clip using Android's standard ACTION_PASTE.\n" +
                        "• Long press: Copies to clipboard only without pasting.\n" +
                        "• Privacy & safety: Never pastes into password fields, never logs keystrokes, and never reads or transmits screen data.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityRationaleDialog = false
                        actions.onRequestAccessibilityPermission()
                    },
                    shape = ExpressiveShapes.Pill,
                ) {
                    Text("Open Accessibility Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityRationaleDialog = false }) {
                    Text("Keep Copy Fallback")
                }
            },
        )
    }
}

/**
 * Full Quick Bubble Appearance, Behavior, General Startup, and Navigation Controls Modal Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickBubbleSettingsModalSheet(
    bubblePrefs: QuickBubblePreferences,
    hasOverlayPermission: Boolean,
    actions: QuickBubbleSettingsActions,
    onOpenCustomizeSections: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current

    var opacitySlider by remember(bubblePrefs.panelOpacity) { mutableFloatStateOf(bubblePrefs.panelOpacity) }
    var holdDurationSlider by remember(bubblePrefs.longPressDurationMs) {
        mutableFloatStateOf(bubblePrefs.longPressDurationMs.toFloat())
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
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState())
                .testTag("qb_full_settings_sheet"),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "Quick Bubble Controls",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // 1. GENERAL
            SettingsSubSectionHeader("General & Startup")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Start Behavior", style = MaterialTheme.typography.labelLarge)
                QuickBubbleStartBehavior.entries.forEach { behavior ->
                    val selected = bubblePrefs.startBehavior == behavior
                    Surface(
                        onClick = {
                            haptics.performExpressiveTick()
                            actions.onSetStartBehavior(behavior)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = behavior.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = behavior.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text("Default Selected Section", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    bubblePrefs.activeRailSections.forEach { section ->
                        FilterChip(
                            selected = bubblePrefs.effectiveDefaultSection == section,
                            onClick = {
                                haptics.performExpressiveTick()
                                actions.onSetDefaultSection(section)
                            },
                            label = { Text(section.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = quickBubbleSectionIcon(section, bubblePrefs.effectiveDefaultSection == section),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 2. APPEARANCE
            SettingsSubSectionHeader("Appearance & Dimensions")
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Bubble Size", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    QuickBubbleSize.entries.forEachIndexed { idx, size ->
                        SegmentedButton(
                            selected = bubblePrefs.bubbleSize == size,
                            onClick = {
                                haptics.performExpressiveTick()
                                actions.onSetBubbleSize(size)
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, QuickBubbleSize.entries.size),
                            label = { Text("${size.diameterDp} dp", maxLines = 1) },
                        )
                    }
                }

                Text("Panel Size", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    QuickBubblePanelSize.entries.forEachIndexed { idx, size ->
                        SegmentedButton(
                            selected = bubblePrefs.panelSize == size,
                            onClick = {
                                haptics.performExpressiveTick()
                                actions.onSetPanelSize(size)
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, QuickBubblePanelSize.entries.size),
                            label = { Text(size.label, maxLines = 1) },
                        )
                    }
                }

                // Panel Opacity
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Panel Opacity", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "${(opacitySlider * 100f).roundToInt()}%",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = opacitySlider,
                        onValueChange = { opacitySlider = it },
                        onValueChangeFinished = { actions.onSetPanelOpacity(opacitySlider) },
                        valueRange = 0.85f..1.0f,
                    )
                }

                Text("Animation Intensity", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    QuickBubbleAnimationIntensity.entries.forEachIndexed { idx, intensity ->
                        SegmentedButton(
                            selected = bubblePrefs.animationIntensity == intensity,
                            onClick = {
                                haptics.performExpressiveTick()
                                actions.onSetAnimationIntensity(intensity)
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, QuickBubbleAnimationIntensity.entries.size),
                            label = { Text(intensity.label, maxLines = 1) },
                        )
                    }
                }

                // Position Preferences
                Text("Preferred Screen Edge", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        QuickBubbleEdge.entries.forEachIndexed { idx, edge ->
                            SegmentedButton(
                                selected = bubblePrefs.dockedEdge == edge,
                                onClick = {
                                    haptics.performExpressiveTick()
                                    actions.onSetDockedEdge(edge)
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, QuickBubbleEdge.entries.size),
                                label = { Text(edge.label, maxLines = 1) },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.performExpressiveTick()
                            actions.onResetPosition()
                        },
                        shape = ExpressiveShapes.Pill,
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }

                CompactToggleRow(
                    title = "Remember Last Position",
                    subtitle = "Save snapped screen edge & height across restarts",
                    checked = bubblePrefs.rememberPosition,
                    onCheckedChange = actions.onSetRememberPosition,
                )
                CompactToggleRow(
                    title = "Show Clip Timestamps",
                    subtitle = "Display relative time beneath clip previews",
                    checked = bubblePrefs.showTimestamps,
                    onCheckedChange = actions.onSetShowTimestamps,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 3. BEHAVIOR
            SettingsSubSectionHeader("Gestures & Behavior")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Press & Hold Duration", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "${holdDurationSlider.roundToInt()} ms",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "How long to hold the floating bubble before saving your clipboard",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = holdDurationSlider,
                        onValueChange = { holdDurationSlider = it },
                        onValueChangeFinished = {
                            val snapped = ((holdDurationSlider / 50f).roundToInt() * 50L).coerceIn(300L, 900L)
                            actions.onSetLongPressDurationMs(snapped)
                        },
                        valueRange = 300f..900f,
                        steps = 11,
                    )
                }

                CompactToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Tactile confirmation on tap, hold-to-save, and copy",
                    checked = bubblePrefs.hapticsEnabled,
                    onCheckedChange = actions.onSetHapticsEnabled,
                )
                CompactToggleRow(
                    title = "Auto-Collapse After Copying",
                    subtitle = "Return smoothly to collapsed bubble after tapping a clip",
                    checked = bubblePrefs.autoHideAfterCopy,
                    onCheckedChange = actions.onSetAutoHideAfterCopy,
                )
                CompactToggleRow(
                    title = "Hide Inside ClipVault",
                    subtitle = "Automatically hide the floating bubble while using the full ClipVault app",
                    checked = bubblePrefs.hideWhileInClipVault,
                    onCheckedChange = actions.onSetHideWhileInClipVault,
                )

                Text("Idle Dimming Timeout", style = MaterialTheme.typography.labelLarge)
                val idleChoices = listOf(0 to "Off", 15 to "15s", 30 to "30s", 60 to "60s")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    idleChoices.forEachIndexed { idx, (secs, label) ->
                        SegmentedButton(
                            selected = bubblePrefs.autoHideIdleSeconds == secs,
                            onClick = {
                                haptics.performExpressiveTick()
                                actions.onSetAutoHideIdleSeconds(secs)
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, idleChoices.size),
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }

                // Honest Platform & Privacy Disclosure
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp),
                        )
                        Text(
                            text = "Privacy note: On Android 10+, holding the bubble briefly focuses a transparent capture helper so Android permits reading the clipboard without AccessibilityService. Per-app hiding for third-party apps is omitted to avoid invasive Usage Access permissions; use the notification Pause button anytime.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // 4. NAVIGATION SHORTCUTS
            SettingsSubSectionHeader("Navigation Rail")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenCustomizeSections()
                    },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Reorder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Customize Sections")
                }
                OutlinedButton(
                    onClick = {
                        haptics.performExpressiveTick()
                        actions.onRestoreDefaultSections()
                    },
                    shape = ExpressiveShapes.Pill,
                ) {
                    Text("Reset")
                }
            }

            if (hasOverlayPermission) {
                TextButton(
                    onClick = actions.onRequestOverlayPermission,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Manage Android Overlay Permission")
                }
            }
        }
    }
}

@Composable
private fun SettingsSubSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun CompactToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.performExpressiveTick()
                onCheckedChange(!checked)
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                haptics.performExpressiveTick()
                onCheckedChange(it)
            },
        )
    }
}
