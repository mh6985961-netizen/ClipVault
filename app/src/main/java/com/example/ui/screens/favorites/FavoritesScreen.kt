package com.example.ui.screens.favorites

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ClipItem
import com.example.ui.components.ClipCardItem
import com.example.ui.components.ExpressiveEmptyState
import com.example.ui.design.ExpressiveHeaderCircleButton
import com.example.ui.design.ExpressiveScreenHeader
import com.example.ui.design.LocalReducedMotion
import com.example.ui.design.SavedShowcaseHeroCard
import com.example.ui.design.VisualPinboardClipCard
import com.example.ui.state.ClipVaultEvent
import com.example.ui.state.ClipVaultUiState
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.expressiveAnimateItem
import com.example.ui.theme.performExpressiveTick

private enum class SavedTab(val label: String) {
    ALL("All Saved"),
    PINNED("Pinned"),
    FAVORITES("Favorites"),
}

@Composable
fun FavoritesScreen(
    uiState: ClipVaultUiState,
    onEvent: (ClipVaultEvent) -> Unit,
    onOpenClipDetail: (ClipItem) -> Unit,
    onOpenClipEditor: (ClipItem) -> Unit,
    onRequestMoveClips: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val maskSensitivePreviews = uiState.preferences.maskSensitivePreviews
    val currentUiState by rememberUpdatedState(uiState)
    val listState = rememberLazyListState()
    var selectedTab by rememberSaveable { mutableStateOf(SavedTab.ALL) }
    var pinboardMode by rememberSaveable { mutableStateOf(false) }

    val allSaved by remember {
        derivedStateOf {
            (currentUiState.pinnedClips + currentUiState.favoriteClips)
                .distinctBy { it.id }
                .sortedWith(compareByDescending<ClipItem> { it.isPinned }.thenByDescending { it.updatedAt })
        }
    }

    val displayedClips by remember {
        derivedStateOf {
            when (selectedTab) {
                SavedTab.PINNED -> currentUiState.pinnedClips
                SavedTab.FAVORITES -> currentUiState.favoriteClips
                SavedTab.ALL -> allSaved
            }
        }
    }

    val spotlightClip by remember {
        derivedStateOf {
            allSaved.maxWithOrNull(compareBy<ClipItem> { it.copyCount }.thenBy { it.updatedAt })
        }
    }

    val pinboardRows by remember {
        derivedStateOf {
            displayedClips.chunked(2)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .statusBarsPadding()
                .testTag("favorites_clip_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Calm Editorial Header + List / Visual Pinboard Layout Toggle
            item(key = "saved_header", contentType = "saved_header") {
                ExpressiveScreenHeader(
                    title = "Pinned & Favorites",
                    subtitle = if (pinboardMode) "Visual pinboard gallery" else "Instant access to your essential clips",
                    trailing = {
                        ExpressiveHeaderCircleButton(
                            icon = if (pinboardMode) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                            contentDescription = if (pinboardMode) "Switch to editorial list" else "Switch to visual pinboard",
                            highlighted = pinboardMode,
                            onClick = {
                                haptics.performExpressiveTick()
                                pinboardMode = !pinboardMode
                            },
                            testTag = "saved_layout_toggle",
                        )
                    },
                )
            }

            // 2. Dual Concentric Arc Showcase Hero + 1-Tap Spotlight Copy
            item(key = "saved_showcase_hero", contentType = "saved_showcase_hero") {
                SavedShowcaseHeroCard(
                    pinnedCount = uiState.pinnedClips.size,
                    favoriteCount = uiState.favoriteClips.size,
                    totalVaultClips = uiState.storageStats.totalClips,
                    spotlightClip = spotlightClip,
                    maskSensitivePreviews = uiState.preferences.maskSensitivePreviews,
                    onCopySpotlight = { clip -> onEvent(ClipVaultEvent.CopyClip(clip)) },
                )
            }

            // 3. Calm Borderless Tonal Pill Switcher (matches Dashboard rhythm)
            item(key = "saved_pill_strip", contentType = "saved_pill_strip") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("saved_segmented_buttons"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SavedTab.entries.forEach { tab ->
                        val selected = selectedTab == tab
                        val count = when (tab) {
                            SavedTab.ALL -> allSaved.size
                            SavedTab.PINNED -> uiState.pinnedClips.size
                            SavedTab.FAVORITES -> uiState.favoriteClips.size
                        }
                        val bg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            animationSpec = ExpressiveMotion.effectsSpring(),
                            label = "saved_tab_bg",
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = ExpressiveMotion.effectsSpring(),
                            label = "saved_tab_fg",
                        )
                        Surface(
                            shape = ExpressiveShapes.Pill,
                            color = bg,
                            modifier = Modifier
                                .clip(ExpressiveShapes.Pill)
                                .clickable {
                                    haptics.performExpressiveTick()
                                    selectedTab = tab
                                }
                                .testTag("saved_tab_${tab.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                when (tab) {
                                    SavedTab.PINNED -> Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    SavedTab.FAVORITES -> Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    SavedTab.ALL -> Unit
                                }
                                Text(
                                    text = if (count > 0) "${tab.label} · $count" else tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Empty State / 2-Column Visual Pinboard / Swipeable Editorial List
            if (displayedClips.isEmpty()) {
                item(key = "saved_empty", contentType = "saved_empty") {
                    ExpressiveEmptyState(
                        title = stringResource(R.string.empty_favorites_title),
                        description = stringResource(R.string.empty_favorites_body),
                        icon = if (selectedTab == SavedTab.PINNED) Icons.Rounded.PushPin else Icons.Rounded.Star,
                    )
                }
            } else if (pinboardMode) {
                items(
                    items = pinboardRows,
                    key = { row -> "pinboard_row_${row.first().id}" },
                    contentType = { "pinboard_row" },
                ) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .expressiveAnimateItem(this, reducedMotion),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { clip ->
                            VisualPinboardClipCard(
                                clip = clip,
                                maskSensitivePreviews = maskSensitivePreviews,
                                onClick = { onOpenClipDetail(clip) },
                                onLongClick = { onRequestMoveClips(listOf(clip.id)) },
                                onCopy = { onEvent(ClipVaultEvent.CopyClip(clip)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(
                    items = displayedClips,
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
}
