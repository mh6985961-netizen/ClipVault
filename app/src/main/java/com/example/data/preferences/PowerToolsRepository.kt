package com.example.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.domain.model.ClipType
import com.example.domain.tools.AutoRoutingRule
import com.example.domain.tools.ClipRevisionSnapshot
import com.example.domain.tools.ClipTagBinding
import com.example.domain.tools.RevisionAndTagEngine
import com.example.domain.tools.SmartTag
import com.example.domain.tools.SnippetTemplate
import com.example.domain.tools.SnippetTemplateEngine
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

@JsonClass(generateAdapter = true)
data class TemplatesEnvelope(
    val version: Int = 1,
    val items: List<SnippetTemplate> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RoutingRulesEnvelope(
    val version: Int = 1,
    val items: List<AutoRoutingRule> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SmartTagsEnvelope(
    val version: Int = 1,
    val tags: List<SmartTag> = emptyList(),
    val bindings: List<ClipTagBinding> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RevisionsEnvelope(
    val version: Int = 1,
    val snapshots: List<ClipRevisionSnapshot> = emptyList(),
)

/**
 * Local-only DataStore + Moshi JSON repository persisting user Snippet Templates,
 * Smart Auto-Routing Rules, Custom Smart Tags & Clip-Tag Bindings, and Clip Edit Revision Snapshots
 * cleanly without altering the Room database schema.
 */
class PowerToolsRepository(
    private val dataStore: DataStore<Preferences>,
    moshi: Moshi = Moshi.Builder().build(),
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private object Keys {
        val TEMPLATES_JSON = stringPreferencesKey("power_snippet_templates_json")
        val ROUTING_RULES_JSON = stringPreferencesKey("power_auto_routing_rules_json")
        val SMART_TAGS_JSON = stringPreferencesKey("power_smart_tags_json")
        val CLIP_REVISIONS_JSON = stringPreferencesKey("power_clip_revisions_json")
    }

    private val templatesAdapter = moshi.adapter(TemplatesEnvelope::class.java)
    private val rulesAdapter = moshi.adapter(RoutingRulesEnvelope::class.java)
    private val tagsAdapter = moshi.adapter(SmartTagsEnvelope::class.java)
    private val revisionsAdapter = moshi.adapter(RevisionsEnvelope::class.java)

    private fun parseTemplates(raw: String?): List<SnippetTemplate> =
        if (raw.isNullOrBlank()) {
            SnippetTemplateEngine.starterTemplates()
        } else {
            runCatching { templatesAdapter.fromJson(raw)?.items }.getOrNull()
                ?: SnippetTemplateEngine.starterTemplates()
        }

    private fun parseRoutingRules(raw: String?): List<AutoRoutingRule> =
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { rulesAdapter.fromJson(raw)?.items }.getOrNull().orEmpty()
        }

    private fun parseSmartTagsEnvelope(raw: String?): SmartTagsEnvelope =
        if (raw.isNullOrBlank()) {
            SmartTagsEnvelope(tags = RevisionAndTagEngine.starterTags())
        } else {
            runCatching { tagsAdapter.fromJson(raw) }.getOrNull()
                ?: SmartTagsEnvelope(tags = RevisionAndTagEngine.starterTags())
        }

    private fun parseRevisions(raw: String?): List<ClipRevisionSnapshot> =
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { revisionsAdapter.fromJson(raw)?.snapshots }.getOrNull().orEmpty()
        }

    val templates: Flow<List<SnippetTemplate>> = dataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs -> prefs[Keys.TEMPLATES_JSON] }
        .distinctUntilChanged()
        .map { raw -> parseTemplates(raw) }
        .flowOn(parseDispatcher)

    val routingRules: Flow<List<AutoRoutingRule>> = dataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs -> prefs[Keys.ROUTING_RULES_JSON] }
        .distinctUntilChanged()
        .map { raw -> parseRoutingRules(raw) }
        .flowOn(parseDispatcher)

    private val smartTagsEnvelopeFlow: Flow<SmartTagsEnvelope> = dataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs -> prefs[Keys.SMART_TAGS_JSON] }
        .distinctUntilChanged()
        .map { raw -> parseSmartTagsEnvelope(raw) }
        .flowOn(parseDispatcher)

    val smartTags: Flow<List<SmartTag>> = smartTagsEnvelopeFlow
        .map { it.tags }
        .distinctUntilChanged()

    val clipTagMap: Flow<Map<Long, List<String>>> = smartTagsEnvelopeFlow
        .map { env ->
            val validIds = env.tags.map { it.id }.toSet()
            env.bindings.associate { binding ->
                binding.clipId to binding.tagIds.filter { it in validIds }
            }.filterValues { it.isNotEmpty() }
        }
        .distinctUntilChanged()

    val clipRevisionsMap: Flow<Map<Long, List<ClipRevisionSnapshot>>> = dataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs -> prefs[Keys.CLIP_REVISIONS_JSON] }
        .distinctUntilChanged()
        .map { raw ->
            parseRevisions(raw)
                .groupBy { it.clipId }
                .mapValues { (_, items) -> items.sortedByDescending { it.capturedAt } }
        }
        .flowOn(parseDispatcher)

    suspend fun getRoutingRulesSnapshot(): List<AutoRoutingRule> = routingRules.first()

    suspend fun upsertTemplate(
        id: String?,
        title: String,
        category: String,
        body: String,
    ) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) return
        val cleanCategory = category.trim().ifBlank { "General" }
        val now = System.currentTimeMillis()
        val targetId = id?.takeIf { it.isNotBlank() } ?: "tpl_${UUID.randomUUID().toString().take(10)}"
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val current = parseTemplates(prefs[Keys.TEMPLATES_JSON]).toMutableList()
                val existingIdx = current.indexOfFirst { it.id == targetId }
                val entry = SnippetTemplate(
                    id = targetId,
                    title = cleanTitle,
                    category = cleanCategory,
                    body = cleanBody,
                    usageCount = if (existingIdx >= 0) current[existingIdx].usageCount else 0,
                    updatedAt = now,
                )
                if (existingIdx >= 0) {
                    current[existingIdx] = entry
                } else {
                    current.add(0, entry)
                }
                prefs[Keys.TEMPLATES_JSON] = templatesAdapter.toJson(TemplatesEnvelope(items = current))
            }
        }
    }

    suspend fun recordTemplateUsage(id: String) {
        val now = System.currentTimeMillis()
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val current = parseTemplates(prefs[Keys.TEMPLATES_JSON])
                var changed = false
                val updated = current.map { tpl ->
                    if (tpl.id == id) {
                        changed = true
                        tpl.copy(usageCount = tpl.usageCount + 1, updatedAt = now)
                    } else {
                        tpl
                    }
                }
                if (changed) {
                    prefs[Keys.TEMPLATES_JSON] = templatesAdapter.toJson(TemplatesEnvelope(items = updated))
                }
            }
        }
    }

    suspend fun deleteTemplate(id: String) {
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val current = parseTemplates(prefs[Keys.TEMPLATES_JSON])
                val updated = current.filterNot { it.id == id }
                if (updated.size != current.size) {
                    prefs[Keys.TEMPLATES_JSON] = templatesAdapter.toJson(TemplatesEnvelope(items = updated))
                }
            }
        }
    }

    suspend fun upsertRoutingRule(
        id: String?,
        name: String,
        matchKindKey: String,
        pattern: String,
        targetCollectionId: Long?,
        autoPin: Boolean,
        autoFavorite: Boolean,
        enabled: Boolean = true,
    ) {
        val cleanName = name.trim()
        val cleanPattern = pattern.trim()
        if (cleanName.isEmpty() || cleanPattern.isEmpty()) return
        val targetId = id?.takeIf { it.isNotBlank() } ?: "rule_${UUID.randomUUID().toString().take(10)}"
        val entry = AutoRoutingRule(
            id = targetId,
            name = cleanName,
            matchKindKey = matchKindKey,
            pattern = cleanPattern,
            targetCollectionId = targetCollectionId,
            autoPin = autoPin,
            autoFavorite = autoFavorite,
            enabled = enabled,
        )
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val current = parseRoutingRules(prefs[Keys.ROUTING_RULES_JSON]).toMutableList()
                val existingIdx = current.indexOfFirst { it.id == targetId }
                if (existingIdx >= 0) {
                    current[existingIdx] = entry
                } else {
                    current.add(0, entry)
                }
                prefs[Keys.ROUTING_RULES_JSON] = rulesAdapter.toJson(RoutingRulesEnvelope(items = current))
            }
        }
    }

    suspend fun toggleRoutingRule(id: String, enabled: Boolean) {
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val current = parseRoutingRules(prefs[Keys.ROUTING_RULES_JSON])
                var changed = false
                val updated = current.map { rule ->
                    if (rule.id == id && rule.enabled != enabled) {
                        changed = true
                        rule.copy(enabled = enabled)
                    } else {
                        rule
                    }
                }
                if (changed) {
                    prefs[Keys.ROUTING_RULES_JSON] = rulesAdapter.toJson(RoutingRulesEnvelope(items = updated))
                }
            }
        }
    }

    suspend fun deleteRoutingRule(id: String) {
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val current = parseRoutingRules(prefs[Keys.ROUTING_RULES_JSON])
                val updated = current.filterNot { it.id == id }
                if (updated.size != current.size) {
                    prefs[Keys.ROUTING_RULES_JSON] = rulesAdapter.toJson(RoutingRulesEnvelope(items = updated))
                }
            }
        }
    }

    suspend fun clearCollectionFromRules(collectionId: Long) {
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val current = parseRoutingRules(prefs[Keys.ROUTING_RULES_JSON])
                var changed = false
                val updated = current.map { rule ->
                    if (rule.targetCollectionId == collectionId) {
                        changed = true
                        rule.copy(targetCollectionId = null)
                    } else {
                        rule
                    }
                }
                if (changed) {
                    prefs[Keys.ROUTING_RULES_JSON] = rulesAdapter.toJson(RoutingRulesEnvelope(items = updated))
                }
            }
        }
    }

    // --- Smart Tags & Clip Tag Bindings ---

    suspend fun upsertSmartTag(
        id: String?,
        name: String,
        colorArgb: Long,
    ): SmartTag? {
        val cleanName = name.trim().removePrefix("#").trim()
        if (cleanName.isEmpty()) return null
        val targetId = id?.takeIf { it.isNotBlank() } ?: "tag_${UUID.randomUUID().toString().take(10)}"
        val now = System.currentTimeMillis()
        return kotlinx.coroutines.withContext(parseDispatcher) {
            var resolvedTag: SmartTag? = null
            dataStore.edit { prefs ->
                val env = parseSmartTagsEnvelope(prefs[Keys.SMART_TAGS_JSON])
                val currentTags = env.tags.toMutableList()
                val existingIdx = currentTags.indexOfFirst {
                    it.id == targetId || it.name.equals(cleanName, ignoreCase = true)
                }
                val tag = SmartTag(
                    id = if (existingIdx >= 0) currentTags[existingIdx].id else targetId,
                    name = cleanName,
                    colorArgb = colorArgb,
                    createdAt = if (existingIdx >= 0) currentTags[existingIdx].createdAt else now,
                )
                if (existingIdx >= 0) {
                    currentTags[existingIdx] = tag
                } else {
                    currentTags.add(tag)
                }
                resolvedTag = tag
                prefs[Keys.SMART_TAGS_JSON] = tagsAdapter.toJson(env.copy(tags = currentTags))
            }
            resolvedTag
        }
    }

    suspend fun deleteSmartTag(tagId: String) {
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val env = parseSmartTagsEnvelope(prefs[Keys.SMART_TAGS_JSON])
                val updatedTags = env.tags.filterNot { it.id == tagId }
                val updatedBindings = env.bindings.mapNotNull { binding ->
                    val filtered = binding.tagIds.filterNot { it == tagId }
                    if (filtered.isEmpty()) null else binding.copy(tagIds = filtered)
                }
                prefs[Keys.SMART_TAGS_JSON] = tagsAdapter.toJson(
                    SmartTagsEnvelope(tags = updatedTags, bindings = updatedBindings),
                )
            }
        }
    }

    suspend fun setClipTags(clipId: Long, tagIds: List<String>) {
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val env = parseSmartTagsEnvelope(prefs[Keys.SMART_TAGS_JSON])
                val validTagIds = env.tags.map { it.id }.toSet()
                val cleanIds = tagIds.distinct().filter { it in validTagIds }
                val otherBindings = env.bindings.filterNot { it.clipId == clipId }.toMutableList()
                if (cleanIds.isNotEmpty()) {
                    otherBindings.add(ClipTagBinding(clipId = clipId, tagIds = cleanIds))
                }
                prefs[Keys.SMART_TAGS_JSON] = tagsAdapter.toJson(env.copy(bindings = otherBindings))
            }
        }
    }

    suspend fun toggleTagOnClip(clipId: Long, tagId: String) {
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val env = parseSmartTagsEnvelope(prefs[Keys.SMART_TAGS_JSON])
                val validTagIds = env.tags.map { it.id }.toSet()
                if (tagId !in validTagIds) return@edit
                val existing = env.bindings.firstOrNull { it.clipId == clipId }?.tagIds.orEmpty()
                val next = (if (tagId in existing) existing - tagId else existing + tagId)
                    .distinct()
                    .filter { it in validTagIds }
                val otherBindings = env.bindings.filterNot { it.clipId == clipId }.toMutableList()
                if (next.isNotEmpty()) {
                    otherBindings.add(ClipTagBinding(clipId = clipId, tagIds = next))
                }
                prefs[Keys.SMART_TAGS_JSON] = tagsAdapter.toJson(env.copy(bindings = otherBindings))
            }
        }
    }

    // --- Clip Revision History Snapshots ---

    suspend fun recordClipRevision(
        clipId: Long,
        previousTitle: String,
        previousContent: String,
        previousType: ClipType,
        changeSummary: String,
        maxRevisionsPerClip: Int = 20,
        maxTotalRevisions: Int = 250,
    ) {
        if (previousContent.isBlank()) return
        val snapshotId = "rev_${UUID.randomUUID().toString().take(10)}"
        val now = System.currentTimeMillis()
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val currentAll = parseRevisions(prefs[Keys.CLIP_REVISIONS_JSON])
                val currentMap = currentAll
                    .groupBy { it.clipId }
                    .mapValues { (_, items) -> items.sortedByDescending { it.capturedAt } }
                val existingForClip = currentMap[clipId].orEmpty()
                if (existingForClip.firstOrNull()?.content == previousContent &&
                    existingForClip.firstOrNull()?.title == previousTitle
                ) {
                    return@edit
                }
                val snapshot = ClipRevisionSnapshot(
                    id = snapshotId,
                    clipId = clipId,
                    title = previousTitle,
                    content = previousContent,
                    typeName = previousType.name,
                    capturedAt = now,
                    changeSummary = changeSummary,
                )
                val updatedForClip = (listOf(snapshot) + existingForClip).take(maxRevisionsPerClip)
                val mergedAll = (currentMap + (clipId to updatedForClip))
                    .values
                    .flatten()
                    .sortedByDescending { it.capturedAt }
                    .take(maxTotalRevisions)
                prefs[Keys.CLIP_REVISIONS_JSON] = revisionsAdapter.toJson(RevisionsEnvelope(snapshots = mergedAll))
            }
        }
    }

    suspend fun deleteRevisionSnapshot(revisionId: String) {
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val current = parseRevisions(prefs[Keys.CLIP_REVISIONS_JSON])
                val remaining = current.filterNot { it.id == revisionId }
                if (remaining.size != current.size) {
                    prefs[Keys.CLIP_REVISIONS_JSON] = revisionsAdapter.toJson(RevisionsEnvelope(snapshots = remaining))
                }
            }
        }
    }

    suspend fun clearMetadataForClips(clipIds: Collection<Long>) {
        if (clipIds.isEmpty()) return
        val targetSet = clipIds.toSet()
        kotlinx.coroutines.withContext(parseDispatcher) {
            dataStore.edit { prefs ->
                val rawTags = prefs[Keys.SMART_TAGS_JSON]
                if (!rawTags.isNullOrBlank()) {
                    val env = parseSmartTagsEnvelope(rawTags)
                    val filteredBindings = env.bindings.filterNot { it.clipId in targetSet }
                    if (filteredBindings.size != env.bindings.size) {
                        prefs[Keys.SMART_TAGS_JSON] = tagsAdapter.toJson(env.copy(bindings = filteredBindings))
                    }
                }
                val rawRevs = prefs[Keys.CLIP_REVISIONS_JSON]
                if (!rawRevs.isNullOrBlank()) {
                    val currentRevs = parseRevisions(rawRevs)
                    val remainingRevs = currentRevs.filterNot { it.clipId in targetSet }
                    if (remainingRevs.size != currentRevs.size) {
                        prefs[Keys.CLIP_REVISIONS_JSON] = revisionsAdapter.toJson(
                            RevisionsEnvelope(snapshots = remainingRevs),
                        )
                    }
                }
            }
        }
    }
}
