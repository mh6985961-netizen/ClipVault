package com.example

import com.example.data.local.ClipDao
import com.example.data.local.ClipEntity
import com.example.data.local.ClipIdImageRow
import com.example.data.local.ClipWithCollectionRow
import com.example.data.local.CollectionDao
import com.example.data.local.CollectionEntity
import com.example.data.local.CollectionWithCountRow
import com.example.data.local.VaultStatsRow
import com.example.data.repository.ClipRepository
import com.example.data.repository.SaveClipResult
import com.example.domain.model.AutoDeletePolicy
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.ClipType
import com.example.domain.model.CollectionIcons
import com.example.domain.model.DuplicatePolicy
import com.example.domain.model.QuickFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure-JVM repository test suite exercising ClipRepository business logic (duplicate policies,
 * pin/favorite independence, search/filter/sort, collection lifecycle, auto-cleanup, and JSON
 * export/import) without requiring external Robolectric Maven downloads.
 */
class ClipRepositoryUnitTest {

    private lateinit var collectionDao: InMemoryCollectionDao
    private lateinit var clipDao: InMemoryClipDao
    private lateinit var repository: ClipRepository

    @Before
    fun setUp() {
        collectionDao = InMemoryCollectionDao()
        clipDao = InMemoryClipDao(collectionDao)
        repository = ClipRepository(clipDao, collectionDao)
    }

    @Test
    fun `initializes default collections and supports collection CRUD`() = runTest {
        repository.ensureDefaultCollectionsInitialized()
        assertEquals(4, repository.observeCollections().first().size)

        val colId = repository.createCollection("Invoices", CollectionIcons.RECEIPT, 0xFF9C4418)
        repository.saveClip("Invoice #4021", ClipType.TEXT, collectionId = colId)
        assertEquals(1, repository.observeCollectionById(colId).first()?.clipCount)

        repository.updateCollection(colId, "2026 Invoices", CollectionIcons.RECEIPT, 0xFF006A6A)
        assertEquals("2026 Invoices", repository.observeCollectionById(colId).first()?.name)

        repository.deleteCollection(colId)
        val remaining = repository.observeClips().first()
        assertEquals(1, remaining.size)
        assertNull(remaining.first().collectionId)
    }

    @Test
    fun `enforces duplicate policies search filters sorting and pin favorite independence`() = runTest {
        val colId = repository.createCollection("Docs", CollectionIcons.LINK, 0xFF1E539B)
        val first = repository.saveClip(
            content = "https://developer.android.com/compose",
            type = ClipType.LINK,
            title = "Compose Docs",
            collectionId = colId,
            nowMillis = 1000L,
        ) as SaveClipResult.Inserted

        assertEquals(
            SaveClipResult.SkippedDuplicate,
            repository.saveClip(
                content = "https://developer.android.com/compose",
                type = ClipType.LINK,
                duplicatePolicy = DuplicatePolicy.IGNORE,
            ),
        )

        val updated = repository.saveClip(
            content = "https://developer.android.com/compose",
            type = ClipType.LINK,
            duplicatePolicy = DuplicatePolicy.UPDATE_TIMESTAMP,
            nowMillis = 2000L,
        )
        assertTrue(updated is SaveClipResult.UpdatedDuplicate)
        assertEquals(2, repository.observeClipById(first.clipId).first()?.copyCount)

        repository.togglePin(first.clipId, true)
        repository.toggleFavorite(first.clipId, true)
        val clip = repository.observeClipById(first.clipId).first()!!
        assertTrue(clip.isPinned && clip.isFavorite)
        assertEquals(1, repository.observePinnedClips().first().size)
        assertEquals(1, repository.observeFavoriteClips().first().size)

        repository.saveClip("Alpha note", ClipType.TEXT, title = "Alpha", nowMillis = 3000L)

        assertEquals(1, repository.observeClips(query = "dOcS").first().size)
        assertEquals(1, repository.observeClips(quickFilter = QuickFilter.LINKS).first().size)
        assertEquals(first.clipId, repository.observeClips(sortOrder = ClipSortOrder.MOST_USED).first().first().id)
    }

    @Test
    fun `auto cleanup preserves protected clips and backup export import round trips`() = runTest {
        val now = 30L * 24L * 60L * 60L * 1000L
        val old = now - 10L * 24L * 60L * 60L * 1000L

        repository.saveClip("Old normal", ClipType.TEXT, nowMillis = old)
        repository.saveClip("Old pinned", ClipType.TEXT, isPinned = true, nowMillis = old)
        repository.saveClip("Old favorite", ClipType.TEXT, isFavorite = true, nowMillis = old)
        repository.saveClip("Fresh clip", ClipType.TEXT, nowMillis = now - 5000L)

        val cleaned = repository.runAutoCleanup(AutoDeletePolicy.AFTER_7_DAYS, maxHistoryItems = 500, nowMillis = now)
        assertEquals(1, cleaned)
        assertEquals(3, repository.observeClips().first().size)

        val exported = repository.exportVaultJson()
        repository.clearHistory(includePinned = true)
        assertEquals(0, repository.observeClips().first().size)

        val imported = repository.importVaultJson(exported).getOrThrow()
        assertEquals(3, imported.clipsImported)
        assertEquals(0, imported.duplicatesSkipped)

        val importedAgain = repository.importVaultJson(exported).getOrThrow()
        assertEquals(0, importedAgain.clipsImported)
        assertEquals(3, importedAgain.duplicatesSkipped)
    }

    @Test
    fun `delete clearHistory and autoCleanup invoke image cleanup and return deleted ids`() = runTest {
        val deletedUris = mutableListOf<String>()
        val repoWithCleanup = ClipRepository(
            clipDao = clipDao,
            collectionDao = collectionDao,
            deleteLocalImageUri = { deletedUris.add(it) },
        )

        val old = 1_000L
        val now = 100L * 24L * 60L * 60L * 1000L
        val c1 = repoWithCleanup.saveClip("img1", ClipType.IMAGE, imageUri = "file:///data/clip_images/1.img", nowMillis = old) as SaveClipResult.Inserted
        val c2 = repoWithCleanup.saveClip("img2", ClipType.IMAGE, imageUri = "file:///data/clip_images/2.img", nowMillis = now) as SaveClipResult.Inserted
        val c3 = repoWithCleanup.saveClip("img3", ClipType.IMAGE, imageUri = "file:///data/clip_images/3.img", isPinned = true, nowMillis = old) as SaveClipResult.Inserted

        val cleanedIds = repoWithCleanup.runAutoCleanupAndReturnDeletedIds(
            autoDeletePolicy = AutoDeletePolicy.AFTER_7_DAYS,
            maxHistoryItems = 500,
            nowMillis = now,
        )
        assertEquals(listOf(c1.clipId), cleanedIds)
        assertEquals(listOf("file:///data/clip_images/1.img"), deletedUris)

        val clearedIds = repoWithCleanup.clearHistoryAndReturnDeletedIds(includePinned = false)
        assertEquals(listOf(c2.clipId), clearedIds)
        assertEquals(listOf("file:///data/clip_images/1.img", "file:///data/clip_images/2.img"), deletedUris)

        repoWithCleanup.deleteClip(c3.clipId)
        assertEquals(3, deletedUris.size)
        assertEquals("file:///data/clip_images/3.img", deletedUris.last())
    }
}

private class InMemoryCollectionDao : CollectionDao {
    private var nextId = 1L
    val items = MutableStateFlow<List<CollectionEntity>>(emptyList())
    var clipLookup: () -> List<ClipEntity> = { emptyList() }

    override fun observeCollectionsWithCounts(): Flow<List<CollectionWithCountRow>> =
        items.map { cols ->
            val clips = clipLookup()
            cols.sortedWith(compareBy({ it.sortOrder }, { it.createdAt })).map { col ->
                CollectionWithCountRow(
                    id = col.id,
                    name = col.name,
                    iconKey = col.iconKey,
                    colorArgb = col.colorArgb,
                    isDefault = col.isDefault,
                    sortOrder = col.sortOrder,
                    createdAt = col.createdAt,
                    clipCount = clips.count { it.collectionId == col.id },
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
        val assignedId = if (collection.id == 0L) nextId++ else collection.id
        val saved = collection.copy(id = assignedId)
        items.value = items.value.filterNot { it.id == assignedId } + saved
        return assignedId
    }

    override suspend fun insertCollections(collections: List<CollectionEntity>): List<Long> =
        collections.map { insertCollection(it) }

    override suspend fun updateCollection(collection: CollectionEntity) {
        items.value = items.value.map { if (it.id == collection.id) collection else it }
    }

    override suspend fun deleteCollectionById(id: Long) {
        items.value = items.value.filterNot { it.id == id }
        onCollectionDeleted?.invoke(id)
    }

    var onCollectionDeleted: ((Long) -> Unit)? = null
}

private class InMemoryClipDao(
    private val collectionDao: InMemoryCollectionDao,
) : ClipDao {
    private var nextId = 1L
    private val items = MutableStateFlow<List<ClipEntity>>(emptyList())

    init {
        collectionDao.clipLookup = { items.value }
        collectionDao.onCollectionDeleted = { deletedId ->
            items.value = items.value.map { clip ->
                if (clip.collectionId == deletedId) clip.copy(collectionId = null) else clip
            }
        }
    }

    private fun toRow(clip: ClipEntity): ClipWithCollectionRow {
        val col = collectionDao.items.value.firstOrNull { it.id == clip.collectionId }
        return ClipWithCollectionRow(
            id = clip.id,
            title = clip.title,
            content = clip.content,
            clipType = clip.clipType,
            collectionId = clip.collectionId,
            collectionName = col?.name,
            collectionColorArgb = col?.colorArgb,
            collectionIconKey = col?.iconKey,
            isPinned = clip.isPinned,
            isFavorite = clip.isFavorite,
            isSensitive = clip.isSensitive,
            sensitiveReason = clip.sensitiveReason,
            imageUri = clip.imageUri,
            mimeType = clip.mimeType,
            contentHash = clip.contentHash,
            copyCount = clip.copyCount,
            characterCount = clip.characterCount,
            wordCount = clip.wordCount,
            createdAt = clip.createdAt,
            updatedAt = clip.updatedAt,
            lastCopiedAt = clip.lastCopiedAt,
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
        val q = query.lowercase()
        list.map(::toRow)
            .filter { row ->
                (q.isEmpty() ||
                    row.content.lowercase().contains(q) ||
                    row.title.lowercase().contains(q) ||
                    (row.collectionName?.lowercase()?.contains(q) == true) ||
                    row.clipType.lowercase().contains(q)) &&
                    (clipType == null || row.clipType == clipType) &&
                    (collectionId == null || row.collectionId == collectionId) &&
                    (!pinnedOnly || row.isPinned) &&
                    (!favoritesOnly || row.isFavorite) &&
                    (minCreatedAt == null || row.updatedAt >= minCreatedAt)
            }
            .sortedWith { a, b ->
                if (pinFirst && a.isPinned != b.isPinned) {
                    return@sortedWith if (a.isPinned) -1 else 1
                }
                when (sortOrder) {
                    "OLDEST" -> a.updatedAt.compareTo(b.updatedAt)
                    "MOST_USED" -> b.copyCount.compareTo(a.copyCount)
                    "ALPHABETICAL" -> {
                        val aKey = (a.title.ifEmpty { a.content }).lowercase()
                        val bKey = (b.title.ifEmpty { b.content }).lowercase()
                        aKey.compareTo(bKey)
                    }
                    else -> b.updatedAt.compareTo(a.updatedAt)
                }
            }
            .take(limit)
    }

    override fun observeClipById(id: Long): Flow<ClipWithCollectionRow?> =
        items.map { list -> list.firstOrNull { it.id == id }?.let(::toRow) }

    override suspend fun getClipEntityById(id: Long): ClipEntity? =
        items.value.firstOrNull { it.id == id }

    override suspend fun findByContentHash(hash: String): ClipEntity? =
        items.value.filter { it.contentHash == hash }.maxByOrNull { it.updatedAt }

    override suspend fun getAllClipsSnapshot(): List<ClipEntity> =
        items.value.sortedByDescending { it.updatedAt }

    override suspend fun insertClip(clip: ClipEntity): Long {
        val assigned = if (clip.id == 0L) nextId++ else clip.id
        val saved = clip.copy(id = assigned)
        items.value = items.value.filterNot { it.id == assigned } + saved
        return assigned
    }

    override suspend fun insertClips(clips: List<ClipEntity>): List<Long> =
        clips.map { insertClip(it) }

    override suspend fun updateClip(clip: ClipEntity) {
        items.value = items.value.map { if (it.id == clip.id) clip else it }
    }

    override suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long) {
        items.value = items.value.map {
            if (it.id == id) it.copy(isPinned = pinned, updatedAt = updatedAt) else it
        }
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long) {
        items.value = items.value.map {
            if (it.id == id) it.copy(isFavorite = favorite, updatedAt = updatedAt) else it
        }
    }

    override suspend fun recordClipCopy(id: Long, timestamp: Long) {
        items.value = items.value.map {
            if (it.id == id) {
                it.copy(copyCount = it.copyCount + 1, lastCopiedAt = timestamp, updatedAt = timestamp)
            } else {
                it
            }
        }
    }

    override suspend fun moveClipsToCollection(ids: List<Long>, collectionId: Long?, timestamp: Long) {
        val idSet = ids.toSet()
        items.value = items.value.map {
            if (it.id in idSet) it.copy(collectionId = collectionId, updatedAt = timestamp) else it
        }
    }

    override suspend fun getClipIdAndImageById(id: Long): ClipIdImageRow? =
        items.value.firstOrNull { it.id == id }?.let { ClipIdImageRow(it.id, it.imageUri) }

    override suspend fun getClipIdsAndImagesByIds(ids: List<Long>): List<ClipIdImageRow> {
        val idSet = ids.toSet()
        return items.value.filter { it.id in idSet }.map { ClipIdImageRow(it.id, it.imageUri) }
    }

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
        val idSet = ids.toSet()
        items.value = items.value.filterNot { it.id in idSet }
    }

    override suspend fun deleteUnprotectedOlderThan(cutoffMillis: Long): Int {
        val before = items.value.size
        items.value = items.value.filterNot { !it.isPinned && !it.isFavorite && it.updatedAt < cutoffMillis }
        return before - items.value.size
    }

    override suspend fun trimUnprotectedHistory(keepCount: Int): Int {
        val unprotected = items.value.filter { !it.isPinned && !it.isFavorite }.sortedByDescending { it.updatedAt }
        if (unprotected.size <= keepCount) return 0
        val toRemove = unprotected.drop(keepCount).map { it.id }.toSet()
        items.value = items.value.filterNot { it.id in toRemove }
        return toRemove.size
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
        observeFilteredClips("", null, null, true, false, null, "NEWEST", true, limit)

    override fun observeFavoriteClipsFast(limit: Int): Flow<List<ClipWithCollectionRow>> =
        observeFilteredClips("", null, null, false, true, null, "NEWEST", true, limit)

    override fun observeTotalCount(): Flow<Int> = items.map { it.size }
    override fun observePinnedCount(): Flow<Int> = items.map { list -> list.count { it.isPinned } }
    override fun observeFavoriteCount(): Flow<Int> = items.map { list -> list.count { it.isFavorite } }
    override fun observeEstimatedStorageBytes(): Flow<Long> =
        items.map { list -> list.sumOf { (it.characterCount + it.title.length + 128).toLong() } }

    override fun observeVaultStats(): Flow<VaultStatsRow> =
        items.map { list ->
            var pinned = 0
            var favorite = 0
            var bytes = 0L
            for (clip in list) {
                if (clip.isPinned) pinned++
                if (clip.isFavorite) favorite++
                bytes += (clip.characterCount + clip.title.length + 128).toLong()
            }
            VaultStatsRow(
                totalClips = list.size,
                pinnedClips = pinned,
                favoriteClips = favorite,
                estimatedBytes = bytes,
            )
        }
}
