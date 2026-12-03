package com.example

import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import com.example.data.backup.VaultBackupManager
import com.example.data.local.ClipDao
import com.example.data.local.ClipEntity
import com.example.data.local.ClipIdImageRow
import com.example.data.local.ClipVaultDatabase
import com.example.data.local.ClipWithCollectionRow
import com.example.data.local.CollectionDao
import com.example.data.local.CollectionEntity
import com.example.data.local.CollectionWithCountRow
import com.example.data.local.VaultStatsRow
import com.example.data.preferences.PowerToolsRepository
import com.example.data.quickbubble.QuickBubblePreferencesRepository
import com.example.data.repository.ClipRepository
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.quickbubble.OverlayWindowRect
import com.example.domain.quickbubble.QuickBubbleAnimationIntensity
import com.example.domain.quickbubble.QuickBubbleEdge
import com.example.domain.quickbubble.QuickBubbleExpansionPhase
import com.example.domain.quickbubble.QuickBubbleExpansionStateMachine
import com.example.domain.quickbubble.QuickBubbleGeometryEngine
import com.example.domain.quickbubble.QuickBubblePanelSize
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.domain.quickbubble.QuickBubbleSection
import com.example.domain.quickbubble.QuickBubbleSize
import com.example.domain.quickbubble.QuickBubbleState
import com.example.domain.quickbubble.WindowLayoutCoalescer
import com.example.domain.tools.SmartTag
import com.example.ui.state.ClipVaultUiState
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests validating ClipVault native Android performance optimizations:
 * - Precomputed smartTagsById lookup in ClipVaultUiState
 * - Key-scoped distinctUntilChanged isolation in PowerToolsRepository
 * - Single-query VaultStatsRow aggregation in ClipRepository
 * - Non-destructive Room MIGRATION_1_2 registration
 * - VSYNC Choreographer WindowLayoutCoalescer IPC reduction
 * - QuickBubbleExpansionStateMachine & handle hit-testing
 * - Synchronous QuickBubblePreferences startup snapshot parity
 * - Zero-reflection KSP Moshi backup serialization/deserialization
 * - SharingStarted.WhileSubscribed(5_000L) upstream cancellation semantics
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PerformanceOptimizationTest {

    @Test
    fun `uiState tagsForClip resolves across 1000 clips using precomputed lookup`() {
        val tags = (1..50).map { i ->
            SmartTag(id = "tag_$i", name = "Tag$i", colorArgb = 0xFF006A6A)
        }
        val tagMap = (1L..1000L).associateWith { id ->
            listOf("tag_${((id % 50) + 1)}", "tag_${(((id + 7) % 50) + 1)}")
        }
        val state = ClipVaultUiState(
            smartTags = tags,
            clipTagMap = tagMap,
        )

        var resolvedTotal = 0
        for (clipId in 1L..1000L) {
            val resolved = state.tagsForClip(clipId)
            assertEquals(2, resolved.size)
            resolvedTotal += resolved.size
        }
        assertEquals(2000, resolvedTotal)
        assertTrue(state.tagsForClip(9999L).isEmpty())
    }

    @Test
    fun `powerToolsRepository ignores unrelated preference writes without re-emitting`() = runTest {
        val fakeStore = InMemoryPreferencesDataStore()
        val repo = PowerToolsRepository(
            dataStore = fakeStore,
            parseDispatcher = StandardTestDispatcher(testScheduler),
        )
        val unrelatedKey = booleanPreferencesKey("dark_mode_toggle")

        val templateEmissions = AtomicInteger(0)
        val job = launch {
            repo.templates.collect {
                templateEmissions.incrementAndGet()
            }
        }
        advanceUntilIdle()
        val baseline = templateEmissions.get()
        assertTrue(baseline >= 1)

        // Mutate an unrelated preference key twice — templates Flow must not re-parse or re-emit
        fakeStore.updateData { prefs ->
            prefs.toMutablePreferences().apply { this[unrelatedKey] = true }
        }
        fakeStore.updateData { prefs ->
            prefs.toMutablePreferences().apply { this[unrelatedKey] = false }
        }
        advanceUntilIdle()
        assertEquals(baseline, templateEmissions.get())

        // Mutate templates — should emit cleanly
        repo.upsertTemplate(null, "Standup Note", "Work", "Yesterday / Today / Blockers")
        advanceUntilIdle()
        assertEquals(baseline + 1, templateEmissions.get())
        job.cancel()
    }

    @Test
    fun `clipRepository aggregates storage stats in a single VaultStatsRow pass`() = runTest {
        val colDao = StubCollectionDao()
        val clipDao = StubClipDao()
        val repo = ClipRepository(clipDao, colDao)

        repo.saveClip("Alpha pinned", ClipType.TEXT, title = "A", isPinned = true, isFavorite = false)
        repo.saveClip("Beta pinned & fav", ClipType.LINK, title = "B", isPinned = true, isFavorite = true)
        repo.saveClip("Gamma normal", ClipType.CODE, title = "C", isPinned = false, isFavorite = false)

        val stats = repo.observeStorageStats().first()
        assertEquals(3, stats.totalClips)
        assertEquals(2, stats.pinnedClips)
        assertEquals(1, stats.favoriteClips)
        assertEquals(0, stats.totalCollections)
        assertTrue(stats.estimatedBytes > 300L)
    }

    @Test
    fun `room database registers non-destructive migration 1 to 2`() {
        assertEquals(1, ClipVaultDatabase.ALL_MIGRATIONS.size)
        val m = ClipVaultDatabase.ALL_MIGRATIONS.first()
        assertEquals(1, m.startVersion)
        assertEquals(2, m.endVersion)
    }

    @Test
    fun `clipVaultUiState copy preserves unchanged collection references for O(1) Strong Skipping comparison`() {
        val sampleClips = listOf(
            ClipItem(
                id = 1L,
                content = "https://developer.android.com/develop/ui/compose/performance",
                type = ClipType.LINK,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        val sampleTags = listOf(SmartTag(id = "t1", name = "Perf", colorArgb = 0xFF006A6A))
        val sampleTagMap = mapOf(1L to listOf("t1"))
        val initial = ClipVaultUiState(
            clips = sampleClips,
            smartTags = sampleTags,
            clipTagMap = sampleTagMap,
            isLoading = true,
        )

        val updated = initial.copy(isLoading = false, searchQuery = "compose")

        assertSame(initial.clips, updated.clips)
        assertSame(initial.smartTags, updated.smartTags)
        assertSame(initial.smartTagsById, updated.smartTagsById)
        assertSame(initial.clipTagMap, updated.clipTagMap)
        assertSame(initial.collections, updated.collections)
        assertEquals(listOf(sampleTags.first()), updated.tagsForClip(1L))
    }

    @Test
    fun `windowLayoutCoalescer collapses 10 rapid touch samples into 1 VSYNC commit and handles flush and reset`() {
        var scheduleCalls = 0
        var cancelCalls = 0
        val commits = mutableListOf<Pair<Int, Int>>()

        val coalescer = WindowLayoutCoalescer(
            scheduleFrameCallback = { scheduleCalls++ },
            cancelFrameCallback = { cancelCalls++ },
            commitPosition = { x, y -> commits += (x to y) },
        )

        // 10 high-frequency 240Hz ACTION_MOVE samples in one VSYNC interval
        for (i in 1..10) {
            coalescer.enqueue(i * 12, i * 24)
        }
        assertTrue(coalescer.isPending)
        assertEquals(1, scheduleCalls)
        assertEquals(0, commits.size)

        // Single VSYNC tick commits only the latest coordinates (90% IPC reduction)
        coalescer.onFrameTick()
        assertFalse(coalescer.isPending)
        assertEquals(listOf(120 to 240), commits)

        // Extra stale tick is a no-op
        coalescer.onFrameTick()
        assertEquals(1, commits.size)

        // flushNow commits immediately and cancels queued frame callback
        coalescer.enqueue(300, 500)
        coalescer.enqueue(320, 540)
        assertEquals(2, scheduleCalls)
        coalescer.flushNow()
        assertEquals(1, cancelCalls)
        assertFalse(coalescer.isPending)
        assertEquals(listOf(120 to 240, 320 to 540), commits)

        // reset discards pending coordinates and cancels queued frame callback without committing
        coalescer.enqueue(999, 999)
        assertEquals(3, scheduleCalls)
        coalescer.reset()
        assertEquals(2, cancelCalls)
        assertFalse(coalescer.isPending)
        coalescer.onFrameTick()
        assertEquals(2, commits.size)
    }

    @Test
    fun `quickBubbleExpansionStateMachine and handle hit test coordinate expand collapse and interruption`() {
        var phase = QuickBubbleExpansionPhase.COLLAPSED
        assertFalse(phase.isExpandedTarget)
        assertFalse(phase.usesExpandedWindow)

        phase = QuickBubbleExpansionStateMachine.requestExpand(phase)
        assertEquals(QuickBubbleExpansionPhase.EXPANDING, phase)
        assertTrue(phase.isExpandedTarget)
        assertTrue(phase.usesExpandedWindow)

        phase = QuickBubbleExpansionStateMachine.onExpandSettled(phase)
        assertEquals(QuickBubbleExpansionPhase.EXPANDED, phase)

        phase = QuickBubbleExpansionStateMachine.requestCollapse(phase, immediate = false)
        assertEquals(QuickBubbleExpansionPhase.COLLAPSING, phase)
        assertFalse(phase.isExpandedTarget)
        assertTrue(phase.usesExpandedWindow)

        // Tapping the collapsed handle during COLLAPSING cleanly reverses to EXPANDING
        val handleRect = OverlayWindowRect(xPx = 900, yPx = 1200, widthPx = 168, heightPx = 168, edge = QuickBubbleEdge.RIGHT)
        assertTrue(QuickBubbleGeometryEngine.isPointInsideRect(984f, 1284f, handleRect, paddingPx = 12))
        assertFalse(QuickBubbleGeometryEngine.isPointInsideRect(300f, 1284f, handleRect, paddingPx = 12))

        val reExpanded = QuickBubbleExpansionStateMachine.onTouchDownDuringCollapse(phase, hitCollapsedHandle = true)
        assertEquals(QuickBubbleExpansionPhase.EXPANDING, reExpanded)

        // Tapping empty transparent workspace outside the handle collapses immediately
        val immediateCollapsed = QuickBubbleExpansionStateMachine.onTouchDownDuringCollapse(phase, hitCollapsedHandle = false)
        assertEquals(QuickBubbleExpansionPhase.COLLAPSED, immediateCollapsed)

        // Normal collapse completion settles to COLLAPSED and forceCollapsed always resets
        assertEquals(QuickBubbleExpansionPhase.COLLAPSED, QuickBubbleExpansionStateMachine.onCollapseSettled(phase))
        assertEquals(QuickBubbleExpansionPhase.COLLAPSED, QuickBubbleExpansionStateMachine.forceCollapsed())
    }

    @Test
    fun `quickBubblePreferencesRepository startup snapshot mirrors DataStore synchronously without Frame 0 jump`() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        val snapshotPrefs = InMemorySharedPreferences()
        val repo = QuickBubblePreferencesRepository(
            dataStore = dataStore,
            startupSnapshotPrefs = snapshotPrefs,
        )

        // Before first emission, returns clean defaults
        assertEquals(QuickBubblePreferences(), repo.readInitialPreferences())

        // Mutate multiple Quick Bubble settings
        repo.setEnabled(true)
        repo.savePosition(QuickBubbleEdge.LEFT, 0.34f)
        repo.setBubbleSize(QuickBubbleSize.COMFORTABLE)
        repo.setPanelSize(QuickBubblePanelSize.ROOMY)
        repo.setPanelOpacity(0.91f)
        repo.setAnimationIntensity(QuickBubbleAnimationIntensity.MINIMAL)
        repo.setEnabledSections(setOf(QuickBubbleSection.RECENT, QuickBubbleSection.LINKS, QuickBubbleSection.CODE))
        repo.setDefaultSection(QuickBubbleSection.LINKS)

        // Collect once so DataStore mirrors to startupSnapshotPrefs
        val emitted = repo.preferences.first()
        assertEquals(QuickBubbleState.ACTIVE, emitted.bubbleState)
        assertEquals(QuickBubbleEdge.LEFT, emitted.dockedEdge)
        assertEquals(0.34f, emitted.verticalFraction, 0.0001f)

        // Simulate cold process restart with empty DataStore + persisted SharedPreferences snapshot
        val coldRestartRepo = QuickBubblePreferencesRepository(
            dataStore = InMemoryPreferencesDataStore(),
            startupSnapshotPrefs = snapshotPrefs,
        )
        val restored = coldRestartRepo.readInitialPreferences()
        assertEquals(emitted, restored)
    }

    @Test
    fun `vaultBackupManager round trips collections and clips using zero-reflection KSP Moshi adapters`() {
        val manager = VaultBackupManager()
        val collections = listOf(
            CollectionEntity(
                id = 7L,
                name = "Engineering",
                iconKey = "code",
                colorArgb = 0xFF006A6A,
                isDefault = false,
                sortOrder = 2,
                createdAt = 1_700_000_000_000L,
            ),
        )
        val clips = listOf(
            ClipEntity(
                id = 42L,
                title = "Release Command",
                content = "gradle :app:minifyReleaseWithR8",
                contentHash = "abc123",
                clipType = ClipType.CODE.name,
                collectionId = 7L,
                isPinned = true,
                isFavorite = true,
                isSensitive = false,
                sensitiveReason = null,
                mimeType = "text/plain",
                copyCount = 5,
                createdAt = 1_700_000_001_000L,
                updatedAt = 1_700_000_002_000L,
                lastCopiedAt = 1_700_000_003_000L,
            ),
            ClipEntity(
                id = 43L,
                title = "API Token",
                content = "sk_live_test_placeholder_1234567890",
                contentHash = "def456",
                clipType = ClipType.TEXT.name,
                collectionId = null,
                isPinned = false,
                isFavorite = false,
                isSensitive = true,
                sensitiveReason = "API key or auth token",
                mimeType = "text/plain",
                copyCount = 1,
                createdAt = 1_700_000_004_000L,
                updatedAt = 1_700_000_005_000L,
                lastCopiedAt = 1_700_000_006_000L,
            ),
        )

        val json = manager.serialize(collections = collections, clips = clips, exportedAt = 1_700_000_100_000L)
        val parsed = manager.parseAndValidate(json).getOrThrow()

        assertEquals(1, parsed.collections.size)
        assertEquals("Engineering", parsed.collections.first().name)
        assertEquals(2, parsed.clips.size)
        assertEquals("Release Command", parsed.clips[0].title)
        assertTrue(parsed.clips[0].isPinned)
        assertEquals(5, parsed.clips[0].copyCount)
        assertTrue(parsed.clips[1].isSensitive)
        assertEquals("API key or auth token", parsed.clips[1].sensitiveReason)
    }

    @Test
    fun `whileSubscribed 5000ms survives rotation window and cancels upstream cleanly after 5s background`() = runTest {
        val activeCollectors = AtomicInteger(0)
        val upstream = flow {
            activeCollectors.incrementAndGet()
            try {
                emit(1)
                kotlinx.coroutines.awaitCancellation()
            } finally {
                activeCollectors.decrementAndGet()
            }
        }
        val stateFlow = upstream.stateIn(
            scope = backgroundScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = 0,
        )

        // Cold before any UI subscribes
        runCurrent()
        assertEquals(0, activeCollectors.get())

        val collectorJob = launch { stateFlow.collect {} }
        runCurrent()
        assertEquals(1, activeCollectors.get())
        assertEquals(1, stateFlow.value)

        // UI goes to background or rotates -> stays hot during 5s window
        collectorJob.cancel()
        advanceTimeBy(4_500L)
        runCurrent()
        assertEquals(1, activeCollectors.get())

        // After 5s unsubscribed -> upstream cancels and releases Room/DataStore collectors
        advanceTimeBy(600L)
        runCurrent()
        assertEquals(0, activeCollectors.get())
    }
}

private class InMemoryPreferencesDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val updated = transform(state.value)
        state.value = updated
        return updated
    }
}

private class InMemorySharedPreferences : SharedPreferences {
    private val map = LinkedHashMap<String, Any?>()

    override fun getAll(): MutableMap<String, *> = LinkedHashMap(map)
    override fun getString(key: String?, defValue: String?): String? = map[key] as? String ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (map[key] as? Set<String>)?.toMutableSet() ?: defValues
    override fun getInt(key: String?, defValue: Int): Int = map[key] as? Int ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = map[key] as? Long ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = map[key] as? Float ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
    override fun contains(key: String?): Boolean = map.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        private val removals = HashSet<String>()
        private var clearAll = false

        override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
            if (key != null) pending[key] = values?.toSet()
        }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
        override fun remove(key: String?) = apply { if (key != null) removals.add(key) }
        override fun clear() = apply { clearAll = true }
        override fun commit(): Boolean {
            apply()
            return true
        }
        override fun apply() {
            if (clearAll) map.clear()
            removals.forEach { map.remove(it) }
            pending.forEach { (k, v) ->
                if (v == null) map.remove(k) else map[k] = v
            }
        }
    }
}

private class StubCollectionDao : CollectionDao {
    private val list = MutableStateFlow<List<CollectionEntity>>(emptyList())
    override fun observeCollectionsWithCounts(): Flow<List<CollectionWithCountRow>> = MutableStateFlow(emptyList())
    override fun observeCollectionById(id: Long): Flow<CollectionWithCountRow?> = MutableStateFlow(null)
    override suspend fun getCollectionById(id: Long): CollectionEntity? = null
    override suspend fun getAllCollectionsSnapshot(): List<CollectionEntity> = emptyList()
    override suspend fun getCollectionCount(): Int = list.value.size
    override fun observeCollectionCount(): Flow<Int> = list.map { it.size }
    override suspend fun insertCollection(collection: CollectionEntity): Long = 1L
    override suspend fun insertCollections(collections: List<CollectionEntity>): List<Long> = emptyList()
    override suspend fun updateCollection(collection: CollectionEntity) = Unit
    override suspend fun deleteCollectionById(id: Long) = Unit
}

private class StubClipDao : ClipDao {
    private var nextId = 1L
    private val items = MutableStateFlow<List<ClipEntity>>(emptyList())

    override fun observeFilteredClips(
        query: String,
        clipType: String?,
        collectionId: Long?,
        pinnedOnly: Boolean,
        favoritesOnly: Boolean,
        minCreatedAt: Long?,
        sortOrder: String,
        pinFirst: Boolean,
        limit: Int,
    ): Flow<List<ClipWithCollectionRow>> = MutableStateFlow(emptyList())

    override fun observeClipById(id: Long): Flow<ClipWithCollectionRow?> = MutableStateFlow(null)
    override suspend fun getClipEntityById(id: Long): ClipEntity? = items.value.firstOrNull { it.id == id }
    override suspend fun findByContentHash(hash: String): ClipEntity? =
        items.value.firstOrNull { it.contentHash == hash }

    override suspend fun getAllClipsSnapshot(): List<ClipEntity> = items.value
    override suspend fun insertClip(clip: ClipEntity): Long {
        val id = nextId++
        items.value = items.value + clip.copy(id = id)
        return id
    }

    override suspend fun insertClips(clips: List<ClipEntity>): List<Long> = clips.map { insertClip(it) }
    override suspend fun updateClip(clip: ClipEntity) = Unit
    override suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long) = Unit
    override suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long) = Unit
    override suspend fun recordClipCopy(id: Long, timestamp: Long) = Unit
    override suspend fun moveClipsToCollection(ids: List<Long>, collectionId: Long?, timestamp: Long) = Unit
    override suspend fun getClipIdAndImageById(id: Long): ClipIdImageRow? = null
    override suspend fun getClipIdsAndImagesByIds(ids: List<Long>): List<ClipIdImageRow> = emptyList()
    override suspend fun getUnpinnedClipIdsAndImages(): List<ClipIdImageRow> = emptyList()
    override suspend fun getAllClipIdsAndImages(): List<ClipIdImageRow> = emptyList()
    override suspend fun getUnprotectedOlderThanIdsAndImages(cutoffMillis: Long): List<ClipIdImageRow> = emptyList()
    override suspend fun getTrimmedUnprotectedIdsAndImages(keepCount: Int): List<ClipIdImageRow> = emptyList()
    override suspend fun deleteClipById(id: Long) = Unit
    override suspend fun deleteClipsByIds(ids: List<Long>) = Unit
    override suspend fun deleteUnprotectedOlderThan(cutoffMillis: Long): Int = 0
    override suspend fun trimUnprotectedHistory(keepCount: Int): Int = 0
    override suspend fun clearUnpinnedClips(): Int = 0
    override suspend fun clearAllClips(): Int = 0
    override fun observePinnedClipsFast(limit: Int): Flow<List<ClipWithCollectionRow>> =
        observeFilteredClips("", null, null, true, false, null, "NEWEST", true, limit)

    override fun observeFavoriteClipsFast(limit: Int): Flow<List<ClipWithCollectionRow>> =
        observeFilteredClips("", null, null, false, true, null, "NEWEST", true, limit)

    override fun observeTotalCount(): Flow<Int> = items.map { it.size }
    override fun observePinnedCount(): Flow<Int> = items.map { it.count { c -> c.isPinned } }
    override fun observeFavoriteCount(): Flow<Int> = items.map { it.count { c -> c.isFavorite } }
    override fun observeEstimatedStorageBytes(): Flow<Long> =
        items.map { it.sumOf { c -> (c.characterCount + c.title.length + 128).toLong() } }

    override fun observeVaultStats(): Flow<VaultStatsRow> =
        items.map { list ->
            VaultStatsRow(
                totalClips = list.size,
                pinnedClips = list.count { it.isPinned },
                favoriteClips = list.count { it.isFavorite },
                estimatedBytes = list.sumOf { (it.characterCount + it.title.length + 128).toLong() },
            )
        }
}
