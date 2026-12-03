package com.example.domain.quickbubble

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Display safe bounds in physical pixels, accounting for system bars, cutouts, and IME keyboard.
 */
data class ScreenSafeBounds(
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val insetLeftPx: Int = 0,
    val insetTopPx: Int = 0,
    val insetRightPx: Int = 0,
    val insetBottomPx: Int = 0,
    val imeBottomPx: Int = 0,
    val density: Float = 3f,
) {
    val safeLeftPx: Int get() = insetLeftPx
    val safeTopPx: Int get() = insetTopPx
    val safeRightPx: Int get() = (screenWidthPx - insetRightPx).coerceAtLeast(safeLeftPx + 1)
    val safeBottomPx: Int get() = (screenHeightPx - maxOf(insetBottomPx, imeBottomPx)).coerceAtLeast(safeTopPx + 1)
    val safeWidthPx: Int get() = (safeRightPx - safeLeftPx).coerceAtLeast(1)
    val safeHeightPx: Int get() = (safeBottomPx - safeTopPx).coerceAtLeast(1)

    fun dpToPx(dp: Float): Int = (dp * density).roundToInt()
}

data class OverlayWindowRect(
    val xPx: Int,
    val yPx: Int,
    val widthPx: Int,
    val heightPx: Int,
    val edge: QuickBubbleEdge,
)

data class CollapsedSnapTarget(
    val rect: OverlayWindowRect,
    val verticalFraction: Float,
)

/**
 * Configurable gesture thresholds for Messenger-style short-distance cross-edge dragging.
 *
 * The horizontal switch distance scales dynamically from both the platform touch slop and
 * the display's safe width so short horizontal drags feel effortless and symmetric across
 * compact phones, large phones, landscape orientations, and tablets.
 */
data class CrossEdgeDragConfig(
    /** Fraction of screen safe width required for a steady/slow horizontal cross-edge switch. */
    val screenWidthThresholdFraction: Float = 0.16f,
    /** Minimum multiplier of touch slop so tiny nudges never accidentally flip edges. */
    val touchSlopMultiplier: Float = 2.5f,
    /** Floor for the horizontal distance threshold in dp. */
    val minDistanceThresholdDp: Float = 44f,
    /** Cap for the horizontal distance threshold in dp so wide screens stay effortless. */
    val maxDistanceThresholdDp: Float = 96f,
    /** Horizontal release velocity (dp/sec) toward the opposite edge that qualifies as an intentional flick. */
    val flingVelocityDpPerSec: Float = 280f,
    /** Minimum horizontal travel (multiplier of touch slop) required even on a fast flick. */
    val minFlingDistanceTouchSlopMultiplier: Float = 1.25f,
    /** Minimum horizontal travel floor in dp required for a fast flick. */
    val minFlingDistanceDp: Float = 16f,
    /**
     * Minimum horizontal-to-vertical ratio (`towardOppositeDeltaX / |deltaY|`) for a short drag
     * or fling to count as a cross-edge switch rather than vertical repositioning along the same edge.
     */
    val minHorizontalToVerticalRatio: Float = 0.55f,
    /**
     * Screen-width fraction at which a diagonal drag commits to the opposite edge regardless of
     * vertical travel (well below screen midpoint).
     */
    val diagonalOverrideWidthFraction: Float = 0.32f,
    /**
     * Horizontal release velocity (dp/sec) back toward the starting edge indicating the user
     * reversed direction mid-drag before crossing the screen midpoint.
     */
    val pullBackVelocityDpPerSec: Float = 220f,
    /**
     * Optional vertical inertia throw duration in seconds on release.
     * Defaults to `0f` so the bubble closely preserves its released vertical position.
     */
    val verticalInertiaSeconds: Float = 0f,
)

/**
 * Complete spatial geometry connecting the collapsed bubble's exact screen coordinates
 * to the expanded workspace window for continuous origin-based expansion and collapse.
 *
 * - [windowRect]: `WindowManager` layout bounds for the expanded workspace container.
 * - [originFractionX]: Normalized horizontal bubble center (`0f..1f`) inside [windowRect].
 * - [originFractionY]: Normalized vertical bubble center (`0f..1f`) inside [windowRect].
 * - [handleOffsetYDp]: Vertical offset in `dp` from the top of [windowRect] where the
 *   anchored bubble handle sits so it stays aligned with the collapsed bubble's screen Y.
 */
data class ExpandedWorkspaceGeometry(
    val windowRect: OverlayWindowRect,
    val originFractionX: Float,
    val originFractionY: Float,
    val handleOffsetYDp: Float,
    val isHandleAtTopPocket: Boolean = false,
)

data class DismissTargetLayout(
    val windowXPx: Int,
    val windowYPx: Int,
    val windowWidthPx: Int,
    val windowHeightPx: Int,
    val targetCenterXPx: Int,
    val targetCenterYPx: Int,
    val targetDiameterPx: Int,
    val hitRadiusPx: Int,
    val exitHitRadiusPx: Int,
)

/**
 * Pure-Kotlin geometry and edge-snapping calculator for Quick Bubble collapsed & expanded windows.
 * Keeps the compact workspace well inside safe screen insets so the underlying app stays clearly visible.
 */
object QuickBubbleGeometryEngine {

    private const val EDGE_MARGIN_DP = 0f
    private const val PANEL_HORIZONTAL_MARGIN_DP = 10f
    private const val PANEL_VERTICAL_MARGIN_DP = 12f
    private const val HANDLE_OVERLAP_PROTRUSION_DP = 18f
    private const val MAX_PANEL_WIDTH_FRACTION = 0.90f
    private const val MAX_PANEL_HEIGHT_FRACTION = 0.72f
    private const val FLING_EDGE_VELOCITY_DP_PER_SEC = 420f
    private const val INERTIA_THROW_SECONDS = 0.14f

    const val TOP_POCKET_HANDLE_OFFSET_Y_DP = 50f
    const val BOTTOM_POCKET_HANDLE_MARGIN_BOTTOM_DP = 0f

    const val DISMISS_TARGET_DIAMETER_DP = 64f
    const val DISMISS_TARGET_WINDOW_PADDING_DP = 22f
    private const val DISMISS_TARGET_BOTTOM_MARGIN_DP = 28f
    private const val DISMISS_TARGET_HIT_RADIUS_DP = 52f
    private const val DISMISS_TARGET_EXIT_HYSTERESIS_DP = 6f
    private const val DISMISS_REVEAL_DOWNWARD_DRAG_DP = 10f

    fun computeDismissTargetLayout(bounds: ScreenSafeBounds): DismissTargetLayout {
        val targetDiameterPx = bounds.dpToPx(DISMISS_TARGET_DIAMETER_DP)
        val windowPadPx = bounds.dpToPx(DISMISS_TARGET_WINDOW_PADDING_DP)
        val windowWidthPx = targetDiameterPx + (windowPadPx * 2)
        val windowHeightPx = targetDiameterPx + (windowPadPx * 2)
        val bottomMarginPx = bounds.dpToPx(DISMISS_TARGET_BOTTOM_MARGIN_DP)

        val centerXPx = bounds.safeLeftPx + (bounds.safeWidthPx / 2)
        val rawCenterYPx = bounds.safeBottomPx - bottomMarginPx - (targetDiameterPx / 2)
        val minCenterYPx = bounds.safeTopPx + (targetDiameterPx / 2) + bounds.dpToPx(8f)
        val centerYPx = rawCenterYPx.coerceAtLeast(minCenterYPx)

        return DismissTargetLayout(
            windowXPx = centerXPx - (windowWidthPx / 2),
            windowYPx = centerYPx - (windowHeightPx / 2),
            windowWidthPx = windowWidthPx,
            windowHeightPx = windowHeightPx,
            targetCenterXPx = centerXPx,
            targetCenterYPx = centerYPx,
            targetDiameterPx = targetDiameterPx,
            hitRadiusPx = bounds.dpToPx(DISMISS_TARGET_HIT_RADIUS_DP),
            exitHitRadiusPx = bounds.dpToPx(DISMISS_TARGET_HIT_RADIUS_DP + DISMISS_TARGET_EXIT_HYSTERESIS_DP),
        )
    }

    fun shouldRevealDismissTarget(
        dragDeltaYPx: Float,
        bubbleCenterYPx: Int,
        bounds: ScreenSafeBounds,
    ): Boolean {
        val revealThresholdPx = bounds.dpToPx(DISMISS_REVEAL_DOWNWARD_DRAG_DP).toFloat()
        if (dragDeltaYPx >= revealThresholdPx) return true
        val lowerHalfThresholdY = bounds.safeTopPx + (bounds.safeHeightPx * 0.45f).roundToInt()
        return bubbleCenterYPx >= lowerHalfThresholdY && dragDeltaYPx >= 0f
    }

    fun isTouchInsideDismissTarget(
        touchRawXPx: Float,
        touchRawYPx: Float,
        target: DismissTargetLayout,
        currentlyInside: Boolean,
    ): Boolean {
        val distance = hypot(
            (touchRawXPx - target.targetCenterXPx).toDouble(),
            (touchRawYPx - target.targetCenterYPx).toDouble(),
        )
        val radius = if (currentlyInside) target.exitHitRadiusPx else target.hitRadiusPx
        return distance <= radius
    }

    fun snapEdgeForCenterX(centerXPx: Int, bounds: ScreenSafeBounds): QuickBubbleEdge {
        val midX = bounds.safeLeftPx + (bounds.safeWidthPx / 2)
        return if (centerXPx < midX) QuickBubbleEdge.LEFT else QuickBubbleEdge.RIGHT
    }

    fun computeVerticalFraction(yPx: Int, itemHeightPx: Int, bounds: ScreenSafeBounds): Float {
        val marginPx = bounds.dpToPx(PANEL_VERTICAL_MARGIN_DP)
        val minY = bounds.safeTopPx + marginPx
        val maxY = (bounds.safeBottomPx - marginPx - itemHeightPx).coerceAtLeast(minY)
        val span = (maxY - minY).coerceAtLeast(1)
        return ((yPx - minY).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun computeCollapsedBubbleRect(
        edge: QuickBubbleEdge,
        verticalFraction: Float,
        bubbleDiameterDp: Int,
        bounds: ScreenSafeBounds,
        extraVisualPaddingDp: Int = 6,
    ): OverlayWindowRect {
        // Horizontal width leaves padding only on the inner screen-facing rounded side;
        // docked screen edge stays flush (EDGE_MARGIN_DP = 0f) for Messenger-like edge attachment.
        val widthPx = bounds.dpToPx((bubbleDiameterDp + extraVisualPaddingDp).toFloat())
        val heightPx = bounds.dpToPx((bubbleDiameterDp + extraVisualPaddingDp * 2).toFloat())
        val marginXPx = bounds.dpToPx(EDGE_MARGIN_DP)
        val marginYPx = bounds.dpToPx(PANEL_VERTICAL_MARGIN_DP)

        val xPx = when (edge) {
            QuickBubbleEdge.LEFT -> bounds.safeLeftPx + marginXPx
            QuickBubbleEdge.RIGHT -> (bounds.safeRightPx - marginXPx - widthPx).coerceAtLeast(bounds.safeLeftPx)
        }

        val minY = bounds.safeTopPx + marginYPx
        val maxY = (bounds.safeBottomPx - marginYPx - heightPx).coerceAtLeast(minY)
        val yPx = minY + ((maxY - minY) * verticalFraction.coerceIn(0f, 1f)).roundToInt()

        return OverlayWindowRect(
            xPx = xPx,
            yPx = yPx,
            widthPx = widthPx,
            heightPx = heightPx,
            edge = edge,
        )
    }

    /**
     * Clamps raw screen window coordinates strictly within display safe bounds during direct finger drag.
     */
    fun clampDragPositionPx(
        xPx: Int,
        yPx: Int,
        windowWidthPx: Int,
        windowHeightPx: Int,
        bounds: ScreenSafeBounds,
    ): Pair<Int, Int> {
        val maxX = (bounds.safeRightPx - windowWidthPx).coerceAtLeast(bounds.safeLeftPx)
        val maxY = (bounds.safeBottomPx - windowHeightPx).coerceAtLeast(bounds.safeTopPx)
        return xPx.coerceIn(bounds.safeLeftPx, maxX) to yPx.coerceIn(bounds.safeTopPx, maxY)
    }

    /**
     * Resolves the docked edge and projected vertical fraction on drag release using both position
     * and fling velocity (`VelocityTracker` px/sec).
     */
    fun resolveSnapTargetWithVelocity(
        currentXPx: Int,
        currentYPx: Int,
        windowWidthPx: Int,
        windowHeightPx: Int,
        velocityXPxPerSec: Float,
        velocityYPxPerSec: Float,
        bubbleDiameterDp: Int,
        bounds: ScreenSafeBounds,
    ): CollapsedSnapTarget {
        val flingThresholdPxPerSec = FLING_EDGE_VELOCITY_DP_PER_SEC * bounds.density
        val targetEdge = when {
            velocityXPxPerSec >= flingThresholdPxPerSec -> QuickBubbleEdge.RIGHT
            velocityXPxPerSec <= -flingThresholdPxPerSec -> QuickBubbleEdge.LEFT
            else -> snapEdgeForCenterX(currentXPx + (windowWidthPx / 2), bounds)
        }

        val projectedYPx = currentYPx + (velocityYPxPerSec * INERTIA_THROW_SECONDS).roundToInt()
        val verticalFraction = computeVerticalFraction(
            yPx = projectedYPx,
            itemHeightPx = windowHeightPx,
            bounds = bounds,
        )
        val rect = computeCollapsedBubbleRect(
            edge = targetEdge,
            verticalFraction = verticalFraction,
            bubbleDiameterDp = bubbleDiameterDp,
            bounds = bounds,
        )
        return CollapsedSnapTarget(rect = rect, verticalFraction = verticalFraction)
    }

    /**
     * Computes the effective horizontal drag distance threshold (in pixels) required to recognize
     * an intentional slow/steady cross-edge move, scaled by both [touchSlopPx] and [bounds].
     */
    fun computeCrossEdgeThresholdPx(
        touchSlopPx: Float,
        bounds: ScreenSafeBounds,
        config: CrossEdgeDragConfig = CrossEdgeDragConfig(),
    ): Float {
        val safeTouchSlop = touchSlopPx.coerceAtLeast(1f)
        val byScreenWidth = bounds.safeWidthPx * config.screenWidthThresholdFraction
        val byTouchSlop = safeTouchSlop * config.touchSlopMultiplier
        val minPx = bounds.dpToPx(config.minDistanceThresholdDp).toFloat()
        val maxPx = bounds.dpToPx(config.maxDistanceThresholdDp).toFloat().coerceAtLeast(minPx)
        val screenScaled = byScreenWidth.coerceIn(minPx, maxPx)
        return maxOf(screenScaled, byTouchSlop)
    }

    /**
     * Advances the raw drag origin by [touchSlopPx] along the initial breakaway vector so the
     * bubble separates seamlessly without a slop-sized first-frame jump on slow drags while
     * preserving full displacement on fast single-frame flicks.
     */
    fun computeSlopCompensatedDragOrigin(
        downRawX: Float,
        downRawY: Float,
        breakawayRawX: Float,
        breakawayRawY: Float,
        touchSlopPx: Float,
    ): Pair<Float, Float> {
        val dx = breakawayRawX - downRawX
        val dy = breakawayRawY - downRawY
        val distance = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (distance <= 0.001f || touchSlopPx <= 0f) return downRawX to downRawY
        val slopRatio = (touchSlopPx / distance).coerceIn(0f, 1f)
        return (downRawX + dx * slopRatio) to (downRawY + dy * slopRatio)
    }

    /**
     * Resolves the Messenger-style docking target on drag release using starting edge, drag
     * direction, horizontal/vertical displacement, release velocity, touch slop, and screen bounds.
     *
     * Behavior guarantees:
     * - Symmetric in both directions (`LEFT -> RIGHT` and `RIGHT -> LEFT`).
     * - Short horizontal drags toward the opposite edge smoothly dock to that edge without
     *   requiring crossing the screen midpoint.
     * - Fast short horizontal/diagonal flicks switch edges cleanly; mostly-vertical drags or
     *   ambiguous/tiny nudges return to [startEdge].
     * - Reversing back toward [startEdge] before crossing the midpoint returns to [startEdge].
     * - Preserves the bubble's released vertical position closely (clamped only within safe bounds).
     */
    fun resolveCrossEdgeSnapTarget(
        startEdge: QuickBubbleEdge,
        startXPx: Int,
        startYPx: Int,
        currentXPx: Int,
        currentYPx: Int,
        windowWidthPx: Int,
        windowHeightPx: Int,
        velocityXPxPerSec: Float,
        velocityYPxPerSec: Float,
        touchSlopPx: Float,
        bubbleDiameterDp: Int,
        bounds: ScreenSafeBounds,
        config: CrossEdgeDragConfig = CrossEdgeDragConfig(),
    ): CollapsedSnapTarget {
        val directionSign = if (startEdge == QuickBubbleEdge.LEFT) 1f else -1f
        val oppositeEdge = if (startEdge == QuickBubbleEdge.LEFT) QuickBubbleEdge.RIGHT else QuickBubbleEdge.LEFT

        val deltaXPx = (currentXPx - startXPx).toFloat()
        val deltaYPx = (currentYPx - startYPx).toFloat()
        val absDeltaYPx = abs(deltaYPx)

        val towardOppositeDeltaX = deltaXPx * directionSign
        val towardOppositeVelocityX = velocityXPxPerSec * directionSign
        val absVelocityY = abs(velocityYPxPerSec)

        val horizontalThresholdPx = computeCrossEdgeThresholdPx(
            touchSlopPx = touchSlopPx,
            bounds = bounds,
            config = config,
        )
        val flingVelocityThresholdPxPerSec = config.flingVelocityDpPerSec * bounds.density
        val pullBackVelocityThresholdPxPerSec = config.pullBackVelocityDpPerSec * bounds.density
        val minFlingDistancePx = maxOf(
            touchSlopPx.coerceAtLeast(1f) * config.minFlingDistanceTouchSlopMultiplier,
            bounds.dpToPx(config.minFlingDistanceDp).toFloat(),
        )
        val diagonalOverridePx = maxOf(
            horizontalThresholdPx * 1.6f,
            (bounds.safeWidthPx * config.diagonalOverrideWidthFraction)
                .coerceAtMost(bounds.dpToPx(config.maxDistanceThresholdDp * 1.75f).toFloat()),
        )

        val currentCenterXPx = currentXPx + (windowWidthPx / 2)
        val crossedMidpoint = snapEdgeForCenterX(currentCenterXPx, bounds) == oppositeEdge

        val isFlingTowardOpposite =
            towardOppositeVelocityX >= flingVelocityThresholdPxPerSec &&
                towardOppositeDeltaX >= minFlingDistancePx &&
                towardOppositeVelocityX >= absVelocityY * config.minHorizontalToVerticalRatio

        val isFlingBackToStart =
            towardOppositeVelocityX <= -flingVelocityThresholdPxPerSec &&
                abs(towardOppositeVelocityX) >= absVelocityY * config.minHorizontalToVerticalRatio

        val isPullingBackToStart =
            towardOppositeVelocityX <= -pullBackVelocityThresholdPxPerSec &&
                abs(towardOppositeVelocityX) >= absVelocityY * config.minHorizontalToVerticalRatio

        val isShortHorizontalCrossIntent =
            towardOppositeDeltaX >= horizontalThresholdPx &&
                towardOppositeDeltaX >= absDeltaYPx * config.minHorizontalToVerticalRatio

        val isStrongHorizontalCrossIntent =
            towardOppositeDeltaX >= diagonalOverridePx

        val targetEdge = when {
            isFlingBackToStart -> startEdge
            crossedMidpoint -> oppositeEdge
            isPullingBackToStart -> startEdge
            isFlingTowardOpposite -> oppositeEdge
            isShortHorizontalCrossIntent || isStrongHorizontalCrossIntent -> oppositeEdge
            else -> startEdge
        }

        val projectedYPx = if (config.verticalInertiaSeconds > 0f) {
            currentYPx + (velocityYPxPerSec * config.verticalInertiaSeconds).roundToInt()
        } else {
            currentYPx
        }
        val verticalFraction = computeVerticalFraction(
            yPx = projectedYPx,
            itemHeightPx = windowHeightPx,
            bounds = bounds,
        )
        val rect = computeCollapsedBubbleRect(
            edge = targetEdge,
            verticalFraction = verticalFraction,
            bubbleDiameterDp = bubbleDiameterDp,
            bounds = bounds,
        )
        return CollapsedSnapTarget(rect = rect, verticalFraction = verticalFraction)
    }

    /**
     * Density-independent snap glide duration scaling smoothly with travel distance and release speed.
     */
    fun computeSnapDurationMs(
        distancePx: Double,
        velocityXPxPerSec: Float,
        density: Float,
    ): Long {
        val safeDensity = density.coerceAtLeast(0.5f)
        val distanceDp = distancePx / safeDensity
        val speedDpPerSec = abs(velocityXPxPerSec) / safeDensity
        val baseMs = 155.0 + (distanceDp * 0.52)
        val velocityBoostMs = ((speedDpPerSec - 300f).coerceAtLeast(0f) * 0.045f).coerceAtMost(60f)
        return (baseMs - velocityBoostMs).roundToInt().coerceIn(175, 320).toLong()
    }

    /**
     * Smooth critically-damped cubic ease-out progress for VSync `ValueAnimator` edge docking
     * without overflowing display safe bounds.
     */
    fun evaluateSnapEase(fraction: Float): Float {
        val t = fraction.coerceIn(0f, 1f)
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    /**
     * Computes the compact expanded workspace bounds (~300dp × ~380dp reference proportions)
     * plus space for the overlapping circular floating handle on the panel's docked edge,
     * clamped strictly within safe display insets and IME keyboard height.
     */
    fun computeExpandedWorkspaceRect(
        edge: QuickBubbleEdge,
        verticalFraction: Float,
        panelSize: QuickBubblePanelSize,
        bubbleSize: QuickBubbleSize,
        bounds: ScreenSafeBounds,
        customXOffsetPx: Int? = null,
        customYOffsetPx: Int? = null,
    ): OverlayWindowRect {
        return computeExpandedWorkspaceGeometry(
            edge = edge,
            verticalFraction = verticalFraction,
            panelSize = panelSize,
            bubbleSize = bubbleSize,
            bounds = bounds,
            customXOffsetPx = customXOffsetPx,
            customYOffsetPx = customYOffsetPx,
        ).windowRect
    }

    /**
     * Computes the expanded workspace window rect together with the exact normalized
     * [TransformOrigin] fractions (`originFractionX`, `originFractionY`), adaptive rail handle pocket
     * selection (`isHandleAtTopPocket`), and vertical handle offset (`handleOffsetYDp`).
     *
     * Adaptive Rail Pocket Rules:
     * - When the bubble is in the middle or lower portion of the screen, the handle sits in the
     *   **Bottom Rail Pocket** (`bottom = 12.dp`) and the 4 navigation rail icons sit above it.
     * - When the bubble is in the upper portion of the screen (where a bottom-pocket window would
     *   clamp against the top screen inset and leave the bubble over the upper rail icons), the rail
     *   automatically flips its reserved pocket to the **Top Rail Pocket** (`top = 56.dp`, directly
     *   below the header) and flows the 4 navigation rail icons cleanly below the handle.
     */
    fun computeExpandedWorkspaceGeometry(
        edge: QuickBubbleEdge,
        verticalFraction: Float,
        panelSize: QuickBubblePanelSize,
        bubbleSize: QuickBubbleSize,
        bounds: ScreenSafeBounds,
        customXOffsetPx: Int? = null,
        customYOffsetPx: Int? = null,
    ): ExpandedWorkspaceGeometry {
        val collapsedRect = computeCollapsedBubbleRect(
            edge = edge,
            verticalFraction = verticalFraction,
            bubbleDiameterDp = bubbleSize.diameterDp,
            bounds = bounds,
        )

        val marginXPx = bounds.dpToPx(PANEL_HORIZONTAL_MARGIN_DP)
        val marginYPx = bounds.dpToPx(PANEL_VERTICAL_MARGIN_DP)
        val protrusionPx = bounds.dpToPx(HANDLE_OVERLAP_PROTRUSION_DP)

        val desiredWidthPx = bounds.dpToPx(panelSize.widthDp.toFloat()) + protrusionPx
        val desiredHeightPx = bounds.dpToPx(panelSize.heightDp.toFloat())

        val maxAllowedWidthPx = ((bounds.safeWidthPx - marginXPx * 2) * MAX_PANEL_WIDTH_FRACTION)
            .roundToInt()
            .coerceAtLeast(bounds.dpToPx(248f))
            .coerceAtMost((bounds.safeWidthPx - marginXPx * 2).coerceAtLeast(1))

        val maxAllowedHeightPx = ((bounds.safeHeightPx - marginYPx * 2) * MAX_PANEL_HEIGHT_FRACTION)
            .roundToInt()
            .coerceAtLeast(bounds.dpToPx(250f))
            .coerceAtMost((bounds.safeHeightPx - marginYPx * 2).coerceAtLeast(1))

        val finalWidthPx = desiredWidthPx.coerceAtMost(maxAllowedWidthPx)
        val finalHeightPx = desiredHeightPx.coerceAtMost(maxAllowedHeightPx)

        // Keep the docked screen edge flush with the collapsed bubble (`bounds.safeLeftPx` /
        // `bounds.safeRightPx`) so expanding and collapsing never jumps horizontally by `marginXPx`,
        // while preserving `marginXPx` on the opposite non-docked screen edge.
        val minX = when (edge) {
            QuickBubbleEdge.LEFT -> bounds.safeLeftPx
            QuickBubbleEdge.RIGHT -> bounds.safeLeftPx + marginXPx
        }
        val maxX = when (edge) {
            QuickBubbleEdge.LEFT -> (bounds.safeRightPx - marginXPx - finalWidthPx).coerceAtLeast(minX)
            QuickBubbleEdge.RIGHT -> (bounds.safeRightPx - finalWidthPx).coerceAtLeast(minX)
        }
        val defaultX = when (edge) {
            QuickBubbleEdge.LEFT -> minX
            QuickBubbleEdge.RIGHT -> maxX
        }
        val finalX = (customXOffsetPx ?: defaultX).coerceIn(minX, maxX)

        val minY = bounds.safeTopPx + marginYPx
        val maxY = (bounds.safeBottomPx - marginYPx - finalHeightPx).coerceAtLeast(minY)

        // Screen-space center of the collapsed bubble
        val collapsedCenterXPx = collapsedRect.xPx + (collapsedRect.widthPx / 2f)
        val collapsedCenterYPx = collapsedRect.yPx + (collapsedRect.heightPx / 2f)

        // Handle container is `(bubbleSize.diameterDp + 8).dp`
        val handleContainerHeightDp = (bubbleSize.diameterDp + 8).toFloat()
        val handleContainerHeightPx = bounds.dpToPx(handleContainerHeightDp)
        val handleContainerRadiusPx = handleContainerHeightPx / 2f

        val topPocketTopPx = bounds.dpToPx(TOP_POCKET_HANDLE_OFFSET_Y_DP)
        val topPocketCenterOffsetPx = topPocketTopPx + handleContainerRadiusPx

        val bottomPocketTopPx = (finalHeightPx - bounds.dpToPx(BOTTOM_POCKET_HANDLE_MARGIN_BOTTOM_DP) - handleContainerHeightPx)
            .coerceAtLeast(topPocketTopPx)
        val bottomPocketCenterOffsetPx = bottomPocketTopPx + handleContainerRadiusPx

        val desiredTopY = (collapsedCenterYPx - bottomPocketCenterOffsetPx).roundToInt()
        val finalY = (customYOffsetPx ?: desiredTopY).coerceIn(minY, maxY)

        val expandedRect = OverlayWindowRect(
            xPx = finalX,
            yPx = finalY,
            widthPx = finalWidthPx,
            heightPx = finalHeightPx,
            edge = edge,
        )

        val minLocalCenterY = handleContainerRadiusPx.coerceAtMost(expandedRect.heightPx / 2f)
        val maxLocalCenterY = (expandedRect.heightPx - handleContainerRadiusPx).coerceAtLeast(minLocalCenterY)
        val localCenterYPx = (collapsedCenterYPx - expandedRect.yPx).coerceIn(minLocalCenterY, maxLocalCenterY)

        val handleTopPx = (localCenterYPx - handleContainerRadiusPx)
            .coerceIn(0f, (expandedRect.heightPx - handleContainerHeightPx).coerceAtLeast(0).toFloat())
        val handleOffsetYDp = handleTopPx / bounds.density.coerceAtLeast(0.1f)

        val rawFractionX = (collapsedCenterXPx - expandedRect.xPx) / expandedRect.widthPx.coerceAtLeast(1).toFloat()
        val originFractionX = when (edge) {
            QuickBubbleEdge.LEFT -> rawFractionX.coerceIn(0.04f, 0.22f)
            QuickBubbleEdge.RIGHT -> rawFractionX.coerceIn(0.78f, 0.96f)
        }
        val originFractionY = (localCenterYPx / expandedRect.heightPx.coerceAtLeast(1).toFloat())
            .coerceIn(0.08f, 0.92f)
        val isHandleAtTopPocket = originFractionY < 0.48f

        return ExpandedWorkspaceGeometry(
            windowRect = expandedRect,
            originFractionX = originFractionX,
            originFractionY = originFractionY,
            handleOffsetYDp = handleOffsetYDp,
            isHandleAtTopPocket = isHandleAtTopPocket,
        )
    }

    /**
     * Reconciles the collapsed bubble's [verticalFraction] after the user manually drags the expanded
     * workspace panel to a new [panelYPx] so collapsing the workspace returns smoothly to the handle's
     * current on-screen vertical position without jumping back to the pre-drag coordinate.
     */
    fun reconcileVerticalFractionFromDraggedPanel(
        panelYPx: Int,
        handleOffsetYDp: Float,
        bubbleDiameterDp: Int,
        bounds: ScreenSafeBounds,
    ): Float {
        val collapsedWindowHeightPx = bounds.dpToPx((bubbleDiameterDp + 12).toFloat())
        val collapsedTopYPx = panelYPx + bounds.dpToPx((handleOffsetYDp - 2f).coerceAtLeast(0f))
        return computeVerticalFraction(
            yPx = collapsedTopYPx,
            itemHeightPx = collapsedWindowHeightPx,
            bounds = bounds,
        )
    }

    /**
     * Tests whether raw screen coordinates ([rawXPx], [rawYPx]) land within [rect] expanded by [paddingPx].
     * Used during mid-collapse interruption to distinguish an intentional tap on the bubble handle
     * from a stray tap on transparent space inside the collapsing workspace window.
     */
    fun isPointInsideRect(
        rawXPx: Float,
        rawYPx: Float,
        rect: OverlayWindowRect,
        paddingPx: Int = 0,
    ): Boolean {
        val safePad = paddingPx.coerceAtLeast(0)
        val left = rect.xPx - safePad
        val right = rect.xPx + rect.widthPx + safePad
        val top = rect.yPx - safePad
        val bottom = rect.yPx + rect.heightPx + safePad
        return rawXPx >= left && rawXPx <= right && rawYPx >= top && rawYPx <= bottom
    }
}

/**
 * Deterministic, conflict-free gesture classifier for the collapsed Quick Bubble & overlapping handle.
 *
 * Guarantees:
 * - Single tap (< longPressDurationMs, travel <= touchSlopPx) -> [BubbleGestureResult.SingleTap]
 * - Hold (>= longPressDurationMs, travel <= touchSlopPx) -> [BubbleGestureResult.LongPressSave]
 * - Movement (> touchSlopPx) before long-press fires -> switches to Drag mode; cancels both Tap and Long-Press.
 * - Duplicate-trigger guard: once LongPressSave fires within a press cycle, lifting the finger emits [None]
 *   and rapid re-presses within [longPressCooldownMs] cannot double-save.
 */
sealed interface BubbleGestureResult {
    data object None : BubbleGestureResult
    data object SingleTap : BubbleGestureResult
    data object LongPressSave : BubbleGestureResult
    data class DragMoved(val deltaXPx: Float, val deltaYPx: Float) : BubbleGestureResult
    data object DragEnded : BubbleGestureResult
}

class BubbleGestureStateMachine(
    private val touchSlopPx: Float = 18f,
    private val longPressCooldownMs: Long = 800L,
) {
    private var isPressed: Boolean = false
    private var isDragging: Boolean = false
    private var longPressTriggeredThisCycle: Boolean = false
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var lastX: Float = 0f
    private var lastY: Float = 0f
    private var downTimeMs: Long = 0L
    private var lastLongPressCommitMs: Long = -10_000L

    val dragging: Boolean get() = isDragging
    val pressed: Boolean get() = isPressed
    val longPressConsumed: Boolean get() = longPressTriggeredThisCycle

    fun onDown(x: Float, y: Float, nowMs: Long) {
        isPressed = true
        isDragging = false
        longPressTriggeredThisCycle = false
        downX = x
        downY = y
        lastX = x
        lastY = y
        downTimeMs = nowMs
    }

    fun onMove(x: Float, y: Float): BubbleGestureResult {
        if (!isPressed || longPressTriggeredThisCycle) return BubbleGestureResult.None

        val dxTotal = x - downX
        val dyTotal = y - downY
        if (!isDragging && hypot(dxTotal.toDouble(), dyTotal.toDouble()) > touchSlopPx) {
            isDragging = true
        }

        val deltaX = x - lastX
        val deltaY = y - lastY
        lastX = x
        lastY = y

        return if (isDragging && (abs(deltaX) > 0f || abs(deltaY) > 0f)) {
            BubbleGestureResult.DragMoved(deltaX, deltaY)
        } else {
            BubbleGestureResult.None
        }
    }

    /**
     * Called by a timer when `longPressDurationMs` has elapsed since [onDown].
     * Emits [BubbleGestureResult.LongPressSave] only if the pointer is still pressed, not dragging,
     * has not already triggered this cycle, and is outside the duplicate-save cooldown window.
     */
    fun onLongPressTimeout(nowMs: Long, longPressDurationMs: Long): BubbleGestureResult {
        if (!isPressed || isDragging || longPressTriggeredThisCycle) return BubbleGestureResult.None
        if (nowMs - downTimeMs < longPressDurationMs) return BubbleGestureResult.None
        if (nowMs - lastLongPressCommitMs < longPressCooldownMs) {
            longPressTriggeredThisCycle = true
            return BubbleGestureResult.None
        }
        longPressTriggeredThisCycle = true
        lastLongPressCommitMs = nowMs
        return BubbleGestureResult.LongPressSave
    }

    fun onUp(): BubbleGestureResult {
        if (!isPressed) return BubbleGestureResult.None
        val wasDragging = isDragging
        val wasLongPress = longPressTriggeredThisCycle
        reset()
        return when {
            wasLongPress -> BubbleGestureResult.None
            wasDragging -> BubbleGestureResult.DragEnded
            else -> BubbleGestureResult.SingleTap
        }
    }

    fun onCancel(): BubbleGestureResult {
        val wasDragging = isDragging
        reset()
        return if (wasDragging) BubbleGestureResult.DragEnded else BubbleGestureResult.None
    }

    private fun reset() {
        isPressed = false
        isDragging = false
        longPressTriggeredThisCycle = false
    }
}
