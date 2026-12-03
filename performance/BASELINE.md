# PHASE 1 — COMPLETE CODEBASE INTELLIGENCE AUDIT & BASELINE REPORT
**Application**: ClipVault (`com.aistudio.clipvault.kvxrmp`)  
**Stage**: Phase 1 — Codebase Intelligence Audit & Baseline Measurements (Pre-Implementation Gate)

---

## 1. Detected Technology Stack & Architecture Inventory

| Dimension | Detected Implementation in ClipVault |
| :--- | :--- |
| **Programming Language** | 100% Kotlin (`2.4.21`, JVM target 11) |
| **UI Framework** | 100% Jetpack Compose (`composeBom = "2024.09.00"`, Material 3 `1.3.x`, Material Icons Extended) + Custom `ComposeView` hosted in `WindowManager` (`QuickBubbleOverlayService`) |
| **Android Architecture** | 100% Offline-First Single-Activity MVVM (`MainActivity` -> `ClipVaultViewModel` -> `ClipRepository` / `UserPreferencesRepository` / `PowerToolsRepository` -> Room / DataStore) |
| **Build & AGP Version** | Android Gradle Plugin (AGP) `9.1.1`, KSP `2.4.21-1.0.28` |
| **SDK Levels** | `minSdk = 24` (Android 7.0), `targetSdk = 36`, `compileSdk = 36` |
| **Navigation Architecture** | Custom state-driven 5-tab architecture (`ClipVaultDestination`: `HOME`, `FAVORITES`, `COLLECTIONS`, `TOOLS`, `SETTINGS`) inside `ClipVaultApp.kt` with `AnimatedContent`, `SaveableStateHolder`, and `BackHandler` + modal sheets (`ModalBottomSheet`) |
| **State Management** | `ClipVaultViewModel` combining sliced reactive streams (`VaultDataSlice`, `FilterAndPrefsSlice`, `PowerToolsSlice`, `SelectionAndNoticeSlice`) into `StateFlow<ClipVaultUiState>`, collected via `collectAsStateWithLifecycle()` |
| **Database & Storage** | Room SQLite (`2.7.0`, schema `version = 2`, non-destructive `MIGRATION_1_2`, `exportSchema = true`), Preferences DataStore (`1.1.7`), and synchronous `SharedPreferences` startup snapshot (`clipvault_startup_snapshot`, `clipvault_quick_bubble_prefs`) |
| **Background Services** | `QuickBubbleOverlayService` (`Service` with `WindowManager` `TYPE_APPLICATION_OVERLAY` + foreground notification when active) and `ClipVaultDirectPasteAccessibilityService` (`AccessibilityService` for direct paste into focused fields) |
| **Image Loading Library** | Coil Compose (`io.coil-kt:coil-compose:2.7.0`) |
| **Serialization & Utilities** | Moshi KSP (`1.15.2`), ZXing Core (`3.5.3` for offline QR generation), AndroidX Biometric (`1.1.0`), Core Splashscreen (`1.2.0`), ProfileInstaller (`1.4.1`) |
| **Diagnostics & Profiling** | LeakCanary (`com.squareup.leakcanary:leakcanary-android:2.14`, `debugImplementation` only), Compose Compiler Metrics (`app/build/compose_compiler/`) |
| **Dependency Injection** | Manual lazy Constructor DI via `DefaultAppContainer` (`app/src/main/java/com/example/di/AppContainer.kt`) — zero reflection/Hilt startup overhead |

---

## 2. Current Baseline Measurements (Verified in Cloud Build Container)

### 2.1 Compose Compiler Stability & Skippability Baseline
Source: `app/build/compose_compiler/debug/app-module.json`
- **Total Composables**: `1,340`
- **Restartable Composables**: `1,334`
- **Skippable Composables**: `740` (Note: Many wrapper/slot-lambda composables that take `@Composable` content or return values are intentionally non-skippable or inline; Strong Skipping Mode is active).
- **Memoized Lambdas**: `1,377 / 1,377` (**100.0%**)
- **Effectively Stable Classes**: `214 / 268` (**79.9%**)
  - `explicitlyStableClasses`: `30`
  - `inferredStableClasses`: `184`
  - `inferredUnstableClasses`: `38` (primarily stateful repositories, engines, services, `AppContainer`, and mutable state holders that are not passed into leaf item composables)
  - `inferredUncertainClasses`: `16`
- **Composable Argument Stability**:
  - `knownStableArguments`: `21,402` (**98.9%**)
  - `knownUnstableArguments`: `64`
  - `unknownStableArguments`: `174`
- **Active Compose Compiler Flags**:
  - `StrongSkipping`: `true`
  - `IntrinsicRemember`: `true`
  - `OptimizeNonSkippingGroups`: `true`
  - `PausableComposition`: `true`

### 2.2 Release R8 & ART Baseline Profile Metrics
Source: Verified via `:app:minifyReleaseWithR8` and `:app:compileReleaseArtProfile`
- **Minified Release DEX (`app/build/intermediates/dex/release/minifyReleaseWithR8/classes.dex`)**: `5.1 MB` (single DEX file; down from ~16+ MB unminified debug DEX).
- **Compiled Binary ART Baseline Profile (`baseline.prof` + `baseline.profm`)**: `12 KB` (`11,132 bytes` + `1,069 bytes`).
- **Release R8 Configuration**: `isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-android-optimize.txt` + `app/proguard-rules.pro`.

### 2.3 Pure-JVM Unit Test & Micro-Benchmark Baseline
Source: Verified via `gradle :app:testDebugUnitTest` (19 test classes, 100% passing):
- **Spotlight Search across 2,000 Clips (`PerformanceBenchmarkTest`)**: `~6.8 ms` avg/query (50 queries in `342 ms`)
- **Deduplication Engine across 5,000 Clips (`PerformanceBenchmarkTest`)**: `~128 ms` total scan
- **Smart Auto-Tag Engine across 1,000 Clips (`PerformanceBenchmarkTest`)**: `~54 ms` (`0.054 ms`/clip)
- **Spring Physics Solver 10,000 120Hz Frames (`PerformanceBenchmarkTest`)**: `~4.1 ms` (`0.41 µs`/frame)

---

## 3. Complete 20-Category Performance Map of ClipVault

Below is the exhaustive audit across all 20 required performance categories, distinguishing **Evidence-Backed Bottlenecks** (with exact file paths and line numbers) from **Already-Optimized Areas** and **Hardware-Dependent Hypotheses**.

### Category 1: Unnecessary Rendering & Duplicate Clipping Layers
- **[DIRECT EVIDENCE — BOTTLENECK] Duplicate `RenderNode` Clipping in `ClipCardItem.kt` & `QuickBubbleClipRow.kt`**:
  - In `app/src/main/java/com/example/ui/components/ClipCardItem.kt` (lines 179 & 221–222), the root modifier applies `.clip(cardShape)` and immediately wraps a Material 3 `Surface(shape = cardShape)`. Because `Surface` internally applies `.clip(shape)`, every visible clip card records two nested outline-clip layers.
  - The same duplicate clipping exists in `app/src/main/java/com/example/ui/quickbubble/QuickBubbleClipRow.kt` (lines 206 & 216): `Surface(shape = RoundedCornerShape(16.dp), modifier = Modifier...clip(RoundedCornerShape(16.dp)))`.

### Category 2: Expensive UI Operations on the Main Thread
- **[DIRECT EVIDENCE — BOTTLENECK] Synchronous ZXing QR Bitmap Allocation During Composition (`ClipboardToolsScreen.kt`)**:
  - In `app/src/main/java/com/example/ui/screens/tools/ClipboardToolsScreen.kt` (lines 835–843), `QrGeneratorPanel` executes `remember(text, fgColor, bgColor) { generator.generate(content = text, sizePx = 560, ...) }` synchronously inside Composition on the Main Thread on every character typed.
  - `QrCodeBitmapGenerator.generate()` encodes a ZXing `BitMatrix`, allocates a `313,600`-element `IntArray` (`560 × 560 × 4 bytes = 1.25 MB`), runs a nested `560 × 560` pixel loop, and calls `Bitmap.createBitmap(...)` on the UI thread per keystroke.
- **[DIRECT EVIDENCE — BOTTLENECK] Synchronous Text Analysis, Regex, Diff & Hashing During Composition (`ClipboardToolsScreen.kt` & `DevUtilitiesPanels.kt`)**:
  - `InspectAndExtractPanel` (`ClipboardToolsScreen.kt` lines 505–507): calls `engine.analyzeText(text)`, `engine.extractUrls(text)`, and `engine.extractEmails(text)` synchronously in `remember(text)` on every keystroke.
  - `TextComparePanel` (`ClipboardToolsScreen.kt` line 748): calls `engine.diffTexts(leftText, rightText)` (LCS matrix diff) synchronously in `remember(leftText, rightText)` on every keystroke.
  - `CodecAndHashPanel` (`DevUtilitiesPanels.kt` line 125): calls `engine.computeHashes(text)` (computes 4 cryptographic digests: SHA-256, SHA-512, SHA-1, MD5) synchronously in `remember(text)` on every keystroke in Hash mode.
  - `RegexTesterPanel` (`DevUtilitiesPanels.kt` lines 332–369): runs `engine.evaluateRegex(...)` and builds `AnnotatedString` spans synchronously in `remember(...)` on every keystroke in pattern or sample text.
  - `MarkdownPreviewPanel` (`DevUtilitiesPanels.kt` line 495): runs `engine.parseMarkdown(text)` synchronously on every keystroke **even when `previewMode == false`** (while the user is in the raw text editor mode and the parsed blocks are not even displayed!).

### Category 3: Excessive Recomposition or Scope Coupling
- **[DIRECT EVIDENCE — BOTTLENECK] Root Activity Recomposition on Every Search Keystroke or Selection Toggle (`MainActivity.kt`)**:
  - In `app/src/main/java/com/example/MainActivity.kt` (line 111), `val uiState by viewModel.uiState.collectAsStateWithLifecycle()` is collected at the root of `setContent`.
  - Because `uiState` emits a new `ClipVaultUiState` on every search keystroke (`searchQuery`), clip selection toggle (`selectedClipIds`), or toast notice (`transientNotice`), the entire `MainActivity` root scope recomposes on every emission—even though `MainActivity` only needs lock state, theme preferences, and passes state to `SettingsScreen`.
- **[DIRECT EVIDENCE — BOTTLENECK] `ExpressiveHeroVaultCard` Full-List Iteration on Every Clip Update (`ExpressiveAtmosphere.kt`)**:
  - In `app/src/main/java/com/example/ui/design/ExpressiveAtmosphere.kt` (lines 273–289), `typeCounts` iterates over `clips` and allocates a filtered `List<Triple<Int, String, Color>>` inside `remember(clips)`.

### Category 4: Main-Thread Blocking & System IPC Risks
- **[DIRECT EVIDENCE — BOTTLENECK] Synchronous Clipboard URI Coercion on UI Thread (`MainActivity.kt` & `ClipboardCaptureEngine.kt`)**:
  - In `MainActivity.kt` (line 402), `readClipboardText = { appContainer.clipboardEngine.readCurrentClipboard()?.text }` is passed as a synchronous lambda to `ClipboardToolsScreen.kt` (line 206).
  - Inside `ClipboardCaptureEngine.readCurrentClipboard()` (line 116), if a clipboard item has no literal text or HTML, `item.coerceToText(appContext)` is called synchronously. If the clipboard holds a `content://` URI, `coerceToText` opens a `ContentResolver` stream on the calling thread (Main Thread).
- **[VERIFIED CLEAN] DataStore & Startup Preferences**:
  - Zero `runBlocking` calls exist anywhere in `app/src/main/`. Cold-start theme and lock checks use synchronous `SharedPreferences` snapshots (`readStartupSnapshot()`).

### Category 5: Expensive Database Queries & Redundant Table Invalidation
- **[DIRECT EVIDENCE — HIGH-IMPACT BOTTLENECK] Overflow-Page Full Table Scan in `ClipDao.observeVaultStats()` (`ClipDao.kt`)**:
  - In `app/src/main/java/com/example/data/local/ClipDao.kt` (lines 89–96):
    ```sql
    SELECT COUNT(*) AS totalClips, ...,
           COALESCE(SUM(LENGTH(content) + LENGTH(title) + 128), 0) AS approxStorageBytes
    FROM clips WHERE is_deleted = 0
    ```
  - Because `observeVaultStats()` is an active Room `Flow` in `ClipVaultViewModel`, **every single clip insert, copy, pin, favorite, or edit** invalidates the `clips` table and re-runs this query.
  - Using `LENGTH(content)` forces SQLite to read every overflow page for large text clips across the entire vault on every mutation, whereas `clips` already has an inline `character_count` column (`SUM(character_count + LENGTH(title) + 128)`).
- **[DIRECT EVIDENCE — BOTTLENECK] Redundant Complex Multi-Join Queries for Pinned & Favorite Streams (`ClipRepository.kt` & `ClipDao.kt`)**:
  - `ClipVaultViewModel` observes `observeFilteredClips`, `observePinnedClips`, and `observeFavoriteClips` simultaneously.
  - In `ClipRepository.kt` (lines 72–97), both `observePinnedClips("")` and `observeFavoriteClips("", SortOption.NEWEST_FIRST)` call `clipDao.observeFilteredClips(...)`, which executes a `LEFT JOIN collections` and a 5-branch `CASE WHEN` `ORDER BY` with `LOWER(c.content) LIKE '%' || LOWER(:query) || '%'` on every single clip table change—even when `query` is empty!
  - Adding dedicated fast-path indexed queries in `ClipDao` (`observePinnedClipsFast()` and `observeFavoriteClipsFast()`) when `query.isBlank()` avoids redundant `LOWER(...) LIKE` and 5-branch `CASE` evaluations on every clip mutation.

### Category 6: Excessive Object Allocations & GC Pressure
- **[DIRECT EVIDENCE — BOTTLENECK] Per-Emission `smartTagsById` Map Re-allocation (`ClipVaultUiState.kt`)**:
  - In `app/src/main/java/com/example/ui/state/ClipVaultUiState.kt` (lines 67–69):
    ```kotlin
    private val smartTagsById: Map<String, SmartTag> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        smartTags.associateBy { it.id }
    }
    ```
  - Because `smartTagsById` is declared inside the `ClipVaultUiState` `data class` body (not as a constructor parameter), every `ClipVaultUiState` construction or `.copy()` allocates a new `Lazy` instance and rebuilds the `Map<String, SmartTag>` the first time `resolveSmartTags()` is called by any visible `ClipCardItem`—even when `smartTags` did not change!
- **[DIRECT EVIDENCE — BOTTLENECK] Per-Item Uncached Allocations in `ClipCardItem.kt` & `QuickBubbleClipRow.kt`**:
  - `ClipCardItem.kt` line 126: `val typeVisual = clipTypeVisual(clip.type)` allocates a `ClipTypeVisual` object on every card recomposition without `remember(clip.type)`.
  - `ClipCardItem.kt` line 339 & `QuickBubbleClipRow.kt` line 387: `formatRelativeTimestamp(clip.updatedAt)` runs `System.currentTimeMillis()` and string formatting on every card recomposition without `remember(clip.updatedAt)`.
  - `ClipCardItem.kt` lines 199–205: `customActions = listOf(...)` allocates a 5-element `ArrayList` and 5 action closures for every visible card on every semantics pass.
- **[DIRECT EVIDENCE — BOTTLENECK] Per-Frame Native `Path` & `PathMeasure` Allocations in `FluidAnimatedCheckmarkCanvas` (`FluidMicroInteractions.kt`)**:
  - In `app/src/main/java/com/example/ui/design/FluidMicroInteractions.kt` (lines 526–549), `Path()`, `PathMeasure()`, and `Path()` (`segment`) are allocated **inside the `Canvas` draw lambda on every animation frame**.

### Category 7: Memory Leaks & Lifecycle Hygiene
- **[VERIFIED CLEAN]**
  - `ClipboardCaptureEngine` registers `ClipboardManager.OnPrimaryClipChangedListener` using `appContext` (`ApplicationContext`).
  - `QuickBubbleOverlayService` uses a custom `OverlayLifecycleOwner` that properly transitions to `Lifecycle.State.DESTROYED`, cancels `serviceScope`, unregisters `ComponentCallbacks`, and removes the `ComposeView` from `WindowManager` in `onDestroy()`.
  - LeakCanary `2.14` is wired as `debugImplementation` only.

### Category 8: Unnecessary Background Work
- **[VERIFIED CLEAN]**
  - No polling loops, periodic wake locks, or unnecessary background services exist.
  - `QuickBubbleOverlayService` idle timer (`scheduleIdleFade()`) runs a single `delay()` job only when the bubble is collapsed and idle, and cancels immediately on interaction or expansion.

### Category 9: Redundant Network Operations
- **[VERIFIED N/A — 100% OFFLINE-FIRST]**
  - ClipVault has zero network permissions (`INTERNET` is not declared in `AndroidManifest.xml`) and performs zero network requests.

### Category 10: Inefficient Navigation & Screen Transitions
- **[VERIFIED CLEAN WITH MINOR OPTIMIZATION OPPORTUNITY]**
  - `ClipVaultApp.kt` uses `SaveableStateHolder` across the 5 primary destinations so scroll positions and transient state survive tab switches without keeping hidden tabs actively composed in the tree.
  - `ExpressiveFloatingNavigationDock` (`ExpressiveFloatingDock.kt` lines 264–272) runs `Modifier.onPlaced` on all 5 dock tabs and creates a `DockSlotBounds` instance to compare against `slotBounds[dest]` before mutating `mutableStateMapOf`. Comparing raw float primitives (`leftPx`, `widthPx`) before allocating `DockSlotBounds` avoids 5 object allocations per layout pass.

### Category 11: Expensive Animations
- **[DIRECT EVIDENCE — BOTTLENECK]**
  - `FluidAnimatedCheckmarkCanvas` (`FluidMicroInteractions.kt` lines 526–549) allocates `Path` and `PathMeasure` per frame (detailed in Category 6).
- **[VERIFIED OPTIMIZED]**
  - `ExpressiveAmbientBackdrop` (`ExpressiveAtmosphere.kt`) is static by default (`animateOrbs = false`), avoiding continuous infinite animation battery drain.
  - `QuickBubbleOverlayRoot` (`QuickBubbleFloatingRoot.kt` lines 619–626) reads `expansionProgressState.value` exclusively inside `Modifier.graphicsLayer`, avoiding recomposition during workspace open/close spring transitions.

### Category 12: Large or Inefficient Images
- **[DIRECT EVIDENCE — BOTTLENECK] Unbounded `AsyncImage` Requests in Clip Lists (`ClipCardItem.kt` & `QuickBubbleClipRow.kt`)**:
  - In `ClipCardItem.kt` (lines 363–370), `AsyncImage(model = clip.imageUri, ...)` passes a raw String URI for a `128.dp`-tall thumbnail card without an explicit `ImageRequest.Builder(context).data(clip.imageUri).size(...)` bound.
  - In `QuickBubbleClipRow.kt` (lines 347–356), `AsyncImage(model = model, ...)` renders inside a `38.dp` squircle box without an explicit pixel `Size` bound on the `ImageRequest`.
  - Providing explicit bounded `ImageRequest` pixel dimensions ensures Coil downsamples immediately via `BitmapFactory.Options.inSampleSize` without waiting for layout or decoding oversized bitmaps during fast scrolling.

### Category 13: Excessive Dependency Overhead
- **[VERIFIED CLEAN]**
  - `app/build.gradle.kts` comments out unused Compose Google Fonts and Play Services dependencies.
  - Release APK uses R8 full mode (`isMinifyEnabled = true`, `isShrinkResources = true`), producing a compact `5.1 MB` single `classes.dex`.

### Category 14: Startup Bottlenecks
- **[VERIFIED OPTIMIZED WITH MINOR IMPROVEMENT OPPORTUNITY]**
  - `ClipVaultApplication.onCreate()` only initializes a lazy `DefaultAppContainer(this)` (no eager DB/DataStore creation).
  - `MainActivity.onCreate()` uses synchronous `SharedPreferences` startup snapshot (`readStartupSnapshot()`) and bounds the splash screen pre-draw gate to `280 ms` (`SystemClock.uptimeMillis() - activityCreateStartUptimeMs < 280L`).
  - **Minor Opportunity**: `MainActivity.onCreate()` calls `refreshSystemPermissionStates()` (line 95), and `onResume()` immediately calls `refreshSystemPermissionStates()` again (line 554) during initial launch, querying `Settings.Secure.getString(contentResolver, ENABLED_ACCESSIBILITY_SERVICES)` twice during cold start. Skipping the redundant `onCreate()` call (since `onResume()` always runs before the window becomes interactive) shaves one synchronous `Settings.Secure` Binder call off `MainActivity.onCreate()`.

### Category 15: Inefficient State Updates
- **[DIRECT EVIDENCE — BOTTLENECK]**
  - `ClipVaultUiState` recreates `smartTagsById` on every state copy (Category 6).
  - `MainActivity` collects the entire `ClipVaultUiState` at the root `setContent` level (Category 3).

### Category 16: Unnecessary Disk Operations
- **[DIRECT EVIDENCE — BOTTLENECK]**
  - `ClipDao.observeVaultStats()` forces SQLite overflow-page disk reads via `SUM(LENGTH(content))` on every clip table mutation (Category 5).

### Category 17: Battery-Intensive Operations
- **[VERIFIED CLEAN AFTER PRIOR AMBIENT FIX + DATABASE FIX NEEDED]**
  - Infinite ambient canvas animations are disabled by default (`animateOrbs = false`).
  - Eliminating the redundant SQLite queries (Category 5) and off-loading Tools Studio per-keystroke computations with cancellation (Category 2) will directly reduce CPU wake time during active clipboard usage.

### Category 18: UI Thread Contention
- **[DIRECT EVIDENCE — BOTTLENECK]**
  - Per-keystroke main-thread QR bitmap generation (`560×560`), regex evaluation, LCS text diffing, cryptographic hashing (MD5/SHA-1/SHA-256/SHA-512), and Markdown parsing in Tools Studio (`ClipboardToolsScreen.kt` and `DevUtilitiesPanels.kt`).

### Category 19: Expensive Layout Calculations & Non-Lazy Multi-Row Rendering
- **[DIRECT EVIDENCE — BOTTLENECK] Non-Lazy Rendering of Arbitrary-Length Diff Lines (`ClipboardToolsScreen.kt`)**:
  - In `app/src/main/java/com/example/ui/screens/tools/ClipboardToolsScreen.kt` (lines 799–820), `TextComparePanel` renders `diff.lines.forEach { line -> ... }` directly inside a standard `Column`. When comparing two 500-line clips, Compose creates and measures up to 1,000 `Row` + `Text` nodes synchronously in a single frame inside the outer `verticalScroll` column. Capping inline rendered diff lines with a fast "Show More / Copy Full Diff" window prevents catastrophic layout stalls on large text diffs.

### Category 20: WindowManager Overlay & Touch Pipeline Latency
- **[VERIFIED OPTIMIZED IN `QuickBubbleOverlayService.kt`]**
  - `QuickBubbleOverlayService` already coalesces `WindowManager.updateViewLayout()` calls to VSYNC via `Choreographer.FrameCallback` (`scheduleFrameCoalescedWindowUpdate()`, lines 203–223) and mutates `bubbleLayoutParams.x`/`y` in-place with zero per-frame `LayoutParams` allocations.

---

## 4. Evidence vs. Hypothesis Classification

### 4.1 Recommendations Supported by Direct Code & Compiler Evidence (100% Confirmed)
1. **Replace `SUM(LENGTH(content))` with `SUM(character_count)` in `ClipDao.observeVaultStats()`** (`ClipDao.kt:94`) — directly eliminates SQLite overflow-page reads across all clips on every table write.
2. **Add fast-path indexed queries `observePinnedClipsFast()` and `observeFavoriteClipsFast()` in `ClipDao.kt`** (`ClipRepository.kt:75,90`) — directly eliminates 2 redundant `LEFT JOIN` + 5-branch `CASE` + `LOWER(content) LIKE` SQLite queries on every clip mutation when search is blank.
3. **Precompute `smartTagsById` in `PowerToolsSlice` and pass it into `ClipVaultUiState`** (`ClipVaultUiState.kt:67`, `ClipVaultViewModel.kt:200`) — directly eliminates `Map<String, SmartTag>` rebuilds on every search keystroke or selection toggle.
4. **Decouple `MainActivity` root state observation from full `ClipVaultUiState` emissions** (`MainActivity.kt:111`) — directly prevents root Activity recomposition on search typing and clip selection changes.
5. **Memoize `clipTypeVisual`, `formatRelativeTimestamp`, and accessibility `customActions`, remove duplicate `.clip(cardShape)`, and bound `AsyncImage` pixel size in `ClipCardItem.kt` & `QuickBubbleClipRow.kt`** — directly eliminates per-card object allocations, duplicate `RenderNode` clipping layers, and oversized thumbnail bitmap decodes during list scrolling.
6. **Cache `Path` and `PathMeasure` in `FluidAnimatedCheckmarkCanvas`** (`FluidMicroInteractions.kt:526`) — directly eliminates 3 native Skia path/measure allocations per animation frame.
7. **Offload QR Bitmap Generation (`560×560`), Text Analysis, LCS Diffing, Cryptographic Hashing, Regex Evaluation, and Inactive Markdown Parsing off the Main Thread in Tools Studio** (`ClipboardToolsScreen.kt`, `DevUtilitiesPanels.kt`) and bound inline diff line rendering — directly eliminates multi-millisecond to multi-hundred-millisecond UI thread blocks during typing.
8. **Remove redundant cold-start `refreshSystemPermissionStates()` in `MainActivity.onCreate()`** (`MainActivity.kt:95`) — directly saves one synchronous `Settings.Secure` IPC call during cold startup (`onResume()` already runs it before first interaction).

### 4.2 Hardware-Dependent Hypotheses (Require Physical Device Verification)
Because the AI Studio cloud build container does not have an attached physical Android display, GPU, or `adb` connection, the following outcomes are **engineering hypotheses** that must be verified on a physical 60Hz/90Hz/120Hz device using Perfetto / Android Studio Profiler / GPU Overdraw inspection:
1. **90Hz / 120Hz Frame Pacing & VSYNC Deadline Compliance**: Whether the `ClipCardItem` allocation/clipping fixes and SQLite invalidation reductions eliminate all `>8.33 ms` frame misses during rapid fling scrolling on a physical 120Hz device with 500+ clips.
2. **Cold Startup TTID / TTFD Wall-Clock Improvement**: Exact millisecond reduction in physical-device cold start from removing the duplicate `Settings.Secure` query and root Activity recomposition.
3. **RenderThread & GPU Overdraw Reduction**: Exact GPU overdraw ratio improvement from removing duplicate `.clip(cardShape)` layers on `ClipCardItem` and `QuickBubbleClipRow`.
