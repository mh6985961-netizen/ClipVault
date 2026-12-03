package com.example.ui.state

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.branding.AndroidLauncherIconController
import com.example.data.clipboard.ClipboardCaptureEngine
import com.example.data.clipboard.ClipboardCaptureOutcome
import com.example.data.preferences.PowerToolsRepository
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.ClipRepository
import com.example.data.repository.SaveClipResult
import com.example.di.AppContainer
import com.example.domain.branding.DynamicIconInput
import com.example.domain.clipboard.ContentClassifier
import com.example.domain.clipboard.SensitiveContentDetector
import com.example.domain.model.ClipDateFilter
import com.example.domain.model.ClipItem
import com.example.domain.model.ClipSortOrder
import com.example.domain.model.ClipType
import com.example.domain.model.DuplicatePolicy
import com.example.domain.model.PendingSensitiveClip
import com.example.domain.model.QuickFilter
import com.example.domain.tools.AutoRoutingEngine
import com.example.domain.tools.RevisionAndTagEngine
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private data class VaultDataSlice(
    val clips: List<ClipItem>,
    val pinnedClips: List<ClipItem>,
    val favoriteClips: List<ClipItem>,
    val collections: List<com.example.domain.model.ClipCollection>,
    val storageStats: com.example.domain.model.VaultStorageStats,
)

private data class PowerToolsSlice(
    val templates: List<com.example.domain.tools.SnippetTemplate>,
    val routingRules: List<com.example.domain.tools.AutoRoutingRule>,
    val smartTags: List<com.example.domain.tools.SmartTag>,
    val smartTagsById: Map<String, com.example.domain.tools.SmartTag>,
    val clipTagMap: Map<Long, List<String>>,
    val clipRevisionsMap: Map<Long, List<com.example.domain.tools.ClipRevisionSnapshot>>,
)

private data class FilterAndPrefsSlice(
    val criteria: QueryCriteria,
    val rawSearchQuery: String,
    val preferences: UserPreferences,
)

private data class QueryCriteria(
    val searchQuery: String,
    val quickFilter: QuickFilter,
    val dateFilter: ClipDateFilter,
    val sortOrder: ClipSortOrder,
    val collectionId: Long?,
    val tagId: String?,
)

private data class TransientState(
    val selectedIds: Set<Long>,
    val pendingSensitive: PendingSensitiveClip?,
    val pendingShared: PendingSharedCapture?,
    val isLocked: Boolean,
    val isMonitoring: Boolean,
    val isInitialized: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class ClipVaultViewModel(
    private val repository: ClipRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val powerToolsRepository: PowerToolsRepository,
    private val clipboardEngine: ClipboardCaptureEngine,
    private val classifier: ContentClassifier,
    private val sensitiveDetector: SensitiveContentDetector,
    private val autoRoutingEngine: AutoRoutingEngine = AutoRoutingEngine(),
    private val revisionAndTagEngine: RevisionAndTagEngine = RevisionAndTagEngine(),
    private val launcherIconController: AndroidLauncherIconController? = null,
) : ViewModel() {

    private val initialPreferencesSnapshot: UserPreferences =
        preferencesRepository.readInitialPreferences()

    private val searchQueryFlow = MutableStateFlow("")
    private val quickFilterFlow = MutableStateFlow(QuickFilter.ALL)
    private val dateFilterFlow = MutableStateFlow(ClipDateFilter.ALL_TIME)
    private val sortOrderOverrideFlow = MutableStateFlow<ClipSortOrder?>(null)
    private val activeCollectionFilterFlow = MutableStateFlow<Long?>(null)
    private val activeTagFilterFlow = MutableStateFlow<String?>(null)

    private val selectedClipIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val pendingSensitiveFlow = MutableStateFlow<PendingSensitiveClip?>(null)
    private val pendingSharedCaptureFlow = MutableStateFlow<PendingSharedCapture?>(null)
    private val isLockedFlow = MutableStateFlow(initialPreferencesSnapshot.appLockEnabled)
    private val isMonitoringFlow = MutableStateFlow(false)
    private val isInitializedFlow = MutableStateFlow(false)

    private val captureMutex = Mutex()
    private val manualSaveInFlight = AtomicBoolean(false)
    private val imageImportInFlight = AtomicBoolean(false)

    private val _effects = Channel<ClipVaultEffect>(Channel.BUFFERED)
    val effects: Flow<ClipVaultEffect> = _effects.receiveAsFlow()

    private val preferencesFlow: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = initialPreferencesSnapshot,
        )

    private val debouncedSearchQueryFlow: Flow<String> = searchQueryFlow
        .debounce { query -> if (query.isBlank()) 0L else 160L }
        .map { it.trim() }
        .distinctUntilChanged()

    private val defaultSortOrderFlow: Flow<ClipSortOrder> = preferencesFlow
        .map { it.defaultSortOrder }
        .distinctUntilChanged()

    private val effectiveSortOrderFlow: Flow<ClipSortOrder> = combine(
        sortOrderOverrideFlow,
        defaultSortOrderFlow,
    ) { override, defaultSort ->
        override ?: defaultSort
    }.distinctUntilChanged()

    private val criteriaFlow: Flow<QueryCriteria> = combine(
        combine(
            debouncedSearchQueryFlow,
            quickFilterFlow,
            dateFilterFlow,
            effectiveSortOrderFlow,
        ) { query, quick, date, sortOrder ->
            QueryCriteria(
                searchQuery = query,
                quickFilter = quick,
                dateFilter = date,
                sortOrder = sortOrder,
                collectionId = null,
                tagId = null,
            )
        },
        activeCollectionFilterFlow,
        activeTagFilterFlow,
    ) { criteria, collectionId, tagId ->
        criteria.copy(collectionId = collectionId, tagId = tagId)
    }.distinctUntilChanged()

    private val filteredClipsFlow: Flow<List<ClipItem>> = criteriaFlow.flatMapLatest { criteria ->
        val dbClipsFlow = repository.observeClips(
            query = criteria.searchQuery,
            quickFilter = criteria.quickFilter,
            collectionId = criteria.collectionId,
            dateFilter = criteria.dateFilter,
            sortOrder = criteria.sortOrder,
        )
        val tagFilter = criteria.tagId
        if (tagFilter.isNullOrBlank()) {
            dbClipsFlow
        } else {
            combine(dbClipsFlow, powerToolsRepository.clipTagMap) { dbClips, tagMap ->
                dbClips.filter { clip -> tagFilter in tagMap[clip.id].orEmpty() }
            }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
        }
    }

    private val transientStateFlow: Flow<TransientState> = combine(
        combine(
            selectedClipIdsFlow,
            pendingSensitiveFlow,
            pendingSharedCaptureFlow,
            isLockedFlow,
            isMonitoringFlow,
        ) { selected, pending, shared, locked, monitoring ->
            TransientState(
                selectedIds = selected,
                pendingSensitive = pending,
                pendingShared = shared,
                isLocked = locked,
                isMonitoring = monitoring,
                isInitialized = false,
            )
        },
        isInitializedFlow,
    ) { transient, initialized ->
        transient.copy(isInitialized = initialized)
    }.distinctUntilChanged()

    private val vaultDataFlow: Flow<VaultDataSlice> = combine(
        filteredClipsFlow,
        repository.observePinnedClips(),
        repository.observeFavoriteClips(),
        repository.observeCollections(),
        repository.observeStorageStats(),
    ) { clips, pinned, favorites, collections, stats ->
        VaultDataSlice(
            clips = clips,
            pinnedClips = pinned,
            favoriteClips = favorites,
            collections = collections,
            storageStats = stats,
        )
    }.distinctUntilChanged()

    private val powerToolsFlow: Flow<PowerToolsSlice> = combine(
        powerToolsRepository.templates,
        powerToolsRepository.routingRules,
        powerToolsRepository.smartTags,
        powerToolsRepository.clipTagMap,
        powerToolsRepository.clipRevisionsMap,
    ) { templates, rules, tags, tagMap, revisionsMap ->
        PowerToolsSlice(
            templates = templates,
            routingRules = rules,
            smartTags = tags,
            smartTagsById = if (tags.isEmpty()) emptyMap() else tags.associateBy { it.id },
            clipTagMap = tagMap,
            clipRevisionsMap = revisionsMap,
        )
    }.distinctUntilChanged()

    private val filterAndPrefsFlow: Flow<FilterAndPrefsSlice> = combine(
        criteriaFlow,
        searchQueryFlow,
        preferencesFlow,
    ) { criteria, rawQuery, prefs ->
        FilterAndPrefsSlice(
            criteria = criteria,
            rawSearchQuery = rawQuery,
            preferences = prefs,
        )
    }.distinctUntilChanged()

    val uiState: StateFlow<ClipVaultUiState> = combine(
        vaultDataFlow,
        filterAndPrefsFlow,
        transientStateFlow,
        powerToolsFlow,
    ) { vault, filterPrefs, transient, tools ->
        ClipVaultUiState(
            isLoading = !transient.isInitialized,
            clips = vault.clips,
            pinnedClips = vault.pinnedClips,
            favoriteClips = vault.favoriteClips,
            collections = vault.collections,
            storageStats = vault.storageStats,
            preferences = filterPrefs.preferences,
            searchQuery = filterPrefs.rawSearchQuery,
            quickFilter = filterPrefs.criteria.quickFilter,
            dateFilter = filterPrefs.criteria.dateFilter,
            sortOrder = filterPrefs.criteria.sortOrder,
            activeCollectionFilterId = filterPrefs.criteria.collectionId,
            activeTagFilterId = filterPrefs.criteria.tagId,
            selectedClipIds = transient.selectedIds,
            pendingSensitiveClip = transient.pendingSensitive,
            pendingSharedCapture = transient.pendingShared,
            isLocked = transient.isLocked,
            isMonitoringForeground = transient.isMonitoring,
            templates = tools.templates,
            routingRules = tools.routingRules,
            smartTags = tools.smartTags,
            smartTagsById = tools.smartTagsById,
            clipTagMap = tools.clipTagMap,
            clipRevisionsMap = tools.clipRevisionsMap,
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ClipVaultUiState(
                isLoading = true,
                preferences = initialPreferencesSnapshot,
                sortOrder = initialPreferencesSnapshot.defaultSortOrder,
                isLocked = initialPreferencesSnapshot.appLockEnabled,
            ),
        )

    init {
        viewModelScope.launch {
            val prefs = withContext(Dispatchers.IO) {
                repository.ensureDefaultCollectionsInitialized()
                preferencesRepository.preferences.first()
            }
            isLockedFlow.value = prefs.appLockEnabled
            isInitializedFlow.value = true
            val cleanedIds = withContext(Dispatchers.IO) {
                repository.runAutoCleanupAndReturnDeletedIds(
                    autoDeletePolicy = prefs.autoDeletePolicy,
                    maxHistoryItems = prefs.maxHistoryItems,
                )
            }
            if (cleanedIds.isNotEmpty()) {
                powerToolsRepository.clearMetadataForClips(cleanedIds)
            }
        }
    }

    fun observeClipsForCollection(collectionId: Long): Flow<List<ClipItem>> =
        effectiveSortOrderFlow.flatMapLatest { sortOrder ->
            repository.observeClips(collectionId = collectionId, sortOrder = sortOrder)
        }

    fun startForegroundClipboardMonitoring() {
        isMonitoringFlow.value = true
        clipboardEngine.startForegroundMonitoring {
            onEvent(ClipVaultEvent.CaptureClipboard(isManual = false))
        }
    }

    fun stopForegroundClipboardMonitoring() {
        isMonitoringFlow.value = false
        clipboardEngine.stopForegroundMonitoring()
    }

    fun onWindowFocusGained() {
        if (!isLockedFlow.value && preferencesFlow.value.autoCaptureEnabled) {
            onEvent(ClipVaultEvent.CaptureClipboard(isManual = false))
        }
    }

    suspend fun exportBackupJson(): String = repository.exportVaultJson()

    fun notifyMessage(message: String) {
        emitSnackbar(message)
    }

    suspend fun importBackupJson(rawJson: String) {
        val result = repository.importVaultJson(rawJson)
        result.fold(
            onSuccess = { summary ->
                emitSnackbar(
                    "Imported ${summary.clipsImported} clips, ${summary.collectionsImported} collections (${summary.duplicatesSkipped} duplicates skipped)",
                )
            },
            onFailure = { error ->
                emitSnackbar(error.localizedMessage ?: "Could not import backup file")
            },
        )
    }

    fun onEvent(event: ClipVaultEvent) {
        when (event) {
            is ClipVaultEvent.UpdateSearchQuery -> searchQueryFlow.value = event.query
            is ClipVaultEvent.SelectQuickFilter -> quickFilterFlow.value = event.filter
            is ClipVaultEvent.SelectDateFilter -> dateFilterFlow.value = event.filter
            is ClipVaultEvent.SelectSortOrder -> sortOrderOverrideFlow.value = event.sortOrder
            is ClipVaultEvent.SelectCollectionFilter -> activeCollectionFilterFlow.value = event.collectionId
            is ClipVaultEvent.SelectTagFilter -> activeTagFilterFlow.value = event.tagId
            ClipVaultEvent.ClearAllFilters -> {
                searchQueryFlow.value = ""
                quickFilterFlow.value = QuickFilter.ALL
                dateFilterFlow.value = ClipDateFilter.ALL_TIME
                activeCollectionFilterFlow.value = null
                activeTagFilterFlow.value = null
            }

            is ClipVaultEvent.CaptureClipboard -> handleCaptureClipboard(event.isManual)
            is ClipVaultEvent.CreateManualClip -> handleCreateManualClip(event)
            is ClipVaultEvent.CreateImageClip -> handleCreateImageClip(event)
            is ClipVaultEvent.UpdateClip -> handleUpdateClip(event)
            is ClipVaultEvent.CopyClip -> handleCopyClip(event.clip)
            is ClipVaultEvent.CopyRawText -> {
                val ok = clipboardEngine.copyTextToSystemClipboard(event.label, event.text)
                emitSnackbar(if (ok) "Copied to clipboard" else "Unable to access clipboard")
            }
            is ClipVaultEvent.TogglePin -> viewModelScope.launch {
                val nextPinned = !event.clip.isPinned
                repository.togglePin(event.clip.id, nextPinned)
                emitSnackbar(if (nextPinned) "Clip pinned to top" else "Clip unpinned")
            }
            is ClipVaultEvent.ToggleFavorite -> viewModelScope.launch {
                val nextFav = !event.clip.isFavorite
                repository.toggleFavorite(event.clip.id, nextFav)
                emitSnackbar(if (nextFav) "Added to Favorites" else "Removed from Favorites")
            }
            is ClipVaultEvent.DeleteClip -> viewModelScope.launch {
                repository.deleteClip(event.clipId)
                powerToolsRepository.clearMetadataForClips(listOf(event.clipId))
                selectedClipIdsFlow.update { it - event.clipId }
                emitSnackbar("Clip deleted")
            }
            is ClipVaultEvent.ShareClip -> viewModelScope.launch {
                _effects.send(
                    ClipVaultEffect.ShareContent(
                        title = event.clip.title.ifBlank { "Shared from ClipVault" },
                        text = event.clip.content,
                    ),
                )
            }
            is ClipVaultEvent.SendClipToTools -> viewModelScope.launch {
                _effects.send(ClipVaultEffect.OpenInTools(event.clip.content))
            }
            is ClipVaultEvent.MoveClipToCollection -> viewModelScope.launch {
                repository.moveClipsToCollection(listOf(event.clipId), event.collectionId)
                emitSnackbar("Clip moved")
            }

            is ClipVaultEvent.ToggleClipSelection -> {
                selectedClipIdsFlow.update { current ->
                    if (event.clipId in current) current - event.clipId else current + event.clipId
                }
            }
            ClipVaultEvent.SelectAllVisible -> {
                selectedClipIdsFlow.value = uiState.value.clips.map { it.id }.toSet()
            }
            ClipVaultEvent.ClearSelection -> {
                selectedClipIdsFlow.value = emptySet()
            }
            ClipVaultEvent.DeleteSelectedClips -> viewModelScope.launch {
                val ids = selectedClipIdsFlow.value
                if (ids.isNotEmpty()) {
                    repository.deleteClips(ids)
                    powerToolsRepository.clearMetadataForClips(ids)
                    selectedClipIdsFlow.value = emptySet()
                    emitSnackbar("Deleted ${ids.size} clips")
                }
            }
            is ClipVaultEvent.MoveSelectedToCollection -> viewModelScope.launch {
                val ids = selectedClipIdsFlow.value
                if (ids.isNotEmpty()) {
                    repository.moveClipsToCollection(ids, event.collectionId)
                    selectedClipIdsFlow.value = emptySet()
                    emitSnackbar("Moved ${ids.size} clips")
                }
            }

            ClipVaultEvent.ConfirmPendingSensitive -> handleConfirmPendingSensitive()
            ClipVaultEvent.DismissPendingSensitive -> {
                pendingSensitiveFlow.value = null
                emitSnackbar("Sensitive clipboard item discarded")
            }

            is ClipVaultEvent.CreateCollection -> viewModelScope.launch {
                try {
                    repository.createCollection(event.name, event.iconKey, event.colorArgb)
                    emitSnackbar("Created collection \"${event.name.trim()}\"")
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    emitSnackbar(e.localizedMessage ?: "Could not create collection")
                }
            }
            is ClipVaultEvent.UpdateCollection -> viewModelScope.launch {
                val updated = repository.updateCollection(event.id, event.name, event.iconKey, event.colorArgb)
                if (updated) emitSnackbar("Collection updated")
            }
            is ClipVaultEvent.DeleteCollection -> viewModelScope.launch {
                repository.deleteCollection(event.id)
                if (activeCollectionFilterFlow.value == event.id) {
                    activeCollectionFilterFlow.value = null
                }
                if (preferencesFlow.value.defaultCollectionId == event.id) {
                    preferencesRepository.setDefaultCollectionId(null)
                }
                powerToolsRepository.clearCollectionFromRules(event.id)
                emitSnackbar("Collection deleted")
            }

            is ClipVaultEvent.SetAutoCapture -> viewModelScope.launch {
                preferencesRepository.setAutoCaptureEnabled(event.enabled)
            }
            is ClipVaultEvent.SetDuplicatePolicy -> viewModelScope.launch {
                preferencesRepository.setDuplicatePolicy(event.policy)
            }
            is ClipVaultEvent.SetMaxHistoryItems -> viewModelScope.launch {
                preferencesRepository.setMaxHistoryItems(event.limit)
                val deletedIds = repository.runAutoCleanupAndReturnDeletedIds(
                    autoDeletePolicy = preferencesFlow.value.autoDeletePolicy,
                    maxHistoryItems = event.limit,
                )
                if (deletedIds.isNotEmpty()) {
                    powerToolsRepository.clearMetadataForClips(deletedIds)
                }
            }
            is ClipVaultEvent.SetDefaultSortOrder -> viewModelScope.launch {
                preferencesRepository.setDefaultSortOrder(event.sortOrder)
                sortOrderOverrideFlow.value = null
            }
            is ClipVaultEvent.SetDefaultCollection -> viewModelScope.launch {
                preferencesRepository.setDefaultCollectionId(event.collectionId)
            }
            is ClipVaultEvent.SetThemeMode -> viewModelScope.launch {
                preferencesRepository.setThemeMode(event.mode)
            }
            is ClipVaultEvent.SetColorSource -> viewModelScope.launch {
                preferencesRepository.setColorSource(event.source)
            }
            is ClipVaultEvent.SetAccentPalette -> viewModelScope.launch {
                preferencesRepository.setAccentPalette(event.palette)
            }
            is ClipVaultEvent.SetCustomSeedHue -> viewModelScope.launch {
                preferencesRepository.setCustomSeedHue(event.hue)
            }
            is ClipVaultEvent.SetDynamicColor -> viewModelScope.launch {
                preferencesRepository.setDynamicColorEnabled(event.enabled)
            }
            is ClipVaultEvent.SetAdaptiveIconSync -> viewModelScope.launch {
                preferencesRepository.setAdaptiveIconSyncEnabled(event.enabled)
            }
            is ClipVaultEvent.SyncLauncherIcon -> viewModelScope.launch {
                val controller = launcherIconController ?: return@launch
                val prefs = preferencesFlow.value
                withContext(Dispatchers.IO + NonCancellable) {
                    val result = controller.sync(
                        DynamicIconInput(
                            themeMode = prefs.themeMode,
                            isSystemDark = event.isSystemDark,
                            colorSource = prefs.colorSource,
                            accentPalette = prefs.accentPalette,
                            customSeedHue = prefs.customSeedHue,
                            adaptiveIconSyncEnabled = prefs.adaptiveIconSyncEnabled,
                            sdkInt = Build.VERSION.SDK_INT,
                        ),
                    )
                    if (prefs.lastSyncedIconVariantKey != result.activeVariant.key) {
                        preferencesRepository.setLastSyncedIconVariantKey(result.activeVariant.key)
                    }
                }
            }
            is ClipVaultEvent.SetReducedMotion -> viewModelScope.launch {
                preferencesRepository.setReducedMotionEnabled(event.enabled)
            }
            is ClipVaultEvent.SetSurfaceStyle -> viewModelScope.launch {
                preferencesRepository.setSurfaceStyle(event.style)
            }
            is ClipVaultEvent.SetCardDensity -> viewModelScope.launch {
                preferencesRepository.setCardDensity(event.density)
            }
            is ClipVaultEvent.SetAppLockEnabled -> viewModelScope.launch {
                preferencesRepository.setAppLockEnabled(event.enabled)
                if (!event.enabled) isLockedFlow.value = false
            }
            is ClipVaultEvent.SetSensitivePolicy -> viewModelScope.launch {
                preferencesRepository.setSensitivePolicy(event.policy)
            }
            is ClipVaultEvent.SetAutoDeletePolicy -> viewModelScope.launch {
                preferencesRepository.setAutoDeletePolicy(event.policy)
                val deletedIds = repository.runAutoCleanupAndReturnDeletedIds(
                    autoDeletePolicy = event.policy,
                    maxHistoryItems = preferencesFlow.value.maxHistoryItems,
                )
                if (deletedIds.isNotEmpty()) {
                    powerToolsRepository.clearMetadataForClips(deletedIds)
                    emitSnackbar("Cleaned up ${deletedIds.size} expired clips")
                }
            }
            is ClipVaultEvent.SetMaskSensitivePreviews -> viewModelScope.launch {
                preferencesRepository.setMaskSensitivePreviews(event.mask)
            }
            ClipVaultEvent.CompleteOnboarding -> viewModelScope.launch {
                preferencesRepository.setHasCompletedOnboarding(true)
            }
            ClipVaultEvent.ReplayOnboarding -> viewModelScope.launch {
                preferencesRepository.setHasCompletedOnboarding(false)
            }

            is ClipVaultEvent.ClearHistory -> viewModelScope.launch {
                val deletedIds = repository.clearHistoryAndReturnDeletedIds(includePinned = event.includePinned)
                if (deletedIds.isNotEmpty()) {
                    powerToolsRepository.clearMetadataForClips(deletedIds)
                }
                selectedClipIdsFlow.value = emptySet()
                emitSnackbar(
                    if (deletedIds.isNotEmpty()) "Cleared ${deletedIds.size} clips" else "Clipboard history is already empty",
                )
            }
            ClipVaultEvent.UnlockVault -> {
                isLockedFlow.value = false
            }
            ClipVaultEvent.LockVaultIfEnabled -> {
                if (preferencesFlow.value.appLockEnabled) {
                    isLockedFlow.value = true
                }
            }

            is ClipVaultEvent.UpsertTemplate -> viewModelScope.launch {
                powerToolsRepository.upsertTemplate(
                    id = event.id,
                    title = event.title,
                    category = event.category,
                    body = event.body,
                )
                emitSnackbar(if (event.id == null) "Template created" else "Template updated")
            }
            is ClipVaultEvent.UseTemplate -> viewModelScope.launch {
                val ok = clipboardEngine.copyTextToSystemClipboard(event.title, event.renderedText)
                powerToolsRepository.recordTemplateUsage(event.templateId)
                if (event.saveToVault) {
                    val (detected, sensitive, autoTitle) = withContext(Dispatchers.Default) {
                        val cls = classifier.classify(event.renderedText)
                        val sens = sensitiveDetector.assess(event.renderedText)
                        val title = event.title.ifBlank { classifier.suggestAutoTitle(event.renderedText, cls) }
                        Triple(cls, sens, title)
                    }
                    val saveResult = repository.saveClip(
                        content = event.renderedText,
                        type = detected,
                        title = autoTitle,
                        collectionId = preferencesFlow.value.defaultCollectionId,
                        isSensitive = sensitive.isSensitive,
                        sensitiveReason = sensitive.reason,
                        duplicatePolicy = DuplicatePolicy.KEEP_BOTH,
                        maxHistoryItems = preferencesFlow.value.maxHistoryItems,
                    )
                    if (saveResult is SaveClipResult.Inserted && saveResult.trimmedClipIds.isNotEmpty()) {
                        powerToolsRepository.clearMetadataForClips(saveResult.trimmedClipIds)
                    }
                    emitSnackbar(if (ok) "Copied & saved template clip" else "Saved template clip")
                } else {
                    emitSnackbar(if (ok) "Template copied to clipboard" else "Unable to write to clipboard")
                }
            }
            is ClipVaultEvent.DeleteTemplate -> viewModelScope.launch {
                powerToolsRepository.deleteTemplate(event.id)
                emitSnackbar("Template deleted")
            }

            is ClipVaultEvent.UpsertRoutingRule -> viewModelScope.launch {
                powerToolsRepository.upsertRoutingRule(
                    id = event.id,
                    name = event.name,
                    matchKindKey = event.matchKindKey,
                    pattern = event.pattern,
                    targetCollectionId = event.targetCollectionId,
                    autoPin = event.autoPin,
                    autoFavorite = event.autoFavorite,
                    enabled = event.enabled,
                )
                emitSnackbar(if (event.id == null) "Auto-routing rule saved" else "Auto-routing rule updated")
            }
            is ClipVaultEvent.ToggleRoutingRule -> viewModelScope.launch {
                powerToolsRepository.toggleRoutingRule(event.id, event.enabled)
            }
            is ClipVaultEvent.DeleteRoutingRule -> viewModelScope.launch {
                powerToolsRepository.deleteRoutingRule(event.id)
                emitSnackbar("Auto-routing rule deleted")
            }

            // Part 10: System Share Target, Revision History & Smart Tags
            is ClipVaultEvent.ReceiveExternalShare -> handleReceiveExternalShare(event.subject, event.sharedText)
            is ClipVaultEvent.ConfirmSharedCapture -> handleConfirmSharedCapture(event)
            ClipVaultEvent.DismissSharedCapture -> {
                pendingSharedCaptureFlow.value = null
            }

            is ClipVaultEvent.UpsertSmartTag -> viewModelScope.launch {
                val tag = powerToolsRepository.upsertSmartTag(event.id, event.name, event.colorArgb)
                if (tag != null) {
                    emitSnackbar(if (event.id == null) "Created tag #${tag.name}" else "Updated tag #${tag.name}")
                }
            }
            is ClipVaultEvent.DeleteSmartTag -> viewModelScope.launch {
                if (activeTagFilterFlow.value == event.tagId) {
                    activeTagFilterFlow.value = null
                }
                powerToolsRepository.deleteSmartTag(event.tagId)
                emitSnackbar("Tag deleted")
            }
            is ClipVaultEvent.ToggleTagOnClip -> viewModelScope.launch {
                powerToolsRepository.toggleTagOnClip(event.clipId, event.tagId)
            }
            is ClipVaultEvent.SetClipTags -> viewModelScope.launch {
                powerToolsRepository.setClipTags(event.clipId, event.tagIds)
            }

            is ClipVaultEvent.RestoreClipRevision -> handleRestoreClipRevision(event)
            is ClipVaultEvent.DeleteClipRevision -> viewModelScope.launch {
                powerToolsRepository.deleteRevisionSnapshot(event.revisionId)
                emitSnackbar("Revision snapshot removed")
            }
        }
    }

    private fun handleReceiveExternalShare(subject: String?, sharedText: String) {
        val cleaned = sharedText.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            val rules = powerToolsRepository.getRoutingRulesSnapshot()
            val availableTags = powerToolsRepository.smartTags.first()
            val prepared = withContext(Dispatchers.Default) {
                val detected = classifier.classify(cleaned)
                val matchOutcome = autoRoutingEngine.evaluate(cleaned, detected, rules)
                val suggestedTags = revisionAndTagEngine.suggestTagsForContent(cleaned, detected, availableTags)
                val autoTitle = subject?.trim()?.takeIf { it.isNotEmpty() }
                    ?: classifier.suggestAutoTitle(cleaned, detected)
                PendingSharedCapture(
                    title = autoTitle,
                    content = cleaned,
                    detectedType = detected,
                    suggestedCollectionId = matchOutcome?.targetCollectionId ?: preferencesFlow.value.defaultCollectionId,
                    matchedRuleName = matchOutcome?.matchedRule?.name,
                    suggestedTagIds = suggestedTags.map { it.id },
                    autoPin = matchOutcome?.autoPin ?: false,
                    autoFavorite = matchOutcome?.autoFavorite ?: false,
                )
            }
            pendingSharedCaptureFlow.value = prepared
        }
    }

    private fun handleConfirmSharedCapture(event: ClipVaultEvent.ConfirmSharedCapture) {
        pendingSharedCaptureFlow.value = null
        viewModelScope.launch {
            if (event.content.isBlank()) return@launch
            val (sensitive, resolvedTitle) = withContext(Dispatchers.Default) {
                sensitiveDetector.assess(event.content) to
                    event.title.ifBlank { classifier.suggestAutoTitle(event.content, event.type) }
            }
            val result = repository.saveClip(
                content = event.content,
                type = event.type,
                title = resolvedTitle,
                collectionId = event.collectionId,
                isPinned = event.isPinned,
                isFavorite = event.isFavorite,
                isSensitive = sensitive.isSensitive,
                sensitiveReason = sensitive.reason,
                duplicatePolicy = DuplicatePolicy.KEEP_BOTH,
                maxHistoryItems = preferencesFlow.value.maxHistoryItems,
            )
            if (result is SaveClipResult.Inserted) {
                if (event.tagIds.isNotEmpty()) {
                    powerToolsRepository.setClipTags(result.clipId, event.tagIds)
                }
                if (result.trimmedClipIds.isNotEmpty()) {
                    powerToolsRepository.clearMetadataForClips(result.trimmedClipIds)
                }
            }
            if (event.copyToClipboard) {
                clipboardEngine.copyTextToSystemClipboard(
                    label = resolvedTitle.ifBlank { "ClipVault" },
                    text = event.content,
                    isSensitive = sensitive.isSensitive,
                )
            }
            emitSnackbar(
                if (event.copyToClipboard) "Saved & copied shared clip" else "Shared clip saved to vault",
            )
        }
    }

    private suspend fun resolveClipById(clipId: Long): ClipItem? {
        val current = uiState.value
        return current.clips.firstOrNull { it.id == clipId }
            ?: current.pinnedClips.firstOrNull { it.id == clipId }
            ?: current.favoriteClips.firstOrNull { it.id == clipId }
            ?: repository.getClipById(clipId)
    }

    private fun handleRestoreClipRevision(event: ClipVaultEvent.RestoreClipRevision) {
        viewModelScope.launch {
            val currentClip = resolveClipById(event.clipId) ?: return@launch
            val (summary, sensitive) = withContext(Dispatchers.Default) {
                revisionAndTagEngine.buildChangeSummary(currentClip.content, event.revision.content) to
                    sensitiveDetector.assess(event.revision.content)
            }
            powerToolsRepository.recordClipRevision(
                clipId = currentClip.id,
                previousTitle = currentClip.title,
                previousContent = currentClip.content,
                previousType = currentClip.type,
                changeSummary = "Before restore ($summary)",
            )
            val updated = repository.updateClip(
                clipId = currentClip.id,
                title = event.revision.title,
                content = event.revision.content,
                type = event.revision.clipType,
                collectionId = currentClip.collectionId,
                isPinned = currentClip.isPinned,
                isFavorite = currentClip.isFavorite,
                isSensitive = sensitive.isSensitive,
                sensitiveReason = sensitive.reason,
            )
            if (updated) {
                emitSnackbar("Restored prior revision snapshot")
            }
        }
    }

    private fun handleCaptureClipboard(isManual: Boolean) {
        if (captureMutex.isLocked && isManual) return
        viewModelScope.launch {
            captureMutex.withLock {
                val prefs = preferencesFlow.value
                val rules = powerToolsRepository.getRoutingRulesSnapshot()
                when (val outcome = clipboardEngine.captureFromClipboard(prefs, isManual = isManual, routingRules = rules)) {
                    is ClipboardCaptureOutcome.Captured -> {
                        if (outcome.trimmedClipIds.isNotEmpty()) {
                            powerToolsRepository.clearMetadataForClips(outcome.trimmedClipIds)
                        }
                        emitSnackbar("Captured ${outcome.type.label.lowercase()} clip")
                    }
                    is ClipboardCaptureOutcome.UpdatedDuplicate -> {
                        if (isManual) emitSnackbar("Moved existing clip to top")
                    }
                    ClipboardCaptureOutcome.SkippedDuplicate -> {
                        if (isManual) emitSnackbar("Already saved in your vault")
                    }
                    is ClipboardCaptureOutcome.PendingSensitive -> {
                        pendingSensitiveFlow.value = outcome.pending
                    }
                    is ClipboardCaptureOutcome.BlockedSensitive -> {
                        if (isManual) {
                            emitSnackbar("Blocked sensitive content (${outcome.reason})")
                        }
                    }
                    ClipboardCaptureOutcome.EmptyOrUnsupported -> {
                        if (isManual) emitSnackbar("Clipboard is currently empty")
                    }
                    ClipboardCaptureOutcome.CaptureDisabled -> Unit
                }
            }
        }
    }

    private fun handleCreateManualClip(event: ClipVaultEvent.CreateManualClip) {
        if (!manualSaveInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                if (event.content.isBlank()) {
                    emitSnackbar("Clip content cannot be empty")
                    return@launch
                }
                val (detected, sensitive, resolvedTitle) = withContext(Dispatchers.Default) {
                    val cls = if (event.type == ClipType.TEXT) classifier.classify(event.content) else event.type
                    val sens = sensitiveDetector.assess(event.content)
                    val title = event.title.ifBlank { classifier.suggestAutoTitle(event.content, cls) }
                    Triple(cls, sens, title)
                }
                val result = repository.saveClip(
                    content = event.content,
                    type = detected,
                    title = resolvedTitle,
                    collectionId = event.collectionId,
                    isPinned = event.isPinned,
                    isFavorite = event.isFavorite,
                    isSensitive = sensitive.isSensitive,
                    sensitiveReason = sensitive.reason,
                    duplicatePolicy = DuplicatePolicy.KEEP_BOTH,
                    maxHistoryItems = preferencesFlow.value.maxHistoryItems,
                )
                if (result is SaveClipResult.Inserted) {
                    if (event.tagIds.isNotEmpty()) {
                        powerToolsRepository.setClipTags(result.clipId, event.tagIds)
                    }
                    if (result.trimmedClipIds.isNotEmpty()) {
                        powerToolsRepository.clearMetadataForClips(result.trimmedClipIds)
                    }
                    emitSnackbar("Saved new clip")
                }
            } finally {
                manualSaveInFlight.set(false)
            }
        }
    }

    private fun handleCreateImageClip(event: ClipVaultEvent.CreateImageClip) {
        if (!imageImportInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val persistedPath = clipboardEngine.persistImageToAppStorage(event.uri)
                if (persistedPath == null) {
                    emitSnackbar("Could not import selected image")
                    return@launch
                }
                val saveResult = repository.saveClip(
                    content = event.title.ifBlank { "Image Clip" },
                    type = ClipType.IMAGE,
                    title = event.title.ifBlank { "Image Clip" },
                    collectionId = preferencesFlow.value.defaultCollectionId,
                    imageUri = persistedPath,
                    mimeType = "image/*",
                    duplicatePolicy = DuplicatePolicy.KEEP_BOTH,
                    maxHistoryItems = preferencesFlow.value.maxHistoryItems,
                )
                if (saveResult is SaveClipResult.Inserted && saveResult.trimmedClipIds.isNotEmpty()) {
                    powerToolsRepository.clearMetadataForClips(saveResult.trimmedClipIds)
                }
                emitSnackbar("Image saved to ClipVault")
            } finally {
                imageImportInFlight.set(false)
            }
        }
    }

    private fun handleUpdateClip(event: ClipVaultEvent.UpdateClip) {
        viewModelScope.launch {
            if (event.content.isBlank()) {
                emitSnackbar("Clip content cannot be empty")
                return@launch
            }
            val previousClip = resolveClipById(event.clipId)
            val contentChanged = previousClip != null &&
                (previousClip.content != event.content || previousClip.title != event.title)
            val (summary, sensitive) = withContext(Dispatchers.Default) {
                val diff = if (contentChanged) {
                    revisionAndTagEngine.buildChangeSummary(previousClip.content, event.content)
                } else {
                    null
                }
                diff to sensitiveDetector.assess(event.content)
            }
            if (contentChanged && summary != null) {
                powerToolsRepository.recordClipRevision(
                    clipId = previousClip.id,
                    previousTitle = previousClip.title,
                    previousContent = previousClip.content,
                    previousType = previousClip.type,
                    changeSummary = summary,
                )
            }
            val updated = repository.updateClip(
                clipId = event.clipId,
                title = event.title,
                content = event.content,
                type = event.type,
                collectionId = event.collectionId,
                isPinned = event.isPinned,
                isFavorite = event.isFavorite,
                isSensitive = sensitive.isSensitive,
                sensitiveReason = sensitive.reason,
            )
            if (event.tagIds != null) {
                powerToolsRepository.setClipTags(event.clipId, event.tagIds)
            }
            if (updated) {
                emitSnackbar(if (contentChanged) "Clip updated (prior version saved)" else "Clip updated")
            }
        }
    }

    private fun handleCopyClip(clip: ClipItem) {
        viewModelScope.launch {
            val copied = clipboardEngine.copyTextToSystemClipboard(
                label = clip.title.ifBlank { "ClipVault" },
                text = clip.content,
                isSensitive = clip.isSensitive,
            )
            if (copied) {
                repository.recordCopy(clip.id)
                emitSnackbar("Copied to clipboard")
            } else {
                emitSnackbar("Unable to write to clipboard")
            }
        }
    }

    private fun handleConfirmPendingSensitive() {
        val pending = pendingSensitiveFlow.value ?: return
        pendingSensitiveFlow.value = null
        viewModelScope.launch {
            val prefs = preferencesFlow.value
            val saveResult = repository.saveClip(
                content = pending.content,
                type = pending.detectedType,
                title = "Sensitive ${pending.detectedType.label}",
                collectionId = prefs.defaultCollectionId,
                isSensitive = true,
                sensitiveReason = pending.reason,
                mimeType = pending.mimeType,
                duplicatePolicy = prefs.duplicatePolicy,
                maxHistoryItems = prefs.maxHistoryItems,
            )
            if (saveResult is SaveClipResult.Inserted && saveResult.trimmedClipIds.isNotEmpty()) {
                powerToolsRepository.clearMetadataForClips(saveResult.trimmedClipIds)
            }
            emitSnackbar("Saved with masked preview")
        }
    }

    private fun emitSnackbar(message: String) {
        viewModelScope.launch {
            _effects.send(ClipVaultEffect.ShowSnackbar(message))
        }
    }

    override fun onCleared() {
        stopForegroundClipboardMonitoring()
        super.onCleared()
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ClipVaultViewModel(
                        repository = container.clipRepository,
                        preferencesRepository = container.preferencesRepository,
                        powerToolsRepository = container.powerToolsRepository,
                        clipboardEngine = container.clipboardEngine,
                        classifier = container.contentClassifier,
                        sensitiveDetector = container.sensitiveDetector,
                        autoRoutingEngine = container.autoRoutingEngine,
                        revisionAndTagEngine = container.revisionAndTagEngine,
                        launcherIconController = container.launcherIconController,
                    ) as T
                }
            }
    }
}
