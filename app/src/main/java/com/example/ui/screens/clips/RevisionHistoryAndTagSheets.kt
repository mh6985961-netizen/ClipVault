package com.example.ui.screens.clips

import com.example.ui.design.LocalReducedMotion
import com.example.ui.motion.SpringTransitions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.tools.ClipRevisionSnapshot
import com.example.domain.tools.DiffLineKind
import com.example.domain.tools.RevisionAndTagEngine
import com.example.domain.tools.SmartTag
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSurfaceCard
import com.example.ui.components.ExpressiveTypeBadge
import com.example.ui.components.clipTypeVisual
import com.example.ui.components.formatExactTimestamp
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.state.PendingSharedCapture
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveConfirm
import com.example.ui.theme.performExpressiveTick

/**
 * Compact tonal pill badge representing a user-defined Smart Tag.
 */
@Composable
fun SmartTagPill(
    tag: SmartTag,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accent = Color(tag.colorArgb)
    val bg by animateColorAsState(
        targetValue = if (selected) accent else accent.copy(alpha = 0.14f),
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "smart_tag_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else accent,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "smart_tag_fg",
    )

    Surface(
        shape = ExpressiveShapes.Pill,
        color = bg,
        modifier = modifier
            .clip(ExpressiveShapes.Pill)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White.copy(alpha = 0.9f) else accent),
            )
            Text(
                text = "#${tag.name}",
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Modal bottom sheet presented when text or links are shared into ClipVault via Android's
 * system share sheet (`Intent.ACTION_SEND`). Pre-fills auto-routing rules and smart tag suggestions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SharedCaptureReviewSheet(
    pending: PendingSharedCapture,
    collections: List<ClipCollection>,
    smartTags: List<SmartTag>,
    onConfirm: (
        title: String,
        content: String,
        type: ClipType,
        collectionId: Long?,
        isPinned: Boolean,
        isFavorite: Boolean,
        tagIds: List<String>,
        copyToClipboard: Boolean,
    ) -> Unit,
    onCreateTag: (name: String, colorArgb: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    val typeVisual = clipTypeVisual(pending.detectedType)
    val captureKey = remember(pending.content) { pending.content.hashCode() }
    val boundedTextSaver = remember { com.example.ui.state.boundedStringSaver() }

    var title by rememberSaveable(captureKey) { mutableStateOf(pending.title) }
    var content by rememberSaveable(captureKey, stateSaver = boundedTextSaver) { mutableStateOf(pending.content) }
    var selectedCollectionId by rememberSaveable(captureKey) { mutableStateOf(pending.suggestedCollectionId) }
    var selectedTagIds by rememberSaveable(captureKey, stateSaver = com.example.ui.state.StringListSaver) {
        mutableStateOf(pending.suggestedTagIds)
    }
    var isPinned by rememberSaveable(captureKey) { mutableStateOf(pending.autoPin) }
    var isFavorite by rememberSaveable(captureKey) { mutableStateOf(pending.autoFavorite) }
    var alsoCopyToClipboard by rememberSaveable(captureKey) { mutableStateOf(false) }
    var newTagDraft by rememberSaveable { mutableStateOf("") }
    var isConfirming by remember { mutableStateOf(false) }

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
                .testTag("shared_capture_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Save Shared Clip",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Received via Android Share Sheet · 100% Local",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                ExpressiveTypeBadge(
                    label = pending.detectedType.label,
                    icon = typeVisual.icon,
                    containerColor = typeVisual.containerColor,
                    contentColor = typeVisual.contentColor,
                )
            }

            if (!pending.matchedRuleName.isNullOrBlank()) {
                Surface(
                    shape = ExpressiveShapes.ToolTile,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Auto-routed by rule \"${pending.matchedRuleName}\"",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shared_capture_title"),
            )

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Shared Content") },
                minLines = 3,
                maxLines = 7,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shared_capture_content"),
            )

            if (collections.isNotEmpty()) {
                ExpressiveSectionHeader(title = "File into Collection")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedCollectionId == null,
                        onClick = { selectedCollectionId = null },
                        shape = ExpressiveShapes.Pill,
                        label = { Text("None") },
                    )
                    collections.forEach { collection ->
                        FilterChip(
                            selected = selectedCollectionId == collection.id,
                            onClick = { selectedCollectionId = collection.id },
                            shape = ExpressiveShapes.Pill,
                            label = { Text(collection.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(collection.colorArgb)),
                                )
                            },
                        )
                    }
                }
            }

            ExpressiveSectionHeader(title = "Smart Tags")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                smartTags.forEach { tag ->
                    val isSelected = tag.id in selectedTagIds
                    SmartTagPill(
                        tag = tag,
                        selected = isSelected,
                        onClick = {
                            haptics.performExpressiveTick()
                            selectedTagIds = if (isSelected) {
                                selectedTagIds - tag.id
                            } else {
                                selectedTagIds + tag.id
                            }
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newTagDraft,
                    onValueChange = { newTagDraft = it },
                    placeholder = { Text("Quick add #tag…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = {
                        val cleaned = newTagDraft.trim().removePrefix("#").trim()
                        if (cleaned.isNotEmpty()) {
                            val color = RevisionAndTagEngine.curatedTagColors[smartTags.size % RevisionAndTagEngine.curatedTagColors.size]
                            onCreateTag(cleaned, color)
                            newTagDraft = ""
                        }
                    },
                    enabled = newTagDraft.isNotBlank(),
                    shape = ExpressiveShapes.Pill,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tag")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isPinned,
                        onClick = { isPinned = !isPinned },
                        shape = ExpressiveShapes.Pill,
                        label = { Text("Pin") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    FilterChip(
                        selected = isFavorite,
                        onClick = { isFavorite = !isFavorite },
                        shape = ExpressiveShapes.Pill,
                        label = { Text("Favorite") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Also copy",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Switch(
                        checked = alsoCopyToClipboard,
                        onCheckedChange = { alsoCopyToClipboard = it },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Discard")
                }
                Button(
                    onClick = {
                        if (!isConfirming && content.isNotBlank()) {
                            isConfirming = true
                            haptics.performExpressiveConfirm()
                            onConfirm(
                                title.trim(),
                                content,
                                pending.detectedType,
                                selectedCollectionId,
                                isPinned,
                                isFavorite,
                                selectedTagIds,
                                alsoCopyToClipboard,
                            )
                        }
                    },
                    enabled = content.isNotBlank() && !isConfirming,
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shared_capture_save"),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save to Vault")
                }
            }
        }
    }
}

/**
 * Interactive Revision History & Line-by-Line Diff Sheet for a ClipItem.
 * Lets users inspect every prior edit snapshot, compare Added/Removed lines, copy old versions,
 * or restore a snapshot in one tap (while preserving the current version as a new snapshot).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClipRevisionHistorySheet(
    clip: ClipItem,
    revisions: List<ClipRevisionSnapshot>,
    revisionEngine: RevisionAndTagEngine,
    onRestoreRevision: (ClipRevisionSnapshot) -> Unit,
    onCopyRevisionText: (String) -> Unit,
    onDeleteRevision: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    var selectedRevisionId by remember(revisions) {
        mutableStateOf(revisions.firstOrNull()?.id)
    }
    var viewMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Line Diff, 1 = Full Snapshot

    val activeRevision = remember(selectedRevisionId, revisions) {
        revisions.firstOrNull { it.id == selectedRevisionId } ?: revisions.firstOrNull()
    }
    val diffSummary = remember(activeRevision, clip.content) {
        activeRevision?.let { rev ->
            revisionEngine.computeRevisionDiff(olderContent = rev.content, newerContent = clip.content)
        }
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
                .padding(bottom = 24.dp)
                .testTag("clip_revision_history_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Revision History",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${revisions.size} saved snapshot${if (revisions.size == 1) "" else "s"} · Offline version timeline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (revisions.isEmpty()) {
                ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "No prior revisions yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Whenever you edit this clip's text or title, ClipVault automatically captures a timestamped snapshot so you can compare diffs or roll back anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                // Horizontal Timeline Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    revisions.forEachIndexed { idx, rev ->
                        val isSelected = rev.id == activeRevision?.id
                        Surface(
                            onClick = {
                                haptics.performExpressiveTick()
                                selectedRevisionId = rev.id
                            },
                            shape = ExpressiveShapes.ToolTile,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                },
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "v${revisions.size - idx} · ${formatRelativeTimestamp(rev.capturedAt)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = rev.changeSummary.ifBlank { "${rev.characterCount} chars" },
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }

                activeRevision?.let { rev ->
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = viewMode == 0,
                            onClick = { viewMode = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) {
                            Text("Diff vs Current")
                        }
                        SegmentedButton(
                            selected = viewMode == 1,
                            onClick = { viewMode = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) {
                            Text("Snapshot Text")
                        }
                    }

                    AnimatedContent(
                        targetState = viewMode,
                        transitionSpec = SpringTransitions.contentSwap(reducedMotion = LocalReducedMotion.current),
                        label = "revision_view_mode",
                    ) { mode ->
                        if (mode == 0 && diffSummary != null) {
                            Surface(
                                shape = ExpressiveShapes.ClipCard,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Snapshot ${formatExactTimestamp(rev.capturedAt)} → Current",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "+${diffSummary.addedLines} / -${diffSummary.removedLines} lines",
                                            style = ClipVaultTextStyles.MonoBadge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    HorizontalDivider()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 260.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        val extendedColors = ClipVaultThemeTokens.extendedColors
                                        diffSummary.lineEntries.forEach { line ->
                                            val rowBg = when (line.kind) {
                                                DiffLineKind.ADDED -> extendedColors.diffAddedContainer
                                                DiffLineKind.REMOVED -> extendedColors.diffRemovedContainer
                                                DiffLineKind.UNCHANGED -> Color.Transparent
                                            }
                                            val prefix = when (line.kind) {
                                                DiffLineKind.ADDED -> "+ "
                                                DiffLineKind.REMOVED -> "- "
                                                DiffLineKind.UNCHANGED -> "  "
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(rowBg)
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(
                                                    text = "$prefix${line.text}",
                                                    style = ClipVaultTextStyles.MonoClipBody,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = ExpressiveShapes.ClipCard,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (rev.title.isNotBlank()) {
                                        Text(
                                            text = rev.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = rev.content,
                                        style = ClipVaultTextStyles.MonoClipBody,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${rev.characterCount} chars · ${rev.wordCount} words · Snapshot from ${formatExactTimestamp(rev.capturedAt)}",
                                        style = ClipVaultTextStyles.TabularMetricSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                haptics.performExpressiveConfirm()
                                onRestoreRevision(rev)
                                onDismiss()
                            },
                            shape = ExpressiveShapes.Pill,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_revision_button"),
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore Version")
                        }
                        FilledTonalButton(
                            onClick = {
                                haptics.performExpressiveTick()
                                onCopyRevisionText(rev.content)
                            },
                            shape = ExpressiveShapes.Pill,
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy")
                        }
                        IconButton(
                            onClick = { onDeleteRevision(rev.id) },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete snapshot",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Editorial Smart Tag Manager & Tag Explorer Modal Sheet.
 * Lets users create colored Smart Tags, see how many clips use each tag, filter the vault by tag,
 * or remove unused tags.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartTagExplorerSheet(
    smartTags: List<SmartTag>,
    clipTagMap: Map<Long, List<String>>,
    activeTagFilterId: String?,
    onSelectTagFilter: (String?) -> Unit,
    onUpsertTag: (id: String?, name: String, colorArgb: Long) -> Unit,
    onDeleteTag: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current

    var editingTagId by rememberSaveable { mutableStateOf<String?>(null) }
    var tagName by rememberSaveable { mutableStateOf("") }
    var selectedColorArgb by rememberSaveable {
        mutableLongStateOf(RevisionAndTagEngine.curatedTagColors.first())
    }

    val tagCounts = remember(smartTags, clipTagMap) {
        val counts = mutableMapOf<String, Int>()
        clipTagMap.values.forEach { ids ->
            ids.forEach { id -> counts[id] = (counts[id] ?: 0) + 1 }
        }
        counts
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
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("smart_tag_explorer_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Label,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Smart Tag Explorer",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Organize and filter clips across collections",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (activeTagFilterId != null) {
                    TextButton(
                        onClick = { onSelectTagFilter(null) },
                    ) {
                        Text("Clear Filter")
                    }
                }
            }

            // Create / Edit Tag Card
            ExpressiveSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = if (editingTagId == null) "Create Smart Tag" else "Update Smart Tag",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = tagName,
                        onValueChange = { tagName = it },
                        label = { Text("Tag label (e.g. Urgent, Receipt, Kotlin)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tag_explorer_name_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RevisionAndTagEngine.curatedTagColors.forEach { colorArgb ->
                            val selected = selectedColorArgb == colorArgb
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 30.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorArgb))
                                    .clickable {
                                        haptics.performExpressiveTick()
                                        selectedColorArgb = colorArgb
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected color",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (editingTagId != null) {
                            TextButton(
                                onClick = {
                                    editingTagId = null
                                    tagName = ""
                                },
                            ) {
                                Text("Cancel")
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Button(
                            onClick = {
                                val cleaned = tagName.trim().removePrefix("#").trim()
                                if (cleaned.isNotEmpty()) {
                                    onUpsertTag(editingTagId, cleaned, selectedColorArgb)
                                    editingTagId = null
                                    tagName = ""
                                }
                            },
                            enabled = tagName.isNotBlank(),
                            shape = ExpressiveShapes.Pill,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("tag_explorer_save_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (editingTagId == null) "Add Tag" else "Update")
                        }
                    }
                }
            }

            ExpressiveSectionHeader(
                title = "Your Smart Tags",
                count = smartTags.size,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                smartTags.forEach { tag ->
                    val count = tagCounts[tag.id] ?: 0
                    val isFiltering = activeTagFilterId == tag.id
                    Surface(
                        onClick = {
                            haptics.performExpressiveTick()
                            onSelectTagFilter(if (isFiltering) null else tag.id)
                            onDismiss()
                        },
                        shape = ExpressiveShapes.ToolTile,
                        color = if (isFiltering) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isFiltering) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SmartTagPill(tag = tag, selected = isFiltering)
                                Text(
                                    text = "$count clip${if (count == 1) "" else "s"}",
                                    style = ClipVaultTextStyles.TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        editingTagId = tag.id
                                        tagName = tag.name
                                        selectedColorArgb = tag.colorArgb
                                    },
                                ) {
                                    Text("Edit")
                                }
                                IconButton(
                                    onClick = { onDeleteTag(tag.id) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Delete tag ${tag.name}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
