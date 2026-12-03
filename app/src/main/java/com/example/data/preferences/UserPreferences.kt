package com.example.data.preferences

import androidx.compose.runtime.Immutable
import com.example.domain.model.AutoDeletePolicy
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.DuplicatePolicy
import com.example.domain.model.SensitivePolicy
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ClipCardDensity
import com.example.ui.theme.ColorSource
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.VaultSurfaceStyle

@Immutable
data class UserPreferences(
    // General
    val autoCaptureEnabled: Boolean = true,
    val duplicatePolicy: DuplicatePolicy = DuplicatePolicy.UPDATE_TIMESTAMP,
    val maxHistoryItems: Int = 500,
    val defaultSortOrder: ClipSortOrder = ClipSortOrder.NEWEST,
    val defaultCollectionId: Long? = null,

    // Appearance, Color Engine & Adaptive Branding
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorSource: ColorSource = ColorSource.DEFAULT_THEME,
    val accentPalette: AccentPalette = AccentPalette.ARCHIVAL_TEAL,
    val customSeedHue: Float? = null,
    val dynamicColorEnabled: Boolean = false,
    val adaptiveIconSyncEnabled: Boolean = true,
    val lastSyncedIconVariantKey: String? = null,
    val reducedMotionEnabled: Boolean = false,
    val surfaceStyle: VaultSurfaceStyle = VaultSurfaceStyle.EDITORIAL_PAPER,
    val cardDensity: ClipCardDensity = ClipCardDensity.BALANCED,

    // Privacy & Security
    val appLockEnabled: Boolean = false,
    val sensitivePolicy: SensitivePolicy = SensitivePolicy.PROMPT_BEFORE_SAVE,
    val autoDeletePolicy: AutoDeletePolicy = AutoDeletePolicy.NEVER,
    val maskSensitivePreviews: Boolean = true,

    // Onboarding
    val hasCompletedOnboarding: Boolean = false,
)
