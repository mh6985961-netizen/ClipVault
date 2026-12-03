package com.example.domain.tools

import androidx.compose.runtime.Immutable
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipType
import com.example.domain.model.countWords
import java.net.URI
import java.util.Locale

enum class MergeFormatPreset(
    val label: String,
    val description: String,
) {
    BLANK_LINE("Paragraphs", "Separate clips with a blank line"),
    NEWLINE("New Lines", "Join each clip on its own line"),
    MARKDOWN_BULLETS("Bullet List", "Format each clip as a Markdown bullet"),
    NUMBERED_STEPS("Numbered", "Prefix each clip with 1., 2., 3."),
    CSV_LINE("Comma List", "Flatten into a single comma-separated line"),
    SECTION_DIVIDER("Dividers", "Separate clips with horizontal --- rules"),
    CODE_FENCE("Code Bundle", "Wrap merged snippets in a fenced code block"),
    CUSTOM("Custom", "Use your own delimiter string"),
}

@Immutable
data class MergeOptions(
    val preset: MergeFormatPreset = MergeFormatPreset.BLANK_LINE,
    val customDelimiter: String = " | ",
    val includeTitles: Boolean = false,
    val trimEachClip: Boolean = true,
    val deduplicateLines: Boolean = false,
    val reverseOrder: Boolean = false,
)

@Immutable
data class MergedClipResult(
    val mergedText: String,
    val clipCount: Int,
    val totalChars: Int,
    val totalWords: Int,
    val suggestedTitle: String,
)

enum class ContextualActionKind {
    OPEN_URL,
    COPY_CLEAN_URL,
    COPY_DOMAIN,
    COMPOSE_EMAIL,
    COPY_EMAIL,
    DIAL_PHONE,
    OPEN_JSON_TOOL,
    OPEN_MARKDOWN_TOOL,
    OPEN_CODEC_TOOL,
}

@Immutable
data class ContextualClipAction(
    val kind: ContextualActionKind,
    val label: String,
    val payload: String,
)

/**
 * Pure-Kotlin offline engine powering Multi-Clip Merge formatting and
 * zero-permission Contextual Smart Actions for Clip Detail inspection.
 */
@Immutable
class ClipMergeAndActionsEngine {

    private val urlRegex = Regex("https?://[^\\s<>\"'\\)\\]]+", RegexOption.IGNORE_CASE)
    private val emailRegex = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
    private val phoneRegex = Regex("(?<!\\d)(\\+?\\d[\\d\\s\\-().]{6,18}\\d)(?!\\d)")

    private val trackingParamPrefixes = listOf("utm_", "mc_", "yclid", "fbclid", "gclid", "msclkid", "igshid", "si", "ref_src", "ref_url")

    fun mergeClips(
        clips: List<ClipItem>,
        options: MergeOptions = MergeOptions(),
    ): MergedClipResult {
        if (clips.isEmpty()) {
            return MergedClipResult(
                mergedText = "",
                clipCount = 0,
                totalChars = 0,
                totalWords = 0,
                suggestedTitle = "Merged Clips",
            )
        }

        val ordered = if (options.reverseOrder) clips.reversed() else clips
        val preparedBlocks = ordered.mapIndexed { index, clip ->
            val rawBody = if (options.trimEachClip) clip.content.trim() else clip.content
            val bodyWithOptionalTitle = if (options.includeTitles && clip.title.isNotBlank() && clip.title.trim() != rawBody) {
                when (options.preset) {
                    MergeFormatPreset.MARKDOWN_BULLETS,
                    MergeFormatPreset.SECTION_DIVIDER,
                    -> "### ${clip.title.trim()}\n$rawBody"
                    MergeFormatPreset.CSV_LINE -> "${clip.title.trim()}: $rawBody"
                    else -> "${clip.title.trim()}\n$rawBody"
                }
            } else {
                rawBody
            }

            when (options.preset) {
                MergeFormatPreset.MARKDOWN_BULLETS -> {
                    val lines = bodyWithOptionalTitle.lines()
                    if (lines.size <= 1) {
                        "- $bodyWithOptionalTitle"
                    } else {
                        "- ${lines.first()}\n" + lines.drop(1).joinToString("\n") { "  $it" }
                    }
                }
                MergeFormatPreset.NUMBERED_STEPS -> {
                    val step = index + 1
                    val lines = bodyWithOptionalTitle.lines()
                    if (lines.size <= 1) {
                        "$step. $bodyWithOptionalTitle"
                    } else {
                        "$step. ${lines.first()}\n" + lines.drop(1).joinToString("\n") { "   $it" }
                    }
                }
                MergeFormatPreset.CSV_LINE -> bodyWithOptionalTitle.replace(Regex("\\s+"), " ").trim()
                else -> bodyWithOptionalTitle
            }
        }

        val joined = when (options.preset) {
            MergeFormatPreset.BLANK_LINE -> preparedBlocks.joinToString("\n\n")
            MergeFormatPreset.NEWLINE -> preparedBlocks.joinToString("\n")
            MergeFormatPreset.MARKDOWN_BULLETS -> preparedBlocks.joinToString("\n")
            MergeFormatPreset.NUMBERED_STEPS -> preparedBlocks.joinToString("\n")
            MergeFormatPreset.CSV_LINE -> preparedBlocks.joinToString(", ")
            MergeFormatPreset.SECTION_DIVIDER -> preparedBlocks.joinToString("\n\n---\n\n")
            MergeFormatPreset.CODE_FENCE -> "```\n${preparedBlocks.joinToString("\n\n")}\n```"
            MergeFormatPreset.CUSTOM -> {
                val decodedDelimiter = options.customDelimiter
                    .replace("\\n", "\n")
                    .replace("\\t", "\t")
                preparedBlocks.joinToString(decodedDelimiter)
            }
        }

        val finalText = if (options.deduplicateLines) {
            val seen = LinkedHashSet<String>()
            joined.lines().filter { line ->
                if (line.isBlank()) true else seen.add(line)
            }.joinToString("\n")
        } else {
            joined
        }

        val firstTitle = ordered.first().title.trim().take(28)
        val suggestedTitle = if (firstTitle.isNotEmpty()) {
            "Merged (${ordered.size}): $firstTitle"
        } else {
            "Merged ${ordered.size} Clips"
        }

        return MergedClipResult(
            mergedText = finalText,
            clipCount = ordered.size,
            totalChars = finalText.length,
            totalWords = countWords(finalText),
            suggestedTitle = suggestedTitle,
        )
    }

    fun extractContextualActions(clip: ClipItem): List<ContextualClipAction> {
        val text = clip.content.trim()
        if (text.isEmpty() || clip.type == ClipType.IMAGE) return emptyList()

        val actions = mutableListOf<ContextualClipAction>()

        // 1. URLs, Domain Extraction & Tracking-Param Stripping
        val urlMatch = urlRegex.find(text)?.value?.trimEnd('.', ',', ';')
        if (urlMatch != null) {
            actions.add(
                ContextualClipAction(
                    kind = ContextualActionKind.OPEN_URL,
                    label = "Open Link",
                    payload = urlMatch,
                ),
            )
            extractHost(urlMatch)?.let { host ->
                actions.add(
                    ContextualClipAction(
                        kind = ContextualActionKind.COPY_DOMAIN,
                        label = host,
                        payload = host,
                    ),
                )
            }
            stripTrackingParameters(urlMatch)?.let { cleanedUrl ->
                actions.add(
                    ContextualClipAction(
                        kind = ContextualActionKind.COPY_CLEAN_URL,
                        label = "Clean URL",
                        payload = cleanedUrl,
                    ),
                )
            }
        }

        // 2. Email Detection
        val emailMatch = emailRegex.find(text)?.value
        if (emailMatch != null) {
            actions.add(
                ContextualClipAction(
                    kind = ContextualActionKind.COMPOSE_EMAIL,
                    label = "Compose Email",
                    payload = emailMatch,
                ),
            )
            if (text != emailMatch) {
                actions.add(
                    ContextualClipAction(
                        kind = ContextualActionKind.COPY_EMAIL,
                        label = "Copy Email",
                        payload = emailMatch,
                    ),
                )
            }
        }

        // 3. Phone Detection (strictly ACTION_DIAL, never ACTION_CALL)
        val phoneMatch = if (urlMatch == null) {
            phoneRegex.find(text)?.groupValues?.getOrNull(1)?.trim()
        } else {
            null
        }
        if (phoneMatch != null && phoneMatch.count { it.isDigit() } in 7..15) {
            actions.add(
                ContextualClipAction(
                    kind = ContextualActionKind.DIAL_PHONE,
                    label = "Dial Number",
                    payload = phoneMatch,
                ),
            )
        }

        // 4. Structured JSON Detection
        if ((text.startsWith("{") && text.endsWith("}")) ||
            (text.startsWith("[") && text.endsWith("]"))
        ) {
            actions.add(
                ContextualClipAction(
                    kind = ContextualActionKind.OPEN_JSON_TOOL,
                    label = "Format JSON",
                    payload = text,
                ),
            )
        }

        // 5. Markdown Detection
        val looksLikeMarkdown = text.lines().any { line ->
            val t = line.trimStart()
            t.startsWith("# ") || t.startsWith("## ") || t.startsWith("```") || t.startsWith("> ")
        }
        if (looksLikeMarkdown) {
            actions.add(
                ContextualClipAction(
                    kind = ContextualActionKind.OPEN_MARKDOWN_TOOL,
                    label = "Preview Markdown",
                    payload = text,
                ),
            )
        }

        // 6. Code / Developer Hash & Codec Jump
        if (clip.type == ClipType.CODE) {
            actions.add(
                ContextualClipAction(
                    kind = ContextualActionKind.OPEN_CODEC_TOOL,
                    label = "Codec & Hash",
                    payload = text,
                ),
            )
        }

        return actions.distinctBy { it.kind }
    }

    fun extractHost(url: String): String? = runCatching {
        URI(url).host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
    }.getOrNull()

    /**
     * Strips common analytics/tracking query parameters (utm_*, fbclid, gclid, etc.).
     * Returns null if the URL has no tracking parameters to remove.
     */
    fun stripTrackingParameters(url: String): String? = runCatching {
        val uri = URI(url)
        val rawQuery = uri.rawQuery ?: return null
        val params = rawQuery.split("&").filter { it.isNotBlank() }
        val kept = params.filterNot { pair ->
            val key = pair.substringBefore('=').lowercase(Locale.ROOT)
            trackingParamPrefixes.any { prefix ->
                if (prefix.endsWith("_")) key.startsWith(prefix) else key == prefix
            }
        }
        if (kept.size == params.size) return null
        val rebuiltQuery = if (kept.isEmpty()) null else kept.joinToString("&")
        URI(
            uri.scheme,
            uri.rawAuthority,
            uri.rawPath,
            rebuiltQuery,
            uri.rawFragment,
        ).toASCIIString()
    }.getOrNull()
}
