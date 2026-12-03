package com.example

import com.example.data.clipboard.ClipboardCaptureOutcome
import com.example.data.quickbubble.QuickBubbleCaptureActivity
import com.example.domain.model.ClipType
import com.example.domain.model.PendingSensitiveClip
import com.example.domain.quickbubble.BubbleCaptureFeedback
import com.example.domain.security.IncomingIntentSanitizer
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupAndSystemIntegrationTest {

    @Test
    fun `sanitizeSharedPayload returns null for null empty or whitespace text`() {
        assertNull(IncomingIntentSanitizer.sanitizeSharedPayload(subject = "Title", text = null))
        assertNull(IncomingIntentSanitizer.sanitizeSharedPayload(subject = "Title", text = ""))
        assertNull(IncomingIntentSanitizer.sanitizeSharedPayload(subject = "Title", text = "   \n\t  "))
    }

    @Test
    fun `sanitizeSharedPayload trims normal payloads without truncation`() {
        val result = IncomingIntentSanitizer.sanitizeSharedPayload(
            subject = "  Release Notes  ",
            text = "\n  https://example.com/docs  \n",
        )
        requireNotNull(result)
        assertEquals("Release Notes", result.subject)
        assertEquals("https://example.com/docs", result.text)
        assertFalse(result.wasTruncated)
    }

    @Test
    fun `sanitizeSharedPayload clamps oversized text and subject safely`() {
        val hugeText = "X".repeat(IncomingIntentSanitizer.MAX_SHARED_TEXT_CHARS + 500)
        val hugeSubject = "S".repeat(IncomingIntentSanitizer.MAX_SHARED_SUBJECT_CHARS + 40)

        val result = IncomingIntentSanitizer.sanitizeSharedPayload(
            subject = hugeSubject,
            text = hugeText,
        )
        requireNotNull(result)
        assertEquals(IncomingIntentSanitizer.MAX_SHARED_TEXT_CHARS, result.text.length)
        assertEquals(IncomingIntentSanitizer.MAX_SHARED_SUBJECT_CHARS, result.subject?.length)
        assertTrue(result.wasTruncated)
    }

    @Test
    fun `readBoundedUtf8Text handles empty valid exact-boundary and multibyte payloads`() {
        assertEquals(
            IncomingIntentSanitizer.BoundedReadResult.Empty,
            IncomingIntentSanitizer.readBoundedUtf8Text(ByteArrayInputStream(ByteArray(0)), maxBytes = 1024),
        )
        assertEquals(
            IncomingIntentSanitizer.BoundedReadResult.Empty,
            IncomingIntentSanitizer.readBoundedUtf8Text(ByteArrayInputStream("   \n\t ".toByteArray()), maxBytes = 1024),
        )

        val utf8Json = """{"clips":[{"title":"Café ✓ 日本語"}]}"""
        val bytes = utf8Json.toByteArray(Charsets.UTF_8)
        val exactResult = IncomingIntentSanitizer.readBoundedUtf8Text(
            input = ByteArrayInputStream(bytes),
            maxBytes = bytes.size,
        )
        assertEquals(IncomingIntentSanitizer.BoundedReadResult.Success(utf8Json), exactResult)
    }

    @Test
    fun `readBoundedUtf8Text aborts early when stream exceeds byte cap`() {
        var totalBytesPulled = 0
        val infiniteStream = object : InputStream() {
            override fun read(): Int {
                totalBytesPulled += 1
                return 'a'.code
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                val chunk = minOf(len, 4096)
                for (i in 0 until chunk) {
                    b[off + i] = 'a'.code.toByte()
                }
                totalBytesPulled += chunk
                return chunk
            }
        }

        val maxBytes = 12 * 1024
        val result = IncomingIntentSanitizer.readBoundedUtf8Text(infiniteStream, maxBytes = maxBytes)
        assertEquals(IncomingIntentSanitizer.BoundedReadResult.TooLarge(maxBytes), result)
        assertTrue(
            "Expected stream read to abort soon after crossing limit, pulled $totalBytesPulled bytes",
            totalBytesPulled <= maxBytes + 8 * 1024,
        )
    }

    @Test
    fun `readBoundedUtf8Text converts IO failures into ReadError`() {
        val failingStream = object : InputStream() {
            override fun read(): Int = throw IOException("Simulated SAF read failure")
        }
        assertEquals(
            IncomingIntentSanitizer.BoundedReadResult.ReadError,
            IncomingIntentSanitizer.readBoundedUtf8Text(failingStream, maxBytes = 1024),
        )
    }

    @Test
    fun `QuickBubbleCaptureActivity maps every ClipboardCaptureOutcome consistently`() {
        val saved = QuickBubbleCaptureActivity.mapOutcomeToFeedback(
            ClipboardCaptureOutcome.Captured(
                clipId = 42L,
                type = ClipType.LINK,
                trimmedClipIds = listOf(1L, 2L),
            ),
        )
        assertTrue(saved is BubbleCaptureFeedback.Saved)
        assertEquals("Saved link", (saved as BubbleCaptureFeedback.Saved).label)

        val updated = QuickBubbleCaptureActivity.mapOutcomeToFeedback(ClipboardCaptureOutcome.UpdatedDuplicate(7L))
        assertTrue(updated is BubbleCaptureFeedback.UpdatedDuplicate)
        assertEquals("Updated in Vault", (updated as BubbleCaptureFeedback.UpdatedDuplicate).label)

        val skipped = QuickBubbleCaptureActivity.mapOutcomeToFeedback(ClipboardCaptureOutcome.SkippedDuplicate)
        assertTrue(skipped is BubbleCaptureFeedback.AlreadySaved)
        assertEquals("Already saved", (skipped as BubbleCaptureFeedback.AlreadySaved).label)

        val pending = QuickBubbleCaptureActivity.mapOutcomeToFeedback(
            ClipboardCaptureOutcome.PendingSensitive(
                PendingSensitiveClip(
                    content = "sk-test-token",
                    detectedType = ClipType.TEXT,
                    reason = "API Key",
                ),
            ),
        )
        assertTrue(pending is BubbleCaptureFeedback.SensitiveNotice)
        assertEquals("Sensitive · review in app", (pending as BubbleCaptureFeedback.SensitiveNotice).label)
        assertFalse(pending.blocked)

        val blocked = QuickBubbleCaptureActivity.mapOutcomeToFeedback(ClipboardCaptureOutcome.BlockedSensitive("OTP"))
        assertTrue(blocked is BubbleCaptureFeedback.SensitiveNotice)
        assertEquals("Sensitive blocked", (blocked as BubbleCaptureFeedback.SensitiveNotice).label)
        assertTrue(blocked.blocked)

        val empty = QuickBubbleCaptureActivity.mapOutcomeToFeedback(ClipboardCaptureOutcome.EmptyOrUnsupported)
        assertTrue(empty is BubbleCaptureFeedback.Empty)
        assertEquals("Clipboard empty", (empty as BubbleCaptureFeedback.Empty).label)

        val disabled = QuickBubbleCaptureActivity.mapOutcomeToFeedback(ClipboardCaptureOutcome.CaptureDisabled)
        assertTrue(disabled is BubbleCaptureFeedback.Empty)
        assertEquals("Capture disabled", (disabled as BubbleCaptureFeedback.Empty).label)
    }
}
