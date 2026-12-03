package com.example.domain.quickbubble

import androidx.compose.runtime.Immutable

/**
 * Available sections that can occupy the 4-slot vertical navigation rail inside ClipVault Quick Bubble.
 * Default rail configuration: PINNED, RECENT, FAVORITES, COLLECTIONS.
 * Users can reorder, toggle optional sections (LINKS, CODE, IMAGES), and pick any active section as default.
 */
enum class QuickBubbleSection(
    val key: String,
    val label: String,
    val shortDescription: String,
    val isDefaultEnabled: Boolean,
) {
    PINNED(
        key = "pinned",
        label = "Pinned",
        shortDescription = "Clips you pinned stay accessible regardless of age",
        isDefaultEnabled = true,
    ),
    RECENT(
        key = "recent",
        label = "Recent",
        shortDescription = "Newest clipboard history ordered most-recent first",
        isDefaultEnabled = true,
    ),
    FAVORITES(
        key = "favorites",
        label = "Favorites",
        shortDescription = "Starred clips kept separately for quick retrieval",
        isDefaultEnabled = true,
    ),
    COLLECTIONS(
        key = "collections",
        label = "Collections",
        shortDescription = "Browse folders and jump into organized clip groups",
        isDefaultEnabled = true,
    ),
    LINKS(
        key = "links",
        label = "Links",
        shortDescription = "URLs and web addresses saved to your vault",
        isDefaultEnabled = false,
    ),
    CODE(
        key = "code",
        label = "Code",
        shortDescription = "Code snippets, commands, JSON, and logs",
        isDefaultEnabled = false,
    ),
    IMAGES(
        key = "images",
        label = "Images",
        shortDescription = "Saved screenshots and visual clips",
        isDefaultEnabled = false,
    );

    companion object {
        val DEFAULT_ORDER: List<QuickBubbleSection> = entries.toList()
        val DEFAULT_ENABLED: Set<QuickBubbleSection> = entries.filter { it.isDefaultEnabled }.toSet()
        const val MAX_RAIL_SLOTS: Int = 4

        fun fromKey(key: String?): QuickBubbleSection? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

enum class QuickBubbleSize(
    val key: String,
    val label: String,
    val diameterDp: Int,
) {
    COMPACT("compact", "Compact (48 dp)", 48),
    STANDARD("standard", "Standard (56 dp)", 56),
    COMFORTABLE("comfortable", "Large (64 dp)", 64);

    companion object {
        fun fromKey(key: String?): QuickBubbleSize =
            entries.firstOrNull { it.key == key } ?: STANDARD
    }
}

enum class QuickBubblePanelSize(
    val key: String,
    val label: String,
    val widthDp: Int,
    val heightDp: Int,
) {
    COMPACT("compact", "Compact", 268, 282),
    STANDARD("standard", "Balanced", 286, 298),
    ROOMY("roomy", "Roomy", 308, 336);

    companion object {
        fun fromKey(key: String?): QuickBubblePanelSize =
            entries.firstOrNull { it.key == key } ?: STANDARD
    }
}

enum class QuickBubbleAnimationIntensity(
    val key: String,
    val label: String,
    val description: String,
) {
    EXPRESSIVE("expressive", "Expressive", "Lively spring morphing & tactile rebound"),
    BALANCED("balanced", "Balanced", "Smooth critically-damped M3 transitions"),
    MINIMAL("minimal", "Minimal", "Instant, restrained motion for focus or battery");

    companion object {
        fun fromKey(key: String?): QuickBubbleAnimationIntensity =
            entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

enum class QuickBubbleStartBehavior(
    val key: String,
    val label: String,
    val description: String,
) {
    MANUAL_ONLY("manual", "Manual toggle", "Start only when you turn Quick Bubble on"),
    ON_APP_LAUNCH("app_launch", "When ClipVault opens", "Restore floating bubble whenever ClipVault launches"),
    ON_DEVICE_BOOT("device_boot", "After device restart", "Restore Quick Bubble automatically after reboot");

    companion object {
        fun fromKey(key: String?): QuickBubbleStartBehavior =
            entries.firstOrNull { it.key == key } ?: ON_APP_LAUNCH
    }
}

enum class QuickBubbleEdge(val key: String, val label: String) {
    LEFT("left", "Left edge"),
    RIGHT("right", "Right edge");

    companion object {
        fun fromKey(key: String?): QuickBubbleEdge =
            entries.firstOrNull { it.key == key } ?: RIGHT
    }
}

/**
 * Explicit persistent lifecycle state for ClipVault Quick Bubble:
 * - [ACTIVE]: feature enabled and floating bubble displayed when allowed.
 * - [TEMPORARILY_DISMISSED]: dismissed by user via bottom-center X target; auto-resumes when ClipVault opens.
 * - [DISABLED]: explicitly turned off in Settings or notification "Turn Off"; never auto-resumed on app launch.
 */
enum class QuickBubbleState(val key: String) {
    ACTIVE("ACTIVE"),
    TEMPORARILY_DISMISSED("TEMPORARILY_DISMISSED"),
    DISABLED("DISABLED");

    companion object {
        fun fromKey(key: String?): QuickBubbleState? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

/**
 * Pure-Kotlin state transition and launch-reconciliation rules for Quick Bubble lifecycle.
 */
object QuickBubbleLifecycleStateMachine {
    fun onDragDismissed(current: QuickBubbleState): QuickBubbleState =
        if (current == QuickBubbleState.ACTIVE) QuickBubbleState.TEMPORARILY_DISMISSED else current

    fun onAppOpened(current: QuickBubbleState): QuickBubbleState =
        if (current == QuickBubbleState.TEMPORARILY_DISMISSED) QuickBubbleState.ACTIVE else current

    fun onManualEnable(): QuickBubbleState = QuickBubbleState.ACTIVE

    fun onManualDisable(): QuickBubbleState = QuickBubbleState.DISABLED

    fun shouldStartOverlayOnAppOpen(
        state: QuickBubbleState,
        hasOverlayPermission: Boolean,
        startBehavior: QuickBubbleStartBehavior,
        justResumedFromDismissal: Boolean,
    ): Boolean {
        if (!hasOverlayPermission) return false
        if (state != QuickBubbleState.ACTIVE) return false
        if (justResumedFromDismissal) return true
        return startBehavior != QuickBubbleStartBehavior.MANUAL_ONLY
    }
}

/**
 * Explicit overlay window expansion lifecycle phase, replacing split expanded/window-layout booleans.
 *
 * - [COLLAPSED]: Compact edge-docked handle window.
 * - [EXPANDING]: Expanded workspace window animating open from bubble origin.
 * - [EXPANDED]: Workspace fully open and interactive.
 * - [COLLAPSING]: Workspace folding back into bubble origin; WindowManager keeps expanded bounds
 *   until the collapse spring settles or an explicit interruption shrinks/re-expands immediately.
 */
enum class QuickBubbleExpansionPhase {
    COLLAPSED,
    EXPANDING,
    EXPANDED,
    COLLAPSING;

    val isExpandedTarget: Boolean
        get() = this == EXPANDING || this == EXPANDED

    val usesExpandedWindow: Boolean
        get() = this != COLLAPSED
}

/**
 * Pure-Kotlin state machine coordinating Quick Bubble expand/collapse animation phases
 * and mid-collapse touch interruption semantics.
 */
object QuickBubbleExpansionStateMachine {
    fun requestExpand(current: QuickBubbleExpansionPhase): QuickBubbleExpansionPhase =
        if (current == QuickBubbleExpansionPhase.EXPANDED) {
            QuickBubbleExpansionPhase.EXPANDED
        } else {
            QuickBubbleExpansionPhase.EXPANDING
        }

    fun onExpandSettled(current: QuickBubbleExpansionPhase): QuickBubbleExpansionPhase =
        if (current == QuickBubbleExpansionPhase.EXPANDING) {
            QuickBubbleExpansionPhase.EXPANDED
        } else {
            current
        }

    fun requestCollapse(
        current: QuickBubbleExpansionPhase,
        immediate: Boolean,
    ): QuickBubbleExpansionPhase = when {
        current == QuickBubbleExpansionPhase.COLLAPSED -> QuickBubbleExpansionPhase.COLLAPSED
        immediate -> QuickBubbleExpansionPhase.COLLAPSED
        else -> QuickBubbleExpansionPhase.COLLAPSING
    }

    fun onCollapseSettled(current: QuickBubbleExpansionPhase): QuickBubbleExpansionPhase =
        if (current == QuickBubbleExpansionPhase.COLLAPSING) {
            QuickBubbleExpansionPhase.COLLAPSED
        } else {
            current
        }

    /**
     * Handles an `ACTION_DOWN` arriving inside the still-expanded overlay window during [QuickBubbleExpansionPhase.COLLAPSING].
     * - Tapping the collapsed handle target cleanly reverses into [QuickBubbleExpansionPhase.EXPANDING].
     * - Tapping empty workspace area outside the handle shrinks immediately to [QuickBubbleExpansionPhase.COLLAPSED]
     *   so the stray touch is never forwarded as a collapsed bubble tap or drag.
     */
    fun onTouchDownDuringCollapse(
        current: QuickBubbleExpansionPhase,
        hitCollapsedHandle: Boolean,
    ): QuickBubbleExpansionPhase {
        if (current != QuickBubbleExpansionPhase.COLLAPSING) return current
        return if (hitCollapsedHandle) {
            QuickBubbleExpansionPhase.EXPANDING
        } else {
            QuickBubbleExpansionPhase.COLLAPSED
        }
    }

    fun forceCollapsed(): QuickBubbleExpansionPhase = QuickBubbleExpansionPhase.COLLAPSED
}

@Immutable
data class QuickBubblePreferences(
    // General
    val enabled: Boolean = false,
    val startBehavior: QuickBubbleStartBehavior = QuickBubbleStartBehavior.ON_APP_LAUNCH,
    val defaultSection: QuickBubbleSection = QuickBubbleSection.PINNED,
    val temporarilyPaused: Boolean = false,
    val bubbleState: QuickBubbleState = if (enabled) QuickBubbleState.ACTIVE else QuickBubbleState.DISABLED,

    // Navigation customization (persisted order & enabled set)
    val sectionOrder: List<QuickBubbleSection> = QuickBubbleSection.DEFAULT_ORDER,
    val enabledSections: Set<QuickBubbleSection> = QuickBubbleSection.DEFAULT_ENABLED,

    // Appearance
    val bubbleSize: QuickBubbleSize = QuickBubbleSize.STANDARD,
    val panelSize: QuickBubblePanelSize = QuickBubblePanelSize.STANDARD,
    val panelOpacity: Float = 0.98f,
    val animationIntensity: QuickBubbleAnimationIntensity = QuickBubbleAnimationIntensity.BALANCED,
    val showTimestamps: Boolean = true,

    // Position
    val rememberPosition: Boolean = true,
    val dockedEdge: QuickBubbleEdge = QuickBubbleEdge.RIGHT,
    val verticalFraction: Float = 0.68f,

    // Behavior
    val longPressDurationMs: Long = 450L,
    val hapticsEnabled: Boolean = true,
    val autoHideAfterCopy: Boolean = false,
    val autoHideIdleSeconds: Int = 0, // 0 = disabled; 15 / 30 / 60 = subtle edge tuck when idle
    val hideWhileInClipVault: Boolean = true,
) {
    /**
     * True unless the user explicitly disabled Quick Bubble.
     */
    val isFeatureEnabled: Boolean
        get() = bubbleState != QuickBubbleState.DISABLED

    /**
     * Ordered active rail sections (max 4), guaranteed non-empty.
     */
    val activeRailSections: List<QuickBubbleSection>
        get() = QuickBubbleSectionLogic.normalizeRailSections(sectionOrder, enabledSections)

    /**
     * Effective startup section, guaranteed to belong to [activeRailSections].
     */
    val effectiveDefaultSection: QuickBubbleSection
        get() = QuickBubbleSectionLogic.resolveDefaultSection(defaultSection, activeRailSections)
}

@Immutable
sealed interface BubbleCaptureFeedback {
    val timestampMillis: Long

    data object Idle : BubbleCaptureFeedback {
        override val timestampMillis: Long = 0L
    }

    data class Capturing(override val timestampMillis: Long = System.currentTimeMillis()) : BubbleCaptureFeedback
    data class Saved(
        val label: String = "Saved to ClipVault",
        override val timestampMillis: Long = System.currentTimeMillis(),
    ) : BubbleCaptureFeedback

    data class UpdatedDuplicate(
        val label: String = "Updated in Vault",
        override val timestampMillis: Long = System.currentTimeMillis(),
    ) : BubbleCaptureFeedback

    data class AlreadySaved(
        val label: String = "Already in Vault",
        override val timestampMillis: Long = System.currentTimeMillis(),
    ) : BubbleCaptureFeedback

    data class SensitiveNotice(
        val label: String,
        val blocked: Boolean,
        override val timestampMillis: Long = System.currentTimeMillis(),
    ) : BubbleCaptureFeedback

    data class Empty(
        val label: String = "Clipboard empty",
        override val timestampMillis: Long = System.currentTimeMillis(),
    ) : BubbleCaptureFeedback

    data class Error(
        val label: String,
        override val timestampMillis: Long = System.currentTimeMillis(),
    ) : BubbleCaptureFeedback
}
