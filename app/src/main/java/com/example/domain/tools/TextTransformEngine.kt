package com.example.domain.tools

import androidx.compose.runtime.Immutable
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import java.util.Locale
import okio.Buffer

@Immutable
data class TextMetrics(
    val characters: Int,
    val charactersNoSpaces: Int,
    val words: Int,
    val lines: Int,
    val sentences: Int,
    val paragraphs: Int,
    val utf8Bytes: Int,
    val readingTimeSeconds: Int,
)

enum class DiffStatus {
    UNCHANGED,
    ADDED,
    REMOVED,
}

@Immutable
data class DiffLine(
    val status: DiffStatus,
    val text: String,
    val leftLineNumber: Int?,
    val rightLineNumber: Int?,
)

@Immutable
data class DiffResult(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
    val unchangedCount: Int,
)

/**
 * Pure, offline text transformation, extraction, JSON formatting, and LCS diff engine
 * backing the ClipVault Clipboard Tools workspace.
 */
@Immutable
class TextTransformEngine {

    private val urlExtractionRegex = Regex(
        pattern = "(?:https?://|www\\.)[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+(?::\\d{1,5})?(?:/[^\\s<>\"'\\)\\]]*)?",
        option = RegexOption.IGNORE_CASE,
    )

    private val emailExtractionRegex = Regex(
        pattern = "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,24}",
        option = RegexOption.IGNORE_CASE,
    )

    fun cleanText(input: String): String {
        val normalized = input
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ') // non-breaking space
        return normalized
            .lines()
            .map { line -> line.trim().replace(Regex("[ \\t]+"), " ") }
            .joinToString("\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun removeExtraSpaces(input: String): String =
        input
            .replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { line ->
                line.trim().replace(Regex("[ \\t]+"), " ")
            }

    fun removeDuplicateLines(input: String, ignoreCase: Boolean = false): String {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (line in input.replace("\r\n", "\n").lines()) {
            val key = if (ignoreCase) line.lowercase(Locale.getDefault()) else line
            if (seen.add(key)) {
                result.add(line)
            }
        }
        return result.joinToString("\n")
    }

    fun toUppercase(input: String): String = input.uppercase(Locale.getDefault())

    fun toLowercase(input: String): String = input.lowercase(Locale.getDefault())

    fun capitalizeSentences(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        var capitalizeNext = true
        for (ch in input) {
            when {
                capitalizeNext && ch.isLetter() -> {
                    sb.append(ch.titlecase(Locale.getDefault()))
                    capitalizeNext = false
                }
                else -> {
                    sb.append(if (ch.isLetter()) ch.lowercase(Locale.getDefault()) else ch)
                    if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') {
                        capitalizeNext = true
                    }
                }
            }
        }
        return sb.toString()
    }

    fun analyzeText(input: String): TextMetrics {
        if (input.isEmpty()) {
            return TextMetrics(0, 0, 0, 0, 0, 0, 0, 0)
        }
        val chars = input.length
        val charsNoSpaces = input.count { !it.isWhitespace() }
        val words = input.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        val normalized = input.replace("\r\n", "\n")
        val lines = normalized.lines().size
        val sentences = normalized
            .split(Regex("[.!?]+(?:\\s+|$)"))
            .count { it.trim().isNotEmpty() }
        val paragraphs = normalized
            .split(Regex("\\n\\s*\\n"))
            .count { it.trim().isNotEmpty() }
        val utf8Bytes = input.toByteArray(Charsets.UTF_8).size
        val readingTimeSeconds = if (words == 0) 0 else ((words * 60.0) / 200.0).toInt().coerceAtLeast(1)

        return TextMetrics(
            characters = chars,
            charactersNoSpaces = charsNoSpaces,
            words = words,
            lines = lines,
            sentences = sentences,
            paragraphs = paragraphs,
            utf8Bytes = utf8Bytes,
            readingTimeSeconds = readingTimeSeconds,
        )
    }

    fun extractUrls(input: String): List<String> =
        urlExtractionRegex.findAll(input)
            .map { match -> match.value.trimEnd('.', ',', ';', ':') }
            .distinct()
            .toList()

    fun extractEmails(input: String): List<String> =
        emailExtractionRegex.findAll(input)
            .map { it.value }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .toList()

    fun formatJson(input: String, indentSpaces: Int = 2): Result<String> =
        reformatJson(input, indent = " ".repeat(indentSpaces.coerceIn(1, 8)))

    fun minifyJson(input: String): Result<String> =
        reformatJson(input, indent = "")

    private fun reformatJson(input: String, indent: String): Result<String> = runCatching {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "Enter JSON text to format." }
        val inputBuffer = Buffer().writeUtf8(trimmed)
        val outputBuffer = Buffer()
        val reader = JsonReader.of(inputBuffer)
        val writer = JsonWriter.of(outputBuffer).apply {
            this.indent = indent
            serializeNulls = true
        }
        val firstToken = reader.peek()
        require(firstToken == JsonReader.Token.BEGIN_OBJECT || firstToken == JsonReader.Token.BEGIN_ARRAY) {
            "Input must begin with '{' or '[' to be valid JSON."
        }
        copyJsonValue(reader, writer)
        require(reader.peek() == JsonReader.Token.END_DOCUMENT) {
            "Unexpected trailing characters after JSON value."
        }
        writer.flush()
        outputBuffer.readUtf8()
    }

    private fun copyJsonValue(reader: JsonReader, writer: JsonWriter) {
        when (reader.peek()) {
            JsonReader.Token.BEGIN_OBJECT -> {
                reader.beginObject()
                writer.beginObject()
                while (reader.hasNext()) {
                    writer.name(reader.nextName())
                    copyJsonValue(reader, writer)
                }
                reader.endObject()
                writer.endObject()
            }
            JsonReader.Token.BEGIN_ARRAY -> {
                reader.beginArray()
                writer.beginArray()
                while (reader.hasNext()) {
                    copyJsonValue(reader, writer)
                }
                reader.endArray()
                writer.endArray()
            }
            JsonReader.Token.STRING -> writer.value(reader.nextString())
            JsonReader.Token.NUMBER -> {
                val raw = reader.nextString()
                val longVal = raw.toLongOrNull()
                if (longVal != null) {
                    writer.value(longVal)
                } else {
                    writer.value(raw.toDouble())
                }
            }
            JsonReader.Token.BOOLEAN -> writer.value(reader.nextBoolean())
            JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                writer.nullValue()
            }
            else -> throw IllegalArgumentException("Unexpected JSON token: ${reader.peek()}")
        }
    }

    /**
     * Computes a line-by-line Longest Common Subsequence diff between two texts.
     */
    fun diffTexts(original: String, modified: String): DiffResult {
        val left = if (original.isEmpty()) emptyList() else original.replace("\r\n", "\n").lines()
        val right = if (modified.isEmpty()) emptyList() else modified.replace("\r\n", "\n").lines()

        val n = left.size
        val m = right.size
        val dp = Array(n + 1) { IntArray(m + 1) }

        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (left[i] == right[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val lines = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        var added = 0
        var removed = 0
        var unchanged = 0

        while (i < n && j < m) {
            when {
                left[i] == right[j] -> {
                    lines.add(DiffLine(DiffStatus.UNCHANGED, left[i], i + 1, j + 1))
                    unchanged++
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    lines.add(DiffLine(DiffStatus.REMOVED, left[i], i + 1, null))
                    removed++
                    i++
                }
                else -> {
                    lines.add(DiffLine(DiffStatus.ADDED, right[j], null, j + 1))
                    added++
                    j++
                }
            }
        }

        while (i < n) {
            lines.add(DiffLine(DiffStatus.REMOVED, left[i], i + 1, null))
            removed++
            i++
        }
        while (j < m) {
            lines.add(DiffLine(DiffStatus.ADDED, right[j], null, j + 1))
            added++
            j++
        }

        return DiffResult(
            lines = lines,
            addedCount = added,
            removedCount = removed,
            unchangedCount = unchanged,
        )
    }
}
