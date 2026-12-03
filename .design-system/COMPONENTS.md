# ClipVault — Reusable Component Catalog (`COMPONENTS.md`)

## Core Chrome & Navigation
- **`VaultAmbientBackdrop`** (`ExpressiveAtmosphere.kt`) — Renders theme-aware Canvas atmospheres respecting `reducedMotion`.
- **`ExpressiveFloatingNavigationDock`** (`ExpressiveFloatingDock.kt`) — Floating pill bottom navigation for compact screens (`< 680.dp`).
- **`ExpressiveMorphingSpeedDialFab`** (`ExpressiveFloatingDock.kt`) — Expandable FAB for Paste Clipboard, New Clip, Add Image (Photo Picker), and Tools.

## Vault Feed & Cards
- **`ExpressiveHeroVaultCard`** (`ExpressiveAtmosphere.kt`) — Streamlined vault summary with live clip counter ring, Paste Now CTA, and Vault Insights trigger (hidden when vault is empty or searching).
- **`SwipeableExpressiveClipWrapper`** (`SwipeableExpressiveClipCard.kt`) — Directional swipe-to-copy and swipe-to-pin wrapper around clip cards.
- **`ClipCardItem`** (`ClipCardItem.kt`) — Semantic accent spine, pinned archival notch geometry, masked sensitive previews with reveal toggle, smart tag pills, revision badge (`vN`), copy confirmation morph, and overflow menu.
- **`ExpressiveEmptyState` & `ExpressiveSkeletonCard`** (`ExpressiveComponents.kt`) — Calm illustrated empty states and loading shimmer placeholders.

## Interactive Studios & Modal Sheets
- **`ClipDetailModalSheet` & `ClipEditorModalSheet`** (`ClipDetailAndEditorSheets.kt`) — Full clip inspector with `ContextualSmartActionsStrip`, Smart Tag toggles, inline tag creator, and Revision History launch.
- **`MultiClipMergeAndQueueSheet`** (`MultiClipMergeAndQueueSheet.kt`) — Dual-mode studio for multi-clip merging (8 presets + custom delimiter + reorder + live preview) and step-by-step Sequential Paste Queue.
- **`ClipRevisionHistorySheet`** (`RevisionHistoryAndTagSheets.kt`) — Timestamped offline revision timeline with line-by-line LCS diff (`+Added`/`-Removed`) and one-tap version restore.
- **`SmartTagExplorerSheet` & `SharedCaptureReviewSheet`** (`RevisionHistoryAndTagSheets.kt`) — Color-coded Smart Tag manager/filter and Android `ACTION_SEND` share-capture review sheet.
- **`ThemeStudioSheet` & `InteractiveColorWheel`** (`ThemeStudioSheet.kt`, `InteractiveColorWheel.kt`) — Live stage preview, 360° touch-draggable color wheel, 6 curated palettes, 2×2 Canvas surface selectors, card density picker, and tap-to-copy M3 token ramp.
- **`VaultInsightsModalSheet`** (`VaultInsightsSheet.kt`) — 7-day activity sparkline, type breakdown, and top-copied clips.
- **`ExpressiveOnboardingOverlay`** (`ExpressiveOnboardingOverlay.kt`) — 3-stage interactive onboarding with Canvas sculpture, tap-to-peek sensitive redaction demo, and live theme picker.
- **`DevUtilitiesPanels`, `SnippetTemplatesPanel`, `AutoRoutingRulesPanel`** (`ui/screens/tools/`) — Offline Base64/URL/Hex/SHA studio, live highlighted Regex tester, Markdown previewer, `{{variable}}` snippet templates, and Smart Auto-Routing rules with live sample tester.

## Screen Heroes & Editorial Gallery Components (Part 12)
- **`ArchivalFolderTabShape` & `ExpressiveCollectionFolderCard`** (`ExpressiveScreenHeroes.kt`) — Procedural sculpted filing-folder silhouette with continuous cubic shoulder curve, soft accent wash, scalloped icon medallion, and live vault-share micro-bar.
- **`CollectionsAtelierHeroCard` & `CollectionDetailAtelierHero`** (`ExpressiveScreenHeroes.kt`) — Canvas organization-ratio ring gauge, multi-color proportional distribution strip, and elevated collection dossier header.
- **`SavedShowcaseHeroCard` & `VisualPinboardClipCard`** (`ExpressiveScreenHeroes.kt`) — Dual concentric Canvas arc gauge (Pinned + Favorites ratio), 1-tap Spotlight Copy pill for the most-reused saved clip, and 2-column editorial Visual Pinboard cards.
- **`ToolsWorkbenchHeroCard`** (`ExpressiveScreenHeroes.kt`) — Live Canvas buffer telemetry gauge (char/word/byte count) + 1-tap Recent Vault Clips loader pills.
- **`SettingsVaultIdentityHeroCard`, `VaultStorageCompositionBar`, `ExpressiveSettingsRowMedallion`, `ExpressiveOptionBottomSheet`** (`ExpressiveScreenHeroes.kt`) — Offline Vault Passport hero with privacy shield aura & capacity gauge, multi-segment storage composition bar, squircle row medallions, and M3 Expressive bottom-sheet option pickers.

## Apple-Grade Fluid Physics & Micro-Interaction System (Part 13)
- **`FluidPhysicsEngine` & `FluidPreset`** (`domain/motion/FluidPhysicsEngine.kt`) — Pure-Kotlin Apple Fluid Interfaces math: SwiftUI `(response, dampingFraction)` to Compose `(stiffness, dampingRatio)` harmonic oscillator conversion, UIScrollView logarithmic rubber-banding (`c = 0.55`), volume-preserving elastic capsule deformation, and capped exponential stagger curves.
- **`ExpressiveFloatingNavigationDock` (Spring Capsule Upgrade)** (`ExpressiveFloatingDock.kt`) — Solid Material 3 Expressive floating dock with a single continuous spring-driven sliding indicator pill, velocity-proportional elastic stretch/squash, and horizontal finger-drag tab scrubbing with haptic detents.
- **`FluidDynamicIslandToast`** (`FluidMicroInteractions.kt`) — Top-anchored Apple Dynamic Island-inspired floating status pill with path-drawn Canvas checkmark, semantic medallion badges, and interactive swipe-up rubber-band dismissal.
- **`fluidTactilePress`, `fluidDirectionalTabTransition`, `FluidNumberTicker`, `FluidAnimatedCheckmarkCanvas`, `FluidAnimatedPinIcon`, `FluidAnimatedStarIcon`, `FluidParticleBurst`** (`FluidMicroInteractions.kt`) — Touch-spotlight fingertip glow + subtle 3D micro-tilt, directional spatial parallax screen transitions, rolling digit odometer counters, path-drawn ticks, and elastic 8-ray micro-burst celebrations respecting `LocalReducedMotion`.

## Fluid Gestures, Spotlight Palette & Focus Reader (Part 14)
- **`FluidPullToCaptureContainer`** (`ui/design/FluidPullToCapture.kt`) — Nested-scroll elastic pull-to-capture header powered by Apple logarithmic rubber-banding (`FluidPhysicsEngine.rubberBandOffset`), radial Canvas arc progress indicator, threshold haptic detent, and bouncy spring settle.
- **`SwipeableExpressiveClipWrapper` (Apple Spring Upgrade)** (`ui/design/SwipeableExpressiveClipCard.kt`) — Velocity-responsive swipe-to-copy and swipe-to-pin card wrapper with `FluidPreset.BOUNCY` threshold bloom, angled pin tilt, and path-drawn `FluidAnimatedCheckmarkCanvas` release feedback.
- **`FluidSpotlightPaletteOverlay` & `SpotlightSearchEngine`** (`ui/screens/clips/FluidSpotlightPalette.kt`, `domain/tools/SpotlightSearchEngine.kt`) — Apple Spotlight / Raycast-inspired floating quick command & fuzzy subsequence search palette across 10 studio commands, vault clips (sensitive-body protected), collections, and snippet templates with matched-character highlighting and 1-tap Copy pills.
- **`ClipFocusReaderOverlay`** (`ui/screens/clips/ClipFocusReaderOverlay.kt`) — Full-screen distraction-free Focus Reader (scalable typography, Editorial/Monospace toggle, code line-number gutter, Find-in-Clip match highlighter with prev/next stepping) plus Apple **Large Type** Presentation Stage and Sensitive Privacy Shutter.

## Custom Spring-Based Physics Animation Library (Part 15)
- **`SpringPhysicsSolver`, `SpringConfig`, `SpringTokens`, `SpringAnimatorState`, `Spring2DSolver`** (`domain/motion/SpringPhysicsSolver.kt`) — Pure-Kotlin exact closed-form damped harmonic oscillator solver across all 3 physical regimes (`UNDERDAMPED`, `CRITICALLY_DAMPED`, `OVERDAMPED`), mid-flight velocity-preserving retargeting, 2D coupled spring kinematics, theoretical overshoot & settling-time analytics, and curve trajectory sampling.
- **`SpringTransitions`, `SpringAnimatedVisibility`, `SpringAnimatedContent`, `rememberPhysicsSpring`, `rememberPhysicsSpring2D`, `springMagneticPull`, `springStaggeredEntrance`** (`ui/motion/SpringAnimationLibrary.kt`) — Zero-tween spring transition factory and frame-synchronized analytical Compose physics hooks replacing standard linear/duration transitions across all screens, overlays, scrims, dynamic island toasts, cards, and modals while honoring `LocalReducedMotion`.
- **`SpringPhysicsLabModalSheet`** (`ui/motion/SpringPhysicsLabSheet.kt`) — Interactive motion laboratory in Settings featuring live Canvas harmonic displacement & velocity curves, live Response/Damping sliders, telemetry readouts (`k`, `ζ`, overshoot `%`, settle `ms`), a draggable 2D magnetic spring puck with velocity handoff, and a mid-flight retarget pulse demo.

## Dynamic Adaptive Icon & Wallpaper Color Engine (Part 16)
- **`DynamicIconResolver`, `LauncherIconVariant`, `DynamicIconInput`, `DynamicIconDecision`** (`domain/branding/DynamicIconSyncManager.kt`) — Pure-Kotlin centralized branding resolver mapping theme polarity (`Light` / `Dark` / `Follow System`), color source priority (`Custom Accent` / `Wallpaper Colors` / `Default ClipVault`), 6 curated palettes, arbitrary 360° custom seed hues (circular nearest-brand matching with honest launcher limitation notes), and Android 12/13+ capability reporting.
- **`AndroidLauncherIconController`** (`data/branding/AndroidLauncherIconController.kt`) — Safe, idempotent `PackageManager` activity-alias switcher across 15 manifest aliases (`LauncherDefault`, `LauncherLight`, `LauncherDark`, 6 light-accent & 6 dark-graphite accent variants) enabling target alias first (`DONT_KILL_APP`), preventing duplicate icons, and reconciling state on startup.
- **`AccentSourceSelectorBlock`, `DynamicWallpaperColorsBlock`, `AdaptiveAppIconSectionBlock`** (`ui/design/AdaptiveBrandingSection.kt`) — Integrated into Settings (`Appearance & Personalization`) with non-destructive Custom/Wallpaper/Default switching, live Material You detected wallpaper swatch preview, Android version compatibility badge, and live Light / Dark / Monochrome adaptive icon previews with active launcher status.
