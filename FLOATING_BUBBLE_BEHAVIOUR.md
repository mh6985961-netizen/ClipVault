# ClipVault — Floating Bubble & Workspace Behaviour Specification (`FLOATING_BUBBLE_BEHAVIOUR.md`)

> **Document Status**: Source-verified complete interaction lifecycle audit (Documentation Stage — no code modifications applied).  
> **Primary Source Files**:
> - `app/src/main/java/com/example/data/quickbubble/QuickBubbleOverlayService.kt` (1,690 lines)
> - `app/src/main/java/com/example/domain/quickbubble/QuickBubbleGeometryEngine.kt` (503 lines)
> - `app/src/main/java/com/example/domain/quickbubble/QuickBubbleModels.kt` (275 lines)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleFloatingRoot.kt` (748 lines)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleWorkspacePanel.kt` (997 lines)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleClipRow.kt` (905 lines)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleDismissTarget.kt` (155 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickBubbleCaptureActivity.kt` (124 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickPasteAccessibilityService.kt` (230 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickBubbleBootReceiver.kt` (44 lines)
> - `app/src/main/java/com/example/data/quickbubble/OverlayPermissionHelper.kt` (88 lines)

---

## 1. Architecture & Spatial Geometry Model

### Window Topology
`QuickBubbleOverlayService` manages **two** `WindowManager.LayoutParams` overlay windows (`TYPE_APPLICATION_OVERLAY` on API 26+, `TYPE_PHONE` on API 24–25):
1. **Primary Bubble / Workspace Window (`overlayRootView`: `OverlayTouchContainer` hosting `ComposeView`)**:
   - Gravity: `Gravity.TOP or Gravity.START`.
   - Collapsed state: Compact window wrapping the circular orb (`collapsedSizeDp`, default `52.dp` + padding), positioned against `LEFT` or `RIGHT` edge with `FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_NO_LIMITS` (non-blocking to underlying apps).
   - Expanded state: Resized window hosting the Fixed Bottom Pocket workspace (`QuickBubbleWorkspacePanel`) with `FLAG_WATCH_OUTSIDE_TOUCH`; `FLAG_NOT_FOCUSABLE` remains **SET** during normal browsing so the user can see/keep focus in the target app, and is **CLEARED** only when Search or Inline Clip Editor requests keyboard input.
2. **Dismiss Target Window (`dismissTargetView`: separate `ComposeView`)**:
   - Dynamically added/shown at the bottom-center of the screen during active collapsed bubble drag (`QuickBubbleDismissTarget.kt`), strictly below the dragged bubble in Z-order (`FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE`).

### Spatial Contract (`QuickBubbleGeometryEngine.kt`)
- **Safe Bounds (`QuickBubbleSafeBounds`)**: Computed from `WindowMetrics` (API 30+) or `DisplayMetrics` minus status bar, navigation bar, display cutout insets, horizontal edge margins, and active `imeBottom` inset.
- **Expanded Workspace Footprint**: Compact floating card anchored near the docked edge (`LEFT` or `RIGHT`), clamped inside safe bounds, with the circular clipboard handle docked at the bottom corner ("Fixed Bottom Pocket" layout).
- **Known Geometry Discrepancy (`BUG-05`)**:
  - `QuickBubbleGeometryEngine.kt:82` defines `HANDLE_OVERLAP_PROTRUSION_DP = 18f`, whereas `QuickBubbleWorkspacePanel.kt` offsets the panel surface by `12.dp` (a **6dp** mismatch).
  - `QuickBubbleGeometryEngine.kt:389` hardcodes `isHandleAtTopPocket = false`, and `QuickBubbleWorkspacePanel.kt:594-620` always pins the expanded handle to `BottomStart`/`BottomEnd`, ignoring `handleOffsetYDp` — causing an anchor discontinuity when expanding from the top ~30% of the screen.

---

## 2. Complete Interaction Lifecycle (Existing vs. Intended)

### Stage 1 — Initialization & Overlay Attachment
- **Existing Behaviour**:
  - Triggered via `QuickBubbleOverlayService.start(context)` / `onStartCommand()`.
  - Calls `startForeground(NOTIFICATION_ID, notification, FOREGROUND_SERVICE_TYPE_SPECIAL_USE)` immediately on API 34+ (standard `startForeground` below API 34).
  - `userPrefsFlow` and `bubblePrefsFlow` initialize with default `UserPreferences()` / `QuickBubblePreferences()` (`QuickBubbleOverlayService.kt:216-225`).
  - `ensureOverlayAttached()` runs synchronously inside `onStartCommand()` (`line 373`), placing the window at default `RIGHT` / `0.68f` before DataStore emits saved preferences (`BUG-03`).
  - Once `bubblePrefsFlow` emits the first value, `initializedPos` flips `true` and snaps the bubble to saved `dockedEdge` and `verticalFraction`. **Subsequent** `bubblePrefsFlow` emissions with new `dockedEdge` or `verticalFraction` are ignored while `initializedPos == true` (`lines 326-332`, `BUG-02`).
- **Intended Behaviour**:
  - Read synchronous startup preferences (or suspend attachment until first preferences emission, ≤ 20ms) so the very first rendered overlay frame matches the user's saved theme, edge, and vertical fraction with zero position/theme flash.
  - React to Settings-driven changes (`Reset Position`, `Left/Right Edge`) whenever the user is not actively dragging, updating window coordinates immediately.

### Stage 2 — Collapsed Idle & Dimming
- **Existing Behaviour**:
  - Displays the circular ClipVault clipboard orb (`QuickBubbleHandleOrb`) docked flush to the left or right edge.
  - After inactivity, `QuickBubbleFloatingRoot.kt:183` dims idle orb opacity to `0.54f` (configurable/adaptive) to minimize obstruction over other apps.
  - Touch events outside the orb's compact window bounds pass transparently to underlying apps.
- **Intended Behaviour**:
  - Maintain clear visual contrast in both light and dark underlying wallpapers while remaining unobtrusive; ensure idle alpha does not trigger Android 12+ untrusted-touch interference for taps on the orb itself (`BUG-12`).

### Stage 3 — Press-and-Hold Clipboard Capture (Android 10+ Focus Trampoline)
- **Existing Behaviour**:
  - Long-pressing the collapsed orb (threshold managed by `BubbleGestureStateMachine` using `SystemClock.uptimeMillis()`) triggers haptic feedback and launches `QuickBubbleCaptureActivity` (`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_NO_ANIMATION`).
  - `QuickBubbleCaptureActivity` (`QuickBubbleCaptureActivity.kt:1-124`) is a transparent `1x1`-style single-instance trampoline (`android:taskAffinity=""`, `excludeFromRecents="true"`). Upon `onWindowFocusChanged(true)`, it invokes `ClipboardCaptureEngine.captureCurrentClipboard(source = QUICK_BUBBLE_HOLD)`, emits a capture confirmation banner/toast via `QuickBubbleCoordinator`, and calls `finish()` without animation.
- **Intended Behaviour**:
  - Reliably capture system clipboard text/image on Android 10–16 without visibly flashing a black/white window or stealing the user's Recents stack entry, returning focus cleanly to the underlying app.

### Stage 4 — Drag Tracking & Safe-Bounds Clamping
- **Existing Behaviour**:
  - Touch interception runs inside `OverlayTouchContainer.dispatchTouchEvent()` (`QuickBubbleOverlayService.kt`) using raw screen coordinates (`event.rawX`, `event.rawY`) and `VelocityTracker`.
  - Once movement exceeds `touchSlop`, `BubbleGestureStateMachine` transitions `IDLE → DRAGGING`:
    - Cancels any active edge-snap `ValueAnimator`.
    - Updates `layoutParams.x` and `layoutParams.y` via `WindowManager.updateViewLayout()` directly on `ACTION_MOVE`, clamped inside `QuickBubbleSafeBounds`.
    - Shows the bottom-center `QuickBubbleDismissTarget` window.
  - **Defect (`BUG-15`)**: On `ACTION_CANCEL` (`lines 1049-1051`), `velocityTracker?.xVelocity` and `yVelocity` are read *without* first calling `computeCurrentVelocity(1000, maxFlingVelocityPx)`, passing stale/zero velocity into `handleRawBubbleDragEnd`.
- **Intended Behaviour**:
  - Coalesce `updateViewLayout()` to display VSYNC cadence (1 update per frame) to avoid Binder/SurfaceFlinger saturation on 120Hz/240Hz touch panels.
  - Always compute velocity cleanly (or safely default to `0f`) before settling on `ACTION_CANCEL`.

### Stage 5 — Edge Docking & Persistence
- **Existing Behaviour**:
  - On `ACTION_UP` (when not locked in dismiss zone), `handleRawBubbleDragEnd()` projects fling velocity via `QuickBubbleGeometryEngine.resolveDockTarget()` to pick `LEFT` or `RIGHT` edge and clamped `verticalFraction`.
  - Runs a `ValueAnimator` interpolating X/Y with `QuickBubbleGeometryEngine.evaluateSnapEase(t)` to dock against the chosen edge.
  - Persists updated `dockedEdge` and `verticalFraction` back to `QuickBubblePreferencesRepository`.
- **Intended Behaviour**:
  - Smooth, velocity-preserving snap to nearest or fling-targeted edge without fighting subsequent Settings updates (`BUG-02`).

### Stage 6 — Expansion (Collapsed Orb → Fixed Bottom Pocket Workspace)
- **Existing Behaviour**:
  - Single tap on collapsed orb triggers `expandWorkspace()`:
    1. Computes expanded panel frame and `TransformOrigin` via `QuickBubbleGeometryEngine.computeExpandedLayout()`.
    2. Resizes and repositions the overlay `WindowManager` window to the expanded frame, adding `FLAG_WATCH_OUTSIDE_TOUCH` while keeping `FLAG_NOT_FOCUSABLE` set.
    3. Flips `isExpanded = true` in `QuickBubbleUiState`, driving `QuickBubbleFloatingRoot`'s scale/alpha bloom into `QuickBubbleWorkspacePanel`.
  - **Workspace Layout (`QuickBubbleWorkspacePanel.kt`)**:
    - Header bar: Compact ClipVault brand badge + title, Search icon button (`36.dp` — `BUG-07`), Overflow menu button (`36.dp` — `BUG-07`). Supports header drag to reposition the expanded panel vertically/horizontally.
    - Vertical Category Rail (docked on the screen-edge side, matching `LEFT` or `RIGHT` dock): Filter pills (`Pinned`, `Recent`, `Favorites`, `Folders`) at `38.dp` (`BUG-07`) with Fixed Bottom Pocket reserving space at the bottom corner for the docked circular clipboard handle.
    - Clip Feed (`LazyColumn` keyed by `clip.id`): Displays `QuickBubbleClipRow` items with one-tap copy/direct-paste, pin toggle, overflow menu (edit inline, paste, delete), and swipe gestures.
    - Bottom prompt strip (when Accessibility Direct Paste is not enabled): Shows "Copied · Enable Quick Paste" CTA with `Enable` button.
  - **Defects**:
    - Expanding from the upper ~30% of the screen produces handle-position jump due to hardcoded `isHandleAtTopPocket = false` (`BUG-05`).
    - Sub-48dp touch targets on header buttons and rail buttons (`BUG-07`).
    - Inline edit invokes regex classification on `Dispatchers.Main.immediate` (`BUG-09`).
- **Intended Behaviour**:
  - Compact, tight vertical/horizontal geometry with zero wasted void above the bottom pocket handle (matching user's explicit feedback on compact bottom-corner handle placement).
  - Consistent origin-anchored expansion from any vertical dock fraction without handle teleportation.
  - All interactive controls meet ≥ 48dp minimum touch targets (via padding/touch delegation even when visual pill is compact).

### Stage 7 — Collapse (Workspace → Collapsed Orb)
- **Existing Behaviour**:
  - Triggered by:
    - Tapping the docked circular handle in the workspace corner.
    - Tapping outside the expanded window (`MotionEvent.ACTION_OUTSIDE`).
    - Auto-collapse after copy/paste (if `autoCollapseAfterPaste == true`).
    - Tapping "Open Full App" or entering ClipVault (`hideWhileInClipVault`).
  - Clears Search / Inline Editor focus first (restoring `FLAG_NOT_FOCUSABLE`), flips `isExpanded = false`, waits for reverse shrink animation (with a `340ms` fallback runnable), and shrinks the `WindowManager` window back to the collapsed orb bounds.
  - **Defect (`BUG-04`)**: System Back gesture / hardware Back button does **NOT** collapse the workspace during normal browsing because `FLAG_NOT_FOCUSABLE` prevents `OverlayTouchContainer.dispatchKeyEvent(KEYCODE_BACK)` from receiving key events (Back only works while Search/Inline Editor has temporarily cleared `FLAG_NOT_FOCUSABLE`).
  - **Defect (`BUG-16`)**: Expanded handle tap/long-press tracking inside `QuickBubbleFloatingRoot.kt:238, 253` uses `System.currentTimeMillis()` (wall clock) rather than monotonic `SystemClock.uptimeMillis()`.
- **Intended Behaviour**:
  - Predictable collapse via handle tap, outside tap, auto-collapse, and (where focusable) Back key without visual clipping or race conditions on rapid re-tap.
  - Monotonic `SystemClock.uptimeMillis()` used uniformly across all gesture timers.

### Stage 8 — Drag-to-Dismiss (`TEMPORARILY_DISMISSED`)
- **Existing Behaviour**:
  - While dragging the collapsed orb, moving near the bottom-center target activates magnetic hysteresis (`enterRadius` < `exitRadius` inside `QuickBubbleGeometryEngine`) so the orb snaps visually into the `QuickBubbleDismissTarget` circle with haptic pulse.
  - Releasing inside the dismiss target sets `QuickBubbleCoordinator` runtime state to `QuickBubbleState.TEMPORARILY_DISMISSED`, detaches/hides the overlay windows, and stops foreground notification persistence (or updates status) without permanently disabling `bubblePrefs.enabled`.
- **Intended Behaviour**:
  - Clean tactile magnetic lock-in with clear hysteresis (no jitter at target boundary), immediately releasing overlay window memory while preserving `enabled = true` for automatic restoration.

### Stage 9 — Restoration
- **Existing Behaviour**:
  - Controlled by `QuickBubbleLifecycleStateMachine`:
    - **App Open (`MainActivity.onResume`)**: Reconciles `bubblePrefs.enabled` + `OverlayPermissionHelper.canDrawOverlays()`; if previously `TEMPORARILY_DISMISSED`, restores the service when leaving/reconciling per `QuickBubbleStartBehavior`.
    - **Manual Toggle (Settings)**: Explicitly starts or stops `QuickBubbleOverlayService`.
    - **Device Boot / App Update (`QuickBubbleBootReceiver`)**: On `ACTION_BOOT_COMPLETED` or `ACTION_MY_PACKAGE_REPLACED`, launches a `goAsync()` coroutine checking `enabled && autoStartOnBoot && canDrawOverlays()` and calls `QuickBubbleOverlayService.start()`.
    - **Defect (`BUG-12`)**: On Android 15+ OEMs that restrict `BOOT_COMPLETED` FGS starts for `specialUse`, `runCatching` in `QuickBubbleBootReceiver.kt:36` silently swallows `ForegroundServiceStartNotAllowedException`, leaving user unaware why bubble did not auto-start.
- **Intended Behaviour**:
  - Deterministic state transitions across `DISABLED`, `PERMISSION_REQUIRED`, `ACTIVE`, `PAUSED`, `HIDDEN_IN_APP`, and `TEMPORARILY_DISMISSED`, with explicit runtime status reporting if the OS blocks background FGS start.

### Stage 10 — Orientation & Configuration Changes
- **Existing Behaviour**:
  - `QuickBubbleOverlayService.onConfigurationChanged(newConfig)` recalculates `QuickBubbleSafeBounds` from updated display metrics, re-clamps `verticalFraction` to the new screen height, and repositions either the collapsed orb or expanded workspace panel via `WindowManager.updateViewLayout()`.
  - Also observes dark/light configuration shifts to keep `resolveEffectiveDarkTheme` in sync when `ThemeMode.SYSTEM` is selected.
- **Intended Behaviour**:
  - Instant, clipped-free re-anchoring on portrait ↔ landscape rotation and foldable unfold/fold transitions, keeping the bubble docked to the same edge and relative vertical fraction without going off-screen.

### Stage 11 — Keyboard (IME) Appearance & Focusability Toggling
- **Existing Behaviour**:
  - When the user opens Search or Inline Clip Editor inside `QuickBubbleWorkspacePanel`, `QuickBubbleOverlayService` clears `FLAG_NOT_FOCUSABLE`, sets `SOFT_INPUT_ADJUST_RESIZE` / focusable window params, and reads `WindowInsets.Type.ime()` (`lines 557-566, 1582-1600`) to lift the expanded panel above the soft keyboard.
  - **Defect (`BUG-06`)**: When expanded in **non-focusable browsing mode** (`FLAG_NOT_FOCUSABLE` set) over another app whose soft keyboard is already visible (the #1 real-world paste use case!), Android commonly reports `imeBottom = 0` to non-focusable `TYPE_APPLICATION_OVERLAY` windows. Consequently, the workspace panel can render *on top of* the user's keyboard, obstructing the input field or keys until Search is tapped.
- **Intended Behaviour**:
  - Avoid obscuring the active IME/input field as reliably as Android platform constraints permit: detect IME visibility where exposed by `WindowInsets` / Accessibility window bounds (when `QuickPasteAccessibilityService` is active) and bias vertical panel placement above the lower third when pasting into focused text inputs.

### Stage 12 — Lifecycle Transitions, Permissions & Teardown
- **Existing Behaviour**:
  - **`hideWhileInClipVault`**: `MainActivity` notifies `QuickBubbleCoordinator` when foregrounded/backgrounded; service sets `overlayRootView.visibility = View.GONE` when inside ClipVault, while keeping Compose lifecycle stuck at `ON_RESUME` (`BUG-10`).
  - **Overlay Permission Revoked Mid-Session**: Checked on `MainActivity.onResume` and wrapped around `WindowManager.addView`/`updateViewLayout` with `SecurityException` / `BadTokenException` guards; service self-stops if window attachment fails.
  - **`ACTION_STOP` / `onDestroy()`**: Cancels `serviceScope`, stops animators, removes both `overlayRootView` and `dismissTargetView` via `WindowManager.removeViewImmediate` / `removeView`, transitions manual `LifecycleRegistry` through `ON_PAUSE → ON_STOP → ON_DESTROY`, clears `ViewModelStore`, and updates `QuickBubbleCoordinator` state.
- **Intended Behaviour**:
  - Transition manual `LifecycleRegistry` to `ON_STOP` (or pause UI collectors) whenever `overlayRootView.visibility == View.GONE`, and restore `ON_RESUME` on `View.VISIBLE`, guaranteeing zero idle Room/DataStore collection and zero leaked `WindowManager` views.

---

## 3. Measurable Acceptance Criteria

1. **Zero Position/Theme Jump on Start**: Overlay attaches on frame 1 at saved `dockedEdge`, `verticalFraction`, and effective dark/light theme (0 frames at default fallback).
2. **Live Settings Sync**: Tapping "Reset Position" or switching `LEFT`/`RIGHT` in Settings moves an already-running bubble within **≤ 1 frame** without toggling the service off/on.
3. **Zero Window/Memory Leaks**: `WindowManager.removeView` succeeds cleanly across 20 start/stop/dismiss cycles with **0** `WindowLeaked` or LeakCanary reports.
4. **Zero Off-Screen Clipping**: Across portrait, landscape, gesture-nav, 3-button-nav, and display cutouts, 100% of collapsed orb and expanded panel bounds stay inside `QuickBubbleSafeBounds` (verified by `QuickBubbleEngineTest` + physical device QA).
5. **Direct Paste Reliability**: With `QuickPasteAccessibilityService` enabled, tapping a clip pastes into standard `EditText` / `Compose BasicTextField` / WebView inputs in ≥ 95% of test targets, and gracefully falls back to clipboard copy + toast when the target app blocks paste.

---

## 4. Missing Information & Unverified Assumptions

- **OEM Overlay Policies (ColorOS / OxygenOS / MIUI / OneUI)**: Exact `BOOT_COMPLETED` FGS behavior and background battery killer thresholds on Android 14–16 OEM ROMs have not been tested on physical hardware.
- **Android 12+ Untrusted Touch Opacity Thresholds**: Whether `0.54f` idle alpha or low user-selected `panelOpacity` triggers touch blocking on specific OEM Android 12–16 builds is **NOT VERIFIED**.
- **IME Detection Across Third-Party Keyboards (Gboard, SwiftKey, Samsung Keyboard)**: Floating keyboard mode and split-screen IME inset reporting to `TYPE_APPLICATION_OVERLAY` have not been tested on device.
- **Quick Bubble Handle Compactness on Small Displays (<360dp width)**: Exact clip row text truncation vs. compact rail width on narrow screens has not been visually verified beyond the two user screenshots provided during earlier turns.
