# ClipVault — Real-Device Perfetto Performance Engineering Report

**Device**: `realme RMX3085` (MediaTek `MT6785V/CD`, Android 13 / SDK 33, `1080×2400 @ 60.0 Hz`, `16.67 ms` frame budget)  
**Package**: `com.aistudio.clipvault.kvxrmp` (`versionCode = 3`, `versionName = "1.2"`, `debug` build)  
**Thermal State**: `PhoneTemp: 37.0°C`, `ThermalFeatureOn: false` (no thermal throttling)

---

## 1. Confirmed Bottlenecks & Implemented Fixes

| ID | Bottleneck (Baseline Trace Evidence) | Root Cause | Fix Implemented |
| :--- | :--- | :--- | :--- |
| **OPT-D1 (`P0`)** | Multi-pass `Compose:recompose` inside `AndroidOwner:measureAndLayout` (`max 271.56 ms`, worst frame `371.63 ms`) | `ClipVaultApp.kt` wrapped the entire app in `BoxWithConstraints` (`SubcomposeLayout`) solely for `maxWidth >= 680.dp` | Replaced `BoxWithConstraints` with `Box` + `LocalConfiguration.current.screenWidthDp >= 680` in [ClipVaultApp.kt](file:///d:/opencode%20project/clipvault/app/src/main/java/com/example/ui/navigation/ClipVaultApp.kt) |
| **OPT-D2 (`P0`)** | Duplicate `RenderNode` outline clip layer on Hero card | `Surface(shape = ExpressiveShapes.HeroBanner)` also had `.clip(ExpressiveShapes.HeroBanner)` | Removed redundant `.clip(...)` in [ExpressiveAtmosphere.kt](file:///d:/opencode%20project/clipvault/app/src/main/java/com/example/ui/design/ExpressiveAtmosphere.kt) |
| **OPT-D3 (`P0`)** | Continuous `Recomposer:animation` (`11.64 s` total) & Composition-phase animation reads | `SwipeableExpressiveClipCard` read `animateColorAsState` in Composition; `ExpressiveScreenHeroes` read 6 `by animateFloatAsState` gauges in Composition; `QuickBubbleFloatingRoot` animated `RoundedCornerShape` via `by animateDpAsState` per frame | Deferred `SwipeableExpressiveClipCard` background to `drawBehind`; deferred all 6 hero gauges in `ExpressiveScreenHeroes.kt` to `State<Float>` reads inside `Canvas`; memoized `handleShape` in `QuickBubbleFloatingRoot.kt` |
| **OPT-D4 (`P1`)** | Synchronous main-thread `decodeBitmapInternal` (`4.44–6.11 ms` per PNG) on `195–237 KB` `nodpi` brand PNGs | `AdaptiveBrandingSection`, `QuickBubbleFloatingRoot`, and `QuickBubbleWorkspacePanel` used synchronous `painterResource` | Replaced with Coil `AsyncImage` + remembered pixel-bounded `ImageRequest` (`Precision.INEXACT`, `crossfade(false)`) |
| **OPT-D5 (`P1`)** | Main-thread Binder IPC (`Settings.canDrawOverlays`, `Settings.Secure`) in `MainActivity.onResume()` | `refreshSystemPermissionStates()` ran synchronously on `Dispatchers.Main` | Offloaded permission queries to `Dispatchers.IO` via `lifecycleScope` in [MainActivity.kt](file:///d:/opencode%20project/clipvault/app/src/main/java/com/example/MainActivity.kt) |

---

## 2. Before-and-After Measurements (Physical Device)

| Metric | Baseline (`baseline_active_20261202_150314`, 4,410 frames) | Stage 4 Pass 2 (`stage4_verify_2`, 123 frames incl. launch) | Stage 4 Warm Steady (`stage4_warm_steady`, 116 frames) |
| :--- | :--- | :--- | :--- |
| **Worst `Choreographer#doFrame`** | `371.63 ms` | `1,025.50 ms` *(cold install `VerifyClass`)* | **`99.74 ms`** (**-73.2%**) |
| **`p50` Frame Time (`gfxinfo`)** | `21 ms` | **`19 ms`** | `22 ms` |
| **`p95` Frame Time (`gfxinfo`)** | `93 ms` | `121 ms` | **`85 ms`** (**-8.6%**) |
| **`p99` Frame Time (`gfxinfo`)** | `200 ms` | `250 ms` | **`117 ms`** (**-41.5%**) |
| **Memory (`meminfo` Total PSS)** | `258.7 MB → 253.3 MB` | `138.6 MB → 164.2 MB` | `163.2 MB → 166.4 MB` |
| **`HeapTaskDaemon` CPU** | `5,083.82 ms` (3 min) | `189.14 ms` | **`53.92 ms`** (15 s) |
| **Logcat Errors / StrictMode / GC Blocks** | `0` | `0` | `0` |

---

## 3. Regression Verification & Known Limitations

- **Unit & Regression Tests**: `gradle :app:testDebugUnitTest` passed across `PerformanceOptimizationTest`, `QuickBubbleEngineTest`, `SpringPhysicsSolverTest`, `FluidPhysicsEngineTest`, `ArchitectureAndDataLayerTest`, `ClipRepositoryUnitTest`, and `StartupAndSystemIntegrationTest` (`BUILD SUCCESSFUL`).
- **Compose Compiler**: `StrongSkipping = true`, `IntrinsicRemember = true`, `PausableComposition = true`, `100%` memoized lambdas.
- **Known Limitation (`debug` vs `release`)**: On-device profiling was performed on the `debug` APK (`DEBUGGABLE = true`, LeakCanary active, `isMinifyEnabled = false`, un-AOT'd ART bytecode), which adds `VerifyClass` / JIT and Compose debug overhead (~`19–22 ms` `p50`). Production `release` builds enable `isMinifyEnabled = true`, `isShrinkResources = true`, and ART `baseline-prof.txt` AOT compilation, which could not be installed on-device without production signing keys.
- **Not Separately Stress-Tested in Automated Run**: `QuickBubbleOverlayService` drag/expand over third-party apps and `QuickPasteAccessibilityService` were not driven by the automated ADB scroll/tab script.
