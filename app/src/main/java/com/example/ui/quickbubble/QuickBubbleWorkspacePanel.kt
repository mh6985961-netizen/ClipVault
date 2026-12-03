package com.example.ui.quickbubble

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.motion.SpringTokens
import com.example.domain.quickbubble.BubbleCaptureFeedback
import com.example.domain.quickbubble.ClipRowFeedbackKind
import com.example.domain.quickbubble.QuickBubbleAnimationIntensity
import com.example.domain.quickbubble.QuickBubbleEdge
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.domain.quickbubble.QuickBubbleSection
import com.example.domain.quickbubble.QuickBubbleSectionLogic
import com.example.domain.quickbubble.QuickBubbleWorkspaceNotice
import com.example.ui.motion.floatSpec
import com.example.ui.motion.intOffsetSpec
import com.example.ui.motion.toComposeSpring
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.performExpressiveTick
import kotlinx.coroutines.delay

private sealed interface ActiveClipOverlay {
    data object None : ActiveClipOverlay
    data class ContextMenu(val clip: ClipItem) : ActiveClipOverlay
    data class FullViewer(val clip: ClipItem) : ActiveClipOverlay
    data class InlineEditor(val clip: ClipItem) : ActiveClipOverlay
    data class MoveToCollection(val clip: ClipItem) : ActiveClipOverlay
}

/**
 * Compact floating clipboard workspace matching the reference layout geometry:
 * - Left main clipboard content area (compact header + scrollable clips/collections + inline search)
 * - Right vertical navigation rail (4 customizable icon shortcuts, no cluttered text labels)
 * - Overlapping circular floating handle anchored on the bottom-right edge for collapse & press-and-hold save
 *
 * Styled 100% with ClipVault's Material 3 Expressive theme tokens (solid tonal surfaces, zero glassmorphism).
 */
@Composable
fun QuickBubbleWorkspacePanel(
    recentClips: List<ClipItem>,
    pinnedClips: List<ClipItem>,
    favoriteClips: List<ClipItem>,
    collections: List<ClipCollection>,
    bubblePrefs: QuickBubblePreferences,
    themeMode: ThemeMode,
    maskSensitivePreviews: Boolean,
    reducedMotion: Boolean,
    captureFeedback: BubbleCaptureFeedback,
    workspaceNotice: QuickBubbleWorkspaceNotice?,
    feedbackClipId: Long,
    feedbackKind: ClipRowFeedbackKind?,
    onCollapse: () -> Unit,
    onLongPressCapture: () -> Unit,
    onDragPanel: (Float, Float) -> Unit,
    onDragPanelStart: () -> Unit = {},
    onDragPanelEnd: () -> Unit = {},
    onFocusInputNeeded: (Boolean) -> Unit,
    onDirectPasteClip: (ClipItem) -> Unit,
    onCopyOnlyClip: (ClipItem) -> Unit,
    onDismissNotice: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onTogglePin: (ClipItem) -> Unit,
    onToggleFavorite: (ClipItem) -> Unit,
    onUpdateClipContent: (ClipItem, String) -> Unit,
    onMoveClipToCollection: (ClipItem, Long?) -> Unit,
    onDeleteClip: (ClipItem) -> Unit,
    onOpenMainApp: () -> Unit,
    onOpenBubbleSettings: () -> Unit,
    onPauseBubble: () -> Unit,
    onSectionSelected: (com.example.domain.quickbubble.QuickBubbleSection) -> Unit = {},
    dockedEdge: QuickBubbleEdge = QuickBubbleEdge.RIGHT,
    handleOffsetYDp: Float? = null,
    isHandleAtTopPocket: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val railSections = remember(bubblePrefs.sectionOrder, bubblePrefs.enabledSections) {
        bubblePrefs.activeRailSections
    }

    var selectedSection by remember(railSections, bubblePrefs.defaultSection) {
        mutableStateOf(
            QuickBubbleSectionLogic.resolveDefaultSection(bubblePrefs.defaultSection, railSections),
        )
    }
    var selectedCollectionId by remember { mutableStateOf<Long?>(null) }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var activeOverlay by remember { mutableStateOf<ActiveClipOverlay>(ActiveClipOverlay.None) }

    // Preserve scroll position independently per section
    val sectionScrollStates = remember { mutableStateMapOf<QuickBubbleSection, LazyListState>() }
    val currentListState = sectionScrollStates.getOrPut(selectedSection) { LazyListState() }

    val focusRequester = remember { FocusRequester() }
    val needsKeyboardFocus = searchActive || activeOverlay is ActiveClipOverlay.InlineEditor
    LaunchedEffect(needsKeyboardFocus) {
        onFocusInputNeeded(needsKeyboardFocus)
        if (searchActive) {
            delay(60)
            runCatching { focusRequester.requestFocus() }
        }
    }
    DisposableEffect(Unit) {
        onDispose { onFocusInputNeeded(false) }
    }

    val currentRecentClips by rememberUpdatedState(recentClips)
    val currentPinnedClips by rememberUpdatedState(pinnedClips)
    val currentFavoriteClips by rememberUpdatedState(favoriteClips)

    val displayedClips by remember {
        derivedStateOf {
            QuickBubbleSectionLogic.filterClipsForSection(
                section = selectedSection,
                recentClips = currentRecentClips,
                pinnedClips = currentPinnedClips,
                favoriteClips = currentFavoriteClips,
                selectedCollectionId = selectedCollectionId,
                searchQuery = searchQuery,
            )
        }
    }

    val isDarkAppearance = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val useReduced = reducedMotion || bubblePrefs.animationIntensity == QuickBubbleAnimationIntensity.MINIMAL
    val handleOverlapProtrusion = 12.dp

    val surfaceEdgePaddingModifier = if (dockedEdge == QuickBubbleEdge.LEFT) {
        Modifier.padding(start = handleOverlapProtrusion)
    } else {
        Modifier.padding(end = handleOverlapProtrusion)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("qb_expanded_workspace"),
    ) {
        // Main Floating Workspace Panel (compact M3 Expressive surface, leaves room on docked edge for corner handle)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = bubblePrefs.panelOpacity),
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
            ),
            modifier = Modifier
                .fillMaxSize()
                .then(surfaceEdgePaddingModifier),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (dockedEdge == QuickBubbleEdge.LEFT) 8.dp else 10.dp,
                        end = if (dockedEdge == QuickBubbleEdge.LEFT) 10.dp else 8.dp,
                        top = 8.dp,
                        bottom = 8.dp,
                    ),
            ) {
                // Compact Top Header (draggable to reposition workspace)
                QuickBubbleWorkspaceHeader(
                    searchActive = searchActive,
                    searchQuery = searchQuery,
                    focusRequester = focusRequester,
                    isDarkAppearance = isDarkAppearance,
                    overflowExpanded = overflowMenuExpanded,
                    onSearchToggle = { enable ->
                        if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                        searchActive = enable
                        if (!enable) searchQuery = ""
                    },
                    onSearchQueryChange = { searchQuery = it },
                    onOverflowToggle = { overflowMenuExpanded = it },
                    onOpenMainApp = {
                        overflowMenuExpanded = false
                        onOpenMainApp()
                    },
                    onOpenSettings = {
                        overflowMenuExpanded = false
                        onOpenBubbleSettings()
                    },
                    onPauseBubble = {
                        overflowMenuExpanded = false
                        onPauseBubble()
                    },
                    onCollapse = {
                        overflowMenuExpanded = false
                        onCollapse()
                    },
                    onDragPanel = onDragPanel,
                    onDragPanelStart = onDragPanelStart,
                    onDragPanelEnd = onDragPanelEnd,
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Body: Clipboard Workspace + Compact Vertical Navigation Rail (wraps 4 icons tightly with zero dead space)
                val navigationRailBlock: @Composable (Modifier) -> Unit = { railModifier ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.82f),
                        border = BorderStroke(
                            width = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        ),
                        modifier = railModifier
                            .width(48.dp)
                            .testTag("qb_navigation_rail"),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            railSections.forEach { section ->
                                val isSelected = selectedSection == section
                                QuickBubbleRailButton(
                                    section = section,
                                    selected = isSelected,
                                    reducedMotion = useReduced,
                                    onClick = {
                                        if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                                        selectedSection = section
                                        onSectionSelected(section)
                                        if (section != QuickBubbleSection.COLLECTIONS) {
                                            selectedCollectionId = null
                                        }
                                        activeOverlay = ActiveClipOverlay.None
                                    },
                                )
                            }
                        }
                    }
                }

                val railAlignment = if (isHandleAtTopPocket) Alignment.Bottom else Alignment.Top

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (dockedEdge == QuickBubbleEdge.LEFT) {
                        navigationRailBlock(Modifier.align(railAlignment))
                    }

                    // Main Content Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        when (val overlay = activeOverlay) {
                            is ActiveClipOverlay.ContextMenu -> {
                                QuickBubbleClipActionMenuOverlay(
                                    clip = overlay.clip,
                                    onDismiss = { activeOverlay = ActiveClipOverlay.None },
                                    onTogglePin = {
                                        if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                                        onTogglePin(overlay.clip)
                                        activeOverlay = ActiveClipOverlay.None
                                    },
                                    onToggleFavorite = {
                                        if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                                        onToggleFavorite(overlay.clip)
                                        activeOverlay = ActiveClipOverlay.None
                                    },
                                    onEdit = {
                                        activeOverlay = ActiveClipOverlay.InlineEditor(overlay.clip)
                                    },
                                    onMoveToCollection = {
                                        activeOverlay = ActiveClipOverlay.MoveToCollection(overlay.clip)
                                    },
                                    onViewFull = {
                                        activeOverlay = ActiveClipOverlay.FullViewer(overlay.clip)
                                    },
                                    onDelete = {
                                        if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                                        onDeleteClip(overlay.clip)
                                        activeOverlay = ActiveClipOverlay.None
                                    },
                                )
                            }

                            is ActiveClipOverlay.FullViewer -> {
                                QuickBubbleFullViewerOverlay(
                                    clip = overlay.clip,
                                    onCopy = {
                                        if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                                        onCopyOnlyClip(overlay.clip)
                                        activeOverlay = ActiveClipOverlay.None
                                    },
                                    onEdit = {
                                        activeOverlay = ActiveClipOverlay.InlineEditor(overlay.clip)
                                    },
                                    onBack = { activeOverlay = ActiveClipOverlay.None },
                                )
                            }

                            is ActiveClipOverlay.InlineEditor -> {
                                QuickBubbleInlineEditorOverlay(
                                    clip = overlay.clip,
                                    onSave = { updatedText ->
                                        if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                                        onUpdateClipContent(overlay.clip, updatedText)
                                        activeOverlay = ActiveClipOverlay.None
                                    },
                                    onCancel = { activeOverlay = ActiveClipOverlay.None },
                                )
                            }

                            is ActiveClipOverlay.MoveToCollection -> {
                                QuickBubbleMoveCollectionOverlay(
                                    clip = overlay.clip,
                                    collections = collections,
                                    onSelectCollection = { targetId ->
                                        if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                                        onMoveClipToCollection(overlay.clip, targetId)
                                        activeOverlay = ActiveClipOverlay.None
                                    },
                                    onCancel = { activeOverlay = ActiveClipOverlay.None },
                                )
                            }

                            ActiveClipOverlay.None -> {
                                AnimatedContent(
                                    targetState = Pair(selectedSection, selectedCollectionId),
                                    contentKey = { it },
                                    transitionSpec = {
                                        if (useReduced) {
                                            fadeIn(SpringTokens.ReducedMotion.floatSpec()) togetherWith
                                                fadeOut(SpringTokens.ReducedMotion.floatSpec())
                                        } else {
                                            (fadeIn(SpringTokens.AlphaGlide.floatSpec()) +
                                                slideInVertically(SpringTokens.Snappy.intOffsetSpec()) { it / 14 }) togetherWith
                                                (fadeOut(SpringTokens.Snappy.floatSpec()) +
                                                    slideOutVertically(SpringTokens.Snappy.intOffsetSpec()) { -it / 18 })
                                        }
                                    },
                                    label = "qb_section_content",
                                    modifier = Modifier.fillMaxSize(),
                                ) { (activeSection, activeColId) ->
                                    if (activeSection == QuickBubbleSection.COLLECTIONS && activeColId == null && searchQuery.isBlank()) {
                                        // Collections Overview
                                        if (collections.isEmpty()) {
                                            QuickBubbleEmptySectionState(
                                                title = "No collections yet",
                                                subtitle = "Create folders in ClipVault to organize clips here",
                                            )
                                        } else {
                                            LazyColumn(
                                                state = currentListState,
                                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                                contentPadding = PaddingValues(bottom = 8.dp),
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .testTag("qb_collections_list"),
                                            ) {
                                                items(
                                                    items = collections,
                                                    key = { it.id },
                                                    contentType = { "qb_collection_row" },
                                                ) { collection ->
                                                    QuickBubbleCollectionRow(
                                                        collection = collection,
                                                        onClick = {
                                                            if (bubblePrefs.hapticsEnabled) haptics.performExpressiveTick()
                                                            selectedCollectionId = collection.id
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            // Back bar when inside a specific collection
                                            if (activeSection == QuickBubbleSection.COLLECTIONS && activeColId != null) {
                                                val colName = collections.firstOrNull { it.id == activeColId }?.name ?: "Collection"
                                                Surface(
                                                    onClick = { selectedCollectionId = null },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(bottom = 6.dp),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                            contentDescription = "All collections",
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                        Text(
                                                            text = colName,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }

                                            if (displayedClips.isEmpty()) {
                                                QuickBubbleEmptySectionState(
                                                    title = if (searchQuery.isNotBlank()) {
                                                        "No matching clips"
                                                    } else {
                                                        "No ${activeSection.label.lowercase()} clips"
                                                    },
                                                    subtitle = if (searchQuery.isNotBlank()) {
                                                        "Try a different word or clear search"
                                                    } else {
                                                        "Press and hold the floating bubble to save copied items"
                                                    },
                                                )
                                            } else {
                                                LazyColumn(
                                                    state = currentListState,
                                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                                    contentPadding = PaddingValues(bottom = 8.dp),
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .testTag("qb_clips_list_${activeSection.key}"),
                                                ) {
                                                    items(
                                                        items = displayedClips,
                                                        key = { it.id },
                                                        contentType = { it.type },
                                                    ) { clip ->
                                                        QuickBubbleClipRow(
                                                            clip = clip,
                                                            feedbackKind = if (feedbackClipId == clip.id) feedbackKind else null,
                                                            showTimestamp = bubblePrefs.showTimestamps,
                                                            maskSensitive = maskSensitivePreviews,
                                                            hapticsEnabled = bubblePrefs.hapticsEnabled,
                                                            longPressDurationMs = bubblePrefs.longPressDurationMs,
                                                            onDirectPasteClick = { onDirectPasteClip(clip) },
                                                            onCopyOnlyLongPress = { onCopyOnlyClip(clip) },
                                                            onOpenOptionsMenu = {
                                                                activeOverlay = ActiveClipOverlay.ContextMenu(clip)
                                                            },
                                                            reducedMotion = useReduced,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compact, non-disruptive Direct Paste / Copy / Fallback feedback pill
                        androidx.compose.animation.AnimatedVisibility(
                            visible = workspaceNotice != null && activeOverlay == ActiveClipOverlay.None,
                            enter = if (useReduced) {
                                fadeIn(SpringTokens.ReducedMotion.floatSpec())
                            } else {
                                fadeIn(SpringTokens.AlphaGlide.floatSpec()) +
                                    slideInVertically(SpringTokens.Snappy.intOffsetSpec()) { it / 2 }
                            },
                            exit = if (useReduced) {
                                fadeOut(SpringTokens.ReducedMotion.floatSpec())
                            } else {
                                fadeOut(SpringTokens.Snappy.floatSpec()) +
                                    slideOutVertically(SpringTokens.Snappy.intOffsetSpec()) { it / 2 }
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            workspaceNotice?.let { notice ->
                                QuickBubbleWorkspaceNoticePill(
                                    notice = notice,
                                    onEnableAccessibility = onOpenAccessibilitySettings,
                                    onDismiss = onDismissNotice,
                                )
                            }
                        }
                    }

                    if (dockedEdge == QuickBubbleEdge.RIGHT) {
                        navigationRailBlock(Modifier.align(railAlignment))
                    }
                }
            }
        }

        // C. Overlapping Circular Floating Handle anchored at the exact vertical offset (`handleOffsetYDp`)
        // of the collapsed bubble & TransformOrigin.
        // Single-tap collapses workspace; Press-and-Hold captures clipboard directly!
        val handleBoxModifier = when {
            handleOffsetYDp != null && dockedEdge == QuickBubbleEdge.LEFT ->
                Modifier
                    .align(Alignment.TopStart)
                    .padding(top = handleOffsetYDp.coerceAtLeast(0f).dp, start = 0.dp)
            handleOffsetYDp != null ->
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = handleOffsetYDp.coerceAtLeast(0f).dp, end = 0.dp)
            dockedEdge == QuickBubbleEdge.LEFT ->
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 0.dp, start = 0.dp)
            else ->
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 0.dp, end = 0.dp)
        }

        Box(modifier = handleBoxModifier) {
            QuickBubbleHandleOrb(
                sizeDp = bubblePrefs.bubbleSize.diameterDp,
                isExpanded = true,
                isDarkAppearance = isDarkAppearance,
                longPressDurationMs = bubblePrefs.longPressDurationMs,
                hapticsEnabled = bubblePrefs.hapticsEnabled,
                captureFeedback = captureFeedback,
                onSingleTap = onCollapse,
                onLongPressSave = onLongPressCapture,
                onDragDelta = null,
                onDragEnd = null,
                dockedEdge = dockedEdge,
                reducedMotion = useReduced,
                modifier = Modifier.testTag("qb_expanded_handle"),
            )
        }
    }
}

@Composable
private fun QuickBubbleWorkspaceHeader(
    searchActive: Boolean,
    searchQuery: String,
    focusRequester: FocusRequester,
    isDarkAppearance: Boolean,
    overflowExpanded: Boolean,
    onSearchToggle: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOverflowToggle: (Boolean) -> Unit,
    onOpenMainApp: () -> Unit,
    onOpenSettings: () -> Unit,
    onPauseBubble: () -> Unit,
    onCollapse: () -> Unit,
    onDragPanel: (Float, Float) -> Unit,
    onDragPanelStart: () -> Unit,
    onDragPanelEnd: () -> Unit,
) {
    val latestOnDragPanel by rememberUpdatedState(onDragPanel)
    val latestOnDragPanelStart by rememberUpdatedState(onDragPanelStart)
    val latestOnDragPanelEnd by rememberUpdatedState(onDragPanelEnd)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { latestOnDragPanelStart() },
                    onDragEnd = { latestOnDragPanelEnd() },
                    onDragCancel = { latestOnDragPanelEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestOnDragPanel(dragAmount.x, dragAmount.y)
                    },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (searchActive) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search clips & folders…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val focusManager = LocalFocusManager.current
                        val keyboardController = LocalSoftwareKeyboardController.current
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                },
                            ),
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("qb_search_input"),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (searchQuery.isNotEmpty()) {
                                onSearchQueryChange("")
                            } else {
                                onSearchToggle(false)
                            }
                        },
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("qb_search_clear"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear or close search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        } else {
            // ClipVault brand origami badge + title
            val badgeContext = LocalContext.current
            val badgeRes = if (isDarkAppearance) R.drawable.ic_preview_dark_ref else R.drawable.ic_preview_light_ref
            val badgeRequest = remember(badgeContext, badgeRes) {
                ImageRequest.Builder(badgeContext)
                    .data(badgeRes)
                    .size(128, 128)
                    .precision(Precision.INEXACT)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = badgeRequest,
                contentDescription = "ClipVault",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                    ),
            )
            Text(
                text = "ClipVault",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Compact Search Action
            Surface(
                onClick = { onSearchToggle(true) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("qb_search_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search clips",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Compact Overflow Menu
        Box {
            Surface(
                onClick = { onOverflowToggle(true) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("qb_overflow_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Workspace options",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            DropdownMenu(
                expanded = overflowExpanded,
                onDismissRequest = { onOverflowToggle(false) },
            ) {
                DropdownMenuItem(
                    text = { Text("Open ClipVault") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    onClick = onOpenMainApp,
                )
                DropdownMenuItem(
                    text = { Text("Quick Bubble settings") },
                    leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    onClick = onOpenSettings,
                )
                DropdownMenuItem(
                    text = { Text("Pause bubble") },
                    leadingIcon = { Icon(Icons.Rounded.PauseCircleOutline, contentDescription = null) },
                    onClick = onPauseBubble,
                )
                DropdownMenuItem(
                    text = { Text("Collapse") },
                    leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                    onClick = onCollapse,
                )
            }
        }
    }
}

@Composable
private fun QuickBubbleRailButton(
    section: QuickBubbleSection,
    selected: Boolean,
    reducedMotion: Boolean = false,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
        },
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.toComposeSpring() else SpringTokens.Snappy.toComposeSpring(),
        label = "qb_rail_bg_${section.key}",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.toComposeSpring() else SpringTokens.Snappy.toComposeSpring(),
        label = "qb_rail_fg_${section.key}",
    )
    val scaleState = animateFloatAsState(
        targetValue = if (selected) 1.04f else 0.96f,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else SpringTokens.Bouncy.floatSpec(),
        label = "qb_rail_scale_${section.key}",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
        } else {
            null
        },
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .semantics { contentDescription = "${section.label} section" }
            .testTag("qb_rail_${section.key}"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = quickBubbleSectionIcon(section, selected),
                contentDescription = section.label,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun QuickBubbleEmptySectionState(
    title: String,
    subtitle: String,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QuickBubbleWorkspaceNoticePill(
    notice: QuickBubbleWorkspaceNotice,
    onEnableAccessibility: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extendedColors = ClipVaultThemeTokens.extendedColors
    val pastedGreen = extendedColors.semanticSuccess
    val bgColor = when (notice.kind) {
        ClipRowFeedbackKind.PASTED -> pastedGreen
        ClipRowFeedbackKind.COPIED -> MaterialTheme.colorScheme.inverseSurface
        ClipRowFeedbackKind.FALLBACK_COPIED -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fgColor = when (notice.kind) {
        ClipRowFeedbackKind.PASTED -> extendedColors.onSemanticSuccess
        ClipRowFeedbackKind.COPIED -> MaterialTheme.colorScheme.inverseOnSurface
        ClipRowFeedbackKind.FALLBACK_COPIED -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val icon = when (notice.kind) {
        ClipRowFeedbackKind.PASTED -> Icons.Rounded.ContentPasteGo
        ClipRowFeedbackKind.COPIED -> Icons.Rounded.Check
        ClipRowFeedbackKind.FALLBACK_COPIED -> Icons.Rounded.ContentCopy
    }

    Surface(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        shadowElevation = 4.dp,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("qb_workspace_notice"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = notice.message,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = fgColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (notice.offerEnableAccessibility) {
                Surface(
                    onClick = onEnableAccessibility,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("qb_notice_enable_a11y"),
                ) {
                    Text(
                        text = "Enable",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

fun quickBubbleSectionIcon(section: QuickBubbleSection, selected: Boolean): ImageVector = when (section) {
    QuickBubbleSection.PINNED -> if (selected) Icons.Rounded.PushPin else Icons.Outlined.PushPin
    QuickBubbleSection.RECENT -> if (selected) Icons.Rounded.Schedule else Icons.Outlined.Schedule
    QuickBubbleSection.FAVORITES -> if (selected) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
    QuickBubbleSection.COLLECTIONS -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
    QuickBubbleSection.LINKS -> if (selected) Icons.Rounded.Link else Icons.Outlined.Link
    QuickBubbleSection.CODE -> if (selected) Icons.Rounded.Code else Icons.Outlined.Code
    QuickBubbleSection.IMAGES -> if (selected) Icons.Rounded.Image else Icons.Outlined.Image
}
