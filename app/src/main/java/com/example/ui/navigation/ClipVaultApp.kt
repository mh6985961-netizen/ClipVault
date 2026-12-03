package com.example.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import com.example.ui.motion.SpringTransitions
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.tools.AutoRoutingEngine
import com.example.domain.tools.ClipMergeAndActionsEngine
import com.example.domain.tools.ContextualActionKind
import com.example.domain.tools.DevCodecAndCryptoEngine
import com.example.domain.tools.QrCodeGenerator
import com.example.domain.tools.RevisionAndTagEngine
import com.example.domain.tools.SnippetTemplateEngine
import com.example.domain.tools.SpotlightCommandId
import com.example.domain.tools.TextTransformEngine
import androidx.compose.runtime.CompositionLocalProvider
import com.example.ui.design.ExpressiveFloatingNavigationDock
import com.example.ui.design.ExpressiveMorphingSpeedDialFab
import com.example.ui.design.FluidDynamicIslandToast
import com.example.ui.design.FluidToastMessage
import com.example.ui.design.LocalReducedMotion
import com.example.ui.design.VaultAmbientBackdrop
import com.example.ui.design.fluidDirectionalTabTransition
import com.example.ui.design.inferFluidToastKind
import com.example.ui.screens.clips.ClipDetailModalSheet
import com.example.ui.screens.clips.ClipEditorModalSheet
import com.example.ui.screens.clips.ClipFocusReaderOverlay
import com.example.ui.screens.clips.ClipRevisionHistorySheet
import com.example.ui.screens.clips.FluidSpotlightPaletteOverlay
import com.example.ui.screens.clips.MoveToCollectionSheet
import com.example.ui.screens.clips.MultiClipMergeAndQueueSheet
import com.example.ui.screens.clips.SharedCaptureReviewSheet
import com.example.ui.screens.collections.CollectionsScreen
import com.example.ui.screens.favorites.FavoritesScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.onboarding.ExpressiveOnboardingOverlay
import com.example.ui.screens.tools.ClipboardToolsScreen
import com.example.ui.state.ClipVaultEffect
import com.example.ui.state.ClipVaultEvent
import com.example.ui.state.ClipVaultViewModel
import com.example.ui.theme.ClipVaultTheme
import com.example.ui.theme.ExpressiveMotion

enum class ClipVaultDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    COLLECTIONS("collections", R.string.nav_collections, Icons.Rounded.Folder, Icons.Outlined.Folder),
    FAVORITES("favorites", R.string.nav_favorites, Icons.Rounded.Star, Icons.Outlined.StarBorder),
    TOOLS("tools", R.string.nav_tools, Icons.Rounded.Build, Icons.Outlined.Build),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
}

@Composable
fun ClipVaultApp(
    viewModel: ClipVaultViewModel,
    readClipboardText: () -> String?,
    transformEngine: TextTransformEngine,
    devCodecEngine: DevCodecAndCryptoEngine,
    snippetTemplateEngine: SnippetTemplateEngine,
    autoRoutingEngine: AutoRoutingEngine,
    revisionAndTagEngine: RevisionAndTagEngine = remember { RevisionAndTagEngine() },
    clipMergeAndActionsEngine: ClipMergeAndActionsEngine = remember { ClipMergeAndActionsEngine() },
    qrCodeGenerator: QrCodeGenerator,
    openSettingsTrigger: Boolean = false,
    settingsContent: @Composable (Modifier) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUiState by rememberUpdatedState(uiState)
    ReportDrawnWhen { !currentUiState.isLoading }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var currentDestination by rememberSaveable { mutableStateOf(ClipVaultDestination.HOME) }
    LaunchedEffect(openSettingsTrigger) {
        if (openSettingsTrigger) {
            currentDestination = ClipVaultDestination.SETTINGS
        }
    }
    var speedDialExpanded by remember { mutableStateOf(false) }
    BackHandler(enabled = speedDialExpanded) {
        speedDialExpanded = false
    }
    BackHandler(enabled = !speedDialExpanded && currentDestination != ClipVaultDestination.HOME) {
        currentDestination = ClipVaultDestination.HOME
    }
    var activeDetailClipId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activeRevisionClipId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingClip by remember { mutableStateOf<ClipItem?>(null) }
    var editorDefaultCollectionId by remember { mutableStateOf<Long?>(null) }
    var pendingMoveClipIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var mergeQueueClips by remember { mutableStateOf<List<ClipItem>>(emptyList()) }
    var pendingToolsText by remember { mutableStateOf<String?>(null) }
    var pendingToolsTabKey by remember { mutableStateOf<String?>(null) }
    var showSpotlightPalette by remember { mutableStateOf(false) }
    var activeFocusClipId by rememberSaveable { mutableStateOf<Long?>(null) }
    var fallbackOpenedClip by remember { mutableStateOf<ClipItem?>(null) }
    var activeIslandToast by remember { mutableStateOf<FluidToastMessage?>(null) }
    var toastSeq by remember { mutableStateOf(0L) }

    val quickPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onEvent(ClipVaultEvent.CreateImageClip(uri))
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ClipVaultEffect.ShowSnackbar -> {
                    toastSeq += 1L
                    activeIslandToast = FluidToastMessage(
                        id = toastSeq,
                        text = effect.message,
                        kind = inferFluidToastKind(effect.message),
                    )
                }
                is ClipVaultEffect.ShareContent -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, effect.title)
                        putExtra(Intent.EXTRA_TEXT, effect.text)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Share clip"))
                    }
                }
                is ClipVaultEffect.OpenInTools -> {
                    pendingToolsText = effect.text
                    currentDestination = ClipVaultDestination.TOOLS
                }
            }
        }
    }

    val activeDetailClip by remember {
        derivedStateOf {
            activeDetailClipId?.let { id ->
                currentUiState.clips.firstOrNull { it.id == id }
                    ?: currentUiState.pinnedClips.firstOrNull { it.id == id }
                    ?: currentUiState.favoriteClips.firstOrNull { it.id == id }
                    ?: fallbackOpenedClip?.takeIf { it.id == id }
            }
        }
    }

    val activeRevisionClip by remember {
        derivedStateOf {
            activeRevisionClipId?.let { id ->
                currentUiState.clips.firstOrNull { it.id == id }
                    ?: currentUiState.pinnedClips.firstOrNull { it.id == id }
                    ?: currentUiState.favoriteClips.firstOrNull { it.id == id }
                    ?: fallbackOpenedClip?.takeIf { it.id == id }
            }
        }
    }

    val activeFocusClip by remember {
        derivedStateOf {
            activeFocusClipId?.let { id ->
                currentUiState.clips.firstOrNull { it.id == id }
                    ?: currentUiState.pinnedClips.firstOrNull { it.id == id }
                    ?: currentUiState.favoriteClips.firstOrNull { it.id == id }
                    ?: fallbackOpenedClip?.takeIf { it.id == id }
            }
        }
    }

    val onOpenToolsCallback = remember { { currentDestination = ClipVaultDestination.TOOLS } }
    val onOpenClipDetailCallback = remember {
        { clip: ClipItem ->
            fallbackOpenedClip = clip
            activeDetailClipId = clip.id
        }
    }
    val onOpenHomeClipEditorCallback = remember {
        { clip: ClipItem? ->
            editingClip = clip
            editorDefaultCollectionId = clip?.collectionId ?: currentUiState.preferences.defaultCollectionId
            showEditorSheet = true
        }
    }
    val onOpenCollectionClipEditorCallback = remember {
        { clip: ClipItem?, defaultColId: Long? ->
            editingClip = clip
            editorDefaultCollectionId = defaultColId
            showEditorSheet = true
        }
    }
    val onOpenFavoriteClipEditorCallback = remember {
        { clip: ClipItem ->
            editingClip = clip
            editorDefaultCollectionId = clip.collectionId
            showEditorSheet = true
        }
    }
    val onRequestMoveClipsCallback = remember { { ids: List<Long> -> pendingMoveClipIds = ids } }
    val onOpenMergeQueueCallback = remember { { selected: List<ClipItem> -> mergeQueueClips = selected } }
    val onOpenSpotlightCallback = remember { { showSpotlightPalette = true } }
    val onToolsInitialTextConsumedCallback = remember {
        {
            pendingToolsText = null
            pendingToolsTabKey = null
        }
    }

    CompositionLocalProvider(LocalReducedMotion provides uiState.preferences.reducedMotionEnabled) {
    ClipVaultTheme(
        themeMode = uiState.preferences.themeMode,
        colorSource = uiState.preferences.colorSource,
        accentPalette = uiState.preferences.accentPalette,
        dynamicColor = uiState.preferences.dynamicColorEnabled,
        customSeedHue = uiState.preferences.customSeedHue,
        cardDensity = uiState.preferences.cardDensity,
    ) {
        if (!uiState.preferences.hasCompletedOnboarding) {
            if (!uiState.isLoading) {
                ExpressiveOnboardingOverlay(
                    preferences = uiState.preferences,
                    onEvent = viewModel::onEvent,
                    onFinished = { viewModel.onEvent(ClipVaultEvent.CompleteOnboarding) },
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                )
            }
            return@ClipVaultTheme
        }

        VaultAmbientBackdrop(
            reducedMotion = uiState.preferences.reducedMotionEnabled,
            surfaceStyle = uiState.preferences.surfaceStyle,
        ) {
            val useNavRail = LocalConfiguration.current.screenWidthDp >= 680
            Box(modifier = Modifier.fillMaxSize()) {

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                        ) {
                            ClipVaultDestination.entries.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        speedDialExpanded = false
                                        currentDestination = dest
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag("nav_${dest.route}"),
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        val density = LocalDensity.current
                        val imeInsets = WindowInsets.ime
                        val isImeVisible by remember(density, imeInsets) {
                            derivedStateOf { imeInsets.getBottom(density) > 0 }
                        }
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.padding(bottom = if (useNavRail || isImeVisible) 12.dp else 84.dp),
                                )
                            },
                        ) { innerPadding ->
                            val tabStateHolder = rememberSaveableStateHolder()
                            AnimatedContent(
                                targetState = currentDestination,
                                contentKey = { it },
                                transitionSpec = fluidDirectionalTabTransition(
                                    indexOf = { it.ordinal },
                                    reducedMotion = uiState.preferences.reducedMotionEnabled,
                                ),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .imePadding(),
                                label = "primary_destination_content",
                            ) { destination ->
                                tabStateHolder.SaveableStateProvider(destination) {
                                when (destination) {
                                    ClipVaultDestination.HOME -> HomeScreen(
                                        uiState = uiState,
                                        onEvent = viewModel::onEvent,
                                        onOpenTools = onOpenToolsCallback,
                                        onOpenClipDetail = onOpenClipDetailCallback,
                                        onOpenClipEditor = onOpenHomeClipEditorCallback,
                                        onRequestMoveClips = onRequestMoveClipsCallback,
                                        onOpenMergeQueue = onOpenMergeQueueCallback,
                                        onOpenSpotlight = onOpenSpotlightCallback,
                                    )

                                    ClipVaultDestination.COLLECTIONS -> CollectionsScreen(
                                        uiState = uiState,
                                        observeCollectionClips = viewModel::observeClipsForCollection,
                                        onEvent = viewModel::onEvent,
                                        onOpenClipDetail = onOpenClipDetailCallback,
                                        onOpenClipEditor = onOpenCollectionClipEditorCallback,
                                        onRequestMoveClips = onRequestMoveClipsCallback,
                                    )

                                    ClipVaultDestination.FAVORITES -> FavoritesScreen(
                                        uiState = uiState,
                                        onEvent = viewModel::onEvent,
                                        onOpenClipDetail = onOpenClipDetailCallback,
                                        onOpenClipEditor = onOpenFavoriteClipEditorCallback,
                                        onRequestMoveClips = onRequestMoveClipsCallback,
                                    )

                                    ClipVaultDestination.TOOLS -> ClipboardToolsScreen(
                                        recentClips = uiState.clips,
                                        collections = uiState.collections,
                                        templates = uiState.templates,
                                        routingRules = uiState.routingRules,
                                        initialText = pendingToolsText,
                                        initialToolKey = pendingToolsTabKey,
                                        onInitialTextConsumed = onToolsInitialTextConsumedCallback,
                                        readClipboardText = readClipboardText,
                                        transformEngine = transformEngine,
                                        devCodecEngine = devCodecEngine,
                                        snippetTemplateEngine = snippetTemplateEngine,
                                        autoRoutingEngine = autoRoutingEngine,
                                        qrCodeGenerator = qrCodeGenerator,
                                        onEvent = viewModel::onEvent,
                                    )

                                    ClipVaultDestination.SETTINGS -> settingsContent(Modifier.fillMaxSize())
                                }
                                }
                            }
                        }

                        // Translucent scrim when Speed Dial FAB menu is expanded (spring-damped alpha)
                        androidx.compose.animation.AnimatedVisibility(
                            visible = speedDialExpanded,
                            enter = SpringTransitions.scrimEnter(
                                reducedMotion = uiState.preferences.reducedMotionEnabled,
                            ),
                            exit = SpringTransitions.scrimExit(
                                reducedMotion = uiState.preferences.reducedMotionEnabled,
                            ),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.58f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { speedDialExpanded = false },
                                    ),
                            )
                        }

                        // Expressive Morphing Speed-Dial FAB
                        if (currentDestination == ClipVaultDestination.HOME && !uiState.isMultiSelectActive && !isImeVisible) {
                            ExpressiveMorphingSpeedDialFab(
                                expanded = speedDialExpanded,
                                onToggleExpanded = { speedDialExpanded = !speedDialExpanded },
                                onPasteClipboard = { viewModel.onEvent(ClipVaultEvent.CaptureClipboard(isManual = true)) },
                                onNewManualClip = {
                                    speedDialExpanded = false
                                    if (!showEditorSheet) {
                                        editingClip = null
                                        editorDefaultCollectionId = currentUiState.preferences.defaultCollectionId
                                        showEditorSheet = true
                                    }
                                },
                                onAddImage = {
                                    val launched = runCatching {
                                        quickPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                        true
                                    }.getOrDefault(false)
                                    if (!launched) {
                                        viewModel.notifyMessage("No image picker available on this device")
                                    }
                                },
                                onOpenTools = { currentDestination = ClipVaultDestination.TOOLS },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(
                                        end = 18.dp,
                                        bottom = if (useNavRail) 22.dp else 98.dp,
                                    ),
                            )
                        }

                        // Expressive Floating Pill Navigation Dock (Compact Screens, hides cleanly when keyboard is active)
                        if (!useNavRail && !isImeVisible) {
                            ExpressiveFloatingNavigationDock(
                                currentDestination = currentDestination,
                                onSelectDestination = { dest ->
                                    speedDialExpanded = false
                                    currentDestination = dest
                                },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }

                        // Apple Dynamic Island-Inspired Floating Status Pill
                        FluidDynamicIslandToast(
                            toast = activeIslandToast,
                            onDismiss = { activeIslandToast = null },
                            modifier = Modifier.align(Alignment.TopCenter),
                        )

                        // Apple Spotlight Quick Command & Fuzzy Search Palette
                        FluidSpotlightPaletteOverlay(
                            visible = showSpotlightPalette,
                            clips = uiState.clips,
                            collections = uiState.collections,
                            templates = uiState.templates,
                            maskSensitivePreviews = uiState.preferences.maskSensitivePreviews,
                            onExecuteCommand = { cmd ->
                                when (cmd) {
                                    SpotlightCommandId.PASTE_CLIPBOARD -> {
                                        viewModel.onEvent(ClipVaultEvent.CaptureClipboard(isManual = true))
                                    }
                                    SpotlightCommandId.NEW_MANUAL_CLIP -> {
                                        editingClip = null
                                        editorDefaultCollectionId = uiState.preferences.defaultCollectionId
                                        showEditorSheet = true
                                    }
                                    SpotlightCommandId.OPEN_JSON_FORMATTER -> {
                                        pendingToolsTabKey = "JSON"
                                        currentDestination = ClipVaultDestination.TOOLS
                                    }
                                    SpotlightCommandId.OPEN_QR_GENERATOR -> {
                                        pendingToolsTabKey = "QR"
                                        currentDestination = ClipVaultDestination.TOOLS
                                    }
                                    SpotlightCommandId.OPEN_REGEX_TESTER -> {
                                        pendingToolsTabKey = "REGEX"
                                        currentDestination = ClipVaultDestination.TOOLS
                                    }
                                    SpotlightCommandId.OPEN_CODEC_STUDIO -> {
                                        pendingToolsTabKey = "CODEC"
                                        currentDestination = ClipVaultDestination.TOOLS
                                    }
                                    SpotlightCommandId.OPEN_COLLECTIONS -> {
                                        currentDestination = ClipVaultDestination.COLLECTIONS
                                    }
                                    SpotlightCommandId.OPEN_FAVORITES -> {
                                        currentDestination = ClipVaultDestination.FAVORITES
                                    }
                                    SpotlightCommandId.OPEN_SETTINGS -> {
                                        currentDestination = ClipVaultDestination.SETTINGS
                                    }
                                    SpotlightCommandId.TOGGLE_REDUCED_MOTION -> {
                                        viewModel.onEvent(
                                            ClipVaultEvent.SetReducedMotion(!uiState.preferences.reducedMotionEnabled),
                                        )
                                    }
                                }
                            },
                            onOpenClip = { clip ->
                                fallbackOpenedClip = clip
                                activeDetailClipId = clip.id
                            },
                            onCopyClip = { clip -> viewModel.onEvent(ClipVaultEvent.CopyClip(clip)) },
                            onOpenCollection = { currentDestination = ClipVaultDestination.COLLECTIONS },
                            onUseTemplate = { tpl ->
                                viewModel.onEvent(ClipVaultEvent.CopyRawText(tpl.title, tpl.body))
                            },
                            onDismiss = { showSpotlightPalette = false },
                        )

                        // Full-Screen Focus Reader & Apple Large Type Presentation Stage
                        ClipFocusReaderOverlay(
                            clip = activeFocusClip,
                            maskSensitivePreviews = uiState.preferences.maskSensitivePreviews,
                            onCopyClip = { clip -> viewModel.onEvent(ClipVaultEvent.CopyClip(clip)) },
                            onDismiss = { activeFocusClipId = null },
                        )
                    }
                }
            }
        }

        // Modal Sheets
        activeDetailClip?.let { clip ->
            val assignedIds = uiState.clipTagMap[clip.id].orEmpty()
            val revisions = uiState.revisionsForClip(clip.id)
            val contextualActions = remember(clip.id, clip.content, clip.type) {
                clipMergeAndActionsEngine.extractContextualActions(clip)
            }
            ClipDetailModalSheet(
                clip = clip,
                maskSensitivePreviews = uiState.preferences.maskSensitivePreviews,
                allSmartTags = uiState.smartTags,
                assignedTagIds = assignedIds,
                revisionCount = revisions.size,
                contextualActions = contextualActions,
                onContextualAction = { action ->
                    when (action.kind) {
                        ContextualActionKind.OPEN_URL -> {
                            val launched = runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(action.payload)))
                                true
                            }.getOrDefault(false)
                            if (!launched) viewModel.notifyMessage("No browser app found to open link")
                        }
                        ContextualActionKind.COPY_CLEAN_URL -> {
                            viewModel.onEvent(ClipVaultEvent.CopyRawText("Clean URL", action.payload))
                        }
                        ContextualActionKind.COPY_DOMAIN -> {
                            viewModel.onEvent(ClipVaultEvent.CopyRawText("Domain", action.payload))
                        }
                        ContextualActionKind.COMPOSE_EMAIL -> {
                            val launched = runCatching {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${action.payload}")))
                                true
                            }.getOrDefault(false)
                            if (!launched) viewModel.notifyMessage("No email app available")
                        }
                        ContextualActionKind.COPY_EMAIL -> {
                            viewModel.onEvent(ClipVaultEvent.CopyRawText("Email", action.payload))
                        }
                        ContextualActionKind.DIAL_PHONE -> {
                            val launched = runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(action.payload)}")))
                                true
                            }.getOrDefault(false)
                            if (!launched) viewModel.notifyMessage("No dialer app available")
                        }
                        ContextualActionKind.OPEN_JSON_TOOL -> {
                            activeDetailClipId = null
                            pendingToolsText = action.payload
                            pendingToolsTabKey = "JSON"
                            currentDestination = ClipVaultDestination.TOOLS
                        }
                        ContextualActionKind.OPEN_MARKDOWN_TOOL -> {
                            activeDetailClipId = null
                            pendingToolsText = action.payload
                            pendingToolsTabKey = "MARKDOWN"
                            currentDestination = ClipVaultDestination.TOOLS
                        }
                        ContextualActionKind.OPEN_CODEC_TOOL -> {
                            activeDetailClipId = null
                            pendingToolsText = action.payload
                            pendingToolsTabKey = "CODEC"
                            currentDestination = ClipVaultDestination.TOOLS
                        }
                    }
                },
                onToggleTag = { tagId ->
                    viewModel.onEvent(ClipVaultEvent.ToggleTagOnClip(clip.id, tagId))
                },
                onOpenRevisionHistory = {
                    activeDetailClipId = null
                    activeRevisionClipId = clip.id
                },
                onOpenFocusReader = {
                    activeDetailClipId = null
                    activeFocusClipId = clip.id
                },
                onDismiss = { activeDetailClipId = null },
                onCopy = { viewModel.onEvent(ClipVaultEvent.CopyClip(clip)) },
                onEdit = {
                    editingClip = clip
                    editorDefaultCollectionId = clip.collectionId
                    showEditorSheet = true
                },
                onTogglePin = {
                    if (fallbackOpenedClip?.id == clip.id) {
                        fallbackOpenedClip = clip.copy(isPinned = !clip.isPinned)
                    }
                    viewModel.onEvent(ClipVaultEvent.TogglePin(clip))
                },
                onToggleFavorite = {
                    if (fallbackOpenedClip?.id == clip.id) {
                        fallbackOpenedClip = clip.copy(isFavorite = !clip.isFavorite)
                    }
                    viewModel.onEvent(ClipVaultEvent.ToggleFavorite(clip))
                },
                onMoveToCollection = { pendingMoveClipIds = listOf(clip.id) },
                onOpenInTools = { viewModel.onEvent(ClipVaultEvent.SendClipToTools(clip)) },
                onShare = { viewModel.onEvent(ClipVaultEvent.ShareClip(clip)) },
                onDelete = {
                    if (fallbackOpenedClip?.id == clip.id) {
                        fallbackOpenedClip = null
                    }
                    activeDetailClipId = null
                    viewModel.onEvent(ClipVaultEvent.DeleteClip(clip.id))
                },
            )
        }

        if (mergeQueueClips.isNotEmpty()) {
            MultiClipMergeAndQueueSheet(
                initialClips = mergeQueueClips,
                collections = uiState.collections,
                defaultCollectionId = uiState.preferences.defaultCollectionId,
                mergeEngine = clipMergeAndActionsEngine,
                onCopyRawText = { label, text ->
                    viewModel.onEvent(ClipVaultEvent.CopyRawText(label, text))
                    viewModel.onEvent(ClipVaultEvent.ClearSelection)
                },
                onCopySingleClip = { clip ->
                    viewModel.onEvent(ClipVaultEvent.CopyClip(clip))
                },
                onSaveMergedClip = { title, mergedText, collectionId ->
                    viewModel.onEvent(
                        ClipVaultEvent.CreateManualClip(
                            title = title,
                            content = mergedText,
                            type = ClipType.TEXT,
                            collectionId = collectionId,
                            isPinned = false,
                            isFavorite = false,
                        ),
                    )
                    viewModel.onEvent(ClipVaultEvent.ClearSelection)
                },
                onDismiss = { mergeQueueClips = emptyList() },
            )
        }

        activeRevisionClip?.let { clip ->
            val revisions = uiState.revisionsForClip(clip.id)
            ClipRevisionHistorySheet(
                clip = clip,
                revisions = revisions,
                revisionEngine = revisionAndTagEngine,
                onRestoreRevision = { snapshot ->
                    viewModel.onEvent(ClipVaultEvent.RestoreClipRevision(clip.id, snapshot))
                },
                onCopyRevisionText = { raw ->
                    viewModel.onEvent(ClipVaultEvent.CopyRawText("Revision Snapshot", raw))
                },
                onDeleteRevision = { revId ->
                    viewModel.onEvent(ClipVaultEvent.DeleteClipRevision(revId))
                },
                onDismiss = { activeRevisionClipId = null },
            )
        }

        if (showEditorSheet) {
            val initialTags = editingClip?.id?.let { uiState.clipTagMap[it].orEmpty() }.orEmpty()
            ClipEditorModalSheet(
                editingClip = editingClip,
                collections = uiState.collections,
                defaultCollectionId = editorDefaultCollectionId,
                smartTags = uiState.smartTags,
                initialTagIds = initialTags,
                onCreateTag = { name, colorArgb ->
                    viewModel.onEvent(ClipVaultEvent.UpsertSmartTag(null, name, colorArgb))
                },
                onDismiss = { showEditorSheet = false },
                onSave = { title, content, type, collectionId, isPinned, isFavorite, tagIds ->
                    val current = editingClip
                    if (current == null) {
                        viewModel.onEvent(
                            ClipVaultEvent.CreateManualClip(
                                title = title,
                                content = content,
                                type = type,
                                collectionId = collectionId,
                                isPinned = isPinned,
                                isFavorite = isFavorite,
                                tagIds = tagIds,
                            ),
                        )
                    } else {
                        if (fallbackOpenedClip?.id == current.id) {
                            fallbackOpenedClip = current.copy(
                                title = title,
                                content = content,
                                type = type,
                                collectionId = collectionId,
                                isPinned = isPinned,
                                isFavorite = isFavorite,
                            )
                        }
                        viewModel.onEvent(
                            ClipVaultEvent.UpdateClip(
                                clipId = current.id,
                                title = title,
                                content = content,
                                type = type,
                                collectionId = collectionId,
                                isPinned = isPinned,
                                isFavorite = isFavorite,
                                tagIds = tagIds,
                            ),
                        )
                    }
                },
            )
        }

        uiState.pendingSharedCapture?.let { pendingShared ->
            SharedCaptureReviewSheet(
                pending = pendingShared,
                collections = uiState.collections,
                smartTags = uiState.smartTags,
                onConfirm = { title, content, type, colId, isPinned, isFav, tagIds, copyToClipboard ->
                    viewModel.onEvent(
                        ClipVaultEvent.ConfirmSharedCapture(
                            title = title,
                            content = content,
                            type = type,
                            collectionId = colId,
                            isPinned = isPinned,
                            isFavorite = isFav,
                            tagIds = tagIds,
                            copyToClipboard = copyToClipboard,
                        ),
                    )
                },
                onCreateTag = { name, colorArgb ->
                    viewModel.onEvent(ClipVaultEvent.UpsertSmartTag(null, name, colorArgb))
                },
                onDismiss = { viewModel.onEvent(ClipVaultEvent.DismissSharedCapture) },
            )
        }

        if (pendingMoveClipIds.isNotEmpty()) {
            val isBulk = pendingMoveClipIds.size > 1
            MoveToCollectionSheet(
                title = if (isBulk) "Move ${pendingMoveClipIds.size} Clips" else "Move Clip to Collection",
                collections = uiState.collections,
                onSelectCollection = { targetId ->
                    if (isBulk) {
                        viewModel.onEvent(ClipVaultEvent.MoveSelectedToCollection(targetId))
                    } else {
                        viewModel.onEvent(ClipVaultEvent.MoveClipToCollection(pendingMoveClipIds.first(), targetId))
                    }
                    pendingMoveClipIds = emptyList()
                },
                onDismiss = { pendingMoveClipIds = emptyList() },
            )
        }
    }
    }
}
