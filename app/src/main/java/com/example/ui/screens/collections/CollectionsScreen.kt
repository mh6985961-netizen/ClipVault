package com.example.ui.screens.collections

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.model.CollectionIcons
import com.example.ui.components.ClipCardItem
import com.example.ui.components.ExpressiveEmptyState
import com.example.ui.components.collectionIconForKey
import com.example.ui.design.ArchivalFolderTabShape
import com.example.ui.design.CollectionDetailAtelierHero
import com.example.ui.design.CollectionsAtelierHeroCard
import com.example.ui.design.ExpressiveCollectionFolderCard
import com.example.ui.design.ExpressiveHeaderCircleButton
import com.example.ui.design.ExpressiveScreenHeader
import com.example.ui.design.LocalReducedMotion
import com.example.ui.design.ScallopedMedallionShape
import com.example.ui.state.ClipVaultEvent
import com.example.ui.state.ClipVaultUiState
import com.example.ui.theme.ClipVaultTextStyles
import com.example.ui.theme.CuratedCollectionColors
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.expressiveAnimateItem
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.performExpressiveTick
import kotlinx.coroutines.flow.Flow

@Composable
fun CollectionsScreen(
    uiState: ClipVaultUiState,
    observeCollectionClips: (Long) -> Flow<List<ClipItem>>,
    onEvent: (ClipVaultEvent) -> Unit,
    onOpenClipDetail: (ClipItem) -> Unit,
    onOpenClipEditor: (ClipItem?, Long?) -> Unit,
    onRequestMoveClips: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentUiState by rememberUpdatedState(uiState)
    var activeCollectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingCollection by remember { mutableStateOf<ClipCollection?>(null) }
    var deletingCollection by remember { mutableStateOf<ClipCollection?>(null) }

    val activeCollection by remember {
        derivedStateOf {
            currentUiState.collections.firstOrNull { it.id == activeCollectionId }
        }
    }

    if (activeCollection != null) {
        BackHandler { activeCollectionId = null }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = activeCollection,
            contentKey = { it?.id },
            transitionSpec = ExpressiveMotion.expressiveTabTransition(),
            label = "collections_mode",
        ) { selectedCol ->
            if (selectedCol == null) {
                CollectionsOverview(
                    collections = uiState.collections,
                    totalVaultClips = uiState.storageStats.totalClips,
                    onOpenCollection = { activeCollectionId = it.id },
                    onCreateCollection = {
                        editingCollection = null
                        showEditorSheet = true
                    },
                    onEditCollection = {
                        editingCollection = it
                        showEditorSheet = true
                    },
                    onDeleteCollection = { deletingCollection = it },
                )
            } else {
                val collectionClips by remember(selectedCol.id) {
                    observeCollectionClips(selectedCol.id)
                }.collectAsStateWithLifecycle(initialValue = emptyList())

                CollectionDetailView(
                    collection = selectedCol,
                    clips = collectionClips,
                    uiState = uiState,
                    onBack = { activeCollectionId = null },
                    onAddClipToCollection = { onOpenClipEditor(null, selectedCol.id) },
                    onEditCollection = {
                        editingCollection = selectedCol
                        showEditorSheet = true
                    },
                    onEvent = onEvent,
                    onOpenClipDetail = onOpenClipDetail,
                    onOpenClipEditor = { clip -> onOpenClipEditor(clip, selectedCol.id) },
                    onRequestMoveClips = onRequestMoveClips,
                )
            }
        }
    }

    if (showEditorSheet) {
        CollectionEditorSheet(
            editing = editingCollection,
            onDismiss = { showEditorSheet = false },
            onSave = { name, iconKey, colorArgb ->
                val current = editingCollection
                if (current == null) {
                    onEvent(ClipVaultEvent.CreateCollection(name, iconKey, colorArgb))
                } else {
                    onEvent(ClipVaultEvent.UpdateCollection(current.id, name, iconKey, colorArgb))
                }
            },
        )
    }

    deletingCollection?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCollection = null },
            shape = ExpressiveShapes.HeroBanner,
            title = { Text("Delete \"${target.name}\"?") },
            text = {
                Text(
                    "Clips inside this collection will remain safely in your Vault and simply be unassigned from this folder.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEvent(ClipVaultEvent.DeleteCollection(target.id))
                        if (activeCollectionId == target.id) activeCollectionId = null
                        deletingCollection = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    shape = ExpressiveShapes.Pill,
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCollection = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun CollectionsOverview(
    collections: List<ClipCollection>,
    totalVaultClips: Int,
    onOpenCollection: (ClipCollection) -> Unit,
    onCreateCollection: () -> Unit,
    onEditCollection: (ClipCollection) -> Unit,
    onDeleteCollection: (ClipCollection) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val currentCollections by rememberUpdatedState(collections)
    val gridState = rememberLazyGridState()
    val totalFiledClips by remember {
        derivedStateOf { currentCollections.sumOf { it.clipCount } }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 156.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .statusBarsPadding()
            .testTag("collections_grid"),
    ) {
        item(
            key = "collections_header",
            span = { GridItemSpan(maxLineSpan) },
            contentType = "collections_header",
        ) {
            ExpressiveScreenHeader(
                title = stringResource(R.string.nav_collections),
                subtitle = "Curated folders for projects, snippets & research",
                trailing = {
                    ExpressiveHeaderCircleButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "New Collection",
                        highlighted = true,
                        onClick = {
                            haptics.performExpressiveTick()
                            onCreateCollection()
                        },
                        testTag = "collections_header_new_button",
                    )
                },
            )
        }

        item(
            key = "collections_hero",
            span = { GridItemSpan(maxLineSpan) },
            contentType = "collections_hero",
        ) {
            CollectionsAtelierHeroCard(
                collections = collections,
                totalVaultClips = totalVaultClips,
                onCreateCollection = {
                    haptics.performExpressiveTick()
                    onCreateCollection()
                },
            )
        }

        if (collections.isEmpty()) {
            item(
                key = "collections_empty",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "collections_empty",
            ) {
                ExpressiveEmptyState(
                    title = stringResource(R.string.empty_collections_title),
                    description = stringResource(R.string.empty_collections_body),
                    icon = Icons.Rounded.FolderOpen,
                    primaryActionLabel = "Create Collection",
                    onPrimaryAction = onCreateCollection,
                )
            }
        } else {
            items(
                items = collections,
                key = { it.id },
                contentType = { "collection_folder_card" },
            ) { collection ->
                ExpressiveCollectionFolderCard(
                    collection = collection,
                    totalFiledClips = totalFiledClips,
                    onClick = { onOpenCollection(collection) },
                    onEdit = { onEditCollection(collection) },
                    onDelete = { onDeleteCollection(collection) },
                )
            }
        }
    }
}

@Composable
private fun CollectionDetailView(
    collection: ClipCollection,
    clips: List<ClipItem>,
    uiState: ClipVaultUiState,
    onBack: () -> Unit,
    onAddClipToCollection: () -> Unit,
    onEditCollection: () -> Unit,
    onEvent: (ClipVaultEvent) -> Unit,
    onOpenClipDetail: (ClipItem) -> Unit,
    onOpenClipEditor: (ClipItem) -> Unit,
    onRequestMoveClips: (List<Long>) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val maskSensitivePreviews = uiState.preferences.maskSensitivePreviews
    val currentUiState by rememberUpdatedState(uiState)
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .statusBarsPadding()
            .testTag("collection_detail_list"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "collection_detail_header", contentType = "collection_detail_header") {
            CollectionDetailAtelierHero(
                collection = collection,
                clipCount = clips.size,
                onBack = onBack,
                onEditCollection = onEditCollection,
                onAddClipToCollection = onAddClipToCollection,
            )
        }

        if (clips.isEmpty()) {
            item(key = "collection_empty", contentType = "collection_empty") {
                ExpressiveEmptyState(
                    title = "Empty Collection",
                    description = "Create a clip directly inside \"${collection.name}\" or move existing clips here from your Vault.",
                    icon = collectionIconForKey(collection.iconKey),
                    primaryActionLabel = "Add Clip Here",
                    onPrimaryAction = onAddClipToCollection,
                )
            }
        } else {
            items(
                items = clips,
                key = { it.id },
                contentType = { it.type },
            ) { clip ->
                val clipTags by remember(clip.id) {
                    derivedStateOf { currentUiState.tagsForClip(clip.id) }
                }
                val revisionCount by remember(clip.id) {
                    derivedStateOf { currentUiState.revisionsForClip(clip.id).size }
                }
                ClipCardItem(
                    clip = clip,
                    isSelected = false,
                    isMultiSelectActive = false,
                    maskSensitivePreviews = maskSensitivePreviews,
                    tags = clipTags,
                    revisionCount = revisionCount,
                    onClick = { onOpenClipDetail(clip) },
                    onLongClick = { onRequestMoveClips(listOf(clip.id)) },
                    onCopy = { onEvent(ClipVaultEvent.CopyClip(clip)) },
                    onTogglePin = { onEvent(ClipVaultEvent.TogglePin(clip)) },
                    onToggleFavorite = { onEvent(ClipVaultEvent.ToggleFavorite(clip)) },
                    onEdit = { onOpenClipEditor(clip) },
                    onMoveToCollection = { onRequestMoveClips(listOf(clip.id)) },
                    onOpenInTools = { onEvent(ClipVaultEvent.SendClipToTools(clip)) },
                    onShare = { onEvent(ClipVaultEvent.ShareClip(clip)) },
                    onDelete = { onEvent(ClipVaultEvent.DeleteClip(clip.id)) },
                    modifier = Modifier.expressiveAnimateItem(this, reducedMotion),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CollectionEditorSheet(
    editing: ClipCollection?,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorArgb: Long) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
    var iconKey by rememberSaveable(editing?.id) { mutableStateOf(editing?.iconKey ?: CollectionIcons.FOLDER) }
    var colorArgb by rememberSaveable(editing?.id) {
        mutableLongStateOf(editing?.colorArgb ?: CuratedCollectionColors.first())
    }
    val accent = Color(colorArgb)
    val previewShape = remember { ArchivalFolderTabShape(cornerRadius = 22.dp, tabHeight = 10.dp, tabWidthFraction = 0.42f) }
    val medallionShape = remember { ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.08f) }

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (editing == null) "New Collection" else "Edit Collection",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Live Sculpted Folder Preview
            Surface(
                shape = previewShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.36f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithCache {
                            val previewBrush = Brush.horizontalGradient(
                                colors = listOf(accent.copy(alpha = 0.14f), Color.Transparent),
                            )
                            onDrawBehind {
                                drawRect(brush = previewBrush)
                            }
                        }
                        .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(medallionShape)
                            .background(accent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = collectionIconForKey(iconKey),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name.ifBlank { "Untitled Folder" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Live archival folder preview",
                            style = ClipVaultTextStyles.TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Collection name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("collection_name_input"),
            )

            Text(
                text = "Icon",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CollectionIcons.allKeys.forEach { key ->
                    val selected = iconKey == key
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(ExpressiveShapes.SquircleIcon)
                            .background(
                                if (selected) accent.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                                shape = ExpressiveShapes.SquircleIcon,
                            )
                            .clickable {
                                haptics.performExpressiveTick()
                                iconKey = key
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = collectionIconForKey(key),
                            contentDescription = key,
                            tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Text(
                text = "Color",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CuratedCollectionColors.forEach { argb ->
                    val selected = colorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape,
                            )
                            .clickable {
                                haptics.performExpressiveTick()
                                colorArgb = argb
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected color",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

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
                        if (name.isNotBlank()) {
                            onSave(name.trim(), iconKey, colorArgb)
                            onDismiss()
                        }
                    },
                    enabled = name.isNotBlank(),
                    shape = ExpressiveShapes.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("collection_save_button"),
                ) {
                    Text(if (editing == null) "Create" else "Save")
                }
            }
        }
    }
}
