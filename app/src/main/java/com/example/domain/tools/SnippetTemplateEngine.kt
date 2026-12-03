package com.example.domain.tools

import androidx.compose.runtime.Immutable
import com.squareup.moshi.JsonClass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Immutable
@JsonClass(generateAdapter = true)
data class SnippetTemplate(
    val id: String,
    val title: String,
    val category: String,
    val body: String,
    val usageCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Immutable
data class TemplatePlaceholder(
    val name: String,
    val defaultValue: String,
    val isBuiltIn: Boolean,
)

/**
 * Parses and expands reusable clipboard snippet templates containing dynamic
 * `{{variable}}` or `{{variable:default}}` placeholders, plus built-in tokens
 * (`{{date}}`, `{{time}}`, `{{iso_date}}`, `{{uuid}}`).
 */
@Immutable
class SnippetTemplateEngine {

    private val placeholderRegex = Regex("\\{\\{\\s*([a-zA-Z0-9_ .-]+?)(?::([^}]*))?\\s*\\}\\}")

    private val builtInNames = setOf("date", "time", "iso_date", "uuid")

    fun extractPlaceholders(body: String): List<TemplatePlaceholder> {
        val seen = LinkedHashMap<String, TemplatePlaceholder>()
        placeholderRegex.findAll(body).forEach { match ->
            val rawName = match.groupValues[1].trim()
            val normalizedKey = rawName.lowercase(Locale.ROOT)
            val defaultVal = match.groupValues.getOrElse(2) { "" }.trim()
            if (!seen.containsKey(normalizedKey)) {
                seen[normalizedKey] = TemplatePlaceholder(
                    name = rawName,
                    defaultValue = defaultVal,
                    isBuiltIn = normalizedKey in builtInNames,
                )
            }
        }
        return seen.values.toList()
    }

    fun render(
        body: String,
        values: Map<String, String>,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val normalizedValues = values.mapKeys { it.key.trim().lowercase(Locale.ROOT) }
        val builtIns = buildBuiltInTokens(nowMillis)
        return placeholderRegex.replace(body) { match ->
            val rawName = match.groupValues[1].trim()
            val key = rawName.lowercase(Locale.ROOT)
            val fallback = match.groupValues.getOrElse(2) { "" }.trim()
            val userValue = normalizedValues[key]
            when {
                !userValue.isNullOrBlank() -> userValue
                key in builtIns -> builtIns.getValue(key)
                fallback.isNotEmpty() -> fallback
                else -> match.value
            }
        }
    }

    private fun buildBuiltInTokens(nowMillis: Long): Map<String, String> {
        val date = Date(nowMillis)
        return mapOf(
            "date" to dateFormatter.get()!!.format(date),
            "time" to timeFormatter.get()!!.format(date),
            "iso_date" to isoDateFormatter.get()!!.format(date),
            "uuid" to UUID.randomUUID().toString().take(8),
        )
    }

    companion object {
        private val dateFormatter = ThreadLocal.withInitial {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        }
        private val timeFormatter = ThreadLocal.withInitial {
            SimpleDateFormat("HH:mm", Locale.getDefault())
        }
        private val isoDateFormatter = ThreadLocal.withInitial {
            SimpleDateFormat("yyyy-MM-dd", Locale.US)
        }
        fun starterTemplates(): List<SnippetTemplate> = listOf(
            SnippetTemplate(
                id = "tpl_bug_report",
                title = "Bug Report Ticket",
                category = "Engineering",
                body = """
                    ## Bug Summary ({{iso_date}})
                    **Component:** {{component:Android App}}
                    **Severity:** {{severity:Medium}}

                    ### Steps to Reproduce
                    1. {{step_one:Open ClipVault}}
                    2. {{step_two:Perform action}}

                    ### Expected vs Actual
                    - Expected: {{expected}}
                    - Actual: {{actual}}
                """.trimIndent(),
            ),
            SnippetTemplate(
                id = "tpl_meeting_recap",
                title = "Meeting Follow-Up",
                category = "Work",
                body = """
                    Hi {{recipient:Team}},

                    Thanks for syncing on {{topic}} ({{date}}). Here are our next steps:
                    - Action: {{next_step}}
                    - Owner: {{owner}}
                    - Target Date: {{due_date:Friday}}

                    Best,
                    {{sender_name}}
                """.trimIndent(),
            ),
            SnippetTemplate(
                id = "tpl_commit_msg",
                title = "Conventional Commit",
                category = "Code",
                body = "{{type:feat}}({{scope:ui}}): {{summary}}\n\nRef: #{{issue_id:101}}",
            ),
            SnippetTemplate(
                id = "tpl_quick_intro",
                title = "Quick Contact Share",
                category = "Personal",
                body = "{{name}} · {{role}} | {{email}} | {{link:https://example.com}}",
            ),
        )
    }
}
