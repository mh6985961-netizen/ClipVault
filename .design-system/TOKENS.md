# ClipVault — Design Tokens (`TOKENS.md`)

## Typography Tokens (`ui/theme/Type.kt`)
- **Display / Headlines:** `SpaceGroteskFontFamily` (`res/font/space_grotesk.ttf`)
- **UI Body / Labels:** `PlusJakartaSansFontFamily` (`res/font/plus_jakarta_sans.ttf`)
- **Code / Metrics:** `JetBrainsMonoFontFamily` (`res/font/jetbrains_mono.ttf`)
- **Specialized Styles (`ClipVaultTextStyles`):**
  - `MonoClipBody` — Code blocks, URLs, regex previews, diff views
  - `MonoBadge` — Copy count (`×N`), revision version (`vN`), diff deltas
  - `TabularMetricSmall` — Character/word counts, timestamps, step counters

## Color & Atmosphere Tokens (`ui/theme/Color.kt`, `SeedPaletteEngine.kt`)
- **Curated Palettes (`AccentPalette`):** Lagoon Teal, Terracotta Clay, Botanical Moss, Harbor Cobalt, Midnight Plum, Ochre Atelier, plus continuous 360° `customSeedHue`.
- **Extended Semantic Colors (`ClipVaultThemeTokens.extendedColors`):**
  - `captureOnline`, `capturePaused`
  - `pinAccent`, `favoriteAccent`
  - `sensitiveContainer`, `onSensitiveContainer`
- **Ambient Surface Styles (`VaultSurfaceStyle`):** Clean Editorial, Radial Aura, Archival Dot Grid, Contour Lines.

## Spacing & Density Tokens (`ClipCardDensity`)
- **Screen Gutters:** `20.dp` horizontal (`LazyColumn` & `ModalBottomSheet` content padding)
- **Card Rhythm:** `16.dp` vertical spacing between feed items
- **Card Density Presets (`ClipCardDensity`):**
  - `COMPACT` (`cardPaddingDp = 12`, `previewMaxLines = 2`)
  - `BALANCED` (`cardPaddingDp = 15`, `previewMaxLines = 4`)
  - `SPACIOUS` (`cardPaddingDp = 18`, `previewMaxLines = 6`)

## Shape Tokens (`ui/theme/Shape.kt`, `ui/design/ExpressiveGeometry.kt`)
- `ExpressiveShapes.ClipCard` — `RoundedCornerShape(24.dp)`
- `ExpressiveShapes.HeroBanner` — `RoundedCornerShape(28.dp)`
- `ExpressiveShapes.SearchBar` — `RoundedCornerShape(28.dp)`
- `ExpressiveShapes.ToolTile` — `RoundedCornerShape(18.dp)`
- `ExpressiveShapes.BottomSheetTop` — `RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)`
- `ExpressiveShapes.Pill` — `CircleShape`
- `ArchivalNotchCardShape(cornerRadius = 26.dp, notchRadius = 6.dp)` — Pinned clip cards
- `ScallopedMedallionShape(lobes = 8, amplitudeFraction = 0.085f)` — Pinned clip badge & hero accents
- `ContinuousSquircleShape(exponent = 3.6f, samples = 72)` — Smooth icon medallions

## Motion Tokens (`ui/theme/Motion.kt`)
- `ExpressiveMotion.crispSpatialSpring()` — Borders, press scale, indicator morphs
- `ExpressiveMotion.effectsSpring()` — Color & alpha transitions
- `ExpressiveMotion.intSizeSpring()` — Card expand/collapse content size animations
- `ExpressiveMotion.expressiveTabTransition()` — Primary tab cross-fade + subtle scale
- Haptics: `performExpressiveTick()` and `performExpressiveConfirm()`
