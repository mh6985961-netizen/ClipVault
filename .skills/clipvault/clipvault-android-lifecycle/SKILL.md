---
name: clipvault-android-lifecycle
description: ClipVault-specific Android lifecycle management covering MainActivity startup/splash synchronization, deferred launcher icon alias switching, QuickBubbleOverlayService foreground service lifecycle, QuickBubbleCaptureActivity clipboard focus capture, QuickPasteAccessibilityService, and BootReceiver invariants.
metadata:
  project: ClipVault
  paired_official_skills:
    - .skills/android-official/anr-audit-and-fix/SKILL.md
    - .skills/android-official/android-intent-security/SKILL.md
    - .skills/android-official/android-permissions-security/SKILL.md
---

# ClipVault Android Lifecycle Engineering

## 1. MainActivity Lifecycle & Startup Invariants (`MainActivity.kt`)
- **Theme & Splash Synchronization**:
  1. Read `UserPreferencesRepository.readInitialPreferences()` BEFORE `super.onCreate()` / first frame.
  2. Configure `enableEdgeToEdge(...)` and Android 12+ `SplashScreen` exit listener + `installFirstFrameReadinessGate()` (bounded <= 280ms) so zero dark-to-light or light-to-dark flash occurs.
  3. Never execute Room queries or DataStore `runBlocking` in `onCreate()`.
- **Clipboard Capture on Focus (`onWindowFocusChanged` / `onResume`)**:
  - Android 10+ (API 29+) restricts clipboard reads to the app currently holding input focus.
  - Perform automatic clipboard checks only when `hasFocus == true` and offload database writes to a lifecycle-bound coroutine on `Dispatchers.IO`.
- **Deferred Launcher Icon Alias Switching (`onStop`)**:
  - ClipVault declares 15 `<activity-alias>` launcher icons in `AndroidManifest.xml`.
  - NEVER switch `PackageManager.setComponentEnabledSetting` while `MainActivity` is in the foreground (`onCreate`/`onResume`), because Android kills the active activity/process on alias toggle!
  - Always queue icon changes via `DynamicIconSyncManager` and apply them strictly in `MainActivity.onStop()` via `AndroidLauncherIconController`.
- **SingleTop & Intent Handling (`onNewIntent`)**:
  - Validate incoming intents and actions defensively per `.skills/android-official/android-intent-security/SKILL.md` (especially deep links / Quick Bubble open-app intents).

## 2. QuickBubbleOverlayService Lifecycle (`data/quickbubble/QuickBubbleOverlayService.kt`)
- **Foreground Service Contract (API 34+ / targetSdk 36)**:
  - Runs as `foregroundServiceType="specialUse"` with a valid notification channel created before `startForeground(...)` within the 5-second FGS start deadline.
  - Check `Settings.canDrawOverlays(context)` (`OverlayPermissionHelper`) before adding any `WindowManager` view; if revoked while running, call `stopSelf()` gracefully instead of crashing with `WindowManager.BadTokenException`.
- **ComposeView Lifecycle Hosting in a Service**:
  - A `Service` does NOT automatically provide `LifecycleOwner`, `ViewModelStoreOwner`, or `SavedStateRegistryOwner` for Compose.
  - Explicitly manage a custom lifecycle/saved-state owner (`CREATED` -> `STARTED` -> `RESUMED` when attached, `DESTROYED` in `onDestroy()`), attach via `setViewTreeLifecycleOwner` and `setViewTreeSavedStateRegistryOwner`, and ALWAYS call `windowManager.removeViewImmediate(view)` (or `removeView` wrapped in `runCatching`) + `serviceScope.cancel()` in `onDestroy()`.
- **Window Focus & IME Flags**:
  - Collapsed bubble MUST use `FLAG_NOT_FOCUSABLE` so it never steals keyboard/input focus from the underlying app.
  - Expanded workspace toggles focusability ONLY when search/text input is active, and MUST restore `FLAG_NOT_FOCUSABLE` on collapse or back press!

## 3. QuickBubbleCaptureActivity & QuickPasteAccessibilityService
- **`QuickBubbleCaptureActivity.kt`**: Transparent, short-lived capture trampoline used to momentarily acquire window focus on Android 10+ for clipboard capture, then `finish()` immediately with zero animation flicker. Never leak it on the recents stack (`excludeFromRecents="true"`).
- **`QuickPasteAccessibilityService.kt`**:
  - Strictly optional user-enabled service for 1-tap direct paste into focused `AccessibilityNodeInfo` fields.
  - Always check `ACTION_PASTE` / `ACTION_SET_TEXT` capabilities defensively, guard against null `rootInActiveWindow`, and NEVER store or log text from unrelated windows (`TYPE_VIEW_TEXT_CHANGED` surveillance is prohibited).
  - Never request or add new permissions in `AndroidManifest.xml` without explicit user requirement.
- **`QuickBubbleBootReceiver.kt`**:
  - Handles `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED` ONLY if the user has Quick Bubble enabled AND overlay permission is still granted; respect Android 14+/15+ background FGS start restrictions gracefully without crashing.

## 4. Verification
- Audit `AndroidManifest.xml` flags (`exported`, `foregroundServiceType`, `excludeFromRecents`) whenever touching Activities, Services, or Receivers.
- Run `compile_applet` and `gradle :app:testDebugUnitTest --tests "com.example.DynamicIconResolverTest" --tests "com.example.QuickPasteEngineTest" --tests "com.example.QuickBubbleEngineTest"`.
