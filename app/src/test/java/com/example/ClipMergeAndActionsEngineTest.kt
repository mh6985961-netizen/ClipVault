package com.example

import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.tools.ClipMergeAndActionsEngine
import com.example.domain.tools.ContextualActionKind
import com.example.domain.tools.MergeFormatPreset
import com.example.domain.tools.MergeOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipMergeAndActionsEngineTest {

    private val engine = ClipMergeAndActionsEngine()

    private fun sampleClip(
        id: Long,
        title: String,
        content: String,
        type: ClipType = ClipType.TEXT,
    ) = ClipItem(
        id = id,
        title = title,
        content = content,
        type = type,
        collectionId = null,
        collectionName = null,
        collectionColorArgb = null,
        collectionIconKey = null,
        isPinned = false,
        isFavorite = false,
        isSensitive = false,
        sensitiveReason = null,
        imageUri = null,
        mimeType = "text/plain",
        copyCount = 1,
        characterCount = content.length,
        wordCount = content.split(Regex("\\s+")).filter { it.isNotBlank() }.size,
        createdAt = 1_700_000_000_000L + id,
        updatedAt = 1_700_000_000_000L + id,
        lastCopiedAt = 1_700_000_000_000L + id,
    )

    @Test
    fun mergeClipsSupportsPresetsTitlesReverseOrderAndDeduplication() {
        val c1 = sampleClip(1L, "Step One", "Install dependencies\nVerify build")
        val c2 = sampleClip(2L, "Step Two", "Verify build\nShip release")

        val numbered = engine.mergeClips(
            clips = listOf(c1, c2),
            options = MergeOptions(
                preset = MergeFormatPreset.NUMBERED_STEPS,
                deduplicateLines = true,
            ),
        )
        assertEquals(2, numbered.clipCount)
        assertTrue(numbered.mergedText.startsWith("1. Install dependencies"))
        assertTrue(numbered.mergedText.contains("2. Verify build"))
        assertTrue(numbered.mergedText.contains("Ship release"))

        val csvReversed = engine.mergeClips(
            clips = listOf(
                sampleClip(1L, "A", "alpha"),
                sampleClip(2L, "B", "beta"),
            ),
            options = MergeOptions(
                preset = MergeFormatPreset.CSV_LINE,
                includeTitles = true,
                reverseOrder = true,
            ),
        )
        assertEquals("B: beta, A: alpha", csvReversed.mergedText)

        val custom = engine.mergeClips(
            clips = listOf(
                sampleClip(1L, "X", "first"),
                sampleClip(2L, "Y", "second"),
            ),
            options = MergeOptions(
                preset = MergeFormatPreset.CUSTOM,
                customDelimiter = "\\n---\\n",
            ),
        )
        assertEquals("first\n---\nsecond", custom.mergedText)

        val codeFence = engine.mergeClips(
            clips = listOf(sampleClip(1L, "Snippet", "val x = 1")),
            options = MergeOptions(preset = MergeFormatPreset.CODE_FENCE),
        )
        assertEquals("```\nval x = 1\n```", codeFence.mergedText)
    }

    @Test
    fun stripTrackingParametersRemovesAnalyticsParamsAndPreservesFunctionalQuery() {
        val dirty = "https://www.example.com/docs/guide?page=2&utm_source=newsletter&utm_medium=email&fbclid=abc123&sort=asc#intro"
        val cleaned = engine.stripTrackingParameters(dirty)
        assertEquals("https://www.example.com/docs/guide?page=2&sort=asc#intro", cleaned)

        val alreadyClean = "https://developer.android.com/compose?hl=en"
        assertNull(engine.stripTrackingParameters(alreadyClean))
        assertEquals("example.com", engine.extractHost(dirty))
    }

    @Test
    fun extractContextualActionsIdentifiesLinksEmailsPhonesJsonMarkdownAndCode() {
        val linkClip = sampleClip(
            id = 10L,
            title = "Docs",
            content = "Check https://www.github.com/android/compose?utm_source=x&tab=readme",
            type = ClipType.LINK,
        )
        val linkKinds = engine.extractContextualActions(linkClip).map { it.kind }
        assertTrue(ContextualActionKind.OPEN_URL in linkKinds)
        assertTrue(ContextualActionKind.COPY_DOMAIN in linkKinds)
        assertTrue(ContextualActionKind.COPY_CLEAN_URL in linkKinds)

        val contactClip = sampleClip(
            id = 11L,
            title = "Support",
            content = "Reach us at hello@clipvault.local or +1 (415) 555-0192",
            type = ClipType.TEXT,
        )
        val contactKinds = engine.extractContextualActions(contactClip).map { it.kind }
        assertTrue(ContextualActionKind.COMPOSE_EMAIL in contactKinds)
        assertTrue(ContextualActionKind.COPY_EMAIL in contactKinds)
        assertTrue(ContextualActionKind.DIAL_PHONE in contactKinds)

        val jsonClip = sampleClip(
            id = 12L,
            title = "Payload",
            content = "{\"vault\":\"offline\",\"version\":1}",
            type = ClipType.CODE,
        )
        val jsonKinds = engine.extractContextualActions(jsonClip).map { it.kind }
        assertTrue(ContextualActionKind.OPEN_JSON_TOOL in jsonKinds)
        assertTrue(ContextualActionKind.OPEN_CODEC_TOOL in jsonKinds)

        val mdClip = sampleClip(
            id = 13L,
            title = "Notes",
            content = "# Release Checklist\n- Zero permissions\n> Offline vault",
            type = ClipType.TEXT,
        )
        val mdKinds = engine.extractContextualActions(mdClip).map { it.kind }
        assertTrue(ContextualActionKind.OPEN_MARKDOWN_TOOL in mdKinds)
    }
}
