package com.example.data.quickbubble

import androidx.compose.runtime.Immutable
import com.example.domain.quickbubble.BubbleCaptureFeedback
import com.example.domain.quickbubble.ClipRowFeedbackKind
import com.example.domain.quickbubble.QuickBubbleWorkspaceNotice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class QuickBubbleRuntimeState(
    val isOverlayServiceRunning: Boolean = false,
    val isExpanded: Boolean = false,
    val isMainAppInForeground: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val isQuickPasteAccessibilityEnabled: Boolean = false,
    val captureFeedback: BubbleCaptureFeedback = BubbleCaptureFeedback.Idle,
    val workspaceNotice: QuickBubbleWorkspaceNotice? = null,
    val lastFeedbackClipId: Long = -1L,
    val lastFeedbackKind: ClipRowFeedbackKind? = null,
    val lastErrorMessage: String? = null,
)

/**
 * Lightweight, process-local coordinator connecting [QuickBubbleOverlayService],
 * [QuickBubbleCaptureActivity], [QuickPasteAccessibilityService], [MainActivity], and Settings.
 */
class QuickBubbleCoordinator {
    private val _runtimeState = MutableStateFlow(QuickBubbleRuntimeState())
    val runtimeState: StateFlow<QuickBubbleRuntimeState> = _runtimeState.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _runtimeState.update {
            it.copy(
                isOverlayServiceRunning = running,
                isExpanded = if (!running) false else it.isExpanded,
            )
        }
    }

    fun setExpanded(expanded: Boolean) {
        _runtimeState.update {
            it.copy(
                isExpanded = expanded,
                workspaceNotice = if (!expanded) null else it.workspaceNotice,
            )
        }
    }

    fun setMainAppInForeground(inForeground: Boolean) {
        _runtimeState.update { it.copy(isMainAppInForeground = inForeground) }
    }

    fun updateOverlayPermission(granted: Boolean) {
        _runtimeState.update { it.copy(hasOverlayPermission = granted) }
    }

    fun updateQuickPasteAccessibility(enabled: Boolean) {
        _runtimeState.update { it.copy(isQuickPasteAccessibilityEnabled = enabled) }
    }

    fun reportCaptureFeedback(feedback: BubbleCaptureFeedback) {
        _runtimeState.update {
            it.copy(
                captureFeedback = feedback,
                lastErrorMessage = if (feedback is BubbleCaptureFeedback.Error) feedback.label else null,
            )
        }
    }

    fun clearCaptureFeedback() {
        _runtimeState.update { it.copy(captureFeedback = BubbleCaptureFeedback.Idle) }
    }

    fun reportRowActionFeedback(
        clipId: Long,
        kind: ClipRowFeedbackKind,
        message: String,
        offerEnableAccessibility: Boolean = false,
    ) {
        _runtimeState.update {
            it.copy(
                lastFeedbackClipId = clipId,
                lastFeedbackKind = kind,
                workspaceNotice = QuickBubbleWorkspaceNotice(
                    message = message,
                    kind = kind,
                    offerEnableAccessibility = offerEnableAccessibility,
                ),
            )
        }
    }

    fun clearWorkspaceNotice() {
        _runtimeState.update {
            it.copy(
                workspaceNotice = null,
                lastFeedbackClipId = -1L,
                lastFeedbackKind = null,
            )
        }
    }

    fun reportError(message: String?) {
        _runtimeState.update { it.copy(lastErrorMessage = message) }
    }
}
