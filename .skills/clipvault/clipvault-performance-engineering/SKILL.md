---
name: clipvault-performance-engineering
description: ClipVault-specific performance engineering skill covering cold-start latency, Compose compiler stability metrics, Room/DataStore IO offloading, Coil bitmap caching, Quick Bubble frame budgets, and ANR prevention. Use before and during any ClipVault performance diagnosis or optimization.
metadata:
  project: ClipVault
  architecture: Offline-only MVVM + Room + DataStore + Jetpack Compose + System Overlay
---

# ClipVault Performance Engineering

## 1. Measure Before Optimizing (Mandatory Gate)
Never guess at performance bottlenecks. Before modifying production code, gather at least one concrete signal:
1. **Static Compose Stability & Skippability Reports**: Run debug compilation with Compose compiler reports enabled (`app/build/compose_compiler/`) and inspect:
   - `app_debug-composables.txt` for `restartable` composables missing `skippable`.
   - `app_debug-classes.txt` for `unstable` classes passed into hot list rows or root composables.
   - `app_debug-module.json` for skippable vs restartable ratios.
2. **Main-Thread / ANR Static Risk Audit**: Audit `MainActivity.kt`, `ClipVaultApplication.kt`, `QuickBubbleOverlayService.kt`, `QuickBubbleCaptureActivity.kt`, and `ClipVaultViewModel.kt` against `.skills/android-official/anr-audit-and-fix/references/risk_analysis_guide.md`.
3. **Device Frame Timing / Perfetto Evidence (when provided by user)**: Apply `.skills/android-official/android-profiler/` triage on `.pftrace` / GPU rendering bars / jank reports from the user's physical Android device.

## 2. ClipVault Hot Paths & Performance Invariants
- **Cold Start & First Frame (`MainActivity.kt`, `UserPreferencesRepository.kt`)**:
  - Startup theme sync MUST use the lightweight synchronous `SharedPreferences` snapshot (`UserPreferencesRepository.readInitialPreferences()`), NEVER `runBlocking` on DataStore.
  - `MainActivity.installFirstFrameReadinessGate()` holds the Android 12+ splash screen up to `280ms` max while preferences settle; never raise this ceiling or block `onCreate()` with Room/disk queries.
  - `DefaultAppContainer` initializes Room, repositories, and engines lazily (`by lazy`); preserve lazy initialization so unused engines (e.g., QR generator, backup manager) do not penalize startup.
- **Database & Clipboard Capture (`ClipVaultDatabase`, `ClipRepository`, `ClipboardCaptureEngine`)**:
  - All Room mutations, backup serialization (`VaultBackupManager`), and local image file deletion (`clip_images/`) MUST run off the main thread (`Dispatchers.IO`).
  - Deduplication, content classification (`ContentClassifier`), sensitive detection (`SensitiveContentDetector`), and auto-routing (`AutoRoutingEngine`) MUST NOT run heavy regex/string scans synchronously inside Compose composition.
- **Search, Filtering & ViewModel Flows (`ClipVaultViewModel.kt`)**:
  - Keep expensive filtering, spotlight scoring, and clip grouping on `Dispatchers.Default` via `.flowOn(Dispatchers.Default)` or cached in ViewModel `StateFlow` with `SharingStarted.WhileSubscribed(5_000L)`.
  - Avoid redundant downstream emissions by scoping `.distinctUntilChanged()` to specific slices (e.g., preferences vs clip list).
- **Image Loading (`ClipVaultApplication.kt`)**:
  - Preserve Coil's custom `ImageLoader` caps (15% memory cache, 32 MB disk cache, `allowRgb565(true)`, `respectCacheHeaders(false)`).
  - Always size clip image thumbnails to bounded dp dimensions in list rows so full-resolution bitmaps are never decoded into RAM.
- **Quick Bubble Overlay (`QuickBubbleOverlayService.kt`, `QuickBubbleFloatingRoot.kt`)**:
  - Overlay runs over OTHER apps; every dropped frame visibly janks the user's active host app.
  - Keep `WindowManager.updateViewLayout(...)` calls coalesced (at most once per frame / geometry delta > 0px), never inside unguarded recomposition loops.
  - Pause/stop ambient or polling work when the bubble is collapsed or hidden.

## 3. Verification Checklist
- Run `compile_applet` and inspect `app/build/compose_compiler/` diff (skippable count must not regress).
- Run `gradle :app:testDebugUnitTest --tests "com.example.PerformanceOptimizationTest" --tests "com.example.QuickBubbleEngineTest"`.
- Report exact measured deltas and explicitly note what requires physical-device verification (frame times, cold-start TTID, Perfetto trace).
