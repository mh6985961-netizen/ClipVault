package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.clipboard.ClipboardCaptureOutcome
import com.example.data.quickbubble.QuickBubbleCaptureActivity
import com.example.data.quickbubble.QuickBubbleCoordinator
import com.example.data.quickbubble.QuickBubblePreferencesRepository
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.model.PendingSensitiveClip
import com.example.domain.quickbubble.BubbleCaptureFeedback
import com.example.domain.quickbubble.BubbleGestureResult
import com.example.domain.quickbubble.BubbleGestureStateMachine
import com.example.domain.quickbubble.CrossEdgeDragConfig
import com.example.domain.quickbubble.QuickBubbleAnimationIntensity
import com.example.domain.quickbubble.QuickBubbleEdge
import com.example.domain.quickbubble.QuickBubbleGeometryEngine
import com.example.domain.quickbubble.QuickBubbleLifecycleStateMachine
import com.example.domain.quickbubble.QuickBubblePanelSize
import com.example.domain.quickbubble.QuickBubbleSection
import com.example.domain.quickbubble.QuickBubbleSectionLogic
import com.example.domain.quickbubble.QuickBubbleSize
import com.example.domain.quickbubble.QuickBubbleStartBehavior
import com.example.domain.quickbubble.QuickBubbleState
import com.example.domain.quickbubble.ScreenSafeBounds
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.resolveEffectiveDarkTheme
import com.example.ui.theme.resolveInitialWindowBackgroundArgb
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class QuickBubbleEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    // -----------------------------------------------------------------------------------------
    // 1. Gesture State Machine: Single Tap, Press-and-Hold Save, Drag, Conflict & Cooldown Guard
    // -----------------------------------------------------------------------------------------

    @Test
    fun `gesture state machine distinguishes single tap from long press and drag cleanly`() {
        val fsm = BubbleGestureStateMachine(touchSlopPx = 20f, longPressCooldownMs = 800L)

        // Single tap within touch slop before timeout
        fsm.onDown(100f, 200f, nowMs = 1_000L)
        assertEquals(BubbleGestureResult.None, fsm.onMove(108f, 204f))
        assertEquals(BubbleGestureResult.SingleTap, fsm.onUp())

        // Press-and-hold triggers LongPressSave once, lifting emits None (never accidentally expands)
        fsm.onDown(100f, 200f, nowMs = 2_000L)
        assertEquals(BubbleGestureResult.None, fsm.onLongPressTimeout(nowMs = 2_300L, longPressDurationMs = 450L))
        assertEquals(BubbleGestureResult.LongPressSave, fsm.onLongPressTimeout(nowMs = 2_460L, longPressDurationMs = 450L))
        assertTrue(fsm.longPressConsumed)
        // Moving after long-press already fired does not drag
        assertEquals(BubbleGestureResult.None, fsm.onMove(180f, 320f))
        // Lifting finger after long-press emits None (keeps bubble collapsed)
        assertEquals(BubbleGestureResult.None, fsm.onUp())

        // Duplicate-trigger cooldown guard prevents immediate double-save within 800ms
        fsm.onDown(100f, 200f, nowMs = 2_550L)
        assertEquals(BubbleGestureResult.None, fsm.onLongPressTimeout(nowMs = 3_050L, longPressDurationMs = 450L))
        assertEquals(BubbleGestureResult.None, fsm.onUp())

        // After cooldown expires, another long-press save succeeds cleanly
        fsm.onDown(100f, 200f, nowMs = 3_400L)
        assertEquals(BubbleGestureResult.LongPressSave, fsm.onLongPressTimeout(nowMs = 3_900L, longPressDurationMs = 450L))
        assertEquals(BubbleGestureResult.None, fsm.onUp())

        // Dragging past touch slop cancels both tap and long-press
        fsm.onDown(100f, 200f, nowMs = 5_000L)
        val moveResult = fsm.onMove(145f, 210f)
        assertTrue(moveResult is BubbleGestureResult.DragMoved)
        assertTrue(fsm.dragging)
        assertEquals(BubbleGestureResult.None, fsm.onLongPressTimeout(nowMs = 5_800L, longPressDurationMs = 450L))
        assertEquals(BubbleGestureResult.DragEnded, fsm.onUp())

        // Cancel during drag cleanly ends drag
        fsm.onDown(50f, 50f, nowMs = 7_000L)
        fsm.onMove(120f, 50f)
        assertEquals(BubbleGestureResult.DragEnded, fsm.onCancel())
        assertFalse(fsm.pressed)
        assertFalse(fsm.dragging)
    }

    // -----------------------------------------------------------------------------------------
    // 2. Geometry Engine: Edge Snapping, Safe Insets, Compact Proportions & Keyboard Clamping
    // -----------------------------------------------------------------------------------------

    @Test
    fun `geometry engine snaps edges clamps safe bounds and keeps workspace compact across screen sizes`() {
        val phonePortrait = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetTopPx = 108,
            insetBottomPx = 144,
            density = 3f,
        )

        // Edge snapping left vs right
        assertEquals(QuickBubbleEdge.LEFT, QuickBubbleGeometryEngine.snapEdgeForCenterX(320, phonePortrait))
        assertEquals(QuickBubbleEdge.RIGHT, QuickBubbleGeometryEngine.snapEdgeForCenterX(760, phonePortrait))

        // Collapsed bubble stays inside safe insets and round-trips vertical fraction
        val collapsed = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
            edge = QuickBubbleEdge.RIGHT,
            verticalFraction = 0.65f,
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = phonePortrait,
        )
        assertTrue(collapsed.xPx >= phonePortrait.safeLeftPx)
        assertTrue(collapsed.xPx + collapsed.widthPx <= phonePortrait.safeRightPx)
        assertTrue(collapsed.yPx >= phonePortrait.safeTopPx)
        assertTrue(collapsed.yPx + collapsed.heightPx <= phonePortrait.safeBottomPx)

        val recoveredFraction = QuickBubbleGeometryEngine.computeVerticalFraction(
            yPx = collapsed.yPx,
            itemHeightPx = collapsed.heightPx,
            bounds = phonePortrait,
        )
        assertEquals(0.65f, recoveredFraction, 0.02f)

        // Expanded panel respects compact reference proportions (~300x380dp) and never fills screen
        val expanded = QuickBubbleGeometryEngine.computeExpandedWorkspaceRect(
            edge = QuickBubbleEdge.RIGHT,
            verticalFraction = 0.65f,
            panelSize = QuickBubblePanelSize.STANDARD,
            bubbleSize = QuickBubbleSize.STANDARD,
            bounds = phonePortrait,
        )
        assertTrue(expanded.widthPx < phonePortrait.safeWidthPx)
        assertTrue(expanded.heightPx < (phonePortrait.safeHeightPx * 0.75f))
        assertTrue(expanded.xPx >= phonePortrait.safeLeftPx)
        assertTrue(expanded.xPx + expanded.widthPx <= phonePortrait.safeRightPx)
        assertTrue(expanded.yPx >= phonePortrait.safeTopPx)
        assertTrue(expanded.yPx + expanded.heightPx <= phonePortrait.safeBottomPx)

        // Landscape orientation stays safely within display cutouts & bars
        val landscapeBounds = ScreenSafeBounds(
            screenWidthPx = 2400,
            screenHeightPx = 1080,
            insetLeftPx = 108,
            insetRightPx = 48,
            insetTopPx = 48,
            insetBottomPx = 72,
            density = 3f,
        )
        val landscapePanel = QuickBubbleGeometryEngine.computeExpandedWorkspaceRect(
            edge = QuickBubbleEdge.RIGHT,
            verticalFraction = 0.5f,
            panelSize = QuickBubblePanelSize.STANDARD,
            bubbleSize = QuickBubbleSize.STANDARD,
            bounds = landscapeBounds,
        )
        assertTrue(landscapePanel.xPx >= landscapeBounds.safeLeftPx)
        assertTrue(landscapePanel.xPx + landscapePanel.widthPx <= landscapeBounds.safeRightPx)
        assertTrue(landscapePanel.yPx >= landscapeBounds.safeTopPx)
        assertTrue(landscapePanel.yPx + landscapePanel.heightPx <= landscapeBounds.safeBottomPx)

        // Small phone (360x640dp @ 2x) with IME keyboard open still fits completely within safe area
        val smallWithKeyboard = ScreenSafeBounds(
            screenWidthPx = 720,
            screenHeightPx = 1280,
            insetTopPx = 56,
            insetBottomPx = 96,
            imeBottomPx = 460,
            density = 2f,
        )
        val clampedForIme = QuickBubbleGeometryEngine.computeExpandedWorkspaceRect(
            edge = QuickBubbleEdge.LEFT,
            verticalFraction = 0.9f,
            panelSize = QuickBubblePanelSize.ROOMY,
            bubbleSize = QuickBubbleSize.COMFORTABLE,
            bounds = smallWithKeyboard,
        )
        assertTrue(clampedForIme.xPx >= smallWithKeyboard.safeLeftPx)
        assertTrue(clampedForIme.xPx + clampedForIme.widthPx <= smallWithKeyboard.safeRightPx)
        assertTrue(clampedForIme.yPx >= smallWithKeyboard.safeTopPx)
        assertTrue(clampedForIme.yPx + clampedForIme.heightPx <= smallWithKeyboard.safeBottomPx)
    }

    @Test
    fun `collapsed capsule attaches flush to screen edge and resolves velocity fling snaps within safe bounds`() {
        val bounds = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetLeftPx = 0,
            insetTopPx = 108,
            insetRightPx = 0,
            insetBottomPx = 144,
            density = 3f,
        )

        // Flush Messenger-style edge attachment (zero horizontal gap at screen bezel)
        val rightDocked = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
            edge = QuickBubbleEdge.RIGHT,
            verticalFraction = 0.5f,
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = bounds,
        )
        val leftDocked = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
            edge = QuickBubbleEdge.LEFT,
            verticalFraction = 0.5f,
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = bounds,
        )
        assertEquals(bounds.safeRightPx, rightDocked.xPx + rightDocked.widthPx)
        assertEquals(bounds.safeLeftPx, leftDocked.xPx)

        // Drag clamping stays strictly within safe insets including cutouts
        val cutoutBounds = bounds.copy(insetLeftPx = 84, insetRightPx = 36)
        val (clampedMinX, clampedMinY) = QuickBubbleGeometryEngine.clampDragPositionPx(
            xPx = -200,
            yPx = -50,
            windowWidthPx = rightDocked.widthPx,
            windowHeightPx = rightDocked.heightPx,
            bounds = cutoutBounds,
        )
        assertEquals(cutoutBounds.safeLeftPx, clampedMinX)
        assertEquals(cutoutBounds.safeTopPx, clampedMinY)

        val (clampedMaxX, clampedMaxY) = QuickBubbleGeometryEngine.clampDragPositionPx(
            xPx = 5000,
            yPx = 5000,
            windowWidthPx = rightDocked.widthPx,
            windowHeightPx = rightDocked.heightPx,
            bounds = cutoutBounds,
        )
        assertEquals(cutoutBounds.safeRightPx - rightDocked.widthPx, clampedMaxX)
        assertEquals(cutoutBounds.safeBottomPx - rightDocked.heightPx, clampedMaxY)

        // Brisk rightward fling throws across center threshold even if released on left side
        val flungRight = QuickBubbleGeometryEngine.resolveSnapTargetWithVelocity(
            currentXPx = 220,
            currentYPx = 1000,
            windowWidthPx = rightDocked.widthPx,
            windowHeightPx = rightDocked.heightPx,
            velocityXPxPerSec = 2400f,
            velocityYPxPerSec = 600f,
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = bounds,
        )
        assertEquals(QuickBubbleEdge.RIGHT, flungRight.rect.edge)
        assertEquals(bounds.safeRightPx, flungRight.rect.xPx + flungRight.rect.widthPx)
        assertTrue(flungRight.rect.yPx > 1000)

        // Brisk leftward fling throws to LEFT edge even if released on right half
        val flungLeft = QuickBubbleGeometryEngine.resolveSnapTargetWithVelocity(
            currentXPx = 760,
            currentYPx = 1200,
            windowWidthPx = leftDocked.widthPx,
            windowHeightPx = leftDocked.heightPx,
            velocityXPxPerSec = -2400f,
            velocityYPxPerSec = -9000f, // strong upward throw clamps cleanly
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = bounds,
        )
        assertEquals(QuickBubbleEdge.LEFT, flungLeft.rect.edge)
        assertEquals(bounds.safeLeftPx, flungLeft.rect.xPx)
        assertTrue(flungLeft.rect.yPx >= bounds.safeTopPx)
        assertEquals(0f, flungLeft.verticalFraction, 0.001f)

        // Gentle release obeys position midpoint
        val gentleRight = QuickBubbleGeometryEngine.resolveSnapTargetWithVelocity(
            currentXPx = 650,
            currentYPx = 1100,
            windowWidthPx = rightDocked.widthPx,
            windowHeightPx = rightDocked.heightPx,
            velocityXPxPerSec = -40f,
            velocityYPxPerSec = 0f,
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = bounds,
        )
        assertEquals(QuickBubbleEdge.RIGHT, gentleRight.rect.edge)

        // Critically-damped snap ease stays strictly monotonic in [0, 1] (zero off-screen clipping)
        assertEquals(0f, QuickBubbleGeometryEngine.evaluateSnapEase(0f), 0.0001f)
        assertEquals(1f, QuickBubbleGeometryEngine.evaluateSnapEase(1f), 0.0001f)
        var prev = 0f
        for (step in 1..20) {
            val valStep = QuickBubbleGeometryEngine.evaluateSnapEase(step / 20f)
            assertTrue(valStep >= prev && valStep <= 1f)
            prev = valStep
        }
    }

    // -----------------------------------------------------------------------------------------
    // 3. Customizable Right-Rail Sections & Per-Section Filtering Semantics
    // -----------------------------------------------------------------------------------------

    @Test
    fun `section logic enforces rail order customization bounds and default fallback`() {
        // Default 4 rail sections: Pinned, Recent, Favorites, Collections
        val defaultRail = QuickBubbleSectionLogic.normalizeRailSections(
            savedOrder = QuickBubbleSection.DEFAULT_ORDER,
            enabledSections = QuickBubbleSection.DEFAULT_ENABLED,
        )
        assertEquals(
            listOf(
                QuickBubbleSection.PINNED,
                QuickBubbleSection.RECENT,
                QuickBubbleSection.FAVORITES,
                QuickBubbleSection.COLLECTIONS,
            ),
            defaultRail,
        )

        // Custom user reorder: Recent -> Pinned -> Favorites -> Collections
        val reordered = QuickBubbleSectionLogic.reorderSection(
            currentOrder = QuickBubbleSection.DEFAULT_ORDER,
            fromIndex = 1,
            toIndex = 0,
        )
        val customRail = QuickBubbleSectionLogic.normalizeRailSections(
            savedOrder = reordered,
            enabledSections = QuickBubbleSection.DEFAULT_ENABLED,
        )
        assertEquals(
            listOf(
                QuickBubbleSection.RECENT,
                QuickBubbleSection.PINNED,
                QuickBubbleSection.FAVORITES,
                QuickBubbleSection.COLLECTIONS,
            ),
            customRail,
        )

        // Toggle max 4 cap: cannot add a 5th while 4 are active
        val attemptFifth = QuickBubbleSectionLogic.toggleSectionEnabled(
            currentEnabled = QuickBubbleSection.DEFAULT_ENABLED,
            section = QuickBubbleSection.CODE,
            enable = true,
        )
        assertEquals(4, attemptFifth.size)
        assertFalse(QuickBubbleSection.CODE in attemptFifth)

        // Disable one, then enable CODE -> succeeds and preserves 4 slots
        val withoutCollections = QuickBubbleSectionLogic.toggleSectionEnabled(
            currentEnabled = QuickBubbleSection.DEFAULT_ENABLED,
            section = QuickBubbleSection.COLLECTIONS,
            enable = false,
        )
        val withCode = QuickBubbleSectionLogic.toggleSectionEnabled(
            currentEnabled = withoutCollections,
            section = QuickBubbleSection.CODE,
            enable = true,
        )
        assertTrue(QuickBubbleSection.CODE in withCode)
        assertFalse(QuickBubbleSection.COLLECTIONS in withCode)

        // Cannot disable the very last remaining section
        val onlyPinned = setOf(QuickBubbleSection.PINNED)
        assertEquals(
            onlyPinned,
            QuickBubbleSectionLogic.toggleSectionEnabled(onlyPinned, QuickBubbleSection.PINNED, enable = false),
        )

        // Default section resolves to first active rail section if preferred was disabled
        assertEquals(
            QuickBubbleSection.RECENT,
            QuickBubbleSectionLogic.resolveDefaultSection(
                preferred = QuickBubbleSection.COLLECTIONS,
                activeRail = listOf(QuickBubbleSection.RECENT, QuickBubbleSection.PINNED),
            ),
        )
    }

    @Test
    fun `section filtering preserves pinned age independence recent order favorites and zero duplicates`() {
        val oldPinned = sampleClip(id = 1L, title = "Old Pinned", content = "ssh prod-box", isPinned = true, updatedAt = 100L)
        val newestRegular = sampleClip(id = 2L, title = "Link", content = "https://developer.android.com", type = ClipType.LINK, updatedAt = 900L, collectionId = 10L, collectionName = "Work")
        val favoriteCode = sampleClip(id = 3L, title = "Snippet", content = "fun hello() = Unit", type = ClipType.CODE, isFavorite = true, updatedAt = 500L, collectionId = 10L, collectionName = "Work")
        val pinnedAndFav = sampleClip(id = 4L, title = "Both", content = "API token policy", isPinned = true, isFavorite = true, updatedAt = 700L)
        val imageClip = sampleClip(id = 5L, title = "Screenshot", content = "Screenshot_20261124.png", type = ClipType.IMAGE, updatedAt = 600L)

        // Deliberately include duplicate entry for id=2L to prove deduplication guarantee
        val recent = listOf(newestRegular, newestRegular, pinnedAndFav, imageClip, favoriteCode, oldPinned)
        val pinned = listOf(pinnedAndFav, oldPinned)
        val favorites = listOf(pinnedAndFav, favoriteCode)

        // PINNED keeps oldPinned regardless of creation age
        val pinnedView = QuickBubbleSectionLogic.filterClipsForSection(
            section = QuickBubbleSection.PINNED,
            recentClips = recent,
            pinnedClips = pinned,
            favoriteClips = favorites,
            selectedCollectionId = null,
            searchQuery = "",
        )
        assertEquals(listOf(4L, 1L), pinnedView.map { it.id })

        // RECENT is strictly newest-first and deduplicated
        val recentView = QuickBubbleSectionLogic.filterClipsForSection(
            section = QuickBubbleSection.RECENT,
            recentClips = recent,
            pinnedClips = pinned,
            favoriteClips = favorites,
            selectedCollectionId = null,
            searchQuery = "",
        )
        assertEquals(listOf(2L, 4L, 5L, 3L, 1L), recentView.map { it.id })

        // FAVORITES is independently accessible
        val favoritesView = QuickBubbleSectionLogic.filterClipsForSection(
            section = QuickBubbleSection.FAVORITES,
            recentClips = recent,
            pinnedClips = pinned,
            favoriteClips = favorites,
            selectedCollectionId = null,
            searchQuery = "",
        )
        assertEquals(listOf(4L, 3L), favoritesView.map { it.id })

        // COLLECTIONS returns scoped clips when drilled in
        val collectionView = QuickBubbleSectionLogic.filterClipsForSection(
            section = QuickBubbleSection.COLLECTIONS,
            recentClips = recent,
            pinnedClips = pinned,
            favoriteClips = favorites,
            selectedCollectionId = 10L,
            searchQuery = "",
        )
        assertEquals(listOf(2L, 3L), collectionView.map { it.id })

        // Optional sections: LINKS, CODE, IMAGES
        assertEquals(
            listOf(2L),
            QuickBubbleSectionLogic.filterClipsForSection(QuickBubbleSection.LINKS, recent, pinned, favorites, null, "").map { it.id },
        )
        assertEquals(
            listOf(3L),
            QuickBubbleSectionLogic.filterClipsForSection(QuickBubbleSection.CODE, recent, pinned, favorites, null, "").map { it.id },
        )
        assertEquals(
            listOf(5L),
            QuickBubbleSectionLogic.filterClipsForSection(QuickBubbleSection.IMAGES, recent, pinned, favorites, null, "").map { it.id },
        )

        // Compact search matches by collection name and never produces duplicates across merged lists
        val searchByCollection = QuickBubbleSectionLogic.filterClipsForSection(
            section = QuickBubbleSection.PINNED,
            recentClips = recent,
            pinnedClips = pinned,
            favoriteClips = favorites,
            selectedCollectionId = null,
            searchQuery = "work",
        )
        assertEquals(listOf(2L, 3L), searchByCollection.map { it.id })
    }

    // -----------------------------------------------------------------------------------------
    // 4. Verified Capture Feedback Mapping (Never Falsely Claims "Saved")
    // -----------------------------------------------------------------------------------------

    @Test
    fun `capture activity maps every ClipboardCaptureOutcome honestly`() {
        assertTrue(
            QuickBubbleCaptureActivity.mapOutcomeToFeedback(
                ClipboardCaptureOutcome.Captured(1L, ClipType.LINK),
            ) is BubbleCaptureFeedback.Saved,
        )
        assertTrue(
            QuickBubbleCaptureActivity.mapOutcomeToFeedback(
                ClipboardCaptureOutcome.UpdatedDuplicate(1L),
            ) is BubbleCaptureFeedback.UpdatedDuplicate,
        )
        assertTrue(
            QuickBubbleCaptureActivity.mapOutcomeToFeedback(
                ClipboardCaptureOutcome.SkippedDuplicate,
            ) is BubbleCaptureFeedback.AlreadySaved,
        )
        val pendingSensitive = QuickBubbleCaptureActivity.mapOutcomeToFeedback(
            ClipboardCaptureOutcome.PendingSensitive(
                PendingSensitiveClip(
                    content = "super-secret-token",
                    detectedType = ClipType.TEXT,
                    reason = "Password",
                ),
            ),
        )
        assertTrue(pendingSensitive is BubbleCaptureFeedback.SensitiveNotice && !pendingSensitive.blocked)
        val blocked = QuickBubbleCaptureActivity.mapOutcomeToFeedback(
            ClipboardCaptureOutcome.BlockedSensitive("API Key"),
        )
        assertTrue(blocked is BubbleCaptureFeedback.SensitiveNotice && blocked.blocked)
        assertTrue(
            QuickBubbleCaptureActivity.mapOutcomeToFeedback(
                ClipboardCaptureOutcome.EmptyOrUnsupported,
            ) is BubbleCaptureFeedback.Empty,
        )
        assertTrue(
            QuickBubbleCaptureActivity.mapOutcomeToFeedback(
                ClipboardCaptureOutcome.CaptureDisabled,
            ) is BubbleCaptureFeedback.Empty,
        )
    }

    // -----------------------------------------------------------------------------------------
    // 5. DataStore Persistence Round-Trip Across Preferences Lifecycle & Restore Defaults
    // -----------------------------------------------------------------------------------------

    @Test
    fun `preferences repository persists customized sections position and behavior reliably`() = runTest {
        val prefsFile = File(tempFolder.root, "quick_bubble_test.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = scope) { prefsFile }
        val repo = QuickBubblePreferencesRepository(store)

        try {
            repo.setEnabled(true)
            repo.setStartBehavior(QuickBubbleStartBehavior.ON_DEVICE_BOOT)
            val customOrder = listOf(
                QuickBubbleSection.RECENT,
                QuickBubbleSection.PINNED,
                QuickBubbleSection.CODE,
                QuickBubbleSection.COLLECTIONS,
                QuickBubbleSection.FAVORITES,
                QuickBubbleSection.LINKS,
                QuickBubbleSection.IMAGES,
            )
            repo.setSectionOrder(customOrder)
            repo.setEnabledSections(
                setOf(
                    QuickBubbleSection.RECENT,
                    QuickBubbleSection.PINNED,
                    QuickBubbleSection.CODE,
                    QuickBubbleSection.COLLECTIONS,
                ),
            )
            repo.setDefaultSection(QuickBubbleSection.RECENT)
            repo.setBubbleSize(QuickBubbleSize.COMFORTABLE)
            repo.setPanelSize(QuickBubblePanelSize.ROOMY)
            repo.setPanelOpacity(0.92f)
            repo.setAnimationIntensity(QuickBubbleAnimationIntensity.EXPRESSIVE)
            repo.savePosition(QuickBubbleEdge.LEFT, 0.32f)
            repo.setLongPressDurationMs(600L)
            repo.setAutoHideAfterCopy(true)
            repo.setAutoHideIdleSeconds(30)
            repo.setHideWhileInClipVault(false)

            val saved = repo.preferences.first()
            assertTrue(saved.enabled)
            assertEquals(
                listOf(
                    QuickBubbleSection.RECENT,
                    QuickBubbleSection.PINNED,
                    QuickBubbleSection.CODE,
                    QuickBubbleSection.COLLECTIONS,
                ),
                saved.activeRailSections,
            )
            assertEquals(QuickBubbleSection.RECENT, saved.effectiveDefaultSection)
            assertEquals(QuickBubbleEdge.LEFT, saved.dockedEdge)
            assertEquals(0.32f, saved.verticalFraction, 0.001f)
            assertEquals(600L, saved.longPressDurationMs)
            assertEquals(QuickBubbleSize.COMFORTABLE, saved.bubbleSize)
            assertEquals(QuickBubblePanelSize.ROOMY, saved.panelSize)
            assertEquals(0.92f, saved.panelOpacity, 0.001f)
            assertEquals(QuickBubbleAnimationIntensity.EXPRESSIVE, saved.animationIntensity)
            assertEquals(QuickBubbleStartBehavior.ON_DEVICE_BOOT, saved.startBehavior)
            assertTrue(saved.autoHideAfterCopy)
            assertEquals(30, saved.autoHideIdleSeconds)
            assertFalse(saved.hideWhileInClipVault)

            // Disabling the currently selected default section automatically reassigns default to first active
            repo.setEnabledSections(setOf(QuickBubbleSection.PINNED, QuickBubbleSection.CODE))
            val reassigned = repo.preferences.first()
            assertEquals(QuickBubbleSection.PINNED, reassigned.effectiveDefaultSection)

            // Restore defaults resets order, enabled set, and default section cleanly
            repo.restoreDefaultSections()
            val restored = repo.preferences.first()
            assertEquals(
                listOf(
                    QuickBubbleSection.PINNED,
                    QuickBubbleSection.RECENT,
                    QuickBubbleSection.FAVORITES,
                    QuickBubbleSection.COLLECTIONS,
                ),
                restored.activeRailSections,
            )
            assertEquals(QuickBubbleSection.PINNED, restored.effectiveDefaultSection)
        } finally {
            scope.cancel()
        }
    }

    // -----------------------------------------------------------------------------------------
    // 6. Coordinator Runtime Lifecycle & Capture Feedback State Transitions
    // -----------------------------------------------------------------------------------------

    @Test
    fun `coordinator tracks overlay service expansion foreground presence and capture feedback`() {
        val coordinator = QuickBubbleCoordinator()
        assertFalse(coordinator.runtimeState.value.isOverlayServiceRunning)
        assertFalse(coordinator.runtimeState.value.isExpanded)

        coordinator.updateOverlayPermission(true)
        coordinator.setServiceRunning(true)
        coordinator.setMainAppInForeground(true)
        coordinator.setExpanded(true)
        coordinator.reportCaptureFeedback(BubbleCaptureFeedback.Saved("Saved link"))

        val active = coordinator.runtimeState.value
        assertTrue(active.hasOverlayPermission)
        assertTrue(active.isOverlayServiceRunning)
        assertTrue(active.isMainAppInForeground)
        assertTrue(active.isExpanded)
        assertTrue(active.captureFeedback is BubbleCaptureFeedback.Saved)

        coordinator.clearCaptureFeedback()
        assertEquals(BubbleCaptureFeedback.Idle, coordinator.runtimeState.value.captureFeedback)

        coordinator.reportError("Overlay permission revoked")
        assertEquals("Overlay permission revoked", coordinator.runtimeState.value.lastErrorMessage)
    }

    // -----------------------------------------------------------------------------------------
    // 7. Drag-to-Dismiss Geometry, Rotation/Insets, State Machine & Process-Death Auto-Resume
    // -----------------------------------------------------------------------------------------

    @Test
    fun `dismiss target respects navigation insets rotation screen sizes and repeated enter-leave hysteresis`() {
        val portraitPhone = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetLeftPx = 0,
            insetTopPx = 108,
            insetRightPx = 0,
            insetBottomPx = 144, // gesture/nav bar inset
            density = 3f,
        )
        val target = QuickBubbleGeometryEngine.computeDismissTargetLayout(portraitPhone)

        // Centered horizontally and safely above navigation bar inset
        assertEquals(540, target.targetCenterXPx)
        assertTrue(target.targetCenterYPx + (target.targetDiameterPx / 2) < portraitPhone.safeBottomPx)
        assertTrue(target.windowXPx >= portraitPhone.safeLeftPx)
        assertTrue(target.windowYPx + target.windowHeightPx <= portraitPhone.safeBottomPx)

        // Reveal logic: downward drag reveals; small upward nudge near top does not
        assertFalse(
            QuickBubbleGeometryEngine.shouldRevealDismissTarget(
                dragDeltaYPx = -24f,
                bubbleCenterYPx = 400,
                bounds = portraitPhone,
            ),
        )
        assertTrue(
            QuickBubbleGeometryEngine.shouldRevealDismissTarget(
                dragDeltaYPx = 48f,
                bubbleCenterYPx = 450,
                bounds = portraitPhone,
            ),
        )

        // Bottom-left and bottom-right drags near screen bottom MUST NOT trigger dismissal
        assertFalse(
            QuickBubbleGeometryEngine.isTouchInsideDismissTarget(
                touchRawXPx = 90f,
                touchRawYPx = target.targetCenterYPx.toFloat(),
                target = target,
                currentlyInside = false,
            ),
        )
        assertFalse(
            QuickBubbleGeometryEngine.isTouchInsideDismissTarget(
                touchRawXPx = 990f,
                touchRawYPx = target.targetCenterYPx.toFloat(),
                target = target,
                currentlyInside = false,
            ),
        )

        // Repeatedly entering and leaving the target works cleanly with boundary hysteresis
        val cx = target.targetCenterXPx.toFloat()
        val cy = target.targetCenterYPx.toFloat()
        assertTrue(QuickBubbleGeometryEngine.isTouchInsideDismissTarget(cx, cy, target, currentlyInside = false))
        // Just beyond hitRadiusPx stays inside while already inside (hysteresis)
        assertTrue(
            QuickBubbleGeometryEngine.isTouchInsideDismissTarget(
                cx + target.hitRadiusPx + 6f,
                cy,
                target,
                currentlyInside = true,
            ),
        )
        // Leaving past exitHitRadiusPx cleanly exits
        assertFalse(
            QuickBubbleGeometryEngine.isTouchInsideDismissTarget(
                cx + target.exitHitRadiusPx + 10f,
                cy,
                target,
                currentlyInside = true,
            ),
        )
        // Re-entering inside hitRadiusPx triggers entry again
        assertTrue(QuickBubbleGeometryEngine.isTouchInsideDismissTarget(cx - 20f, cy + 15f, target, currentlyInside = false))

        // Device rotation (landscape with display cutout on left & nav bar on bottom) + compact phone + tablet
        val landscapeCutout = ScreenSafeBounds(
            screenWidthPx = 2400,
            screenHeightPx = 1080,
            insetLeftPx = 108,
            insetTopPx = 48,
            insetRightPx = 48,
            insetBottomPx = 72,
            density = 3f,
        )
        val landscapeTarget = QuickBubbleGeometryEngine.computeDismissTargetLayout(landscapeCutout)
        assertEquals(landscapeCutout.safeLeftPx + landscapeCutout.safeWidthPx / 2, landscapeTarget.targetCenterXPx)
        assertTrue(landscapeTarget.targetCenterYPx + (landscapeTarget.targetDiameterPx / 2) < landscapeCutout.safeBottomPx)

        // Restored bubble from saved LEFT edge & 0.82 fraction adapts cleanly to rotated landscape bounds
        val restoredLandscape = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
            edge = QuickBubbleEdge.LEFT,
            verticalFraction = 0.82f,
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = landscapeCutout,
        )
        assertEquals(landscapeCutout.safeLeftPx, restoredLandscape.xPx)
        assertTrue(restoredLandscape.yPx >= landscapeCutout.safeTopPx)
        assertTrue(restoredLandscape.yPx + restoredLandscape.heightPx <= landscapeCutout.safeBottomPx)

        val tabletBounds = ScreenSafeBounds(
            screenWidthPx = 1600,
            screenHeightPx = 2560,
            insetTopPx = 64,
            insetBottomPx = 96,
            density = 2f,
        )
        val tabletTarget = QuickBubbleGeometryEngine.computeDismissTargetLayout(tabletBounds)
        assertEquals(800, tabletTarget.targetCenterXPx)
        assertTrue(tabletTarget.targetCenterYPx + (tabletTarget.targetDiameterPx / 2) < tabletBounds.safeBottomPx)
    }

    @Test
    fun `lifecycle state machine enforces ACTIVE TEMPORARILY_DISMISSED DISABLED and permission rules`() {
        // Dragging into X moves ACTIVE -> TEMPORARILY_DISMISSED
        assertEquals(
            QuickBubbleState.TEMPORARILY_DISMISSED,
            QuickBubbleLifecycleStateMachine.onDragDismissed(QuickBubbleState.ACTIVE),
        )
        // Opening ClipVault moves TEMPORARILY_DISMISSED -> ACTIVE
        assertEquals(
            QuickBubbleState.ACTIVE,
            QuickBubbleLifecycleStateMachine.onAppOpened(QuickBubbleState.TEMPORARILY_DISMISSED),
        )
        // Explicit DISABLED is NEVER overridden by opening ClipVault
        assertEquals(
            QuickBubbleState.DISABLED,
            QuickBubbleLifecycleStateMachine.onAppOpened(QuickBubbleState.DISABLED),
        )
        assertEquals(
            QuickBubbleState.DISABLED,
            QuickBubbleLifecycleStateMachine.onDragDismissed(QuickBubbleState.DISABLED),
        )

        // Reconcile start behavior when resumed from temporary dismissal (even for MANUAL_ONLY)
        assertTrue(
            QuickBubbleLifecycleStateMachine.shouldStartOverlayOnAppOpen(
                state = QuickBubbleState.ACTIVE,
                hasOverlayPermission = true,
                startBehavior = QuickBubbleStartBehavior.MANUAL_ONLY,
                justResumedFromDismissal = true,
            ),
        )
        // Revoked overlay permission suppresses service start cleanly without crashing or prompting
        assertFalse(
            QuickBubbleLifecycleStateMachine.shouldStartOverlayOnAppOpen(
                state = QuickBubbleState.ACTIVE,
                hasOverlayPermission = false,
                startBehavior = QuickBubbleStartBehavior.ON_APP_LAUNCH,
                justResumedFromDismissal = true,
            ),
        )
        // Explicit DISABLED never starts service on app open
        assertFalse(
            QuickBubbleLifecycleStateMachine.shouldStartOverlayOnAppOpen(
                state = QuickBubbleState.DISABLED,
                hasOverlayPermission = true,
                startBehavior = QuickBubbleStartBehavior.ON_APP_LAUNCH,
                justResumedFromDismissal = false,
            ),
        )
    }

    @Test
    fun `temporary dismissal survives process death preserves position and auto-resumes while manual disable stays off`() = runTest {
        val prefsFile = File(tempFolder.root, "quick_bubble_lifecycle_test.preferences_pb")
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val scope3 = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        try {
            // Process 1: User enables Quick Bubble, drags to LEFT edge @ 0.74, then drags into X dismiss target
            val store1 = PreferenceDataStoreFactory.create(scope = scope1) { prefsFile }
            val repo1 = QuickBubblePreferencesRepository(store1)
            repo1.setEnabled(true)
            repo1.savePosition(QuickBubbleEdge.LEFT, 0.74f)
            repo1.setTemporarilyDismissed()

            val afterDismiss = repo1.preferences.first()
            assertEquals(QuickBubbleState.TEMPORARILY_DISMISSED, afterDismiss.bubbleState)
            assertTrue(afterDismiss.isFeatureEnabled)
            assertEquals(QuickBubbleEdge.LEFT, afterDismiss.dockedEdge)
            assertEquals(0.74f, afterDismiss.verticalFraction, 0.001f)
            scope1.cancel()

            // Process 2 (after process death): User manually reopens ClipVault
            val store2 = PreferenceDataStoreFactory.create(scope = scope2) { prefsFile }
            val repo2 = QuickBubblePreferencesRepository(store2)
            val beforeResume = repo2.preferences.first()
            assertEquals(QuickBubbleState.TEMPORARILY_DISMISSED, beforeResume.bubbleState)
            assertEquals(QuickBubbleEdge.LEFT, beforeResume.dockedEdge)
            assertEquals(0.74f, beforeResume.verticalFraction, 0.001f)

            val transitioned = repo2.resumeFromTemporaryDismissal()
            assertTrue(transitioned)
            val afterResume = repo2.preferences.first()
            assertEquals(QuickBubbleState.ACTIVE, afterResume.bubbleState)
            assertEquals(QuickBubbleEdge.LEFT, afterResume.dockedEdge)
            assertEquals(0.74f, afterResume.verticalFraction, 0.001f)

            // Subsequent foreground checks are idempotent (no duplicate transition)
            assertFalse(repo2.resumeFromTemporaryDismissal())

            // Now user manually disables Quick Bubble in Settings
            repo2.setEnabled(false)
            assertEquals(QuickBubbleState.DISABLED, repo2.preferences.first().bubbleState)
            scope2.cancel()

            // Process 3 (after process death): Opening ClipVault MUST NOT override explicit DISABLED
            val store3 = PreferenceDataStoreFactory.create(scope = scope3) { prefsFile }
            val repo3 = QuickBubblePreferencesRepository(store3)
            assertFalse(repo3.resumeFromTemporaryDismissal())
            val afterReopenDisabled = repo3.preferences.first()
            assertEquals(QuickBubbleState.DISABLED, afterReopenDisabled.bubbleState)
            assertFalse(afterReopenDisabled.isFeatureEnabled)
            // Position settings remain preserved even after manual disable
            assertEquals(QuickBubbleEdge.LEFT, afterReopenDisabled.dockedEdge)
            assertEquals(0.74f, afterReopenDisabled.verticalFraction, 0.001f)
        } finally {
            scope1.cancel()
            scope2.cancel()
            scope3.cancel()
        }
    }

    // -----------------------------------------------------------------------------------------
    // 10. Origin-Based Bubble Workspace Expansion Geometry & Startup Theme Synchronization
    // -----------------------------------------------------------------------------------------

    @Test
    fun `expanded workspace geometry computes accurate transform origins across left right edges and vertical positions`() {
        val portraitBounds = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetTopPx = 108,
            insetBottomPx = 144,
            density = 3f,
        )

        val rightTop = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
            edge = QuickBubbleEdge.RIGHT,
            verticalFraction = 0.08f,
            panelSize = QuickBubblePanelSize.STANDARD,
            bubbleSize = QuickBubbleSize.STANDARD,
            bounds = portraitBounds,
        )
        val rightBottom = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
            edge = QuickBubbleEdge.RIGHT,
            verticalFraction = 0.85f,
            panelSize = QuickBubblePanelSize.STANDARD,
            bubbleSize = QuickBubbleSize.STANDARD,
            bounds = portraitBounds,
        )
        val leftTop = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
            edge = QuickBubbleEdge.LEFT,
            verticalFraction = 0.12f,
            panelSize = QuickBubblePanelSize.STANDARD,
            bubbleSize = QuickBubbleSize.STANDARD,
            bounds = portraitBounds,
        )
        val leftBottom = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
            edge = QuickBubbleEdge.LEFT,
            verticalFraction = 0.88f,
            panelSize = QuickBubblePanelSize.STANDARD,
            bubbleSize = QuickBubbleSize.STANDARD,
            bounds = portraitBounds,
        )

        // Right edge originFractionX is anchored near right side (0.78..0.96); Left edge near left side (0.04..0.22)
        assertTrue(rightTop.originFractionX in 0.78f..0.96f)
        assertTrue(rightBottom.originFractionX in 0.78f..0.96f)
        assertTrue(leftTop.originFractionX in 0.04f..0.22f)
        assertTrue(leftBottom.originFractionX in 0.04f..0.22f)

        // When bubble is near the top of the screen and panel clamps to minY, originFractionY reflects upper origin
        assertTrue(rightTop.originFractionY < rightBottom.originFractionY)
        assertTrue(leftTop.originFractionY < leftBottom.originFractionY)
        assertTrue(rightTop.handleOffsetYDp < rightBottom.handleOffsetYDp)
        assertTrue(leftTop.handleOffsetYDp < leftBottom.handleOffsetYDp)
    }

    @Test
    fun `synchronous startup theme resolution eliminates dark-to-light launch flash across theme modes`() {
        // Explicit LIGHT mode always resolves light background (#FFFBF9F5) even when system is in night mode
        assertFalse(resolveEffectiveDarkTheme(ThemeMode.LIGHT, isSystemDark = true))
        assertEquals(0xFFFBF9F5.toInt(), resolveInitialWindowBackgroundArgb(ThemeMode.LIGHT, isSystemDark = true))

        // Explicit DARK mode always resolves dark background (#FF0E1414) even when system is in light mode
        assertTrue(resolveEffectiveDarkTheme(ThemeMode.DARK, isSystemDark = false))
        assertEquals(0xFF0E1414.toInt(), resolveInitialWindowBackgroundArgb(ThemeMode.DARK, isSystemDark = false))

        // SYSTEM mode follows current configuration night mode without intermediate defaults
        assertFalse(resolveEffectiveDarkTheme(ThemeMode.SYSTEM, isSystemDark = false))
        assertEquals(0xFFFBF9F5.toInt(), resolveInitialWindowBackgroundArgb(ThemeMode.SYSTEM, isSystemDark = false))
        assertTrue(resolveEffectiveDarkTheme(ThemeMode.SYSTEM, isSystemDark = true))
        assertEquals(0xFF0E1414.toInt(), resolveInitialWindowBackgroundArgb(ThemeMode.SYSTEM, isSystemDark = true))
    }

    // -----------------------------------------------------------------------------------------
    // 11. Messenger-Style Cross-Edge Dragging (Short, Diagonal, Slow, Fast, Repeated Symmetry)
    // -----------------------------------------------------------------------------------------

    @Test
    fun `messenger-style short slow drags switch edges symmetrically and preserve vertical position`() {
        val phone = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetTopPx = 108,
            insetBottomPx = 144,
            density = 3f,
        )
        val touchSlopPx = 24f // 8dp
        val diameterDp = QuickBubbleSize.STANDARD.diameterDp

        // Effective threshold on 360dp phone is ~16% of width (~173px), far below 50% or 70%
        val thresholdPx = QuickBubbleGeometryEngine.computeCrossEdgeThresholdPx(touchSlopPx, phone)
        assertTrue("Threshold should be well below 30% of screen width", thresholdPx < phone.safeWidthPx * 0.30f)
        assertTrue("Threshold should exceed touch slop safely", thresholdPx >= touchSlopPx * 2.5f)

        // Repeated alternating LEFT -> RIGHT -> LEFT -> RIGHT short slow drags (~20% width, zero velocity)
        var currentEdge = QuickBubbleEdge.LEFT
        var currentVerticalFraction = 0.52f
        val shortHorizontalTravelPx = (phone.safeWidthPx * 0.20f).toInt() // 216px (~20% of width)

        repeat(6) { cycle ->
            val startRect = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                edge = currentEdge,
                verticalFraction = currentVerticalFraction,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            val direction = if (currentEdge == QuickBubbleEdge.LEFT) 1 else -1
            val releasedX = startRect.xPx + (direction * shortHorizontalTravelPx)
            val releasedY = startRect.yPx

            val snapped = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = currentEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = releasedX,
                currentYPx = releasedY,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = 0f,
                velocityYPxPerSec = 0f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )

            val expectedEdge = if (currentEdge == QuickBubbleEdge.LEFT) QuickBubbleEdge.RIGHT else QuickBubbleEdge.LEFT
            assertEquals("Cycle $cycle should dock to opposite edge", expectedEdge, snapped.rect.edge)
            // Vertical position preserved within <= 1px across every repeated edge switch
            assertTrue(
                "Cycle $cycle drifted vertically: released=$releasedY snapped=${snapped.rect.yPx}",
                kotlin.math.abs(snapped.rect.yPx - releasedY) <= 1,
            )

            currentEdge = snapped.rect.edge
            currentVerticalFraction = snapped.verticalFraction
        }
    }

    @Test
    fun `too-small ambiguous and reversed drags return smoothly to original edge in both directions`() {
        val phone = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetTopPx = 108,
            insetBottomPx = 144,
            density = 3f,
        )
        val touchSlopPx = 24f
        val diameterDp = QuickBubbleSize.STANDARD.diameterDp

        for (startEdge in listOf(QuickBubbleEdge.LEFT, QuickBubbleEdge.RIGHT)) {
            val startRect = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                edge = startEdge,
                verticalFraction = 0.60f,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            val dir = if (startEdge == QuickBubbleEdge.LEFT) 1 else -1

            // 1. Small nudge below threshold (~80px < ~173px) with gentle release -> returns to startEdge
            val smallNudge = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = startEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = startRect.xPx + (dir * 80),
                currentYPx = startRect.yPx + 12,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = dir * 120f,
                velocityYPxPerSec = 0f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            assertEquals(startEdge, smallNudge.rect.edge)
            assertTrue(kotlin.math.abs(smallNudge.rect.yPx - (startRect.yPx + 12)) <= 1)

            // 2. User dragged slightly past threshold (~200px) then changed mind and pulled back toward startEdge
            val pulledBack = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = startEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = startRect.xPx + (dir * 200),
                currentYPx = startRect.yPx,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = -dir * 900f, // briskly pulling back toward original edge
                velocityYPxPerSec = 0f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            assertEquals(startEdge, pulledBack.rect.edge)

            // 3. Even after crossing screen midpoint, a strong horizontal fling back honors the reversal
            val flungBackFromMid = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = startEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = startRect.xPx + (dir * 520),
                currentYPx = startRect.yPx,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = -dir * 1400f,
                velocityYPxPerSec = 60f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            assertEquals(startEdge, flungBackFromMid.rect.edge)
        }
    }

    @Test
    fun `diagonal and fast drags distinguish cross-edge intent from vertical edge repositioning`() {
        val phone = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetTopPx = 108,
            insetBottomPx = 144,
            density = 3f,
        )
        val touchSlopPx = 24f
        val diameterDp = QuickBubbleSize.STANDARD.diameterDp

        for (startEdge in listOf(QuickBubbleEdge.LEFT, QuickBubbleEdge.RIGHT)) {
            val oppositeEdge = if (startEdge == QuickBubbleEdge.LEFT) QuickBubbleEdge.RIGHT else QuickBubbleEdge.LEFT
            val dir = if (startEdge == QuickBubbleEdge.LEFT) 1 else -1
            val startRect = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                edge = startEdge,
                verticalFraction = 0.65f,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )

            // 1. Intentional short 45-degree diagonal drag (dx=220, dy=-220) switches edge & preserves release Y
            val diagonalCross = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = startEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = startRect.xPx + (dir * 220),
                currentYPx = startRect.yPx - 220,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = dir * 180f,
                velocityYPxPerSec = -220f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            assertEquals(oppositeEdge, diagonalCross.rect.edge)
            assertTrue(kotlin.math.abs(diagonalCross.rect.yPx - (startRect.yPx - 220)) <= 1)

            // 2. Longer steeper diagonal drag (~35% width, dx=380, dy=-780) still switches cleanly
            val longDiagonalCross = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = startEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = startRect.xPx + (dir * 380),
                currentYPx = startRect.yPx - 780,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = 0f,
                velocityYPxPerSec = 0f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            assertEquals(oppositeEdge, longDiagonalCross.rect.edge)
            assertTrue(kotlin.math.abs(longDiagonalCross.rect.yPx - (startRect.yPx - 780)) <= 1)

            // 3. Mostly-vertical drag along same edge with natural slight thumb drift stays on startEdge
            val verticalReposition = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = startEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = startRect.xPx + (dir * 185),
                currentYPx = startRect.yPx - 720,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = dir * 60f,
                velocityYPxPerSec = -500f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            assertEquals(startEdge, verticalReposition.rect.edge)
            assertTrue(kotlin.math.abs(verticalReposition.rect.yPx - (startRect.yPx - 720)) <= 1)

            // 4. Fast short horizontal flick (dx=90px, well below slow threshold) switches edge cleanly
            val fastShortFlick = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = startEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = startRect.xPx + (dir * 90),
                currentYPx = startRect.yPx + 20,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = dir * 1350f,
                velocityYPxPerSec = 180f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            assertEquals(oppositeEdge, fastShortFlick.rect.edge)
            assertTrue(kotlin.math.abs(fastShortFlick.rect.yPx - (startRect.yPx + 20)) <= 1)

            // 5. Fast mostly-vertical flick along same edge does NOT falsely switch edges
            val fastVerticalFlick = QuickBubbleGeometryEngine.resolveCrossEdgeSnapTarget(
                startEdge = startEdge,
                startXPx = startRect.xPx,
                startYPx = startRect.yPx,
                currentXPx = startRect.xPx + (dir * 75),
                currentYPx = startRect.yPx - 480,
                windowWidthPx = startRect.widthPx,
                windowHeightPx = startRect.heightPx,
                velocityXPxPerSec = dir * 920f,
                velocityYPxPerSec = -3800f,
                touchSlopPx = touchSlopPx,
                bubbleDiameterDp = diameterDp,
                bounds = phone,
            )
            assertEquals(startEdge, fastVerticalFlick.rect.edge)
            assertTrue(kotlin.math.abs(fastVerticalFlick.rect.yPx - (startRect.yPx - 480)) <= 1)
        }
    }

    @Test
    fun `cross-edge threshold adapts to touch slop screen dimensions custom config and zero-jump breakaway`() {
        val compactPhone = ScreenSafeBounds(720, 1280, insetTopPx = 56, insetBottomPx = 96, density = 2f)
        val landscapePhone = ScreenSafeBounds(2400, 1080, insetLeftPx = 108, insetTopPx = 48, insetRightPx = 48, insetBottomPx = 72, density = 3f)
        val tablet = ScreenSafeBounds(1600, 2560, insetTopPx = 64, insetBottomPx = 96, density = 2f)

        val compactThreshold = QuickBubbleGeometryEngine.computeCrossEdgeThresholdPx(16f, compactPhone)
        val landscapeThreshold = QuickBubbleGeometryEngine.computeCrossEdgeThresholdPx(24f, landscapePhone)
        val tabletThreshold = QuickBubbleGeometryEngine.computeCrossEdgeThresholdPx(16f, tablet)

        // Wide landscape & tablet stay capped at maxDistanceThresholdDp (96dp) so short drags remain effortless
        assertEquals(landscapePhone.dpToPx(96f).toFloat(), landscapeThreshold, 1f)
        assertEquals(tablet.dpToPx(96f).toFloat(), tabletThreshold, 1f)
        // Compact phone scales proportionally (~57.6dp) within [44dp, 96dp]
        assertTrue(compactThreshold in compactPhone.dpToPx(44f).toFloat()..compactPhone.dpToPx(96f).toFloat())

        // High touch slop is respected automatically so gestures never become hypersensitive
        val highSlopThreshold = QuickBubbleGeometryEngine.computeCrossEdgeThresholdPx(90f, compactPhone)
        assertTrue(highSlopThreshold >= 90f * 2.5f)

        // Custom config overrides threshold cleanly
        val customConfig = CrossEdgeDragConfig(
            screenWidthThresholdFraction = 0.22f,
            maxDistanceThresholdDp = 120f,
        )
        val customThreshold = QuickBubbleGeometryEngine.computeCrossEdgeThresholdPx(24f, landscapePhone, customConfig)
        assertEquals(landscapePhone.dpToPx(120f).toFloat(), customThreshold, 1f)

        // Zero-jump slop-compensated drag origin:
        // Slow breakaway just past 24px slop -> <= 1px first-frame offset (zero sudden jump)
        val (slowOriginX, slowOriginY) = QuickBubbleGeometryEngine.computeSlopCompensatedDragOrigin(
            downRawX = 1000f,
            downRawY = 1200f,
            breakawayRawX = 975f,
            breakawayRawY = 1200f,
            touchSlopPx = 24f,
        )
        assertEquals(-1f, 975f - slowOriginX, 0.01f)
        assertEquals(0f, 1200f - slowOriginY, 0.01f)

        // Fast single-frame flick (150px in 1 frame) -> preserves 126px immediately (never swallows fast flick)
        val (fastOriginX, _) = QuickBubbleGeometryEngine.computeSlopCompensatedDragOrigin(
            downRawX = 1000f,
            downRawY = 1200f,
            breakawayRawX = 850f,
            breakawayRawY = 1200f,
            touchSlopPx = 24f,
        )
        assertEquals(-126f, 850f - fastOriginX, 0.01f)

        // Density-independent snap duration stays bounded and faster for brisk flicks than slow glides
        val slowCrossDuration = QuickBubbleGeometryEngine.computeSnapDurationMs(
            distancePx = 780.0,
            velocityXPxPerSec = 0f,
            density = 3f,
        )
        val fastCrossDuration = QuickBubbleGeometryEngine.computeSnapDurationMs(
            distancePx = 780.0,
            velocityXPxPerSec = 3000f,
            density = 3f,
        )
        assertTrue(slowCrossDuration in 175L..320L)
        assertTrue(fastCrossDuration in 175L..320L)
        assertTrue(fastCrossDuration < slowCrossDuration)
    }

    @Test
    fun `expanded handle offset aligns with collapsed bubble center across top middle and bottom positions and reconciles dragged panel`() {
        val phone = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetTopPx = 108,
            insetBottomPx = 144,
            density = 3f,
        )
        val bubbleSize = QuickBubbleSize.STANDARD
        val panelSize = QuickBubblePanelSize.STANDARD
        val handleContainerRadiusPx = phone.dpToPx((bubbleSize.diameterDp + 8).toFloat()) / 2f

        for (edge in listOf(QuickBubbleEdge.LEFT, QuickBubbleEdge.RIGHT)) {
            // 1. Top position (verticalFraction = 0.08f): top-clamped, selects top pocket (isHandleAtTopPocket = true)
            val topCollapsed = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                edge = edge,
                verticalFraction = 0.08f,
                bubbleDiameterDp = bubbleSize.diameterDp,
                bounds = phone,
            )
            val topExpanded = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
                edge = edge,
                verticalFraction = 0.08f,
                panelSize = panelSize,
                bubbleSize = bubbleSize,
                bounds = phone,
            )
            assertTrue("Top-docked bubble should activate top rail pocket", topExpanded.isHandleAtTopPocket)
            val topCollapsedCenterY = topCollapsed.yPx + (topCollapsed.heightPx / 2f)
            val topExpandedHandleCenterY = topExpanded.windowRect.yPx +
                (topExpanded.handleOffsetYDp * phone.density) + handleContainerRadiusPx
            assertEquals(topCollapsedCenterY, topExpandedHandleCenterY, 2f)

            // 2. Middle/lower position (verticalFraction = 0.72f): bottom pocket (isHandleAtTopPocket = false)
            val lowerCollapsed = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                edge = edge,
                verticalFraction = 0.72f,
                bubbleDiameterDp = bubbleSize.diameterDp,
                bounds = phone,
            )
            val lowerExpanded = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
                edge = edge,
                verticalFraction = 0.72f,
                panelSize = panelSize,
                bubbleSize = bubbleSize,
                bounds = phone,
            )
            assertFalse("Lower-docked bubble should use bottom rail pocket", lowerExpanded.isHandleAtTopPocket)
            val lowerCollapsedCenterY = lowerCollapsed.yPx + (lowerCollapsed.heightPx / 2f)
            val lowerExpandedHandleCenterY = lowerExpanded.windowRect.yPx +
                (lowerExpanded.handleOffsetYDp * phone.density) + handleContainerRadiusPx
            assertEquals(lowerCollapsedCenterY, lowerExpandedHandleCenterY, 2f)

            // 3. Reconciling vertical fraction after dragging the expanded panel by -300px (upward)
            // keeps the collapsed bubble at the exact screen Y of the dragged panel's handle
            val draggedPanelYPx = (lowerExpanded.windowRect.yPx - 300).coerceAtLeast(phone.safeTopPx)
            val reconciledFraction = QuickBubbleGeometryEngine.reconcileVerticalFractionFromDraggedPanel(
                panelYPx = draggedPanelYPx,
                handleOffsetYDp = lowerExpanded.handleOffsetYDp,
                bubbleDiameterDp = bubbleSize.diameterDp,
                bounds = phone,
            )
            val postCollapseRect = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
                edge = edge,
                verticalFraction = reconciledFraction,
                bubbleDiameterDp = bubbleSize.diameterDp,
                bounds = phone,
            )
            val draggedHandleCenterY = draggedPanelYPx +
                (lowerExpanded.handleOffsetYDp * phone.density) + handleContainerRadiusPx
            val postCollapseCenterY = postCollapseRect.yPx + (postCollapseRect.heightPx / 2f)
            assertEquals(draggedHandleCenterY, postCollapseCenterY, 3f)
        }
    }

    @Test
    fun `expanded workspace aligns docked edge flush with collapsed bubble for zero horizontal collapse jump`() {
        val phone = ScreenSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            insetLeftPx = 0,
            insetTopPx = 108,
            insetRightPx = 0,
            insetBottomPx = 144,
            density = 3f,
        )

        val rightCollapsed = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
            edge = QuickBubbleEdge.RIGHT,
            verticalFraction = 0.68f,
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = phone,
        )
        val rightExpanded = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
            edge = QuickBubbleEdge.RIGHT,
            verticalFraction = 0.68f,
            panelSize = QuickBubblePanelSize.STANDARD,
            bubbleSize = QuickBubbleSize.STANDARD,
            bounds = phone,
        ).windowRect
        assertEquals(
            rightCollapsed.xPx + rightCollapsed.widthPx,
            rightExpanded.xPx + rightExpanded.widthPx,
        )
        assertTrue(rightExpanded.xPx >= phone.safeLeftPx + phone.dpToPx(10f))

        val leftCollapsed = QuickBubbleGeometryEngine.computeCollapsedBubbleRect(
            edge = QuickBubbleEdge.LEFT,
            verticalFraction = 0.68f,
            bubbleDiameterDp = QuickBubbleSize.STANDARD.diameterDp,
            bounds = phone,
        )
        val leftExpanded = QuickBubbleGeometryEngine.computeExpandedWorkspaceGeometry(
            edge = QuickBubbleEdge.LEFT,
            verticalFraction = 0.68f,
            panelSize = QuickBubblePanelSize.STANDARD,
            bubbleSize = QuickBubbleSize.STANDARD,
            bounds = phone,
        ).windowRect
        assertEquals(leftCollapsed.xPx, leftExpanded.xPx)
        assertTrue(leftExpanded.xPx + leftExpanded.widthPx <= phone.safeRightPx - phone.dpToPx(10f))
    }

    private fun sampleClip(
        id: Long,
        title: String,
        content: String,
        type: ClipType = ClipType.TEXT,
        collectionId: Long? = null,
        collectionName: String? = null,
        isPinned: Boolean = false,
        isFavorite: Boolean = false,
        updatedAt: Long = 1_000L,
    ): ClipItem = ClipItem(
        id = id,
        title = title,
        content = content,
        type = type,
        collectionId = collectionId,
        collectionName = collectionName,
        isPinned = isPinned,
        isFavorite = isFavorite,
        createdAt = updatedAt,
        updatedAt = updatedAt,
        copyCount = 1,
    )
}
