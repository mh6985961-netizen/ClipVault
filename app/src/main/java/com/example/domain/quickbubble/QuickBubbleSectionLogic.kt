package com.example.domain.quickbubble

import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType

/**
 * Pure-Kotlin navigation section ordering, customization, and per-section clip filtering rules
 * for ClipVault Quick Bubble.
 */
object QuickBubbleSectionLogic {

    /**
     * Normalizes a persisted section ordering list so every [QuickBubbleSection] appears exactly once,
     * preserving the user's saved sequence and appending any newly introduced sections at the end.
     */
    fun normalizeFullOrder(savedOrder: List<QuickBubbleSection>): List<QuickBubbleSection> {
        val seen = LinkedHashSet<QuickBubbleSection>()
        for (section in savedOrder) {
            seen.add(section)
        }
        for (section in QuickBubbleSection.entries) {
            seen.add(section)
        }
        return seen.toList()
    }

    /**
     * Computes the active navigation rail sections (1 to 4 slots) honoring user order & enabled flags.
     * Always guarantees at least one section remains active.
     */
    fun normalizeRailSections(
        savedOrder: List<QuickBubbleSection>,
        enabledSections: Set<QuickBubbleSection>,
    ): List<QuickBubbleSection> {
        val ordered = normalizeFullOrder(savedOrder)
        val filtered = ordered
            .filter { it in enabledSections }
            .take(QuickBubbleSection.MAX_RAIL_SLOTS)
        return filtered.ifEmpty {
            listOf(QuickBubbleSection.PINNED, QuickBubbleSection.RECENT)
        }
    }

    fun resolveDefaultSection(
        preferred: QuickBubbleSection,
        activeRail: List<QuickBubbleSection>,
    ): QuickBubbleSection = if (preferred in activeRail) {
        preferred
    } else {
        activeRail.firstOrNull() ?: QuickBubbleSection.PINNED
    }

    /**
     * Moves a section from [fromIndex] to [toIndex] inside a normalized order list.
     */
    fun reorderSection(
        currentOrder: List<QuickBubbleSection>,
        fromIndex: Int,
        toIndex: Int,
    ): List<QuickBubbleSection> {
        val normalized = normalizeFullOrder(currentOrder).toMutableList()
        if (fromIndex !in normalized.indices || toIndex !in normalized.indices || fromIndex == toIndex) {
            return normalized
        }
        val moved = normalized.removeAt(fromIndex)
        normalized.add(toIndex, moved)
        return normalized
    }

    /**
     * Toggles whether [section] is enabled on the compact rail.
     * Enforces:
     * - Minimum 1 active section (cannot disable the last remaining shortcut).
     * - Maximum [QuickBubbleSection.MAX_RAIL_SLOTS] (4) active shortcuts on the compact rail.
     */
    fun toggleSectionEnabled(
        currentEnabled: Set<QuickBubbleSection>,
        section: QuickBubbleSection,
        enable: Boolean,
    ): Set<QuickBubbleSection> {
        val next = currentEnabled.toMutableSet()
        if (enable) {
            if (next.size < QuickBubbleSection.MAX_RAIL_SLOTS) {
                next.add(section)
            }
        } else {
            if (next.size > 1) {
                next.remove(section)
            }
        }
        return next
    }

    /**
     * Produces the deduplicated, properly ordered clip list for any Quick Bubble section.
     *
     * Guaranteed data semantics:
     * - PINNED: pinned clips kept regardless of original creation date (newest pinned/updated first).
     * - RECENT: strictly newest-first ordering by `updatedAt` descending.
     * - FAVORITES: favorited clips independently accessible (newest updated first).
     * - COLLECTIONS: clips inside [selectedCollectionId] when drilled into a folder.
     * - LINKS / CODE / IMAGES: clips matching the corresponding [ClipType], newest first.
     * - Never displays the same clip ID twice within one section.
     * - Compact search matches content, title, collection name, or clip type label.
     */
    fun filterClipsForSection(
        section: QuickBubbleSection,
        recentClips: List<ClipItem>,
        pinnedClips: List<ClipItem>,
        favoriteClips: List<ClipItem>,
        selectedCollectionId: Long?,
        searchQuery: String,
    ): List<ClipItem> {
        val query = searchQuery.trim().lowercase()

        // When search is active inside the workspace, search across the union of loaded vault clips
        // (scoped to the active collection if the user drilled into one) so search feels instant & complete.
        val baseList: List<ClipItem> = if (query.isNotEmpty()) {
            val merged = LinkedHashMap<Long, ClipItem>()
            for (clip in pinnedClips) merged[clip.id] = clip
            for (clip in recentClips) merged[clip.id] = clip
            for (clip in favoriteClips) merged[clip.id] = clip
            merged.values
                .filter { clip ->
                    (selectedCollectionId == null || clip.collectionId == selectedCollectionId) &&
                        matchesQuery(clip, query)
                }
                .sortedByDescending { it.updatedAt }
        } else {
            when (section) {
                QuickBubbleSection.PINNED -> pinnedClips
                    .filter { it.isPinned }
                    .sortedByDescending { it.updatedAt }

                QuickBubbleSection.RECENT -> recentClips
                    .sortedByDescending { it.updatedAt }

                QuickBubbleSection.FAVORITES -> favoriteClips
                    .filter { it.isFavorite }
                    .sortedByDescending { it.updatedAt }

                QuickBubbleSection.COLLECTIONS -> {
                    if (selectedCollectionId == null) {
                        emptyList()
                    } else {
                        recentClips
                            .filter { it.collectionId == selectedCollectionId }
                            .sortedWith(
                                compareByDescending<ClipItem> { it.isPinned }
                                    .thenByDescending { it.updatedAt },
                            )
                    }
                }

                QuickBubbleSection.LINKS -> recentClips
                    .filter { it.type == ClipType.LINK }
                    .sortedByDescending { it.updatedAt }

                QuickBubbleSection.CODE -> recentClips
                    .filter { it.type == ClipType.CODE }
                    .sortedByDescending { it.updatedAt }

                QuickBubbleSection.IMAGES -> recentClips
                    .filter { it.type == ClipType.IMAGE }
                    .sortedByDescending { it.updatedAt }
            }
        }

        // Strict ID deduplication guarantee
        return baseList.distinctBy { it.id }
    }

    private fun matchesQuery(clip: ClipItem, lowerQuery: String): Boolean {
        if (lowerQuery.isEmpty()) return true
        return clip.content.lowercase().contains(lowerQuery) ||
            clip.title.lowercase().contains(lowerQuery) ||
            clip.collectionName.orEmpty().lowercase().contains(lowerQuery) ||
            clip.type.label.lowercase().contains(lowerQuery)
    }
}
