package com.example

import com.example.data.backup.VaultBackupManager
import com.example.data.local.ClipEntity
import com.example.data.local.CollectionEntity
import com.example.domain.tools.DiffStatus
import com.example.domain.tools.TextTransformEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextTransformAndBackupTest {

    private val engine = TextTransformEngine()
    private val backupManager = VaultBackupManager()

    @Test
    fun `text cleaning case conversion and duplicate line removal work accurately`() {
        assertEquals(
            "Hello world\n\nSecond line",
            engine.cleanText("   Hello   world  \r\n\n\n  Second\t\tline   "),
        )
        assertEquals("a b c", engine.removeExtraSpaces("  a   b\t\tc  "))
        assertEquals("alpha\nbeta\ngamma", engine.removeDuplicateLines("alpha\nbeta\nalpha\ngamma\nbeta"))
        assertEquals("CLIPVAULT", engine.toUppercase("ClipVault"))
        assertEquals("clipvault", engine.toLowercase("ClipVault"))
        assertEquals(
            "Hello world. This is clipvault! Ready?",
            engine.capitalizeSentences("hello WORLD. this is CLIPVAULT! ready?"),
        )
    }

    @Test
    fun `text analysis and url email extractors return accurate metrics and unique items`() {
        val sample = "Contact alice@example.com or bob@clipvault.io.\nVisit https://material.io and https://material.io today!"
        val metrics = engine.analyzeText(sample)
        assertEquals(9, metrics.words)
        assertEquals(2, metrics.lines)
        assertEquals(2, metrics.sentences)
        assertTrue(metrics.characters > metrics.charactersNoSpaces)

        assertEquals(listOf("https://material.io"), engine.extractUrls(sample))
        assertEquals(listOf("alice@example.com", "bob@clipvault.io"), engine.extractEmails(sample))
    }

    @Test
    fun `json formatter pretty prints minifies and reports syntax errors`() {
        val raw = "{\"app\":\"ClipVault\",\"version\":1}"
        val pretty = engine.formatJson(raw, indentSpaces = 2)
        assertTrue(pretty.isSuccess)
        assertTrue(pretty.getOrThrow().contains("\n"))

        val minified = engine.minifyJson(pretty.getOrThrow())
        assertTrue(minified.isSuccess)
        assertEquals(raw, minified.getOrThrow())

        assertTrue(engine.formatJson("{broken json").isFailure)
    }

    @Test
    fun `lcs diff identifies unchanged removed and added lines`() {
        val diff = engine.diffTexts(
            original = "line 1\nline 2\nline 3",
            modified = "line 1\nline 2 edited\nline 3\nline 4",
        )
        assertEquals(2, diff.unchangedCount)
        assertEquals(1, diff.removedCount)
        assertEquals(2, diff.addedCount)
        assertTrue(diff.lines.any { it.status == DiffStatus.REMOVED && it.text == "line 2" })
        assertTrue(diff.lines.any { it.status == DiffStatus.ADDED && it.text == "line 4" })
    }

    @Test
    fun `backup manager round trips collections and clips and rejects malformed input`() {
        val collections = listOf(
            CollectionEntity(id = 10L, name = "Work", iconKey = "work", colorArgb = 0xFF006A6A),
        )
        val clips = listOf(
            ClipEntity(
                id = 1L,
                title = "Docs",
                content = "https://developer.android.com",
                clipType = "LINK",
                collectionId = 10L,
                isPinned = true,
                isFavorite = true,
                contentHash = "abc",
            ),
        )

        val json = backupManager.serialize(collections, clips, exportedAt = 123456L)
        val parsed = backupManager.parseAndValidate(json)
        assertTrue(parsed.isSuccess)
        val payload = parsed.getOrThrow()
        assertEquals(1, payload.collections.size)
        assertEquals("Work", payload.collections.first().name)
        assertEquals(1, payload.clips.size)
        assertTrue(payload.clips.first().isPinned)
        assertTrue(payload.clips.first().isFavorite)

        assertTrue(backupManager.parseAndValidate("").isFailure)
        assertTrue(backupManager.parseAndValidate("{\"schemaVersion\":999}").isFailure)
        assertTrue(backupManager.parseAndValidate("not json").isFailure)
    }
}
