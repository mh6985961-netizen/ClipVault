package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ClipVaultDatabase
import com.example.data.repository.ClipRepository
import com.example.data.repository.SaveClipResult
import com.example.domain.model.AutoDeletePolicy
import com.example.domain.model.ClipDateFilter
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.ClipType
import com.example.domain.model.CollectionIcons
import com.example.domain.model.DuplicatePolicy
import com.example.domain.model.QuickFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClipRepositoryDatabaseTest {

    private lateinit var database: ClipVaultDatabase
    private lateinit var repository: ClipRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = ClipVaultDatabase.createInMemory(context)
        repository = ClipRepository(database.clipDao(), database.collectionDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `initializes default collections and manages collection CRUD safely`() = runTest {
        repository.ensureDefaultCollectionsInitialized()
        val initial = repository.observeCollections().first()
        assertEquals(4, initial.size)

        val customId = repository.createCollection("Receipts", CollectionIcons.RECEIPT, 0xFF9C4418)
        repository.saveClip(
            content = "Order #94821",
            type = ClipType.TEXT,
            collectionId = customId,
        )

        val withCount = repository.observeCollectionById(customId).first()
        assertEquals("Receipts", withCount?.name)
        assertEquals(1, withCount?.clipCount)

        // Rename collection
        repository.updateCollection(customId, "Tax Receipts", CollectionIcons.RECEIPT, 0xFF1F6A4A)
        assertEquals("Tax Receipts", repository.observeCollectionById(customId).first()?.name)

        // Deleting collection preserves clips via ForeignKey.SET_NULL
        repository.deleteCollection(customId)
        val remainingClips = repository.observeClips().first()
        assertEquals(1, remainingClips.size)
        assertNull(remainingClips.first().collectionId)
    }

    @Test
    fun `handles duplicate policies search sorting filters and pin favorite independence`() = runTest {
        val colId = repository.createCollection("Research", CollectionIcons.LINK, 0xFF1E539B)

        val first = repository.saveClip(
            content = "https://m3.material.io/blog/building-with-m3-expressive",
            type = ClipType.LINK,
            title = "Material Expressive",
            collectionId = colId,
            nowMillis = 1_000L,
        )
        assertTrue(first is SaveClipResult.Inserted)
        val firstId = (first as SaveClipResult.Inserted).clipId

        // Duplicate policy: IGNORE
        val skipped = repository.saveClip(
            content = "https://m3.material.io/blog/building-with-m3-expressive",
            type = ClipType.LINK,
            duplicatePolicy = DuplicatePolicy.IGNORE,
        )
        assertEquals(SaveClipResult.SkippedDuplicate, skipped)

        // Duplicate policy: UPDATE_TIMESTAMP increments copy count
        val refreshed = repository.saveClip(
            content = "https://m3.material.io/blog/building-with-m3-expressive",
            type = ClipType.LINK,
            duplicatePolicy = DuplicatePolicy.UPDATE_TIMESTAMP,
            nowMillis = 2_000L,
        )
        assertTrue(refreshed is SaveClipResult.UpdatedDuplicate)
        assertEquals(2, repository.observeClipById(firstId).first()?.copyCount)

        // Second clip
        val second = repository.saveClip(
            content = "Alpha note content",
            type = ClipType.TEXT,
            title = "Alpha",
            nowMillis = 3_000L,
        ) as SaveClipResult.Inserted

        // Pin AND favorite the same clip simultaneously
        repository.togglePin(firstId, true)
        repository.toggleFavorite(firstId, true)
        val updatedFirst = repository.observeClipById(firstId).first()!!
        assertTrue(updatedFirst.isPinned)
        assertTrue(updatedFirst.isFavorite)
        assertEquals(1, repository.observePinnedClips().first().size)
        assertEquals(1, repository.observeFavoriteClips().first().size)

        // Case-insensitive search by collection name
        val byCollection = repository.observeClips(query = "rEsEaRcH").first()
        assertEquals(1, byCollection.size)
        assertEquals(firstId, byCollection.first().id)

        // QuickFilter.LINKS
        val onlyLinks = repository.observeClips(quickFilter = QuickFilter.LINKS).first()
        assertEquals(1, onlyLinks.size)

        // Alphabetical sort keeps pinned first, then sorts cleanly
        repository.togglePin(firstId, false)
        val alphabetical = repository.observeClips(sortOrder = ClipSortOrder.ALPHABETICAL).first()
        assertEquals(second.clipId, alphabetical.first().id)

        // Most-used sort puts clip with copyCount=2 first
        val mostUsed = repository.observeClips(sortOrder = ClipSortOrder.MOST_USED).first()
        assertEquals(firstId, mostUsed.first().id)
    }

    @Test
    fun `auto cleanup preserves pinned and favorited clips and backup round trips cleanly`() = runTest {
        val now = 100L * 24L * 60L * 60L * 1000L
        val oldTime = now - (10L * 24L * 60L * 60L * 1000L)

        val oldRegular = repository.saveClip("Old regular", ClipType.TEXT, nowMillis = oldTime) as SaveClipResult.Inserted
        val oldPinned = repository.saveClip("Old pinned", ClipType.TEXT, isPinned = true, nowMillis = oldTime) as SaveClipResult.Inserted
        val oldFav = repository.saveClip("Old fav", ClipType.TEXT, isFavorite = true, nowMillis = oldTime) as SaveClipResult.Inserted
        val recent = repository.saveClip("Recent clip", ClipType.TEXT, nowMillis = now - 1000L) as SaveClipResult.Inserted

        val removed = repository.runAutoCleanup(
            autoDeletePolicy = AutoDeletePolicy.AFTER_7_DAYS,
            maxHistoryItems = 500,
            nowMillis = now,
        )
        assertEquals(1, removed)
        val remainingIds = repository.observeClips(dateFilter = ClipDateFilter.ALL_TIME, nowMillis = now).first().map { it.id }.toSet()
        assertTrue(oldRegular.clipId !in remainingIds)
        assertTrue(oldPinned.clipId in remainingIds)
        assertTrue(oldFav.clipId in remainingIds)
        assertTrue(recent.clipId in remainingIds)

        // Export -> Clear -> Import round trip + duplicate skip on re-import
        val exportedJson = repository.exportVaultJson()
        repository.clearHistory(includePinned = true)
        assertEquals(0, repository.observeClips().first().size)

        val import1 = repository.importVaultJson(exportedJson).getOrThrow()
        assertEquals(3, import1.clipsImported)
        assertEquals(0, import1.duplicatesSkipped)

        val import2 = repository.importVaultJson(exportedJson).getOrThrow()
        assertEquals(0, import2.clipsImported)
        assertEquals(3, import2.duplicatesSkipped)
    }
}
