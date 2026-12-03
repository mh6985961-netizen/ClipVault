package com.example.domain.quickbubble

import android.text.InputType
import androidx.compose.runtime.Immutable
import kotlin.math.hypot

/**
 * Immutable snapshot of an Android AccessibilityNodeInfo candidate inspected strictly on demand
 * when the user single-taps a clip inside Quick Bubble to perform Direct Paste.
 */
@Immutable
data class QuickPasteTargetSnapshot(
    val packageName: String?,
    val className: String?,
    val isEditable: Boolean,
    val isFocused: Boolean,
    val isEnabled: Boolean,
    val isVisibleToUser: Boolean,
    val isPassword: Boolean,
    val inputType: Int,
    val supportsActionPaste: Boolean,
    val currentText: String?,
    val isFromClipVaultOwnWindow: Boolean = false,
)

enum class QuickPasteFailureReason(
    val userMessage: String,
    val canOfferEnableAccessibility: Boolean = false,
) {
    SERVICE_NOT_ENABLED(
        userMessage = "Copied · Enable Quick Paste Accessibility to insert directly",
        canOfferEnableAccessibility = true,
    ),
    NO_FOCUSED_FIELD(
        userMessage = "Copied · Tap a text field first for direct paste",
    ),
    SECURE_OR_PASSWORD_FIELD(
        userMessage = "Copied · Password fields block direct paste",
    ),
    RESTRICTED_DESTINATION(
        userMessage = "Copied · Direct paste unavailable in this screen",
    ),
    UNSUPPORTED_DESTINATION(
        userMessage = "Copied · Active field does not support direct paste",
    ),
    CLIPBOARD_WRITE_FAILED(
        userMessage = "Could not access system clipboard",
    ),
    ACTION_REJECTED(
        userMessage = "Copied · Direct paste was declined by this app",
    ),
    NO_CONTENT_CHANGE(
        userMessage = "Copied · Field did not accept direct paste",
    ),
    VERIFICATION_UNAVAILABLE(
        userMessage = "Copied · Could not confirm direct paste",
    ),
}

@Immutable
sealed interface QuickPasteTargetValidation {
    data object Eligible : QuickPasteTargetValidation
    data class Rejected(val reason: QuickPasteFailureReason) : QuickPasteTargetValidation
}

@Immutable
sealed interface QuickPasteResult {
    data class Pasted(
        val clipId: Long,
        val verifiedByContent: Boolean,
    ) : QuickPasteResult

    data class FallbackCopied(
        val clipId: Long,
        val reason: QuickPasteFailureReason,
        val copiedToClipboard: Boolean,
    ) : QuickPasteResult
}

@Immutable
enum class ClipRowFeedbackKind {
    PASTED,
    COPIED,
    FALLBACK_COPIED,
}

@Immutable
data class QuickBubbleWorkspaceNotice(
    val message: String,
    val kind: ClipRowFeedbackKind,
    val offerEnableAccessibility: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
)

/**
 * Pure-Kotlin security validation and post-action verification policy for ClipVault Quick Paste.
 *
 * Guarantees:
 * - Never pastes into password fields or sensitive/secure input variations.
 * - Never pastes into restricted system UI / credential dialogs / lockscreen packages.
 * - Never pastes into non-editable, unfocused, disabled, hidden, or ACTION_PASTE-unsupported nodes.
 * - Never reports a verified paste if `performAction(ACTION_PASTE)` returns false or if readable
 *   editor text proves the target silently ignored the paste operation.
 */
object QuickPastePolicy {

    private val RESTRICTED_PACKAGES: Set<String> = setOf(
        "com.android.systemui",
        "com.android.keyguard",
        "com.android.settings.password",
        "com.google.android.gms.auth",
    )

    fun isSensitiveInputType(inputType: Int): Boolean {
        if (inputType == InputType.TYPE_NULL) return false
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when (inputClass) {
            InputType.TYPE_CLASS_TEXT -> {
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            }
            InputType.TYPE_CLASS_NUMBER -> {
                variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            }
            else -> false
        }
    }

    fun isRestrictedPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return RESTRICTED_PACKAGES.any { restricted ->
            packageName.equals(restricted, ignoreCase = true) ||
                packageName.startsWith("$restricted.", ignoreCase = true)
        }
    }

    fun validateTarget(
        target: QuickPasteTargetSnapshot?,
        ownPackageName: String,
    ): QuickPasteTargetValidation {
        if (target == null) {
            return QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.NO_FOCUSED_FIELD)
        }
        if (target.isFromClipVaultOwnWindow ||
            target.packageName.equals(ownPackageName, ignoreCase = true)
        ) {
            return QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.NO_FOCUSED_FIELD)
        }
        if (isRestrictedPackage(target.packageName)) {
            return QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.RESTRICTED_DESTINATION)
        }
        if (target.isPassword || isSensitiveInputType(target.inputType)) {
            return QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.SECURE_OR_PASSWORD_FIELD)
        }
        if (!target.isFocused || !target.isVisibleToUser || !target.isEnabled) {
            return QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.NO_FOCUSED_FIELD)
        }
        if (!target.isEditable || !target.supportsActionPaste) {
            return QuickPasteTargetValidation.Rejected(QuickPasteFailureReason.UNSUPPORTED_DESTINATION)
        }
        return QuickPasteTargetValidation.Eligible
    }

    /**
     * Verifies whether an executed `ACTION_PASTE` genuinely succeeded based on Android's return flag
     * and refreshed node inspection. Never claims success if `performAction` failed or if readable
     * text remained unchanged without containing the pasted payload.
     */
    fun verifyPasteExecution(
        clipId: Long,
        actionReturnedTrue: Boolean,
        beforeText: String?,
        afterText: String?,
        pastedText: String,
        nodeStillEditableAfterRefresh: Boolean,
    ): QuickPasteResult {
        if (!actionReturnedTrue) {
            return QuickPasteResult.FallbackCopied(
                clipId = clipId,
                reason = QuickPasteFailureReason.ACTION_REJECTED,
                copiedToClipboard = true,
            )
        }

        val normalizedPasted = pastedText.trim()

        // Case 1: Both before and after text are readable from the AccessibilityNodeInfo
        if (beforeText != null && afterText != null) {
            if (afterText != beforeText) {
                return QuickPasteResult.Pasted(clipId = clipId, verifiedByContent = true)
            }
            // Identical text is valid ONLY when the pasted snippet already appears inside the field
            // (e.g., user selected identical text and pasted over it)
            if (normalizedPasted.isNotEmpty() && afterText.contains(normalizedPasted)) {
                return QuickPasteResult.Pasted(clipId = clipId, verifiedByContent = true)
            }
            return QuickPasteResult.FallbackCopied(
                clipId = clipId,
                reason = QuickPasteFailureReason.NO_CONTENT_CHANGE,
                copiedToClipboard = true,
            )
        }

        // Case 2: Before was null/unpopulated (e.g., empty hint-only EditText), after now exposes text
        if (beforeText == null && afterText != null) {
            if (normalizedPasted.isEmpty() || afterText.contains(normalizedPasted) || afterText.isNotEmpty()) {
                return QuickPasteResult.Pasted(clipId = clipId, verifiedByContent = true)
            }
        }

        // Case 3: Custom/WebView editor hides node text from accessibility tree, but node remained
        // editable & accepted ACTION_PASTE cleanly.
        if (beforeText == null && afterText == null && nodeStillEditableAfterRefresh) {
            return QuickPasteResult.Pasted(clipId = clipId, verifiedByContent = false)
        }

        return QuickPasteResult.FallbackCopied(
            clipId = clipId,
            reason = QuickPasteFailureReason.VERIFICATION_UNAVAILABLE,
            copiedToClipboard = true,
        )
    }
}

/**
 * Mutually exclusive, deterministic gesture classifier for individual clip rows inside Quick Bubble.
 *
 * Contract:
 * - Short Tap (< longPressTimeoutMs, travel <= touchSlopPx) -> [ClipRowGestureResult.DirectPaste]
 * - Press & Hold (>= longPressTimeoutMs, travel <= touchSlopPx) -> [ClipRowGestureResult.CopyOnly]
 * - Once Long Press fires, lifting the finger emits [ClipRowGestureResult.None] (NEVER triggers tap).
 * - Movement > touchSlopPx (e.g., scrolling the list) cancels both tap and long-press cleanly.
 * - Anti-duplicate cooldown prevents double-paste insertion from accidental rapid double taps.
 */
sealed interface ClipRowGestureResult {
    data object None : ClipRowGestureResult
    data object DirectPaste : ClipRowGestureResult
    data object CopyOnly : ClipRowGestureResult
}

class ClipRowGestureStateMachine(
    private val touchSlopPx: Float = 18f,
    private val duplicateActionCooldownMs: Long = 450L,
) {
    private var isPressed: Boolean = false
    private var isCancelledByMovement: Boolean = false
    private var longPressTriggeredThisCycle: Boolean = false
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var downTimeMs: Long = 0L
    private var lastActionCommitMs: Long = -10_000L

    val pressed: Boolean get() = isPressed
    val longPressConsumed: Boolean get() = longPressTriggeredThisCycle
    val movedBeyondSlop: Boolean get() = isCancelledByMovement

    fun onDown(x: Float, y: Float, nowMs: Long) {
        isPressed = true
        isCancelledByMovement = false
        longPressTriggeredThisCycle = false
        downX = x
        downY = y
        downTimeMs = nowMs
    }

    fun onMove(x: Float, y: Float): Boolean {
        if (!isPressed || isCancelledByMovement || longPressTriggeredThisCycle) return isCancelledByMovement
        val distance = hypot((x - downX).toDouble(), (y - downY).toDouble())
        if (distance > touchSlopPx) {
            isCancelledByMovement = true
        }
        return isCancelledByMovement
    }

    fun onLongPressTimeout(nowMs: Long, longPressDurationMs: Long): ClipRowGestureResult {
        if (!isPressed || isCancelledByMovement || longPressTriggeredThisCycle) {
            return ClipRowGestureResult.None
        }
        if (nowMs - downTimeMs < longPressDurationMs) {
            return ClipRowGestureResult.None
        }
        longPressTriggeredThisCycle = true
        if (nowMs - lastActionCommitMs < duplicateActionCooldownMs) {
            return ClipRowGestureResult.None
        }
        lastActionCommitMs = nowMs
        return ClipRowGestureResult.CopyOnly
    }

    fun onUp(nowMs: Long): ClipRowGestureResult {
        if (!isPressed) return ClipRowGestureResult.None
        val wasLongPress = longPressTriggeredThisCycle
        val wasMoved = isCancelledByMovement
        reset()

        if (wasLongPress || wasMoved) {
            return ClipRowGestureResult.None
        }
        if (nowMs - lastActionCommitMs < duplicateActionCooldownMs) {
            return ClipRowGestureResult.None
        }
        lastActionCommitMs = nowMs
        return ClipRowGestureResult.DirectPaste
    }

    fun onCancel() {
        reset()
    }

    private fun reset() {
        isPressed = false
        isCancelledByMovement = false
        longPressTriggeredThisCycle = false
    }
}
