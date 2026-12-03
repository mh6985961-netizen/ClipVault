package com.example.ui.quickbubble

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.motion.SpringTokens
import com.example.domain.quickbubble.BubbleCaptureFeedback
import com.example.domain.quickbubble.BubbleGestureResult
import com.example.domain.quickbubble.BubbleGestureStateMachine
import com.example.domain.quickbubble.ClipRowFeedbackKind
import com.example.domain.quickbubble.QuickBubbleAnimationIntensity
import com.example.domain.quickbubble.QuickBubbleEdge
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.domain.quickbubble.QuickBubbleWorkspaceNotice
import com.example.ui.motion.floatSpec
import com.example.ui.motion.toComposeSpring
import com.example.ui.theme.ClipVaultThemeTokens
import com.example.ui.theme.ExpressiveShapes
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.performExpressiveTick
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * Shared ClipVault floating handle used both as:
 * 1. The persistent collapsed system-wide floating handle (Messenger-style edge-attached half-pill
 *    capsule when docked flush to the screen bezel; morphs into a floating pill while dragged).
 * 2. The overlapping circular handle on the bottom-right edge of the expanded workspace.
 *
 * Strictly enforces the two primary interactions:
 * - Single tap -> Expand (when collapsed) or Collapse (when expanded)
 * - Press & hold (for [longPressDurationMs]) -> Capture current clipboard immediately
 */
@Composable
fun QuickBubbleHandleOrb(
    sizeDp: Int,
    isExpanded: Boolean,
    isDarkAppearance: Boolean,
    longPressDurationMs: Long,
    hapticsEnabled: Boolean,
    captureFeedback: BubbleCaptureFeedback,
    onSingleTap: () -> Unit,
    onLongPressSave: () -> Unit,
    onDragDelta: ((Float, Float) -> Unit)?,
    onDragEnd: (() -> Unit)?,
    idleDimmed: Boolean = false,
    dockedEdge: QuickBubbleEdge = QuickBubbleEdge.RIGHT,
    isDragging: Boolean = false,
    isOverDismissTarget: Boolean = false,
    reducedMotion: Boolean = false,
    useExternalTouchController: Boolean = false,
    externalPressed: Boolean = false,
    externalHoldProgress: Float = 0f,
    externalHoldProgressProvider: (() -> Float)? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val touchSlopPx = LocalViewConfiguration.current.touchSlop
    val gestureMachine = remember(touchSlopPx) {
        BubbleGestureStateMachine(touchSlopPx = touchSlopPx.coerceAtLeast(16f))
    }

    val latestTap by rememberUpdatedState(onSingleTap)
    val latestLongPress by rememberUpdatedState(onLongPressSave)
    val latestDragDelta by rememberUpdatedState(onDragDelta)
    val latestDragEnd by rememberUpdatedState(onDragEnd)
    val latestHoldMs by rememberUpdatedState(longPressDurationMs)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)

    var internalPressed by remember { mutableStateOf(false) }
    val internalHoldProgress = remember { Animatable(0f) }

    val effectivePressed = if (useExternalTouchController) externalPressed else internalPressed

    val extendedColors = ClipVaultThemeTokens.extendedColors
    val feedbackAccentColor = when (captureFeedback) {
        is BubbleCaptureFeedback.Saved -> extendedColors.semanticSuccess
        is BubbleCaptureFeedback.UpdatedDuplicate,
        is BubbleCaptureFeedback.AlreadySaved,
        -> MaterialTheme.colorScheme.primary
        is BubbleCaptureFeedback.SensitiveNotice -> extendedColors.semanticWarning
        is BubbleCaptureFeedback.Empty,
        is BubbleCaptureFeedback.Error,
        -> MaterialTheme.colorScheme.error
        is BubbleCaptureFeedback.Capturing -> MaterialTheme.colorScheme.primary
        BubbleCaptureFeedback.Idle -> MaterialTheme.colorScheme.primary
    }

    val ringColor by animateColorAsState(
        targetValue = when {
            isOverDismissTarget -> MaterialTheme.colorScheme.error
            captureFeedback !is BubbleCaptureFeedback.Idle -> feedbackAccentColor
            effectivePressed || isDragging -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
        },
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.toComposeSpring() else SpringTokens.Snappy.toComposeSpring(),
        label = "qb_orb_ring",
    )

    val orbScaleState = animateFloatAsState(
        targetValue = when {
            isOverDismissTarget -> 0.94f
            captureFeedback is BubbleCaptureFeedback.Saved -> 1.08f
            isDragging -> 1.05f
            effectivePressed -> 0.92f
            else -> 1f
        },
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else SpringTokens.Bouncy.floatSpec(),
        label = "qb_orb_scale",
    )

    val idleAlphaState = animateFloatAsState(
        targetValue = if (idleDimmed && !effectivePressed && !isDragging && captureFeedback is BubbleCaptureFeedback.Idle) {
            0.54f
        } else {
            1f
        },
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else SpringTokens.Smooth.floatSpec(),
        label = "qb_orb_idle_alpha",
    )

    // Capsule corner shape: edge-attached half-pill when docked flush, full round pill while dragging/expanded
    val fullCorner = (sizeDp / 2f).dp
    val edgeCorner = if (isExpanded || isDragging) fullCorner else 4.dp
    val handleShape = remember(isExpanded, isDragging, dockedEdge, sizeDp) {
        when {
            isExpanded -> CircleShape
            dockedEdge == QuickBubbleEdge.RIGHT -> RoundedCornerShape(
                topStart = fullCorner,
                bottomStart = fullCorner,
                topEnd = edgeCorner,
                bottomEnd = edgeCorner,
            )
            else -> RoundedCornerShape(
                topStart = edgeCorner,
                bottomStart = edgeCorner,
                topEnd = fullCorner,
                bottomEnd = fullCorner,
            )
        }
    }

    // Subtle haptic confirmation when database save completes
    LaunchedEffect(captureFeedback.timestampMillis, captureFeedback) {
        if (latestHaptics) {
            when (captureFeedback) {
                is BubbleCaptureFeedback.Saved,
                is BubbleCaptureFeedback.UpdatedDuplicate,
                -> haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                is BubbleCaptureFeedback.Error,
                is BubbleCaptureFeedback.Empty,
                is BubbleCaptureFeedback.SensitiveNotice,
                -> haptics.performExpressiveTick()
                else -> Unit
            }
        }
    }

    val touchModifier = if (useExternalTouchController) {
        Modifier
    } else {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val downTime = SystemClock.uptimeMillis()
                gestureMachine.onDown(down.position.x, down.position.y, downTime)
                internalPressed = true

                val holdJob: Job? = scope.launch {
                    internalHoldProgress.snapTo(0f)
                    val holdMs = latestHoldMs
                    launch {
                        internalHoldProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = holdMs.toInt(), easing = LinearEasing),
                        )
                    }
                    delay(holdMs)
                    val result = gestureMachine.onLongPressTimeout(
                        nowMs = SystemClock.uptimeMillis(),
                        longPressDurationMs = holdMs,
                    )
                    if (result == BubbleGestureResult.LongPressSave) {
                        if (latestHaptics) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        latestLongPress()
                    }
                }

                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            holdJob?.cancel()
                            scope.launch { internalHoldProgress.snapTo(0f) }
                            internalPressed = false
                            when (gestureMachine.onUp()) {
                                BubbleGestureResult.SingleTap -> {
                                    if (latestHaptics) haptics.performExpressiveTick()
                                    latestTap()
                                }
                                BubbleGestureResult.DragEnded -> latestDragEnd?.invoke()
                                else -> Unit
                            }
                            break
                        } else {
                            val moveRes = gestureMachine.onMove(change.position.x, change.position.y)
                            if (moveRes is BubbleGestureResult.DragMoved) {
                                if (holdJob?.isActive == true) {
                                    holdJob.cancel()
                                    scope.launch { internalHoldProgress.snapTo(0f) }
                                }
                                change.consume()
                                latestDragDelta?.invoke(moveRes.deltaXPx, moveRes.deltaYPx)
                            }
                        }
                    }
                } catch (ce: CancellationException) {
                    if (gestureMachine.onCancel() == BubbleGestureResult.DragEnded) {
                        latestDragEnd?.invoke()
                    }
                    throw ce
                } catch (_: Throwable) {
                    if (gestureMachine.onCancel() == BubbleGestureResult.DragEnded) {
                        latestDragEnd?.invoke()
                    }
                } finally {
                    holdJob?.cancel()
                    scope.launch { internalHoldProgress.snapTo(0f) }
                    internalPressed = false
                    if (gestureMachine.pressed) {
                        gestureMachine.onCancel()
                    }
                }
            }
        }
    }

    val containerAlignment = when {
        isExpanded -> Alignment.Center
        dockedEdge == QuickBubbleEdge.RIGHT -> Alignment.CenterEnd
        else -> Alignment.CenterStart
    }

    val containerModifier = if (isExpanded) {
        modifier.size((sizeDp + 8).dp)
    } else {
        modifier
            .width((sizeDp + 6).dp)
            .height((sizeDp + 12).dp)
    }

    val pillWidthDp = if (isExpanded) sizeDp.dp else (sizeDp + 2).dp

    Box(
        contentAlignment = containerAlignment,
        modifier = containerModifier
            .graphicsLayer {
                alpha = idleAlphaState.value
                val scale = orbScaleState.value
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                role = Role.Button
                contentDescription = if (isExpanded) {
                    "ClipVault handle. Tap to collapse workspace. Press and hold to save clipboard."
                } else {
                    "ClipVault Quick Bubble. Tap to expand clipboard workspace. Press and hold to save current clipboard."
                }
            }
            .then(touchModifier),
    ) {
        // M3 Expressive solid surface: half-pill capsule docked flush on edge when collapsed,
        // overlapping circular handle when workspace is expanded.
        Surface(
            shape = handleShape,
            color = if (captureFeedback is BubbleCaptureFeedback.Saved) {
                extendedColors.semanticSuccess
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            tonalElevation = if (isDragging) 10.dp else 6.dp,
            shadowElevation = if (isExpanded) 4.dp else 0.dp,
            border = BorderStroke(1.75.dp, ringColor),
            modifier = Modifier
                .width(pillWidthDp)
                .height(sizeDp.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                when (captureFeedback) {
                    is BubbleCaptureFeedback.Saved -> {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Saved to ClipVault",
                            tint = extendedColors.onSemanticSuccess,
                            modifier = Modifier.size((sizeDp * 0.46f).dp),
                        )
                    }
                    is BubbleCaptureFeedback.UpdatedDuplicate,
                    is BubbleCaptureFeedback.AlreadySaved,
                    -> {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Already in Vault",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size((sizeDp * 0.44f).dp),
                        )
                    }
                    is BubbleCaptureFeedback.Capturing -> {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Saving clipboard",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size((sizeDp * 0.42f).dp),
                        )
                    }
                    is BubbleCaptureFeedback.SensitiveNotice -> {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = captureFeedback.label,
                            tint = extendedColors.semanticWarning,
                            modifier = Modifier.size((sizeDp * 0.42f).dp),
                        )
                    }
                    is BubbleCaptureFeedback.Empty,
                    is BubbleCaptureFeedback.Error,
                    -> {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Capture notice",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size((sizeDp * 0.42f).dp),
                        )
                    }
                    BubbleCaptureFeedback.Idle -> {
                        if (isExpanded) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Collapse ClipVault",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size((sizeDp * 0.44f).dp),
                            )
                        } else {
                            // ClipVault's Design #2 Origami Emblem + subtle bezel grip pill
                            val gripBarColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.28f)
                            val emblemSize = (sizeDp - 12).dp
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                if (dockedEdge == QuickBubbleEdge.LEFT && !isDragging) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(14.dp)
                                            .clip(CircleShape)
                                            .background(gripBarColor),
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                }
                                val emblemContext = LocalContext.current
                                val emblemRes = if (isDarkAppearance) R.drawable.ic_preview_dark_ref else R.drawable.ic_preview_light_ref
                                val emblemRequest = remember(emblemContext, emblemRes) {
                                    ImageRequest.Builder(emblemContext)
                                        .data(emblemRes)
                                        .size(192, 192)
                                        .precision(Precision.INEXACT)
                                        .crossfade(false)
                                        .build()
                                }
                                AsyncImage(
                                    model = emblemRequest,
                                    contentDescription = "ClipVault Quick Bubble",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(emblemSize)
                                        .clip(CircleShape),
                                )
                                if (dockedEdge == QuickBubbleEdge.RIGHT && !isDragging) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(14.dp)
                                            .clip(CircleShape)
                                            .background(gripBarColor),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tactile circular hold-to-save progress arc around the handle perimeter (read in draw phase only, zero per-frame Stroke allocation)
        if (effectivePressed || externalHoldProgress > 0.02f) {
            val arcColor = MaterialTheme.colorScheme.primary
            val arcPaddingEnd = if (!isExpanded && dockedEdge == QuickBubbleEdge.RIGHT) 5.dp else 0.dp
            val arcPaddingStart = if (!isExpanded && dockedEdge == QuickBubbleEdge.LEFT) 5.dp else 0.dp
            Spacer(
                modifier = Modifier
                    .padding(start = arcPaddingStart, end = arcPaddingEnd)
                    .size((sizeDp - 4).dp)
                    .drawWithCache {
                        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        onDrawBehind {
                            val holdProgress = externalHoldProgressProvider?.invoke()
                                ?: if (useExternalTouchController) externalHoldProgress else internalHoldProgress.value
                            if (holdProgress > 0.02f) {
                                drawArc(
                                    color = arcColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * holdProgress.coerceIn(0f, 1f),
                                    useCenter = false,
                                    style = stroke,
                                )
                            }
                        }
                    },
            )
        }
    }
}

/**
 * Root composable hosted inside the `WindowManager` overlay window.
 * Smoothly morphs between the collapsed floating bubble (with ephemeral save confirmation badge)
 * and the compact expanded clipboard workspace using M3 Expressive spring physics.
 */
@Composable
fun QuickBubbleOverlayRoot(
    isExpanded: Boolean,
    dockedEdge: QuickBubbleEdge,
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
    idleDimmed: Boolean,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onLongPressCapture: () -> Unit,
    onDragBubble: (Float, Float) -> Unit,
    onDragBubbleEnd: () -> Unit,
    onDragPanel: (Float, Float) -> Unit,
    onDragPanelStart: () -> Unit = {},
    onDragPanelEnd: () -> Unit = {},
    isBubblePressed: Boolean = false,
    isBubbleDragging: Boolean = false,
    isOverDismissTarget: Boolean = false,
    bubbleHoldProgress: Float = 0f,
    bubbleHoldProgressProvider: (() -> Float)? = null,
    useExternalTouchController: Boolean = false,
    originFractionX: Float = if (dockedEdge == QuickBubbleEdge.RIGHT) 0.92f else 0.08f,
    originFractionY: Float = 0.88f,
    handleOffsetYDp: Float? = null,
    isHandleAtTopPocket: Boolean = false,
    isWindowExpandedLayout: Boolean = isExpanded,
    onExpandTransitionComplete: () -> Unit = {},
    onCollapseTransitionComplete: () -> Unit = {},
    onFocusInputNeeded: (Boolean) -> Unit,
    onDirectPasteClip: (ClipItem) -> Unit,
    onCopyOnlyClip: (ClipItem) -> Unit,
    onDismissWorkspaceNotice: () -> Unit,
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
) {
    val isDarkAppearance = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val useReduced = reducedMotion || bubblePrefs.animationIntensity == QuickBubbleAnimationIntensity.MINIMAL
    val expandSpringToken = when {
        useReduced -> SpringTokens.ReducedMotion
        bubblePrefs.animationIntensity == QuickBubbleAnimationIntensity.EXPRESSIVE ->
            SpringTokens.Bouncy
        else -> SpringTokens.Snappy
    }
    val collapseSpringToken = if (useReduced) SpringTokens.ReducedMotion else SpringTokens.Snappy

    val latestOnExpandComplete by rememberUpdatedState(onExpandTransitionComplete)
    val latestOnCollapseComplete by rememberUpdatedState(onCollapseTransitionComplete)

    val expansionProgressState = animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = (if (isExpanded) expandSpringToken else collapseSpringToken).floatSpec(),
        label = "qb_workspace_expansion_progress",
        finishedListener = { finalValue ->
            if (isExpanded && finalValue >= 0.98f) {
                latestOnExpandComplete()
            } else if (!isExpanded && finalValue <= 0.02f) {
                latestOnCollapseComplete()
            }
        },
    )

    val showWorkspace by remember(isExpanded, isWindowExpandedLayout) {
        derivedStateOf { isExpanded || isWindowExpandedLayout || expansionProgressState.value > 0.005f }
    }
    val showCollapsedHandle by remember(isExpanded) {
        derivedStateOf { !isExpanded || expansionProgressState.value < 0.99f }
    }

    LaunchedEffect(isExpanded, useReduced) {
        if (useReduced) {
            if (isExpanded) {
                latestOnExpandComplete()
            } else {
                latestOnCollapseComplete()
            }
        }
    }

    val morphOrigin = remember(originFractionX, originFractionY) {
        TransformOrigin(
            pivotFractionX = originFractionX.coerceIn(0.04f, 0.96f),
            pivotFractionY = originFractionY.coerceIn(0.08f, 0.92f),
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (dockedEdge == QuickBubbleEdge.RIGHT) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        // 1. Expanded Compact Workspace unfolding directly from the bubble's actual screen origin.
        // expansionProgressState.value is read exclusively inside graphicsLayer (Draw phase) so intermediate
        // spring frames never recompose QuickBubbleOverlayRoot or QuickBubbleWorkspacePanel.
        if (showWorkspace) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = expansionProgressState.value.coerceIn(0f, 1f)
                        val scale = 0.24f + (0.76f * p)
                        scaleX = scale
                        scaleY = scale
                        alpha = (p * 1.35f).coerceIn(0f, 1f)
                        transformOrigin = morphOrigin
                    },
            ) {
                QuickBubbleWorkspacePanel(
                    recentClips = recentClips,
                    pinnedClips = pinnedClips,
                    favoriteClips = favoriteClips,
                    collections = collections,
                    bubblePrefs = bubblePrefs,
                    themeMode = themeMode,
                    maskSensitivePreviews = maskSensitivePreviews,
                    reducedMotion = reducedMotion,
                    captureFeedback = captureFeedback,
                    workspaceNotice = workspaceNotice,
                    feedbackClipId = feedbackClipId,
                    feedbackKind = feedbackKind,
                    onCollapse = onCollapse,
                    onLongPressCapture = onLongPressCapture,
                    onDragPanel = onDragPanel,
                    onDragPanelStart = onDragPanelStart,
                    onDragPanelEnd = onDragPanelEnd,
                    onFocusInputNeeded = onFocusInputNeeded,
                    onDirectPasteClip = onDirectPasteClip,
                    onCopyOnlyClip = onCopyOnlyClip,
                    onDismissNotice = onDismissWorkspaceNotice,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onTogglePin = onTogglePin,
                    onToggleFavorite = onToggleFavorite,
                    onUpdateClipContent = onUpdateClipContent,
                    onMoveClipToCollection = onMoveClipToCollection,
                    onDeleteClip = onDeleteClip,
                    onOpenMainApp = onOpenMainApp,
                    onOpenBubbleSettings = onOpenBubbleSettings,
                    onPauseBubble = onPauseBubble,
                    onSectionSelected = onSectionSelected,
                    dockedEdge = dockedEdge,
                    handleOffsetYDp = handleOffsetYDp,
                    isHandleAtTopPocket = isHandleAtTopPocket,
                )
            }
        }

        // 2. Collapsed Floating Handle (edge-attached half-pill capsule + ephemeral save badge).
        // When the window is in expanded layout during expand/collapse transitions, anchor the collapsed
        // handle at the exact same vertical offset (`handleOffsetYDp - 2dp`) so it never jumps to the
        // vertical center of the 380dp workspace window.
        if (showCollapsedHandle) {
            val feedbackMessage = when (captureFeedback) {
                is BubbleCaptureFeedback.Saved -> captureFeedback.label
                is BubbleCaptureFeedback.UpdatedDuplicate -> captureFeedback.label
                is BubbleCaptureFeedback.AlreadySaved -> captureFeedback.label
                is BubbleCaptureFeedback.SensitiveNotice -> captureFeedback.label
                is BubbleCaptureFeedback.Empty -> captureFeedback.label
                is BubbleCaptureFeedback.Error -> captureFeedback.label
                is BubbleCaptureFeedback.Capturing -> "Saving…"
                BubbleCaptureFeedback.Idle -> null
            }

            val collapsedPlacementModifier = when {
                isWindowExpandedLayout && handleOffsetYDp != null && dockedEdge == QuickBubbleEdge.LEFT ->
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(top = (handleOffsetYDp - 2f).coerceAtLeast(0f).dp)
                isWindowExpandedLayout && handleOffsetYDp != null ->
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = (handleOffsetYDp - 2f).coerceAtLeast(0f).dp)
                dockedEdge == QuickBubbleEdge.LEFT ->
                    Modifier.align(Alignment.CenterStart)
                else ->
                    Modifier.align(Alignment.CenterEnd)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = collapsedPlacementModifier.graphicsLayer {
                    val p = expansionProgressState.value.coerceIn(0f, 1f)
                    val cAlpha = (1f - (p * 1.45f)).coerceIn(0f, 1f)
                    alpha = cAlpha
                    val s = 0.88f + (0.12f * cAlpha)
                    scaleX = s
                    scaleY = s
                },
            ) {
                if (dockedEdge == QuickBubbleEdge.RIGHT && feedbackMessage != null && !isWindowExpandedLayout) {
                    QuickBubbleFeedbackPill(message = feedbackMessage, feedback = captureFeedback)
                }

                QuickBubbleHandleOrb(
                    sizeDp = bubblePrefs.bubbleSize.diameterDp,
                    isExpanded = false,
                    isDarkAppearance = isDarkAppearance,
                    longPressDurationMs = bubblePrefs.longPressDurationMs,
                    hapticsEnabled = bubblePrefs.hapticsEnabled,
                    captureFeedback = captureFeedback,
                    onSingleTap = onExpand,
                    onLongPressSave = onLongPressCapture,
                    onDragDelta = onDragBubble,
                    onDragEnd = onDragBubbleEnd,
                    idleDimmed = idleDimmed,
                    dockedEdge = dockedEdge,
                    isDragging = isBubbleDragging,
                    isOverDismissTarget = isOverDismissTarget,
                    reducedMotion = useReduced,
                    useExternalTouchController = useExternalTouchController,
                    externalPressed = isBubblePressed,
                    externalHoldProgress = bubbleHoldProgress,
                    externalHoldProgressProvider = bubbleHoldProgressProvider,
                    modifier = Modifier.testTag("qb_collapsed_bubble"),
                )

                if (dockedEdge == QuickBubbleEdge.LEFT && feedbackMessage != null && !isWindowExpandedLayout) {
                    QuickBubbleFeedbackPill(message = feedbackMessage, feedback = captureFeedback)
                }
            }
        }
    }
}

@Composable
private fun QuickBubbleFeedbackPill(
    message: String,
    feedback: BubbleCaptureFeedback,
) {
    val extendedColors = ClipVaultThemeTokens.extendedColors
    val bgColor = when (feedback) {
        is BubbleCaptureFeedback.Saved -> extendedColors.semanticSuccess
        is BubbleCaptureFeedback.SensitiveNotice -> MaterialTheme.colorScheme.tertiaryContainer
        is BubbleCaptureFeedback.Empty,
        is BubbleCaptureFeedback.Error,
        -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.inverseSurface
    }
    val fgColor = when (feedback) {
        is BubbleCaptureFeedback.Saved -> extendedColors.onSemanticSuccess
        is BubbleCaptureFeedback.SensitiveNotice -> MaterialTheme.colorScheme.onTertiaryContainer
        is BubbleCaptureFeedback.Empty,
        is BubbleCaptureFeedback.Error,
        -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.inverseOnSurface
    }

    Surface(
        shape = ExpressiveShapes.Pill,
        color = bgColor,
        shadowElevation = 6.dp,
        modifier = Modifier.testTag("qb_feedback_pill"),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = fgColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
