package com.example.domain.clipboard

import com.example.domain.model.ClipType

/**
 * High-confidence, offline content classifier for clipboard items.
 * Defaults to [ClipType.TEXT] whenever pattern confidence is low.
 */
class ContentClassifier {

    private val urlRegex = Regex(
        pattern = "^(?:https?://|www\\.)[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+(?::\\d{1,5})?(?:/[^\\s]*)?$",
        option = RegexOption.IGNORE_CASE,
    )

    private val emailRegex = Regex(
        pattern = "^(?:mailto:)?[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,24}$",
        option = RegexOption.IGNORE_CASE,
    )

    private val phoneAllowedCharsRegex = Regex("^[+]?[0-9()\\-\\s.]{7,24}$")
    private val dateLikeRegex = Regex("^\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}$|^\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}$")
    private val ipv4Regex = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")

    private val codeKeywordRegex = Regex(
        pattern = "(?m)^\\s*(?:fun |class |interface |object |val |var |import |package |const |let |function |export |def |async |public |private |SELECT |INSERT |UPDATE |DELETE |CREATE TABLE |<!DOCTYPE|<html|<svg|#include )",
    )

    fun classify(
        content: String,
        mimeType: String? = null,
        hasImageUri: Boolean = false,
        hasFileUri: Boolean = false,
    ): ClipType {
        if (hasImageUri || mimeType?.startsWith("image/", ignoreCase = true) == true) {
            return ClipType.IMAGE
        }
        if (hasFileUri) {
            return ClipType.FILE
        }

        val trimmed = content.trim()
        if (trimmed.isEmpty()) return ClipType.TEXT

        val isSingleLine = !trimmed.contains('\n') && !trimmed.contains('\r')

        if (isSingleLine) {
            if (urlRegex.matches(trimmed)) {
                return ClipType.LINK
            }
            if (emailRegex.matches(trimmed)) {
                return ClipType.EMAIL
            }
            if (isConfidentPhoneNumber(trimmed)) {
                return ClipType.PHONE
            }
        }

        if (isConfidentJson(trimmed) || isConfidentCode(trimmed)) {
            return ClipType.CODE
        }

        return ClipType.TEXT
    }

    fun suggestAutoTitle(content: String, type: ClipType): String {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return ""
        return when (type) {
            ClipType.LINK -> extractHostLabel(trimmed)
            ClipType.EMAIL -> trimmed.removePrefix("mailto:").removePrefix("MAILTO:").take(60)
            ClipType.PHONE -> trimmed.take(32)
            ClipType.CODE -> {
                val firstMeaningful = trimmed.lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() && it != "{" && it != "[" }
                    .orEmpty()
                if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                    "JSON Snippet"
                } else {
                    firstMeaningful.take(48)
                }
            }
            ClipType.IMAGE -> "Image Clip"
            ClipType.FILE -> "File Reference"
            ClipType.TEXT -> ""
        }
    }

    private fun isConfidentPhoneNumber(candidate: String): Boolean {
        if (!phoneAllowedCharsRegex.matches(candidate)) return false
        if (dateLikeRegex.matches(candidate) || ipv4Regex.matches(candidate)) return false
        // Reject decimal numbers like 1234.5678
        if (candidate.count { it == '.' } == 1 && !candidate.startsWith("+") && !candidate.contains(' ')) {
            return false
        }
        val digitCount = candidate.count { it.isDigit() }
        if (digitCount !in 7..15) return false
        // Require either international '+' prefix, formatting punctuation, or >= 10 digits
        val hasFormatting = candidate.startsWith("+") ||
            candidate.contains('(') ||
            candidate.contains('-') ||
            candidate.contains(' ')
        return hasFormatting || digitCount >= 10
    }

    private fun isConfidentJson(trimmed: String): Boolean {
        val looksObject = trimmed.startsWith("{") && trimmed.endsWith("}") && trimmed.contains(":")
        val looksArray = trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length >= 4
        if (!looksObject && !looksArray) return false
        val quotesCount = trimmed.count { it == '"' }
        return quotesCount >= 2
    }

    private fun isConfidentCode(trimmed: String): Boolean {
        val lines = trimmed.lines()
        val hasKeywords = codeKeywordRegex.containsMatchIn(trimmed)
        if (hasKeywords && (lines.size >= 2 || trimmed.contains("{") || trimmed.contains(";"))) {
            return true
        }
        if (lines.size >= 3) {
            var codeSignals = 0
            if (trimmed.contains("->") || trimmed.contains("=>")) codeSignals++
            if (trimmed.contains("{") && trimmed.contains("}")) codeSignals++
            if (trimmed.contains("();") || trimmed.contains(");")) codeSignals++
            if (trimmed.contains("==") || trimmed.contains("!=") || trimmed.contains(":=")) codeSignals++
            if (trimmed.contains("</") && trimmed.contains(">")) codeSignals++
            if (codeSignals >= 2) return true
        }
        return false
    }

    private fun extractHostLabel(url: String): String {
        val withoutScheme = url
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("HTTPS://")
            .removePrefix("HTTP://")
            .removePrefix("www.")
        return withoutScheme.substringBefore('/').substringBefore('?').take(60)
    }
}
