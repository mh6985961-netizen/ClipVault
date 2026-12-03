package com.example

import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.tools.SnippetTemplate
import com.example.domain.tools.SpotlightCommandId
import com.example.domain.tools.SpotlightSearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightSearchEngineTest {

    private val engine = SpotlightSearchEngine()

    @Test
    fun fuzzyMatch_matchesSubsequencesAndReturnsExactIndices() {
        val match = engine.fuzzyMatch("jfmt", "JSON Formatter")
        assertNotNull(match)
        assertEquals(listOf(0, 5, 8, 10), match!!.matchedIndices)
        assertTrue(match.score > 20)
    }

    @Test
    fun fuzzyMatch_ranksPrefixAndConsecutiveHigherThanScattered() {
        val exactPrefix = engine.fuzzyMatch("json", "JSON Formatter")!!
        val scattered = engine.fuzzyMatch("json", "Just Some Old Note")!!
        assertTrue(exactPrefix.score > scattered.score)
    }

    @Test
    fun fuzzyMatch_returnsNullWhenCharactersMissing() {
        assertNull(engine.fuzzyMatch("xyz", "ClipVault Local Notes"))
        assertNull(engine.fuzzyMatch("", "ClipVault"))
    }

    @Test
    fun search_indexesCommandsClipsCollectionsAndTemplatesTogether() {
        val clips = listOf(
            ClipItem(
                id = 1L,
                title = "API JSON Payload",
                content = "{\"status\":\"ok\"}",
                type = ClipType.CODE,
                isPinned = true,
                updatedAt = 2000L,
            ),
            ClipItem(
                id = 2L,
                title = "Secret Token",
                content = "ghp_secret_json_token_value",
                type = ClipType.TEXT,
                isSensitive = true,
                sensitiveReason = "Token",
                updatedAt = 3000L,
            ),
        )
        val collections = listOf(
            ClipCollection(id = 10L, name = "JSON Schemas", iconKey = "code", colorArgb = 0xFF006A6A, clipCount = 4),
        )
        val templates = listOf(
            SnippetTemplate(id = "t1", title = "JSON Response Template", category = "Developer", body = "{\"ok\":true}"),
        )

        val results = engine.search(
            query = "json",
            clips = clips,
            collections = collections,
            templates = templates,
        )

        assertTrue(results.commands.any { it.command == SpotlightCommandId.OPEN_JSON_FORMATTER })
        // Sensitive clip body must NOT leak into search results when title does not match
        assertEquals(1, results.clips.size)
        assertEquals(1L, results.clips.first().clip.id)
        assertEquals(1, results.collections.size)
        assertEquals(1, results.templates.size)
    }

    @Test
    fun findAllMatchRanges_findsMultipleCaseInsensitiveOccurrences() {
        val ranges = engine.findAllMatchRanges("Vault clips in vault VAULT", "vault")
        assertEquals(3, ranges.size)
        assertEquals(0..4, ranges[0])
        assertEquals(15..19, ranges[1])
        assertEquals(21..25, ranges[2])
    }
}
