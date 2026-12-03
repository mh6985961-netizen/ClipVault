---
name: clipvault-animation-and-gesture-engineering
description: ClipVault-specific physics, spring motion, gesture conflict resolution, and Quick Bubble origin-anchored geometry rules covering SpringAnimationLibrary, SpringPhysicsSolver, FluidPhysicsEngine, QuickBubbleGeometryEngine, and floating UI interactions.
metadata:
  project: ClipVault
  paired_guides:
    - .skills/engineering-guides/compose-animations-and-gestures/SKILL.md
    - .skills/android-official/jetpack-compose-performance/references/animation.md
---

# ClipVault Animation and Gesture Engineering

## 1. ClipVault Motion System Architecture
All motion in ClipVault MUST route through the centralized physics & motion tokens rather than ad-hoc hardcoded `tween(...)` calls:
- **Motion Tokens & Specs**: `app/src/main/java/com/example/ui/motion/SpringAnimationLibrary.kt` (`SpringTokens`, `SpringTransitions`, `LocalReducedMotion`).
- **Physics Solvers**:
  - `app/src/main/java/com/example/domain/motion/SpringPhysicsSolver.kt` (tested by `SpringPhysicsSolverTest`).
  - `app/src/main/java/com/example/domain/motion/FluidPhysicsEngine.kt` (tested by `FluidPhysicsEngineTest`).
- **Quick Bubble Geometry**: `app/src/main/java/com/example/domain/quickbubble/QuickBubbleGeometryEngine.kt` (tested by `QuickBubbleEngineTest`).

## 2. Origin-Anchored Quick Bubble Expansion Invariants
The Quick Bubble floating workspace (`QuickBubbleFloatingRoot.kt`, `QuickBubbleWorkspacePanel.kt`, `QuickBubbleOverlayService.kt`) uses **Fixed Bottom Pocket + True Origin Expansion**:
- The docked bubble stays cleanly anchored at its edge corner (left or right) with a compact layout and zero wasted dead space along the navigation rail.
- Expansion and collapse MUST originate from and return to the exact bubble corner anchor (`TransformOrigin` aligned to docked edge & bottom pocket), preserving visual continuity without jarring window jumps.
- Any geometry change MUST be validated with pure-JVM math tests in `QuickBubbleEngineTest.kt` across:
  - Left-edge vs right-edge dock positions.
  - Portrait and landscape / multi-window bounds.
  - IME open vs closed insets.
  - Drag-to-dismiss zone intersection (`QuickBubbleDismissTarget.kt`).

## 3. Gesture Safety & Interruption Rules
- **No Dropped Pointer Streams**: Inside `QuickBubbleFloatingRoot` drag handlers and clip row swipe gestures (`SwipeableExpressiveClipWrapper`), never put rapidly mutating coordinates or transient flags into `pointerInput(...)` keys; use `rememberUpdatedState(...)`.
- **Always Clean Up on Cancel**: `onDragCancel` / `finally` blocks MUST:
  - Hide `QuickBubbleDismissTarget`.
  - Snap the bubble back to the nearest valid screen edge (`QuickBubbleGeometryEngine`).
  - Reset pressed scale / elevation / swipe offsets so UI never freezes mid-gesture.
- **Scroll vs Horizontal Swipe Separation**: Swipeable clip cards inside `LazyColumn` MUST only consume horizontal drag past touch slop and yield vertical motion immediately to `LazyColumn`.
- **WindowManager Drag Coalescing**: When dragging the collapsed bubble across screen coordinates, update `WindowManager.LayoutParams` `(x, y)` directly on move events and run snap-to-edge spring animation via `Animatable` updating `WindowManager` only when rounded integer pixel coordinates change.

## 4. Reduced Motion & Battery Discipline
- Honor `LocalReducedMotion.current` across all springs, `VaultAmbientBackdrop`, dock pill morphing, and Quick Bubble transitions.
- Infinite decorative animations (e.g., ambient backdrop gradients) MUST pause when the Activity lifecycle is paused/stopped or when reduced motion is enabled.

## 5. Verification
- Run `gradle :app:testDebugUnitTest --tests "com.example.SpringPhysicsSolverTest" --tests "com.example.FluidPhysicsEngineTest" --tests "com.example.QuickBubbleEngineTest"`.
- Flag frame-pacing, touch-slop feel, and 90/120Hz fluidity as requiring physical-device verification via `clipvault-physical-device-qa`.
