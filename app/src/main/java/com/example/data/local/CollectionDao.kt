package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {

    @Query(
        """
        SELECT col.id, col.name, col.icon_key, col.color_argb, col.is_default,
               col.sort_order, col.created_at, COUNT(c.id) AS clip_count
        FROM collections col
        LEFT JOIN clips c ON c.collection_id = col.id
        GROUP BY col.id
        ORDER BY col.sort_order ASC, col.created_at ASC
        """,
    )
    fun observeCollectionsWithCounts(): Flow<List<CollectionWithCountRow>>

    @Query(
        """
        SELECT col.id, col.name, col.icon_key, col.color_argb, col.is_default,
               col.sort_order, col.created_at, COUNT(c.id) AS clip_count
        FROM collections col
        LEFT JOIN clips c ON c.collection_id = col.id
        WHERE col.id = :id
        GROUP BY col.id
        LIMIT 1
        """,
    )
    fun observeCollectionById(id: Long): Flow<CollectionWithCountRow?>

    @Query("SELECT * FROM collections WHERE id = :id LIMIT 1")
    suspend fun getCollectionById(id: Long): CollectionEntity?

    @Query("SELECT * FROM collections ORDER BY sort_order ASC, created_at ASC")
    suspend fun getAllCollectionsSnapshot(): List<CollectionEntity>

    @Query("SELECT COUNT(*) FROM collections")
    suspend fun getCollectionCount(): Int

    @Query("SELECT COUNT(*) FROM collections")
    fun observeCollectionCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: CollectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollections(collections: List<CollectionEntity>): List<Long>

    @Update
    suspend fun updateCollection(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollectionById(id: Long)
}
