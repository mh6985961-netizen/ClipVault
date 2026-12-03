package com.example.domain.tools

import androidx.compose.runtime.Immutable
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

@Immutable
data class HashDigestBundle(
    val md5: String,
    val sha1: String,
    val sha256: String,
    val sha512: String,
    val utf8Bytes: Int,
)

@Immutable
data class RegexMatchEntry(
    val index: Int,
    val start: Int,
    val endExclusive: Int,
    val value: String,
    val groups: List<String>,
)

@Immutable
data class RegexEvaluationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val matches: List<RegexMatchEntry> = emptyList(),
    val replacedText: String? = null,
    val wasCapped: Boolean = false,
)

sealed interface MarkdownBlock {
    @Immutable
    data class Heading(val level: Int, val text: String) : MarkdownBlock

    @Immutable
    data class Paragraph(val text: String) : MarkdownBlock

    @Immutable
    data class BulletItem(val text: String) : MarkdownBlock

    @Immutable
    data class BlockQuote(val text: String) : MarkdownBlock

    @Immutable
    data class CodeFence(val language: String, val code: String) : MarkdownBlock

    data object Divider : MarkdownBlock
}

/**
 * Pure-Kotlin offline developer utility engine for Base64/URL/Hex encoding,
 * cryptographic digest calculation, regex inspection/replacement, and lightweight Markdown parsing.
 */
class DevCodecAndCryptoEngine {

    private val base64Alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun encodeBase64(input: String, urlSafe: Boolean = false): String {
        val bytes = input.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(base64Alphabet[(triple shr 18) and 0x3F])
            sb.append(base64Alphabet[(triple shr 12) and 0x3F])
            sb.append(if (hasB1) base64Alphabet[(triple shr 6) and 0x3F] else '=')
            sb.append(if (hasB2) base64Alphabet[triple and 0x3F] else '=')
            i += 3
        }
        return if (urlSafe) {
            sb.toString().replace('+', '-').replace('/', '_').trimEnd('=')
        } else {
            sb.toString()
        }
    }

    fun decodeBase64(input: String): Result<String> = runCatching {
        val cleaned = input.trim()
            .replace("\n", "")
            .replace("\r", "")
            .replace(" ", "")
            .replace('-', '+')
            .replace('_', '/')
        if (cleaned.isEmpty()) return@runCatching ""
        val padded = when (cleaned.length % 4) {
            0 -> cleaned
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> throw IllegalArgumentException("Invalid Base64 length.")
        }

        val out = ByteArray((padded.length / 4) * 3)
        var outIndex = 0
        var i = 0
        while (i < padded.length) {
            val c0 = base64Value(padded[i])
            val c1 = base64Value(padded[i + 1])
            val isPad2 = padded[i + 2] == '='
            val isPad3 = padded[i + 3] == '='
            val c2 = if (isPad2) 0 else base64Value(padded[i + 2])
            val c3 = if (isPad3) 0 else base64Value(padded[i + 3])

            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            out[outIndex++] = ((triple shr 16) and 0xFF).toByte()
            if (!isPad2) out[outIndex++] = ((triple shr 8) and 0xFF).toByte()
            if (!isPad3) out[outIndex++] = (triple and 0xFF).toByte()
            i += 4
        }
        String(out, 0, outIndex, Charsets.UTF_8)
    }

    private fun base64Value(ch: Char): Int {
        val idx = base64Alphabet.indexOf(ch)
        if (idx < 0) throw IllegalArgumentException("Invalid Base64 character '$ch'.")
        return idx
    }

    fun encodeUrl(input: String): String =
        URLEncoder.encode(input, Charsets.UTF_8.name()).replace("+", "%20")

    fun decodeUrl(input: String): Result<String> = runCatching {
        URLDecoder.decode(input, Charsets.UTF_8.name())
    }

    fun encodeHex(input: String, spaced: Boolean = true): String {
        val bytes = input.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return ""
        return bytes.joinToString(separator = if (spaced) " " else "") { b ->
            "%02x".format(b.toInt() and 0xFF)
        }
    }

    fun decodeHex(input: String): Result<String> = runCatching {
        val compact = input.trim()
            .replace("0x", "", ignoreCase = true)
            .replace(Regex("[\\s:,-]+"), "")
        if (compact.isEmpty()) return@runCatching ""
        require(compact.length % 2 == 0) { "Hex input must contain an even number of hex digits." }
        val bytes = ByteArray(compact.length / 2)
        for (i in bytes.indices) {
            val pair = compact.substring(i * 2, i * 2 + 2)
            val parsed = pair.toIntOrNull(16)
                ?: throw IllegalArgumentException("Invalid hex byte '$pair'.")
            bytes[i] = parsed.toByte()
        }
        String(bytes, Charsets.UTF_8)
    }

    fun computeHashes(input: String): HashDigestBundle {
        val bytes = input.toByteArray(Charsets.UTF_8)
        return HashDigestBundle(
            md5 = digestHex("MD5", bytes),
            sha1 = digestHex("SHA-1", bytes),
            sha256 = digestHex("SHA-256", bytes),
            sha512 = digestHex("SHA-512", bytes),
            utf8Bytes = bytes.size,
        )
    }

    private fun digestHex(algorithm: String, bytes: ByteArray): String {
        val digest = MessageDigest.getInstance(algorithm).digest(bytes)
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    fun evaluateRegex(
        pattern: String,
        sampleText: String,
        ignoreCase: Boolean = false,
        multiline: Boolean = false,
        dotAll: Boolean = false,
        replacement: String? = null,
        maxMatches: Int = 150,
    ): RegexEvaluationResult {
        if (pattern.isEmpty()) {
            return RegexEvaluationResult(isValid = true)
        }
        val options = buildSet {
            if (ignoreCase) add(RegexOption.IGNORE_CASE)
            if (multiline) add(RegexOption.MULTILINE)
            if (dotAll) add(RegexOption.DOT_MATCHES_ALL)
        }
        val regex = try {
            Regex(pattern, options)
        } catch (ex: Exception) {
            return RegexEvaluationResult(
                isValid = false,
                errorMessage = ex.localizedMessage ?: "Invalid regular expression",
            )
        }

        val results = mutableListOf<RegexMatchEntry>()
        var capped = false
        var idx = 0
        for (match in regex.findAll(sampleText)) {
            if (idx >= maxMatches) {
                capped = true
                break
            }
            results.add(
                RegexMatchEntry(
                    index = idx + 1,
                    start = match.range.first,
                    endExclusive = match.range.last + 1,
                    value = match.value,
                    groups = match.groupValues.drop(1),
                ),
            )
            idx++
        }

        val replaced = if (replacement != null) {
            runCatching { regex.replace(sampleText, replacement) }.getOrNull()
        } else {
            null
        }

        return RegexEvaluationResult(
            isValid = true,
            matches = results,
            replacedText = replaced,
            wasCapped = capped,
        )
    }

    fun parseMarkdown(input: String): List<MarkdownBlock> {
        if (input.isBlank()) return emptyList()
        val lines = input.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> i++
                trimmed.startsWith("```") -> {
                    val lang = trimmed.removePrefix("```").trim()
                    val codeLines = mutableListOf<String>()
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) {
                        codeLines.add(lines[i])
                        i++
                    }
                    if (i < lines.size) i++ // consume closing fence
                    blocks.add(MarkdownBlock.CodeFence(language = lang, code = codeLines.joinToString("\n")))
                }
                trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                    blocks.add(MarkdownBlock.Divider)
                    i++
                }
                trimmed.startsWith("### ") -> {
                    blocks.add(MarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim()))
                    i++
                }
                trimmed.startsWith("## ") -> {
                    blocks.add(MarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim()))
                    i++
                }
                trimmed.startsWith("# ") -> {
                    blocks.add(MarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim()))
                    i++
                }
                trimmed.startsWith("> ") -> {
                    blocks.add(MarkdownBlock.BlockQuote(trimmed.removePrefix("> ").trim()))
                    i++
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    blocks.add(MarkdownBlock.BulletItem(trimmed.drop(2).trim()))
                    i++
                }
                else -> {
                    val paragraphLines = mutableListOf(trimmed)
                    i++
                    while (i < lines.size) {
                        val next = lines[i].trim()
                        if (next.isEmpty() ||
                            next.startsWith("#") ||
                            next.startsWith("```") ||
                            next.startsWith("- ") ||
                            next.startsWith("* ") ||
                            next.startsWith("> ") ||
                            next == "---"
                        ) {
                            break
                        }
                        paragraphLines.add(next)
                        i++
                    }
                    blocks.add(MarkdownBlock.Paragraph(paragraphLines.joinToString(" ")))
                }
            }
        }
        return blocks
    }
}
