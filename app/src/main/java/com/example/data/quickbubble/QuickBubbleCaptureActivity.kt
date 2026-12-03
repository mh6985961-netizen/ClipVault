package com.example.data.quickbubble

import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.ClipVaultApplication
import com.example.data.clipboard.ClipboardCaptureOutcome
import com.example.domain.quickbubble.BubbleCaptureFeedback
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Ultra-lightweight, transparent 1x1px foreground trampoline activity used exclusively
 * when the user explicitly presses and holds ClipVault Quick Bubble on Android 10+ (API 29+).
 *
 * Platform rationale:
 * Android 10+ restricts `ClipboardManager.primaryClip` reads to the app currently holding
 * foreground window focus. This transparent activity acquires focus for ~50–100ms, performs
 * a single verified write through [ClipboardCaptureEngine] into Room, reports the confirmed
 * database outcome to [QuickBubbleCoordinator], and finishes immediately with zero animation
 * so the user's active application remains uninterrupted and the bubble stays collapsed.
 */
class QuickBubbleCaptureActivity : ComponentActivity() {

    private val captureStarted = AtomicBoolean(false)
    private var safetyTimeoutJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep window strictly 1x1 transparent and non-dimming so no full-screen UI flashes
        window?.apply {
            setLayout(1, 1)
            setGravity(Gravity.TOP or Gravity.START)
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            addFlags(
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            )
            attributes = attributes.apply {
                dimAmount = 0f
                alpha = 0f
            }
        }

        // Safety timeout if an OEM blocks focus acquisition from an overlay context
        safetyTimeoutJob = lifecycleScope.launch {
            delay(1_100L)
            if (captureStarted.compareAndSet(false, true)) {
                val coordinator = (application as ClipVaultApplication).container.quickBubbleCoordinator
                coordinator.reportCaptureFeedback(
                    BubbleCaptureFeedback.Error("Open ClipVault to capture"),
                )
                finishQuietly()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && captureStarted.compareAndSet(false, true)) {
            safetyTimeoutJob?.cancel()
            safetyTimeoutJob = null
            performVerifiedCapture()
        }
    }

    private fun performVerifiedCapture() {
        val container = (application as ClipVaultApplication).container
        val coordinator = container.quickBubbleCoordinator

        lifecycleScope.launch {
            val feedback = try {
                val userPrefs = container.preferencesRepository.preferences.first()
                val routingRules = container.powerToolsRepository.routingRules.first()
                val outcome = container.clipboardEngine.captureFromClipboard(
                    preferences = userPrefs,
                    isManual = true,
                    routingRules = routingRules,
                )
                if (outcome is ClipboardCaptureOutcome.Captured && outcome.trimmedClipIds.isNotEmpty()) {
                    container.powerToolsRepository.clearMetadataForClips(outcome.trimmedClipIds)
                }
                mapOutcomeToFeedback(outcome)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                BubbleCaptureFeedback.Error("Could not read clipboard")
            }

            coordinator.reportCaptureFeedback(feedback)
            finishQuietly()
        }
    }

    private fun finishQuietly() {
        if (isFinishing || isDestroyed) return
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        fun mapOutcomeToFeedback(outcome: ClipboardCaptureOutcome): BubbleCaptureFeedback =
            when (outcome) {
                is ClipboardCaptureOutcome.Captured ->
                    BubbleCaptureFeedback.Saved("Saved ${outcome.type.label.lowercase()}")
                is ClipboardCaptureOutcome.UpdatedDuplicate ->
                    BubbleCaptureFeedback.UpdatedDuplicate("Updated in Vault")
                ClipboardCaptureOutcome.SkippedDuplicate ->
                    BubbleCaptureFeedback.AlreadySaved("Already saved")
                is ClipboardCaptureOutcome.PendingSensitive ->
                    BubbleCaptureFeedback.SensitiveNotice("Sensitive · review in app", blocked = false)
                is ClipboardCaptureOutcome.BlockedSensitive ->
                    BubbleCaptureFeedback.SensitiveNotice("Sensitive blocked", blocked = true)
                ClipboardCaptureOutcome.EmptyOrUnsupported ->
                    BubbleCaptureFeedback.Empty("Clipboard empty")
                ClipboardCaptureOutcome.CaptureDisabled ->
                    BubbleCaptureFeedback.Empty("Capture disabled")
            }
    }
}
