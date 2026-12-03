---
name: clipvault-compose-optimization
description: ClipVault-specific Jetpack Compose recomposition, stability, LazyColumn key/contentType, and phase-deferral engineering rules across ClipVaultApp, Home, Favorites, Collections, Tools, Settings, Spotlight, and Quick Bubble panels.
metadata:
  project: ClipVault
  paired_official_skill: .skills/android-official/jetpack-compose-performance/SKILL.md
---

# ClipVault Jetpack Compose Optimization

## 1. Navigation & Root Recomposition Discipline (`ClipVaultApp.kt`)
- **IME / WindowInsets Reads**: Never read `WindowInsets.ime.getBottom(density)` directly inside the top-level `ClipVaultApp` composition body without isolating it in `remember { derivedStateOf { ... } }`, or every keyboard frame will recompose the entire navigation host.
- **Scope State Reads Downward**: Pass narrow immutable state slices and stable callbacks (`remember(viewModel) { ... }` or method references) into screens (`HomeScreen`, `FavoritesScreen`, `CollectionsScreen`, `ClipboardToolsScreen`, `SettingsScreen`) rather than passing mutable holders or broad rapidly changing objects.
- **Back Navigation**: Preserve type-safe navigation / `BackHandler` invariants on all secondary screens and overlay sheets (`FluidSpotlightPalette`, `SpringPhysicsLabSheet`, `QuickBubbleCustomizeSectionsSheet`).

## 2. LazyColumn & LazyRow Requirements Across ClipVault
Every lazy list in ClipVault MUST specify BOTH stable `key` AND `contentType`:
- `HomeScreen.kt`: pinned/recent clip feeds, category filter chips, quick search results.
- `FavoritesScreen.kt`: favorite clips feed.
- `CollectionsScreen.kt`: collection cards and collection-scoped clips.
- `ClipboardToolsScreen.kt`: templates, auto-routing rules, transform actions.
- `SettingsScreen.kt`: preference sections and icon picker grid.
- `FluidSpotlightPalette.kt`: live spotlight results (use `key = { "spotlight_${it.clip.id}" }`, `contentType = { "spotlight_result" }`).
- `QuickBubbleWorkspacePanel.kt`: overlay clip rows (`key = { it.id }`, `contentType = { it.contentType }`).

Rules:
- Keys MUST be unique across all sections in the same `LazyColumn` (prefix static header/footer/empty items like `"header_pinned"`, `"empty_state"`).
- Never run `.filter()`, `.sortedBy()`, or `.groupBy()` inline inside `LazyColumn` item lambdas; compute inside `remember(inputs) { ... }` / `derivedStateOf { ... }` or upstream in `ClipVaultViewModel`.

## 3. State Stability & Compose Compiler Reports
- Annotate UI models in `ui/state/ClipVaultUiState.kt` and `domain/quickbubble/QuickBubbleModels.kt` carefully; verify via `app/build/compose_compiler/app_debug-classes.txt` whether `List<T>` parameters or third-party types cause instability.
- Remember Kotlin 2.x Strong Skipping Mode (enabled by default in Compose compiler `2.4.21`):
  - Skippable composables compare unstable parameters by instance equality (`===`) and stable parameters by structural equality (`==`).
  - Creating fresh `List` instances on unrelated state changes STILL triggers recomposition of downstream list composables if the list reference changes! Keep unrelated UI flags (like snackbar/sheet visibility) decoupled from clip list emission where possible.
- Avoid backwards writes (mutating `MutableState` during composition).

## 4. Phase Deferral & Graphics Hygiene
- Defer scroll-dependent and gesture-dependent visual updates (floating dock hide/show, swipe-to-pin reveal, bubble drag/expansion, ambient backdrop drift) to Layout (`Modifier.offset { ... }`) or Draw (`Modifier.graphicsLayer { ... }`, `Modifier.drawBehind { ... }`).
- Never animate `Dp` sizes inside deep clip lists during scroll; prefer scale/alpha/translation in `graphicsLayer`.

## 5. Verification
- Inspect `app/build/compose_compiler/app_debug-composables.txt` before and after edits.
- Run `compile_applet` and pure-JVM unit tests (`PerformanceOptimizationTest`, `SpotlightSearchEngineTest`, `ClipVaultUiAndQrTest`).
