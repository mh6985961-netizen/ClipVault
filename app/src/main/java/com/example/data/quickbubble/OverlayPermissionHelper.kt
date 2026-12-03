package com.example.data.quickbubble

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Compliant Android overlay, notification & Quick Paste accessibility permission helper
 * for ClipVault Quick Bubble.
 */
object OverlayPermissionHelper {

    fun canDrawOverlays(context: Context): Boolean =
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isQuickPasteAccessibilityEnabled(context: Context): Boolean {
        if (QuickPasteAccessibilityService.isConnected.value &&
            QuickPasteAccessibilityService.currentInstance() != null
        ) {
            return true
        }
        return runCatching {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            if (enabledServices.isBlank()) return@runCatching false
            val expected = ComponentName(context, QuickPasteAccessibilityService::class.java)
            enabledServices.split(':').any { token ->
                val parsed = ComponentName.unflattenFromString(token)
                parsed != null && parsed == expected
            }
        }.getOrDefault(false)
    }

    fun createOverlaySettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createAccessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun startOverlayService(context: Context, expandImmediately: Boolean = false): Boolean {
        if (!canDrawOverlays(context)) return false
        val intent = Intent(context, QuickBubbleOverlayService::class.java).apply {
            action = if (expandImmediately) {
                QuickBubbleOverlayService.ACTION_SHOW_EXPANDED
            } else {
                QuickBubbleOverlayService.ACTION_START
            }
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
            true
        }.getOrDefault(false)
    }

    fun stopOverlayService(context: Context) {
        runCatching {
            context.stopService(Intent(context, QuickBubbleOverlayService::class.java))
        }
    }
}
