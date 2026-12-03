package com.example.data.quickbubble

import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.domain.quickbubble.QuickBubbleAnimationIntensity
import com.example.domain.quickbubble.QuickBubbleEdge
import com.example.domain.quickbubble.QuickBubblePanelSize
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.domain.quickbubble.QuickBubbleSection
import com.example.domain.quickbubble.QuickBubbleSectionLogic
import com.example.domain.quickbubble.QuickBubbleSize
import com.example.domain.quickbubble.QuickBubbleStartBehavior
import com.example.domain.quickbubble.QuickBubbleState
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * Persistent DataStore repository for all ClipVault Quick Bubble preferences,
 * lifecycle state (`ACTIVE` / `TEMPORARILY_DISMISSED` / `DISABLED`),
 * customized navigation section order, enabled sections, and saved bubble coordinates.
 *
 * Uses the existing `clipVaultDataStore` so settings persist reliably across panel collapse,
 * temporary drag-to-dismiss, app restarts, process death, device reboots, and app upgrades,
 * mirrored to a lightweight [SharedPreferences] startup snapshot so Frame 0 of the app and
 * floating overlay start at the exact docked edge, size, and state without a 1-frame jump.
 */
class QuickBubblePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
    private val startupSnapshotPrefs: SharedPreferences? = null,
) {
    companion object {
        const val STARTUP_SNAPSHOT_PREFS_NAME = "clipvault_qb_startup_snapshot"
        private const val SNAPSHOT_INITIALIZED = "qb_snapshot_initialized"
    }

    @Volatile
    private var lastMirroredSnapshot: QuickBubblePreferences? = null

    private object Keys {
        val ENABLED = booleanPreferencesKey("qb_enabled")
        val BUBBLE_STATE = stringPreferencesKey("qb_state")
        val START_BEHAVIOR = stringPreferencesKey("qb_start_behavior")
        val DEFAULT_SECTION = stringPreferencesKey("qb_default_section")
        val TEMPORARILY_PAUSED = booleanPreferencesKey("qb_temporarily_paused")

        val SECTION_ORDER = stringPreferencesKey("qb_section_order_csv")
        val ENABLED_SECTIONS = stringPreferencesKey("qb_enabled_sections_csv")

        val BUBBLE_SIZE = stringPreferencesKey("qb_bubble_size")
        val PANEL_SIZE = stringPreferencesKey("qb_panel_size")
        val PANEL_OPACITY = floatPreferencesKey("qb_panel_opacity")
        val ANIMATION_INTENSITY = stringPreferencesKey("qb_animation_intensity")
        val SHOW_TIMESTAMPS = booleanPreferencesKey("qb_show_timestamps")

        val REMEMBER_POSITION = booleanPreferencesKey("qb_remember_position")
        val DOCKED_EDGE = stringPreferencesKey("qb_docked_edge")
        val VERTICAL_FRACTION = floatPreferencesKey("qb_vertical_fraction")

        val LONG_PRESS_DURATION_MS = longPreferencesKey("qb_long_press_duration_ms")
        val HAPTICS_ENABLED = booleanPreferencesKey("qb_haptics_enabled")
        val AUTO_HIDE_AFTER_COPY = booleanPreferencesKey("qb_auto_hide_after_copy")
        val AUTO_HIDE_IDLE_SECONDS = intPreferencesKey("qb_auto_hide_idle_seconds")
        val HIDE_WHILE_IN_CLIPVAULT = booleanPreferencesKey("qb_hide_while_in_clipvault")
    }

    /**
     * Reads the last committed [QuickBubblePreferences] synchronously from [startupSnapshotPrefs]
     * so overlay attachment and settings UI start with exact coordinates and visual sizing before
     * asynchronous DataStore I/O completes.
     */
    fun readInitialPreferences(): QuickBubblePreferences {
        val snap = startupSnapshotPrefs ?: return QuickBubblePreferences()
        if (!snap.getBoolean(SNAPSHOT_INITIALIZED, false)) {
            return QuickBubblePreferences()
        }
        val savedOrder = parseSectionList(snap.getString(Keys.SECTION_ORDER.name, null))
            ?.let { QuickBubbleSectionLogic.normalizeFullOrder(it) }
            ?: QuickBubbleSection.DEFAULT_ORDER
        val savedEnabled = parseSectionList(snap.getString(Keys.ENABLED_SECTIONS.name, null))
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: QuickBubbleSection.DEFAULT_ENABLED
        val defaultSec = QuickBubbleSection.fromKey(snap.getString(Keys.DEFAULT_SECTION.name, null))
            ?: QuickBubbleSection.PINNED
        val resolvedState = QuickBubbleState.fromKey(snap.getString(Keys.BUBBLE_STATE.name, null))
            ?: if (snap.getBoolean(Keys.ENABLED.name, false)) QuickBubbleState.ACTIVE else QuickBubbleState.DISABLED

        return QuickBubblePreferences(
            enabled = resolvedState != QuickBubbleState.DISABLED,
            startBehavior = QuickBubbleStartBehavior.fromKey(snap.getString(Keys.START_BEHAVIOR.name, null)),
            defaultSection = defaultSec,
            temporarilyPaused = snap.getBoolean(Keys.TEMPORARILY_PAUSED.name, false),
            bubbleState = resolvedState,
            sectionOrder = savedOrder,
            enabledSections = savedEnabled,
            bubbleSize = QuickBubbleSize.fromKey(snap.getString(Keys.BUBBLE_SIZE.name, null)),
            panelSize = QuickBubblePanelSize.fromKey(snap.getString(Keys.PANEL_SIZE.name, null)),
            panelOpacity = snap.getFloat(Keys.PANEL_OPACITY.name, 0.98f).coerceIn(0.84f, 1.0f),
            animationIntensity = QuickBubbleAnimationIntensity.fromKey(snap.getString(Keys.ANIMATION_INTENSITY.name, null)),
            showTimestamps = snap.getBoolean(Keys.SHOW_TIMESTAMPS.name, true),
            rememberPosition = snap.getBoolean(Keys.REMEMBER_POSITION.name, true),
            dockedEdge = QuickBubbleEdge.fromKey(snap.getString(Keys.DOCKED_EDGE.name, null)),
            verticalFraction = snap.getFloat(Keys.VERTICAL_FRACTION.name, 0.68f).coerceIn(0.05f, 0.95f),
            longPressDurationMs = snap.getLong(Keys.LONG_PRESS_DURATION_MS.name, 450L).coerceIn(280L, 900L),
            hapticsEnabled = snap.getBoolean(Keys.HAPTICS_ENABLED.name, true),
            autoHideAfterCopy = snap.getBoolean(Keys.AUTO_HIDE_AFTER_COPY.name, false),
            autoHideIdleSeconds = snap.getInt(Keys.AUTO_HIDE_IDLE_SECONDS.name, 0).coerceIn(0, 120),
            hideWhileInClipVault = snap.getBoolean(Keys.HIDE_WHILE_IN_CLIPVAULT.name, true),
        )
    }

    private fun mirrorToStartupSnapshot(resolved: QuickBubblePreferences) {
        val snap = startupSnapshotPrefs ?: return
        if (lastMirroredSnapshot == resolved && snap.getBoolean(SNAPSHOT_INITIALIZED, false)) {
            return
        }
        lastMirroredSnapshot = resolved
        snap.edit().apply {
            putBoolean(SNAPSHOT_INITIALIZED, true)
            putBoolean(Keys.ENABLED.name, resolved.enabled)
            putString(Keys.BUBBLE_STATE.name, resolved.bubbleState.key)
            putString(Keys.START_BEHAVIOR.name, resolved.startBehavior.key)
            putString(Keys.DEFAULT_SECTION.name, resolved.defaultSection.key)
            putBoolean(Keys.TEMPORARILY_PAUSED.name, resolved.temporarilyPaused)
            putString(Keys.SECTION_ORDER.name, resolved.sectionOrder.joinToString(",") { it.key })
            putString(Keys.ENABLED_SECTIONS.name, resolved.enabledSections.joinToString(",") { it.key })
            putString(Keys.BUBBLE_SIZE.name, resolved.bubbleSize.key)
            putString(Keys.PANEL_SIZE.name, resolved.panelSize.key)
            putFloat(Keys.PANEL_OPACITY.name, resolved.panelOpacity)
            putString(Keys.ANIMATION_INTENSITY.name, resolved.animationIntensity.key)
            putBoolean(Keys.SHOW_TIMESTAMPS.name, resolved.showTimestamps)
            putBoolean(Keys.REMEMBER_POSITION.name, resolved.rememberPosition)
            putString(Keys.DOCKED_EDGE.name, resolved.dockedEdge.key)
            putFloat(Keys.VERTICAL_FRACTION.name, resolved.verticalFraction)
            putLong(Keys.LONG_PRESS_DURATION_MS.name, resolved.longPressDurationMs)
            putBoolean(Keys.HAPTICS_ENABLED.name, resolved.hapticsEnabled)
            putBoolean(Keys.AUTO_HIDE_AFTER_COPY.name, resolved.autoHideAfterCopy)
            putInt(Keys.AUTO_HIDE_IDLE_SECONDS.name, resolved.autoHideIdleSeconds)
            putBoolean(Keys.HIDE_WHILE_IN_CLIPVAULT.name, resolved.hideWhileInClipVault)
            apply()
        }
    }

    val preferences: Flow<QuickBubblePreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val savedOrder = parseSectionList(prefs[Keys.SECTION_ORDER])
                ?.let { QuickBubbleSectionLogic.normalizeFullOrder(it) }
                ?: QuickBubbleSection.DEFAULT_ORDER

            val savedEnabled = parseSectionList(prefs[Keys.ENABLED_SECTIONS])
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: QuickBubbleSection.DEFAULT_ENABLED

            val defaultSec = QuickBubbleSection.fromKey(prefs[Keys.DEFAULT_SECTION])
                ?: QuickBubbleSection.PINNED

            val resolvedState = QuickBubbleState.fromKey(prefs[Keys.BUBBLE_STATE])
                ?: if (prefs[Keys.ENABLED] == true) QuickBubbleState.ACTIVE else QuickBubbleState.DISABLED

            QuickBubblePreferences(
                enabled = resolvedState != QuickBubbleState.DISABLED,
                startBehavior = QuickBubbleStartBehavior.fromKey(prefs[Keys.START_BEHAVIOR]),
                defaultSection = defaultSec,
                temporarilyPaused = prefs[Keys.TEMPORARILY_PAUSED] ?: false,
                bubbleState = resolvedState,
                sectionOrder = savedOrder,
                enabledSections = savedEnabled,
                bubbleSize = QuickBubbleSize.fromKey(prefs[Keys.BUBBLE_SIZE]),
                panelSize = QuickBubblePanelSize.fromKey(prefs[Keys.PANEL_SIZE]),
                panelOpacity = (prefs[Keys.PANEL_OPACITY] ?: 0.98f).coerceIn(0.84f, 1.0f),
                animationIntensity = QuickBubbleAnimationIntensity.fromKey(prefs[Keys.ANIMATION_INTENSITY]),
                showTimestamps = prefs[Keys.SHOW_TIMESTAMPS] ?: true,
                rememberPosition = prefs[Keys.REMEMBER_POSITION] ?: true,
                dockedEdge = QuickBubbleEdge.fromKey(prefs[Keys.DOCKED_EDGE]),
                verticalFraction = (prefs[Keys.VERTICAL_FRACTION] ?: 0.68f).coerceIn(0.05f, 0.95f),
                longPressDurationMs = (prefs[Keys.LONG_PRESS_DURATION_MS] ?: 450L).coerceIn(280L, 900L),
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                autoHideAfterCopy = prefs[Keys.AUTO_HIDE_AFTER_COPY] ?: false,
                autoHideIdleSeconds = (prefs[Keys.AUTO_HIDE_IDLE_SECONDS] ?: 0).coerceIn(0, 120),
                hideWhileInClipVault = prefs[Keys.HIDE_WHILE_IN_CLIPVAULT] ?: true,
            )
        }
        .distinctUntilChanged()
        .onEach { resolved ->
            mirrorToStartupSnapshot(resolved)
        }

    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit {
            it[Keys.ENABLED] = enabled
            it[Keys.BUBBLE_STATE] = if (enabled) {
                QuickBubbleState.ACTIVE.key
            } else {
                QuickBubbleState.DISABLED.key
            }
            if (enabled) {
                it[Keys.TEMPORARILY_PAUSED] = false
            }
        }
    }

    /**
     * Marks Quick Bubble as [QuickBubbleState.TEMPORARILY_DISMISSED] after dragging into the X target.
     * Preserves all saved position coordinates, appearance, sections, and clipboard data.
     */
    suspend fun setTemporarilyDismissed() {
        dataStore.edit { prefs ->
            val current = QuickBubbleState.fromKey(prefs[Keys.BUBBLE_STATE])
                ?: if (prefs[Keys.ENABLED] == true) QuickBubbleState.ACTIVE else QuickBubbleState.DISABLED
            if (current == QuickBubbleState.ACTIVE) {
                prefs[Keys.BUBBLE_STATE] = QuickBubbleState.TEMPORARILY_DISMISSED.key
                prefs[Keys.ENABLED] = true
            }
        }
    }

    /**
     * Automatically resumes [QuickBubbleState.TEMPORARILY_DISMISSED] back to [QuickBubbleState.ACTIVE]
     * when the user manually opens ClipVault. Never overrides an explicit [QuickBubbleState.DISABLED].
     *
     * @return `true` if a transition from [QuickBubbleState.TEMPORARILY_DISMISSED] to [QuickBubbleState.ACTIVE] occurred.
     */
    suspend fun resumeFromTemporaryDismissal(): Boolean {
        var transitioned = false
        dataStore.edit { prefs ->
            val current = QuickBubbleState.fromKey(prefs[Keys.BUBBLE_STATE])
                ?: if (prefs[Keys.ENABLED] == true) QuickBubbleState.ACTIVE else QuickBubbleState.DISABLED
            if (current == QuickBubbleState.TEMPORARILY_DISMISSED) {
                prefs[Keys.BUBBLE_STATE] = QuickBubbleState.ACTIVE.key
                prefs[Keys.ENABLED] = true
                transitioned = true
            }
        }
        return transitioned
    }

    suspend fun setTemporarilyPaused(paused: Boolean) {
        dataStore.edit { it[Keys.TEMPORARILY_PAUSED] = paused }
    }

    suspend fun setStartBehavior(behavior: QuickBubbleStartBehavior) {
        dataStore.edit { it[Keys.START_BEHAVIOR] = behavior.key }
    }

    suspend fun setDefaultSection(section: QuickBubbleSection) {
        dataStore.edit { it[Keys.DEFAULT_SECTION] = section.key }
    }

    suspend fun setSectionOrder(order: List<QuickBubbleSection>) {
        val normalized = QuickBubbleSectionLogic.normalizeFullOrder(order)
        dataStore.edit {
            it[Keys.SECTION_ORDER] = normalized.joinToString(",") { sec -> sec.key }
        }
    }

    suspend fun setEnabledSections(enabled: Set<QuickBubbleSection>) {
        val valid = enabled.take(QuickBubbleSection.MAX_RAIL_SLOTS)
            .ifEmpty { setOf(QuickBubbleSection.PINNED) }
        dataStore.edit { prefs ->
            prefs[Keys.ENABLED_SECTIONS] = valid.joinToString(",") { sec -> sec.key }
            val currentDefault = QuickBubbleSection.fromKey(prefs[Keys.DEFAULT_SECTION]) ?: QuickBubbleSection.PINNED
            if (currentDefault !in valid) {
                val order = parseSectionList(prefs[Keys.SECTION_ORDER]) ?: QuickBubbleSection.DEFAULT_ORDER
                val firstActive = order.firstOrNull { it in valid } ?: valid.first()
                prefs[Keys.DEFAULT_SECTION] = firstActive.key
            }
        }
    }

    suspend fun restoreDefaultSections() {
        dataStore.edit { prefs ->
            prefs[Keys.SECTION_ORDER] = QuickBubbleSection.DEFAULT_ORDER.joinToString(",") { it.key }
            prefs[Keys.ENABLED_SECTIONS] = QuickBubbleSection.DEFAULT_ENABLED.joinToString(",") { it.key }
            prefs[Keys.DEFAULT_SECTION] = QuickBubbleSection.PINNED.key
        }
    }

    suspend fun setBubbleSize(size: QuickBubbleSize) {
        dataStore.edit { it[Keys.BUBBLE_SIZE] = size.key }
    }

    suspend fun setPanelSize(size: QuickBubblePanelSize) {
        dataStore.edit { it[Keys.PANEL_SIZE] = size.key }
    }

    suspend fun setPanelOpacity(opacity: Float) {
        dataStore.edit { it[Keys.PANEL_OPACITY] = opacity.coerceIn(0.84f, 1.0f) }
    }

    suspend fun setAnimationIntensity(intensity: QuickBubbleAnimationIntensity) {
        dataStore.edit { it[Keys.ANIMATION_INTENSITY] = intensity.key }
    }

    suspend fun setShowTimestamps(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_TIMESTAMPS] = show }
    }

    suspend fun setRememberPosition(remember: Boolean) {
        dataStore.edit { it[Keys.REMEMBER_POSITION] = remember }
    }

    suspend fun savePosition(edge: QuickBubbleEdge, verticalFraction: Float) {
        dataStore.edit {
            it[Keys.DOCKED_EDGE] = edge.key
            it[Keys.VERTICAL_FRACTION] = verticalFraction.coerceIn(0.05f, 0.95f)
        }
    }

    suspend fun resetPosition() {
        dataStore.edit {
            it[Keys.DOCKED_EDGE] = QuickBubbleEdge.RIGHT.key
            it[Keys.VERTICAL_FRACTION] = 0.68f
        }
    }

    suspend fun setLongPressDurationMs(durationMs: Long) {
        dataStore.edit { it[Keys.LONG_PRESS_DURATION_MS] = durationMs.coerceIn(280L, 900L) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAutoHideAfterCopy(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_HIDE_AFTER_COPY] = enabled }
    }

    suspend fun setAutoHideIdleSeconds(seconds: Int) {
        dataStore.edit { it[Keys.AUTO_HIDE_IDLE_SECONDS] = seconds.coerceIn(0, 120) }
    }

    suspend fun setHideWhileInClipVault(hide: Boolean) {
        dataStore.edit { it[Keys.HIDE_WHILE_IN_CLIPVAULT] = hide }
    }

    private fun parseSectionList(csv: String?): List<QuickBubbleSection>? {
        if (csv.isNullOrBlank()) return null
        val parsed = csv.split(",")
            .mapNotNull { token -> QuickBubbleSection.fromKey(token.trim()) }
        return parsed.takeIf { it.isNotEmpty() }
    }
}
