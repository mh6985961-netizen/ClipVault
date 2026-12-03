package com.example.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import com.example.domain.motion.SpringTokens
import com.example.ui.motion.SpringTransitions
import com.example.ui.motion.floatSpec
import com.example.ui.motion.intOffsetSpec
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.ui.text.style.TextOverflow
import com.example.domain.model.ClipDateFilter
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.QuickFilter
import com.example.domain.tools.SmartTag
import com.example.ui.components.ClipCardItem
import com.example.ui.components.ExpressiveEmptyState
import com.example.ui.components.ExpressiveSectionHeader
import com.example.ui.components.ExpressiveSkeletonCard
import com.example.ui.design.ExpressiveHeroVaultCard
import com.example.ui.design.FluidPullToCaptureContainer
import com.example.ui.design.VaultInsightsModalSheet
import com.example.ui.screens.clips.PendingSensitiveBanner
import com.example.ui.screens.clips.SmartTagExplorerSheet
import com.example.ui.screens.clips.SmartTagPill
import com.example.ui.state.ClipVaultEvent
import com.example.ui.state.ClipVaultUiState
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressiveAnimateItem
import com.example.ui.theme.performExpressiveTick

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: ClipVaultUiState,
    onEvent: (ClipVaultEvent) -> Unit,
    onOpenTools: () -> Unit,
    onOpenClipDetail: (ClipItem) -> Unit,
    onOpenClipEditor: (ClipItem?) -> Unit,
    onRequestMoveClips: (List<Long>) -> Unit,
    onOpenMergeQueue: (List<ClipItem>) -> Unit = {},
    onOpenSpotlight: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val extendedColors = ClipVaultThemeTokens.extendedColors
    val currentUiState by rememberUpdatedState(uiState)
    val listState = rememberLazyListState()

    var showCaptureInfoBanner by remember { mutableStateOf(false) }
    var showInsightsSheet by remember { mutableStateOf(false) }
    var showSortFilterSheet by remember { mutableStateOf(false) }
    var showTagExplorerSheet by remember { mutableStateOf(false) }

    val hasClipsInVault by remember {
        derivedStateOf { currentUiState.storageStats.totalClips > 0 }
    }
    val hasCustomSortOrDate by remember {
        derivedStateOf {
            currentUiState.dateFilter != ClipDateFilter.ALL_TIME ||
                currentUiState.sortOrder != ClipSortOrder.NEWEST ||
                currentUiState.activeTagFilterId != null
        }
    }
    val showHeroCard by remember {
        derivedStateOf {
            hasClipsInVault && !currentUiState.isMultiSelectActive && currentUiState.searchQuery.isBlank()
        }
    }
    val showQuickFilterStrip by remember {
        derivedStateOf {
            hasClipsInVault || currentUiState.hasActiveFilters
        }
    }
    val activeTag by remember {
        derivedStateOf {
            val tagId = currentUiState.activeTagFilterId
            if (tagId == null) null else currentUiState.smartTags.firstOrNull { it.id == tagId }
        }
    }
    val reducedMotion = uiState.preferences.reducedMotionEnabled
    val isMultiSelectActive = uiState.isMultiSelectActive
    val maskSensitivePreviews = uiState.preferences.maskSensitivePreviews

    FluidPullToCaptureContainer(
        enabled = !isMultiSelectActive,
        onCaptureTriggered = { onEvent(ClipVaultEvent.CaptureClipboard(isManual = true)) },
        modifier = modifier.fillMaxSize(),
    ) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .statusBarsPadding()
                .testTag("home_clip_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Calm Editorial Header or Multi-Select Action Bar
            item(key = "header", contentType = "header") {
                val itemPlacementMod = if (reducedMotion) {
                    Modifier
                } else {
                    Modifier.animateItem(
                        fadeInSpec = SpringTokens.AlphaGlide.floatSpec(),
                        placementSpec = SpringTokens.Gentle.intOffsetSpec(),
                        fadeOutSpec = SpringTokens.Snappy.floatSpec(),
                    )
                }
                AnimatedContent(
                    targetState = isMultiSelectActive,
                    contentKey = { it },
                    transitionSpec = ExpressiveMotion.expressiveTabTransition(reducedMotion = reducedMotion),
                    label = "home_header_mode",
                    modifier = itemPlacementMod,
                ) { multiSelect ->
                    if (multiSelect) {
                        val selectedClipsOrdered by remember {
                            derivedStateOf {
                                currentUiState.clips.filter { it.id in currentUiState.selectedClipIds }
                            }
                        }
                        MultiSelectTopBar(
                            selectedCount = uiState.selectedClipIds.size,
                            onClear = { onEvent(ClipVaultEvent.ClearSelection) },
                            onSelectAll = { onEvent(ClipVaultEvent.SelectAllVisible) },
                            onMergeOrQueue = {
                                if (selectedClipsOrdered.isNotEmpty()) {
                                    onOpenMergeQueue(selectedClipsOrdered)
                                }
                            },
                            onMoveSelected = { onRequestMoveClips(uiState.selectedClipIds.toList()) },
                            onDeleteSelected = { onEvent(ClipVaultEvent.DeleteSelectedClips) },
                        )
                    } else {
                        HomeIdentityHeader(
                            captureEnabled = uiState.preferences.autoCaptureEnabled,
                            captureOnlineColor = extendedColors.captureOnline,
                            capturePausedColor = extendedColors.capturePaused,
                            onCaptureStatusClick = { showCaptureInfoBanner = !showCaptureInfoBanner },
                            onOpenSpotlight = {
                                haptics.performExpressiveTick()
                                onOpenSpotlight()
                            },
                            onOpenInsights = { showInsightsSheet = true },
                        )
                    }
                }
            }

            // Expandable Android Foreground Clipboard Notice (toggled by tapping inline status dot)
            if (showCaptureInfoBanner) {
                item(key = "capture_info_banner", contentType = "capture_info_banner") {
                    val bannerMod = if (uiState.preferences.reducedMotionEnabled) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = SpringTokens.AlphaGlide.floatSpec(),
                                placementSpec = SpringTokens.Gentle.intOffsetSpec(),
                                fadeOutSpec = SpringTokens.Snappy.floatSpec(),
                            )
                    }
                    Surface(
                        shape = ExpressiveShapes.ClipCard,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = bannerMod,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Foreground Clipboard Capture",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.platform_clipboard_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = {
                                        onEvent(ClipVaultEvent.SetAutoCapture(!uiState.preferences.autoCaptureEnabled))
                                    },
                                ) {
                                    Text(
                                        if (uiState.preferences.autoCaptureEnabled) "Pause Auto-Capture" else "Enable Auto-Capture",
                                    )
                                }
                                TextButton(onClick = { showCaptureInfoBanner = false }) {
                                    Text("Got it")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Unified Search Bar with Integrated Sort & Date Filter Sheet Trigger
            item(key = "search_bar", contentType = "search_bar") {
                SearchBar(
                    inputField = {
                        SearchBarDefaults.InputField(
                            query = uiState.searchQuery,
                            onQueryChange = { onEvent(ClipVaultEvent.UpdateSearchQuery(it)) },
                            onSearch = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                            expanded = false,
                            onExpandedChange = { },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.search_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (uiState.searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { onEvent(ClipVaultEvent.UpdateSearchQuery("")) },
                                            modifier = Modifier.testTag("clear_search_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.cd_clear_search),
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(
                                            onClick = {
                                                haptics.performExpressiveTick()
                                                showSortFilterSheet = true
                                            },
                                            modifier = Modifier.testTag("open_sort_filter_sheet"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = "Sort and date filter",
                                                tint = if (hasCustomSortOrDate) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                        if (hasCustomSortOrDate) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 10.dp, end = 10.dp)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("home_search_input"),
                        )
                    },
                    expanded = false,
                    onExpandedChange = { },
                    shape = ExpressiveShapes.SearchBar,
                    colors = SearchBarDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = if (uiState.preferences.reducedMotionEnabled) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = SpringTokens.AlphaGlide.floatSpec(),
                                placementSpec = SpringTokens.Gentle.intOffsetSpec(),
                                fadeOutSpec = SpringTokens.Snappy.floatSpec(),
                            )
                    },
                    content = {},
                )
            }

            // 3. Streamlined Vault Summary Card (only when clips exist & not searching)
            if (showHeroCard) {
                item(key = "hero_vault_card", contentType = "hero_vault_card") {
                    val heroMod = if (uiState.preferences.reducedMotionEnabled) {
                        Modifier
                    } else {
                        Modifier.animateItem(
                            fadeInSpec = SpringTokens.AlphaGlide.floatSpec(),
                            placementSpec = SpringTokens.Gentle.intOffsetSpec(),
                            fadeOutSpec = SpringTokens.Snappy.floatSpec(),
                        )
                    }
                    Box(modifier = heroMod) {
                        ExpressiveHeroVaultCard(
                            stats = uiState.storageStats,
                            maxHistoryItems = uiState.preferences.maxHistoryItems,
                            clips = uiState.clips,
                            captureEnabled = uiState.preferences.autoCaptureEnabled,
                            appLockEnabled = uiState.preferences.appLockEnabled,
                            reducedMotion = uiState.preferences.reducedMotionEnabled,
                            onPasteNow = {
                                haptics.performExpressiveTick()
                                onEvent(ClipVaultEvent.CaptureClipboard(isManual = true))
                            },
                            onOpenInsights = { showInsightsSheet = true },
                        )
                    }
                }
            }

            // 4. Single Calm, Borderless Tonal Filter Strip (only shown once clips exist or filters active)
            if (showQuickFilterStrip) {
                item(key = "quick_filters", contentType = "quick_filters") {
                    val filterRowMod = if (uiState.preferences.reducedMotionEnabled) {
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = SpringTokens.AlphaGlide.floatSpec(),
                                placementSpec = SpringTokens.Gentle.intOffsetSpec(),
                                fadeOutSpec = SpringTokens.Snappy.floatSpec(),
                            )
                            .horizontalScroll(rememberScrollState())
                    }
                    Row(
                        modifier = filterRowMod,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Compact Smart Tag Explorer / Active Tag Filter Pill
                        val currentActiveTag = activeTag
                        val tagActive = currentActiveTag != null
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = if (currentActiveTag != null) {
                                Color(currentActiveTag.colorArgb)
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                            },
                            modifier = Modifier
                                .clip(ExpressiveShapes.Pill)
                                .clickable {
                                    haptics.performExpressiveTick()
                                    showTagExplorerSheet = true
                                }
                                .testTag("open_tag_explorer_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Label,
                                    contentDescription = "Smart Tags",
                                    tint = if (tagActive) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (currentActiveTag != null) "#${currentActiveTag.name}" else "Tags",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (tagActive) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }

                        QuickFilter.entries.forEach { filter ->
                            val selected = uiState.quickFilter == filter
                            val bg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                animationSpec = ExpressiveMotion.effectsSpring(),
                                label = "filter_pill_bg",
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = ExpressiveMotion.effectsSpring(),
                                label = "filter_pill_fg",
                            )
                            Surface(
                                shape = ExpressiveShapes.Pill,
                                color = bg,
                                modifier = Modifier
                                    .clip(ExpressiveShapes.Pill)
                                    .clickable {
                                        haptics.performExpressiveTick()
                                        onEvent(ClipVaultEvent.SelectQuickFilter(filter))
                                    }
                                    .testTag("quick_filter_${filter.name.lowercase()}"),
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Pending Sensitive Confirmation Banner
            if (uiState.pendingSensitiveClip != null) {
                item(key = "pending_sensitive", contentType = "pending_sensitive") {
                    PendingSensitiveBanner(
                        pending = uiState.pendingSensitiveClip,
                        onSaveAnyway = { onEvent(ClipVaultEvent.ConfirmPendingSensitive) },
                        onDiscard = { onEvent(ClipVaultEvent.DismissPendingSensitive) },
                    )
                }
            }

            // 5. Loading Skeletons / Calm Empty State / Clip Feed
            when {
                uiState.isLoading -> {
                    items(
                        count = 4,
                        key = { "skeleton_$it" },
                        contentType = { "skeleton" },
                    ) {
                        ExpressiveSkeletonCard()
                    }
                }
                uiState.clips.isEmpty() -> {
                    item(key = "empty_state", contentType = "empty_state") {
                        if (uiState.hasActiveFilters) {
                            ExpressiveEmptyState(
                                title = stringResource(R.string.empty_search_title),
                                description = stringResource(R.string.empty_search_body),
                                icon = Icons.Rounded.Search,
                                primaryActionLabel = "Clear Filters",
                                onPrimaryAction = { onEvent(ClipVaultEvent.ClearAllFilters) },
                            )
                        } else {
                            ExpressiveEmptyState(
                                title = stringResource(R.string.empty_vault_title),
                                description = stringResource(R.string.empty_vault_body),
                                illustrationRes = R.drawable.img_empty_vault,
                                illustrationContentDescription = stringResource(R.string.cd_empty_vault_art),
                                primaryActionLabel = "Paste Clipboard",
                                onPrimaryAction = { onEvent(ClipVaultEvent.CaptureClipboard(isManual = true)) },
                                secondaryActionLabel = "New Clip",
                                onSecondaryAction = { onOpenClipEditor(null) },
                            )
                        }
                    }
                }
                else -> {
                    items(
                        items = uiState.clips,
                        key = { it.id },
                        contentType = { it.type },
                    ) { clip ->
                        val clipTags by remember(clip.id) {
                            derivedStateOf { currentUiState.tagsForClip(clip.id) }
                        }
                        val revisionCount by remember(clip.id) {
                            derivedStateOf { currentUiState.revisionsForClip(clip.id).size }
                        }
                        val isClipSelected by remember(clip.id) {
                            derivedStateOf { clip.id in currentUiState.selectedClipIds }
                        }
                        ClipCardItem(
                            clip = clip,
                            isSelected = isClipSelected,
                            isMultiSelectActive = isMultiSelectActive,
                            maskSensitivePreviews = maskSensitivePreviews,
                            tags = clipTags,
                            revisionCount = revisionCount,
                            onTagClick = { clickedTag ->
                                val nextId = if (currentUiState.activeTagFilterId == clickedTag.id) null else clickedTag.id
                                onEvent(ClipVaultEvent.SelectTagFilter(nextId))
                            },
                            onClick = {
                                if (currentUiState.isMultiSelectActive) {
                                    onEvent(ClipVaultEvent.ToggleClipSelection(clip.id))
                                } else {
                                    onOpenClipDetail(clip)
                                }
                            },
                            onLongClick = { onEvent(ClipVaultEvent.ToggleClipSelection(clip.id)) },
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
    }
    }

    if (showInsightsSheet) {
        VaultInsightsModalSheet(
            clips = uiState.clips,
            stats = uiState.storageStats,
            onCopyClip = { onEvent(ClipVaultEvent.CopyClip(it)) },
            onDismiss = { showInsightsSheet = false },
        )
    }

    if (showSortFilterSheet) {
        HomeSortAndDateSheet(
            selectedDate = uiState.dateFilter,
            selectedSort = uiState.sortOrder,
            smartTags = uiState.smartTags,
            selectedTagId = uiState.activeTagFilterId,
            onSelectDate = { onEvent(ClipVaultEvent.SelectDateFilter(it)) },
            onSelectSort = { onEvent(ClipVaultEvent.SelectSortOrder(it)) },
            onSelectTag = { onEvent(ClipVaultEvent.SelectTagFilter(it)) },
            onOpenTagExplorer = {
                showSortFilterSheet = false
                showTagExplorerSheet = true
            },
            onReset = {
                onEvent(ClipVaultEvent.SelectDateFilter(ClipDateFilter.ALL_TIME))
                onEvent(ClipVaultEvent.SelectSortOrder(ClipSortOrder.NEWEST))
                onEvent(ClipVaultEvent.SelectTagFilter(null))
            },
            onDismiss = { showSortFilterSheet = false },
        )
    }

    if (showTagExplorerSheet) {
        SmartTagExplorerSheet(
            smartTags = uiState.smartTags,
            clipTagMap = uiState.clipTagMap,
            activeTagFilterId = uiState.activeTagFilterId,
            onSelectTagFilter = { onEvent(ClipVaultEvent.SelectTagFilter(it)) },
            onUpsertTag = { id, name, color ->
                onEvent(ClipVaultEvent.UpsertSmartTag(id, name, color))
            },
            onDeleteTag = { onEvent(ClipVaultEvent.DeleteSmartTag(it)) },
            onDismiss = { showTagExplorerSheet = false },
        )
    }
}

@Composable
private fun HomeIdentityHeader(
    captureEnabled: Boolean,
    captureOnlineColor: Color,
    capturePausedColor: Color,
    onCaptureStatusClick: () -> Unit,
    onOpenSpotlight: () -> Unit,
    onOpenInsights: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(ExpressiveShapes.SquircleBadge)
                .clickable(onClick = onCaptureStatusClick)
                .testTag("capture_status_pill"),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (captureEnabled) captureOnlineColor else capturePausedColor),
                )
                Text(
                    text = stringResource(if (captureEnabled) R.string.capture_active else R.string.capture_paused),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                onClick = onOpenSpotlight,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_spotlight_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Spotlight Command Palette",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Surface(
                onClick = onOpenInsights,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_insights_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = "Vault Insights",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HomeSortAndDateSheet(
    selectedDate: ClipDateFilter,
    selectedSort: ClipSortOrder,
    smartTags: List<SmartTag>,
    selectedTagId: String?,
    onSelectDate: (ClipDateFilter) -> Unit,
    onSelectSort: (ClipSortOrder) -> Unit,
    onSelectTag: (String?) -> Unit,
    onOpenTagExplorer: () -> Unit,
    onReset: () -> Unit,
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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("home_sort_filter_sheet"),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Sort & Filter",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (selectedDate != ClipDateFilter.ALL_TIME || selectedSort != ClipSortOrder.NEWEST || selectedTagId != null) {
                    TextButton(onClick = onReset) {
                        Text("Reset")
                    }
                }
            }

            if (smartTags.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpressiveSectionHeader(
                        title = "Smart Tags",
                        trailing = {
                            TextButton(onClick = onOpenTagExplorer) {
                                Text("Manage Tags")
                            }
                        },
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        smartTags.forEach { tag ->
                            val isSelected = selectedTagId == tag.id
                            SmartTagPill(
                                tag = tag,
                                selected = isSelected,
                                onClick = {
                                    onSelectTag(if (isSelected) null else tag.id)
                                },
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveSectionHeader(title = "Timeframe")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ClipDateFilter.entries.forEach { df ->
                        FilterChip(
                            selected = selectedDate == df,
                            onClick = { onSelectDate(df) },
                            shape = ExpressiveShapes.Pill,
                            label = { Text(df.label) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExpressiveSectionHeader(title = "Sort Order")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ClipSortOrder.entries.forEach { order ->
                        FilterChip(
                            selected = selectedSort == order,
                            onClick = { onSelectSort(order) },
                            shape = ExpressiveShapes.Pill,
                            label = { Text(order.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiSelectTopBar(
    selectedCount: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onMergeOrQueue: () -> Unit,
    onMoveSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
) {
    Surface(
        shape = ExpressiveShapes.HeroBanner,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("multi_select_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("multi_select_clear"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Exit selection",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = "$selectedCount selected",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSelectAll,
                    modifier = Modifier.testTag("multi_select_all"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SelectAll,
                        contentDescription = "Select all",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(
                    onClick = onMergeOrQueue,
                    modifier = Modifier.testTag("multi_select_merge_queue"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MergeType,
                        contentDescription = "Merge clips or open paste queue",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(
                    onClick = onMoveSelected,
                    modifier = Modifier.testTag("multi_select_move"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                        contentDescription = "Move selected to collection",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(
                    onClick = onDeleteSelected,
                    modifier = Modifier.testTag("multi_select_delete"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete selected",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
