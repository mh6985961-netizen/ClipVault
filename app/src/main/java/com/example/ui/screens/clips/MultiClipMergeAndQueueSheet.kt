package com.example.ui.screens.clips

import com.example.ui.design.LocalReducedMotion
import com.example.ui.motion.SpringTransitions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.tools.ClipMergeAndActionsEngine
import com.example.domain.tools.ContextualActionKind
import com.example.domain.tools.ContextualClipAction
import com.example.domain.tools.MergeFormatPreset
import com.example.domain.tools.MergeOptions
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveConfirm
import com.example.ui.theme.performExpressiveTick

/**
 * Calm, borderless tonal contextual action strip rendered inside ClipDetailModalSheet
 * when actionable entities (URLs, tracking-stripped links, emails, phone numbers, JSON, Markdown)
 * are detected offline inside a clip.
 */
@Composable
fun ContextualSmartActionsStrip(
    actions: List<ContextualClipAction>,
    onActionClick: (ContextualClipAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExpressiveSectionHeader(title = "Smart Actions")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions.forEach { action ->
                Surface(
                    shape = ExpressiveShapes.Pill,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                    modifier = Modifier
                        .clip(ExpressiveShapes.Pill)
                        .clickable {
                            haptics.performExpressiveTick()
                            onActionClick(action)
                        }
                        .testTag("contextual_action_${action.kind.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = contextualActionIcon(action.kind),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun contextualActionIcon(kind: ContextualActionKind): ImageVector = when (kind) {
    ContextualActionKind.OPEN_URL -> Icons.AutoMirrored.Rounded.OpenInNew
    ContextualActionKind.COPY_CLEAN_URL -> Icons.Rounded.CleaningServices
    ContextualActionKind.COPY_DOMAIN -> Icons.Rounded.Language
    ContextualActionKind.COMPOSE_EMAIL -> Icons.Rounded.Email
    ContextualActionKind.COPY_EMAIL -> Icons.Rounded.ContentCopy
    ContextualActionKind.DIAL_PHONE -> Icons.Rounded.Call
    ContextualActionKind.OPEN_JSON_TOOL -> Icons.Rounded.DataObject
    ContextualActionKind.OPEN_MARKDOWN_TOOL -> Icons.Rounded.Description
    ContextualActionKind.OPEN_CODEC_TOOL -> Icons.Rounded.Code
}

/**
 * Multi-Clip Merge & Sequential Paste Queue Studio.
 * Allows merging multiple selected clips with structured delimiters & live preview,
 * or stepping through them one by one into the system clipboard.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MultiClipMergeAndQueueSheet(
    initialClips: List<ClipItem>,
    collections: List<ClipCollection>,
    defaultCollectionId: Long?,
    mergeEngine: ClipMergeAndActionsEngine,
    onCopyRawText: (label: String, text: String) -> Unit,
    onCopySingleClip: (ClipItem) -> Unit,
    onSaveMergedClip: (title: String, mergedText: String, collectionId: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current

    var studioMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Merge Builder, 1 = Paste Queue
    var orderedClips by remember(initialClips) { mutableStateOf(initialClips) }

    // Merge options
    var preset by remember { mutableStateOf(MergeFormatPreset.BLANK_LINE) }
    var customDelimiter by rememberSaveable { mutableStateOf(" | ") }
    var includeTitles by rememberSaveable { mutableStateOf(false) }
    var trimEachClip by rememberSaveable { mutableStateOf(true) }
    var deduplicateLines by rememberSaveable { mutableStateOf(false) }
    var reverseOrder by rememberSaveable { mutableStateOf(false) }
    var selectedCollectionId by rememberSaveable { mutableStateOf(defaultCollectionId) }

    val mergeOptions = remember(preset, customDelimiter, includeTitles, trimEachClip, deduplicateLines, reverseOrder) {
        MergeOptions(
            preset = preset,
            customDelimiter = customDelimiter,
            includeTitles = includeTitles,
            trimEachClip = trimEachClip,
            deduplicateLines = deduplicateLines,
            reverseOrder = reverseOrder,
        )
    }

    val mergeResult = remember(orderedClips, mergeOptions) {
        mergeEngine.mergeClips(orderedClips, mergeOptions)
    }

    var customTitle by remember(mergeResult.suggestedTitle) {
        mutableStateOf(mergeResult.suggestedTitle)
    }

    // Sequential Queue state
    var queueIndex by rememberSaveable { mutableIntStateOf(0) }
    var completedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }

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
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("multi_clip_merge_queue_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (studioMode == 0) Icons.AutoMirrored.Rounded.MergeType else Icons.Rounded.QueuePlayNext,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (studioMode == 0) "Merge Clips Studio" else "Sequential Paste Queue",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${orderedClips.size} clip${if (orderedClips.size == 1) "" else "s"} ready · 100% offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Segmented Switcher
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = studioMode == 0,
                    onClick = {
                        haptics.performExpressiveTick()
                        studioMode = 0
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("studio_mode_merge"),
                ) {
                    Text("Merge Builder")
                }
                SegmentedButton(
                    selected = studioMode == 1,
                    onClick = {
                        haptics.performExpressiveTick()
                        studioMode = 1
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("studio_mode_queue"),
                ) {
                    Text("Paste Queue")
                }
            }

            if (orderedClips.isEmpty()) {
                ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "No clips left in bundle",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Select two or more clips on the Home screen to merge them or step through a paste queue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                AnimatedContent(
                    targetState = studioMode,
                    transitionSpec = SpringTransitions.contentSwap(reducedMotion = LocalReducedMotion.current),
                    label = "merge_vs_queue_mode",
                ) { mode ->
                    if (mode == 0) {
                        MergeBuilderContent(
                            orderedClips = orderedClips,
                            preset = preset,
                            customDelimiter = customDelimiter,
                            includeTitles = includeTitles,
                            trimEachClip = trimEachClip,
                            deduplicateLines = deduplicateLines,
                            reverseOrder = reverseOrder,
                            customTitle = customTitle,
                            mergedText = mergeResult.mergedText,
                            totalChars = mergeResult.totalChars,
                            totalWords = mergeResult.totalWords,
                            collections = collections,
                            selectedCollectionId = selectedCollectionId,
                            onMoveUp = { index ->
                                if (index > 0) {
                                    haptics.performExpressiveTick()
                                    val mutable = orderedClips.toMutableList()
                                    val item = mutable.removeAt(index)
                                    mutable.add(index - 1, item)
                                    orderedClips = mutable
                                }
                            },
                            onMoveDown = { index ->
                                if (index < orderedClips.lastIndex) {
                                    haptics.performExpressiveTick()
                                    val mutable = orderedClips.toMutableList()
                                    val item = mutable.removeAt(index)
                                    mutable.add(index + 1, item)
                                    orderedClips = mutable
                                }
                            },
                            onRemoveClip = { id ->
                                orderedClips = orderedClips.filterNot { it.id == id }
                            },
                            onSelectPreset = {
                                haptics.performExpressiveTick()
                                preset = it
                            },
                            onCustomDelimiterChange = { customDelimiter = it },
                            onToggleIncludeTitles = { includeTitles = !includeTitles },
                            onToggleTrim = { trimEachClip = !trimEachClip },
                            onToggleDeduplicate = { deduplicateLines = !deduplicateLines },
                            onToggleReverse = { reverseOrder = !reverseOrder },
                            onTitleChange = { customTitle = it },
                            onSelectCollection = { selectedCollectionId = it },
                            onCopyMerged = {
                                haptics.performExpressiveConfirm()
                                onCopyRawText(customTitle.ifBlank { "Merged Clips" }, mergeResult.mergedText)
                                onDismiss()
                            },
                            onSaveMerged = {
                                haptics.performExpressiveConfirm()
                                onSaveMergedClip(
                                    customTitle.trim().ifBlank { mergeResult.suggestedTitle },
                                    mergeResult.mergedText,
                                    selectedCollectionId,
                                )
                                onDismiss()
                            },
                        )
                    } else {
                        SequentialQueueContent(
                            clips = orderedClips,
                            currentIndex = queueIndex.coerceIn(0, orderedClips.lastIndex),
                            completedIndices = completedIndices,
                            onCopyAndAdvance = { idx ->
                                val item = orderedClips.getOrNull(idx) ?: return@SequentialQueueContent
                                haptics.performExpressiveConfirm()
                                onCopySingleClip(item)
                                completedIndices = completedIndices + idx
                                if (idx < orderedClips.lastIndex) {
                                    queueIndex = idx + 1
                                }
                            },
                            onJumpToIndex = { idx ->
                                haptics.performExpressiveTick()
                                queueIndex = idx
                            },
                            onResetQueue = {
                                haptics.performExpressiveTick()
                                queueIndex = 0
                                completedIndices = emptySet()
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MergeBuilderContent(
    orderedClips: List<ClipItem>,
    preset: MergeFormatPreset,
    customDelimiter: String,
    includeTitles: Boolean,
    trimEachClip: Boolean,
    deduplicateLines: Boolean,
    reverseOrder: Boolean,
    customTitle: String,
    mergedText: String,
    totalChars: Int,
    totalWords: Int,
    collections: List<ClipCollection>,
    selectedCollectionId: Long?,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemoveClip: (Long) -> Unit,
    onSelectPreset: (MergeFormatPreset) -> Unit,
    onCustomDelimiterChange: (String) -> Unit,
    onToggleIncludeTitles: () -> Unit,
    onToggleTrim: () -> Unit,
    onToggleDeduplicate: () -> Unit,
    onToggleReverse: () -> Unit,
    onTitleChange: (String) -> Unit,
    onSelectCollection: (Long?) -> Unit,
    onCopyMerged: () -> Unit,
    onSaveMerged: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Format Presets (Calm Borderless Tonal Strip)
        ExpressiveSectionHeader(title = "Join Format")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MergeFormatPreset.entries.forEach { option ->
                val selected = preset == option
                TonalTogglePill(
                    label = option.label,
                    selected = selected,
                    onClick = { onSelectPreset(option) },
                    modifier = Modifier.testTag("merge_preset_${option.name.lowercase()}"),
                )
            }
        }

        if (preset == MergeFormatPreset.CUSTOM) {
            OutlinedTextField(
                value = customDelimiter,
                onValueChange = onCustomDelimiterChange,
                label = { Text("Custom delimiter (supports \\n and \\t)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // 2. Formatting Options
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TonalTogglePill(label = "Include titles", selected = includeTitles, onClick = onToggleIncludeTitles)
            TonalTogglePill(label = "Trim edges", selected = trimEachClip, onClick = onToggleTrim)
            TonalTogglePill(label = "Deduplicate lines", selected = deduplicateLines, onClick = onToggleDeduplicate)
            TonalTogglePill(label = "Reverse order", selected = reverseOrder, onClick = onToggleReverse)
        }

        // 3. Reorderable Source Clips List
        ExpressiveSectionHeader(title = "Clip Order", count = orderedClips.size)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            orderedClips.forEachIndexed { idx, clip ->
                Surface(
                    shape = ExpressiveShapes.ToolTile,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        Text(
                            text = clip.title.ifBlank { clip.content }.replace("\n", " "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onMoveUp(idx) },
                            enabled = idx > 0,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move up",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = { onMoveDown(idx) },
                            enabled = idx < orderedClips.lastIndex,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move down",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = { onRemoveClip(clip.id) },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove from merge",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        // 4. Live Output Preview
        ExpressiveSectionHeader(
            title = "Live Preview",
            trailing = {
                Text(
                    text = "$totalChars chars · $totalWords words",
                    style = ClipVaultTextStyles.TabularMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )

        Surface(
            shape = ExpressiveShapes.ClipCard,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp, max = 210.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Text(
                    text = mergedText,
                    style = ClipVaultTextStyles.MonoClipBody,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // 5. Title & Collection for Saving
        OutlinedTextField(
            value = customTitle,
            onValueChange = onTitleChange,
            label = { Text("Saved Clip Title") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        if (collections.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TonalTogglePill(
                    label = "No Collection",
                    selected = selectedCollectionId == null,
                    onClick = { onSelectCollection(null) },
                )
                collections.forEach { col ->
                    TonalTogglePill(
                        label = col.name,
                        selected = selectedCollectionId == col.id,
                        onClick = { onSelectCollection(col.id) },
                    )
                }
            }
        }

        // 6. Primary CTAs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = onCopyMerged,
                enabled = mergedText.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier
                    .weight(1f)
                    .testTag("merge_copy_button"),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Merged")
            }
            Button(
                onClick = onSaveMerged,
                enabled = mergedText.isNotBlank(),
                shape = ExpressiveShapes.Pill,
                modifier = Modifier
                    .weight(1f)
                    .testTag("merge_save_button"),
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Clip")
            }
        }
    }
}

@Composable
private fun SequentialQueueContent(
    clips: List<ClipItem>,
    currentIndex: Int,
    completedIndices: Set<Int>,
    onCopyAndAdvance: (Int) -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onResetQueue: () -> Unit,
) {
    val activeClip = clips[currentIndex]
    val progress by animateFloatAsState(
        targetValue = if (clips.isEmpty()) 0f else completedIndices.size.toFloat() / clips.size.toFloat(),
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "queue_progress",
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Progress Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Step ${currentIndex + 1} of ${clips.size} · ${completedIndices.size} copied",
                style = ClipVaultTextStyles.TabularMetricSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (completedIndices.isNotEmpty() || currentIndex > 0) {
                TextButton(
                    onClick = onResetQueue,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                }
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(ExpressiveShapes.Pill),
        )

        // Active Step Focus Card
        Surface(
            shape = ExpressiveShapes.ClipCard,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = activeClip.title.ifBlank { "Clip #${currentIndex + 1}" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activeClip.content,
                    style = ClipVaultTextStyles.MonoClipBody,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
                Button(
                    onClick = { onCopyAndAdvance(currentIndex) },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_copy_advance_button"),
                ) {
                    Icon(
                        imageVector = if (currentIndex < clips.lastIndex) Icons.Rounded.PlayArrow else Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (currentIndex < clips.lastIndex) {
                            "Copy Step ${currentIndex + 1} & Advance"
                        } else {
                            "Copy Final Step (${currentIndex + 1}/${clips.size})"
                        },
                    )
                }
            }
        }

        HorizontalDivider()

        // Full Queue Stepper List
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            clips.forEachIndexed { idx, clip ->
                val isCurrent = idx == currentIndex
                val isDone = idx in completedIndices
                Surface(
                    onClick = { onJumpToIndex(idx) },
                    shape = ExpressiveShapes.ToolTile,
                    color = when {
                        isCurrent -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                        isDone -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Copied",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.size(20.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = ClipVaultTextStyles.TabularMetricSmall,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Text(
                            text = clip.content.replace("\n", " "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TonalTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "tonal_toggle_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "tonal_toggle_fg",
    )

    Surface(
        shape = ExpressiveShapes.Pill,
        color = bg,
        modifier = modifier
            .clip(ExpressiveShapes.Pill)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
