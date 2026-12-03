package com.example

import androidx.compose.runtime.saveable.SaverScope
import com.example.data.repository.ClipRepository
import com.example.domain.model.countWords
import com.example.ui.state.MAX_BUNDLE_SAVED_TEXT_CHARS
import com.example.ui.state.StringListSaver
import com.example.ui.state.boundedStringSaver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickAddStabilityTest {

    private val allowAllSaverScope = SaverScope { true }

    @Test
    fun `countWords handles empty whitespace multiline and large strings accurately`() {
        assertEquals(0, countWords(""))
        assertEquals(0, countWords("   \n\t  "))
        assertEquals(1, countWords("ClipVault"))
        assertEquals(4, countWords("  Quick   add\nnew\tclip "))

        val large = ("alpha beta gamma delta ").repeat(5_000)
        assertEquals(20_000, countWords(large))
    }

    @Test
    fun `sha256 produces canonical 64 char lowercase hex digest`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ClipRepository.sha256("abc"),
        )
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            ClipRepository.sha256(""),
        )
    }

    @Test
    fun `StringListSaver converts non-ArrayList implementations safely`() {
        val subList = listOf("a", "b", "c").subList(1, 3)
        val filtered = listOf("x", "y").filter { it == "y" }

        listOf(emptyList(), subList, filtered).forEach { source ->
            val saved = with(StringListSaver) { allowAllSaverScope.save(source) }
            assertNotNull(saved)
            assertTrue(saved is ArrayList<String>)
            val restored = StringListSaver.restore(saved!!)
            assertEquals(source, restored)
        }
    }

    @Test
    fun `boundedStringSaver caps Bundle payload while preserving small text`() {
        val saver = boundedStringSaver(maxChars = MAX_BUNDLE_SAVED_TEXT_CHARS)

        val savedSmall = with(saver) { allowAllSaverScope.save("Quick clip text") }
        assertEquals("Quick clip text", saver.restore(savedSmall!!))

        val oversizedText = "A".repeat(MAX_BUNDLE_SAVED_TEXT_CHARS + 25_000)
        val savedBounded = with(saver) { allowAllSaverScope.save(oversizedText) }
        assertNotNull(savedBounded)
        assertEquals(MAX_BUNDLE_SAVED_TEXT_CHARS, savedBounded!!.length)
        assertEquals(oversizedText.take(MAX_BUNDLE_SAVED_TEXT_CHARS), saver.restore(savedBounded))
    }
}
