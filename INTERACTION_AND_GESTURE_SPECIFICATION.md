# ClipVault — Interaction & Gesture Specification (`INTERACTION_AND_GESTURE_SPECIFICATION.md`)

> **Document Status**: Source-verified baseline audit (Documentation Stage — no code modifications applied).  
> **Primary Source Files**:
> - `app/src/main/java/com/example/ui/navigation/ClipVaultApp.kt`
> - `app/src/main/java/com/example/ui/design/ExpressiveFloatingDock.kt` (527 lines)
> - `app/src/main/java/com/example/ui/design/SwipeableExpressiveClipCard.kt` (197 lines)
> - `app/src/main/java/com/example/ui/design/ExpressiveAtmosphere.kt` (450 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickBubbleOverlayService.kt` (lines 900–1350)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleFloatingRoot.kt` (748 lines)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleWorkspacePanel.kt` (997 lines)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleClipRow.kt` (905 lines)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleDismissTarget.kt` (155 lines)

---

## 1. Interaction Model: Existing vs. Intended Behaviour

### Existing Behaviour (Observed in Source)
ClipVault provides gesture-rich direct manipulation across both its **Primary App** and **Quick Bubble Overlay**:

#### 1.1 Primary App Interaction Taxonomy
| Surface / Component | Gesture / Input | Existing Behaviour | Source Location |
| :--- | :--- | :--- | :--- |
| **`ExpressiveFloatingNavigationDock`** | Tap / Horizontal Drag Scrub | Tapping selects Vault / Collections / Tools / Settings. Horizontal drag (`detectHorizontalDragGestures`) scrubs across dock items continuously with haptic ticks. **Bug (`BUG-08`)**: `pointerInput(currentDestination)` uses `currentDestination` as the key (`line 173`), restarting the gesture recognizer whenever the finger crosses a destination boundary and interrupting smooth multi-tab scrubbing. | `ExpressiveFloatingDock.kt:1-527` |
| **`SwipeableExpressiveClipWrapper`** | Swipe Right / Swipe Left | Uses Material 3 `SwipeToDismissBox`: `StartToEnd` (right) copies clip to system clipboard; `EndToStart` (left) toggles pin status; returns `false` from `confirmValueChange` so card snaps back without dismissing. **Bug (`BUG-14`)**: `confirmValueChange` captures `onSwipeCopy` / `onSwipeTogglePin` without `rememberUpdatedState`, lacks `LocalReducedMotion` check, and exposes no TalkBack `customActions`. | `SwipeableExpressiveClipCard.kt:58-180` |
| **Vault Feed & Multi-Select** | Tap / Long-Press / Multi-Select | Tap opens clip detail/edit sheet; long-press enters multi-select mode (`selectedClipIds`), enabling bulk merge, move to collection, pin, export, or trash. `BackHandler` clears multi-select or active search/overlays before exiting screen. | `ClipVaultApp.kt`, `HomeScreen` |
| **Hero Vault Card (`ExpressiveHeroVaultCard`)** | Tap card / Tap Paste pill | Tapping card opens Insights; tapping `hero_paste_button` pastes from system clipboard. Button height is `36.dp` (`ExpressiveAtmosphere.kt:401`), relying on Material 3 `minimumInteractiveComponentSize` for vertical touch expansion rather than explicit 48dp hit target guarantee. | `ExpressiveAtmosphere.kt:258-449` |
| **Quick Actions / Speed Dial & Spotlight** | FAB Tap / Pull-to-Capture / Spotlight | Speed-dial FAB opens quick creation (New Clip, Paste Clipboard, Scan/QR, etc.); Spotlight search overlay filters clips/tools/collections using `SpotlightSearchEngine`. | `ClipVaultApp.kt` |
| **System Back Navigation** | System Back / Predictive Gesture | `ClipVaultApp.kt` manages custom tab/modal state with `BackHandler` hooks so secondary sheets, spotlight, multi-select, and detail panels pop cleanly before finishing `MainActivity`. | `ClipVaultApp.kt` |

#### 1.2 Quick Bubble Overlay Interaction Taxonomy
| Surface / Component | Gesture / Input | Existing Behaviour | Source Location |
| :--- | :--- | :--- | :--- |
| **Collapsed Orb (`OverlayTouchContainer`)** | Tap | Expands Fixed Bottom Pocket workspace (`expandWorkspace()`). Uses `SystemClock.uptimeMillis()`. | `QuickBubbleOverlayService.kt:935-1060` |
| **Collapsed Orb (`OverlayTouchContainer`)** | Long-Press | Triggers haptic pulse + launches `QuickBubbleCaptureActivity` focus trampoline to capture system clipboard on Android 10+. | `QuickBubbleOverlayService.kt` |
| **Collapsed Orb (`OverlayTouchContainer`)** | Drag + Fling | Direct `WindowManager.updateViewLayout()` translation with `VelocityTracker` fling projection to `LEFT`/`RIGHT` edge. **Bug (`BUG-15`)**: `ACTION_CANCEL` reads `velocityTracker` without calling `computeCurrentVelocity`. | `QuickBubbleOverlayService.kt:1049-1051` |
| **Collapsed Orb → Dismiss Zone** | Drag to Bottom Center | Shows `QuickBubbleDismissTarget`; magnetic enter/exit hysteresis locks bubble into circle; release triggers `TEMPORARILY_DISMISSED`. | `QuickBubbleDismissTarget.kt`, `QuickBubbleGeometryEngine.kt` |
| **Expanded Corner Handle (`QuickBubbleHandleOrb`)** | Tap / Long-Press | Tap collapses workspace; long-press captures clipboard. **Bug (`BUG-16`)**: When `useExternalTouchController = false`, uses `System.currentTimeMillis()` (wall clock) instead of monotonic `SystemClock.uptimeMillis()`. | `QuickBubbleFloatingRoot.kt:238, 253` |
| **Workspace Header** | Vertical/Horizontal Drag | Drags expanded panel within safe bounds via `WindowManager.updateViewLayout()`. | `QuickBubbleWorkspacePanel.kt` |
| **Workspace Header Buttons & Category Rail** | Tap | Search button (`36.dp`), Overflow button (`36.dp`), Search Clear (`28.dp`), Rail filter buttons (`38.dp`). **Bug (`BUG-07`)**: All four controls fall below Android's 48dp minimum interactive touch target standard. | `QuickBubbleWorkspacePanel.kt:721, 764, 785, 867` |
| **Workspace Clip Row (`QuickBubbleClipRow`)** | Tap / Swipe / Overflow / Inline Edit | Tap copies to clipboard (and executes Direct Paste via `QuickPasteAccessibilityService` if enabled); swipe reveals quick pin/delete/paste actions; inline editor allows modifying clip text directly in overlay (temporarily clearing `FLAG_NOT_FOCUSABLE`). | `QuickBubbleClipRow.kt:1-905` |
| **Outside Touch & System Back** | Tap outside / Back key | Outside tap (`MotionEvent.ACTION_OUTSIDE`) collapses workspace. **Bug (`BUG-04`)**: System Back key does **not** collapse workspace during normal non-focusable browsing (`FLAG_NOT_FOCUSABLE` blocks `dispatchKeyEvent`). | `QuickBubbleOverlayService.kt:1309-1316` |

### Intended Behaviour
- Every continuous drag gesture (`ExpressiveFloatingNavigationDock` scrub, collapsed orb drag, workspace header drag, clip row swipe) must stay uninterrupted across state updates until pointer up/cancel.
- All touch targets across both main app and Quick Bubble must satisfy Android's **48dp × 48dp** accessibility touch target requirement (visual pills may stay compact at 36–38dp while wrapped in a 48dp hit area or touch delegate).
- Every swipe gesture must expose an equivalent TalkBack `SemanticsPropertyReceiver.customActions` entry so screen-reader users can copy/pin/delete without horizontal swiping.
- All gesture time-threshold calculations must use monotonic `SystemClock.uptimeMillis()` (never wall-clock `System.currentTimeMillis()`).

---

## 2. Gesture Arbitration & Conflict Matrix

| Competing Gestures | Arbitration Mechanism | Current Risk |
| :--- | :--- | :--- |
| **Android Edge Back Gesture vs. Collapsed Bubble Drag** | Bubble sits at `LEFT`/`RIGHT` edge inside `TYPE_APPLICATION_OVERLAY` (above app content, below system gesture edge insets where OEMs prioritize system back). | On Android 10+ gesture navigation, starting a horizontal swipe strictly from the outermost 16–24dp edge can trigger OS Back instead of dragging the bubble unless `systemGestureExclusionRects` is declared on the collapsed orb view (currently **NOT SET** — physical device verification needed). |
| **Vertical `LazyColumn` Scroll vs. Horizontal `SwipeToDismissBox` / `QuickBubbleClipRow` Swipe** | Material 3 `SwipeToDismissBox` and custom `ClipRowGestureStateMachine` enforce horizontal touch-slop bias before locking horizontal drag. | Generally safe, but `SwipeableExpressiveClipWrapper` captures callbacks without `rememberUpdatedState` (`BUG-14`). |
| **`ExpressiveFloatingNavigationDock` Scrub vs. System Bottom Gesture Bar** | Floating dock sits above `navigationBarsPadding()` with bottom clearance. | `pointerInput(currentDestination)` restarts drag mid-scrub (`BUG-08`), causing jerky handoff across tabs. |
| **Expanded Workspace `ACTION_OUTSIDE` vs. Underlying App Input** | `FLAG_WATCH_OUTSIDE_TOUCH | FLAG_NOT_FOCUSABLE` delivers `ACTION_OUTSIDE` to collapse panel while letting tap pass through to underlying app. | Works when non-focusable, but disables `KEYCODE_BACK` interception (`BUG-04`). |

---

## 3. Accessibility & Semantics Audit

| Criterion | Existing State | Gap / Risk |
| :--- | :--- | :--- |
| **48dp Minimum Touch Targets** | Primary app mostly compliant via M3 components; `ExpressiveHeroVaultCard` Paste button is `36.dp` height; Quick Bubble workspace has 4 controls at `28.dp`–`38.dp` (`qb_search_clear`, `qb_search_button`, `qb_overflow_button`, `QuickBubbleRailButton`). | **FAIL** (`BUG-07`) in `QuickBubbleWorkspacePanel.kt`. |
| **`testTag` Coverage** | Strong `snake_case` `Modifier.testTag(...)` coverage across `hero_vault_card`, `hero_paste_button`, `qb_search_button`, `qb_overflow_button`, `qb_search_clear`, `qb_clip_row_*`, etc. | Consistent; maintain when refactoring sub-48dp wrappers. |
| **TalkBack `contentDescription` & `customActions`** | Icons generally carry `contentDescription` (or `null` for decorative icons beside text). Swipeable cards (`SwipeableExpressiveClipWrapper`, `QuickBubbleClipRow`) lack semantic `customActions` for swipe-right Copy / swipe-left Pin. | **PARTIAL** — TalkBack users cannot discover or invoke swipe-only shortcuts without opening detail/overflow menus (`BUG-14`). |
| **System Font Scaling (1.3x – 2.0x)** | Uses `sp` typography tokens (`ClipVaultTextStyles`). | **NOT VERIFIED** on device — compact `QuickBubbleClipRow` and `QuickBubbleWorkspacePanel` header risk text clipping/overlap at 1.5x–2.0x font scale. |
| **Keyboard / Switch Access** | Main app navigable via Compose focus traversal; Quick Bubble stays `FLAG_NOT_FOCUSABLE` unless Search/Edit is active. | Hardware keyboard / Switch Access cannot focus Quick Bubble rows while `FLAG_NOT_FOCUSABLE` is set. |

---

## 4. Measurable Acceptance Criteria

1. **Uninterrupted Dock Scrub**: Dragging continuously from tab 1 → tab 4 → tab 1 in `ExpressiveFloatingNavigationDock` fires zero `pointerInput` cancellations and selects every intermediate tab smoothly with a single gesture.
2. **100% Touch Target Compliance**: Every interactive element in `MainActivity` and `QuickBubbleWorkspacePanel` has an effective clickable/semantics bounding box of **≥ 48dp × 48dp** (verified via Compose semantics tree bounds or Layout Inspector).
3. **TalkBack Parity**: Every swipe-only action (`Copy`, `Pin/Unpin`, `Delete`) is exposed as a named TalkBack `CustomAccessibilityAction` on the card/row node.
4. **Monotonic Gesture Clocks**: `grep -rn "currentTimeMillis" app/src/main/java/com/example/ui/quickbubble` returns **0** matches inside gesture/press-timing paths.
5. **Callback Freshness**: Rebinding `SwipeableExpressiveClipWrapper` with a new `clip` or updated callback lambda invokes the latest lambda on the very next swipe (verified by unit/Compose test).

---

## 5. Missing Information & Unverified Assumptions

- **Edge Gesture Navigation Conflict on Collapsed Orb**: Whether OEM Android 14–16 edge-back zones steal horizontal drags from the docked collapsed orb (and whether `View.setSystemGestureExclusionRects` is needed on the orb's `52dp` strip) has **not** been tested on physical hardware.
- **Large Font Scale (1.5x–2.0x) & Display Size (Largest)**: Visual overflow/clipping inside `QuickBubbleWorkspacePanel`, `ExpressiveFloatingNavigationDock`, and `ExpressiveHeroVaultCard` is **NOT VERIFIED**.
- **TalkBack End-to-End Traversal**: Full screen-reader focus order and announcement clarity in both `MainActivity` and `QuickBubbleOverlayService` have **not** been audited on device.
