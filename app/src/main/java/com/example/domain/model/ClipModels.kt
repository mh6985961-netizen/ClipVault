package com.example.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class ClipItem(
    val id: Long = 0L,
    val title: String = "",
    val content: String,
    val type: ClipType = ClipType.TEXT,
    val collectionId: Long? = null,
    val collectionName: String? = null,
    val collectionColorArgb: Long? = null,
    val collectionIconKey: String? = null,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isSensitive: Boolean = false,
    val sensitiveReason: String? = null,
    val imageUri: String? = null,
    val mimeType: String? = null,
    val contentHash: String = "",
    val copyCount: Int = 1,
    val characterCount: Int = content.length,
    val wordCount: Int = countWords(content),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val lastCopiedAt: Long = createdAt,
)

@Immutable
data class ClipCollection(
    val id: Long = 0L,
    val name: String,
    val iconKey: String = CollectionIcons.FOLDER,
    val colorArgb: Long = 0xFF006A6A,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val clipCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Immutable
data class VaultStorageStats(
    val totalClips: Int = 0,
    val pinnedClips: Int = 0,
    val favoriteClips: Int = 0,
    val totalCollections: Int = 0,
    val estimatedBytes: Long = 0L,
)

@Immutable
data class PendingSensitiveClip(
    val content: String,
    val detectedType: ClipType,
    val reason: String,
    val mimeType: String? = null,
)

object CollectionIcons {
    const val FOLDER = "folder"
    const val LINK = "link"
    const val CODE = "code"
    const val WORK = "work"
    const val BOOKMARK = "bookmark"
    const val RECEIPT = "receipt"
    const val IMAGE = "image"
    const val STAR = "star"
    const val LOCK = "lock"
    const val TERMINAL = "terminal"
    const val NOTES = "notes"
    const val SPARK = "spark"

    val allKeys: List<String> = listOf(
        FOLDER, LINK, CODE, WORK, BOOKMARK, RECEIPT,
        IMAGE, STAR, LOCK, TERMINAL, NOTES, SPARK,
    )
}

fun countWords(text: String): Int {
    if (text.isEmpty()) return 0
    var count = 0
    var inWord = false
    for (i in 0 until text.length) {
        if (text[i].isWhitespace()) {
            inWord = false
        } else if (!inWord) {
            inWord = true
            count++
        }
    }
    return count
}
