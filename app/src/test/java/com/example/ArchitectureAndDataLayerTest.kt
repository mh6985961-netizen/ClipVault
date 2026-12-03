package com.example

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import com.example.data.local.ClipDao
import com.example.data.local.ClipEntity
import com.example.data.local.ClipIdImageRow
import com.example.data.local.ClipWithCollectionRow
import com.example.data.local.CollectionDao
import com.example.data.local.CollectionEntity
import com.example.data.local.CollectionWithCountRow
import com.example.data.local.VaultStatsRow
import com.example.data.preferences.PowerToolsRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.quickbubble.QuickBubblePreferencesRepository
import com.example.data.repository.ClipRepository
import com.example.data.repository.SaveClipResult
import com.example.domain.model.ClipType
import com.example.domain.model.DuplicatePolicy
import com.example.ui.theme.ThemeMode
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM regression tests verifying Part 3 Architecture, State Management & Data Layer Hardening:
 * - Atomic DataStore mutations in PowerToolsRepository (zero lost updates under concurrency)
 * - Single-transaction metadata cleanup in PowerToolsRepository
 * - Cross-repository Flow isolation in UserPreferencesRepository & QuickBubblePreferencesRepository
 * - Single-transaction atomic backup import with in-payload collection & clip deduplication
 * - Image cleanup & trimmedClipIds propagation on saveClip maxHistoryItems trim
 * - Direct getClipById lookup independent of filtered Vault slices
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ArchitectureAndDataLayerTest {

    @Test
    fun `powerToolsRepository serializes concurrent tag toggles without lost updates`() = runTest {
        val fakeStore = SerializedInMemoryDataStore()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repo = PowerToolsRepository(dataStore = fakeStore, parseDispatcher = dispatcher)

        val starterTags = repo.smartTags.first()
        assertTrue(starterTags.size >= 3)
        val tagIds = starterTags.take(3).map { it.id }

        // Launch 3 concurrent tag toggles on the same clip
        val jobs = tagIds.map { tagId ->
            async { repo.toggleTagOnClip(clipId = 42L, tagId = tagId) }
        }
        jobs.awaitAll()
        advanceUntilIdle()

        val finalTagMap = repo.clipTagMap.first()
        assertEquals(tagIds.toSet(), finalTagMap[42L]?.toSet())
    }

    @Test
    fun `powerToolsRepository clearMetadataForClips updates tags and revisions in one atomic edit`() = runTest {
        val fakeStore = SerializedInMemoryDataStore()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val repo = PowerToolsRepository(dataStore = fakeStore, parseDispatcher = dispatcher)

        val firstTagId = repo.smartTags.first().first().id
        repo.setClipTags(clipId = 7L, tagIds = listOf(firstTagId))
        repo.recordClipRevision(
            clipId = 7L,
            previousTitle = "Old",
            previousContent = "Old content",
            previousType = ClipType.TEXT,
            changeSummary = "Edited",
        )
        advanceUntilIdle()

        val writesBeforeClear = fakeStore.writeCount.get()
        repo.clearMetadataForClips(listOf(7L))
        advanceUntilIdle()

        // Must commit both tag and revision removals in a SINGLE DataStore write
        assertEquals(writesBeforeClear + 1, fakeStore.writeCount.get())
        assertTrue(repo.clipTagMap.first()[7L].isNullOrEmpty())
        assertTrue(repo.clipRevisionsMap.first()[7L].isNullOrEmpty())
    }

    @Test
    fun `userPreferences and quickBubblePreferences suppress unrelated shared DataStore writes`() = runTest {
        val fakeStore = SerializedInMemoryDataStore()
        val userRepo = UserPreferencesRepository(dataStore = fakeStore)
        val bubbleRepo = QuickBubblePreferencesRepository(dataStore = fakeStore)
        val unrelatedKey = booleanPreferencesKey("unrelated_power_tools_flag")

        val userEmissions = AtomicInteger(0)
        val bubbleEmissions = AtomicInteger(0)

        val userJob = launch { userRepo.preferences.collect { userEmissions.incrementAndGet() } }
        val bubbleJob = launch { bubbleRepo.preferences.collect { bubbleEmissions.incrementAndGet() } }
        advanceUntilIdle()

        val userBaseline = userEmissions.get()
        val bubbleBaseline = bubbleEmissions.get()
        assertEquals(1, userBaseline)
        assertEquals(1, bubbleBaseline)

        // Mutate unrelated keys in shared DataStore — neither repo should re-emit
        fakeStore.updateData { prefs ->
            prefs.toMutablePreferences().apply { this[unrelatedKey] = true }
        }
        fakeStore.updateData { prefs ->
            prefs.toMutablePreferences().apply { this[unrelatedKey] = false }
        }
        advanceUntilIdle()
        assertEquals(userBaseline, userEmissions.get())
        assertEquals(bubbleBaseline, bubbleEmissions.get())

        // Mutating themeMode should emit ONLY on UserPreferencesRepository
        userRepo.setThemeMode(ThemeMode.DARK)
        advanceUntilIdle()
        assertEquals(userBaseline + 1, userEmissions.get())
        assertEquals(bubbleBaseline, bubbleEmissions.get())

        // Mutating bubble haptics should emit ONLY on QuickBubblePreferencesRepository
        bubbleRepo.setHapticsEnabled(false)
        advanceUntilIdle()
        assertEquals(userBaseline + 1, userEmissions.get())
        assertEquals(bubbleBaseline + 1, bubbleEmissions.get())

        userJob.cancel()
        bubbleJob.cancel()
    }

    @Test
    fun `clipRepository saveClip trims history transactionally cleans images and returns trimmed ids`() = runTest {
        val colDao = TestCollectionDao()
        val clipDao = TestClipDao(colDao)
        val deletedUris = mutableListOf<String>()
        val txCount = AtomicInteger(0)
        val repo = ClipRepository(
            clipDao = clipDao,
            collectionDao = colDao,
            deleteLocalImageUri = { deletedUris.add(it) },
            runInTransaction = { block ->
                txCount.incrementAndGet()
                block()
            },
        )

        val c1 = repo.saveClip(
            content = "Oldest image",
            type = ClipType.IMAGE,
            imageUri = "file:///data/clip_images/old.img",
            maxHistoryItems = 2,
            nowMillis = 1_000L,
        ) as SaveClipResult.Inserted
        val c2 = repo.saveClip(
            content = "Middle clip",
            type = ClipType.TEXT,
            maxHistoryItems = 2,
            nowMillis = 2_000L,
        ) as SaveClipResult.Inserted
        val c3 = repo.saveClip(
            content = "Newest clip",
            type = ClipType.TEXT,
            maxHistoryItems = 2,
            nowMillis = 3_000L,
        ) as SaveClipResult.Inserted

        assertEquals(3, txCount.get())
        assertTrue(c1.trimmedClipIds.isEmpty())
        assertTrue(c2.trimmedClipIds.isEmpty())
        assertEquals(listOf(c1.clipId), c3.trimmedClipIds)
        assertEquals(listOf("file:///data/clip_images/old.img"), deletedUris)

        // Direct getClipById resolves saved clips accurately
        val fetched = repo.getClipById(c3.clipId)
        assertNotNull(fetched)
        assertEquals("Newest clip", fetched?.content)
    }

    @Test
    fun `clipRepository importVaultJson runs in one transaction and deduplicates in-payload duplicates`() = runTest {
        val colDao = TestCollectionDao()
        val clipDao = TestClipDao(colDao)
        val txCount = AtomicInteger(0)
        val repo = ClipRepository(
            clipDao = clipDao,
            collectionDao = colDao,
            runInTransaction = { block ->
                txCount.incrementAndGet()
                block()
            },
        )

        val duplicatePayloadJson = """
            {
              "schemaVersion": 1,
              "exportedAt": 1700000000000,
              "app": "ClipVault",
              "collections": [
                {"id": 10, "name": "Work", "iconKey": "work", "colorArgb": 4288431128, "isDefault": false, "sortOrder": 0, "createdAt": 1000},
                {"id": 11, "name": "work", "iconKey": "work", "colorArgb": 4288431128, "isDefault": false, "sortOrder": 1, "createdAt": 1001}
              ],
              "clips": [
                {"title": "A", "content": "Same payload", "clipType": "TEXT", "collectionId": 10, "isPinned": false, "isFavorite": false, "isSensitive": false, "sensitiveReason": null, "mimeType": null, "copyCount": 1, "createdAt": 1000, "updatedAt": 1000, "lastCopiedAt": 1000},
                {"title": "B", "content": "Same payload", "clipType": "TEXT", "collectionId": 11, "isPinned": false, "isFavorite": false, "isSensitive": false, "sensitiveReason": null, "mimeType": null, "copyCount": 1, "createdAt": 1001, "updatedAt": 1001, "lastCopiedAt": 1001},
                {"title": "C", "content": "Unique payload", "clipType": "TEXT", "collectionId": 11, "isPinned": true, "isFavorite": false, "isSensitive": false, "sensitiveReason": null, "mimeType": null, "copyCount": 2, "createdAt": 1002, "updatedAt": 1002, "lastCopiedAt": 1002}
              ]
            }
        """.trimIndent()

        val summary = repo.importVaultJson(duplicatePayloadJson).getOrThrow()

        assertEquals(1, txCount.get())
        assertEquals(1, summary.collectionsImported)
        assertEquals(2, summary.clipsImported)
        assertEquals(1, summary.duplicatesSkipped)
        assertEquals(1, colDao.getCollectionCount())
        assertEquals(2, clipDao.getAllClipsSnapshot().size)
    }
}

private class SerializedInMemoryDataStore : DataStore<Preferences> {
    private val mutex = Mutex()
    private val state = MutableStateFlow(emptyPreferences())
    val writeCount = AtomicInteger(0)

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        mutex.withLock {
            val current = state.value
            val updated = transform(current)
            if (updated != current) {
                writeCount.incrementAndGet()
                state.value = updated
            }
            updated
        }
}

private class TestCollectionDao : CollectionDao {
    private var nextId = 1L
    val items = MutableStateFlow<List<CollectionEntity>>(emptyList())

    override fun observeCollectionsWithCounts(): Flow<List<CollectionWithCountRow>> =
        items.map { cols ->
            cols.map { col ->
                CollectionWithCountRow(
                    id = col.id,
                    name = col.name,
                    iconKey = col.iconKey,
                    colorArgb = col.colorArgb,
                    isDefault = col.isDefault,
                    sortOrder = col.sortOrder,
                    createdAt = col.createdAt,
                    clipCount = 0,
                )
            }
        }

    override fun observeCollectionById(id: Long): Flow<CollectionWithCountRow?> =
        observeCollectionsWithCounts().map { list -> list.firstOrNull { it.id == id } }

    override suspend fun getCollectionById(id: Long): CollectionEntity? =
        items.value.firstOrNull { it.id == id }

    override suspend fun getAllCollectionsSnapshot(): List<CollectionEntity> = items.value
    override suspend fun getCollectionCount(): Int = items.value.size
    override fun observeCollectionCount(): Flow<Int> = items.map { it.size }

    override suspend fun insertCollection(collection: CollectionEntity): Long {
        val id = if (collection.id > 0L) collection.id else nextId++
        items.value = items.value + collection.copy(id = id)
        return id
    }

    override suspend fun insertCollections(collections: List<CollectionEntity>): List<Long> =
        collections.map { insertCollection(it) }

    override suspend fun updateCollection(collection: CollectionEntity) {
        items.value = items.value.map { if (it.id == collection.id) collection else it }
    }

    override suspend fun deleteCollectionById(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }
}

private class TestClipDao(
    private val collectionDao: TestCollectionDao,
) : ClipDao {
    private var nextId = 1L
    private val items = MutableStateFlow<List<ClipEntity>>(emptyList())

    private fun ClipEntity.toRow(): ClipWithCollectionRow {
        val col = collectionDao.items.value.firstOrNull { it.id == collectionId }
        return ClipWithCollectionRow(
            id = id,
            title = title,
            content = content,
            clipType = clipType,
            collectionId = collectionId,
            collectionName = col?.name,
            collectionColorArgb = col?.colorArgb,
            collectionIconKey = col?.iconKey,
            isPinned = isPinned,
            isFavorite = isFavorite,
            isSensitive = isSensitive,
            sensitiveReason = sensitiveReason,
            imageUri = imageUri,
            mimeType = mimeType,
            contentHash = contentHash,
            copyCount = copyCount,
            characterCount = characterCount,
            wordCount = wordCount,
            createdAt = createdAt,
            updatedAt = updatedAt,
            lastCopiedAt = lastCopiedAt,
        )
    }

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
    ): Flow<List<ClipWithCollectionRow>> = items.map { list ->
        list.take(limit).map { it.toRow() }
    }

    override fun observeClipById(id: Long): Flow<ClipWithCollectionRow?> =
        items.map { list -> list.firstOrNull { it.id == id }?.toRow() }

    override suspend fun getClipEntityById(id: Long): ClipEntity? =
        items.value.firstOrNull { it.id == id }

    override suspend fun findByContentHash(hash: String): ClipEntity? =
        items.value.firstOrNull { it.contentHash == hash }

    override suspend fun getAllClipsSnapshot(): List<ClipEntity> = items.value

    override suspend fun insertClip(clip: ClipEntity): Long {
        val id = if (clip.id > 0L) clip.id else nextId++
        items.value = items.value + clip.copy(id = id)
        return id
    }

    override suspend fun insertClips(clips: List<ClipEntity>): List<Long> =
        clips.map { insertClip(it) }

    override suspend fun updateClip(clip: ClipEntity) {
        items.value = items.value.map { if (it.id == clip.id) clip else it }
    }

    override suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long) = Unit
    override suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long) = Unit
    override suspend fun recordClipCopy(id: Long, timestamp: Long) = Unit
    override suspend fun moveClipsToCollection(ids: List<Long>, collectionId: Long?, timestamp: Long) = Unit

    override suspend fun getClipIdAndImageById(id: Long): ClipIdImageRow? =
        items.value.firstOrNull { it.id == id }?.let { ClipIdImageRow(it.id, it.imageUri) }

    override suspend fun getClipIdsAndImagesByIds(ids: List<Long>): List<ClipIdImageRow> =
        items.value.filter { it.id in ids }.map { ClipIdImageRow(it.id, it.imageUri) }

    override suspend fun getUnpinnedClipIdsAndImages(): List<ClipIdImageRow> =
        items.value.filter { !it.isPinned }.map { ClipIdImageRow(it.id, it.imageUri) }

    override suspend fun getAllClipIdsAndImages(): List<ClipIdImageRow> =
        items.value.map { ClipIdImageRow(it.id, it.imageUri) }

    override suspend fun getUnprotectedOlderThanIdsAndImages(cutoffMillis: Long): List<ClipIdImageRow> =
        items.value
            .filter { !it.isPinned && !it.isFavorite && it.updatedAt < cutoffMillis }
            .map { ClipIdImageRow(it.id, it.imageUri) }

    override suspend fun getTrimmedUnprotectedIdsAndImages(keepCount: Int): List<ClipIdImageRow> =
        items.value
            .filter { !it.isPinned && !it.isFavorite }
            .sortedByDescending { it.updatedAt }
            .drop(keepCount)
            .map { ClipIdImageRow(it.id, it.imageUri) }

    override suspend fun deleteClipById(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }

    override suspend fun deleteClipsByIds(ids: List<Long>) {
        items.value = items.value.filterNot { it.id in ids }
    }

    override suspend fun deleteUnprotectedOlderThan(cutoffMillis: Long): Int {
        val before = items.value.size
        items.value = items.value.filterNot { !it.isPinned && !it.isFavorite && it.updatedAt < cutoffMillis }
        return before - items.value.size
    }

    override suspend fun trimUnprotectedHistory(keepCount: Int): Int {
        val dropIds = getTrimmedUnprotectedIdsAndImages(keepCount).map { it.id }.toSet()
        items.value = items.value.filterNot { it.id in dropIds }
        return dropIds.size
    }

    override suspend fun clearUnpinnedClips(): Int {
        val before = items.value.size
        items.value = items.value.filter { it.isPinned }
        return before - items.value.size
    }

    override suspend fun clearAllClips(): Int {
        val before = items.value.size
        items.value = emptyList()
        return before
    }

    override fun observePinnedClipsFast(limit: Int): Flow<List<ClipWithCollectionRow>> =
        items.map { list -> list.filter { it.isPinned }.sortedByDescending { it.updatedAt }.take(limit).map { it.toRow() } }

    override fun observeFavoriteClipsFast(limit: Int): Flow<List<ClipWithCollectionRow>> =
        items.map { list -> list.filter { it.isFavorite }.sortedWith(compareByDescending<ClipEntity> { it.isPinned }.thenByDescending { it.updatedAt }).take(limit).map { it.toRow() } }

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
