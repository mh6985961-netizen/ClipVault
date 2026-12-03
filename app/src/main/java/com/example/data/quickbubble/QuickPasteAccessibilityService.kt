package com.example.data.quickbubble

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.example.domain.quickbubble.QuickPasteFailureReason
import com.example.domain.quickbubble.QuickPastePolicy
import com.example.domain.quickbubble.QuickPasteResult
import com.example.domain.quickbubble.QuickPasteTargetSnapshot
import com.example.domain.quickbubble.QuickPasteTargetValidation
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Minimal, user-authorized Android AccessibilityService powering ClipVault Quick Paste.
 *
 * Strict privacy & compliance guarantees:
 * - Performs ZERO passive screen scraping, ZERO keystroke logging, and ZERO background inspection.
 * - Only queries the currently focused editable input node on demand at the exact moment the user
 *   single-taps a clip inside Quick Bubble.
 * - Never pastes into password fields, sensitive input types, restricted system UI, or non-editable elements.
 * - Executes a single `ACTION_PASTE` call (never retries blindly) and verifies the outcome honestly.
 */
class QuickPasteAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        private var instanceRef: WeakReference<QuickPasteAccessibilityService>? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun currentInstance(): QuickPasteAccessibilityService? = instanceRef?.get()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no-op: ClipVault Quick Paste inspects the active editable node strictly on demand
        // when the user explicitly taps a saved clip, never logging or monitoring background activity.
    }

    override fun onInterrupt() {
        // No ongoing speech/feedback to interrupt.
    }

    override fun onDestroy() {
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    /**
     * Attempts a single verified `ACTION_PASTE` into the currently focused editable field of the
     * underlying application.
     *
     * Workflow:
     * 1. Locate currently focused editable node outside ClipVault's own overlay window.
     * 2. Validate destination safety (editable, focused, visible, enabled, non-password, ACTION_PASTE supported).
     * 3. Write clip content to the Android system clipboard via [writeClipboard].
     * 4. Perform `ACTION_PASTE` once.
     * 5. Wait briefly and refresh node state to verify execution honestly.
     */
    suspend fun performDirectPaste(
        clipId: Long,
        textToPaste: String,
        writeClipboard: () -> Boolean,
    ): QuickPasteResult = withContext(Dispatchers.Main) {
        val ownPkg = packageName
        val candidateNode = locateFocusedEditableNodeOutsideOwnApp(ownPkg)
        if (candidateNode == null) {
            val copied = writeClipboard()
            return@withContext QuickPasteResult.FallbackCopied(
                clipId = clipId,
                reason = QuickPasteFailureReason.NO_FOCUSED_FIELD,
                copiedToClipboard = copied,
            )
        }

        try {
            val snapshot = snapshotNode(candidateNode, ownPkg)
            when (val validation = QuickPastePolicy.validateTarget(snapshot, ownPkg)) {
                is QuickPasteTargetValidation.Rejected -> {
                    val copied = writeClipboard()
                    return@withContext QuickPasteResult.FallbackCopied(
                        clipId = clipId,
                        reason = validation.reason,
                        copiedToClipboard = copied,
                    )
                }

                QuickPasteTargetValidation.Eligible -> Unit
            }

            // Capture readable text before paste for post-action verification
            val beforeText = extractReadableEditableText(candidateNode)

            // Make selected content available on the Android clipboard immediately prior to ACTION_PASTE
            val copied = writeClipboard()
            if (!copied) {
                return@withContext QuickPasteResult.FallbackCopied(
                    clipId = clipId,
                    reason = QuickPasteFailureReason.CLIPBOARD_WRITE_FAILED,
                    copiedToClipboard = false,
                )
            }

            // Brief yield so ClipboardManager propagates primary clip across IPC before ACTION_PASTE
            delay(35L)

            // Execute single ACTION_PASTE (never retry blindly to prevent duplicate insertion)
            val actionAccepted = runCatching {
                candidateNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            }.getOrDefault(false)

            if (!actionAccepted) {
                return@withContext QuickPasteResult.FallbackCopied(
                    clipId = clipId,
                    reason = QuickPasteFailureReason.ACTION_REJECTED,
                    copiedToClipboard = true,
                )
            }

            // Allow target editor a brief frame to commit the clipboard payload, then refresh and verify
            delay(65L)
            val refreshed = runCatching { candidateNode.refresh() }.getOrDefault(false)
            val afterText = if (refreshed) extractReadableEditableText(candidateNode) else null
            val stillEditable = refreshed && candidateNode.isEditable && !candidateNode.isPassword

            QuickPastePolicy.verifyPasteExecution(
                clipId = clipId,
                actionReturnedTrue = true,
                beforeText = beforeText,
                afterText = afterText,
                pastedText = textToPaste,
                nodeStillEditableAfterRefresh = stillEditable,
            )
        } finally {
            recycleSafely(candidateNode)
        }
    }

    /**
     * Locates the currently focused input node in the underlying application window while strictly
     * ignoring ClipVault's own floating overlay window.
     */
    private fun locateFocusedEditableNodeOutsideOwnApp(ownPkg: String): AccessibilityNodeInfo? {
        // Fast path: standard global input focus lookup
        val globalFocus = runCatching { findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        if (globalFocus != null) {
            val pkg = globalFocus.packageName?.toString()
            if (!pkg.equals(ownPkg, ignoreCase = true)) {
                return globalFocus
            }
            recycleSafely(globalFocus)
        }

        // Fallback across interactive application windows (critical when an overlay window is present)
        val interactiveWindows = runCatching { windows }.getOrNull().orEmpty()
        try {
            for (window in interactiveWindows) {
                if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val root = runCatching { window.root }.getOrNull() ?: continue
                val rootPkg = root.packageName?.toString()
                if (rootPkg.equals(ownPkg, ignoreCase = true)) {
                    recycleSafely(root)
                    continue
                }
                val focusedInWindow = runCatching { root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
                recycleSafely(root)
                if (focusedInWindow != null) {
                    return focusedInWindow
                }
            }
            return null
        } finally {
            interactiveWindows.forEach(::recycleWindowSafely)
        }
    }

    private fun snapshotNode(node: AccessibilityNodeInfo, ownPkg: String): QuickPasteTargetSnapshot {
        val pkg = node.packageName?.toString()
        val supportsPaste = node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_PASTE } ||
            @Suppress("DEPRECATION")
            ((node.actions and AccessibilityNodeInfo.ACTION_PASTE) != 0)

        return QuickPasteTargetSnapshot(
            packageName = pkg,
            className = node.className?.toString(),
            isEditable = node.isEditable,
            isFocused = node.isFocused,
            isEnabled = node.isEnabled,
            isVisibleToUser = node.isVisibleToUser,
            isPassword = node.isPassword,
            inputType = node.inputType,
            supportsActionPaste = supportsPaste,
            currentText = extractReadableEditableText(node),
            isFromClipVaultOwnWindow = pkg.equals(ownPkg, ignoreCase = true),
        )
    }

    /**
     * Reads editable text while avoiding placeholder/hint text masquerading as real content on Android 8+.
     */
    private fun extractReadableEditableText(node: AccessibilityNodeInfo): String? {
        if (node.isPassword) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && node.isShowingHintText) {
            return ""
        }
        return node.text?.toString()
    }

    private fun recycleSafely(node: AccessibilityNodeInfo?) {
        if (node == null) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            runCatching { node.recycle() }
        }
    }

    private fun recycleWindowSafely(window: AccessibilityWindowInfo?) {
        if (window == null) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            runCatching { window.recycle() }
        }
    }
}
