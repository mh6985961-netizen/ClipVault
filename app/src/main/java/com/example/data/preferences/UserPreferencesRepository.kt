package com.example.data.preferences

import android.content.Context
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
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AutoDeletePolicy
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.DuplicatePolicy
import com.example.domain.model.SensitivePolicy
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ClipCardDensity
import com.example.ui.theme.ColorSource
import com.example.ui.theme.SeedPaletteEngine
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.VaultSurfaceStyle
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

val Context.clipVaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clipvault_preferences",
)

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
    private val startupSnapshotPrefs: SharedPreferences? = null,
) {
    companion object {
        const val STARTUP_SNAPSHOT_PREFS_NAME = "clipvault_startup_snapshot"
        private const val SNAPSHOT_INITIALIZED = "snapshot_initialized"
        private const val SNAPSHOT_HAS_CUSTOM_SEED_HUE = "has_custom_seed_hue"
    }

    @Volatile
    private var lastMirroredSnapshot: UserPreferences? = null

    private object Keys {
        val AUTO_CAPTURE = booleanPreferencesKey("auto_capture_enabled")
        val DUPLICATE_POLICY = stringPreferencesKey("duplicate_policy")
        val MAX_HISTORY_ITEMS = intPreferencesKey("max_history_items")
        val DEFAULT_SORT_ORDER = stringPreferencesKey("default_sort_order")
        val DEFAULT_COLLECTION_ID = longPreferencesKey("default_collection_id")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_SOURCE = stringPreferencesKey("color_source")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val CUSTOM_SEED_HUE = floatPreferencesKey("custom_seed_hue")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val ADAPTIVE_ICON_SYNC = booleanPreferencesKey("adaptive_icon_sync_enabled")
        val LAST_SYNCED_ICON_VARIANT = stringPreferencesKey("last_synced_icon_variant")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion_enabled")
        val SURFACE_STYLE = stringPreferencesKey("vault_surface_style")
        val CARD_DENSITY = stringPreferencesKey("clip_card_density")

        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val SENSITIVE_POLICY = stringPreferencesKey("sensitive_policy")
        val AUTO_DELETE_POLICY = stringPreferencesKey("auto_delete_policy")
        val MASK_SENSITIVE = booleanPreferencesKey("mask_sensitive_previews")

        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    }

    /**
     * Returns whether a synchronous startup snapshot has already been persisted from a previous run.
     */
    fun hasStartupSnapshot(): Boolean =
        startupSnapshotPrefs?.getBoolean(SNAPSHOT_INITIALIZED, false) == true

    /**
     * Reads the last committed [UserPreferences] synchronously from [startupSnapshotPrefs] in <0.2ms
     * so Frame 0 can resolve the exact theme, palette, onboarding state, and app-lock gate before
     * asynchronous DataStore I/O completes.
     */
    fun readInitialPreferences(): UserPreferences {
        val snap = startupSnapshotPrefs ?: return UserPreferences()
        if (!snap.getBoolean(SNAPSHOT_INITIALIZED, false)) {
            return UserPreferences()
        }
        val colorSourceKey = snap.getString(Keys.COLOR_SOURCE.name, null)
        val resolvedColorSource = ColorSource.fromKey(colorSourceKey) ?: ColorSource.DEFAULT_THEME
        val hasCustomHue = snap.getBoolean(SNAPSHOT_HAS_CUSTOM_SEED_HUE, false)
        val customHue = if (hasCustomHue) {
            SeedPaletteEngine.normalizeHue(snap.getFloat(Keys.CUSTOM_SEED_HUE.name, 174f))
        } else {
            null
        }
        val defaultColId = snap.getLong(Keys.DEFAULT_COLLECTION_ID.name, -1L).takeIf { it > 0L }
        return UserPreferences(
            autoCaptureEnabled = snap.getBoolean(Keys.AUTO_CAPTURE.name, true),
            duplicatePolicy = DuplicatePolicy.fromKey(snap.getString(Keys.DUPLICATE_POLICY.name, null)),
            maxHistoryItems = snap.getInt(Keys.MAX_HISTORY_ITEMS.name, 500).coerceIn(50, 5000),
            defaultSortOrder = ClipSortOrder.fromKey(snap.getString(Keys.DEFAULT_SORT_ORDER.name, null)),
            defaultCollectionId = defaultColId,
            themeMode = ThemeMode.entries.firstOrNull {
                it.name == snap.getString(Keys.THEME_MODE.name, null)
            } ?: ThemeMode.SYSTEM,
            colorSource = resolvedColorSource,
            accentPalette = AccentPalette.entries.firstOrNull {
                it.key == snap.getString(Keys.ACCENT_PALETTE.name, null)
            } ?: AccentPalette.ARCHIVAL_TEAL,
            customSeedHue = customHue,
            dynamicColorEnabled = resolvedColorSource == ColorSource.WALLPAPER,
            adaptiveIconSyncEnabled = snap.getBoolean(Keys.ADAPTIVE_ICON_SYNC.name, true),
            lastSyncedIconVariantKey = snap.getString(Keys.LAST_SYNCED_ICON_VARIANT.name, null),
            reducedMotionEnabled = snap.getBoolean(Keys.REDUCED_MOTION.name, false),
            surfaceStyle = VaultSurfaceStyle.fromKey(snap.getString(Keys.SURFACE_STYLE.name, null)),
            cardDensity = ClipCardDensity.fromKey(snap.getString(Keys.CARD_DENSITY.name, null)),
            appLockEnabled = snap.getBoolean(Keys.APP_LOCK.name, false),
            sensitivePolicy = SensitivePolicy.fromKey(snap.getString(Keys.SENSITIVE_POLICY.name, null)),
            autoDeletePolicy = AutoDeletePolicy.fromKey(snap.getString(Keys.AUTO_DELETE_POLICY.name, null)),
            maskSensitivePreviews = snap.getBoolean(Keys.MASK_SENSITIVE.name, true),
            hasCompletedOnboarding = snap.getBoolean(Keys.HAS_COMPLETED_ONBOARDING.name, false),
        )
    }

    private fun mirrorToStartupSnapshot(userPrefs: UserPreferences) {
        val snap = startupSnapshotPrefs ?: return
        if (lastMirroredSnapshot == userPrefs && snap.getBoolean(SNAPSHOT_INITIALIZED, false)) {
            return
        }
        lastMirroredSnapshot = userPrefs
        snap.edit().apply {
            putBoolean(SNAPSHOT_INITIALIZED, true)
            putBoolean(Keys.AUTO_CAPTURE.name, userPrefs.autoCaptureEnabled)
            putString(Keys.DUPLICATE_POLICY.name, userPrefs.duplicatePolicy.name)
            putInt(Keys.MAX_HISTORY_ITEMS.name, userPrefs.maxHistoryItems)
            putString(Keys.DEFAULT_SORT_ORDER.name, userPrefs.defaultSortOrder.name)
            putLong(Keys.DEFAULT_COLLECTION_ID.name, userPrefs.defaultCollectionId ?: -1L)
            putString(Keys.THEME_MODE.name, userPrefs.themeMode.name)
            putString(Keys.COLOR_SOURCE.name, userPrefs.colorSource.key)
            putString(Keys.ACCENT_PALETTE.name, userPrefs.accentPalette.key)
            putBoolean(SNAPSHOT_HAS_CUSTOM_SEED_HUE, userPrefs.customSeedHue != null)
            if (userPrefs.customSeedHue != null) {
                putFloat(Keys.CUSTOM_SEED_HUE.name, userPrefs.customSeedHue)
            } else {
                remove(Keys.CUSTOM_SEED_HUE.name)
            }
            putBoolean(Keys.DYNAMIC_COLOR.name, userPrefs.dynamicColorEnabled)
            putBoolean(Keys.ADAPTIVE_ICON_SYNC.name, userPrefs.adaptiveIconSyncEnabled)
            if (userPrefs.lastSyncedIconVariantKey != null) {
                putString(Keys.LAST_SYNCED_ICON_VARIANT.name, userPrefs.lastSyncedIconVariantKey)
            } else {
                remove(Keys.LAST_SYNCED_ICON_VARIANT.name)
            }
            putBoolean(Keys.REDUCED_MOTION.name, userPrefs.reducedMotionEnabled)
            putString(Keys.SURFACE_STYLE.name, userPrefs.surfaceStyle.key)
            putString(Keys.CARD_DENSITY.name, userPrefs.cardDensity.key)
            putBoolean(Keys.APP_LOCK.name, userPrefs.appLockEnabled)
            putString(Keys.SENSITIVE_POLICY.name, userPrefs.sensitivePolicy.name)
            putString(Keys.AUTO_DELETE_POLICY.name, userPrefs.autoDeletePolicy.name)
            putBoolean(Keys.MASK_SENSITIVE.name, userPrefs.maskSensitivePreviews)
            putBoolean(Keys.HAS_COMPLETED_ONBOARDING.name, userPrefs.hasCompletedOnboarding)
            apply()
        }
    }

    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val legacyDynamic = prefs[Keys.DYNAMIC_COLOR] ?: false
            val hasExplicitCustomAccent = prefs[Keys.CUSTOM_SEED_HUE] != null ||
                (prefs[Keys.ACCENT_PALETTE] != null && prefs[Keys.ACCENT_PALETTE] != AccentPalette.ARCHIVAL_TEAL.key)
            val resolvedColorSource = ColorSource.fromKey(prefs[Keys.COLOR_SOURCE])
                ?: when {
                    legacyDynamic -> ColorSource.WALLPAPER
                    hasExplicitCustomAccent -> ColorSource.CUSTOM_ACCENT
                    else -> ColorSource.DEFAULT_THEME
                }
            UserPreferences(
                autoCaptureEnabled = prefs[Keys.AUTO_CAPTURE] ?: true,
                duplicatePolicy = DuplicatePolicy.fromKey(prefs[Keys.DUPLICATE_POLICY]),
                maxHistoryItems = (prefs[Keys.MAX_HISTORY_ITEMS] ?: 500).coerceIn(50, 5000),
                defaultSortOrder = ClipSortOrder.fromKey(prefs[Keys.DEFAULT_SORT_ORDER]),
                defaultCollectionId = prefs[Keys.DEFAULT_COLLECTION_ID]?.takeIf { it > 0L },
                themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                    ?: ThemeMode.SYSTEM,
                colorSource = resolvedColorSource,
                accentPalette = AccentPalette.entries.firstOrNull { it.key == prefs[Keys.ACCENT_PALETTE] }
                    ?: AccentPalette.ARCHIVAL_TEAL,
                customSeedHue = prefs[Keys.CUSTOM_SEED_HUE]?.let { SeedPaletteEngine.normalizeHue(it) },
                dynamicColorEnabled = resolvedColorSource == ColorSource.WALLPAPER,
                adaptiveIconSyncEnabled = prefs[Keys.ADAPTIVE_ICON_SYNC] ?: true,
                lastSyncedIconVariantKey = prefs[Keys.LAST_SYNCED_ICON_VARIANT],
                reducedMotionEnabled = prefs[Keys.REDUCED_MOTION] ?: false,
                surfaceStyle = VaultSurfaceStyle.fromKey(prefs[Keys.SURFACE_STYLE]),
                cardDensity = ClipCardDensity.fromKey(prefs[Keys.CARD_DENSITY]),
                appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
                sensitivePolicy = SensitivePolicy.fromKey(prefs[Keys.SENSITIVE_POLICY]),
                autoDeletePolicy = AutoDeletePolicy.fromKey(prefs[Keys.AUTO_DELETE_POLICY]),
                maskSensitivePreviews = prefs[Keys.MASK_SENSITIVE] ?: true,
                hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            )
        }
        .distinctUntilChanged()
        .onEach { resolved ->
            mirrorToStartupSnapshot(resolved)
        }

    suspend fun setAutoCaptureEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_CAPTURE] = enabled }
    }

    suspend fun setDuplicatePolicy(policy: DuplicatePolicy) {
        dataStore.edit { it[Keys.DUPLICATE_POLICY] = policy.name }
    }

    suspend fun setMaxHistoryItems(limit: Int) {
        dataStore.edit { it[Keys.MAX_HISTORY_ITEMS] = limit.coerceIn(50, 5000) }
    }

    suspend fun setDefaultSortOrder(sortOrder: ClipSortOrder) {
        dataStore.edit { it[Keys.DEFAULT_SORT_ORDER] = sortOrder.name }
    }

    suspend fun setDefaultCollectionId(collectionId: Long?) {
        dataStore.edit { prefs ->
            if (collectionId == null || collectionId <= 0L) {
                prefs.remove(Keys.DEFAULT_COLLECTION_ID)
            } else {
                prefs[Keys.DEFAULT_COLLECTION_ID] = collectionId
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    /**
     * Switches active color source NON-DESTRUCTIVELY:
     * preserves the user's saved [Keys.ACCENT_PALETTE] and [Keys.CUSTOM_SEED_HUE]
     * so returning to [ColorSource.CUSTOM_ACCENT] restores their exact manual selection.
     */
    suspend fun setColorSource(source: ColorSource) {
        dataStore.edit { prefs ->
            prefs[Keys.COLOR_SOURCE] = source.key
            prefs[Keys.DYNAMIC_COLOR] = source == ColorSource.WALLPAPER
        }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        dataStore.edit { prefs ->
            prefs[Keys.ACCENT_PALETTE] = palette.key
            prefs.remove(Keys.CUSTOM_SEED_HUE)
            prefs[Keys.COLOR_SOURCE] = ColorSource.CUSTOM_ACCENT.key
            prefs[Keys.DYNAMIC_COLOR] = false
        }
    }

    suspend fun setCustomSeedHue(hue: Float?) {
        dataStore.edit { prefs ->
            if (hue == null) {
                prefs.remove(Keys.CUSTOM_SEED_HUE)
            } else {
                prefs[Keys.CUSTOM_SEED_HUE] = SeedPaletteEngine.normalizeHue(hue)
                prefs[Keys.COLOR_SOURCE] = ColorSource.CUSTOM_ACCENT.key
                prefs[Keys.DYNAMIC_COLOR] = false
            }
        }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            val currentSource = ColorSource.fromKey(prefs[Keys.COLOR_SOURCE])
                ?: if (prefs[Keys.DYNAMIC_COLOR] == true) ColorSource.WALLPAPER else ColorSource.CUSTOM_ACCENT
            val nextSource = when {
                enabled -> ColorSource.WALLPAPER
                currentSource == ColorSource.WALLPAPER -> ColorSource.CUSTOM_ACCENT
                else -> currentSource
            }
            prefs[Keys.COLOR_SOURCE] = nextSource.key
            prefs[Keys.DYNAMIC_COLOR] = nextSource == ColorSource.WALLPAPER
        }
    }

    suspend fun setAdaptiveIconSyncEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.ADAPTIVE_ICON_SYNC] = enabled }
    }

    suspend fun setLastSyncedIconVariantKey(variantKey: String?) {
        dataStore.edit { prefs ->
            if (variantKey == null) {
                prefs.remove(Keys.LAST_SYNCED_ICON_VARIANT)
            } else {
                prefs[Keys.LAST_SYNCED_ICON_VARIANT] = variantKey
            }
        }
    }

    suspend fun setReducedMotionEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setSurfaceStyle(style: VaultSurfaceStyle) {
        dataStore.edit { it[Keys.SURFACE_STYLE] = style.key }
    }

    suspend fun setCardDensity(density: ClipCardDensity) {
        dataStore.edit { it[Keys.CARD_DENSITY] = density.key }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.APP_LOCK] = enabled }
    }

    suspend fun setSensitivePolicy(policy: SensitivePolicy) {
        dataStore.edit { it[Keys.SENSITIVE_POLICY] = policy.name }
    }

    suspend fun setAutoDeletePolicy(policy: AutoDeletePolicy) {
        dataStore.edit { it[Keys.AUTO_DELETE_POLICY] = policy.name }
    }

    suspend fun setMaskSensitivePreviews(mask: Boolean) {
        dataStore.edit { it[Keys.MASK_SENSITIVE] = mask }
    }

    suspend fun setHasCompletedOnboarding(completed: Boolean) {
        dataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }
}
