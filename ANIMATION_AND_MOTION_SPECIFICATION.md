# ClipVault — Animation & Motion Specification (`ANIMATION_AND_MOTION_SPECIFICATION.md`)

> **Document Status**: Source-verified baseline audit (Documentation Stage — no code modifications applied).  
> **Primary Source Files**:
> - `app/src/main/java/com/example/domain/motion/SpringPhysicsSolver.kt` (568 lines)
> - `app/src/main/java/com/example/domain/motion/FluidPhysicsEngine.kt` (162 lines)
> - `app/src/main/java/com/example/ui/motion/SpringAnimationLibrary.kt` (917 lines)
> - `app/src/main/java/com/example/ui/theme/ExpressiveMotion.kt` (referenced by UI surfaces)
> - `app/src/main/java/com/example/ui/design/ExpressiveAtmosphere.kt` (450 lines)
> - `app/src/main/java/com/example/data/quickbubble/QuickBubbleOverlayService.kt` (lines 700–1450)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleFloatingRoot.kt` (748 lines)
> - `app/src/main/java/com/example/ui/quickbubble/QuickBubbleWorkspacePanel.kt` (lines 1–350)

---

## 1. Motion Philosophy: Existing vs. Intended Behaviour

### Existing Behaviour (Observed in Source)
ClipVault implements **two distinct motion architectures** across its two UI surfaces:

1. **Primary App (Jetpack Compose Spring & `Modifier.Node` System)**:
   - Backed by a custom, pure-Kotlin **closed-form analytical damped harmonic oscillator** (`SpringPhysicsSolver.kt`) solving all three damping regimes analytically without discrete numerical drift:
     - **Underdamped** ($\zeta < 1$): exponentially decaying sinusoid $x(t) = e^{-\zeta\omega_n t}(A\cos\omega_d t + B\sin\omega_d t)$.
     - **Critically damped** ($\zeta = 1$): $x(t) = (A + Bt)e^{-\omega_n t}$.
     - **Overdamped** ($\zeta > 1$): dual real exponential decay.
   - Paired with `FluidPhysicsEngine.kt` for magnetic edge attraction, rubber-band resistance (`rubberBandClamp`), velocity-weighted settling, and gesture inertia helpers.
   - Exposes reusable Compose `Modifier.Node` effects and transition helpers in `SpringAnimationLibrary.kt`:
     - `SpringTokens` presets (spatial/bouncy vs. effects/critically damped stiffness & damping ratios).
     - `SpringPressNode` / `springPressScale` (tactile scale + optional subtle tilt on press, reading `LocalReducedMotion`).
     - `SpringStaggeredEntranceNode` / staggered list/section entry transitions.
     - `SpringTransitions` (navigation enter/exit and shared container transitions).
   - Ambient surface depth (`VaultAmbientBackdrop` in `ExpressiveAtmosphere.kt`) is **static cached geometry** (`Modifier.drawWithCache`), not a continuous per-frame ticker; `ExpressiveHeroVaultCard` animates only the 270° capacity ring sweep via `animateFloatAsState(ExpressiveMotion.spatialSpring())` and numeric changes via `FluidNumberTicker`.

2. **Quick Bubble Floating Overlay (Hybrid `ValueAnimator` + Compose Spring System)**:
   - **Window-Level Translation (`WindowManager` X/Y)**: Driven by Android `ValueAnimator` inside `QuickBubbleOverlayService` using `QuickBubbleGeometryEngine.evaluateSnapEase(t)` (overshoot/settle curve for edge docking, ~280–340ms) and collapse shrink timing (`340ms` fallback / synchronized settle).
   - **Intra-Window Morph (Collapsed Orb ↔ Expanded Workspace Panel)**: Driven by Compose `animateFloatAsState` / spring transitions inside `QuickBubbleFloatingRoot.kt` (`graphicsLayer` `scaleX`, `scaleY`, `alpha`, `transformOrigin` anchored to the bubble's exact screen origin).
   - **Dismiss Target Entrance & Magnetic Lock-In (`QuickBubbleDismissTarget.kt`)**: Driven by Compose spring animations reacting to `dismissTargetVisible` and `isOverDismissTarget` (`isLockedInDismissZone`).
   - **Clip Row Gestures (`QuickBubbleClipRow.kt`)**: Swipe reveal offset and press feedback driven by Compose `Animatable` / spring specs.

### Intended Motion Behaviour
- **Physics-first, interruptible motion**: Every spatial transition (drag → fling → edge snap, expand → mid-flight tap → collapse, tab scrub → release) must preserve initial velocity and interrupt cleanly without visual jumps or frozen intermediate states.
- **Unified Origin-Anchored Expansion**: Expanding the Quick Bubble must visually bloom *out of* the exact collapsed orb position and collapse *back into* the exact orb coordinates, with zero handle-position jump between collapsed and expanded states.
- **Strict Reduced-Motion Compliance**: When `LocalReducedMotion.current == true` (user setting or Android OS `ANIMATOR_DURATION_SCALE == 0f`), all spatial overshoots, staggers, scale bounces, and spring sweeps must degrade immediately to instant state changes or short (`≤ 120ms`) opacity crossfades.
- **Zero Idle Frame Rendering**: Zero `InfiniteTransition` or active `Choreographer` callbacks when the UI is visually resting.

---

## 2. Motion Token & Physics Inventory (Source-Verified)

| Subsystem | Engine / API | Parameters / Mechanics | Purpose | Reduced-Motion Support |
| :--- | :--- | :--- | :--- | :--- |
| **Analytical Spring Core** | `SpringPhysicsSolver.kt` | Closed-form $\omega_n = \sqrt{k/m}$, $\zeta = c / (2\sqrt{km})$; supports under/critical/overdamped + `settleTime()` estimation | Deterministic physics evaluation & unit-testable trajectories | N/A (pure solver) |
| **Fluid Gesture Helpers** | `FluidPhysicsEngine.kt` | Rubber-band clamping, magnetic pull falloff, fling projection | Pull-to-capture, dock scrubbing, dismiss magnetism | Callers control snap |
| **Compose `Modifier.Node` Library** | `SpringAnimationLibrary.kt` | `SpringTokens` + `Modifier.Node` press/entrance/bounce nodes + `SpringTransitions` | Primary app buttons, cards, screens, sheets | Respects `LocalReducedMotion` in press/transition helpers |
| **Hero Capacity Gauge** | `ExpressiveAtmosphere.kt:277` | `animateFloatAsState(ExpressiveMotion.spatialSpring())` | Radial 270° vault usage arc | **Gap**: `reducedMotion` parameter passed to `ExpressiveHeroVaultCard` is **not applied** to `animateFloatAsState` spec (lines 264, 277-281) |
| **Ambient Backdrop** | `ExpressiveAtmosphere.kt:66` | `Modifier.drawWithCache` (static radial halos / dot matrix / grid) | Editorial studio depth with 0% idle GPU churn | Static (zero motion); `reducedMotion` param unused |
| **Swipeable Clip Card** | `SwipeableExpressiveClipCard.kt` | Material 3 `SwipeToDismissBox` + spring reveal | Swipe-right copy, swipe-left pin | **Gap**: No `LocalReducedMotion` short-circuit (`BUG-14`) |
| **Floating Nav Dock** | `ExpressiveFloatingDock.kt` | Horizontal drag scrub + indicator spring | Tab switching via tap or continuous scrub | **Gap**: `pointerInput(currentDestination)` restarts gesture mid-scrub (`BUG-08`) |
| **Bubble Edge Dock Snap** | `QuickBubbleOverlayService.kt` | `ValueAnimator` + `QuickBubbleGeometryEngine.evaluateSnapEase()` updating `WindowManager` `x`/`y` | Post-drag fling & snap to left/right screen edge | Uses `ValueAnimator` (OS animator duration scale applies; app `reducedMotion` flag not explicitly wired to duration) |
| **Bubble ↔ Panel Morph** | `QuickBubbleFloatingRoot.kt` | `graphicsLayer` `scaleX`/`scaleY`/`alpha` + computed `TransformOrigin` | Origin-anchored expansion/collapse between orb and workspace | Partially guarded; collapse timeout (`340ms`) is hardcoded in service |
| **Dismiss Target** | `QuickBubbleDismissTarget.kt` | Spring entrance + magnetic hover scale/color shift | Bottom drop zone during bubble drag | Animated via Compose specs |

---

## 3. Architectural Weaknesses & Motion Risks

| ID | Risk / Defect | Verified Source Location | Observable Symptom |
| :--- | :--- | :--- | :--- |
| **MOT-01** | **Top-edge expansion origin mismatch & handle teleport (`BUG-05`)** | `QuickBubbleGeometryEngine.kt:82, 389`; `QuickBubbleWorkspacePanel.kt:233, 594-620`; `QuickBubbleFloatingRoot.kt:651-659` | `isHandleAtTopPocket` is hardcoded `false` and `QuickBubbleWorkspacePanel` always pins the expanded handle to the bottom corner (`BottomStart`/`BottomEnd`), while `QuickBubbleFloatingRoot` places the collapsed handle at `handleOffsetYDp - 2f`. Expanding from the upper ~30% of the screen clamps `desiredTopY` at `minY`, causing the handle to jump from top to bottom during expand/collapse. Additionally, a 6dp protrusion mismatch (`HANDLE_OVERLAP_PROTRUSION_DP = 18f` vs `12.dp` panel padding) creates subtle horizontal drift. |
| **MOT-02** | **Dual animation engines (`ValueAnimator` vs Compose) across collapse handoff** | `QuickBubbleOverlayService.kt` collapse path vs `QuickBubbleFloatingRoot.kt` | Window bounds shrink uses a `340ms` delayed fallback timer in `QuickBubbleOverlayService` rather than strictly observing Compose's animation completion callback in all cancellation branches; rapid double-taps during collapse can visually clip the shrinking panel before scale reaches `0f`. |
| **MOT-03** | **Incomplete `reducedMotion` propagation** | `ExpressiveAtmosphere.kt:264, 277-281`; `SwipeableExpressiveClipCard.kt`; `QuickBubbleOverlayService.kt` | In-app "Reduced Motion" toggle is accepted by `ExpressiveHeroVaultCard` and `VaultAmbientBackdrop` but unused inside them, and `QuickBubbleOverlayService` `ValueAnimator` snap durations do not check `userPrefs.reducedMotion`. |
| **MOT-04** | **`ACTION_CANCEL` passes uncomputed velocity into snap physics (`BUG-15`)** | `QuickBubbleOverlayService.kt:1049-1051` | When a drag is interrupted by `ACTION_CANCEL` (incoming call, gesture nav steal, screen lock), `velocityTracker?.xVelocity` is read without calling `computeCurrentVelocity(1000, maxFlingVelocityPx)`, feeding stale or `0f` velocity into `handleRawBubbleDragEnd`. |
| **MOT-05** | **Tab-scrub gesture resets mid-motion (`BUG-08`)** | `ExpressiveFloatingDock.kt:173` | `pointerInput(currentDestination)` cancels and restarts `detectHorizontalDragGestures` whenever the finger crosses a destination boundary, breaking fluid single-gesture multi-tab scrubbing. |
| **MOT-06** | **Cold-start bubble coordinate/theme flash (`BUG-03`)** | `QuickBubbleOverlayService.kt:216-225, 373` | First frame of overlay attaches at default `RIGHT` / `0.68f` and default theme before DataStore emits saved preferences, causing a visible 1-frame snap/flash. |

---

## 4. Measurable Acceptance Criteria

1. **Zero Origin Teleport**: For every bubble Y-position from `0.0f` (top safe bound) to `1.0f` (bottom safe bound) on both `LEFT` and `RIGHT` edges, the horizontal and vertical delta between the collapsed orb center and the expanded handle center at animation `t = 0` and `t = 1` must be **≤ 2 dp** (or explicitly follow a unified smooth spring trajectory when clamping near screen edges).
2. **Interruptibility**: Rapidly toggling expand/collapse 10 times at 150ms intervals, or grabbing the bubble mid-edge-snap, must never leave the window stuck at intermediate scale/alpha, clipped to collapsed size while expanded, or stuck at expanded size while collapsed.
3. **Reduced-Motion Fidelity**: With `UserPreferences.reducedMotion = true`, all Compose springs (`ExpressiveHeroVaultCard`, `SpringAnimationLibrary`, `QuickBubbleFloatingRoot`) and `QuickBubbleOverlayService` snap animators must complete in **≤ 120 ms** (fade only) or **0 ms** (instant snap) with zero overshoot.
4. **Analytical Physics Accuracy**: `SpringPhysicsSolverTest` and `FluidPhysicsEngineTest` pass 100% of pure-JVM assertions (critical damping zero overshoot, monotonic settling, energy conservation bounds).
5. **Idle GPU Silence**: With UI idle for 2 seconds (main app or expanded/collapsed Quick Bubble), `Choreographer` renders **0 frames/sec** (verified via Perfetto or Android Developer Options "Show surface updates").

---

## 5. Missing Information & Unverified Assumptions

- **Actual 90Hz/120Hz Motion Feel**: Overshoot amplitude, spring stiffness, and edge-snap deceleration curves have **not** been visually inspected on physical high-refresh-rate hardware (no emulator/video recording available in AI Studio).
- **OS `ANIMATOR_DURATION_SCALE = 0f` Behavior**: Behaviour of `QuickBubbleOverlayService` `ValueAnimator` callbacks when Android Developer Options sets Animator Duration Scale to `0x` (or system "Remove animations" is enabled) has not been tested on device.
- **Hardware Layer Clipping Under OEM Rounded Displays**: Whether `graphicsLayer` scaling inside `TYPE_APPLICATION_OVERLAY` clips shadows or corners on curved/waterfall displays is unverified.
