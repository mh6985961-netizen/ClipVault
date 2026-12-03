package com.example.data.backup

import com.example.data.local.ClipEntity
import com.example.data.local.CollectionEntity
import com.example.domain.model.ClipType
import com.example.domain.model.CollectionIcons
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

@JsonClass(generateAdapter = true)
data class VaultBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val app: String = "ClipVault",
    val collections: List<BackupCollectionDto> = emptyList(),
    val clips: List<BackupClipDto> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_BACKUP_BYTES = 10 * 1024 * 1024 // 10 MB safety cap
    }
}

@JsonClass(generateAdapter = true)
data class BackupCollectionDto(
    val id: Long,
    val name: String,
    val iconKey: String,
    val colorArgb: Long,
    val isDefault: Boolean,
    val sortOrder: Int,
    val createdAt: Long,
)

@JsonClass(generateAdapter = true)
data class BackupClipDto(
    val title: String,
    val content: String,
    val clipType: String,
    val collectionId: Long?,
    val isPinned: Boolean,
    val isFavorite: Boolean,
    val isSensitive: Boolean,
    val sensitiveReason: String?,
    val mimeType: String?,
    val copyCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val lastCopiedAt: Long,
)

data class VaultImportSummary(
    val collectionsImported: Int,
    val clipsImported: Int,
    val duplicatesSkipped: Int,
)

class VaultBackupManager {

    private val moshi: Moshi = Moshi.Builder().build()

    private val adapter = moshi.adapter(VaultBackupPayload::class.java).indent("  ")

    fun serialize(
        collections: List<CollectionEntity>,
        clips: List<ClipEntity>,
        exportedAt: Long = System.currentTimeMillis(),
    ): String {
        val payload = VaultBackupPayload(
            schemaVersion = VaultBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = exportedAt,
            collections = collections.map { col ->
                BackupCollectionDto(
                    id = col.id,
                    name = col.name,
                    iconKey = col.iconKey,
                    colorArgb = col.colorArgb,
                    isDefault = col.isDefault,
                    sortOrder = col.sortOrder,
                    createdAt = col.createdAt,
                )
            },
            clips = clips.map { clip ->
                BackupClipDto(
                    title = clip.title,
                    content = clip.content,
                    clipType = clip.clipType,
                    collectionId = clip.collectionId,
                    isPinned = clip.isPinned,
                    isFavorite = clip.isFavorite,
                    isSensitive = clip.isSensitive,
                    sensitiveReason = clip.sensitiveReason,
                    mimeType = clip.mimeType,
                    copyCount = clip.copyCount,
                    createdAt = clip.createdAt,
                    updatedAt = clip.updatedAt,
                    lastCopiedAt = clip.lastCopiedAt,
                )
            },
        )
        return adapter.toJson(payload)
    }

    fun parseAndValidate(rawJson: String): Result<VaultBackupPayload> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Backup file is empty."))
        }
        if (rawJson.toByteArray(Charsets.UTF_8).size > VaultBackupPayload.MAX_BACKUP_BYTES) {
            return Result.failure(IllegalArgumentException("Backup file exceeds the 10 MB safety limit."))
        }
        return runCatching {
            val parsed = adapter.fromJson(rawJson)
                ?: throw IllegalArgumentException("Backup file could not be parsed.")
            if (parsed.schemaVersion <= 0 || parsed.schemaVersion > VaultBackupPayload.CURRENT_SCHEMA_VERSION) {
                throw IllegalArgumentException("Unsupported backup version: ${parsed.schemaVersion}")
            }
            val sanitizedCollections = parsed.collections.mapNotNull { col ->
                val cleanName = col.name.trim().take(60)
                if (cleanName.isEmpty()) return@mapNotNull null
                col.copy(
                    name = cleanName,
                    iconKey = if (col.iconKey in CollectionIcons.allKeys) col.iconKey else CollectionIcons.FOLDER,
                )
            }
            val sanitizedClips = parsed.clips.mapNotNull { clip ->
                if (clip.content.isBlank()) return@mapNotNull null
                clip.copy(
                    title = clip.title.trim().take(140),
                    clipType = ClipType.fromKey(clip.clipType).name,
                    copyCount = clip.copyCount.coerceAtLeast(1),
                )
            }
            parsed.copy(
                collections = sanitizedCollections,
                clips = sanitizedClips,
            )
        }
    }
}
