package com.example.ui.screens.clips

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.clipboard.ContentClassifier
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.model.PendingSensitiveClip
import com.example.domain.model.countWords
import com.example.domain.tools.ContextualClipAction
import com.example.domain.tools.RevisionAndTagEngine
import com.example.domain.tools.SmartTag
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveTypeBadge
import com.example.ui.components.clipTypeVisual
import com.example.ui.components.collectionIconForKey
import com.example.ui.components.formatExactTimestamp
import com.example.ui.state.StringListSaver
import com.example.ui.state.boundedStringSaver
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ExpressiveShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun PendingSensitiveBanner(
    pending: PendingSensitiveClip,
    onSaveAnyway: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = ClipVaultThemeTokens.extendedColors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_sensitive_banner"),
        shape = ExpressiveShapes.ClipCard,
        color = extended.sensitiveContainer,
        border = BorderStroke(1.dp, extended.onSensitiveContainer.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = stringResource(R.string.cd_sensitive_badge),
                    tint = extended.onSensitiveContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sensitive_banner_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = extended.onSensitiveContainer,
                    )
                    Text(
                        text = "${pending.reason} · Not saved yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.onSensitiveContainer.copy(alpha = 0.85f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onDiscard,
                    shape = ExpressiveShapes.Pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.onSensitiveContainer,
                        contentColor = extended.sensitiveContainer,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sensitive_discard_button"),
                ) {
                    Text(stringResource(R.string.sensitive_action_dismiss))
                }
                OutlinedButton(
                    onClick = onSaveAnyway,
                    shape = ExpressiveShapes.Pill,
                    border = BorderStroke(1.dp, extended.onSensitiveContainer.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sensitive_save_button"),
                ) {
                    Text(
                        text = stringResource(R.string.sensitive_action_save),
                        color = extended.onSensitiveContainer,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClipDetailModalSheet(
    clip: ClipItem,
    maskSensitivePreviews: Boolean,
    allSmartTags: List<SmartTag> = emptyList(),
    assignedTagIds: List<String> = emptyList(),
    revisionCount: Int = 0,
    contextualActions: List<ContextualClipAction> = emptyList(),
    onContextualAction: (ContextualClipAction) -> Unit = {},
    onToggleTag: (String) -> Unit = {},
    onOpenRevisionHistory: () -> Unit = {},
    onOpenFocusReader: () -> Unit = {},
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToCollection: () -> Unit,
    onOpenInTools: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val typeVisual = clipTypeVisual(clip.type)
    val extended = ClipVaultThemeTokens.extendedColors
    var revealSensitive by remember(clip.id) { mutableStateOf(!maskSensitivePreviews) }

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
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header Badges
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveTypeBadge(
                    label = clip.type.label,
                    icon = typeVisual.icon,
                    containerColor = typeVisual.containerColor,
                    contentColor = typeVisual.contentColor,
                )
                if (!clip.collectionName.isNullOrBlank()) {
                    ExpressiveTypeBadge(
                        label = clip.collectionName,
                        icon = collectionIconForKey(clip.collectionIconKey.orEmpty()),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (clip.isSensitive) {
                    ExpressiveTypeBadge(
                        label = clip.sensitiveReason ?: "Sensitive",
                        icon = Icons.Rounded.Shield,
                        containerColor = extended.sensitiveContainer,
                        contentColor = extended.onSensitiveContainer,
                    )
                }
            }

            if (clip.title.isNotBlank()) {
                Text(
                    text = clip.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Image preview if image clip
            if (clip.type == ClipType.IMAGE && !clip.imageUri.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    AsyncImage(
                        model = clip.imageUri,
                        contentDescription = clip.title.ifBlank { "Clip image" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                    )
                }
            }

            // Full Content Block
            Surface(
                shape = ExpressiveShapes.ClipCard,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val sensitiveDetector = remember { SensitiveContentDetector() }
                    val displayed = remember(clip.id, clip.isSensitive, clip.content, clip.sensitiveReason, revealSensitive) {
                        if (clip.isSensitive && !revealSensitive) {
                            sensitiveDetector.maskPreview(clip.content, clip.sensitiveReason)
                        } else {
                            clip.content
                        }
                    }
                    SelectionContainer {
                        Text(
                            text = displayed,
                            style = if (clip.type == ClipType.CODE || clip.type == ClipType.LINK || (clip.isSensitive && !revealSensitive)) {
                                ClipVaultTextStyles.MonoClipBody
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (clip.isSensitive) {
                        TextButton(
                            onClick = { revealSensitive = !revealSensitive },
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Icon(
                                imageVector = if (revealSensitive) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (revealSensitive) "Mask sensitive content" else "Reveal full content")
                        }
                    }
                }
            }

            // Contextual Smart Actions (URL, Clean URL, Domain, Email, Phone, JSON, Markdown)
            if (contextualActions.isNotEmpty()) {
                ContextualSmartActionsStrip(
                    actions = contextualActions,
                    onActionClick = onContextualAction,
                )
            }

            // Smart Tags Quick Toggle Row
            if (allSmartTags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveSectionHeader(title = "Smart Tags")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        allSmartTags.forEach { tag ->
                            val isAssigned = tag.id in assignedTagIds
                            SmartTagPill(
                                tag = tag,
                                selected = isAssigned,
                                onClick = { onToggleTag(tag.id) },
                            )
                        }
                    }
                }
            }

            // Metadata Metrics Strip + Revision History Trigger
            Surface(
                shape = ExpressiveShapes.ToolTile,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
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
                            text = "${clip.characterCount} chars · ${clip.wordCount} words",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Copied ${clip.copyCount}×",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "Captured ${formatExactTimestamp(clip.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (clip.updatedAt != clip.createdAt || revisionCount > 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Updated ${formatExactTimestamp(clip.updatedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onOpenRevisionHistory,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("detail_open_revisions_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (revisionCount > 0) "History ($revisionCount)" else "History",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            // Primary CTA Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onCopy()
                        onDismiss()
                    },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_copy_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Copy", maxLines = 1, softWrap = false)
                }
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onEdit()
                    },
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_edit_button"),
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Edit")
                }
            }

            // Secondary Action Chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = onOpenFocusReader,
                    shape = ExpressiveShapes.Pill,
                    label = { Text("Focus Reader") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("detail_focus_reader_button"),
                )
                AssistChip(
                    onClick = onTogglePin,
                    shape = ExpressiveShapes.Pill,
                    label = { Text(if (clip.isPinned) "Unpin" else "Pin") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (clip.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                AssistChip(
                    onClick = onToggleFavorite,
                    shape = ExpressiveShapes.Pill,
                    label = { Text(if (clip.isFavorite) "Favorited" else "Favorite") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (clip.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                AssistChip(
                    onClick = onOpenRevisionHistory,
                    shape = ExpressiveShapes.Pill,
                    label = {
                        Text(if (revisionCount > 0) "Revisions ($revisionCount)" else "Revisions")
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
                AssistChip(
                    onClick = {
                        onDismiss()
                        onMoveToCollection()
                    },
                    shape = ExpressiveShapes.Pill,
                    label = { Text("Collection") },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
                AssistChip(
                    onClick = {
                        onDismiss()
                        onOpenInTools()
                    },
                    shape = ExpressiveShapes.Pill,
                    label = { Text("Open in Tools") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
                AssistChip(
                    onClick = {
                        onDismiss()
                        onShare()
                    },
                    shape = ExpressiveShapes.Pill,
                    label = { Text("Share") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
                AssistChip(
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    shape = ExpressiveShapes.Pill,
                    label = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClipEditorModalSheet(
    editingClip: ClipItem?,
    collections: List<ClipCollection>,
    defaultCollectionId: Long?,
    smartTags: List<SmartTag> = emptyList(),
    initialTagIds: List<String> = emptyList(),
    onCreateTag: (name: String, colorArgb: Long) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        content: String,
        type: ClipType,
        collectionId: Long?,
        isPinned: Boolean,
        isFavorite: Boolean,
        tagIds: List<String>,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val classifier = remember { ContentClassifier() }
    val boundedTextSaver = remember { boundedStringSaver() }

    var title by rememberSaveable(editingClip?.id) { mutableStateOf(editingClip?.title.orEmpty()) }
    var content by rememberSaveable(editingClip?.id, stateSaver = boundedTextSaver) {
        mutableStateOf(editingClip?.content.orEmpty())
    }
    var selectedType by rememberSaveable(editingClip?.id) { mutableStateOf(editingClip?.type ?: ClipType.TEXT) }
    var manuallySelectedType by rememberSaveable(editingClip?.id) { mutableStateOf(editingClip != null) }
    var selectedCollectionId by rememberSaveable(editingClip?.id) {
        mutableStateOf(editingClip?.collectionId ?: defaultCollectionId)
    }
    var isPinned by rememberSaveable(editingClip?.id) { mutableStateOf(editingClip?.isPinned ?: false) }
    var isFavorite by rememberSaveable(editingClip?.id) { mutableStateOf(editingClip?.isFavorite ?: false) }
    var selectedTagIds by rememberSaveable(editingClip?.id, stateSaver = StringListSaver) {
        mutableStateOf(initialTagIds)
    }
    var newTagDraft by rememberSaveable { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    var detectedType by remember(editingClip?.id) {
        mutableStateOf(editingClip?.type ?: ClipType.TEXT)
    }
    var wordCount by remember(editingClip?.id) {
        mutableIntStateOf(editingClip?.wordCount ?: 0)
    }

    LaunchedEffect(content, manuallySelectedType) {
        val snapshot = content
        if (snapshot.isEmpty()) {
            wordCount = 0
            if (!manuallySelectedType) detectedType = ClipType.TEXT
            return@LaunchedEffect
        }
        delay(80L)
        val classifyNeeded = !manuallySelectedType
        val (computedWords, computedType) = withContext(Dispatchers.Default) {
            countWords(snapshot) to if (classifyNeeded) classifier.classify(snapshot) else selectedType
        }
        wordCount = computedWords
        if (!manuallySelectedType) {
            detectedType = computedType
        }
    }

    val effectiveType = if (manuallySelectedType) selectedType else detectedType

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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (editingClip == null) "New Clip" else "Edit Clip",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input"),
            )

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Clip content") },
                minLines = 4,
                maxLines = 10,
                shape = RoundedCornerShape(18.dp),
                supportingText = {
                    Text(
                        text = "${content.length} chars · $wordCount words · Detected: ${effectiveType.label}",
                        style = ClipVaultTextStyles.TabularMetricSmall,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_content_input"),
            )

            // Type Selector
            Text(
                text = "Content Type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(ClipType.TEXT, ClipType.LINK, ClipType.EMAIL, ClipType.PHONE, ClipType.CODE).forEach { type ->
                    val active = effectiveType == type
                    FilterChip(
                        selected = active,
                        onClick = {
                            selectedType = type
                            manuallySelectedType = true
                        },
                        shape = ExpressiveShapes.Pill,
                        label = { Text(type.label) },
                        leadingIcon = if (active) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        },
                    )
                }
            }

            // Collection Picker
            if (collections.isNotEmpty()) {
                Text(
                    text = "Collection",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                        val active = selectedCollectionId == collection.id
                        FilterChip(
                            selected = active,
                            onClick = { selectedCollectionId = collection.id },
                            shape = ExpressiveShapes.Pill,
                            label = { Text(collection.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(collection.colorArgb)),
                                )
                            },
                        )
                    }
                }
            }

            // Smart Tags Picker
            if (smartTags.isNotEmpty()) {
                Text(
                    text = "Smart Tags",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    smartTags.forEach { tag ->
                        val active = tag.id in selectedTagIds
                        SmartTagPill(
                            tag = tag,
                            selected = active,
                            onClick = {
                                selectedTagIds = if (active) selectedTagIds - tag.id else selectedTagIds + tag.id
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
                        placeholder = { Text("Create new #tag…") },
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
                        Text("Add")
                    }
                }
            }

            // Pin & Favorite Toggles
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilterChip(
                    selected = isPinned,
                    onClick = { isPinned = !isPinned },
                    shape = ExpressiveShapes.Pill,
                    label = { Text("Pin to top") },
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (!isSaving && content.isNotBlank()) {
                            isSaving = true
                            onSave(
                                title.trim(),
                                content,
                                effectiveType,
                                selectedCollectionId,
                                isPinned,
                                isFavorite,
                                selectedTagIds,
                            )
                            onDismiss()
                        }
                    },
                    enabled = content.isNotBlank() && !isSaving,
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_save_button"),
                ) {
                    Text(if (editingClip == null) "Save Clip" else "Update Clip")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToCollectionSheet(
    title: String,
    collections: List<ClipCollection>,
    onSelectCollection: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))

            Surface(
                onClick = {
                    onSelectCollection(null)
                    onDismiss()
                },
                shape = ExpressiveShapes.ToolTile,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Remove from collection",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            HorizontalDivider()

            collections.forEach { collection ->
                Surface(
                    onClick = {
                        onSelectCollection(collection.id)
                        onDismiss()
                    },
                    shape = ExpressiveShapes.ToolTile,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("move_target_collection_${collection.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(ExpressiveShapes.SquircleBadge)
                                    .background(Color(collection.colorArgb).copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = collectionIconForKey(collection.iconKey),
                                    contentDescription = null,
                                    tint = Color(collection.colorArgb),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = collection.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "${collection.clipCount}",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
