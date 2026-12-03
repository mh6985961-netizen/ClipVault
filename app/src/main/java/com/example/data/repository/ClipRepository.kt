package com.example.data.repository

import com.example.data.backup.VaultBackupManager
import com.example.data.backup.VaultImportSummary
import com.example.data.local.ClipDao
import com.example.data.local.ClipEntity
import com.example.data.local.ClipVaultDatabase
import com.example.data.local.ClipWithCollectionRow
import com.example.data.local.CollectionDao
import com.example.data.local.CollectionEntity
import com.example.data.local.CollectionWithCountRow
import com.example.domain.model.AutoDeletePolicy
import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipDateFilter
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.ClipType
import com.example.domain.model.DuplicatePolicy
import com.example.domain.model.QuickFilter
import com.example.domain.model.VaultStorageStats
import com.example.domain.model.countWords
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed interface SaveClipResult {
    data class Inserted(
        val clipId: Long,
        val trimmedClipIds: List<Long> = emptyList(),
    ) : SaveClipResult
    data class UpdatedDuplicate(val clipId: Long) : SaveClipResult
    data object SkippedDuplicate : SaveClipResult
    data object IgnoredEmpty : SaveClipResult
}

class ClipRepository(
    private val clipDao: ClipDao,
    private val collectionDao: CollectionDao,
    private val backupManager: VaultBackupManager = VaultBackupManager(),
    private val deleteLocalImageUri: (String) -> Unit = {},
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
) {

    suspend fun ensureDefaultCollectionsInitialized() = withContext(Dispatchers.IO) {
        if (collectionDao.getCollectionCount() == 0) {
            collectionDao.insertCollections(ClipVaultDatabase.defaultCollections())
        }
    }

    fun observeClips(
        query: String = "",
        quickFilter: QuickFilter = QuickFilter.ALL,
        collectionId: Long? = null,
        dateFilter: ClipDateFilter = ClipDateFilter.ALL_TIME,
        sortOrder: ClipSortOrder = ClipSortOrder.NEWEST,
        nowMillis: Long = System.currentTimeMillis(),
        limit: Int = 500,
    ): Flow<List<ClipItem>> {
        val clipTypeFilter = when (quickFilter) {
            QuickFilter.TEXT -> ClipType.TEXT.name
            QuickFilter.LINKS -> ClipType.LINK.name
            QuickFilter.CODE -> ClipType.CODE.name
            QuickFilter.IMAGES -> ClipType.IMAGE.name
            QuickFilter.FILES -> ClipType.FILE.name
            else -> null
        }
        val pinnedOnly = quickFilter == QuickFilter.PINNED
        val favoritesOnly = quickFilter == QuickFilter.FAVORITES

        val effectiveDateCutoff = when {
            quickFilter == QuickFilter.RECENT -> nowMillis - ClipDateFilter.TODAY.durationMillis!!
            dateFilter.durationMillis != null -> nowMillis - dateFilter.durationMillis
            else -> null
        }

        return clipDao.observeFilteredClips(
            query = query.trim(),
            clipType = clipTypeFilter,
            collectionId = collectionId,
            pinnedOnly = pinnedOnly,
            favoritesOnly = favoritesOnly,
            minCreatedAt = effectiveDateCutoff,
            sortOrder = sortOrder.name,
            pinFirst = true,
            limit = limit,
        )
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()
    }

    fun observePinnedClips(limit: Int = 500): Flow<List<ClipItem>> =
        clipDao.observePinnedClipsFast(limit = limit)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    fun observeFavoriteClips(limit: Int = 500): Flow<List<ClipItem>> =
        clipDao.observeFavoriteClipsFast(limit = limit)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    fun observeClipById(id: Long): Flow<ClipItem?> =
        clipDao.observeClipById(id)
            .map { it?.toDomain() }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    suspend fun getClipById(id: Long): ClipItem? = withContext(Dispatchers.IO) {
        clipDao.observeClipById(id).first()?.toDomain()
    }

    fun observeCollections(): Flow<List<ClipCollection>> =
        collectionDao.observeCollectionsWithCounts()
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    fun observeCollectionById(id: Long): Flow<ClipCollection?> =
        collectionDao.observeCollectionById(id)
            .map { it?.toDomain() }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    fun observeStorageStats(): Flow<VaultStorageStats> = combine(
        clipDao.observeVaultStats(),
        collectionDao.observeCollectionCount(),
    ) { stats, collections ->
        VaultStorageStats(
            totalClips = stats.totalClips,
            pinnedClips = stats.pinnedClips,
            favoriteClips = stats.favoriteClips,
            totalCollections = collections,
            estimatedBytes = stats.estimatedBytes,
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()

    suspend fun saveClip(
        content: String,
        type: ClipType,
        title: String = "",
        collectionId: Long? = null,
        isPinned: Boolean = false,
        isFavorite: Boolean = false,
        isSensitive: Boolean = false,
        sensitiveReason: String? = null,
        imageUri: String? = null,
        mimeType: String? = null,
        duplicatePolicy: DuplicatePolicy = DuplicatePolicy.UPDATE_TIMESTAMP,
        maxHistoryItems: Int = 500,
        nowMillis: Long = System.currentTimeMillis(),
    ): SaveClipResult = withContext(Dispatchers.IO) {
        if (content.isBlank() && imageUri.isNullOrBlank()) {
            return@withContext SaveClipResult.IgnoredEmpty
        }

        val normalizedKey = if (!imageUri.isNullOrBlank()) {
            "IMG:$imageUri:${content.trim()}"
        } else {
            content.trim()
        }
        val hash = sha256(normalizedKey)
        var outcome: SaveClipResult = SaveClipResult.IgnoredEmpty
        var trimmedRows: List<com.example.data.local.ClipIdImageRow> = emptyList()

        runInTransaction {
            val existing = clipDao.findByContentHash(hash)
            if (existing != null) {
                when (duplicatePolicy) {
                    DuplicatePolicy.IGNORE -> {
                        outcome = SaveClipResult.SkippedDuplicate
                        return@runInTransaction
                    }
                    DuplicatePolicy.UPDATE_TIMESTAMP -> {
                        clipDao.recordClipCopy(existing.id, nowMillis)
                        outcome = SaveClipResult.UpdatedDuplicate(existing.id)
                        return@runInTransaction
                    }
                    DuplicatePolicy.KEEP_BOTH -> Unit
                }
            }

            val entity = ClipEntity(
                title = title.trim().take(140),
                content = content,
                clipType = type.name,
                collectionId = collectionId,
                isPinned = isPinned,
                isFavorite = isFavorite,
                isSensitive = isSensitive,
                sensitiveReason = sensitiveReason,
                imageUri = imageUri,
                mimeType = mimeType,
                contentHash = hash,
                copyCount = 1,
                characterCount = content.length,
                wordCount = countWords(content),
                createdAt = nowMillis,
                updatedAt = nowMillis,
                lastCopiedAt = nowMillis,
            )

            val insertedId = clipDao.insertClip(entity)
            if (maxHistoryItems > 0) {
                trimmedRows = clipDao.getTrimmedUnprotectedIdsAndImages(maxHistoryItems)
                if (trimmedRows.isNotEmpty()) {
                    clipDao.trimUnprotectedHistory(maxHistoryItems)
                }
            }
            outcome = SaveClipResult.Inserted(
                clipId = insertedId,
                trimmedClipIds = trimmedRows.map { it.id },
            )
        }

        // Delete trimmed image files only after the DB transaction commits
        trimmedRows.forEach { it.imageUri?.let(deleteLocalImageUri) }
        outcome
    }

    suspend fun updateClip(
        clipId: Long,
        title: String,
        content: String,
        type: ClipType,
        collectionId: Long?,
        isPinned: Boolean,
        isFavorite: Boolean,
        isSensitive: Boolean,
        sensitiveReason: String?,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        val current = clipDao.getClipEntityById(clipId) ?: return@withContext false
        val normalizedKey = if (!current.imageUri.isNullOrBlank()) {
            "IMG:${current.imageUri}:${content.trim()}"
        } else {
            content.trim()
        }
        clipDao.updateClip(
            current.copy(
                title = title.trim().take(140),
                content = content,
                clipType = type.name,
                collectionId = collectionId,
                isPinned = isPinned,
                isFavorite = isFavorite,
                isSensitive = isSensitive,
                sensitiveReason = sensitiveReason,
                contentHash = sha256(normalizedKey),
                characterCount = content.length,
                wordCount = countWords(content),
                updatedAt = nowMillis,
            ),
        )
        true
    }

    suspend fun togglePin(clipId: Long, pinned: Boolean) = withContext(Dispatchers.IO) {
        clipDao.setPinned(clipId, pinned, System.currentTimeMillis())
    }

    suspend fun toggleFavorite(clipId: Long, favorite: Boolean) = withContext(Dispatchers.IO) {
        clipDao.setFavorite(clipId, favorite, System.currentTimeMillis())
    }

    suspend fun recordCopy(clipId: Long) = withContext(Dispatchers.IO) {
        clipDao.recordClipCopy(clipId, System.currentTimeMillis())
    }

    suspend fun moveClipsToCollection(clipIds: Collection<Long>, collectionId: Long?) =
        withContext(Dispatchers.IO) {
            if (clipIds.isEmpty()) return@withContext
            clipDao.moveClipsToCollection(clipIds.toList(), collectionId, System.currentTimeMillis())
        }

    suspend fun deleteClip(clipId: Long) = withContext(Dispatchers.IO) {
        var target: com.example.data.local.ClipIdImageRow? = null
        runInTransaction {
            target = clipDao.getClipIdAndImageById(clipId)
            clipDao.deleteClipById(clipId)
        }
        target?.imageUri?.let(deleteLocalImageUri)
    }

    suspend fun deleteClips(clipIds: Collection<Long>) = withContext(Dispatchers.IO) {
        if (clipIds.isEmpty()) return@withContext
        val idList = clipIds.toList()
        var targets: List<com.example.data.local.ClipIdImageRow> = emptyList()
        runInTransaction {
            targets = clipDao.getClipIdsAndImagesByIds(idList)
            clipDao.deleteClipsByIds(idList)
        }
        targets.forEach { it.imageUri?.let(deleteLocalImageUri) }
    }

    suspend fun clearHistory(includePinned: Boolean): Int =
        clearHistoryAndReturnDeletedIds(includePinned).size

    suspend fun clearHistoryAndReturnDeletedIds(includePinned: Boolean): List<Long> =
        withContext(Dispatchers.IO) {
            var targets: List<com.example.data.local.ClipIdImageRow> = emptyList()
            runInTransaction {
                targets = if (includePinned) {
                    clipDao.getAllClipIdsAndImages()
                } else {
                    clipDao.getUnpinnedClipIdsAndImages()
                }
                if (includePinned) {
                    clipDao.clearAllClips()
                } else {
                    clipDao.clearUnpinnedClips()
                }
            }
            targets.forEach { it.imageUri?.let(deleteLocalImageUri) }
            targets.map { it.id }
        }

    suspend fun runAutoCleanup(
        autoDeletePolicy: AutoDeletePolicy,
        maxHistoryItems: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int = runAutoCleanupAndReturnDeletedIds(autoDeletePolicy, maxHistoryItems, nowMillis).size

    suspend fun runAutoCleanupAndReturnDeletedIds(
        autoDeletePolicy: AutoDeletePolicy,
        maxHistoryItems: Int,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<Long> = withContext(Dispatchers.IO) {
        val deletedRows = mutableListOf<com.example.data.local.ClipIdImageRow>()
        runInTransaction {
            val maxAge = autoDeletePolicy.maxAgeMillis
            if (maxAge != null) {
                val cutoff = nowMillis - maxAge
                val expired = clipDao.getUnprotectedOlderThanIdsAndImages(cutoff)
                if (expired.isNotEmpty()) {
                    clipDao.deleteUnprotectedOlderThan(cutoff)
                    deletedRows.addAll(expired)
                }
            }
            if (maxHistoryItems > 0) {
                val trimmed = clipDao.getTrimmedUnprotectedIdsAndImages(maxHistoryItems)
                if (trimmed.isNotEmpty()) {
                    clipDao.trimUnprotectedHistory(maxHistoryItems)
                    deletedRows.addAll(trimmed)
                }
            }
        }
        deletedRows.forEach { it.imageUri?.let(deleteLocalImageUri) }
        deletedRows.map { it.id }.distinct()
    }

    // Collection CRUD

    suspend fun createCollection(
        name: String,
        iconKey: String,
        colorArgb: Long,
    ): Long = withContext(Dispatchers.IO) {
        val cleanName = name.trim().take(60)
        require(cleanName.isNotEmpty()) { "Collection name cannot be empty" }
        val nextSortOrder = collectionDao.getCollectionCount()
        collectionDao.insertCollection(
            CollectionEntity(
                name = cleanName,
                iconKey = iconKey,
                colorArgb = colorArgb,
                isDefault = false,
                sortOrder = nextSortOrder,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun updateCollection(
        id: Long,
        name: String,
        iconKey: String,
        colorArgb: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        val current = collectionDao.getCollectionById(id) ?: return@withContext false
        val cleanName = name.trim().take(60)
        if (cleanName.isEmpty()) return@withContext false
        collectionDao.updateCollection(
            current.copy(
                name = cleanName,
                iconKey = iconKey,
                colorArgb = colorArgb,
            ),
        )
        true
    }

    suspend fun deleteCollection(id: Long) = withContext(Dispatchers.IO) {
        collectionDao.deleteCollectionById(id)
    }

    // Backup & Restore

    suspend fun exportVaultJson(): String = withContext(Dispatchers.IO) {
        val collections = collectionDao.getAllCollectionsSnapshot()
        val clips = clipDao.getAllClipsSnapshot()
        backupManager.serialize(collections, clips)
    }

    suspend fun importVaultJson(rawJson: String): Result<VaultImportSummary> =
        withContext(Dispatchers.IO) {
            val parsedResult = backupManager.parseAndValidate(rawJson)
            val payload = parsedResult.getOrElse { return@withContext Result.failure(it) }

            var collectionsImported = 0
            var clipsImported = 0
            var duplicatesSkipped = 0

            runInTransaction {
                val existingCollections = collectionDao.getAllCollectionsSnapshot()
                val existingByName = existingCollections
                    .associateBy { it.name.lowercase() }
                    .toMutableMap()
                val idMap = mutableMapOf<Long, Long>()

                for (dto in payload.collections) {
                    val key = dto.name.lowercase()
                    val match = existingByName[key]
                    if (match != null) {
                        idMap[dto.id] = match.id
                    } else {
                        val entity = CollectionEntity(
                            name = dto.name,
                            iconKey = dto.iconKey,
                            colorArgb = dto.colorArgb,
                            isDefault = false,
                            sortOrder = existingByName.size,
                            createdAt = dto.createdAt,
                        )
                        val newId = collectionDao.insertCollection(entity)
                        idMap[dto.id] = newId
                        existingByName[key] = entity.copy(id = newId)
                        collectionsImported++
                    }
                }

                // Preload existing content hashes once inside the transaction for O(1) dedup
                val knownHashes = clipDao.getAllClipsSnapshot()
                    .mapTo(HashSet()) { it.contentHash }
                val entitiesToInsert = mutableListOf<ClipEntity>()

                for (dto in payload.clips) {
                    val hash = sha256(dto.content.trim())
                    if (!knownHashes.add(hash)) {
                        duplicatesSkipped++
                        continue
                    }
                    entitiesToInsert.add(
                        ClipEntity(
                            title = dto.title,
                            content = dto.content,
                            clipType = dto.clipType,
                            collectionId = dto.collectionId?.let { idMap[it] },
                            isPinned = dto.isPinned,
                            isFavorite = dto.isFavorite,
                            isSensitive = dto.isSensitive,
                            sensitiveReason = dto.sensitiveReason,
                            mimeType = dto.mimeType,
                            contentHash = hash,
                            copyCount = dto.copyCount,
                            characterCount = dto.content.length,
                            wordCount = countWords(dto.content),
                            createdAt = dto.createdAt,
                            updatedAt = dto.updatedAt,
                            lastCopiedAt = dto.lastCopiedAt,
                        ),
                    )
                }

                if (entitiesToInsert.isNotEmpty()) {
                    clipDao.insertClips(entitiesToInsert)
                    clipsImported = entitiesToInsert.size
                }
            }

            Result.success(
                VaultImportSummary(
                    collectionsImported = collectionsImported,
                    clipsImported = clipsImported,
                    duplicatesSkipped = duplicatesSkipped,
                ),
            )
        }

    companion object {
        private val HEX_DIGITS = charArrayOf(
            '0', '1', '2', '3', '4', '5', '6', '7',
            '8', '9', 'a', 'b', 'c', 'd', 'e', 'f',
        )

        fun sha256(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(value.toByteArray(Charsets.UTF_8))
            val chars = CharArray(hashBytes.size * 2)
            for (i in hashBytes.indices) {
                val b = hashBytes[i].toInt() and 0xFF
                chars[i * 2] = HEX_DIGITS[b ushr 4]
                chars[i * 2 + 1] = HEX_DIGITS[b and 0x0F]
            }
            return String(chars)
        }
    }
}

private fun ClipWithCollectionRow.toDomain(): ClipItem = ClipItem(
    id = id,
    title = title,
    content = content,
    type = ClipType.fromKey(clipType),
    collectionId = collectionId,
    collectionName = collectionName,
    collectionColorArgb = collectionColorArgb,
    collectionIconKey = collectionIconKey,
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

private fun CollectionWithCountRow.toDomain(): ClipCollection = ClipCollection(
    id = id,
    name = name,
    iconKey = iconKey,
    colorArgb = colorArgb,
    isDefault = isDefault,
    sortOrder = sortOrder,
    clipCount = clipCount,
    createdAt = createdAt,
)
