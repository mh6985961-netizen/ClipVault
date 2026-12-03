package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipDao {

    @Query(
        """
        SELECT c.id, c.title, c.content, c.clip_type, c.collection_id,
               col.name AS collection_name, col.color_argb AS collection_color_argb,
               col.icon_key AS collection_icon_key,
               c.is_pinned, c.is_favorite, c.is_sensitive, c.sensitive_reason,
               c.image_uri, c.mime_type, c.content_hash, c.copy_count,
               c.character_count, c.word_count, c.created_at, c.updated_at, c.last_copied_at
        FROM clips c
        LEFT JOIN collections col ON c.collection_id = col.id
        WHERE (:query = ''
               OR LOWER(c.content) LIKE '%' || LOWER(:query) || '%'
               OR LOWER(c.title) LIKE '%' || LOWER(:query) || '%'
               OR LOWER(COALESCE(col.name, '')) LIKE '%' || LOWER(:query) || '%'
               OR LOWER(c.clip_type) LIKE '%' || LOWER(:query) || '%')
          AND (:clipType IS NULL OR c.clip_type = :clipType)
          AND (:collectionId IS NULL OR c.collection_id = :collectionId)
          AND (:pinnedOnly = 0 OR c.is_pinned = 1)
          AND (:favoritesOnly = 0 OR c.is_favorite = 1)
          AND (:minCreatedAt IS NULL OR c.updated_at >= :minCreatedAt)
        ORDER BY
          CASE WHEN :pinFirst = 1 THEN c.is_pinned ELSE 0 END DESC,
          CASE WHEN :sortOrder = 'NEWEST' THEN c.updated_at END DESC,
          CASE WHEN :sortOrder = 'OLDEST' THEN c.updated_at END ASC,
          CASE WHEN :sortOrder = 'MOST_USED' THEN c.copy_count END DESC,
          CASE WHEN :sortOrder = 'ALPHABETICAL' THEN LOWER(CASE WHEN c.title != '' THEN c.title ELSE c.content END) END ASC,
          c.updated_at DESC
        LIMIT :limit
        """,
    )
    fun observeFilteredClips(
        query: String,
        clipType: String?,
        collectionId: Long?,
        pinnedOnly: Boolean,
        favoritesOnly: Boolean,
        minCreatedAt: Long?,
        sortOrder: String,
        pinFirst: Boolean = true,
        limit: Int = 500,
    ): Flow<List<ClipWithCollectionRow>>

    @Query(
        """
        SELECT c.id, c.title, c.content, c.clip_type, c.collection_id,
               col.name AS collection_name, col.color_argb AS collection_color_argb,
               col.icon_key AS collection_icon_key,
               c.is_pinned, c.is_favorite, c.is_sensitive, c.sensitive_reason,
               c.image_uri, c.mime_type, c.content_hash, c.copy_count,
               c.character_count, c.word_count, c.created_at, c.updated_at, c.last_copied_at
        FROM clips c
        LEFT JOIN collections col ON c.collection_id = col.id
        WHERE c.id = :id
        LIMIT 1
        """,
    )
    fun observeClipById(id: Long): Flow<ClipWithCollectionRow?>

    @Query("SELECT * FROM clips WHERE id = :id LIMIT 1")
    suspend fun getClipEntityById(id: Long): ClipEntity?

    @Query("SELECT * FROM clips WHERE content_hash = :hash ORDER BY updated_at DESC LIMIT 1")
    suspend fun findByContentHash(hash: String): ClipEntity?

    @Query("SELECT * FROM clips ORDER BY updated_at DESC")
    suspend fun getAllClipsSnapshot(): List<ClipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClip(clip: ClipEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClips(clips: List<ClipEntity>): List<Long>

    @Update
    suspend fun updateClip(clip: ClipEntity)

    @Query("UPDATE clips SET is_pinned = :pinned, updated_at = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE clips SET is_favorite = :favorite, updated_at = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long)

    @Query("UPDATE clips SET copy_count = copy_count + 1, last_copied_at = :timestamp, updated_at = :timestamp WHERE id = :id")
    suspend fun recordClipCopy(id: Long, timestamp: Long)

    @Query("UPDATE clips SET collection_id = :collectionId, updated_at = :timestamp WHERE id IN (:ids)")
    suspend fun moveClipsToCollection(ids: List<Long>, collectionId: Long?, timestamp: Long)

    @Query("SELECT id, image_uri FROM clips WHERE id = :id LIMIT 1")
    suspend fun getClipIdAndImageById(id: Long): ClipIdImageRow?

    @Query("SELECT id, image_uri FROM clips WHERE id IN (:ids)")
    suspend fun getClipIdsAndImagesByIds(ids: List<Long>): List<ClipIdImageRow>

    @Query("SELECT id, image_uri FROM clips WHERE is_pinned = 0")
    suspend fun getUnpinnedClipIdsAndImages(): List<ClipIdImageRow>

    @Query("SELECT id, image_uri FROM clips")
    suspend fun getAllClipIdsAndImages(): List<ClipIdImageRow>

    @Query("SELECT id, image_uri FROM clips WHERE is_pinned = 0 AND is_favorite = 0 AND updated_at < :cutoffMillis")
    suspend fun getUnprotectedOlderThanIdsAndImages(cutoffMillis: Long): List<ClipIdImageRow>

    @Query(
        """
        SELECT id, image_uri FROM clips
        WHERE is_pinned = 0 AND is_favorite = 0
        ORDER BY updated_at DESC
        LIMIT -1 OFFSET :keepCount
        """,
    )
    suspend fun getTrimmedUnprotectedIdsAndImages(keepCount: Int): List<ClipIdImageRow>

    @Query("DELETE FROM clips WHERE id = :id")
    suspend fun deleteClipById(id: Long)

    @Query("DELETE FROM clips WHERE id IN (:ids)")
    suspend fun deleteClipsByIds(ids: List<Long>)

    @Query("DELETE FROM clips WHERE is_pinned = 0 AND is_favorite = 0 AND updated_at < :cutoffMillis")
    suspend fun deleteUnprotectedOlderThan(cutoffMillis: Long): Int

    @Query(
        """
        DELETE FROM clips
        WHERE id IN (
            SELECT id FROM clips
            WHERE is_pinned = 0 AND is_favorite = 0
            ORDER BY updated_at DESC
            LIMIT -1 OFFSET :keepCount
        )
        """,
    )
    suspend fun trimUnprotectedHistory(keepCount: Int): Int

    @Query("DELETE FROM clips WHERE is_pinned = 0")
    suspend fun clearUnpinnedClips(): Int

    @Query("DELETE FROM clips")
    suspend fun clearAllClips(): Int

    @Query("SELECT COUNT(*) FROM clips")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM clips WHERE is_pinned = 1")
    fun observePinnedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM clips WHERE is_favorite = 1")
    fun observeFavoriteCount(): Flow<Int>

    @Query(
        """
        SELECT c.id, c.title, c.content, c.clip_type, c.collection_id,
               col.name AS collection_name, col.color_argb AS collection_color_argb,
               col.icon_key AS collection_icon_key,
               c.is_pinned, c.is_favorite, c.is_sensitive, c.sensitive_reason,
               c.image_uri, c.mime_type, c.content_hash, c.copy_count,
               c.character_count, c.word_count, c.created_at, c.updated_at, c.last_copied_at
        FROM clips c
        LEFT JOIN collections col ON c.collection_id = col.id
        WHERE c.is_pinned = 1
        ORDER BY c.updated_at DESC
        LIMIT :limit
        """,
    )
    fun observePinnedClipsFast(limit: Int = 500): Flow<List<ClipWithCollectionRow>>

    @Query(
        """
        SELECT c.id, c.title, c.content, c.clip_type, c.collection_id,
               col.name AS collection_name, col.color_argb AS collection_color_argb,
               col.icon_key AS collection_icon_key,
               c.is_pinned, c.is_favorite, c.is_sensitive, c.sensitive_reason,
               c.image_uri, c.mime_type, c.content_hash, c.copy_count,
               c.character_count, c.word_count, c.created_at, c.updated_at, c.last_copied_at
        FROM clips c
        LEFT JOIN collections col ON c.collection_id = col.id
        WHERE c.is_favorite = 1
        ORDER BY c.is_pinned DESC, c.updated_at DESC
        LIMIT :limit
        """,
    )
    fun observeFavoriteClipsFast(limit: Int = 500): Flow<List<ClipWithCollectionRow>>

    @Query("SELECT COALESCE(SUM(character_count + LENGTH(title) + 128), 0) FROM clips")
    fun observeEstimatedStorageBytes(): Flow<Long>

    @Query(
        """
        SELECT COUNT(*) AS totalClips,
               COALESCE(SUM(CASE WHEN is_pinned = 1 THEN 1 ELSE 0 END), 0) AS pinnedClips,
               COALESCE(SUM(CASE WHEN is_favorite = 1 THEN 1 ELSE 0 END), 0) AS favoriteClips,
               COALESCE(SUM(character_count + LENGTH(title) + 128), 0) AS estimatedBytes
        FROM clips
        """,
    )
    fun observeVaultStats(): Flow<VaultStatsRow>
}
