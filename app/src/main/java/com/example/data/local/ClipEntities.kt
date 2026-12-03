package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "collections",
    indices = [
        Index(value = ["sort_order"]),
    ],
)
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "icon_key")
    val iconKey: String,
    @ColumnInfo(name = "color_argb")
    val colorArgb: Long,
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "clips",
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collection_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["collection_id"]),
        Index(value = ["content_hash"]),
        Index(value = ["created_at"]),
        Index(value = ["updated_at"]),
        Index(value = ["is_pinned"]),
        Index(value = ["is_favorite"]),
        Index(value = ["clip_type"]),
    ],
)
data class ClipEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String = "",
    val content: String,
    @ColumnInfo(name = "clip_type")
    val clipType: String,
    @ColumnInfo(name = "collection_id")
    val collectionId: Long? = null,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "is_sensitive")
    val isSensitive: Boolean = false,
    @ColumnInfo(name = "sensitive_reason")
    val sensitiveReason: String? = null,
    @ColumnInfo(name = "image_uri")
    val imageUri: String? = null,
    @ColumnInfo(name = "mime_type")
    val mimeType: String? = null,
    @ColumnInfo(name = "content_hash")
    val contentHash: String,
    @ColumnInfo(name = "copy_count")
    val copyCount: Int = 1,
    @ColumnInfo(name = "character_count")
    val characterCount: Int = 0,
    @ColumnInfo(name = "word_count")
    val wordCount: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = createdAt,
    @ColumnInfo(name = "last_copied_at")
    val lastCopiedAt: Long = createdAt,
)

data class ClipWithCollectionRow(
    val id: Long,
    val title: String,
    val content: String,
    @ColumnInfo(name = "clip_type")
    val clipType: String,
    @ColumnInfo(name = "collection_id")
    val collectionId: Long?,
    @ColumnInfo(name = "collection_name")
    val collectionName: String?,
    @ColumnInfo(name = "collection_color_argb")
    val collectionColorArgb: Long?,
    @ColumnInfo(name = "collection_icon_key")
    val collectionIconKey: String?,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean,
    @ColumnInfo(name = "is_sensitive")
    val isSensitive: Boolean,
    @ColumnInfo(name = "sensitive_reason")
    val sensitiveReason: String?,
    @ColumnInfo(name = "image_uri")
    val imageUri: String?,
    @ColumnInfo(name = "mime_type")
    val mimeType: String?,
    @ColumnInfo(name = "content_hash")
    val contentHash: String,
    @ColumnInfo(name = "copy_count")
    val copyCount: Int,
    @ColumnInfo(name = "character_count")
    val characterCount: Int,
    @ColumnInfo(name = "word_count")
    val wordCount: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "last_copied_at")
    val lastCopiedAt: Long,
)

data class CollectionWithCountRow(
    val id: Long,
    val name: String,
    @ColumnInfo(name = "icon_key")
    val iconKey: String,
    @ColumnInfo(name = "color_argb")
    val colorArgb: Long,
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "clip_count")
    val clipCount: Int,
)

data class ClipIdImageRow(
    val id: Long,
    @ColumnInfo(name = "image_uri")
    val imageUri: String?,
)

data class VaultStatsRow(
    val totalClips: Int,
    val pinnedClips: Int,
    val favoriteClips: Int,
    val estimatedBytes: Long,
)

