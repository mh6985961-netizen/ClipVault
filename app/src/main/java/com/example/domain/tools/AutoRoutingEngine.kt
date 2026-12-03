package com.example.domain.tools

import androidx.compose.runtime.Immutable
import com.example.domain.model.ClipType
import com.squareup.moshi.JsonClass
import java.util.Locale

enum class RoutingMatchKind(
    val key: String,
    val label: String,
    val placeholder: String,
) {
    CONTENT_TYPE("content_type", "Clip Type", "LINK, CODE, EMAIL, PHONE"),
    DOMAIN_CONTAINS("domain_contains", "URL Domain", "github.com, docs.google.com"),
    KEYWORD_CONTAINS("keyword_contains", "Contains Keyword", "invoice, TODO, meeting"),
    REGEX_PATTERN("regex_pattern", "Matches Regex", "^https://.*\\.pdf$");

    companion object {
        fun fromKey(key: String?): RoutingMatchKind =
            entries.firstOrNull { it.key == key } ?: KEYWORD_CONTAINS
    }
}

@Immutable
@JsonClass(generateAdapter = true)
data class AutoRoutingRule(
    val id: String,
    val name: String,
    val matchKindKey: String,
    val pattern: String,
    val targetCollectionId: Long?,
    val autoPin: Boolean = false,
    val autoFavorite: Boolean = false,
    val enabled: Boolean = true,
) {
    val matchKind: RoutingMatchKind get() = RoutingMatchKind.fromKey(matchKindKey)
}

@Immutable
data class RoutingMatchOutcome(
    val matchedRule: AutoRoutingRule,
    val targetCollectionId: Long?,
    val autoPin: Boolean,
    val autoFavorite: Boolean,
)

/**
 * Evaluates user-defined offline Auto-Routing Rules against incoming clipboard text
 * and classified ClipType to automatically file clips into collections and apply flags.
 */
@Immutable
class AutoRoutingEngine {

    private val urlHostRegex = Regex("https?://([^/\\s:?#]+)", RegexOption.IGNORE_CASE)

    fun evaluate(
        content: String,
        detectedType: ClipType,
        rules: List<AutoRoutingRule>,
    ): RoutingMatchOutcome? {
        for (rule in rules) {
            if (!rule.enabled) continue
            if (matchesRule(content, detectedType, rule)) {
                return RoutingMatchOutcome(
                    matchedRule = rule,
                    targetCollectionId = rule.targetCollectionId,
                    autoPin = rule.autoPin,
                    autoFavorite = rule.autoFavorite,
                )
            }
        }
        return null
    }

    fun matchesRule(
        content: String,
        detectedType: ClipType,
        rule: AutoRoutingRule,
    ): Boolean {
        val needle = rule.pattern.trim()
        if (needle.isEmpty()) return false

        return when (rule.matchKind) {
            RoutingMatchKind.CONTENT_TYPE -> {
                val allowedTypes = needle.split(',')
                    .map { it.trim().uppercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() }
                detectedType.name in allowedTypes || detectedType.label.uppercase(Locale.ROOT) in allowedTypes
            }

            RoutingMatchKind.DOMAIN_CONTAINS -> {
                val hosts = urlHostRegex.findAll(content)
                    .map { it.groupValues[1].lowercase(Locale.ROOT) }
                    .toList()
                val targets = needle.split(',')
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() }
                hosts.any { host -> targets.any { domain -> host == domain || host.endsWith(".$domain") || host.contains(domain) } }
            }

            RoutingMatchKind.KEYWORD_CONTAINS -> {
                val lowered = content.lowercase(Locale.ROOT)
                needle.split(',')
                    .map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() }
                    .any { keyword -> lowered.contains(keyword) }
            }

            RoutingMatchKind.REGEX_PATTERN -> {
                runCatching {
                    Regex(needle, RegexOption.IGNORE_CASE).containsMatchIn(content)
                }.getOrDefault(false)
            }
        }
    }
}
