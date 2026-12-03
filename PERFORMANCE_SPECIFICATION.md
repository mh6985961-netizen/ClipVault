# ClipVault — Performance Specification & Benchmarking Protocol (`PERFORMANCE_SPECIFICATION.md`)

> **Document Status**: Source-verified baseline audit (Documentation Stage — no code modifications applied).  
> **Verification Boundary**: Cloud container metrics (Compose Compiler reports, static ANR/thread audit, pure-JVM unit tests) are **VERIFIED**. Physical-device runtime telemetry (TTID/TTFD, 90/120Hz frame pacing, GPU overdraw, PSS memory, Perfetto traces) is **NOT VERIFIED / MISSING** due to absence of ADB/emulator in AI Studio Build mode.

---

## 1. Existing vs. Intended Performance Behaviour

### Existing Behaviour (Verified in Source & Build Metrics)

#### 1.1 Cold Startup & First-Frame Readiness
- **`MainActivity.onCreate()` (`MainActivity.kt:78-105`)**:
  - Reads `appContainer.preferencesRepository.readInitialPreferences()` synchronously from `SharedPreferences` (`clipvault_startup_snapshot`) instead of blocking on DataStore (`runBlocking` is avoided).
  - Applies initial window background (`applyInitialWindowAppearance`) before and after `super.onCreate()` + `enableEdgeToEdge()`.
  - Touches `viewModel` eagerly to kick off Room + DataStore flows; if `viewModel.uiState.value.isLoading` is `true`, attaches `ViewTreeObserver.OnPreDrawListener` (`installFirstFrameReadinessGate`) bounded by `FIRST_FRAME_GATE_TIMEOUT_MS = 280L` ms to hold the first draw until initial Room/DataStore state arrives or 280ms elapses.
  - On API 31+, registers `splashScreen.setOnExitAnimationListener { it.remove() }` for immediate handoff.
- **Known Startup Gaps**:
  - `MainActivity.kt:107-108` collects `quickBubblePreferencesRepository.preferences` with default `QuickBubblePreferences()` initial value (no synchronous snapshot).
  - `QuickBubbleOverlayService.kt:216-225, 373` starts `userPrefsFlow` and `bubblePrefsFlow` with default values and attaches the overlay window before DataStore emits saved coordinates/theme (`BUG-03`).

#### 1.2 Jetpack Compose Compiler Baseline (Measured from `app/build/compose_compiler/debug/app-module.json`)
Captured from Kotlin `2.4.21` + Compose Compiler plugin (`reportsDestination` / `metricsDestination` in `app/build.gradle.kts:85-88`):

| Metric | Measured Baseline (`debug`) | Notes |
| :--- | :--- | :--- |
| `totalComposables` | **1,344** | Main `:app` module |
| `restartableComposables` | **1,338** | 99.6% restartable |
| `skippableComposables` | **740** | **55.3%** of restartable composables (44.7% non-skippable) |
| `readonlyComposables` | **0** | — |
| `knownStableArguments` | **21,395** | 98.9% of all argument sites |
| `knownUnstableArguments` | **64** | 0.29% (explicitly unstable parameters) |
| `unknownStableArguments` | **180** | 0.83% (uncertain external/generic types) |
| `effectivelyStableClasses` | **202 / 256** | 78.9% |
| `inferredUnstableClasses` | **40** | Candidate targets for `@Immutable` / `@Stable` / `ImmutableList` |
| `inferredUncertainClasses` | **14** | External or generic-parameterized classes |
| `memoizedLambdas` | **1,377 / 1,377** | 100% lambda memoization |
| Active Compiler Feature Flags | `StrongSkipping=true`, `IntrinsicRemember=true`, `OptimizeNonSkippingGroups=true`, `PausableComposition=true` | Enabled by Kotlin 2.4.21 Compose compiler |

> **Build-Artifact Quirk Observed**: `app/build.gradle.kts` writes both `:app:compileDebugKotlin` and `:app:compileDebugUnitTestKotlin` reports to the same `app/build/compose_compiler/` directory. Running `:app:testDebugUnitTest` after `compile_applet` overwrites top-level `app-classes.txt` and `app-composables.csv` with test-source reports while `debug/app-module.json` stays under `debug/`. See Section 4.1 for the clean extraction command.

#### 1.3 Main-Thread Work & Concurrency Audit
- **Good patterns already present**:
  - `ClipVaultViewModel` shifts filtering/grouping/derived state mapping onto `Dispatchers.Default` (`flowOn(Dispatchers.Default)`).
  - Backup JSON export file write (`MainActivity.kt:124`) runs inside `withContext(Dispatchers.IO)`.
  - `VaultAmbientBackdrop` (`ExpressiveAtmosphere.kt:84`) caches all `Brush` and dot/grid coordinate lists inside `Modifier.drawWithCache` (zero per-frame allocations and zero continuous animation loop).
  - `QuickBubbleOverlayService` uses a direct `WindowManager.updateViewLayout()` path during raw touch drag rather than routing drag coordinates through Compose recomposition on every `ACTION_MOVE`.
- **Verified main-thread & background waste hotspots**:
  1. `QuickBubbleOverlayService.kt:500-506` (`BUG-09`): `onUpdateClipContent` executes `contentClassifier.classify()` and `sensitiveDetector.assess()` (regex suite) synchronously on `serviceScope` (`Dispatchers.Main.immediate`).
  2. `AndroidLauncherIconController.kt:101-125` + `MainActivity.kt:543-555` (`BUG-13`): `SyncLauncherIcon` executes 15 synchronous `PackageManager.getComponentEnabledSetting()` IPC calls + `setComponentEnabledSetting()` directly on `viewModelScope` (`Dispatchers.Main.immediate`) during `onStop()`.
  3. `ClipVaultViewModel.kt:128-133, 289-298` (`BUG-10`): `SharingStarted.Eagerly` keeps 10 Room/DataStore upstream flows active indefinitely even when the app is backgrounded.
  4. `QuickBubbleOverlayService.kt:216-240, 420-435` (`BUG-10`): Permanent `Lifecycle.Event.ON_RESUME` and `.collectAsState()` keep Compose observers subscribed even when the overlay view is `View.GONE` (`hideWhileInClipVault` or paused).
  5. `app/build.gradle.kts:46`: `isMinifyEnabled = false` disables R8 optimization, inlining, and DEX/icon shrinking in release builds.

#### 1.4 Memory & Bitmap Management
- `ClipVaultApplication` (`ClipVaultApplication.kt:1-38`) configures Coil `ImageLoader` with:
  - Memory cache: `0.15` (15% of app heap)
  - Disk cache: `32 MB` at `cacheDir/image_cache`
  - Bitmap format: `Bitmap.Config.RGB_565` (50% RAM savings vs `ARGB_8888` for opaque thumbnails)
  - Crossfade: `160ms`
- `LeakCanary 2.14` is wired via `debugImplementation` only (`app/build.gradle.kts:151`) and verified absent from `releaseRuntimeClasspath`.

### Intended Performance Behaviour
- **Zero main-thread I/O, IPC, or regex classification** across both `MainActivity` and `QuickBubbleOverlayService`.
- **Zero idle background flow churn** when `MainActivity` is stopped (>5s) or Quick Bubble overlay is hidden.
- **High Compose skippability** (eliminate avoidable `inferredUnstableClasses` on hot list-row/card/overlay models so list scrolling and search filtering skip unchanged rows cleanly).
- **Smooth 90Hz/120Hz frame pacing** during vault list scrolling, swipe-to-copy/pin, Quick Bubble drag/snap, and origin-anchored panel expand/collapse.
- **R8-optimized release builds** with verified keep-rules and baseline profile consideration if cold-start TTID exceeds target on mid-tier hardware.

---

## 2. Measurable Acceptance Criteria

| Category | Metric | Target Acceptance Threshold | Current Status |
| :--- | :--- | :--- | :--- |
| **Cold Start** | Time to Initial Display (TTID, release build, mid-tier Android 13–15 device) | **≤ 450 ms** (p50), **≤ 650 ms** (p90) | **NOT VERIFIED (Device Required)** |
| **Cold Start** | Pre-draw readiness gate stall (`MainActivity`) | Hard cap **≤ 280 ms**; typical Room+DataStore ready **< 80 ms** | Cap verified in code (`280L`); runtime **NOT VERIFIED** |
| **Cold Start** | Synchronous startup snapshot read (`readInitialPreferences`) | **< 2 ms** (no DataStore `runBlocking`) | Architecture verified; timing **NOT VERIFIED** |
| **Frame Pacing (60Hz)** | Jank frames (> 16.67 ms) during vault scroll, bubble drag, panel expand | **< 1.0%** of frames; **0** frozen frames (> 700 ms) | **NOT VERIFIED (Device Required)** |
| **Frame Pacing (90/120Hz)** | Jank frames (> 11.1 ms / > 8.33 ms) during bubble drag & list fling | **< 2.0%** of frames; p95 frame time **≤ 8.3 ms** (120Hz) | **NOT VERIFIED (Device Required)** |
| **Compose Stability** | Skippable composable ratio (`skippable / restartable`) | **≥ 75%** overall; **100%** for `LazyColumn` item composables (`ClipCard`, `QuickBubbleClipRow`) | **55.3%** baseline (`740/1338`) — **BELOW TARGET** |
| **Compose Stability** | `knownUnstableArguments` on hot list/overlay paths | **0** on `ClipVaultApp` list items & `QuickBubbleWorkspacePanel` rows | **64** module-wide — audit needed |
| **Main-Thread Hygiene** | Blocking I/O, `PackageManager` IPC, regex/JSON parse on `Dispatchers.Main` | **0** occurrences | **FAIL** (`BUG-09`, `BUG-13`) |
| **Memory & Leaks** | LeakCanary retained objects across 20x open/close + expand/collapse + rotate soak | **0** retained `Activity`, `View`, `ComposeView`, or `Service` leaks | **NOT VERIFIED (Device Required)** |
| **Memory Footprint** | Total PSS (100 text clips + 20 image clips, overlay active) | **≤ 120 MB** foreground, **≤ 65 MB** overlay-only background | **NOT VERIFIED (Device Required)** |
| **Background Power** | Active Room/DataStore observers when app backgrounded > 5s & bubble hidden | **0** active UI collectors | **FAIL** (`BUG-10`) |

---

## 3. Architectural Weaknesses & Performance Risks

1. **44.7% Non-Skippable Composables (`598 / 1,338`)**: Caused largely by `40 inferredUnstableClasses` + `14 inferredUncertainClasses` (e.g., standard `List<T>` parameters passed to composables, or models containing mutable/collection fields without `@Immutable` wrappers). Although `StrongSkipping=true` mitigates instance-identical skips, newly allocated filtered `List` instances on every search/filter emission force full subtree recomposition unless item data is stable and keyed.
2. **Unbounded `LazyColumn` & Search Re-Filtering Under Large Clip Counts**: `ClipVaultViewModel` re-runs filtering and grouping across the full clip list whenever any clip or preference changes. For 1,000+ clips with long text bodies, search/classification cost grows linearly on `Dispatchers.Default`.
3. **Overlay `WindowManager.updateViewLayout()` Rate During 120Hz Touch Sampling**: High-polling-rate touch screens (240Hz touch / 120Hz display) can deliver multiple `ACTION_MOVE` events per VSYNC. Calling `updateViewLayout()` synchronously on every raw `ACTION_MOVE` without VSYNC/Choreographer coalescing can saturate SurfaceFlinger IPC on some OEMs.
4. **Release Build Without R8 (`isMinifyEnabled = false`)**: Unminified Compose code exhibits significantly slower cold start and higher frame-time variance (2–3x slower Compose slot-table execution is typical without R8 optimization + Compose compiler bytecode shaping).
5. **Quick Bubble `ComposeView` Always Attached at `ON_RESUME`**: Even while `hideWhileInClipVault` hides the view (`View.GONE`), Compose snapshot observers remain active inside the overlay window (`BUG-10`).

---

## 4. Reproducible Benchmarking Procedure

### 4.1 Cloud-Verifiable Static & JVM Benchmarks (Run Inside AI Studio Build Container)

1. **Generate Clean Main-App Compose Compiler Metrics** *(without unit-test overwrite)*:
   ```bash
   gradle :app:compileDebugKotlin --rerun-tasks
   ```
   Then inspect:
   - `app/build/compose_compiler/debug/app-module.json` — verify `skippableComposables`, `inferredUnstableClasses`, `knownUnstableArguments`.
   - `app/build/compose_compiler/app-classes.txt` — grep `unstable class` to pinpoint every unstable domain/UI model.
   - `app/build/compose_compiler/app-composables.csv` — filter `skippable == 0` for `QuickBubbleClipRow`, `SwipeableExpressiveClipWrapper`, `HomeScreen`, `ClipVaultApp`.
2. **Run Pure-JVM Performance & Physics Unit Suites**:
   ```bash
   gradle :app:testDebugUnitTest \
     --tests "com.example.PerformanceOptimizationTest" \
     --tests "com.example.QuickBubbleEngineTest" \
     --tests "com.example.SpringPhysicsSolverTest" \
     --tests "com.example.FluidPhysicsEngineTest" \
     --tests "com.example.SpotlightSearchEngineTest"
   ```
3. **Static Main-Thread / ANR Risk Scan**:
   ```bash
   grep -rnE "runBlocking|getComponentEnabledSetting|setComponentEnabledSetting|SharingStarted\.Eagerly|decodeFile|openInputStream" app/src/main/java
   ```
   Verify every match executes off `Dispatchers.Main` or is explicitly justified.
4. **Verify Release Classpath Hygiene (No LeakCanary in Release)**:
   ```bash
   gradle :app:dependencies --configuration releaseRuntimeClasspath | grep -i leakcanary
   ```
   Expected result: empty output (exit code 1 from grep).

### 4.2 Physical-Device Runtime Benchmarks (Execute on Target Hardware with ADB)

> **Prerequisite**: Always benchmark on a **release** (or non-debuggable profileable) build for timing metrics, and a **debug** build strictly for LeakCanary heap analysis. Use a fixed seed dataset (100 text clips + 20 image clips + 5 collections).

1. **Cold-Start TTID Benchmark (10 iterations)**:
   ```bash
   for i in $(seq 1 10); do
     adb shell am force-stop com.aistudio.clipvault.kvxrmp
     sleep 2
     adb shell am start-activity -W -n com.aistudio.clipvault.kvxrmp/com.example.MainActivity | grep -E "TotalTime|WaitTime"
   done
   ```
   Record median (p50) and p90 `TotalTime` across both Light and Dark user overrides.

2. **Frame Timing & Jank Benchmark (`gfxinfo` + HWUI)**:
   - Reset frame stats:
     ```bash
     adb shell dumpsys gfxinfo com.aistudio.clipvault.kvxrmp reset
     ```
   - Perform standardized 30-second interaction script:
     - Scroll Vault list top-to-bottom and fling back (5x).
     - Scrub `ExpressiveFloatingNavigationDock` across all tabs (5x).
     - Swipe-right copy + swipe-left pin on 5 cards.
     - Background app, drag Quick Bubble edge-to-edge (5x), expand/collapse workspace (10x), scroll workspace list (5x).
   - Capture metrics:
     ```bash
     adb shell dumpsys gfxinfo com.aistudio.clipvault.kvxrmp framestats
     ```
   - Verify `Janky frames (%)`, `50th/90th/95th/99th percentile` frame durations, and `Slow UI thread` / `Slow draw` counts against Section 2 criteria.

3. **Perfetto System Trace Capture**:
   - Use the Perfetto config guidelines in `.skills/android-official/android-profiler/` (`gfx`, `view`, `wm`, `am`, `sched`, `binder_driver`, `dalvik`) for a 20-second trace covering cold start + Quick Bubble drag/expand + rapid vault scroll.
   - Inspect in `ui.perfetto.dev`: check `Choreographer#doFrame` slices, `Binder transaction` stalls on `MainThread`, `WindowManager` relayout IPC bursts, and GC pauses.

4. **Memory & LeakCanary Soak Benchmark (Debug Build)**:
   - Execute 20 cycles of: Launch `MainActivity` → open Settings → rotate portrait/landscape → toggle Quick Bubble on/off → expand/collapse overlay → press Home → reopen `MainActivity`.
   - Confirm **0** LeakCanary notifications and record memory via:
     ```bash
     adb shell dumpsys meminfo com.aistudio.clipvault.kvxrmp | grep -E "TOTAL PSS|Java Heap|Native Heap|Graphics"
     ```

---

## 5. Missing Information & Unverified Assumptions

- **No physical-device telemetry exists yet**: TTID, p50/p95/p99 frame times, Jank %, GPU overdraw, PSS memory, and Perfetto traces have **NOT** been measured on any device.
- **Target Device Tier Matrix is unspecified**: Refresh rate (60Hz vs 90Hz vs 120Hz), RAM class (4GB vs 8GB+), and OEM skin (Pixel/AOSP, OneUI, ColorOS/OxygenOS, HyperOS) for primary QA have not been specified by the user. *(User screenshots show ColorOS/OxygenOS-style status bar with `VoLTE`, battery pill, and `17.0 KB/S` network speed indicator.)*
- **Per-Composable Unstable Class Breakdown**: Full `app-classes.txt` from a clean `:app:compileDebugKotlin` run (without unit-test overwrite) has not yet been archived for the 40 unstable classes.
- **R8 Compatibility**: Enabling `isMinifyEnabled = true` has not yet been tested against Moshi reflection/codegen, Room, ZXing, or Compose Navigation routes.
