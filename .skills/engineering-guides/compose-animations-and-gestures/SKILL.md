---
name: compose-animations-and-gestures
description: Official Jetpack Compose animation, physics, custom drawing, and pointer-input gesture engineering patterns for 60/120fps jank-free motion. Use when implementing or optimizing springs, drags, swipes, overlays, or custom Compose modifiers.
metadata:
  source: Official Android Developers Compose Documentation
  references:
    - https://developer.android.com/develop/ui/compose/animation/advanced
    - https://developer.android.com/develop/ui/compose/touch-input/pointer-input
    - https://developer.android.com/develop/ui/compose/graphics/draw/modifiers
    - kb://android/develop/ui/compose/animation/advanced
    - kb://android/develop/ui/compose/touch-input/pointer-input/drag-composables
    - kb://android/develop/ui/compose/custom-modifiers
---

# Jetpack Compose Animations and Gestures Engineering Guide

## 1. The Golden Rule: Defer State Reads to Layout & Draw Phases
Compose executes three phases per frame: **Composition → Layout → Drawing**. High-frequency animations and drag gestures MUST skip Composition whenever possible:
- **Position**: Prefer `Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }` (Layout phase) or `Modifier.graphicsLayer { translationX = ...; translationY = ... }` (Draw phase) over `Modifier.offset(x = ..., y = ...)` (Composition phase).
- **Scale, Alpha, Rotation, Clip, Transform Origin**: Always animate inside `Modifier.graphicsLayer { ... }`. Reading animated `Float`/`State<Float>` inside `graphicsLayer` invalidates ONLY the Draw/RenderNode layer with zero recomposition.
- **Color / Background / Canvas**: Use `Modifier.drawBehind { drawRect(animatedColor.value) }` or `Modifier.drawWithCache { ... }` instead of `Modifier.background(animatedColor.value)` when colors animate rapidly.
- **Avoid `Modifier.composed`**: Use `Modifier.Node` (`ModifierNodeElement`) for custom stateful modifiers to eliminate per-recomposition factory allocations.

## 2. Physics-Based Spring Interruption
- **Interruptible `Animatable`**: For gesture-driven surfaces (floating bubbles, swipeable rows, expandable sheets, docks), drive geometry with `Animatable` + `spring(dampingRatio, stiffness)` rather than fixed-duration `tween`.
- **Preserve Release Velocity**: Track pointer velocity with `VelocityTracker`, then pass `initialVelocity` into `animatable.animateTo(target, animationSpec, initialVelocity)` so flings feel physically continuous instead of stopping dead and re-accelerating.
- **Separate Spatial vs Effects Springs (Material 3 Expressive)**:
  - **Spatial springs** (position, size, bounds, expansion): slight controlled overshoot (`dampingRatio` ~ `0.75f–0.85f`) creates tactile physicality.
  - **Effects springs** (opacity, color, elevation tint): critically damped (`dampingRatio = 1.0f`, `DampingRatioNoBouncy`) so alpha/color never oscillates or clips past `[0f, 1f]`.
- **Snap Cleanly Under Reduced Motion**: Check system animator duration scale / reduced-motion preference (`LocalReducedMotion`); replace bouncy springs with crisp critically damped or immediate transitions without breaking state completion callbacks.

## 3. Pointer Input & Gesture Conflict Resolution
- **Respect Touch Slop**: Never commit a drag until pointer travel exceeds `viewConfiguration.touchSlop`, preventing micro-jitter during taps from triggering unintended drags.
- **Stable `pointerInput` Keys**: Keep `pointerInput(key1)` keys minimal and stable; if callbacks or state change inside a drag loop, wrap them with `rememberUpdatedState` instead of restarting the `pointerInput` coroutine mid-gesture! Restarting `pointerInput` while a finger is down drops the active pointer stream and causes stuck drags.
- **Explicit Cancellation Handling**: Always wrap drag loops with `try { ... } finally { ... }` (or use `onDragCancel` alongside `onDragEnd`) so pressed scale, scrim opacity, or dismiss-target visibility ALWAYS resets if the gesture is interrupted by a system dialog, IME, or window focus change.
- **Consume Events Intentionally**: Call `change.consume()` only when the gesture actually claims the axis (e.g., horizontal swipe vs vertical `LazyColumn` scroll) so parent scroll containers remain responsive.

## 4. Graphics Layer & Overdraw Discipline
- Keep `compositingStrategy = CompositingStrategy.Offscreen` strictly scoped to elements that require blend modes or alpha group flattening — unnecessary offscreen buffers increase GPU bandwidth on high-refresh-rate screens.
- Avoid animating `shadowElevation` every frame on large surfaces during drag; prefer pre-composed tonal surface separation or modest static elevation to avoid shadow-map thrashing.
- For animated ambient backdrops, throttle or pause infinite animations when the window is not visible (`Lifecycle.State.STARTED`) or when reduced motion is enabled.
