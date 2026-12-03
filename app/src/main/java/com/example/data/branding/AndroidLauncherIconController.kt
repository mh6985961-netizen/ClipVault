package com.example.data.branding

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import com.example.domain.branding.DynamicIconDecision
import com.example.domain.branding.DynamicIconInput
import com.example.domain.branding.DynamicIconResolver
import com.example.domain.branding.LauncherIconVariant

@Immutable
data class IconSyncApplyResult(
    val decision: DynamicIconDecision,
    val appliedSwitch: Boolean,
    val activeVariant: LauncherIconVariant,
    val errorMessage: String? = null,
)

/**
 * Centralized Android [PackageManager] controller for ClipVault's activity-alias launcher icons.
 *
 * Safety guarantees:
 * 1. Never touches `MainActivity` (which hosts share intents & targetActivity); only toggles aliases.
 * 2. Enables the target alias FIRST with [PackageManager.DONT_KILL_APP] before disabling any others,
 *    preventing zero-icon states if interrupted mid-switch.
 * 3. Performs an idempotent pre-check and exits immediately when the target alias is already the sole
 *    enabled launcher entry — eliminating redundant launcher refreshes and flicker.
 * 4. Exposes [reconcileLauncherAliases] for startup recovery so duplicate or missing launcher icons
 *    are automatically healed after process death, OS updates, or restore.
 */
class AndroidLauncherIconController(
    context: Context,
) {
    private val appContext: Context = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    private val syncLock = Any()

    private fun componentFor(variant: LauncherIconVariant): ComponentName =
        ComponentName(appContext.packageName, variant.aliasClassName)

    private fun isEffectivelyEnabled(variant: LauncherIconVariant): Boolean {
        val state = runCatching {
            packageManager.getComponentEnabledSetting(componentFor(variant))
        }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)

        return when (state) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
            else -> variant == LauncherIconVariant.DEFAULT
        }
    }

    fun getCurrentlyEnabledVariants(): List<LauncherIconVariant> =
        LauncherIconVariant.entries.filter { isEffectivelyEnabled(it) }

    /**
     * Startup integrity check: ensures strictly ONE launcher alias is enabled.
     * If 0 or >1 entries are enabled, repairs state safely using [preferredVariantKey] or DEFAULT.
     */
    fun reconcileLauncherAliases(preferredVariantKey: String? = null): LauncherIconVariant =
        synchronized(syncLock) {
            val enabled = getCurrentlyEnabledVariants()
            if (enabled.size == 1) {
                return@synchronized enabled.first()
            }
            val target = LauncherIconVariant.fromKey(preferredVariantKey)
                ?: enabled.firstOrNull()
                ?: LauncherIconVariant.DEFAULT
            applyTargetAlias(target)
            target
        }

    /**
     * Evaluates the desired icon from [input] and applies a component switch ONLY if needed.
     */
    fun sync(input: DynamicIconInput): IconSyncApplyResult =
        synchronized(syncLock) {
            val decision = DynamicIconResolver.resolve(input)
            val target = decision.targetVariant
            val currentlyEnabled = getCurrentlyEnabledVariants()

            // Already the sole enabled launcher alias: no-op to avoid launcher churn
            if (currentlyEnabled.size == 1 && currentlyEnabled.first() == target) {
                return@synchronized IconSyncApplyResult(
                    decision = decision,
                    appliedSwitch = false,
                    activeVariant = target,
                )
            }

            val error = applyTargetAlias(target)
            val verifiedActive = getCurrentlyEnabledVariants().firstOrNull() ?: target
            IconSyncApplyResult(
                decision = decision,
                appliedSwitch = error == null,
                activeVariant = verifiedActive,
                errorMessage = error,
            )
        }

    private fun applyTargetAlias(target: LauncherIconVariant): String? {
        return runCatching {
            // Step 1: Always enable target alias FIRST so there is never a window with 0 launcher icons.
            packageManager.setComponentEnabledSetting(
                componentFor(target),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )

            // Step 2: Disable all other launcher aliases to prevent duplicate icons in launcher/drawer.
            for (variant in LauncherIconVariant.entries) {
                if (variant == target) continue
                if (isEffectivelyEnabled(variant)) {
                    packageManager.setComponentEnabledSetting(
                        componentFor(variant),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            null
        }.getOrElse { throwable ->
            throwable.localizedMessage ?: "Launcher icon update could not be applied on this device"
        }
    }
}
