package com.example.domain.security

import com.example.data.backup.VaultBackupPayload
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Pure-Kotlin input sanitization and bounded-stream helpers for external entry points
 * (`ACTION_SEND` intents and SAF backup document imports).
 *
 * Defends exported components against oversized external payloads and OOM conditions
 * before data reaches Room, Compose UI, or Moshi JSON parsing.
 */
object IncomingIntentSanitizer {
    const val MAX_SHARED_TEXT_CHARS: Int = 250_000
    const val MAX_SHARED_SUBJECT_CHARS: Int = 140
    const val MAX_BACKUP_IMPORT_BYTES: Int = VaultBackupPayload.MAX_BACKUP_BYTES
    private const val STREAM_BUFFER_BYTES: Int = 8 * 1024

    data class SanitizedSharePayload(
        val subject: String?,
        val text: String,
        val wasTruncated: Boolean,
    )

    sealed interface BoundedReadResult {
        data class Success(val text: String) : BoundedReadResult
        data object Empty : BoundedReadResult
        data class TooLarge(val maxBytes: Int) : BoundedReadResult
        data object ReadError : BoundedReadResult
    }

    /**
     * Validates and clamps an external `ACTION_SEND` text payload.
     * Returns `null` if [text] is null or blank after trimming.
     */
    fun sanitizeSharedPayload(
        subject: CharSequence?,
        text: CharSequence?,
        maxTextChars: Int = MAX_SHARED_TEXT_CHARS,
        maxSubjectChars: Int = MAX_SHARED_SUBJECT_CHARS,
    ): SanitizedSharePayload? {
        val rawText = text?.toString()?.trim().orEmpty()
        if (rawText.isEmpty()) return null

        val clampedText = if (rawText.length > maxTextChars) {
            rawText.substring(0, maxTextChars)
        } else {
            rawText
        }
        val wasTruncated = rawText.length > maxTextChars

        val rawSubject = subject?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val clampedSubject = rawSubject?.let { s ->
            if (s.length > maxSubjectChars) s.substring(0, maxSubjectChars) else s
        }

        return SanitizedSharePayload(
            subject = clampedSubject,
            text = clampedText,
            wasTruncated = wasTruncated,
        )
    }

    /**
     * Streams UTF-8 text from [input] in fixed 8 KB chunks, aborting immediately if the byte
     * count exceeds [maxBytes] so untrusted or huge SAF documents never trigger an OOM.
     */
    fun readBoundedUtf8Text(
        input: InputStream,
        maxBytes: Int = MAX_BACKUP_IMPORT_BYTES,
    ): BoundedReadResult {
        require(maxBytes > 0) { "maxBytes must be positive" }
        return try {
            val out = ByteArrayOutputStream(minOf(maxBytes, 32 * 1024))
            val buffer = ByteArray(STREAM_BUFFER_BYTES)
            var totalBytes = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                totalBytes += read
                if (totalBytes > maxBytes) {
                    return BoundedReadResult.TooLarge(maxBytes)
                }
                out.write(buffer, 0, read)
            }
            val decoded = out.toString(Charsets.UTF_8.name())
            if (decoded.isBlank()) {
                BoundedReadResult.Empty
            } else {
                BoundedReadResult.Success(decoded)
            }
        } catch (_: Exception) {
            BoundedReadResult.ReadError
        }
    }
}
