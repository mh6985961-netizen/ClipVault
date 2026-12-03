---
name: clipvault-memory-and-crash-investigation
description: ClipVault-specific memory leak detection, WindowManager/Service teardown auditing, TransactionTooLargeException prevention, Coil bitmap bounds, and crash/ANR root-cause investigation.
metadata:
  project: ClipVault
  paired_official_skills:
    - .skills/android-official/anr-audit-and-fix/SKILL.md
    - .skills/android-official/android-profiler/SKILL.md
---

# ClipVault Memory and Crash Investigation

## 1. High-Risk Memory Leak Vectors in ClipVault
When investigating memory pressure, OOMs, or LeakCanary reports, inspect these ClipVault-specific leak surfaces first:
1. **`QuickBubbleOverlayService` & `WindowManager` Views**:
   - Every `ComposeView` added via `WindowManager.addView(...)` MUST be removed in `onDestroy()` AND disposed cleanly (`composeView.disposeComposition()` + lifecycle owner moved to `Lifecycle.State.DESTROYED`).
   - All `serviceScope` jobs collecting `ClipRepository` / `QuickBubblePreferencesRepository` Flows MUST be cancelled in `onDestroy()`.
   - Never capture a `Context` or `Activity` inside singleton `DefaultAppContainer` or `QuickBubbleCoordinator`; use `appContext` only.
2. **`SafeSaveableSavers.kt` & `TransactionTooLargeException`**:
   - Android Binder transaction buffers cap at ~1 MB across all saved instance state.
   - NEVER store full clip bodies, image byte arrays, or large `List<ClipItem>` inside `rememberSaveable` or navigation route arguments. Pass only primitive IDs (`Long` / `String`) and cap saved text fields defensively via `SafeSaveableSavers.kt`.
3. **Coil Image Bitmaps (`ClipVaultApplication.kt` + `clip_images/`)**:
   - Verify Coil `ImageLoader` stays bounded (15% memory cache, 32 MB disk cache, RGB_565).
   - Ensure deleting a clip removes its owned file inside `appContext.filesDir/clip_images/` (canonical path check in `DefaultAppContainer`) without leaving orphan files on disk.
   - Never decode `BitmapFactory.decodeFile(...)` at full camera resolution on the main thread or without `inSampleSize`.
4. **Biometric / Clipboard / Accessibility Callbacks**:
   - `BiometricPrompt` holds a reference to `FragmentActivity`; never retain a `BiometricPrompt` instance across configuration changes or inside a ViewModel.
   - `ClipboardManager.OnPrimaryClipChangedListener`: every registered listener MUST be unregistered in the corresponding `onDestroy()` / `DisposableEffect.onDispose`.
   - `QuickPasteAccessibilityService`: never cache `AccessibilityNodeInfo` references across events; treat nodes as ephemeral snapshots.

## 2. Crash & ANR Triage Protocol
When the user supplies a stack trace, ANR trace (`traces.txt`), LeakCanary heap dump summary, or crash report:
1. **Reproduce & Trace**: Identify the exact ClipVault class/method and thread (`main` vs `DefaultDispatcher-worker` vs `Binder`).
2. **ANR Analysis**: Follow `.skills/android-official/anr-audit-and-fix/references/trace_analysis_guide.md` to classify lock contention, synchronous disk/Room/DataStore I/O, slow Binder IPC (`ClipboardManager` / `PackageManager` / `WindowManager`), or FGS start timeout (`ForegroundServiceDidNotStartInTimeException`).
3. **Overlay / Window Exceptions**: Guard `WindowManager.addView`/`updateViewLayout`/`removeView` against `BadTokenException` (overlay permission revoked mid-session) and `IllegalArgumentException` (view already detached).
4. **Data Preservation Rule**: NEVER fix a Room migration or serialization crash by adding `.fallbackToDestructiveMigration()` or clearing user clipboard history! Always preserve existing user clips and collections.

## 3. Debug-Only Runtime Leak Detection (LeakCanary)
- If LeakCanary is enabled in `debugImplementation`, debug APKs installed on the user's physical Android device automatically watch destroyed `MainActivity`, `QuickBubbleCaptureActivity`, and `QuickBubbleOverlayService` instances and surface leak traces in the device's LeakCanary notification/drawer.
- Release builds carry zero LeakCanary code or overhead.
- Never claim a leak is fixed solely from code reading; request a confirmation pass on the physical device when a runtime leak trace initiated the fix.
