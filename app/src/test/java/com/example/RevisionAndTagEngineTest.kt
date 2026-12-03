package com.example

import com.example.domain.model.ClipType
import com.example.domain.tools.DiffLineKind
import com.example.domain.tools.RevisionAndTagEngine
import com.example.domain.tools.SmartTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RevisionAndTagEngineTest {

    private val engine = RevisionAndTagEngine()

    @Test
    fun revisionDiffComputesAddedRemovedUnchangedLinesAndMetrics() {
        val oldText = """
            val host = "clipvault.local"
            val offline = true
            val retries = 1
        """.trimIndent()

        val newText = """
            val host = "clipvault.local"
            val offline = true
            val retries = 3
            val encrypted = true
        """.trimIndent()

        val diff = engine.computeRevisionDiff(olderContent = oldText, newerContent = newText)

        assertEquals(2, diff.unchangedLines)
        assertEquals(1, diff.removedLines)
        assertEquals(2, diff.addedLines)
        assertEquals(newText.length - oldText.length, diff.charDelta)

        val removedEntries = diff.lineEntries.filter { it.kind == DiffLineKind.REMOVED }
        assertEquals(1, removedEntries.size)
        assertEquals("val retries = 1", removedEntries.first().text)

        val addedEntries = diff.lineEntries.filter { it.kind == DiffLineKind.ADDED }
        assertEquals(2, addedEntries.size)
        assertEquals("val retries = 3", addedEntries[0].text)
        assertEquals("val encrypted = true", addedEntries[1].text)
    }

    @Test
    fun buildChangeSummaryFormatsAddedAndRemovedCountsCleanly() {
        val summaryBoth = engine.buildChangeSummary(
            previousContent = "line 1\nline 2",
            updatedContent = "line 1\nline 2 updated\nline 3",
        )
        assertTrue(summaryBoth.startsWith("+2/-1 lines"))

        val summaryAddOnly = engine.buildChangeSummary(
            previousContent = "line 1",
            updatedContent = "line 1\nline 2",
        )
        assertTrue(summaryAddOnly.startsWith("+1 line"))
    }

    @Test
    fun suggestTagsForContentMatchesKeywordsHashtagsAndClipTypeHeuristics() {
        val tags = RevisionAndTagEngine.starterTags() + listOf(
            SmartTag(id = "tag_kotlin", name = "Kotlin", colorArgb = 0xFF00639BL),
        )

        val codeSuggestions = engine.suggestTagsForContent(
            content = "fun main() { println(\"Hello Kotlin\") } // TODO: finish",
            detectedType = ClipType.CODE,
            availableTags = tags,
        )
        val names = codeSuggestions.map { it.name }.toSet()
        assertTrue("Urgent" in names)
        assertTrue("Dev" in names)
        assertTrue("Kotlin" in names)

        val linkSuggestions = engine.suggestTagsForContent(
            content = "https://developer.android.com/jetpack/compose #idea",
            detectedType = ClipType.LINK,
            availableTags = tags,
        )
        val linkNames = linkSuggestions.map { it.name }.toSet()
        assertTrue("Read Later" in linkNames)
        assertTrue("Idea" in linkNames)
    }
}
