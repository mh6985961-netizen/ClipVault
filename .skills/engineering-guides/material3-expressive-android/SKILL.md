---
name: material3-expressive-android
description: Official Material Design 3 and Material 3 Expressive guidance for native Android Jetpack Compose applications — tonal surface hierarchy, dynamic color with deterministic fallback, expressive typography, spring motion, and canonical adaptive layouts.
metadata:
  source: Official Material Design 3 & Android Developers Documentation
  references:
    - https://m3.material.io/
    - https://developer.android.com/develop/ui/compose/designsystems/material3
    - kb://android/develop/ui/compose/designsystems/material3
    - kb://android/design/ui/mobile/guides/foundations/accessibility
---

# Material 3 & Material 3 Expressive Engineering Guide

## 1. Color System & Tonal Surface Hierarchy
- **Semantic Roles Only**: Never hardcode hex values in screen Composables; consume `MaterialTheme.colorScheme` (`surface`, `surfaceContainerLowest` through `surfaceContainerHighest`, `primary`, `primaryContainer`, `secondaryContainer`, `outlineVariant`).
- **Tonal Elevation Over Heavy Shadows**: Separate foreground cards, docks, chips, and sheets using Material 3 surface container tiers (`surfaceContainerLow`, `surfaceContainer`, `surfaceContainerHigh`, `surfaceContainerHighest`) rather than stacked drop shadows.
- **Dynamic Color + Deterministic Seed Fallback**: Support Android 12+ `dynamicLightColorScheme` / `dynamicDarkColorScheme` when user prefers wallpaper theming, paired with deterministic seed palettes for consistent brand identity and pre-API 31 devices.
- **No Startup Theme Flash**: Synchronize `AppCompatDelegate` / window background / system bar light-dark appearance BEFORE the first frame is drawn, matching the persisted user theme mode.

## 2. Expressive Typography & Visual Rhythm
- Use `MaterialTheme.typography` with deliberate hierarchy contrast (display/headline for screen anchors, titleMedium/bodyLarge for primary content, labelMedium/bodySmall for metadata timestamps and badges).
- Bundle local `.ttf` font families in `res/font/` for zero-network offline rendering; never rely on runtime downloadable fonts for offline-first apps.
- Respect user font scaling (`sp` for text, flexible min-height containers instead of fixed heights that clip scaled text).

## 3. Expressive Shape & Component Craft
- Differentiate functional tiers through shape contrast:
  - Large containers / modal sheets: generous rounded corners (`24.dp–28.dp`).
  - Content cards & list rows: balanced medium-large radii (`16.dp–20.dp`).
  - Action pills, badges, segmented toggles: full pill (`CircleShape`) or compact `12.dp` radii.
- Avoid nested cards inside cards and redundant divider clutter; use generous `8.dp`-grid spacing and subtle hairline `outlineVariant` borders only when surface contrast is low.
- Use Material Symbols (`Icons.Rounded` / `Icons.Outlined` / `Icons.AutoMirrored`) consistently with filled state for active/selected destinations and outlined state for inactive destinations.

## 4. Expressive Motion & Tactile Feedback
- Expressive M3 motion uses physics springs for spatial transitions (morphing buttons, dock selection pills, expanding panels) paired with smooth critically damped curves for opacity/color changes.
- Pair meaningful state transitions (pin, copy, archive, dismiss threshold) with subtle Android `HapticFeedbackConstants` / `LocalHapticFeedback` when haptics are enabled.
- Always honor reduced-motion preferences so expressive springs degrade gracefully.

## 5. Adaptive & Edge-to-Edge Discipline
- Call `enableEdgeToEdge()` and handle `WindowInsets` (`statusBars`, `navigationBars`, `ime`, `displayCutout`) explicitly via `Scaffold(contentWindowInsets = ...)` and `imePadding()` / `navigationBarsPadding()`.
- Support Window Size Classes (`Compact`, `Medium`, `Expanded`) with width-constrained content (`widthIn(max = ...)`) and canonical adaptive patterns (`NavigationBar` / floating dock on Compact, `NavigationRail` on Medium/Expanded) without reading fixed screen pixels from `LocalConfiguration`.
