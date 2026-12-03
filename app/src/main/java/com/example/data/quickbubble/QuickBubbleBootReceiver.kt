package com.example.data.quickbubble

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.ClipVaultApplication
import com.example.domain.quickbubble.QuickBubbleStartBehavior
import com.example.domain.quickbubble.QuickBubbleState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Restores ClipVault Quick Bubble after device reboot or app update ONLY if the user
 * explicitly kept Quick Bubble [QuickBubbleState.ACTIVE], chose [QuickBubbleStartBehavior.ON_DEVICE_BOOT],
 * did not pause it, and still grants Android's overlay permission.
 */
class QuickBubbleBootReceiver : BroadcastReceiver() {
    companion object {
        private const val BOOT_RECONCILE_TIMEOUT_MS = 4_500L
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        val job = SupervisorJob()
        CoroutineScope(job + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(BOOT_RECONCILE_TIMEOUT_MS) {
                    val app = context.applicationContext as? ClipVaultApplication ?: return@withTimeoutOrNull
                    val prefs = app.container.quickBubblePreferencesRepository.preferences.first()
                    if (
                        prefs.bubbleState == QuickBubbleState.ACTIVE &&
                        !prefs.temporarilyPaused &&
                        prefs.startBehavior == QuickBubbleStartBehavior.ON_DEVICE_BOOT &&
                        OverlayPermissionHelper.canDrawOverlays(context)
                    ) {
                        OverlayPermissionHelper.startOverlayService(context)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Fail silently on restricted OEM boot environments; never crash or block receiver finish.
            } finally {
                job.cancel()
                pendingResult.finish()
            }
        }
    }
}
