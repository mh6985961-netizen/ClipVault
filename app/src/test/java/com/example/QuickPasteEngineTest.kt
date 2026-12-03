package com.example

import android.text.InputType
import com.example.data.quickbubble.QuickBubbleCoordinator
import com.example.domain.quickbubble.ClipRowFeedbackKind
import com.example.domain.quickbubble.ClipRowGestureResult
import com.example.domain.quickbubble.ClipRowGestureStateMachine
import com.example.domain.quickbubble.QuickPasteFailureReason
import com.example.domain.quickbubble.QuickPastePolicy
import com.example.domain.quickbubble.QuickPasteResult
import com.example.domain.quickbubble.QuickPasteTargetSnapshot
import com.example.domain.quickbubble.QuickPasteTargetValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickPasteEngineTest {

    // -----------------------------------------------------------------------------------------
    // 1. Two-Gesture Mutual Exclusion: Short Tap = Direct Paste, Long Press = Copy Only
    // -----------------------------------------------------------------------------------------

    @Test
    fun `clip row gestures keep single tap paste and long press copy strictly mutually exclusive`() {
        val fsm = ClipRowGestureStateMachine(touchSlopPx = 20f, duplicateActionCooldownMs = 450L)

        // Short tap within touch slop -> DirectPaste
        fsm.onDown(100f, 100f, nowMs = 1_000L)
        assertFalse(fsm.onMove(106f, 104f))
        assertEquals(ClipRowGestureResult.DirectPaste, fsm.onUp(nowMs = 1_120L))

        // Rapid accidental double tap within 450ms cooldown is suppressed (prevents duplicate paste)
        fsm.onDown(100f, 100f, nowMs = 1_200L)
        assertEquals(ClipRowGestureResult.None, fsm.onUp(nowMs = 1_280L))

        // Long press after cooldown -> emits CopyOnly once; lifting finger NEVER triggers DirectPaste
        fsm.onDown(100f, 100f, nowMs = 2_000L)
        assertEquals(ClipRowGestureResult.None, fsm.onLongPressTimeout(nowMs = 2_250L, longPressDurationMs = 420L))
        assertEquals(ClipRowGestureResult.CopyOnly, fsm.onLongPressTimeout(nowMs = 2_430L, longPressDurationMs = 420L))
        assertTrue(fsm.longPressConsumed)
        // Duplicate timeout check in same press cycle does nothing
        assertEquals(ClipRowGestureResult.None, fsm.onLongPressTimeout(nowMs = 2_900L, longPressDurationMs = 420L))
        // Lifting finger after long press emits None (NEVER falls through to DirectPaste!)
        assertEquals(ClipRowGestureResult.None, fsm.onUp(nowMs = 3_000L))

        // Vertical scroll movement beyond touch slop cancels BOTH long-press and tap cleanly
        fsm.onDown(100f, 100f, nowMs = 4_000L)
        assertTrue(fsm.onMove(100f, 145f))
        assertTrue(fsm.movedBeyondSlop)
        assertEquals(ClipRowGestureResult.None, fsm.onLongPressTimeout(nowMs = 4_600L, longPressDurationMs = 420L))
        assertEquals(ClipRowGestureResult.None, fsm.onUp(nowMs = 4_700L))
    }

    // -----------------------------------------------------------------------------------------
    // 2. Target Safety & Security Validation (WhatsApp/Chat, No Field, Unsupported, Passwords)
    // -----------------------------------------------------------------------------------------

    @Test
    fun `target validation allows standard editable chat field and blocks unsafe or invalid targets`() {
        val ownPkg = "com.aistudio.clipvault.test"

        // Valid WhatsApp message input field
        val whatsappInput = validTarget(packageName = "com.whatsapp", currentText = "")
        assertEquals(
            QuickPasteTargetValidation.Eligible,
            QuickPastePolicy.validateTarget(whatsappInput, ownPkg),
        )

        // Null target -> NO_FOCUSED_FIELD
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.NO_FOCUSED_FIELD),
            QuickPastePolicy.validateTarget(null, ownPkg),
        )

        // ClipVault's own overlay/search window -> rejected (never pastes into self)
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.NO_FOCUSED_FIELD),
            QuickPastePolicy.validateTarget(validTarget(packageName = ownPkg), ownPkg),
        )

        // Unfocused / hidden / disabled nodes -> NO_FOCUSED_FIELD
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.NO_FOCUSED_FIELD),
            QuickPastePolicy.validateTarget(whatsappInput.copy(isFocused = false), ownPkg),
        )
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.NO_FOCUSED_FIELD),
            QuickPastePolicy.validateTarget(whatsappInput.copy(isVisibleToUser = false), ownPkg),
        )
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.NO_FOCUSED_FIELD),
            QuickPastePolicy.validateTarget(whatsappInput.copy(isEnabled = false), ownPkg),
        )

        // Non-editable or ACTION_PASTE unsupported destination -> UNSUPPORTED_DESTINATION
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.UNSUPPORTED_DESTINATION),
            QuickPastePolicy.validateTarget(whatsappInput.copy(isEditable = false), ownPkg),
        )
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.UNSUPPORTED_DESTINATION),
            QuickPastePolicy.validateTarget(whatsappInput.copy(supportsActionPaste = false), ownPkg),
        )

        // Password fields & sensitive input variations -> strictly blocked
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.SECURE_OR_PASSWORD_FIELD),
            QuickPastePolicy.validateTarget(whatsappInput.copy(isPassword = true), ownPkg),
        )
        val sensitiveTypes = listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
        )
        for (sensitiveType in sensitiveTypes) {
            assertEquals(
                QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.SECURE_OR_PASSWORD_FIELD),
                QuickPastePolicy.validateTarget(whatsappInput.copy(inputType = sensitiveType), ownPkg),
            )
        }

        // Restricted system UI / keyguard / auth packages -> blocked
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.RESTRICTED_DESTINATION),
            QuickPastePolicy.validateTarget(whatsappInput.copy(packageName = "com.android.systemui"), ownPkg),
        )
        assertEquals(
            QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.RESTRICTED_DESTINATION),
            QuickPastePolicy.validateTarget(whatsappInput.copy(packageName = "com.google.android.gms.auth.api"), ownPkg),
        )
    }

    // -----------------------------------------------------------------------------------------
    // 3. Post-Action Paste Verification (Honest Success vs Fallback Copied)
    // -----------------------------------------------------------------------------------------

    @Test
    fun `paste verification accurately detects real insertion versus silent rejection`() {
        // ACTION_PASTE returned false -> immediate fallback, never claims pasted
        val rejected = QuickPastePolicy.verifyPasteExecution(
            clipId = 10L,
            actionReturnedTrue = false,
            beforeText = "",
            afterText = "",
            pastedText = "See you at 6pm",
            nodeStillEditableAfterRefresh = true,
        )
        assertTrue(rejected is QuickPasteResult.FallbackCopied)
        assertEquals(QuickPasteFailureReason.ACTION_REJECTED, (rejected as QuickPasteResult.FallbackCopied).reason)

        // Editor text updated with pasted content -> Verified pasted
        val inserted = QuickPastePolicy.verifyPasteExecution(
            clipId = 10L,
            actionReturnedTrue = true,
            beforeText = "Hi ",
            afterText = "Hi See you at 6pm",
            pastedText = "See you at 6pm",
            nodeStillEditableAfterRefresh = true,
        )
        assertEquals(QuickPasteResult.Pasted(clipId = 10L, verifiedByContent = true), inserted)

        // App returned true from performAction, yet readable text stayed unchanged without containing clip -> catches silent ignore!
        val silentlyIgnored = QuickPastePolicy.verifyPasteExecution(
            clipId = 10L,
            actionReturnedTrue = true,
            beforeText = "Unchanged draft",
            afterText = "Unchanged draft",
            pastedText = "Different snippet",
            nodeStillEditableAfterRefresh = true,
        )
        assertTrue(silentlyIgnored is QuickPasteResult.FallbackCopied)
        assertEquals(
            QuickPasteFailureReason.NO_CONTENT_CHANGE,
            (silentlyIgnored as QuickPasteResult.FallbackCopied).reason,
        )

        // Identical selection overwrite where field already contains pasted text -> Verified pasted
        val sameTextReplaced = QuickPastePolicy.verifyPasteExecution(
            clipId = 10L,
            actionReturnedTrue = true,
            beforeText = "Same text",
            afterText = "Same text",
            pastedText = "Same text",
            nodeStillEditableAfterRefresh = true,
        )
        assertEquals(QuickPasteResult.Pasted(clipId = 10L, verifiedByContent = true), sameTextReplaced)

        // Hint-only empty field (beforeText = null) -> afterText now contains pasted text -> Verified pasted
        val fromHint = QuickPastePolicy.verifyPasteExecution(
            clipId = 11L,
            actionReturnedTrue = true,
            beforeText = null,
            afterText = "Hello",
            pastedText = "Hello",
            nodeStillEditableAfterRefresh = true,
        )
        assertEquals(QuickPasteResult.Pasted(clipId = 11L, verifiedByContent = true), fromHint)

        // WebView/custom editor hides text (null/null) while remaining editable -> action-confirmed paste
        val customEditor = QuickPastePolicy.verifyPasteExecution(
            clipId = 12L,
            actionReturnedTrue = true,
            beforeText = null,
            afterText = null,
            pastedText = "Hello",
            nodeStillEditableAfterRefresh = true,
        )
        assertEquals(QuickPasteResult.Pasted(clipId = 12L, verifiedByContent = false), customEditor)

        // Node became invalid/uneditable after refresh with no text feedback -> honest fallback
        val staleNode = QuickPastePolicy.verifyPasteExecution(
            clipId = 12L,
            actionReturnedTrue = true,
            beforeText = null,
            afterText = null,
            pastedText = "Hello",
            nodeStillEditableAfterRefresh = false,
        )
        assertTrue(staleNode is QuickPasteResult.FallbackCopied)
        assertEquals(
            QuickPasteFailureReason.VERIFICATION_UNAVAILABLE,
            (staleNode as QuickPasteResult.FallbackCopied).reason,
        )
    }

    // -----------------------------------------------------------------------------------------
    // 4. Coordinator State Transitions for Quick Paste & Fallback Notices
    // -----------------------------------------------------------------------------------------

    @Test
    fun `coordinator tracks quick paste accessibility and clears notices on collapse`() {
        val coordinator = QuickBubbleCoordinator()
        coordinator.updateQuickPasteAccessibility(true)
        assertTrue(coordinator.runtimeState.value.isQuickPasteAccessibilityEnabled)

        coordinator.setExpanded(true)
        coordinator.reportRowActionFeedback(
            clipId = 42L,
            kind = ClipRowFeedbackKind.FALLBACK_COPIED,
            message = QuickPasteFailureReason.SECURE_OR_PASSWORD_FIELD.userMessage,
            offerEnableAccessibility = false,
        )
        assertEquals(42L, coordinator.runtimeState.value.lastFeedbackClipId)
        assertEquals(ClipRowFeedbackKind.FALLBACK_COPIED, coordinator.runtimeState.value.lastFeedbackKind)
        assertEquals(
            QuickPasteFailureReason.SECURE_OR_PASSWORD_FIELD.userMessage,
            coordinator.runtimeState.value.workspaceNotice?.message,
        )

        // Collapsing workspace clears ephemeral notice cleanly
        coordinator.setExpanded(false)
        assertNull(coordinator.runtimeState.value.workspaceNotice)
    }

    private fun validTarget(
        packageName: String = "com.whatsapp",
        currentText: String? = "",
    ): QuickPasteTargetSnapshot = QuickPasteTargetSnapshot(
        packageName = packageName,
        className = "android.widget.EditText",
        isEditable = true,
        isFocused = true,
        isEnabled = true,
        isVisibleToUser = true,
        isPassword = false,
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
        supportsActionPaste = true,
        currentText = currentText,
        isFromClipVaultOwnWindow = false,
    )
}
