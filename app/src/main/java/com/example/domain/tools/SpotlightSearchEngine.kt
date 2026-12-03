package com.example.domain.tools

import com.example.domain.model.ClipCollection
import com.example.domain.model.ClipItem
import kotlin.math.max

/**
 * Built-in studio commands indexed alongside vault content inside ClipVault's
 * Apple Spotlight-inspired Quick Command Palette.
 */
enum class SpotlightCommandId(
    val title: String,
    val subtitle: String,
    val keywords: List<String>,
) {
    PASTE_CLIPBOARD(
        title = "Paste from Clipboard",
        subtitle = "Capture current system clipboard into your vault",
        keywords = listOf("paste", "capture", "clipboard", "add", "import"),
    ),
    NEW_MANUAL_CLIP(
        title = "New Blank Clip",
        subtitle = "Compose a note, code snippet, or link manually",
        keywords = listOf("new", "create", "compose", "note", "write"),
    ),
    OPEN_JSON_FORMATTER(
        title = "JSON Formatter & Minifier",
        subtitle = "Pretty-print or minify JSON offline in Tools Studio",
        keywords = listOf("json", "format", "pretty", "minify", "tools"),
    ),
    OPEN_QR_GENERATOR(
        title = "Offline QR Code Generator",
        subtitle = "Turn any clip or URL into a scannable QR code",
        keywords = listOf("qr", "barcode", "scan", "share", "tools"),
    ),
    OPEN_REGEX_TESTER(
        title = "Regex Lab & Highlighter",
        subtitle = "Test regular expressions with live capture matches",
        keywords = listOf("regex", "pattern", "match", "code", "tools"),
    ),
    OPEN_CODEC_STUDIO(
        title = "Base64, URL, Hex & SHA-256",
        subtitle = "Encode, decode, and hash text locally",
        keywords = listOf("base64", "hash", "sha", "hex", "encode", "decode", "url"),
    ),
    OPEN_COLLECTIONS(
        title = "Browse Collections",
        subtitle = "Jump to your sculpted archival folders",
        keywords = listOf("folders", "collections", "organize", "groups"),
    ),
    OPEN_FAVORITES(
        title = "Pinned & Favorites Pinboard",
        subtitle = "View your curated keepsakes & pinboard gallery",
        keywords = listOf("pinned", "favorites", "stars", "saved", "pinboard"),
    ),
    OPEN_SETTINGS(
        title = "Vault Preferences & Theme Studio",
        subtitle = "Customize colors, privacy lock, and local JSON backup",
        keywords = listOf("settings", "theme", "backup", "privacy", "lock", "preferences"),
    ),
    TOGGLE_REDUCED_MOTION(
        title = "Toggle Reduced Motion",
        subtitle = "Switch between full Apple fluid springs and calm cross-fades",
        keywords = listOf("motion", "animation", "reduce", "accessibility", "spring"),
    ),
}

data class FuzzyMatchScore(
    val score: Int,
    val matchedIndices: List<Int>,
)

sealed class SpotlightResult {
    abstract val score: Int
    abstract val titleMatchedIndices: List<Int>

    data class ClipResult(
        val clip: ClipItem,
        override val score: Int,
        override val titleMatchedIndices: List<Int>,
        val bodyMatchedIndices: List<Int>,
    ) : SpotlightResult()

    data class CollectionResult(
        val collection: ClipCollection,
        override val score: Int,
        override val titleMatchedIndices: List<Int>,
    ) : SpotlightResult()

    data class TemplateResult(
        val template: SnippetTemplate,
        override val score: Int,
        override val titleMatchedIndices: List<Int>,
    ) : SpotlightResult()

    data class CommandResult(
        val command: SpotlightCommandId,
        override val score: Int,
        override val titleMatchedIndices: List<Int>,
    ) : SpotlightResult()
}

data class SpotlightSearchResults(
    val commands: List<SpotlightResult.CommandResult>,
    val clips: List<SpotlightResult.ClipResult>,
    val collections: List<SpotlightResult.CollectionResult>,
    val templates: List<SpotlightResult.TemplateResult>,
) {
    val totalCount: Int
        get() = commands.size + clips.size + collections.size + templates.size

    val isEmpty: Boolean
        get() = totalCount == 0
}

/**
 * Pure-Kotlin fuzzy search, ranking, and in-clip match finder powering
 * ClipVault's Spotlight Command Palette and Focus Reader.
 */
class SpotlightSearchEngine {

    /**
     * Subsequence fuzzy matcher inspired by macOS Spotlight / Sublime / Raycast:
     * - Awards consecutive character streak bonuses.
     * - Awards word-boundary start bonuses (after space, _, -, /, . or camelCase).
     * - Awards strong prefix match bonuses.
     * - Returns exact matched indices for real-time typography highlighting.
     */
    fun fuzzyMatch(query: String, target: String): FuzzyMatchScore? {
        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isEmpty() || target.isEmpty()) return null

        val lowerTarget = target.lowercase()
        val matched = ArrayList<Int>(cleanQuery.length)
        var qIdx = 0
        var tIdx = 0
        var score = 0
        var consecutiveStreak = 0

        while (qIdx < cleanQuery.length && tIdx < lowerTarget.length) {
            val qChar = cleanQuery[qIdx]
            if (qChar.isWhitespace()) {
                qIdx++
                continue
            }
            if (lowerTarget[tIdx] == qChar) {
                matched.add(tIdx)
                score += 12

                // Prefix bonus
                if (tIdx == 0) score += 22

                // Consecutive match bonus
                if (matched.size >= 2 && matched[matched.size - 2] == tIdx - 1) {
                    consecutiveStreak++
                    score += 10 + (consecutiveStreak * 4).coerceAtMost(24)
                } else {
                    consecutiveStreak = 0
                }

                // Word boundary or camelCase bonus
                if (tIdx > 0) {
                    val prev = target[tIdx - 1]
                    val curr = target[tIdx]
                    val isSeparator = prev == ' ' || prev == '_' || prev == '-' || prev == '/' || prev == '.'
                    val isCamel = prev.isLowerCase() && curr.isUpperCase()
                    if (isSeparator || isCamel) {
                        score += 16
                    }
                }
                qIdx++
            }
            tIdx++
        }

        // Skip any trailing whitespace in query
        while (qIdx < cleanQuery.length && cleanQuery[qIdx].isWhitespace()) {
            qIdx++
        }
        if (qIdx < cleanQuery.length || matched.isEmpty()) return null

        // Exact substring bonus
        val exactIdx = lowerTarget.indexOf(cleanQuery)
        if (exactIdx >= 0) {
            score += 35
            if (exactIdx == 0) score += 25
        }

        // Mild brevity preference so concise titles rank above sprawling walls of text
        val lengthPenalty = (target.length / 24).coerceAtMost(18)
        return FuzzyMatchScore(
            score = max(1, score - lengthPenalty),
            matchedIndices = matched,
        )
    }

    /**
     * Performs unified fuzzy search across commands, clips, collections, and templates.
     */
    fun search(
        query: String,
        clips: List<ClipItem>,
        collections: List<ClipCollection>,
        templates: List<SnippetTemplate>,
        maxClips: Int = 8,
        maxCommands: Int = 5,
    ): SpotlightSearchResults {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return SpotlightSearchResults(
                commands = SpotlightCommandId.entries.take(6).map {
                    SpotlightResult.CommandResult(it, score = 100, titleMatchedIndices = emptyList())
                },
                clips = clips.take(4).map {
                    SpotlightResult.ClipResult(it, score = 50, titleMatchedIndices = emptyList(), bodyMatchedIndices = emptyList())
                },
                collections = collections.take(3).map {
                    SpotlightResult.CollectionResult(it, score = 40, titleMatchedIndices = emptyList())
                },
                templates = emptyList(),
            )
        }

        val commandResults = SpotlightCommandId.entries.mapNotNull { cmd ->
            val titleMatch = fuzzyMatch(trimmed, cmd.title)
            val subtitleMatch = fuzzyMatch(trimmed, cmd.subtitle)
            val keywordScore = cmd.keywords.mapNotNull { fuzzyMatch(trimmed, it)?.score }.maxOrNull() ?: 0
            val bestScore = max(
                max(titleMatch?.score ?: 0, (subtitleMatch?.score ?: 0) - 8),
                keywordScore + 4,
            )
            if (bestScore > 0) {
                SpotlightResult.CommandResult(
                    command = cmd,
                    score = bestScore,
                    titleMatchedIndices = titleMatch?.matchedIndices.orEmpty(),
                )
            } else {
                null
            }
        }.sortedByDescending { it.score }.take(maxCommands)

        val clipResults = clips.mapNotNull { clip ->
            val titleMatch = if (clip.title.isNotBlank()) fuzzyMatch(trimmed, clip.title) else null
            // Never leak sensitive body matches while masked unless matched by title
            val bodyMatch = if (!clip.isSensitive) {
                fuzzyMatch(trimmed, clip.content.take(260))
            } else {
                null
            }
            val baseScore = max(titleMatch?.score ?: 0, (bodyMatch?.score ?: 0) - 6)
            if (baseScore > 0) {
                var boosted = baseScore
                if (clip.isPinned) boosted += 14
                if (clip.isFavorite) boosted += 10
                if (clip.copyCount > 2) boosted += (clip.copyCount * 2).coerceAtMost(12)
                SpotlightResult.ClipResult(
                    clip = clip,
                    score = boosted,
                    titleMatchedIndices = titleMatch?.matchedIndices.orEmpty(),
                    bodyMatchedIndices = bodyMatch?.matchedIndices.orEmpty(),
                )
            } else {
                null
            }
        }.sortedWith(
            compareByDescending<SpotlightResult.ClipResult> { it.score }
                .thenByDescending { it.clip.updatedAt },
        ).take(maxClips)

        val collectionResults = collections.mapNotNull { col ->
            val match = fuzzyMatch(trimmed, col.name) ?: return@mapNotNull null
            SpotlightResult.CollectionResult(
                collection = col,
                score = match.score + (col.clipCount.coerceAtMost(10)),
                titleMatchedIndices = match.matchedIndices,
            )
        }.sortedByDescending { it.score }.take(4)

        val templateResults = templates.mapNotNull { tpl ->
            val titleMatch = fuzzyMatch(trimmed, tpl.title)
            val bodyMatch = fuzzyMatch(trimmed, tpl.body.take(180))
            val best = max(titleMatch?.score ?: 0, (bodyMatch?.score ?: 0) - 6)
            if (best > 0) {
                SpotlightResult.TemplateResult(
                    template = tpl,
                    score = best,
                    titleMatchedIndices = titleMatch?.matchedIndices.orEmpty(),
                )
            } else {
                null
            }
        }.sortedByDescending { it.score }.take(4)

        return SpotlightSearchResults(
            commands = commandResults,
            clips = clipResults,
            collections = collectionResults,
            templates = templateResults,
        )
    }

    /**
     * Finds all non-overlapping case-insensitive occurrence ranges of [query] inside [text].
     * Powers ClipFocusReaderOverlay's live in-clip match highlighter & prev/next jumper.
     */
    fun findAllMatchRanges(text: String, query: String): List<IntRange> {
        val needle = query.trim()
        if (needle.isEmpty() || text.isEmpty()) return emptyList()
        val ranges = mutableListOf<IntRange>()
        var startIndex = 0
        while (startIndex <= text.length - needle.length) {
            val found = text.indexOf(needle, startIndex = startIndex, ignoreCase = true)
            if (found < 0) break
            ranges.add(found until (found + needle.length))
            startIndex = found + needle.length
        }
        return ranges
    }
}
