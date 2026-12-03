package com.example.data.quickbubble

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.Choreographer
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.ClipVaultApplication
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.UserPreferences
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.QuickFilter
import com.example.domain.quickbubble.BubbleCaptureFeedback
import com.example.domain.quickbubble.BubbleGestureResult
import com.example.domain.quickbubble.BubbleGestureStateMachine
import com.example.domain.quickbubble.ClipRowFeedbackKind
import com.example.domain.quickbubble.DismissTargetLayout
import com.example.domain.quickbubble.ExpandedWorkspaceGeometry
import com.example.domain.quickbubble.QuickBubbleAnimationIntensity
import com.example.domain.quickbubble.QuickBubbleEdge
import com.example.domain.quickbubble.QuickBubbleExpansionPhase
import com.example.domain.quickbubble.QuickBubbleExpansionStateMachine
import com.example.domain.quickbubble.QuickBubbleGeometryEngine
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.domain.quickbubble.QuickBubbleSection
import com.example.domain.quickbubble.QuickPasteFailureReason
import com.example.domain.quickbubble.QuickPasteResult
import com.example.domain.quickbubble.ScreenSafeBounds
import com.example.domain.quickbubble.WindowLayoutCoalescer
import com.example.ui.quickbubble.QuickBubbleDismissTarget
import com.example.ui.quickbubble.QuickBubbleOverlayRoot
import com.example.ui.theme.ClipVaultTheme
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * System-wide floating overlay service hosting ClipVault Quick Bubble.
 *
 * Architecture highlights:
 * - Compliant `FOREGROUND_SERVICE_SPECIAL_USE` with transparent, low-priority ongoing notification
 *   providing one-tap Pause/Resume and Hide controls.
 * - Zero background polling; observes bounded Room flows (`limit = 60`) and DataStore preferences.
 * - Single ComposeView root mounted in WindowManager with strict touch pass-through outside active bounds.
 * - Dynamic focus flag toggling so Search/Inline Edit opens the keyboard cleanly without breaking outside touch.
 * - Automatic edge-snapping, safe-inset clamping, idle edge dimming, and graceful permission-revocation recovery.
 */
class QuickBubbleOverlayService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    companion object {
        const val ACTION_START = "com.example.quickbubble.ACTION_START"
        const val ACTION_SHOW_EXPANDED = "com.example.quickbubble.ACTION_SHOW_EXPANDED"
        const val ACTION_TOGGLE_PAUSE = "com.example.quickbubble.ACTION_TOGGLE_PAUSE"
        const val ACTION_STOP = "com.example.quickbubble.ACTION_STOP"

        private const val NOTIFICATION_CHANNEL_ID = "clipvault_quick_bubble_channel"
        private const val NOTIFICATION_ID = 4108
        private const val MAX_OVERLAY_CLIPS = 60
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val appContainer by lazy { (application as ClipVaultApplication).container }
    private lateinit var windowManager: WindowManager

    private var overlayContainer: OverlayTouchContainer? = null
    private var overlayComposeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isOverlayAttached = false

    private var dismissTargetContainer: FrameLayout? = null
    private var dismissTargetComposeView: ComposeView? = null
    private var dismissTargetParams: WindowManager.LayoutParams? = null
    private var isDismissTargetAttached = false

    private val expansionPhaseFlow = MutableStateFlow(QuickBubbleExpansionPhase.COLLAPSED)
    private val isExpandedFlow = MutableStateFlow(false)
    private val isWindowExpandedLayoutFlow = MutableStateFlow(false)
    private val expandedGeometryFlow = MutableStateFlow<ExpandedWorkspaceGeometry?>(null)
    private val isInputFocusableFlow = MutableStateFlow(false)
    private val isIdleDimmedFlow = MutableStateFlow(false)
    private val currentEdgeFlow = MutableStateFlow(QuickBubbleEdge.RIGHT)
    private val isBubblePressedFlow = MutableStateFlow(false)
    private val isBubbleDraggingFlow = MutableStateFlow(false)
    private val bubbleHoldProgressFlow = MutableStateFlow(0f)
    private val isDismissTargetVisibleFlow = MutableStateFlow(false)
    private val isOverDismissTargetFlow = MutableStateFlow(false)
    private val lastSelectedSectionFlow = MutableStateFlow<QuickBubbleSection?>(null)

    private var currentVerticalFraction: Float = 0.68f
    private var customPanelX: Int? = null
    private var customPanelY: Int? = null

    private var idleTimerJob: Job? = null
    private var feedbackClearJob: Job? = null
    private var workspaceNoticeClearJob: Job? = null
    private var collapsedHoldJob: Job? = null
    private var dismissTargetHideJob: Job? = null
    private var collapseWindowShrinkJob: Job? = null
    private var edgeSnapAnimator: ValueAnimator? = null
    private var dismissExitAnimator: ValueAnimator? = null
    private var isDismissing: Boolean = false
    private var directPasteInFlight: Boolean = false

    // Raw-screen touch & fling tracking (eliminates WindowManager coordinate feedback jitter)
    private lateinit var bubbleGestureMachine: BubbleGestureStateMachine
    private var bubbleTouchSlopPx: Float = 16f
    private var maxFlingVelocityPx: Float = 8000f
    private var velocityTracker: VelocityTracker? = null
    private var dragSafeBounds: ScreenSafeBounds? = null
    private var dragDismissTarget: DismissTargetLayout? = null
    private var dismissTargetRevealedThisDrag: Boolean = false
    private var dragStartEdge: QuickBubbleEdge = QuickBubbleEdge.RIGHT
    private var dragOriginWindowX: Int = 0
    private var dragOriginWindowY: Int = 0
    private var dragOriginRawX: Float = 0f
    private var dragOriginRawY: Float = 0f
    private var latestDispatchRawX: Float = 0f
    private var latestDispatchRawY: Float = 0f
    private var panelDragOriginWindowX: Int = 0
    private var panelDragOriginWindowY: Int = 0
    private var panelDragOriginRawX: Float = 0f
    private var panelDragOriginRawY: Float = 0f
    private var panelDragActive: Boolean = false
    private var activeBubblePointerId: Int = MotionEvent.INVALID_POINTER_ID

    // Deduplication state to suppress redundant WindowManager IPC & Notification updates
    private var lastAppliedWindowX: Int = Int.MIN_VALUE
    private var lastAppliedWindowY: Int = Int.MIN_VALUE
    private var lastAppliedWindowWidth: Int = -1
    private var lastAppliedWindowHeight: Int = -1
    private var lastAppliedWindowFlags: Int = Int.MIN_VALUE
    private var lastForegroundPausedState: Boolean? = null
    private var lastObservedImeBottomPx: Int = 0

    // VSYNC Choreographer coalescer: collapses 120Hz/240Hz touch bursts into <= 1 WindowManager IPC per display frame
    private val dragLayoutFrameCallback: Choreographer.FrameCallback = Choreographer.FrameCallback {
        dragLayoutCoalescer.onFrameTick()
    }
    private val dragLayoutCoalescer: WindowLayoutCoalescer = WindowLayoutCoalescer(
        scheduleFrameCallback = {
            Choreographer.getInstance().postFrameCallback(dragLayoutFrameCallback)
        },
        cancelFrameCallback = {
            Choreographer.getInstance().removeFrameCallback(dragLayoutFrameCallback)
        },
        commitPosition = { xPx, yPx ->
            val params = layoutParams ?: return@WindowLayoutCoalescer
            params.x = xPx
            params.y = yPx
            updateWindowLayoutSafely()
        },
    )

    private lateinit var userPrefsFlow: StateFlow<UserPreferences>
    private lateinit var bubblePrefsFlow: StateFlow<QuickBubblePreferences>
    private lateinit var recentClipsFlow: StateFlow<List<ClipItem>>
    private lateinit var pinnedClipsFlow: StateFlow<List<ClipItem>>
    private lateinit var favoriteClipsFlow: StateFlow<List<ClipItem>>
    private lateinit var collectionsFlow: StateFlow<List<ClipCollection>>

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val viewConfig = ViewConfiguration.get(this)
        bubbleTouchSlopPx = viewConfig.scaledTouchSlop.toFloat().coerceAtLeast(16f)
        bubbleGestureMachine = BubbleGestureStateMachine(
            touchSlopPx = bubbleTouchSlopPx,
        )
        maxFlingVelocityPx = viewConfig.scaledMaximumFlingVelocity.toFloat()

        val initialUserPrefs = appContainer.preferencesRepository.readInitialPreferences()
        val initialBubblePrefs = appContainer.quickBubblePreferencesRepository.readInitialPreferences()
        currentEdgeFlow.value = initialBubblePrefs.dockedEdge
        currentVerticalFraction = initialBubblePrefs.verticalFraction

        userPrefsFlow = appContainer.preferencesRepository.preferences.stateIn(
            scope = serviceScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = initialUserPrefs,
        )
        bubblePrefsFlow = appContainer.quickBubblePreferencesRepository.preferences.stateIn(
            scope = serviceScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = initialBubblePrefs,
        )
        recentClipsFlow = appContainer.clipRepository.observeClips(
            quickFilter = QuickFilter.ALL,
            sortOrder = ClipSortOrder.NEWEST,
            limit = MAX_OVERLAY_CLIPS,
        ).stateIn(serviceScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        pinnedClipsFlow = appContainer.clipRepository.observePinnedClips(limit = 40)
            .stateIn(serviceScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        favoriteClipsFlow = appContainer.clipRepository.observeFavoriteClips(limit = 40)
            .stateIn(serviceScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        collectionsFlow = appContainer.clipRepository.observeCollections()
            .stateIn(serviceScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        createNotificationChannel()
        if (!startForegroundSafely(isPaused = false)) {
            appContainer.quickBubbleCoordinator.reportError("Unable to start Quick Bubble foreground service")
            stopSelf()
            return
        }

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        appContainer.quickBubbleCoordinator.setServiceRunning(true)
        observePreferenceAndRuntimeChanges()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!OverlayPermissionHelper.canDrawOverlays(this)) {
            appContainer.quickBubbleCoordinator.updateOverlayPermission(false)
            appContainer.quickBubbleCoordinator.reportError("Overlay permission is required for Quick Bubble")
            stopSelf()
            return START_NOT_STICKY
        }

        appContainer.quickBubbleCoordinator.updateOverlayPermission(true)

        when (intent?.action) {
            ACTION_STOP -> {
                cancelSnapAndTouchState()
                detachOverlayView()
                serviceScope.launch {
                    withContext(NonCancellable) {
                        runCatching { appContainer.quickBubblePreferencesRepository.setEnabled(false) }
                    }
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PAUSE -> {
                serviceScope.launch {
                    val nextPaused = !bubblePrefsFlow.value.temporarilyPaused
                    appContainer.quickBubblePreferencesRepository.setTemporarilyPaused(nextPaused)
                    startForegroundSafely(isPaused = nextPaused)
                }
            }

            ACTION_SHOW_EXPANDED -> {
                cancelInFlightDismissalIfResumed()
                ensureOverlayAttached()
                setExpanded(true)
            }

            else -> {
                cancelInFlightDismissalIfResumed()
                ensureOverlayAttached()
            }
        }

        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        cancelSnapAndTouchState()
        dragSafeBounds = null
        dragDismissTarget = null
        customPanelX = null
        customPanelY = null
        repositionWindowToCurrentState()
        if (isDismissTargetAttached) {
            ensureDismissTargetPrepared(
                QuickBubbleGeometryEngine.computeDismissTargetLayout(readScreenSafeBounds()),
            )
        }
    }

    override fun onDestroy() {
        idleTimerJob?.cancel()
        feedbackClearJob?.cancel()
        workspaceNoticeClearJob?.cancel()
        cancelSnapAndTouchState()
        detachOverlayView()
        appContainer.quickBubbleCoordinator.setServiceRunning(false)
        appContainer.quickBubbleCoordinator.setExpanded(false)
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observePreferenceAndRuntimeChanges() {
        // React to saved Quick Bubble preferences (size, position, pause, idle timeout)
        serviceScope.launch {
            var initializedPos = false
            var lastPrefEdge: QuickBubbleEdge? = null
            var lastPrefFraction: Float? = null
            bubblePrefsFlow.collect { prefs ->
                val prefPositionChanged =
                    lastPrefEdge != prefs.dockedEdge || lastPrefFraction != prefs.verticalFraction
                lastPrefEdge = prefs.dockedEdge
                lastPrefFraction = prefs.verticalFraction

                if (!initializedPos && prefs.rememberPosition) {
                    currentEdgeFlow.value = prefs.dockedEdge
                    currentVerticalFraction = prefs.verticalFraction
                    initializedPos = true
                } else if (
                    initializedPos &&
                    prefPositionChanged &&
                    !isBubbleDraggingFlow.value &&
                    edgeSnapAnimator?.isRunning != true
                ) {
                    currentEdgeFlow.value = prefs.dockedEdge
                    currentVerticalFraction = prefs.verticalFraction
                }
                startForegroundSafely(isPaused = prefs.temporarilyPaused)
                updateOverlayVisibilityAndLayout()
                resetIdleTimer()
            }
        }

        // React to ClipVault foreground state (for hideWhileInClipVault) and capture feedback changes
        serviceScope.launch {
            appContainer.quickBubbleCoordinator.runtimeState.collect { runtime ->
                updateOverlayVisibilityAndLayout()
                if (runtime.captureFeedback !is BubbleCaptureFeedback.Idle &&
                    runtime.captureFeedback !is BubbleCaptureFeedback.Capturing
                ) {
                    scheduleFeedbackClear()
                }
            }
        }

        // Keep Quick Paste Accessibility connectivity synchronized live
        serviceScope.launch {
            QuickPasteAccessibilityService.isConnected.collect { connected ->
                appContainer.quickBubbleCoordinator.updateQuickPasteAccessibility(
                    connected || OverlayPermissionHelper.isQuickPasteAccessibilityEnabled(this@QuickBubbleOverlayService),
                )
            }
        }
    }

    private fun ensureOverlayAttached() {
        if (isOverlayAttached) {
            updateOverlayVisibilityAndLayout()
            return
        }
        if (!OverlayPermissionHelper.canDrawOverlays(this)) {
            appContainer.quickBubbleCoordinator.updateOverlayPermission(false)
            stopSelf()
            return
        }

        val safeBounds = readScreenSafeBounds()
        val initialPrefs = bubblePrefsFlow.value
        currentEdgeFlow.value = initialPrefs.dockedEdge
        currentVerticalFraction = initialPrefs.verticalFraction

        val collapsedRect = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
            edge = currentEdgeFlow.value,
            verticalFraction = currentVerticalFraction,
            bubbleDiameterDp = initialPrefs.bubbleSize.diameterDp,
            bounds = safeBounds,
        )

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // Attach the non-touchable dismiss target BEFORE the bubble overlay so the dragged bubble
        // always renders naturally on top of the circular X target in WindowManager Z-order.
        ensureDismissTargetPrepared(
            layout = QuickBubbleGeometryEngine.computeDismissTargetLayout(safeBounds),
            windowType = windowType,
        )

        val params = WindowManager.LayoutParams(
            collapsedRect.widthPx,
            collapsedRect.heightPx,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = collapsedRect.xPx
            y = collapsedRect.yPx
            windowAnimations = 0
            // Suppress OEM WindowManager move/resize interpolation when shrinking from expanded
            // workspace bounds back to collapsed bubble bounds (PRIVATE_FLAG_NO_MOVE_ANIMATION).
            runCatching {
                val field = WindowManager.LayoutParams::class.java.getField("privateFlags")
                field.setInt(this, field.getInt(this) or 0x00000040)
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                @Suppress("DEPRECATION")
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            }
        }

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@QuickBubbleOverlayService)
            setViewTreeViewModelStoreOwner(this@QuickBubbleOverlayService)
            setViewTreeSavedStateRegistryOwner(this@QuickBubbleOverlayService)

            setContent {
                val userPrefs by userPrefsFlow.collectAsStateWithLifecycle()
                val bubblePrefs by bubblePrefsFlow.collectAsStateWithLifecycle()
                val recentClips by recentClipsFlow.collectAsStateWithLifecycle()
                val pinnedClips by pinnedClipsFlow.collectAsStateWithLifecycle()
                val favoriteClips by favoriteClipsFlow.collectAsStateWithLifecycle()
                val collections by collectionsFlow.collectAsStateWithLifecycle()
                val runtimeState by appContainer.quickBubbleCoordinator.runtimeState.collectAsStateWithLifecycle()
                val expanded by isExpandedFlow.collectAsStateWithLifecycle()
                val windowExpandedLayout by isWindowExpandedLayoutFlow.collectAsStateWithLifecycle()
                val expandedGeometry by expandedGeometryFlow.collectAsStateWithLifecycle()
                val dockedEdge by currentEdgeFlow.collectAsStateWithLifecycle()
                val idleDimmed by isIdleDimmedFlow.collectAsStateWithLifecycle()
                val bubblePressed by isBubblePressedFlow.collectAsStateWithLifecycle()
                val bubbleDragging by isBubbleDraggingFlow.collectAsStateWithLifecycle()
                val overDismissTarget by isOverDismissTargetFlow.collectAsStateWithLifecycle()
                val bubbleHoldProgressState = bubbleHoldProgressFlow.collectAsStateWithLifecycle()
                val lastSelectedSection by lastSelectedSectionFlow.collectAsStateWithLifecycle()
                val effectiveBubblePrefs = remember(bubblePrefs, lastSelectedSection) {
                    val section = lastSelectedSection
                    if (section != null && section != bubblePrefs.defaultSection) {
                        bubblePrefs.copy(defaultSection = section)
                    } else {
                        bubblePrefs
                    }
                }

                ClipVaultTheme(
                    themeMode = userPrefs.themeMode,
                    colorSource = userPrefs.colorSource,
                    accentPalette = userPrefs.accentPalette,
                    dynamicColor = userPrefs.dynamicColorEnabled,
                    customSeedHue = userPrefs.customSeedHue,
                    cardDensity = userPrefs.cardDensity,
                ) {
                    QuickBubbleOverlayRoot(
                        isExpanded = expanded,
                        dockedEdge = dockedEdge,
                        recentClips = recentClips,
                        pinnedClips = pinnedClips,
                        favoriteClips = favoriteClips,
                        collections = collections,
                        bubblePrefs = effectiveBubblePrefs,
                        themeMode = userPrefs.themeMode,
                        maskSensitivePreviews = userPrefs.maskSensitivePreviews,
                        reducedMotion = userPrefs.reducedMotionEnabled,
                        captureFeedback = runtimeState.captureFeedback,
                        workspaceNotice = runtimeState.workspaceNotice,
                        feedbackClipId = runtimeState.lastFeedbackClipId,
                        feedbackKind = runtimeState.lastFeedbackKind,
                        idleDimmed = idleDimmed,
                        onExpand = { setExpanded(true) },
                        onCollapse = { setExpanded(false) },
                        onLongPressCapture = { triggerPressAndHoldCapture() },
                        onDragBubble = { _, _ -> },
                        onDragBubbleEnd = {},
                        onDragPanel = { _, _ -> handlePanelRawDrag() },
                        onDragPanelStart = { handlePanelDragStart() },
                        onDragPanelEnd = { handlePanelDragEnd() },
                        isBubblePressed = bubblePressed,
                        isBubbleDragging = bubbleDragging,
                        isOverDismissTarget = overDismissTarget,
                        bubbleHoldProgressProvider = { bubbleHoldProgressState.value },
                        useExternalTouchController = true,
                        originFractionX = expandedGeometry?.originFractionX
                            ?: if (dockedEdge == QuickBubbleEdge.RIGHT) 0.92f else 0.08f,
                        originFractionY = expandedGeometry?.originFractionY ?: 0.88f,
                        handleOffsetYDp = expandedGeometry?.handleOffsetYDp,
                        isHandleAtTopPocket = expandedGeometry?.isHandleAtTopPocket ?: false,
                        isWindowExpandedLayout = windowExpandedLayout,
                        onExpandTransitionComplete = { onExpandAnimationSettled() },
                        onCollapseTransitionComplete = { completeCollapseWindowShrink() },
                        onFocusInputNeeded = { focusable -> setWindowFocusable(focusable) },
                        onDirectPasteClip = { clip -> handleDirectPasteClip(clip) },
                        onCopyOnlyClip = { clip -> handleCopyOnlyClip(clip) },
                        onDismissWorkspaceNotice = {
                            workspaceNoticeClearJob?.cancel()
                            appContainer.quickBubbleCoordinator.clearWorkspaceNotice()
                        },
                        onOpenAccessibilitySettings = { openAccessibilitySettings() },
                        onTogglePin = { clip ->
                            serviceScope.launch {
                                appContainer.clipRepository.togglePin(clip.id, !clip.isPinned)
                            }
                        },
                        onToggleFavorite = { clip ->
                            serviceScope.launch {
                                appContainer.clipRepository.toggleFavorite(clip.id, !clip.isFavorite)
                            }
                        },
                        onUpdateClipContent = { clip, updatedText ->
                            serviceScope.launch {
                                val (detectedType, sensitive) = withContext(Dispatchers.Default) {
                                    val cls = appContainer.contentClassifier.classify(
                                        content = updatedText,
                                        mimeType = clip.mimeType,
                                        hasImageUri = !clip.imageUri.isNullOrBlank(),
                                        hasFileUri = false,
                                    )
                                    val sens = appContainer.sensitiveDetector.assess(updatedText, false)
                                    cls to sens
                                }
                                appContainer.clipRepository.updateClip(
                                    clipId = clip.id,
                                    title = clip.title,
                                    content = updatedText,
                                    type = detectedType,
                                    collectionId = clip.collectionId,
                                    isPinned = clip.isPinned,
                                    isFavorite = clip.isFavorite,
                                    isSensitive = sensitive.isSensitive,
                                    sensitiveReason = sensitive.reason,
                                )
                            }
                        },
                        onMoveClipToCollection = { clip, targetCollectionId ->
                            serviceScope.launch {
                                appContainer.clipRepository.moveClipsToCollection(
                                    listOf(clip.id),
                                    targetCollectionId,
                                )
                            }
                        },
                        onDeleteClip = { clip ->
                            serviceScope.launch {
                                appContainer.clipRepository.deleteClip(clip.id)
                            }
                        },
                        onOpenMainApp = { openMainActivity(openBubbleSettings = false) },
                        onOpenBubbleSettings = { openMainActivity(openBubbleSettings = true) },
                        onPauseBubble = {
                            setExpanded(expanded = false, immediateWindowShrink = true)
                            serviceScope.launch {
                                appContainer.quickBubblePreferencesRepository.setTemporarilyPaused(true)
                            }
                        },
                        onSectionSelected = { section ->
                            lastSelectedSectionFlow.value = section
                            serviceScope.launch {
                                appContainer.quickBubblePreferencesRepository.setDefaultSection(section)
                            }
                        },
                    )
                }
            }
        }

        val container = OverlayTouchContainer(this).apply {
            setViewTreeLifecycleOwner(this@QuickBubbleOverlayService)
            setViewTreeViewModelStoreOwner(this@QuickBubbleOverlayService)
            setViewTreeSavedStateRegistryOwner(this@QuickBubbleOverlayService)
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
                val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                if (imeBottom != lastObservedImeBottomPx) {
                    lastObservedImeBottomPx = imeBottom
                    if (isExpandedFlow.value && !panelDragActive) {
                        repositionWindowToCurrentState()
                    }
                }
                insets
            }
        }

        runCatching {
            windowManager.addView(container, params)
            overlayContainer = container
            overlayComposeView = composeView
            layoutParams = params
            lastAppliedWindowX = params.x
            lastAppliedWindowY = params.y
            lastAppliedWindowWidth = params.width
            lastAppliedWindowHeight = params.height
            lastAppliedWindowFlags = params.flags
            isOverlayAttached = true
            updateOverlayVisibilityAndLayout()
            resetIdleTimer()
        }.onFailure { throwable ->
            appContainer.quickBubbleCoordinator.reportError(
                throwable.localizedMessage ?: "Overlay permission was revoked",
            )
            stopSelf()
        }
    }

    private fun ensureDismissTargetPrepared(
        layout: DismissTargetLayout,
        windowType: Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        },
    ) {
        if (isDismissTargetAttached) {
            val existingParams = dismissTargetParams ?: return
            val existingContainer = dismissTargetContainer ?: return
            if (existingParams.x != layout.windowXPx ||
                existingParams.y != layout.windowYPx ||
                existingParams.width != layout.windowWidthPx ||
                existingParams.height != layout.windowHeightPx
            ) {
                existingParams.x = layout.windowXPx
                existingParams.y = layout.windowYPx
                existingParams.width = layout.windowWidthPx
                existingParams.height = layout.windowHeightPx
                runCatching { windowManager.updateViewLayout(existingContainer, existingParams) }
            }
            return
        }

        val targetComposeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@QuickBubbleOverlayService)
            setViewTreeViewModelStoreOwner(this@QuickBubbleOverlayService)
            setViewTreeSavedStateRegistryOwner(this@QuickBubbleOverlayService)
            setContent {
                val userPrefs by userPrefsFlow.collectAsStateWithLifecycle()
                val bubblePrefs by bubblePrefsFlow.collectAsStateWithLifecycle()
                val visible by isDismissTargetVisibleFlow.collectAsStateWithLifecycle()
                val targeted by isOverDismissTargetFlow.collectAsStateWithLifecycle()
                val reduced = userPrefs.reducedMotionEnabled ||
                    bubblePrefs.animationIntensity == QuickBubbleAnimationIntensity.MINIMAL

                ClipVaultTheme(
                    themeMode = userPrefs.themeMode,
                    colorSource = userPrefs.colorSource,
                    accentPalette = userPrefs.accentPalette,
                    dynamicColor = userPrefs.dynamicColorEnabled,
                    customSeedHue = userPrefs.customSeedHue,
                    cardDensity = userPrefs.cardDensity,
                ) {
                    QuickBubbleDismissTarget(
                        visible = visible,
                        isTargeted = targeted,
                        reducedMotion = reduced,
                    )
                }
            }
        }

        val container = FrameLayout(this).apply {
            visibility = View.GONE
            setViewTreeLifecycleOwner(this@QuickBubbleOverlayService)
            setViewTreeViewModelStoreOwner(this@QuickBubbleOverlayService)
            setViewTreeSavedStateRegistryOwner(this@QuickBubbleOverlayService)
            addView(
                targetComposeView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }

        val params = WindowManager.LayoutParams(
            layout.windowWidthPx,
            layout.windowHeightPx,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = layout.windowXPx
            y = layout.windowYPx
        }

        runCatching {
            windowManager.addView(container, params)
            dismissTargetContainer = container
            dismissTargetComposeView = targetComposeView
            dismissTargetParams = params
            isDismissTargetAttached = true
        }
    }

    private fun showDismissTarget(layout: DismissTargetLayout) {
        dismissTargetHideJob?.cancel()
        dismissTargetHideJob = null
        ensureDismissTargetPrepared(layout)
        dismissTargetContainer?.apply {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
            visibility = View.VISIBLE
        }
        isDismissTargetVisibleFlow.value = true
    }

    private fun hideDismissTargetSmoothly() {
        isOverDismissTargetFlow.value = false
        isDismissTargetVisibleFlow.value = false
        dismissTargetHideJob?.cancel()
        dismissTargetHideJob = serviceScope.launch {
            delay(170L)
            if (!isDismissTargetVisibleFlow.value && !isDismissing) {
                dismissTargetContainer?.visibility = View.GONE
            }
        }
    }

    private fun cancelInFlightDismissalIfResumed() {
        if (!isDismissing) return
        isDismissing = false
        dismissExitAnimator?.cancel()
        dismissExitAnimator = null
        dismissTargetHideJob?.cancel()
        dismissTargetHideJob = null
        isDismissTargetVisibleFlow.value = false
        isOverDismissTargetFlow.value = false
        overlayContainer?.apply {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
            visibility = View.VISIBLE
        }
        dismissTargetContainer?.apply {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
            visibility = View.GONE
        }
    }

    private fun detachOverlayView() {
        dragLayoutCoalescer.reset()
        val targetCompose = dismissTargetComposeView
        dismissTargetComposeView = null
        targetCompose?.let { compose ->
            runCatching { compose.disposeComposition() }
            compose.setViewTreeLifecycleOwner(null)
            compose.setViewTreeViewModelStoreOwner(null)
            compose.setViewTreeSavedStateRegistryOwner(null)
        }

        val targetView = dismissTargetContainer
        dismissTargetContainer = null
        dismissTargetParams = null
        if (targetView != null) {
            targetView.setViewTreeLifecycleOwner(null)
            targetView.setViewTreeViewModelStoreOwner(null)
            targetView.setViewTreeSavedStateRegistryOwner(null)
            if (isDismissTargetAttached) {
                runCatching { windowManager.removeViewImmediate(targetView) }
                isDismissTargetAttached = false
            }
        }

        val mainCompose = overlayComposeView
        overlayComposeView = null
        mainCompose?.let { compose ->
            runCatching { compose.disposeComposition() }
            compose.setViewTreeLifecycleOwner(null)
            compose.setViewTreeViewModelStoreOwner(null)
            compose.setViewTreeSavedStateRegistryOwner(null)
        }

        applyExpansionPhase(QuickBubbleExpansionStateMachine.forceCollapsed())
        isInputFocusableFlow.value = false

        val view = overlayContainer ?: return
        overlayContainer = null
        layoutParams = null
        ViewCompat.setOnApplyWindowInsetsListener(view, null)
        view.setViewTreeLifecycleOwner(null)
        view.setViewTreeViewModelStoreOwner(null)
        view.setViewTreeSavedStateRegistryOwner(null)
        lastAppliedWindowX = Int.MIN_VALUE
        lastAppliedWindowY = Int.MIN_VALUE
        lastAppliedWindowWidth = -1
        lastAppliedWindowHeight = -1
        lastAppliedWindowFlags = Int.MIN_VALUE
        if (isOverlayAttached) {
            runCatching { windowManager.removeViewImmediate(view) }
            isOverlayAttached = false
        }
    }

    private fun applyExpansionPhase(nextPhase: QuickBubbleExpansionPhase) {
        expansionPhaseFlow.value = nextPhase
        isExpandedFlow.value = nextPhase.isExpandedTarget
        isWindowExpandedLayoutFlow.value = nextPhase.usesExpandedWindow
    }

    private fun onExpandAnimationSettled() {
        val next = QuickBubbleExpansionStateMachine.onExpandSettled(expansionPhaseFlow.value)
        if (next != expansionPhaseFlow.value) {
            applyExpansionPhase(next)
        }
    }

    private fun setExpanded(expanded: Boolean, immediateWindowShrink: Boolean = false) {
        val currentPhase = expansionPhaseFlow.value
        if (expanded) {
            if (currentPhase.isExpandedTarget) return
            cancelSnapAndTouchState()
            applyExpansionPhase(QuickBubbleExpansionStateMachine.requestExpand(currentPhase))
            appContainer.quickBubbleCoordinator.setExpanded(true)
            repositionWindowToCurrentState()
            resetIdleTimer()
            return
        }

        if (currentPhase == QuickBubbleExpansionPhase.COLLAPSED) return
        if (currentPhase == QuickBubbleExpansionPhase.COLLAPSING) {
            if (immediateWindowShrink) {
                completeCollapseWindowShrink()
            }
            return
        }

        cancelSnapAndTouchState()
        setWindowFocusable(false)
        appContainer.quickBubbleCoordinator.setExpanded(false)

        val useReduced = userPrefsFlow.value.reducedMotionEnabled ||
            bubblePrefsFlow.value.animationIntensity == QuickBubbleAnimationIntensity.MINIMAL
        val nextPhase = QuickBubbleExpansionStateMachine.requestCollapse(
            current = currentPhase,
            immediate = immediateWindowShrink || useReduced,
        )
        applyExpansionPhase(nextPhase)

        if (nextPhase == QuickBubbleExpansionPhase.COLLAPSED) {
            customPanelX = null
            customPanelY = null
            repositionWindowToCurrentState()
        } else {
            // Keep the expanded WindowManager bounds while the reverse origin-collapse spring
            // animation folds the workspace back into the bubble handle.
            collapseWindowShrinkJob = serviceScope.launch {
                delay(340L)
                completeCollapseWindowShrink()
            }
        }
        resetIdleTimer()
    }

    private fun completeCollapseWindowShrink() {
        collapseWindowShrinkJob?.cancel()
        collapseWindowShrinkJob = null
        val currentPhase = expansionPhaseFlow.value
        if (currentPhase != QuickBubbleExpansionPhase.COLLAPSING) return
        applyExpansionPhase(QuickBubbleExpansionStateMachine.onCollapseSettled(currentPhase))
        customPanelX = null
        customPanelY = null
        repositionWindowToCurrentState()
    }

    private fun setWindowFocusable(focusable: Boolean) {
        if (isInputFocusableFlow.value == focusable) return
        isInputFocusableFlow.value = focusable
        val params = layoutParams ?: return
        if (focusable) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        updateWindowLayoutSafely()
    }

    private fun updateOverlayVisibilityAndLayout() {
        val view = overlayContainer ?: return
        val prefs = bubblePrefsFlow.value
        val runtime = appContainer.quickBubbleCoordinator.runtimeState.value
        val shouldHide = prefs.temporarilyPaused ||
            (prefs.hideWhileInClipVault && runtime.isMainAppInForeground && !isExpandedFlow.value)

        val targetVisibility = if (shouldHide) View.GONE else View.VISIBLE
        if (view.visibility != targetVisibility) {
            view.visibility = targetVisibility
            if (shouldHide) {
                cancelSnapAndTouchState()
                if (!isExpandedFlow.value && isWindowExpandedLayoutFlow.value) {
                    completeCollapseWindowShrink()
                }
            }
        }
        syncOverlayLifecycleVisibility(isVisible = !shouldHide)
        if (!shouldHide &&
            !isBubblePressedFlow.value &&
            !isBubbleDraggingFlow.value &&
            edgeSnapAnimator?.isRunning != true
        ) {
            repositionWindowToCurrentState()
        }
    }

    /**
     * Binds [lifecycleRegistry] to overlay visibility so `collectAsStateWithLifecycle()` suspends
     * Room clip queries and DataStore collectors whenever the overlay is hidden or paused.
     */
    private fun syncOverlayLifecycleVisibility(isVisible: Boolean) {
        val current = lifecycleRegistry.currentState
        if (!current.isAtLeast(Lifecycle.State.CREATED)) return
        if (isVisible) {
            if (!current.isAtLeast(Lifecycle.State.STARTED)) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            }
            if (!lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
        } else {
            if (current.isAtLeast(Lifecycle.State.RESUMED)) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            }
            if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            }
        }
    }

    private fun repositionWindowToCurrentState() {
        dragLayoutCoalescer.reset()
        val params = layoutParams ?: return
        val bounds = readScreenSafeBounds()
        val prefs = bubblePrefsFlow.value

        if (isExpandedFlow.value || isWindowExpandedLayoutFlow.value) {
            val geometry = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
                edge = currentEdgeFlow.value,
                verticalFraction = currentVerticalFraction,
                panelSize = prefs.panelSize,
                bubbleSize = prefs.bubbleSize,
                bounds = bounds,
                customXOffsetPx = customPanelX,
                customYOffsetPx = customPanelY,
            )
            expandedGeometryFlow.value = geometry
            val rect = geometry.windowRect
            params.x = rect.xPx
            params.y = rect.yPx
            params.width = rect.widthPx
            params.height = rect.heightPx
        } else {
            val rect = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                edge = currentEdgeFlow.value,
                verticalFraction = currentVerticalFraction,
                bubbleDiameterDp = prefs.bubbleSize.diameterDp,
                bounds = bounds,
            )
            val hasFeedbackPill = appContainer.quickBubbleCoordinator.runtimeState.value.captureFeedback !is BubbleCaptureFeedback.Idle
            val extraPillWidthPx = if (hasFeedbackPill) bounds.dpToPx(170f) else 0
            params.width = rect.widthPx + extraPillWidthPx
            params.height = rect.heightPx
            params.x = if (currentEdgeFlow.value == QuickBubbleEdge.RIGHT) {
                (rect.xPx - extraPillWidthPx).coerceAtLeast(bounds.safeLeftPx)
            } else {
                rect.xPx
            }
            params.y = rect.yPx
        }
        updateWindowLayoutSafely()
    }

    private fun cancelSnapAndTouchState() {
        dragLayoutCoalescer.reset()
        collapsedHoldJob?.cancel()
        collapsedHoldJob = null
        dismissTargetHideJob?.cancel()
        dismissTargetHideJob = null
        collapseWindowShrinkJob?.cancel()
        collapseWindowShrinkJob = null
        edgeSnapAnimator?.cancel()
        edgeSnapAnimator = null
        dismissExitAnimator?.cancel()
        dismissExitAnimator = null
        velocityTracker?.recycle()
        velocityTracker = null
        isBubblePressedFlow.value = false
        isBubbleDraggingFlow.value = false
        isDismissTargetVisibleFlow.value = false
        isOverDismissTargetFlow.value = false
        dismissTargetRevealedThisDrag = false
        bubbleHoldProgressFlow.value = 0f
        panelDragActive = false
        activeBubblePointerId = MotionEvent.INVALID_POINTER_ID
        dismissTargetContainer?.visibility = View.GONE
    }

    private fun handleCollapsedMotionEvent(event: MotionEvent): Boolean {
        if (isDismissing) return true
        val params = layoutParams ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> return false

            MotionEvent.ACTION_DOWN -> {
                activeBubblePointerId = event.getPointerId(0)
                val wasAnimatingSnap = edgeSnapAnimator?.isRunning == true
                edgeSnapAnimator?.cancel()
                edgeSnapAnimator = null
                dismissTargetHideJob?.cancel()
                dismissTargetHideJob = null
                isBubbleDraggingFlow.value = false
                isIdleDimmedFlow.value = false
                dismissTargetRevealedThisDrag = false
                isOverDismissTargetFlow.value = false
                isDismissTargetVisibleFlow.value = false

                // Dismiss ephemeral pill at touch-down so collapsed window width matches tight handle rect during drag
                if (appContainer.quickBubbleCoordinator.runtimeState.value.captureFeedback !is BubbleCaptureFeedback.Idle) {
                    feedbackClearJob?.cancel()
                    appContainer.quickBubbleCoordinator.clearCaptureFeedback()
                    repositionWindowToCurrentState()
                }

                val bounds = readScreenSafeBounds()
                dragSafeBounds = bounds
                val targetLayout = QuickBubbleGeometryEngine.computeDismissTargetLayout(bounds)
                dragDismissTarget = targetLayout
                ensureDismissTargetPrepared(targetLayout)
                dismissTargetContainer?.visibility = View.GONE

                dragStartEdge = if (wasAnimatingSnap) {
                    QuickBubbleGeometryEngine.snapEdgeForCenterX(params.x + (params.width / 2), bounds)
                } else {
                    currentEdgeFlow.value
                }
                dragOriginWindowX = params.x
                dragOriginWindowY = params.y
                dragOriginRawX = event.rawX
                dragOriginRawY = event.rawY

                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain()?.apply { addMovement(event) }

                bubbleGestureMachine.onDown(event.rawX, event.rawY, event.eventTime)
                isBubblePressedFlow.value = true
                startCollapsedHoldTimer()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (activeBubblePointerId == MotionEvent.INVALID_POINTER_ID) return false
                if (event.findPointerIndex(activeBubblePointerId) < 0) return true
                velocityTracker?.addMovement(event)
                val wasDragging = bubbleGestureMachine.dragging
                bubbleGestureMachine.onMove(event.rawX, event.rawY)
                if (bubbleGestureMachine.dragging) {
                    if (!wasDragging) {
                        val (compensatedOriginX, compensatedOriginY) =
                            QuickBubbleGeometryEngine.computeSlopCompensatedDragOrigin(
                                downRawX = dragOriginRawX,
                                downRawY = dragOriginRawY,
                                breakawayRawX = event.rawX,
                                breakawayRawY = event.rawY,
                                touchSlopPx = bubbleTouchSlopPx,
                            )
                        dragOriginRawX = compensatedOriginX
                        dragOriginRawY = compensatedOriginY
                    }
                    if (collapsedHoldJob?.isActive == true) {
                        collapsedHoldJob?.cancel()
                        collapsedHoldJob = null
                        bubbleHoldProgressFlow.value = 0f
                    }
                    isBubbleDraggingFlow.value = true
                    val bounds = dragSafeBounds ?: readScreenSafeBounds().also { dragSafeBounds = it }
                    val targetX = dragOriginWindowX + (event.rawX - dragOriginRawX).roundToInt()
                    val targetY = dragOriginWindowY + (event.rawY - dragOriginRawY).roundToInt()
                    val (clampedX, clampedY) = QuickBubbleGeometryEngine.clampDragPositionPx(
                        xPx = targetX,
                        yPx = targetY,
                        windowWidthPx = params.width,
                        windowHeightPx = params.height,
                        bounds = bounds,
                    )
                    dragLayoutCoalescer.enqueue(clampedX, clampedY)

                    val targetLayout = dragDismissTarget
                        ?: QuickBubbleGeometryEngine.computeDismissTargetLayout(bounds).also { dragDismissTarget = it }
                    val bubbleCenterY = clampedY + (params.height / 2)
                    if (!dismissTargetRevealedThisDrag &&
                        QuickBubbleGeometryEngine.shouldRevealDismissTarget(
                            dragDeltaYPx = event.rawY - dragOriginRawY,
                            bubbleCenterYPx = bubbleCenterY,
                            bounds = bounds,
                        )
                    ) {
                        dismissTargetRevealedThisDrag = true
                        showDismissTarget(targetLayout)
                    }

                    if (dismissTargetRevealedThisDrag) {
                        val wasOver = isOverDismissTargetFlow.value
                        val nowOver = QuickBubbleGeometryEngine.isTouchInsideDismissTarget(
                            touchRawXPx = event.rawX,
                            touchRawYPx = event.rawY,
                            target = targetLayout,
                            currentlyInside = wasOver,
                        )
                        if (nowOver != wasOver) {
                            isOverDismissTargetFlow.value = nowOver
                            if (nowOver && bubblePrefsFlow.value.hapticsEnabled) {
                                overlayContainer?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        }
                    }
                }
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val liftedPointerId = event.getPointerId(event.actionIndex)
                if (liftedPointerId == activeBubblePointerId) {
                    activeBubblePointerId = MotionEvent.INVALID_POINTER_ID
                    finishCollapsedPointerUp(event)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (activeBubblePointerId == MotionEvent.INVALID_POINTER_ID) {
                    return true
                }
                activeBubblePointerId = MotionEvent.INVALID_POINTER_ID
                finishCollapsedPointerUp(event)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                activeBubblePointerId = MotionEvent.INVALID_POINTER_ID
                collapsedHoldJob?.cancel()
                collapsedHoldJob = null
                bubbleHoldProgressFlow.value = 0f
                isBubblePressedFlow.value = false
                velocityTracker?.recycle()
                velocityTracker = null
                dismissTargetRevealedThisDrag = false
                hideDismissTargetSmoothly()

                if (bubbleGestureMachine.onCancel() == BubbleGestureResult.DragEnded) {
                    handleRawBubbleDragEnd(0f, 0f)
                } else {
                    isBubbleDraggingFlow.value = false
                }
                return true
            }

            else -> return true
        }
    }

    private fun finishCollapsedPointerUp(event: MotionEvent) {
        collapsedHoldJob?.cancel()
        collapsedHoldJob = null
        bubbleHoldProgressFlow.value = 0f
        isBubblePressedFlow.value = false

        var vx = 0f
        var vy = 0f
        velocityTracker?.let { vt ->
            vt.addMovement(event)
            vt.computeCurrentVelocity(1000, maxFlingVelocityPx)
            vx = vt.xVelocity
            vy = vt.yVelocity
            vt.recycle()
        }
        velocityTracker = null

        when (bubbleGestureMachine.onUp()) {
            BubbleGestureResult.SingleTap -> {
                isBubbleDraggingFlow.value = false
                hideDismissTargetSmoothly()
                if (bubblePrefsFlow.value.hapticsEnabled) {
                    overlayContainer?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                setExpanded(true)
            }
            BubbleGestureResult.DragEnded -> {
                val shouldDismiss = dismissTargetRevealedThisDrag && isOverDismissTargetFlow.value
                val targetLayout = dragDismissTarget
                dismissTargetRevealedThisDrag = false
                if (shouldDismiss && targetLayout != null) {
                    handleDragDismissRelease(targetLayout)
                } else {
                    hideDismissTargetSmoothly()
                    handleRawBubbleDragEnd(vx, vy)
                }
            }
            else -> {
                isBubbleDraggingFlow.value = false
                dismissTargetRevealedThisDrag = false
                hideDismissTargetSmoothly()
            }
        }
    }

    private fun handleDragDismissRelease(target: DismissTargetLayout) {
        if (isDismissing) return
        dragLayoutCoalescer.flushNow()
        val params = layoutParams ?: return
        isDismissing = true
        idleTimerJob?.cancel()
        collapsedHoldJob?.cancel()
        edgeSnapAnimator?.cancel()
        edgeSnapAnimator = null
        dismissTargetHideJob?.cancel()
        dismissTargetHideJob = null
        dragSafeBounds = null
        dragDismissTarget = null
        isBubbleDraggingFlow.value = false

        val prefs = bubblePrefsFlow.value
        if (prefs.hapticsEnabled) {
            overlayContainer?.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                },
            )
        }

        // Persist TEMPORARILY_DISMISSED asynchronously while preserving position & clipboard data
        val persistJob = serviceScope.launch {
            withContext(NonCancellable) {
                runCatching {
                    appContainer.quickBubblePreferencesRepository.setTemporarilyDismissed()
                }
            }
        }

        val reduced = userPrefsFlow.value.reducedMotionEnabled ||
            prefs.animationIntensity == QuickBubbleAnimationIntensity.MINIMAL

        if (reduced) {
            serviceScope.launch {
                persistJob.join()
                if (isDismissing) {
                    isDismissing = false
                    isDismissTargetVisibleFlow.value = false
                    isOverDismissTargetFlow.value = false
                    detachOverlayView()
                    stopSelf()
                }
            }
            return
        }

        val startX = params.x
        val startY = params.y
        val destX = target.targetCenterXPx - (params.width / 2)
        val destY = target.targetCenterYPx - (params.height / 2)

        dismissExitAnimator?.cancel()
        var cancelled = false
        dismissExitAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 190L
            interpolator = null
            addUpdateListener { anim ->
                val eased = QuickBubbleGeometryEngine.evaluateSnapEase(anim.animatedFraction)
                params.x = (startX + (destX - startX) * eased).roundToInt()
                params.y = (startY + (destY - startY) * eased).roundToInt()
                updateWindowLayoutSafely()

                val bubbleScale = (1f - 0.65f * eased).coerceAtLeast(0.15f)
                overlayContainer?.apply {
                    alpha = (1f - eased).coerceIn(0f, 1f)
                    scaleX = bubbleScale
                    scaleY = bubbleScale
                }

                val targetScale = (1f - 0.35f * eased).coerceAtLeast(0.5f)
                dismissTargetContainer?.apply {
                    alpha = (1f - eased).coerceIn(0f, 1f)
                    scaleX = targetScale
                    scaleY = targetScale
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        dismissExitAnimator = null
                        serviceScope.launch {
                            persistJob.join()
                            if (isDismissing) {
                                isDismissing = false
                                isDismissTargetVisibleFlow.value = false
                                isOverDismissTargetFlow.value = false
                                detachOverlayView()
                                stopSelf()
                            }
                        }
                    }
                }
            })
            start()
        }
    }

    private fun startCollapsedHoldTimer() {
        collapsedHoldJob?.cancel()
        bubbleHoldProgressFlow.value = 0f
        collapsedHoldJob = serviceScope.launch {
            val holdMs = bubblePrefsFlow.value.longPressDurationMs.coerceAtLeast(180L)
            val startUptime = SystemClock.uptimeMillis()
            while (isActive) {
                val elapsed = SystemClock.uptimeMillis() - startUptime
                val fraction = (elapsed.toFloat() / holdMs.toFloat()).coerceIn(0f, 1f)
                bubbleHoldProgressFlow.value = fraction
                if (elapsed >= holdMs) break
                delay(16L)
            }
            bubbleHoldProgressFlow.value = 0f
            val result = bubbleGestureMachine.onLongPressTimeout(
                nowMs = SystemClock.uptimeMillis(),
                longPressDurationMs = holdMs,
            )
            if (result == BubbleGestureResult.LongPressSave) {
                if (bubblePrefsFlow.value.hapticsEnabled) {
                    overlayContainer?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                }
                triggerPressAndHoldCapture()
            }
        }
    }

    private fun handleRawBubbleDragEnd(velocityXPxPerSec: Float, velocityYPxPerSec: Float) {
        dragLayoutCoalescer.flushNow()
        val params = layoutParams ?: return
        val bounds = dragSafeBounds ?: readScreenSafeBounds()
        dragSafeBounds = null
        val prefs = bubblePrefsFlow.value

        val snapTarget = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
            startEdge = dragStartEdge,
            startXPx = dragOriginWindowX,
            startYPx = dragOriginWindowY,
            currentXPx = params.x,
            currentYPx = params.y,
            windowWidthPx = params.width,
            windowHeightPx = params.height,
            velocityXPxPerSec = velocityXPxPerSec,
            velocityYPxPerSec = velocityYPxPerSec,
            touchSlopPx = bubbleTouchSlopPx,
            bubbleDiameterDp = prefs.bubbleSize.diameterDp,
            bounds = bounds,
        )
        val targetEdge = snapTarget.rect.edge
        val newFraction = snapTarget.verticalFraction
        val snappedRect = snapTarget.rect

        currentEdgeFlow.value = targetEdge
        currentVerticalFraction = newFraction
        // Morph pill smoothly back toward docked half-pill as it glides onto edge
        isBubbleDraggingFlow.value = false

        val reduced = userPrefsFlow.value.reducedMotionEnabled ||
            prefs.animationIntensity == QuickBubbleAnimationIntensity.MINIMAL
        val startX = params.x
        val startY = params.y
        val distancePx = hypot((snappedRect.xPx - startX).toDouble(), (snappedRect.yPx - startY).toDouble())

        edgeSnapAnimator?.cancel()
        if (reduced || distancePx < 2.0) {
            params.x = snappedRect.xPx
            params.y = snappedRect.yPx
            updateWindowLayoutSafely()
            if (prefs.rememberPosition) {
                serviceScope.launch {
                    appContainer.quickBubblePreferencesRepository.savePosition(targetEdge, newFraction)
                }
            }
            resetIdleTimer()
            return
        }

        val durationMs = QuickBubbleGeometryEngine.computeSnapDurationMs(
            distancePx = distancePx,
            velocityXPxPerSec = velocityXPxPerSec,
            density = bounds.density,
        )
        var animatorCancelled = false
        edgeSnapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = null
            addUpdateListener { anim ->
                val eased = QuickBubbleGeometryEngine.evaluateSnapEase(anim.animatedFraction)
                params.x = (startX + (snappedRect.xPx - startX) * eased).roundToInt()
                params.y = (startY + (snappedRect.yPx - startY) * eased).roundToInt()
                updateWindowLayoutSafely()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: Animator) {
                    animatorCancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!animatorCancelled) {
                        edgeSnapAnimator = null
                        if (prefs.rememberPosition) {
                            serviceScope.launch {
                                appContainer.quickBubblePreferencesRepository.savePosition(targetEdge, newFraction)
                            }
                        }
                        resetIdleTimer()
                    }
                }
            })
            start()
        }
    }

    private fun handlePanelDragStart() {
        val params = layoutParams ?: return
        dragSafeBounds = readScreenSafeBounds()
        panelDragOriginWindowX = params.x
        panelDragOriginWindowY = params.y
        panelDragOriginRawX = latestDispatchRawX
        panelDragOriginRawY = latestDispatchRawY
        panelDragActive = true
    }

    private fun handlePanelRawDrag() {
        if (!panelDragActive) return
        val params = layoutParams ?: return
        val bounds = dragSafeBounds ?: readScreenSafeBounds().also { dragSafeBounds = it }
        val targetX = panelDragOriginWindowX + (latestDispatchRawX - panelDragOriginRawX).roundToInt()
        val targetY = panelDragOriginWindowY + (latestDispatchRawY - panelDragOriginRawY).roundToInt()
        val (clampedX, clampedY) = QuickBubbleGeometryEngine.clampDragPositionPx(
            xPx = targetX,
            yPx = targetY,
            windowWidthPx = params.width,
            windowHeightPx = params.height,
            bounds = bounds,
        )
        customPanelX = clampedX
        customPanelY = clampedY

        val currentHandleOffsetDp = expandedGeometryFlow.value?.handleOffsetYDp
        if (currentHandleOffsetDp != null) {
            currentVerticalFraction = QuickBubbleGeometryEngine.reconcileVerticalFractionFromDraggedPanel(
                panelYPx = clampedY,
                handleOffsetYDp = currentHandleOffsetDp,
                bubbleDiameterDp = bubblePrefsFlow.value.bubbleSize.diameterDp,
                bounds = bounds,
            )
        }

        dragLayoutCoalescer.enqueue(clampedX, clampedY)
    }

    private fun handlePanelDragEnd() {
        if (!panelDragActive) return
        dragLayoutCoalescer.flushNow()
        panelDragActive = false
        dragSafeBounds = null
        val prefs = bubblePrefsFlow.value
        if (prefs.rememberPosition) {
            val edgeToSave = currentEdgeFlow.value
            val fractionToSave = currentVerticalFraction
            serviceScope.launch {
                appContainer.quickBubblePreferencesRepository.savePosition(edgeToSave, fractionToSave)
            }
        }
    }

    private inner class OverlayTouchContainer(context: Context) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK && expansionPhaseFlow.value.isExpandedTarget) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    setExpanded(false)
                }
                return true
            }
            return super.dispatchKeyEvent(event)
        }

        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            val phase = expansionPhaseFlow.value
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                if (phase.isExpandedTarget) {
                    setExpanded(false)
                    return true
                }
                if (phase == QuickBubbleExpansionPhase.COLLAPSING) {
                    completeCollapseWindowShrink()
                }
                return false
            }
            latestDispatchRawX = ev.rawX
            latestDispatchRawY = ev.rawY
            when (phase) {
                QuickBubbleExpansionPhase.COLLAPSING -> {
                    if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                        val bounds = readScreenSafeBounds()
                        val collapsedRect = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                            edge = currentEdgeFlow.value,
                            verticalFraction = currentVerticalFraction,
                            bubbleDiameterDp = bubblePrefsFlow.value.bubbleSize.diameterDp,
                            bounds = bounds,
                        )
                        val hitHandle = QuickBubbleGeometryEngine.isPointInsideRect(
                            rawXPx = ev.rawX,
                            rawYPx = ev.rawY,
                            rect = collapsedRect,
                            paddingPx = bounds.dpToPx(8f),
                        )
                        val nextPhase = QuickBubbleExpansionStateMachine.onTouchDownDuringCollapse(
                            current = phase,
                            hitCollapsedHandle = hitHandle,
                        )
                        return if (nextPhase == QuickBubbleExpansionPhase.EXPANDING) {
                            setExpanded(true)
                            true
                        } else {
                            completeCollapseWindowShrink()
                            false
                        }
                    }
                    return false
                }

                QuickBubbleExpansionPhase.COLLAPSED -> {
                    return handleCollapsedMotionEvent(ev)
                }

                QuickBubbleExpansionPhase.EXPANDING,
                QuickBubbleExpansionPhase.EXPANDED,
                -> {
                    if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                        handlePanelDragEnd()
                    }
                    return super.dispatchTouchEvent(ev)
                }
            }
        }
    }

    /**
     * Primary Interaction B — Press and Hold to Save.
     * On Android 10+ when another app is in focus, uses the transparent 1x1px [QuickBubbleCaptureActivity]
     * to legally acquire foreground focus for ~50ms, verify the Room save, and return seamlessly while
     * keeping the Quick Bubble collapsed.
     */
    private fun triggerPressAndHoldCapture() {
        isIdleDimmedFlow.value = false
        val coordinator = appContainer.quickBubbleCoordinator
        coordinator.reportCaptureFeedback(BubbleCaptureFeedback.Capturing())

        val canReadDirectly = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            coordinator.runtimeState.value.isMainAppInForeground

        if (canReadDirectly) {
            serviceScope.launch {
                val feedback = runCatching {
                    val userPrefs = appContainer.preferencesRepository.preferences.first()
                    val routingRules = appContainer.powerToolsRepository.routingRules.first()
                    val outcome = appContainer.clipboardEngine.captureFromClipboard(
                        preferences = userPrefs,
                        isManual = true,
                        routingRules = routingRules,
                    )
                    QuickBubbleCaptureActivity.mapOutcomeToFeedback(outcome)
                }.getOrElse {
                    BubbleCaptureFeedback.Error("Capture failed")
                }
                coordinator.reportCaptureFeedback(feedback)
            }
        } else {
            val captureIntent = Intent(this, QuickBubbleCaptureActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                )
            }
            runCatching {
                startActivity(captureIntent)
            }.onFailure {
                coordinator.reportCaptureFeedback(
                    BubbleCaptureFeedback.Error("Open ClipVault to capture"),
                )
            }
        }
    }

    /**
     * Mandatory Interaction 1 — SINGLE TAP on a clip inside the expanded workspace:
     * Instant Direct Paste into the currently focused editable field of the underlying app,
     * with strict safety validation, single-attempt ACTION_PASTE verification, and honest Copy fallback.
     */
    private fun handleDirectPasteClip(clip: ClipItem) {
        if (directPasteInFlight) return
        directPasteInFlight = true
        val coordinator = appContainer.quickBubbleCoordinator

        serviceScope.launch {
            try {
                // Ensure overlay does NOT hold input focus (e.g., if user just typed in Quick Bubble search)
                // so Android returns active input focus cleanly to the underlying app's editable field.
                if (isInputFocusableFlow.value) {
                    setWindowFocusable(false)
                    delay(120L)
                }

                val writeClipboard: () -> Boolean = {
                    appContainer.clipboardEngine.copyTextToSystemClipboard(
                        label = clip.title.ifBlank { "ClipVault" },
                        text = clip.content,
                        isSensitive = clip.isSensitive,
                    )
                }

                val a11yService = QuickPasteAccessibilityService.currentInstance()
                if (a11yService == null) {
                    val copied = writeClipboard()
                    if (copied) {
                        appContainer.clipRepository.recordCopy(clip.id)
                    }
                    val reason = QuickPasteFailureReason.SERVICE_NOT_ENABLED
                    coordinator.reportRowActionFeedback(
                        clipId = clip.id,
                        kind = ClipRowFeedbackKind.FALLBACK_COPIED,
                        message = reason.userMessage,
                        offerEnableAccessibility = reason.canOfferEnableAccessibility,
                    )
                    scheduleWorkspaceNoticeClear(3_200L)
                    return@launch
                }

                val result = a11yService.performDirectPaste(
                    clipId = clip.id,
                    textToPaste = clip.content,
                    writeClipboard = writeClipboard,
                )

                when (result) {
                    is QuickPasteResult.Pasted -> {
                        appContainer.clipRepository.recordCopy(clip.id)
                        coordinator.reportRowActionFeedback(
                            clipId = clip.id,
                            kind = ClipRowFeedbackKind.PASTED,
                            message = "Pasted",
                        )
                        // Brief confirmation beat before smooth workspace collapse
                        delay(180L)
                        setExpanded(false)
                        coordinator.clearWorkspaceNotice()
                    }

                    is QuickPasteResult.FallbackCopied -> {
                        if (result.copiedToClipboard) {
                            appContainer.clipRepository.recordCopy(clip.id)
                        }
                        // Never pretend content was pasted; keep workspace open and inform user clearly
                        coordinator.reportRowActionFeedback(
                            clipId = clip.id,
                            kind = ClipRowFeedbackKind.FALLBACK_COPIED,
                            message = result.reason.userMessage,
                            offerEnableAccessibility = result.reason.canOfferEnableAccessibility,
                        )
                        scheduleWorkspaceNoticeClear(2_800L)
                    }
                }
            } finally {
                directPasteInFlight = false
            }
        }
    }

    /**
     * Mandatory Interaction 2 — LONG PRESS on a clip inside the expanded workspace:
     * Copy Only to system clipboard. Never pastes, never requires a focused field,
     * and keeps the workspace open unless the user explicitly enabled `autoHideAfterCopy`.
     */
    private fun handleCopyOnlyClip(clip: ClipItem) {
        val copied = appContainer.clipboardEngine.copyTextToSystemClipboard(
            label = clip.title.ifBlank { "ClipVault" },
            text = clip.content,
            isSensitive = clip.isSensitive,
        )
        if (copied) {
            appContainer.quickBubbleCoordinator.reportRowActionFeedback(
                clipId = clip.id,
                kind = ClipRowFeedbackKind.COPIED,
                message = "Copied to clipboard",
            )
            scheduleWorkspaceNoticeClear(1_600L)
            serviceScope.launch {
                appContainer.clipRepository.recordCopy(clip.id)
                if (bubblePrefsFlow.value.autoHideAfterCopy) {
                    delay(240L)
                    setExpanded(false)
                }
            }
        }
    }

    private fun scheduleWorkspaceNoticeClear(durationMs: Long) {
        workspaceNoticeClearJob?.cancel()
        workspaceNoticeClearJob = serviceScope.launch {
            delay(durationMs)
            appContainer.quickBubbleCoordinator.clearWorkspaceNotice()
        }
    }

    private fun openAccessibilitySettings() {
        setExpanded(expanded = false, immediateWindowShrink = true)
        runCatching {
            startActivity(OverlayPermissionHelper.createAccessibilitySettingsIntent())
        }
    }

    private fun openMainActivity(openBubbleSettings: Boolean) {
        setExpanded(expanded = false, immediateWindowShrink = true)
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (openBubbleSettings) {
                putExtra(MainActivity.EXTRA_OPEN_QUICK_BUBBLE_SETTINGS, true)
            }
        }
        runCatching { startActivity(intent) }
    }

    private fun scheduleFeedbackClear() {
        feedbackClearJob?.cancel()
        feedbackClearJob = serviceScope.launch {
            delay(1_850L)
            appContainer.quickBubbleCoordinator.clearCaptureFeedback()
            if (!isExpandedFlow.value) {
                repositionWindowToCurrentState()
            }
            resetIdleTimer()
        }
    }

    private fun resetIdleTimer() {
        idleTimerJob?.cancel()
        isIdleDimmedFlow.value = false
        val idleSecs = bubblePrefsFlow.value.autoHideIdleSeconds
        if (idleSecs <= 0 || isExpandedFlow.value) return
        idleTimerJob = serviceScope.launch {
            delay(idleSecs * 1_000L)
            if (!isExpandedFlow.value) {
                isIdleDimmedFlow.value = true
            }
        }
    }

    private fun updateWindowLayoutSafely() {
        val view = overlayContainer ?: return
        val params = layoutParams ?: return
        if (!isOverlayAttached) return
        if (params.x == lastAppliedWindowX &&
            params.y == lastAppliedWindowY &&
            params.width == lastAppliedWindowWidth &&
            params.height == lastAppliedWindowHeight &&
            params.flags == lastAppliedWindowFlags
        ) {
            return
        }
        lastAppliedWindowX = params.x
        lastAppliedWindowY = params.y
        lastAppliedWindowWidth = params.width
        lastAppliedWindowHeight = params.height
        lastAppliedWindowFlags = params.flags

        runCatching {
            windowManager.updateViewLayout(view, params)
        }.onFailure {
            // Permission may have been revoked mid-session: recover gracefully without crashing
            if (!OverlayPermissionHelper.canDrawOverlays(this)) {
                appContainer.quickBubbleCoordinator.updateOverlayPermission(false)
                stopSelf()
            }
        }
    }

    private fun readScreenSafeBounds(): ScreenSafeBounds {
        val density = resources.displayMetrics.density
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            val imeInsets = metrics.windowInsets.getInsets(WindowInsets.Type.ime())
            ScreenSafeBounds(
                screenWidthPx = bounds.width(),
                screenHeightPx = bounds.height(),
                insetLeftPx = insets.left,
                insetTopPx = insets.top,
                insetRightPx = insets.right,
                insetBottomPx = insets.bottom,
                imeBottomPx = maxOf(imeInsets.bottom, lastObservedImeBottomPx),
                density = density,
            )
        } else {
            val dm = resources.displayMetrics
            val statusBarRes = resources.getIdentifier("status_bar_height", "dimen", "android")
            val topInset = if (statusBarRes > 0) resources.getDimensionPixelSize(statusBarRes) else (24 * density).roundToInt()
            ScreenSafeBounds(
                screenWidthPx = dm.widthPixels,
                screenHeightPx = dm.heightPixels,
                insetTopPx = topInset,
                insetBottomPx = (48 * density).roundToInt(),
                imeBottomPx = lastObservedImeBottomPx,
                density = density,
            )
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "ClipVault Quick Bubble",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps ClipVault's floating clipboard companion accessible above other apps"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(isPaused: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val togglePauseIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, QuickBubbleOverlayService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            12,
            Intent(this, QuickBubbleOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(if (isPaused) "ClipVault Quick Bubble paused" else "ClipVault Quick Bubble active")
            .setContentText(
                if (isPaused) "Tap Resume to show the floating clipboard handle"
                else "Tap bubble to expand · Hold to save clipboard",
            )
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, if (isPaused) "Resume" else "Pause", togglePauseIntent)
            .addAction(0, "Turn Off", stopIntent)
            .build()
    }

    private fun startForegroundSafely(isPaused: Boolean): Boolean {
        if (lastForegroundPausedState == isPaused) return true
        val notification = buildNotification(isPaused)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            lastForegroundPausedState = isPaused
            true
        }.getOrDefault(false)
    }
}
