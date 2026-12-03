package com.example.domain.tools

import androidx.compose.runtime.Immutable
import com.example.domain.model.ClipType
import com.example.domain.model.countWords
import com.squareup.moshi.JsonClass

@Immutable
@JsonClass(generateAdapter = true)
data class SmartTag(
    val id: String,
    val name: String,
    val colorArgb: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

@Immutable
@JsonClass(generateAdapter = true)
data class ClipTagBinding(
    val clipId: Long,
    val tagIds: List<String> = emptyList(),
)

@Immutable
@JsonClass(generateAdapter = true)
data class ClipRevisionSnapshot(
    val id: String,
    val clipId: Long,
    val title: String,
    val content: String,
    val typeName: String,
    val capturedAt: Long,
    val characterCount: Int = content.length,
    val wordCount: Int = countWords(content),
    val changeSummary: String = "",
) {
    val clipType: ClipType
        get() = ClipType.entries.firstOrNull { it.name == typeName } ?: ClipType.TEXT
}

@Immutable
data class RevisionDiffSummary(
    val addedLines: Int,
    val removedLines: Int,
    val unchangedLines: Int,
    val charDelta: Int,
    val wordDelta: Int,
    val lineEntries: List<RevisionDiffLine>,
)

enum class DiffLineKind {
    UNCHANGED,
    ADDED,
    REMOVED,
}

@Immutable
data class RevisionDiffLine(
    val kind: DiffLineKind,
    val text: String,
    val lineNumber: Int,
)

/**
 * Pure-Kotlin offline engine for Smart Tag recommendations, color palette tokens,
 * and line-by-line revision snapshot comparison.
 */
class RevisionAndTagEngine {

    fun computeRevisionDiff(
        olderContent: String,
        newerContent: String,
    ): RevisionDiffSummary {
        val oldLines = if (olderContent.isEmpty()) emptyList() else olderContent.replace("\r\n", "\n").lines()
        val newLines = if (newerContent.isEmpty()) emptyList() else newerContent.replace("\r\n", "\n").lines()

        val lcsMatrix = Array(oldLines.size + 1) { IntArray(newLines.size + 1) }
        for (i in oldLines.indices.reversed()) {
            for (j in newLines.indices.reversed()) {
                lcsMatrix[i][j] = if (oldLines[i] == newLines[j]) {
                    1 + lcsMatrix[i + 1][j + 1]
                } else {
                    maxOf(lcsMatrix[i + 1][j], lcsMatrix[i][j + 1])
                }
            }
        }

        val entries = mutableListOf<RevisionDiffLine>()
        var i = 0
        var j = 0
        var added = 0
        var removed = 0
        var unchanged = 0
        var runningNumber = 1

        while (i < oldLines.size && j < newLines.size) {
            when {
                oldLines[i] == newLines[j] -> {
                    entries.add(RevisionDiffLine(DiffLineKind.UNCHANGED, oldLines[i], runningNumber++))
                    unchanged++
                    i++
                    j++
                }
                lcsMatrix[i + 1][j] >= lcsMatrix[i][j + 1] -> {
                    entries.add(RevisionDiffLine(DiffLineKind.REMOVED, oldLines[i], runningNumber++))
                    removed++
                    i++
                }
                else -> {
                    entries.add(RevisionDiffLine(DiffLineKind.ADDED, newLines[j], runningNumber++))
                    added++
                    j++
                }
            }
        }
        while (i < oldLines.size) {
            entries.add(RevisionDiffLine(DiffLineKind.REMOVED, oldLines[i], runningNumber++))
            removed++
            i++
        }
        while (j < newLines.size) {
            entries.add(RevisionDiffLine(DiffLineKind.ADDED, newLines[j], runningNumber++))
            added++
            j++
        }

        return RevisionDiffSummary(
            addedLines = added,
            removedLines = removed,
            unchangedLines = unchanged,
            charDelta = newerContent.length - olderContent.length,
            wordDelta = countWords(newerContent) - countWords(olderContent),
            lineEntries = entries,
        )
    }

    fun buildChangeSummary(previousContent: String, updatedContent: String): String {
        val diff = computeRevisionDiff(previousContent, updatedContent)
        val deltaSign = if (diff.charDelta >= 0) "+${diff.charDelta}" else "${diff.charDelta}"
        return when {
            diff.addedLines > 0 && diff.removedLines > 0 ->
                "+${diff.addedLines}/-${diff.removedLines} lines ($deltaSign chars)"
            diff.addedLines > 0 ->
                "+${diff.addedLines} line${if (diff.addedLines == 1) "" else "s"} ($deltaSign chars)"
            diff.removedLines > 0 ->
                "-${diff.removedLines} line${if (diff.removedLines == 1) "" else "s"} ($deltaSign chars)"
            else -> "$deltaSign chars"
        }
    }

    fun suggestTagsForContent(
        content: String,
        detectedType: ClipType,
        availableTags: List<SmartTag>,
    ): List<SmartTag> {
        if (availableTags.isEmpty()) return emptyList()
        val lower = content.lowercase()
        return availableTags.filter { tag ->
            val tagLower = tag.name.lowercase()
            when {
                lower.contains("#$tagLower") || lower.contains(tagLower) -> true
                tagLower == "urgent" && (lower.contains("todo") || lower.contains("asap") || lower.contains("deadline")) -> true
                tagLower == "dev" && (detectedType == ClipType.CODE || lower.contains("github") || lower.contains("kotlin")) -> true
                tagLower == "read later" && detectedType == ClipType.LINK -> true
                tagLower == "reference" && content.length >= 160 -> true
                else -> false
            }
        }
    }

    companion object {
        val curatedTagColors: List<Long> = listOf(
            0xFF006A6AL, // Deep Lagoon Teal
            0xFF5D5F5FL, // Editorial Slate
            0xFF8F4C38L, // Terracotta Clay
            0xFF5B5891L, // Midnight Iris
            0xFF3A693BL, // Botanical Moss
            0xFF7D5260L, // Plum Rose
            0xFF8B5000L, // Warm Ochre
            0xFF00639BL, // Harbor Cobalt
        )

        fun starterTags(): List<SmartTag> = listOf(
            SmartTag(id = "tag_urgent", name = "Urgent", colorArgb = 0xFF8F4C38L),
            SmartTag(id = "tag_reference", name = "Reference", colorArgb = 0xFF006A6AL),
            SmartTag(id = "tag_dev", name = "Dev", colorArgb = 0xFF5B5891L),
            SmartTag(id = "tag_read_later", name = "Read Later", colorArgb = 0xFF3A693BL),
            SmartTag(id = "tag_idea", name = "Idea", colorArgb = 0xFF8B5000L),
        )
    }
}
