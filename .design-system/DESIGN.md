# ClipVault — Design System Direction (`DESIGN.md`)

## Visual Thesis
An expressive editorial offline clipboard vault built natively in Kotlin and Jetpack Compose with Google's Material 3 Expressive design language: calm breathing room, purposeful typography contrast (`Space Grotesk` + `Plus Jakarta Sans` + `JetBrains Mono`), tactile spring motion, bespoke surface atmospheres, and zero visual clutter.

## Visual Personality & Mood
- **Calm Archival Precision:** Every screen centers on a single primary focal point with generous `20.dp` screen gutters and borderless tonal pills rather than noisy outlined chip stacks.
- **Tactile & Organic Geometry:** Pinned clips receive a distinctive `ArchivalNotchCardShape` with a `ScallopedMedallionShape` pin emblem; floating chrome uses soft squircles and floating pill docks.
- **Trustworthy Local-First Craft:** Subtle status indicators communicate foreground clipboard capture and offline privacy without alarming banners or duplicate status pills.

## Typography Direction
- **Display & Headlines (`Space Grotesk`):** Geometric editorial authority for screen titles, hero counters, and modal sheet headers.
- **Body & UI Labels (`Plus Jakarta Sans`):** High-legibility humanist sans for clip content, action buttons, and calm filter pills.
- **Code, Links & Tabular Metrics (`JetBrains Mono`):** Monospace clarity for code blocks, URLs, SHA hashes, regex match offsets, revision diffs, and copy counters (`fontFeatureSettings = "tnum"`).

## Color Philosophy
- **Perceptual Seed Engine (`SeedPaletteEngine`):** Generates harmonious Light & Dark Material 3 color schemes from any 0°–360° hue via the interactive color wheel, alongside 6 curated editorial palettes (Lagoon Teal, Terracotta Clay, Botanical Moss, Harbor Cobalt, Midnight Plum, Ochre Atelier) and Android 12+ Dynamic Color.
- **Semantic Accents:** Distinct container/content tokens for clip types (`TEXT`, `LINK`, `CODE`, `EMAIL`, `PHONE`, `IMAGE`), pinned clips, favorites, and sensitive masked items.

## Layout & Component Philosophy
- **Mobile-First, Adaptive-Always:** Compact screens use the floating `ExpressiveFloatingNavigationDock`; wide screens (`>= 680.dp`) automatically transition to a Material 3 `NavigationRail` with `widthIn(max = 760.dp)` centered feeds.
- **Progressive Disclosure:** Secondary controls (Sort, Timeframe, Smart Tag management, Vault Insights, Merge Studio, Revision History) live inside crisp `ModalBottomSheet`s rather than crowding primary feeds.
- **Zero Dead-End UI:** Every pill, button, menu item, and contextual action maps to a real offline implementation.

## Motion Philosophy
- **Spring-First (`ExpressiveMotion`):** Tactile spatial springs for press scale (`0.985f`), card expansion, floating dock pill indicators, and Speed-Dial FAB morphing, plus a user-controlled **Reduced Motion** preference in Settings.
