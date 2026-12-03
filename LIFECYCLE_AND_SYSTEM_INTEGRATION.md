# ClipVault — Lifecycle & System Integration Specification (`LIFECYCLE_AND_SYSTEM_INTEGRATION.md`)

> **Document Status**: Source-verified baseline audit (Documentation Stage — no code modifications applied).  
> **Primary Source Files**:
> - `app/src/main/AndroidManifest.xml` (303 lines)
> - `app/src/main/java/com/example/ClipVaultApplication.kt` (38 lines)
> - `app/src/main/java/com/example/MainActivity.kt` (564 lines)
> - `app/src/main/java/com/example/data/clipboard/ClipboardCaptureEngine.kt` (329 lines)
> - `app/src/main/java/com/example/data/branding/AndroidLauncherIconController.kt` (127 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickBubbleOverlayService.kt` (1,690 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickBubbleCaptureActivity.kt` (124 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickPasteAccessibilityService.kt` (230 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickBubbleBootReceiver.kt` (44 lines)
> - `app/src/main/res/xml/quick_paste_accessibility_config.xml` (11 lines)
> - `app/src/main/res/values/themes.xml`, `values-night/themes.xml`, `values-v31/themes.xml`, `values-night-v31/themes.xml`

---

## 1. Android Manifest, Permissions & Security Posture

### Declared Permissions (`AndroidManifest.xml`)
| Permission | Type | Required Feature | Least-Privilege Audit |
| :--- | :--- | :--- | :--- |
| `SYSTEM_ALERT_WINDOW` | Special App Access (`Settings.canDrawOverlays`) | Floating Quick Bubble overlay (`TYPE_APPLICATION_OVERLAY`) | Required; gated behind explicit runtime user flow via `OverlayPermissionHelper`. |
| `FOREGROUND_SERVICE` | Normal (install-time) | Persistent Quick Bubble service | Required for active floating utility overlay. |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Normal (API 34+, requires `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE">`) | Declared on `QuickBubbleOverlayService` (`foregroundServiceType="specialUse"`) | Required on Android 14+; Play Console declaration required when publishing. |
| `POST_NOTIFICATIONS` | Dangerous (API 33+) | Ongoing Quick Bubble foreground notification | Requested via `ActivityResultContracts.RequestPermission` in `MainActivity`. |
| `RECEIVE_BOOT_COMPLETED` | Normal (install-time) | Optional "Auto-start Quick Bubble on Boot" | Gated behind user preference `autoStartOnBoot`. |
| `USE_BIOMETRIC` | Normal (install-time) | Optional Vault App Lock (`BiometricPrompt`) | Gated behind user preference `appLockEnabled`. |
| **Network / Storage / Media** | **NONE DECLARED** | 100% offline-first; uses SAF (`CreateDocument`/`OpenDocument`) and zero-permission Android Photo Picker / share intents. | **COMPLIANT** with Google Play least-privilege and photo-picker policies. |

### Component Export & Intent Security (`AndroidManifest.xml`)
- **`MainActivity`** (`exported="false"` directly; launched via 15 `activity-alias` launcher entries, plus explicit share-target intent filters for `ACTION_SEND` / `ACTION_SEND_MULTIPLE` for `text/*` and `image/*`).
- **`QuickBubbleOverlayService`**: `exported="false"`, `foregroundServiceType="specialUse"`.
- **`QuickBubbleCaptureActivity`**: `exported="false"`, `excludeFromRecents="true"`, `taskAffinity=""`, transparent theme.
- **`QuickPasteAccessibilityService`**: `exported="true"` (required by OS for `BIND_ACCESSIBILITY_SERVICE`), protected by `android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"`.
- **`QuickBubbleBootReceiver`**: `exported="true"` (for system broadcasts `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`); validates intent action explicitly before launching service.
- **No Dynamic Code Loading**, no `FileProvider` over-exposure, and `ClipImageStorage` enforces canonical path containment before deleting files.

---

## 2. Component Lifecycle Specifications (Existing vs. Intended)

### 2.1 `MainActivity` Startup, Splash Screen & Theme Synchronization
- **Existing Behaviour (`MainActivity.kt:78-105`, `res/values*/themes.xml`)**:
  1. `MainActivity` extends `FragmentActivity` (required for `BiometricPrompt`).
  2. In `onCreate()`, **before** `super.onCreate()`:
     - Calls `appContainer.preferencesRepository.readInitialPreferences()` (synchronous `<0.2ms` `SharedPreferences` read).
     - Calls `applyInitialWindowAppearance(initialPrefs.themeMode, isSystemDark)` setting `window.setBackgroundDrawable(ColorDrawable(argb))` and system bar icon polarity (`WindowInsetsControllerCompat`).
  3. Calls `super.onCreate(savedInstanceState)`.
  4. On API 31+, registers platform `splashScreen.setOnExitAnimationListener { it.remove() }` (does **not** use `androidx.core:core-splashscreen`).
  5. Calls `enableEdgeToEdge()` and re-applies `applyInitialWindowAppearance(...)`.
  6. Attaches `ViewTreeObserver.OnPreDrawListener` (`installFirstFrameReadinessGate`, capped at `FIRST_FRAME_GATE_TIMEOUT_MS = 280L`) if `viewModel.uiState.value.isLoading` is `true`.
  7. **Defect (`BUG-11`)**: Because Android 12+ renders the OS starting window (`windowSplashScreenBackground` in `values-v31/themes.xml` and `values-night-v31/themes.xml`) **before** `MainActivity.onCreate()` runs, the starting window follows the **OS system night mode**, not the user's explicit in-app `ThemeMode.DARK` or `ThemeMode.LIGHT` override. Neither `UiModeManager.setApplicationNightMode()` (API 31+) nor `AppCompatDelegate.setDefaultNightMode()` is called when the user changes `ThemeMode`, so forcing Dark app theme on a Light system (or Light app theme on a Dark system) still produces a brief starting-window flash before `onCreate()` paints!
  8. **Defect (`BUG-01`)**: `quickBubbleActions` (`MainActivity.kt:182`) is wrapped in `remember(hasOverlayPermission)` without `bubblePrefs` as a key while referencing `bubblePrefs.enabled` (line 209) and `bubblePrefs.verticalFraction` (line 294).
- **Intended Behaviour**:
  - On API 31+, persist user `ThemeMode` to the OS via `UiModeManager.setApplicationNightMode(MODE_NIGHT_YES / MODE_NIGHT_NO / MODE_NIGHT_AUTO)` whenever `ThemeMode` changes, ensuring Android's cold-start starting window matches the user's override from pixel 0 before process creation.
  - Keep `quickBubbleActions` closures reading live state (`rememberUpdatedState` or reading latest preference inside repository/service).

### 2.2 `MainActivity` Foreground / Background, Biometric Lock & Share Intents
- **Existing Behaviour**:
  - `onStart()` / `onResume()`: Refreshes overlay & notification permission flows, notifies `QuickBubbleCoordinator` that ClipVault is foregrounded (triggering `hideWhileInClipVault` if enabled), reconciles Quick Bubble service state via `QuickBubbleLifecycleStateMachine`, triggers automatic clipboard capture if `autoCaptureOnOpen` is enabled, and prompts Biometric unlock when `appLockEnabled && isLocked`.
  - `suppressNextBackgroundLock`: Temporarily suppresses relocking when launching system SAF picker (`CreateDocument`/`OpenDocument`) or system settings intents so returning to ClipVault doesn't re-prompt biometrics unnecessarily.
  - `onStop()`: Notifies `QuickBubbleCoordinator` that ClipVault left foreground, engages app lock if enabled (unless suppressed), and triggers `SyncLauncherIcon` if a launcher icon change was queued.
  - `onNewIntent()` / `consumeIncomingIntent()`: Handles `ACTION_SEND`, `ACTION_SEND_MULTIPLE` (saving shared text/images into Room + `filesDir/clip_images/`), and `EXTRA_OPEN_QUICK_BUBBLE_SETTINGS`.
- **Intended Behaviour**:
  - Preserve seamless unlock suppression across SAF/Settings round-trips while guaranteeing immediate lock on genuine backgrounding.
  - Execute deferred launcher icon switching strictly off `Dispatchers.Main` (`BUG-13`).

### 2.3 Dynamic Launcher Icon Switching (`AndroidLauncherIconController.kt`)
- **Existing Behaviour (`AndroidLauncherIconController.kt:101-125`, `MainActivity.kt:543-555`)**:
  - 15 `activity-alias` components declared in `AndroidManifest.xml` (default + themed color/monochrome variants).
  - Switching icons is deferred until `MainActivity.onStop()` so the OS launcher refresh does not kill the visible Activity mid-interaction.
  - **Defect (`BUG-13`)**: `SyncLauncherIcon` executes on `viewModelScope` (`Dispatchers.Main.immediate`) and performs 15 synchronous `PackageManager.getComponentEnabledSetting()` IPC calls plus `setComponentEnabledSetting()` on the main thread during `onStop()`. Furthermore, `reconcileLauncherAliases()` (safety recovery ensuring exactly 1 alias stays enabled) is implemented in `AndroidLauncherIconController` but **never invoked** on app startup.
- **Intended Behaviour**:
  - Dispatch `PackageManager` alias inspection and switching onto `Dispatchers.IO` inside an application-scoped coroutine so `onStop()` never blocks the main thread and survives Activity teardown.
  - Run `reconcileLauncherAliases()` asynchronously on startup to guarantee the app icon can never disappear from the launcher after an interrupted switch or upgrade.

### 2.4 Clipboard Capture & Privacy (`ClipboardCaptureEngine.kt`)
- **Existing Behaviour**:
  - Reads `ClipboardManager.primaryClip` only when ClipVault (or `QuickBubbleCaptureActivity`) holds window focus (respecting Android 10+ background clipboard restrictions).
  - Detects Android 13+ `ClipDescription.EXTRA_IS_SENSITIVE` (password managers, OTP autofill) and combines it with `SensitiveDataDetector` heuristics (passwords, credit cards, API keys, OTPs).
  - Writes clips back to `ClipboardManager` with `EXTRA_IS_SENSITIVE` flag preserved when copying sensitive clips, avoiding plain-text exposure in Android 13+ system clipboard preview UI.
  - Deduplicates repeated captures via content hash/normalization and enforces `maxHistoryItems` retention without deleting pinned clips.
- **Intended Behaviour**:
  - Zero clipboard content written to Android `Log.*`.
  - All regex/heuristic classification runs off `Dispatchers.Main` (`BUG-09` currently violates this inside `QuickBubbleOverlayService.onUpdateClipContent`).

### 2.5 `QuickBubbleOverlayService` Manual Compose Lifecycle
- **Existing Behaviour (`QuickBubbleOverlayService.kt:160-240, 420-435`)**:
  - Implements `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner` manually because `Service` does not provide them.
  - Transitions `lifecycleRegistry` immediately to `ON_CREATE → ON_START → ON_RESUME` on creation and holds `ON_RESUME` permanently until `onDestroy()` — even when `overlayRootView.visibility == View.GONE` (`hideWhileInClipVault` or paused), causing `.collectAsState()` inside `ComposeView` to remain continuously subscribed (`BUG-10`).
  - Uses `foregroundServiceType="specialUse"` with a low-priority persistent notification providing quick actions (Open App / Stop Bubble).
- **Intended Behaviour**:
  - Tie `lifecycleRegistry` to actual visibility (`ON_RESUME` when `View.VISIBLE`, `ON_STOP` when `View.GONE`) and switch Compose collectors to `collectAsStateWithLifecycle()` so hidden overlays consume zero reactive CPU/memory churn.

### 2.6 `QuickPasteAccessibilityService` Safety & Privacy Policy
- **Existing Behaviour (`QuickPasteAccessibilityService.kt:1-230`, `quick_paste_accessibility_config.xml`)**:
  - Listens **only** to `typeViewFocused|typeWindowsChanged` (`notificationTimeout="120"`, `canPerformGestures="false"`, `canRetrieveWindowContent="true"`).
  - Never logs keystrokes, never reads/exfiltrates screen content, and never performs background actions.
  - Strictly tracks the most recently focused editable node (`isEditable`) outside ClipVault's own package and executes `ACTION_PASTE` (with `ACTION_SET_TEXT` fallback) **only** when explicitly invoked by the user tapping a clip in Quick Bubble.
  - Exposes live connection state to `QuickBubbleCoordinator` so UI badges/prompts reflect actual OS service binding.
- **Intended Behaviour**:
  - Maintain strict zero-collection, on-demand-only Accessibility posture compliant with Google Play Accessibility Service policy, with graceful clipboard-copy fallback whenever `ACTION_PASTE` returns `false` or the target node is stale/password-protected.

### 2.7 `QuickBubbleBootReceiver`
- **Existing Behaviour (`QuickBubbleBootReceiver.kt:1-44`)**:
  - Listens for `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`.
  - Uses `goAsync()` + coroutine to read `QuickBubblePreferences` and calls `QuickBubbleOverlayService.start(context)` inside `runCatching { ... }`.
  - **Defect (`BUG-12`)**: Silently swallows `ForegroundServiceStartNotAllowedException` (Android 15+ restrictions on `BOOT_COMPLETED` FGS starts for `specialUse` or OEM auto-start restrictions), leaving no diagnostic signal in `QuickBubbleCoordinator` or Settings UI.
- **Intended Behaviour**:
  - Catch `ForegroundServiceStartNotAllowedException` explicitly and record a user-visible non-fatal runtime hint (e.g., "Restart blocked by system power policy — tap to resume") so users understand why auto-start did not engage.

---

## 3. Measurable Acceptance Criteria

1. **Zero Cold-Start Theme Flash**: Switching `ThemeMode` to `DARK` while Android OS is `LIGHT` (and vice versa), force-stopping ClipVault, and cold-launching shows a single consistent background color from OS starting window through first Compose frame (verified by 60fps screen recording on Android 12–16 physical device).
2. **Zero Main-Thread `PackageManager` IPC**: `AndroidLauncherIconController` executes 100% of `getComponentEnabledSetting` / `setComponentEnabledSetting` calls on `Dispatchers.IO`; `StrictMode.ThreadPolicy` detects zero main-thread disk/IPC violations during `onStop()`.
3. **Launcher Icon Safety**: `reconcileLauncherAliases()` runs once per cold start off-main-thread, guaranteeing ≥ 1 and ≤ 1 active launcher alias at all times.
4. **Zero Idle Overlay Collection**: When `overlayRootView.visibility == View.GONE`, `QuickBubbleOverlayService.lifecycle.currentState` is `Lifecycle.State.CREATED` / `STARTED` (below `RESUMED`) with 0 Room/DataStore emissions processed by Compose.
5. **Accessibility Safety Compliance**: `QuickPasteAccessibilityService` performs zero `ACTION_PASTE` / `ACTION_SET_TEXT` calls unless triggered by explicit user tap, and never reads or persists non-ClipVault text nodes.

---

## 4. Missing Information & Unverified Assumptions

- **Android 15/16 `BOOT_COMPLETED` FGS Policy**: Actual OS enforcement of `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` launch from `QuickBubbleBootReceiver` across Android 14, 15, and 16 OEM builds has **not** been tested on hardware.
- **Per-App Night Mode (`UiModeManager.setApplicationNightMode`) on OEM Launchers**: Compatibility of `UiModeManager.setApplicationNightMode()` with ColorOS/OxygenOS/OneUI starting windows on API 31–36 has **not** been tested on device.
- **Biometric Strong vs. Device Credential Fallback**: Behavior on devices with only PIN/Pattern (no fingerprint/face enrolled) has **not** been verified on device.
- **Google Play Console Special-Use FGS & Accessibility Review**: Policy declaration video/copy requirements for Play Store submission are outside source-code scope and unverified.
