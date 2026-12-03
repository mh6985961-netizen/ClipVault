package com.example

import android.Manifest
import android.app.UiModeManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.quickbubble.OverlayPermissionHelper
import com.example.data.security.BiometricLockHelper
import com.example.domain.quickbubble.QuickBubbleLifecycleStateMachine
import com.example.domain.quickbubble.QuickBubblePreferences
import com.example.domain.quickbubble.QuickBubbleStartBehavior
import com.example.domain.quickbubble.QuickBubbleState
import com.example.domain.security.IncomingIntentSanitizer
import com.example.ui.navigation.ClipVaultApp
import com.example.ui.quickbubble.QuickBubbleSettingsActions
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.VaultLockOverlay
import com.example.ui.state.ClipVaultEvent
import com.example.ui.state.ClipVaultViewModel
import com.example.ui.theme.ClipVaultTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.resolveEffectiveDarkTheme
import com.example.ui.theme.resolveInitialWindowBackgroundArgb
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {

    companion object {
        const val EXTRA_OPEN_QUICK_BUBBLE_SETTINGS = "open_quick_bubble_settings"
        private const val FIRST_FRAME_GATE_TIMEOUT_MS = 280L
        private val backupStampFormatter = ThreadLocal.withInitial {
            SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        }
    }

    private val appContainer by lazy { (application as ClipVaultApplication).container }

    private val viewModel: ClipVaultViewModel by viewModels {
        ClipVaultViewModel.provideFactory(appContainer)
    }

    private var suppressNextBackgroundLock: Boolean = false
    private var reconcileQuickBubbleJob: Job? = null
    private var refreshPermissionsJob: Job? = null
    private var firstFrameHostView: View? = null
    private var firstFramePreDrawListener: ViewTreeObserver.OnPreDrawListener? = null
    private val overlayPermissionFlow = MutableStateFlow(false)
    private val notificationPermissionFlow = MutableStateFlow(true)
    private val openQuickBubbleSettingsFlow = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val initialPrefs = appContainer.preferencesRepository.readInitialPreferences()
        val isSystemDark = isNightModeActive()
        applyInitialWindowAppearance(
            themeMode = initialPrefs.themeMode,
            isSystemDark = isSystemDark,
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        enableEdgeToEdge()
        applyInitialWindowAppearance(
            themeMode = initialPrefs.themeMode,
            isSystemDark = isSystemDark,
        )
        // Touch viewModel eagerly so initial Room + DataStore flows start collecting immediately.
        // Note: refreshSystemPermissionStates() runs in onResume() before initial frame interaction.
        val initialReady = !viewModel.uiState.value.isLoading
        if (!initialReady) {
            installFirstFrameReadinessGate()
        }
        if (savedInstanceState == null) {
            consumeIncomingIntent(intent)
        }
        setContent {
            val shellPrefs by remember(viewModel) {
                viewModel.uiState.map { it.preferences }.distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = initialPrefs)
            val isVaultLocked by remember(viewModel) {
                viewModel.uiState.map { it.isLocked }.distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = initialPrefs.appLockEnabled)
            val initialBubblePrefs = remember {
                appContainer.quickBubblePreferencesRepository.readInitialPreferences()
            }
            val bubblePrefs by appContainer.quickBubblePreferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = initialBubblePrefs)
            val bubbleRuntime by appContainer.quickBubbleCoordinator.runtimeState.collectAsStateWithLifecycle()
            val hasOverlayPermission by overlayPermissionFlow.collectAsStateWithLifecycle()
            val hasNotificationPermission by notificationPermissionFlow.collectAsStateWithLifecycle()
            val pendingOpenBubbleSheet by openQuickBubbleSettingsFlow.collectAsStateWithLifecycle()

            val latestBubblePrefs by rememberUpdatedState(bubblePrefs)

            LaunchedEffect(shellPrefs.themeMode) {
                syncPlatformNightMode(shellPrefs.themeMode)
                applyInitialWindowAppearance(
                    themeMode = shellPrefs.themeMode,
                    isSystemDark = isNightModeActive(),
                )
            }

            val scope = rememberCoroutineScope()
            var lockError by remember { mutableStateOf<String?>(null) }
            var pendingEnableAfterOverlayGrant by remember { mutableStateOf(false) }

            val exportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val json = viewModel.exportBackupJson()
                        val written = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openOutputStream(uri)?.use { stream ->
                                    stream.write(json.toByteArray(Charsets.UTF_8))
                                }
                                true
                            }.getOrDefault(false)
                        }
                        viewModel.notifyMessage(
                            if (written) "Vault backup exported to JSON" else "Failed to write backup file",
                        )
                    }
                }
            }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val readResult = withContext(Dispatchers.IO) {
                            runCatching {
                                contentResolver.openInputStream(uri)?.use { stream ->
                                    IncomingIntentSanitizer.readBoundedUtf8Text(stream)
                                } ?: IncomingIntentSanitizer.BoundedReadResult.ReadError
                            }.getOrDefault(IncomingIntentSanitizer.BoundedReadResult.ReadError)
                        }
                        when (readResult) {
                            is IncomingIntentSanitizer.BoundedReadResult.Success -> {
                                viewModel.importBackupJson(readResult.text)
                            }
                            is IncomingIntentSanitizer.BoundedReadResult.TooLarge -> {
                                viewModel.notifyMessage("Backup file exceeds the 10 MB safety limit")
                            }
                            IncomingIntentSanitizer.BoundedReadResult.Empty -> {
                                viewModel.notifyMessage("Selected backup file is empty")
                            }
                            IncomingIntentSanitizer.BoundedReadResult.ReadError -> {
                                viewModel.notifyMessage("Could not read selected backup file")
                            }
                        }
                    }
                }
            }

            val overlaySettingsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) {
                refreshSystemPermissionStates()
                val granted = OverlayPermissionHelper.canDrawOverlays(this@MainActivity)
                if (granted && pendingEnableAfterOverlayGrant) {
                    pendingEnableAfterOverlayGrant = false
                    scope.launch {
                        appContainer.quickBubblePreferencesRepository.setEnabled(true)
                        OverlayPermissionHelper.startOverlayService(this@MainActivity)
                        viewModel.notifyMessage("Quick Bubble is now active")
                    }
                } else if (!granted && pendingEnableAfterOverlayGrant) {
                    pendingEnableAfterOverlayGrant = false
                    viewModel.notifyMessage("Overlay permission not granted")
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) {
                refreshSystemPermissionStates()
            }

            val quickBubbleActions = remember(hasOverlayPermission) {
                QuickBubbleSettingsActions(
                    onToggleEnabled = { enable ->
                        scope.launch {
                            if (enable) {
                                if (OverlayPermissionHelper.canDrawOverlays(this@MainActivity)) {
                                    appContainer.quickBubblePreferencesRepository.setEnabled(true)
                                    val started = OverlayPermissionHelper.startOverlayService(this@MainActivity)
                                    viewModel.notifyMessage(
                                        if (started) "Quick Bubble active — tap to expand, hold to save"
                                        else "Could not start Quick Bubble overlay",
                                    )
                                } else {
                                    pendingEnableAfterOverlayGrant = true
                                    suppressNextBackgroundLock = true
                                    overlaySettingsLauncher.launch(
                                        OverlayPermissionHelper.createOverlaySettingsIntent(this@MainActivity),
                                    )
                                }
                            } else {
                                appContainer.quickBubblePreferencesRepository.setEnabled(false)
                                OverlayPermissionHelper.stopOverlayService(this@MainActivity)
                                viewModel.notifyMessage("Quick Bubble turned off")
                            }
                        }
                    },
                    onRequestOverlayPermission = {
                        pendingEnableAfterOverlayGrant = !latestBubblePrefs.enabled
                        suppressNextBackgroundLock = true
                        overlaySettingsLauncher.launch(
                            OverlayPermissionHelper.createOverlaySettingsIntent(this@MainActivity),
                        )
                    },
                    onRequestAccessibilityPermission = {
                        suppressNextBackgroundLock = true
                        runCatching {
                            startActivity(OverlayPermissionHelper.createAccessibilitySettingsIntent())
                        }
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onLaunchExpandedPreview = {
                        if (OverlayPermissionHelper.canDrawOverlays(this@MainActivity)) {
                            scope.launch {
                                appContainer.quickBubblePreferencesRepository.setEnabled(true)
                                appContainer.quickBubblePreferencesRepository.setTemporarilyPaused(false)
                                OverlayPermissionHelper.startOverlayService(
                                    context = this@MainActivity,
                                    expandImmediately = true,
                                )
                            }
                        } else {
                            viewModel.notifyMessage("Grant Display Over Other Apps permission first")
                        }
                    },
                    onTogglePaused = { paused ->
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.setTemporarilyPaused(paused)
                            viewModel.notifyMessage(if (paused) "Quick Bubble paused" else "Quick Bubble resumed")
                        }
                    },
                    onSetStartBehavior = { behavior ->
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.setStartBehavior(behavior)
                        }
                    },
                    onSetDefaultSection = { section ->
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.setDefaultSection(section)
                        }
                    },
                    onSetSectionOrder = { order ->
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.setSectionOrder(order)
                        }
                    },
                    onSetEnabledSections = { enabledSet ->
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.setEnabledSections(enabledSet)
                        }
                    },
                    onRestoreDefaultSections = {
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.restoreDefaultSections()
                            viewModel.notifyMessage("Quick Bubble sections restored to default")
                        }
                    },
                    onSetBubbleSize = { size ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setBubbleSize(size) }
                    },
                    onSetPanelSize = { size ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setPanelSize(size) }
                    },
                    onSetPanelOpacity = { opacity ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setPanelOpacity(opacity) }
                    },
                    onSetAnimationIntensity = { intensity ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setAnimationIntensity(intensity) }
                    },
                    onSetShowTimestamps = { show ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setShowTimestamps(show) }
                    },
                    onSetRememberPosition = { rememberPos ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setRememberPosition(rememberPos) }
                    },
                    onSetDockedEdge = { edge ->
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.savePosition(
                                edge = edge,
                                verticalFraction = latestBubblePrefs.verticalFraction,
                            )
                        }
                    },
                    onResetPosition = {
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.resetPosition()
                            viewModel.notifyMessage("Bubble position reset to default")
                        }
                    },
                    onSetLongPressDurationMs = { duration ->
                        scope.launch {
                            appContainer.quickBubblePreferencesRepository.setLongPressDurationMs(duration)
                        }
                    },
                    onSetHapticsEnabled = { enabled ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setHapticsEnabled(enabled) }
                    },
                    onSetAutoHideAfterCopy = { enabled ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setAutoHideAfterCopy(enabled) }
                    },
                    onSetAutoHideIdleSeconds = { seconds ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setAutoHideIdleSeconds(seconds) }
                    },
                    onSetHideWhileInClipVault = { hide ->
                        scope.launch { appContainer.quickBubblePreferencesRepository.setHideWhileInClipVault(hide) }
                    },
                )
            }

            // Reconcile Quick Bubble overlay service with saved lifecycle state & permission state
            LaunchedEffect(
                bubblePrefs.bubbleState,
                bubblePrefs.temporarilyPaused,
                bubblePrefs.startBehavior,
                hasOverlayPermission,
            ) {
                if (
                    QuickBubbleLifecycleStateMachine.shouldStartOverlayOnAppOpen(
                        state = bubblePrefs.bubbleState,
                        hasOverlayPermission = hasOverlayPermission,
                        startBehavior = bubblePrefs.startBehavior,
                        justResumedFromDismissal = false,
                    )
                ) {
                    if (!bubbleRuntime.isOverlayServiceRunning) {
                        OverlayPermissionHelper.startOverlayService(this@MainActivity)
                    }
                } else if (
                    (!hasOverlayPermission || bubblePrefs.bubbleState == QuickBubbleState.DISABLED) &&
                    bubbleRuntime.isOverlayServiceRunning
                ) {
                    OverlayPermissionHelper.stopOverlayService(this@MainActivity)
                }
            }

            val triggerBiometricUnlock: () -> Unit = {
                lockError = null
                BiometricLockHelper.authenticate(
                    activity = this@MainActivity,
                    onSuccess = {
                        lockError = null
                        viewModel.onEvent(ClipVaultEvent.UnlockVault)
                    },
                    onError = { err ->
                        lockError = err
                    },
                )
            }

            LaunchedEffect(isVaultLocked) {
                if (isVaultLocked) {
                    triggerBiometricUnlock()
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                ClipVaultApp(
                    viewModel = viewModel,
                    readClipboardText = { appContainer.clipboardEngine.readCurrentClipboard()?.text },
                    transformEngine = appContainer.textTransformEngine,
                    devCodecEngine = appContainer.devCodecEngine,
                    snippetTemplateEngine = appContainer.snippetTemplateEngine,
                    autoRoutingEngine = appContainer.autoRoutingEngine,
                    revisionAndTagEngine = appContainer.revisionAndTagEngine,
                    clipMergeAndActionsEngine = appContainer.clipMergeAndActionsEngine,
                    qrCodeGenerator = appContainer.qrCodeGenerator,
                    openSettingsTrigger = pendingOpenBubbleSheet,
                    settingsContent = { settingsModifier ->
                        val settingsUiState by viewModel.uiState.collectAsStateWithLifecycle()
                        SettingsScreen(
                            uiState = settingsUiState,
                            onEvent = viewModel::onEvent,
                            onExportBackup = {
                                suppressNextBackgroundLock = true
                                val stamp = backupStampFormatter.get()!!.format(Date())
                                exportLauncher.launch("clipvault_backup_$stamp.json")
                            },
                            onImportBackup = {
                                suppressNextBackgroundLock = true
                                importLauncher.launch(arrayOf("application/json", "text/plain"))
                            },
                            autoRoutingEngine = appContainer.autoRoutingEngine,
                            quickBubblePreferences = bubblePrefs,
                            quickBubbleRuntimeState = bubbleRuntime,
                            hasOverlayPermission = hasOverlayPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            quickBubbleActions = quickBubbleActions,
                            initialOpenQuickBubbleSheet = pendingOpenBubbleSheet,
                            onConsumedOpenQuickBubbleSheet = { openQuickBubbleSettingsFlow.value = false },
                            modifier = settingsModifier,
                        )
                    },
                )

                if (isVaultLocked) {
                    ClipVaultTheme(
                        themeMode = shellPrefs.themeMode,
                        colorSource = shellPrefs.colorSource,
                        accentPalette = shellPrefs.accentPalette,
                        dynamicColor = shellPrefs.dynamicColorEnabled,
                        customSeedHue = shellPrefs.customSeedHue,
                        cardDensity = shellPrefs.cardDensity,
                    ) {
                        VaultLockOverlay(
                            errorMessage = lockError,
                            onUnlockClick = triggerBiometricUnlock,
                        )
                    }
                }
            }
        }
    }

    private fun isNightModeActive(): Boolean {
        val currentNightMask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return currentNightMask == Configuration.UI_MODE_NIGHT_YES
    }

    private fun syncPlatformNightMode(themeMode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val uiModeManager = getSystemService(UiModeManager::class.java) ?: return
        val desiredMode = when (themeMode) {
            ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
        }
        if (uiModeManager.nightMode != desiredMode) {
            runCatching { uiModeManager.setApplicationNightMode(desiredMode) }
        }
    }

    private fun applyInitialWindowAppearance(
        themeMode: ThemeMode,
        isSystemDark: Boolean,
    ) {
        val darkTheme = resolveEffectiveDarkTheme(themeMode, isSystemDark)
        val bgArgb = resolveInitialWindowBackgroundArgb(themeMode, isSystemDark)
        window.setBackgroundDrawable(ColorDrawable(bgArgb))
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = !darkTheme
        insetsController.isAppearanceLightNavigationBars = !darkTheme
    }

    /**
     * Holds the system starting window until [ClipVaultViewModel.uiState] finishes its initial
     * synchronous/IO bootstrap (or until [FIRST_FRAME_GATE_TIMEOUT_MS] elapses), guaranteeing
     * that Frame 0 renders with the final resolved theme, onboarding state, and clip list.
     */
    private fun installFirstFrameReadinessGate() {
        removeFirstFrameReadinessGate()
        val contentView = findViewById<View>(android.R.id.content) ?: window.decorView
        val startUptimeMs = SystemClock.uptimeMillis()
        val preDrawListener = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val isReady = !viewModel.uiState.value.isLoading
                val timedOut = (SystemClock.uptimeMillis() - startUptimeMs) >= FIRST_FRAME_GATE_TIMEOUT_MS
                return if (isReady || timedOut) {
                    removeFirstFrameReadinessGate()
                    true
                } else {
                    false
                }
            }
        }
        firstFrameHostView = contentView
        firstFramePreDrawListener = preDrawListener
        contentView.viewTreeObserver.addOnPreDrawListener(preDrawListener)
    }

    private fun removeFirstFrameReadinessGate() {
        val listener = firstFramePreDrawListener
        val view = firstFrameHostView
        if (listener != null && view != null && view.viewTreeObserver.isAlive) {
            view.viewTreeObserver.removeOnPreDrawListener(listener)
        }
        firstFramePreDrawListener = null
        firstFrameHostView = null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIncomingIntent(intent)
    }

    private fun consumeIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        val action = incoming.action
        if (action != Intent.ACTION_SEND) {
            val openBubbleSettings = runCatching {
                incoming.getBooleanExtra(EXTRA_OPEN_QUICK_BUBBLE_SETTINGS, false)
            }.getOrDefault(false)
            if (openBubbleSettings) {
                openQuickBubbleSettingsFlow.value = true
                runCatching { incoming.removeExtra(EXTRA_OPEN_QUICK_BUBBLE_SETTINGS) }
            }
            return
        }

        val type = incoming.type.orEmpty()
        if (type.startsWith("text/")) {
            val sharedText = runCatching { incoming.getCharSequenceExtra(Intent.EXTRA_TEXT) }.getOrNull()
            val subject = runCatching { incoming.getCharSequenceExtra(Intent.EXTRA_SUBJECT) }.getOrNull()
            val sanitized = IncomingIntentSanitizer.sanitizeSharedPayload(
                subject = subject,
                text = sharedText,
            )
            if (sanitized != null) {
                viewModel.onEvent(
                    ClipVaultEvent.ReceiveExternalShare(
                        subject = sanitized.subject,
                        sharedText = sanitized.text,
                    ),
                )
                if (sanitized.wasTruncated) {
                    viewModel.notifyMessage("Shared text was trimmed to 250,000 characters")
                }
                runCatching {
                    incoming.removeExtra(Intent.EXTRA_TEXT)
                    incoming.removeExtra(Intent.EXTRA_SUBJECT)
                }
            }
        }
    }

    private fun refreshSystemPermissionStates() {
        refreshPermissionsJob?.cancel()
        refreshPermissionsJob = lifecycleScope.launch {
            val (overlayGranted, quickPasteEnabled, notifGranted) = withContext(Dispatchers.IO) {
                Triple(
                    OverlayPermissionHelper.canDrawOverlays(this@MainActivity),
                    OverlayPermissionHelper.isQuickPasteAccessibilityEnabled(this@MainActivity),
                    OverlayPermissionHelper.hasNotificationPermission(this@MainActivity),
                )
            }
            overlayPermissionFlow.value = overlayGranted
            notificationPermissionFlow.value = notifGranted
            appContainer.quickBubbleCoordinator.updateOverlayPermission(overlayGranted)
            appContainer.quickBubbleCoordinator.updateQuickPasteAccessibility(quickPasteEnabled)
        }
    }

    override fun onResume() {
        super.onResume()
        suppressNextBackgroundLock = false
        refreshSystemPermissionStates()
        appContainer.quickBubbleCoordinator.setMainAppInForeground(true)
        viewModel.startForegroundClipboardMonitoring()
        reconcileTemporaryDismissalOnForeground()
    }

    private fun reconcileTemporaryDismissalOnForeground() {
        reconcileQuickBubbleJob?.cancel()
        reconcileQuickBubbleJob = lifecycleScope.launch {
            val transitioned = appContainer.quickBubblePreferencesRepository.resumeFromTemporaryDismissal()
            val prefs = appContainer.quickBubblePreferencesRepository.preferences.first()
            val hasOverlayPermission = OverlayPermissionHelper.canDrawOverlays(this@MainActivity)
            val isServiceRunning = appContainer.quickBubbleCoordinator.runtimeState.value.isOverlayServiceRunning
            if (
                QuickBubbleLifecycleStateMachine.shouldStartOverlayOnAppOpen(
                    state = prefs.bubbleState,
                    hasOverlayPermission = hasOverlayPermission,
                    startBehavior = prefs.startBehavior,
                    justResumedFromDismissal = transitioned,
                ) &&
                !isServiceRunning
            ) {
                OverlayPermissionHelper.startOverlayService(this@MainActivity)
            }
        }
    }

    override fun onPause() {
        appContainer.quickBubbleCoordinator.setMainAppInForeground(false)
        viewModel.stopForegroundClipboardMonitoring()
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            if (!suppressNextBackgroundLock) {
                viewModel.onEvent(ClipVaultEvent.LockVaultIfEnabled)
            }
            // Apply any pending launcher icon activity-alias switch only when leaving the foreground,
            // preventing PackageManager ACTION_PACKAGE_CHANGED from interrupting launch or UI transitions.
            if (!viewModel.uiState.value.isLoading) {
                viewModel.onEvent(ClipVaultEvent.SyncLauncherIcon(isSystemDark = isNightModeActive()))
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            viewModel.onWindowFocusGained()
        }
    }

    override fun onDestroy() {
        removeFirstFrameReadinessGate()
        refreshPermissionsJob?.cancel()
        refreshPermissionsJob = null
        reconcileQuickBubbleJob?.cancel()
        reconcileQuickBubbleJob = null
        super.onDestroy()
    }
}
