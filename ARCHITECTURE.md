# ClipVault — System Architecture Specification (`ARCHITECTURE.md`)

> **Document Status**: Source-verified baseline audit (Documentation Stage — no code modifications applied).  
> **Application Identity**: `applicationId = "com.aistudio.clipvault.kvxrmp"`, `namespace = "com.example"`, `versionName = "1.2"` (`versionCode = 3`).  
> **Toolchain**: Gradle `9.3.1`, AGP `9.1.1`, Kotlin `2.4.21`, KSP `2.3.5`, Compose BOM `2024.09.00`, Room `2.7.0`, Preferences DataStore `1.1.7`, Coil `2.7.0`, Moshi `1.15.2`, Biometric `1.1.0`, ZXing Core `3.5.3`, LeakCanary `2.14` (`debugImplementation` only).  
> **SDK Targets**: `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`, Java 11 bytecode target.

---

## 1. Architectural Thesis: Existing vs. Intended Behaviour

### Existing Behaviour (Observed in Source)
ClipVault is a **100% offline-first, single-module Android application** built with Kotlin, Jetpack Compose (Material 3), and manual constructor dependency injection (`DefaultAppContainer`). Zero network permissions, cloud SDKs, or telemetry libraries are active in the build (`firebase-*`, `retrofit`, `okhttp`, `camera-*`, `play-services-location` remain commented out in `app/build.gradle.kts`).

The application operates as **two cooperating UI hosts** sharing one process-wide `DefaultAppContainer` (`ClipVaultApplication.container`):
1. **Primary Vault Host (`MainActivity : FragmentActivity`)**: Hosts the full Compose Material 3 app (`ClipVaultApp`), biometric lock overlay (`VaultLockOverlay`), system share intents (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`), JSON backup SAF launchers, and Quick Bubble settings coordination.
2. **Floating Overlay Host (`QuickBubbleOverlayService : Service`)**: A `foregroundServiceType="specialUse"` Android `Service` implementing `LifecycleOwner`, `ViewModelStoreOwner`, and `SavedStateRegistryOwner` manually to mount an independent `ComposeView` inside a `WindowManager` `TYPE_APPLICATION_OVERLAY` window (`QuickBubbleFloatingRoot` + `QuickBubbleWorkspacePanel` + `QuickBubbleDismissTarget`).

Supporting system entry points inside the same APK:
- **`QuickBubbleCaptureActivity`**: Transparent single-instance trampoline `Activity` (`TaskAffinity=""`) used to temporarily gain window focus on Android 10+ so `ClipboardManager` can be read when the user presses and holds the floating bubble.
- **`QuickPasteAccessibilityService`**: Optional on-demand `AccessibilityService` (`canPerformGestures="false"`) that tracks the last editable `AccessibilityNodeInfo` across other apps and executes `ACTION_PASTE` (with `ACTION_SET_TEXT` fallback) strictly on explicit user tap.
- **`QuickBubbleBootReceiver`**: Restarts `QuickBubbleOverlayService` after `BOOT_COMPLETED` or `MY_PACKAGE_REPLACED` when `autoStartOnBoot` and `enabled` are true.
- **`AndroidLauncherIconController`**: Manages 15 `activity-alias` launcher entries in `AndroidManifest.xml` to switch the home-screen launcher icon dynamically on `MainActivity.onStop()`.

### Intended Behaviour (Target Architecture)
- Maintain strict 100% offline-first local ownership with zero destructive Room migrations and zero main-thread blocking I/O.
- Keep `MainActivity` and `QuickBubbleOverlayService` fully synchronized via reactive repositories (`ClipRepository`, `UserPreferencesRepository`, `QuickBubblePreferencesRepository`, `PowerToolsRepository`) without stale closures, cold-start theme flashes, or idle background subscriptions.
- Separate domain logic (pure Kotlin engines under `com.example.domain.*`) cleanly from Android framework bindings (`com.example.data.*`) and Jetpack Compose presentation (`com.example.ui.*`).
- Enforce R8 code/resource shrinking for production release builds once keep-rules are validated against Moshi/Room/ZXing.

---

## 2. Layered Component & Package Map

| Layer | Package | Key Classes / Files | Responsibility |
| :--- | :--- | :--- | :--- |
| **Application & DI** | `com.example`, `com.example.di` | `ClipVaultApplication.kt`, `AppContainer.kt` (`DefaultAppContainer`) | Process-scoped lazy dependency graph; configures Coil `ImageLoader` (`RGB_565`, 15% RAM cache, 32 MB disk cache). |
| **Entry Points** | `com.example`, `com.example.data.quickbubble` | `MainActivity.kt`, `QuickBubbleOverlayService.kt`, `QuickBubbleCaptureActivity.kt`, `QuickPasteAccessibilityService.kt`, `QuickBubbleBootReceiver.kt` | Activity host, floating overlay FGS, Android 10+ clipboard focus trampoline, on-demand paste accessibility bridge, boot restart receiver. |
| **Local Database** | `com.example.data.local` | `ClipVaultDatabase.kt` (v2), `ClipDao.kt`, `CollectionDao.kt`, `ClipEntity.kt`, `CollectionEntity.kt`, `ClipVaultConverters.kt` | Room SQLite (`clipvault.db`), `MIGRATION_1_2` (`index_clips_updated_at`), non-destructive schema evolution. |
| **Preferences & File Storage** | `com.example.data.preferences`, `com.example.data.repository` | `UserPreferencesRepository.kt`, `QuickBubblePreferencesRepository.kt`, `PowerToolsRepository.kt`, `ClipRepository.kt`, `ClipImageStorage.kt` | Shared Preferences DataStore (`clipvault_preferences`), synchronous startup `SharedPreferences` mirror (`clipvault_startup_snapshot`), local image files (`filesDir/clip_images/`). |
| **System Services & Security** | `com.example.data.clipboard`, `com.example.data.security`, `com.example.data.branding` | `ClipboardCaptureEngine.kt`, `BiometricLockHelper.kt`, `AndroidLauncherIconController.kt`, `OverlayPermissionHelper.kt`, `QuickBubbleCoordinator.kt` | Clipboard read/write + Android 13+ `EXTRA_IS_SENSITIVE`, BiometricPrompt integration, 15-alias launcher icon switching, overlay permission & runtime status state holder. |
| **Pure-Kotlin Domain Engines** | `com.example.domain.*` | `QuickBubbleGeometryEngine.kt`, `QuickBubbleModels.kt`, `SpringPhysicsSolver.kt`, `FluidPhysicsEngine.kt`, `ContentClassifier.kt`, `SensitiveDataDetector.kt`, `SpotlightSearchEngine.kt`, `PowerToolsEngine.kt`, `ClipMergeEngine.kt`, `TextTransformEngine.kt`, `BackupSerializer.kt` | Pure-JVM testable algorithms for overlay geometry, closed-form spring physics, content classification, sensitive-data detection, fuzzy spotlight search, auto-rules, merge/transform, and JSON backup. |
| **State Holders** | `com.example.ui.state` | `ClipVaultViewModel.kt` (982 lines), `ClipVaultUiState.kt` (228 lines), `SafeSaveableSavers.kt` | Primary UI state pipeline (`combine` of 5 Room flows + 5 DataStore flows + local UI state), one-shot events, Bundle-safe `Saver` utilities (`16,384`-char cap). |
| **Primary App UI** | `com.example.ui.navigation`, `com.example.ui.screens.*`, `com.example.ui.design`, `com.example.ui.theme` | `ClipVaultApp.kt`, `HomeScreen`, `CollectionsScreen`, `ToolsScreen`, `SettingsScreen`, `VaultLockOverlay`, `ExpressiveFloatingDock.kt`, `ExpressiveAtmosphere.kt`, `SwipeableExpressiveClipCard.kt`, `SpringAnimationLibrary.kt` | Material 3 Expressive adaptive shell, bottom floating dock / rail, swipeable clip cards, spotlight search overlay, theme & typography system. |
| **Overlay UI** | `com.example.ui.quickbubble` | `QuickBubbleFloatingRoot.kt` (748 lines), `QuickBubbleWorkspacePanel.kt` (997 lines), `QuickBubbleClipRow.kt` (905 lines), `QuickBubbleDismissTarget.kt` (155 lines) | Collapsed floating orb, fixed bottom-pocket expanded workspace, swipeable/editable clip rows, magnetic bottom dismiss drop zone. |

---

## 3. Data Persistence & Dependency Graph

### 3.1 Storage Subsystems
1. **Room SQLite (`clipvault.db`, version 2)** — `ClipVaultDatabase.kt`:
   - Tables: `ClipEntity`, `CollectionEntity`.
   - Migrations: `MIGRATION_1_2` creates index `index_clips_updated_at` on `clips(updatedAt)`. No `.fallbackToDestructiveMigration()` is present.
   - `exportSchema = false` (schema JSON is not written to disk).
2. **Preferences DataStore (`clipvault_preferences`)**:
   - Single `Context.clipVaultDataStore` singleton (`preferencesDataStore(name = "clipvault_preferences")`) shared by:
     - `UserPreferencesRepository` (theme mode, seed palette, surface style, capture toggles, retention, app lock, reduced motion, launcher icon mode).
     - `QuickBubblePreferencesRepository` (enabled, dockedEdge, verticalFraction, panelOpacity, compactRows, autoCollapse, autoStartOnBoot, hideWhileInClipVault, directPasteMode, etc.).
     - `PowerToolsRepository` (JSON-serialized templates, auto-rules, custom tags, and clip revision history via Moshi).
3. **Startup Snapshot Mirror (`clipvault_startup_snapshot` `SharedPreferences`)** — `UserPreferencesRepository.kt`:
   - Written asynchronously on every DataStore preference update (`persistStartupSnapshot`) and read synchronously in `<0.2ms` during `MainActivity.onCreate()` via `readInitialPreferences()` so initial window background/contrast is known before first frame without blocking on DataStore coroutines.
4. **Local Binary & Cache Storage**:
   - Saved clip images: `context.filesDir/clip_images/` managed by `ClipImageStorage` with canonical-path containment verification on delete.
   - Coil image cache: `context.cacheDir/image_cache` capped at 32 MB disk and 15% memory cache, decoding in `Bitmap.Config.RGB_565` (no hardware bitmaps in overlay contexts where needed) with 160ms crossfade.

### 3.2 Reactive State Pipeline (`ClipVaultViewModel`)
`ClipVaultViewModel` constructs `uiState: StateFlow<ClipVaultUiState>` using nested `combine(...)` chains across:
- **Room flows (5)**: `observeActiveClips()`, `observeTrashedClips()`, `observeCollections()`, `observeStorageStats()`, `observeRecentClips(limit)`.
- **DataStore flows (5)**: `UserPreferencesRepository.preferences`, plus 4 flows from `PowerToolsRepository` (templates, rules, tags, revisions).
- **Local `MutableStateFlow`s**: `searchQuery`, `selectedTab`, `activeFilter`, `selectedClipIds`, `editingClipId`, `isLocked`, `autoCapturedCount`, etc.
- Downstream `map` computes derived filtered lists, grouped sections, and `isLoading = false` on `Dispatchers.Default` (`flowOn(Dispatchers.Default)`), converted to `StateFlow` via `.stateIn(viewModelScope, SharingStarted.Eagerly, ClipVaultUiState(isLoading = true))`.

### 3.3 Manual DI Container (`DefaultAppContainer`)
All core repositories, database DAOs, engines, and controllers are instantiated lazily via Kotlin `by lazy` on `DefaultAppContainer` (`AppContainer.kt:1-153`). Note that `QuickBubbleCoordinator` holds process-wide `MutableStateFlow<QuickBubbleRuntimeState>` bridging `MainActivity`, `QuickBubbleOverlayService`, and `QuickPasteAccessibilityService`.

---

## 4. Architectural Weaknesses & Technical Risks

| ID | Risk Area | Verified Code Location | Impact |
| :--- | :--- | :--- | :--- |
| **ARCH-01** | **Eager background Flow collection in `ViewModel` and `OverlayService`** | `ClipVaultViewModel.kt:128-133, 289-298`; `QuickBubbleOverlayService.kt:216-240, 420-435` | `SharingStarted.Eagerly` and permanent `ON_RESUME` lifecycle keep 10+ Room/DataStore flows active even when `MainActivity` is backgrounded or Quick Bubble is hidden (`View.GONE`). |
| **ARCH-02** | **Dual state/window ownership in `QuickBubbleOverlayService` (1,690-line God Service)** | `QuickBubbleOverlayService.kt:1-1690` | Combines FGS lifecycle, `WindowManager` layout, raw `MotionEvent` physics, `ValueAnimator` snapping, IME tracking, Room CRUD, clipboard capture, and Compose hosting in one 1,690-line class — high regression blast radius. |
| **ARCH-03** | **Large monolithic UI files (>500-line guideline exceeded)** | `ClipVaultViewModel.kt` (982 lines), `QuickBubbleWorkspacePanel.kt` (997 lines), `QuickBubbleClipRow.kt` (905 lines), `SpringAnimationLibrary.kt` (917 lines), `QuickBubbleFloatingRoot.kt` (748 lines), `MainActivity.kt` (564 lines) | Reduces modularity and increases cognitive load and merge/edit risk during maintenance. |
| **ARCH-04** | **Stale Compose closure & ignored preference updates across Activity ↔ Service boundary** | `MainActivity.kt:182` (`BUG-01`); `QuickBubbleOverlayService.kt:326-332` (`BUG-02`); `QuickBubbleOverlayService.kt:216-225, 373` (`BUG-03`) | Changing Quick Bubble settings while the service runs either reads stale `bubblePrefs` in `MainActivity` or is ignored by `initializedPos` in `QuickBubbleOverlayService`; cold overlay attach flashes default coordinates/theme. |
| **ARCH-05** | **Room `exportSchema = false` & unverified future migrations** | `ClipVaultDatabase.kt:17` | Prevents automated schema-diff validation via Room's `MigrationTestHelper` when evolving from v2 to v3+. |
| **ARCH-06** | **Release R8 minification disabled** | `app/build.gradle.kts:46` (`isMinifyEnabled = false`) | Ships unshrunk bytecode (including full `material-icons-extended` DEX footprint) and disables R8 dead-code/inline optimizations in release builds. |
| **ARCH-07** | **JSON blobs stored in Preferences DataStore (`PowerToolsRepository`)** | `PowerToolsRepository.kt` sharing `clipvault_preferences` | Growing clip revision histories, templates, and tags serialize/deserialize full JSON strings on every DataStore write to the same file as UI settings, risking write amplification and larger preference payloads over long-term usage. |
| **ARCH-08** | **Main-thread synchronous IPC & classification calls** | `AndroidLauncherIconController.kt:101-125` (`BUG-13`), `QuickBubbleOverlayService.kt:500-506` (`BUG-09`) | 15 synchronous `PackageManager` IPC calls on `onStop()` and main-thread regex classification during Quick Bubble inline edit risk main-thread stalls/ANRs on slow storage or low-end devices. |

---

## 5. Measurable Acceptance Criteria

1. **Offline & Privacy Guarantee**: Zero network permissions in merged `AndroidManifest.xml`; zero cloud SDK dependencies active in `releaseRuntimeClasspath`; zero clipboard payloads emitted to `Log.*`.
2. **Data Integrity**: `ClipVaultDatabase` uses explicit versioned `Migration` objects with `exportSchema = true` and zero `.fallbackToDestructiveMigration()` calls; all `ClipImageStorage` deletions pass canonical directory containment checks.
3. **State Synchronization**: Any preference edit made in `MainActivity` (`dockedEdge`, `verticalFraction`, reset position, theme, opacity) reflects in a running `QuickBubbleOverlayService` within **≤ 1 frame (≤ 16.6ms at 60Hz / ≤ 8.3ms at 120Hz)** without requiring service restart.
4. **Lifecycle-Bound Collection**: Backgrounded `MainActivity` cancels Room/DataStore upstream subscriptions within `5,000ms` (`SharingStarted.WhileSubscribed(5_000)`), and hidden Quick Bubble overlays pause non-essential UI collectors while keeping lightweight state sync intact.
5. **Release Build Hygiene**: `LeakCanary` absent from `releaseRuntimeClasspath` (currently **VERIFIED**); target release APK/AAB passes R8 verification with `isMinifyEnabled = true` and validated ProGuard keep rules (currently **NOT YET ENABLED**).

---

## 6. Missing Information & Unverified Assumptions

- **Release APK/AAB Size & DEX Count**: Not measured in this documentation pass (especially impact of `androidx-compose-material-icons-extended` with `isMinifyEnabled = false`).
- **Large Vault Scaling (>1,000 clips + long revision histories)**: Actual DataStore JSON read/write latency in `PowerToolsRepository` and SQLite query plans under 1,000–5,000 clips have not been profiled on physical hardware.
- **Process Death & State Restoration**: Restoration of `ClipVaultViewModel` + `SafeSaveableSavers` (`MAX_BUNDLE_SAVED_TEXT_CHARS = 16_384`) under aggressive OS process kill (`adb shell am kill`) has not been verified on a physical device.
- **Multi-Window / Foldable / Tablet Layout Verification**: Adaptive layouts (`ClipVaultApp`) have not been visually inspected on physical Medium/Expanded form factors inside this cloud container (no emulator/ADB available).
