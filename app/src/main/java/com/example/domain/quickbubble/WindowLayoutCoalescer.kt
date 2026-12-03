package com.example.domain.quickbubble

/**
 * Pure-Kotlin VSYNC coalescing queue for floating overlay `WindowManager.updateViewLayout` coordinates.
 *
 * High-refresh touch panels (120Hz / 240Hz) can deliver multiple `ACTION_MOVE` samples inside a single
 * display VSYNC interval. Coalescing intermediate `(x, y)` writes down to the latest coordinates before
 * committing once on the display frame callback reduces redundant Binder IPC calls without losing
 * endpoint precision (every gesture release or snap calls [flushNow]).
 */
class WindowLayoutCoalescer(
    private val scheduleFrameCallback: () -> Unit,
    private val cancelFrameCallback: () -> Unit,
    private val commitPosition: (xPx: Int, yPx: Int) -> Unit,
) {
    private var hasPendingPosition: Boolean = false
    private var pendingXPx: Int = 0
    private var pendingYPx: Int = 0
    private var frameScheduled: Boolean = false

    val isPending: Boolean
        get() = hasPendingPosition

    /**
     * Records the latest target window coordinates and schedules a single VSYNC frame callback
     * if one is not already queued.
     */
    fun enqueue(xPx: Int, yPx: Int) {
        pendingXPx = xPx
        pendingYPx = yPx
        hasPendingPosition = true
        if (!frameScheduled) {
            frameScheduled = true
            scheduleFrameCallback()
        }
    }

    /**
     * Invoked by the platform `Choreographer.FrameCallback` on VSYNC to commit the latest
     * coalesced coordinates in a single `WindowManager.updateViewLayout` IPC call.
     */
    fun onFrameTick() {
        frameScheduled = false
        if (!hasPendingPosition) return
        val x = pendingXPx
        val y = pendingYPx
        hasPendingPosition = false
        commitPosition(x, y)
    }

    /**
     * Immediately commits any pending coalesced coordinates (used on `ACTION_UP`, snap start,
     * or layout transition) and cancels any queued frame callback so stale ticks cannot overwrite
     * the subsequent animation or layout update.
     */
    fun flushNow() {
        if (frameScheduled) {
            frameScheduled = false
            cancelFrameCallback()
        }
        if (!hasPendingPosition) return
        val x = pendingXPx
        val y = pendingYPx
        hasPendingPosition = false
        commitPosition(x, y)
    }

    /**
     * Drops any pending coordinates and cancels any scheduled frame callback (used on cancel,
     * orientation change, overlay hide, or service destroy).
     */
    fun reset() {
        hasPendingPosition = false
        if (frameScheduled) {
            frameScheduled = false
            cancelFrameCallback()
        }
    }
}
