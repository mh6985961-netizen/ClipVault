package com.example.ui.state

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.data.preferences.UserPreferences
import com.example.domain.model.AutoDeletePolicy
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipDateFilter
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.ClipType
import com.example.domain.model.DuplicatePolicy
import com.example.domain.model.PendingSensitiveClip
import com.example.domain.model.QuickFilter
import com.example.domain.model.SensitivePolicy
import com.example.domain.model.VaultStorageStats
import com.example.domain.tools.AutoRoutingRule
import com.example.domain.tools.ClipRevisionSnapshot
import com.example.domain.tools.SmartTag
import com.example.domain.tools.SnippetTemplate
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ClipCardDensity
import com.example.ui.theme.ColorSource
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.VaultSurfaceStyle

@Immutable
data class PendingSharedCapture(
    val title: String,
    val content: String,
    val detectedType: ClipType,
    val suggestedCollectionId: Long?,
    val matchedRuleName: String?,
    val suggestedTagIds: List<String>,
    val autoPin: Boolean = false,
    val autoFavorite: Boolean = false,
)

// Intentionally NOT annotated @Immutable: holds large lazy-layout collections (clips, maps, revisions).
// Under Strong Skipping Mode, omitting @Immutable lets Compose compare by O(1) === reference equality
// instead of traversing O(N) deep structural .equals() on every recomposition pass.
data class ClipVaultUiState(
    val isLoading: Boolean = true,
    val clips: List<ClipItem> = emptyList(),
    val pinnedClips: List<ClipItem> = emptyList(),
    val favoriteClips: List<ClipItem> = emptyList(),
    val collections: List<ClipCollection> = emptyList(),
    val storageStats: VaultStorageStats = VaultStorageStats(),
    val preferences: UserPreferences = UserPreferences(),
    val searchQuery: String = "",
    val quickFilter: QuickFilter = QuickFilter.ALL,
    val dateFilter: ClipDateFilter = ClipDateFilter.ALL_TIME,
    val sortOrder: ClipSortOrder = ClipSortOrder.NEWEST,
    val activeCollectionFilterId: Long? = null,
    val activeTagFilterId: String? = null,
    val selectedClipIds: Set<Long> = emptySet(),
    val pendingSensitiveClip: PendingSensitiveClip? = null,
    val pendingSharedCapture: PendingSharedCapture? = null,
    val isLocked: Boolean = false,
    val isMonitoringForeground: Boolean = false,
    val templates: List<SnippetTemplate> = emptyList(),
    val routingRules: List<AutoRoutingRule> = emptyList(),
    val smartTags: List<SmartTag> = emptyList(),
    val smartTagsById: Map<String, SmartTag> = if (smartTags.isEmpty()) emptyMap() else smartTags.associateBy { it.id },
    val clipTagMap: Map<Long, List<String>> = emptyMap(),
    val clipRevisionsMap: Map<Long, List<ClipRevisionSnapshot>> = emptyMap(),
) {
    val isMultiSelectActive: Boolean get() = selectedClipIds.isNotEmpty()
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            quickFilter != QuickFilter.ALL ||
            dateFilter != ClipDateFilter.ALL_TIME ||
            activeCollectionFilterId != null ||
            activeTagFilterId != null

    fun tagsForClip(clipId: Long): List<SmartTag> {
        val ids = clipTagMap[clipId].orEmpty()
        if (ids.isEmpty() || smartTagsById.isEmpty()) return emptyList()
        return ids.mapNotNull { smartTagsById[it] }
    }

    fun revisionsForClip(clipId: Long): List<ClipRevisionSnapshot> =
        clipRevisionsMap[clipId].orEmpty()
}

sealed interface ClipVaultEffect {
    data class ShowSnackbar(val message: String) : ClipVaultEffect
    data class ShareContent(val title: String, val text: String) : ClipVaultEffect
    data class OpenInTools(val text: String) : ClipVaultEffect
}

sealed interface ClipVaultEvent {
    // Search & Filtering
    data class UpdateSearchQuery(val query: String) : ClipVaultEvent
    data class SelectQuickFilter(val filter: QuickFilter) : ClipVaultEvent
    data class SelectDateFilter(val filter: ClipDateFilter) : ClipVaultEvent
    data class SelectSortOrder(val sortOrder: ClipSortOrder) : ClipVaultEvent
    data class SelectCollectionFilter(val collectionId: Long?) : ClipVaultEvent
    data class SelectTagFilter(val tagId: String?) : ClipVaultEvent
    data object ClearAllFilters : ClipVaultEvent

    // Clipboard Capture & CRUD
    data class CaptureClipboard(val isManual: Boolean) : ClipVaultEvent
    data class CreateManualClip(
        val title: String,
        val content: String,
        val type: ClipType,
        val collectionId: Long?,
        val isPinned: Boolean,
        val isFavorite: Boolean,
        val tagIds: List<String> = emptyList(),
    ) : ClipVaultEvent
    data class CreateImageClip(val uri: Uri, val title: String = "Image Clip") : ClipVaultEvent
    data class UpdateClip(
        val clipId: Long,
        val title: String,
        val content: String,
        val type: ClipType,
        val collectionId: Long?,
        val isPinned: Boolean,
        val isFavorite: Boolean,
        val tagIds: List<String>? = null,
    ) : ClipVaultEvent
    data class CopyClip(val clip: ClipItem) : ClipVaultEvent
    data class CopyRawText(val label: String, val text: String) : ClipVaultEvent
    data class TogglePin(val clip: ClipItem) : ClipVaultEvent
    data class ToggleFavorite(val clip: ClipItem) : ClipVaultEvent
    data class DeleteClip(val clipId: Long) : ClipVaultEvent
    data class ShareClip(val clip: ClipItem) : ClipVaultEvent
    data class SendClipToTools(val clip: ClipItem) : ClipVaultEvent
    data class MoveClipToCollection(val clipId: Long, val collectionId: Long?) : ClipVaultEvent

    // Multi-Select
    data class ToggleClipSelection(val clipId: Long) : ClipVaultEvent
    data object SelectAllVisible : ClipVaultEvent
    data object ClearSelection : ClipVaultEvent
    data object DeleteSelectedClips : ClipVaultEvent
    data class MoveSelectedToCollection(val collectionId: Long?) : ClipVaultEvent

    // Sensitive Content Confirmation
    data object ConfirmPendingSensitive : ClipVaultEvent
    data object DismissPendingSensitive : ClipVaultEvent

    // Collections CRUD
    data class CreateCollection(val name: String, val iconKey: String, val colorArgb: Long) : ClipVaultEvent
    data class UpdateCollection(val id: Long, val name: String, val iconKey: String, val colorArgb: Long) : ClipVaultEvent
    data class DeleteCollection(val id: Long) : ClipVaultEvent

    // Preferences
    data class SetAutoCapture(val enabled: Boolean) : ClipVaultEvent
    data class SetDuplicatePolicy(val policy: DuplicatePolicy) : ClipVaultEvent
    data class SetMaxHistoryItems(val limit: Int) : ClipVaultEvent
    data class SetDefaultSortOrder(val sortOrder: ClipSortOrder) : ClipVaultEvent
    data class SetDefaultCollection(val collectionId: Long?) : ClipVaultEvent
    data class SetThemeMode(val mode: ThemeMode) : ClipVaultEvent
    data class SetColorSource(val source: ColorSource) : ClipVaultEvent
    data class SetAccentPalette(val palette: AccentPalette) : ClipVaultEvent
    data class SetCustomSeedHue(val hue: Float?) : ClipVaultEvent
    data class SetDynamicColor(val enabled: Boolean) : ClipVaultEvent
    data class SetAdaptiveIconSync(val enabled: Boolean) : ClipVaultEvent
    data class SyncLauncherIcon(val isSystemDark: Boolean) : ClipVaultEvent
    data class SetReducedMotion(val enabled: Boolean) : ClipVaultEvent
    data class SetSurfaceStyle(val style: VaultSurfaceStyle) : ClipVaultEvent
    data class SetCardDensity(val density: ClipCardDensity) : ClipVaultEvent
    data class SetAppLockEnabled(val enabled: Boolean) : ClipVaultEvent
    data class SetSensitivePolicy(val policy: SensitivePolicy) : ClipVaultEvent
    data class SetAutoDeletePolicy(val policy: AutoDeletePolicy) : ClipVaultEvent
    data class SetMaskSensitivePreviews(val mask: Boolean) : ClipVaultEvent
    data object CompleteOnboarding : ClipVaultEvent
    data object ReplayOnboarding : ClipVaultEvent

    // Maintenance & Lock
    data class ClearHistory(val includePinned: Boolean) : ClipVaultEvent
    data object UnlockVault : ClipVaultEvent
    data object LockVaultIfEnabled : ClipVaultEvent

    // Power-User Snippet Templates & Smart Auto-Routing Rules
    data class UpsertTemplate(
        val id: String?,
        val title: String,
        val category: String,
        val body: String,
    ) : ClipVaultEvent
    data class UseTemplate(
        val templateId: String,
        val title: String,
        val renderedText: String,
        val saveToVault: Boolean,
    ) : ClipVaultEvent
    data class DeleteTemplate(val id: String) : ClipVaultEvent

    data class UpsertRoutingRule(
        val id: String?,
        val name: String,
        val matchKindKey: String,
        val pattern: String,
        val targetCollectionId: Long?,
        val autoPin: Boolean,
        val autoFavorite: Boolean,
        val enabled: Boolean = true,
    ) : ClipVaultEvent
    data class ToggleRoutingRule(val id: String, val enabled: Boolean) : ClipVaultEvent
    data class DeleteRoutingRule(val id: String) : ClipVaultEvent

    // Part 10: System Share Target, Clip Revision History & Custom Smart Tags
    data class ReceiveExternalShare(val subject: String?, val sharedText: String) : ClipVaultEvent
    data class ConfirmSharedCapture(
        val title: String,
        val content: String,
        val type: ClipType,
        val collectionId: Long?,
        val isPinned: Boolean,
        val isFavorite: Boolean,
        val tagIds: List<String>,
        val copyToClipboard: Boolean,
    ) : ClipVaultEvent
    data object DismissSharedCapture : ClipVaultEvent

    data class UpsertSmartTag(val id: String?, val name: String, val colorArgb: Long) : ClipVaultEvent
    data class DeleteSmartTag(val tagId: String) : ClipVaultEvent
    data class ToggleTagOnClip(val clipId: Long, val tagId: String) : ClipVaultEvent
    data class SetClipTags(val clipId: Long, val tagIds: List<String>) : ClipVaultEvent

    data class RestoreClipRevision(val clipId: Long, val revision: ClipRevisionSnapshot) : ClipVaultEvent
    data class DeleteClipRevision(val revisionId: String) : ClipVaultEvent
}
