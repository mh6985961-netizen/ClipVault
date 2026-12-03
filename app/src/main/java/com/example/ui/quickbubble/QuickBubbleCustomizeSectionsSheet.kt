package com.example.ui.quickbubble

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.domain.quickbubble.QuickBubbleSection
import com.example.domain.quickbubble.QuickBubbleSectionLogic
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveTick

/**
 * Interactive Settings -> Quick Bubble -> Customize Sections sheet.
 *
 * Supports:
 * - True drag-and-drop vertical reordering via drag handle (plus accessible Up/Down buttons)
 * - Enabling/disabling optional sections (up to 4 rail shortcuts, minimum 1)
 * - Selecting the default startup section
 * - Live compact right-rail preview updating in real time
 * - One-tap Restore Defaults
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickBubbleCustomizeSectionsSheet(
    preferences: QuickBubblePreferences,
    onUpdateOrder: (List<QuickBubbleSection>) -> Unit,
    onUpdateEnabled: (Set<QuickBubbleSection>) -> Unit,
    onSelectDefaultSection: (QuickBubbleSection) -> Unit,
    onRestoreDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val rowHeightPx = with(density) { 78.dp.toPx() }

    var workingOrder by remember(preferences.sectionOrder) {
        mutableStateOf(QuickBubbleSectionLogic.normalizeFullOrder(preferences.sectionOrder))
    }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val activeRailPreview = remember(workingOrder, preferences.enabledSections) {
        QuickBubbleSectionLogic.normalizeRailSections(workingOrder, preferences.enabledSections)
    }
    val effectiveDefault = remember(preferences.defaultSection, activeRailPreview) {
        QuickBubbleSectionLogic.resolveDefaultSection(preferences.defaultSection, activeRailPreview)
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
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
                .testTag("qb_customize_sections_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Sections",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Drag handles to reorder · Up to ${QuickBubbleSection.MAX_RAIL_SLOTS} shortcuts appear on the right rail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = {
                        haptics.performExpressiveTick()
                        onRestoreDefaults()
                    },
                    modifier = Modifier.testTag("qb_restore_default_sections"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                }
            }

            // Live Right-Rail Preview Strip
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Active Rail Order (${activeRailPreview.size}/${QuickBubbleSection.MAX_RAIL_SLOTS})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = activeRailPreview.joinToString(" → ") { it.label },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeRailPreview.forEach { sec ->
                            val isDef = sec == effectiveDefault
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isDef) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = quickBubbleSectionIcon(sec, isDef),
                                    contentDescription = sec.label,
                                    tint = if (isDef) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Reorderable Section Rows
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                workingOrder.forEachIndexed { index, section ->
                    val isEnabled = section in preferences.enabledSections
                    val isDefault = section == effectiveDefault && isEnabled
                    val isDragging = draggingIndex == index
                    val canEnableMore = preferences.enabledSections.size < QuickBubbleSection.MAX_RAIL_SLOTS
                    val canDisable = preferences.enabledSections.size > 1

                    val elevation by animateDpAsState(
                        targetValue = if (isDragging) 10.dp else 0.dp,
                        animationSpec = ExpressiveMotion.effectsSpring(),
                        label = "qb_drag_elev_${section.key}",
                    )
                    val bgColor by animateColorAsState(
                        targetValue = when {
                            isDragging -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            isEnabled -> MaterialTheme.colorScheme.surfaceContainerHigh
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = ExpressiveMotion.effectsSpring(),
                        label = "qb_drag_bg_${section.key}",
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bgColor,
                        shadowElevation = elevation,
                        border = BorderStroke(
                            width = if (isDragging) 1.5.dp else 1.dp,
                            color = if (isDragging) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 4f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .testTag("qb_section_item_${section.key}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Drag Handle (real drag-and-drop vertical reordering)
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .pointerInput(section.key) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingIndex = workingOrder.indexOf(section)
                                                dragOffsetY = 0f
                                                haptics.performExpressiveTick()
                                            },
                                            onDragEnd = {
                                                if (draggingIndex != -1) {
                                                    onUpdateOrder(workingOrder)
                                                }
                                                draggingIndex = -1
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingIndex = -1
                                                dragOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                if (draggingIndex == -1) return@detectDragGestures
                                                dragOffsetY += dragAmount.y
                                                val threshold = rowHeightPx * 0.55f
                                                if (dragOffsetY > threshold && draggingIndex < workingOrder.lastIndex) {
                                                    val next = QuickBubbleSectionLogic.reorderSection(
                                                        workingOrder,
                                                        draggingIndex,
                                                        draggingIndex + 1,
                                                    )
                                                    workingOrder = next
                                                    draggingIndex += 1
                                                    dragOffsetY -= rowHeightPx
                                                    haptics.performExpressiveTick()
                                                } else if (dragOffsetY < -threshold && draggingIndex > 0) {
                                                    val next = QuickBubbleSectionLogic.reorderSection(
                                                        workingOrder,
                                                        draggingIndex,
                                                        draggingIndex - 1,
                                                    )
                                                    workingOrder = next
                                                    draggingIndex -= 1
                                                    dragOffsetY += rowHeightPx
                                                    haptics.performExpressiveTick()
                                                }
                                            },
                                        )
                                    }
                                    .testTag("qb_drag_handle_${section.key}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Drag to reorder ${section.label}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            // Section Icon Badge
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isEnabled) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = quickBubbleSectionIcon(section, isEnabled),
                                    contentDescription = null,
                                    tint = if (isEnabled) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            // Label + Default Badge + Accessible Up/Down Move Controls
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = section.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (isDefault) {
                                        Surface(
                                            shape = ExpressiveShapes.Pill,
                                            color = MaterialTheme.colorScheme.primary,
                                        ) {
                                            Text(
                                                text = "Default",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = section.shortDescription,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            // Accessible Up/Down + Set Default Controls
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isEnabled && !isDefault) {
                                    IconButton(
                                        onClick = {
                                            haptics.performExpressiveTick()
                                            onSelectDefaultSection(section)
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("qb_set_default_${section.key}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Set ${section.label} as default",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Column {
                                    IconButton(
                                        onClick = {
                                            if (index > 0) {
                                                haptics.performExpressiveTick()
                                                val next = QuickBubbleSectionLogic.reorderSection(workingOrder, index, index - 1)
                                                workingOrder = next
                                                onUpdateOrder(next)
                                            }
                                        },
                                        enabled = index > 0,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("qb_move_up_${section.key}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowUp,
                                            contentDescription = "Move ${section.label} up",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (index < workingOrder.lastIndex) {
                                                haptics.performExpressiveTick()
                                                val next = QuickBubbleSectionLogic.reorderSection(workingOrder, index, index + 1)
                                                workingOrder = next
                                                onUpdateOrder(next)
                                            }
                                        },
                                        enabled = index < workingOrder.lastIndex,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("qb_move_down_${section.key}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = "Move ${section.label} down",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            Switch(
                                checked = isEnabled,
                                enabled = if (isEnabled) canDisable else canEnableMore,
                                onCheckedChange = { wantEnable ->
                                    haptics.performExpressiveTick()
                                    val updated = QuickBubbleSectionLogic.toggleSectionEnabled(
                                        currentEnabled = preferences.enabledSections,
                                        section = section,
                                        enable = wantEnable,
                                    )
                                    onUpdateEnabled(updated)
                                },
                                modifier = Modifier.testTag("qb_toggle_section_${section.key}"),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
