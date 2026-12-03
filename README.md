<div align="center">

# ClipVault

**100% Offline-First, Privacy-Focused Clipboard Manager for Android**

Built with Kotlin, Jetpack Compose, Material 3 Expressive, Room, and a system-wide Quick Bubble overlay.

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-teal.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%20(API%2026%2B)-brightgreen.svg)]()
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF.svg)]()
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4.svg)]()

</div>

---

## Overview

**ClipVault** is a fast, local-only Android clipboard manager and developer snippet workspace. It requires **no internet permission**, sends **zero telemetry**, and keeps all clipboard history, collections, and sensitive masks strictly on-device.

### Key Features

- **Vault & Smart Search** — Instant offline search across clip titles, content, and collections with quick filters, smart tags, sensitive-content masking, and swipe actions.
- **Collections & Saved** — Organize clips into custom color-coded folders, pin important items, star favorites, and browse revision history.
- **Quick Bubble Floating Overlay** — Persistent, edge-docked floating handle with:
  - **Single Tap**: Expand/collapse the compact clipboard workspace over any app, remembering your last opened tab.
  - **Press & Hold**: Capture the current clipboard cleanly on Android 10+.
  - **1-Tap Direct Paste**: Optional Accessibility-powered direct paste into focused fields (with safe clipboard-copy fallback).
  - **Drag to Edge / Dismiss**: Smooth Messenger-style cross-edge snapping and bottom dismiss target.
- **Built-in Clipboard Tools** — Text transforms, developer codecs (Base64, URL, JSON, hashes), diff/compare, regex tester, snippet templates, auto-routing rules, and QR generator.
- **Personalization & Privacy** — System/Light/Dark themes, Material You dynamic color or custom accent palettes, optional biometric Vault Lock, and JSON backup/restore.

---

## Architecture

ClipVault uses a clean, 100% offline-first **MVVM** architecture with manual constructor dependency injection (`DefaultAppContainer`):

- **UI**: Jetpack Compose + Material 3 + physics-driven spring animations (`SpringTokens`, `FluidMicroInteractions`, `PredictiveBackHandler`).
- **Persistence**: Room (`ClipVaultDatabase` with non-destructive migrations) + Preferences DataStore + synchronous `SharedPreferences` startup snapshot for zero theme flash.
- **Background**: `QuickBubbleOverlayService` + optional `QuickPasteAccessibilityService`.

See [ARCHITECTURE.md](ARCHITECTURE.md) for full subsystem details.

---

## Download & Install

Grab the latest signed release APK from **[GitHub Releases](../../releases)** (`Clipvault.apk`).

> **Note on Android Sideloading:** Because ClipVault declares `SYSTEM_ALERT_WINDOW` (Quick Bubble) and optional `BIND_ACCESSIBILITY_SERVICE` (1-Tap Paste), Android Play Protect may warn when installing from a browser or messaging app. ClipVault requests **zero `INTERNET` or storage permissions**. You can also install directly via ADB:
> ```bash
> adb install -r Clipvault.apk
> ```

---

## Build From Source

### Prerequisites
- JDK 17+
- Android SDK (compileSdk / targetSdk configured in `app/build.gradle.kts`)
- Gradle 9.3+

### Build & Test
```bash
# Run pure-JVM unit tests
gradle :app:testDebugUnitTest

# Build debug APK
gradle :app:assembleDebug

# Build R8-minified release APK (requires keystore env vars or debug signing)
gradle :app:assembleRelease
```

---

## License

ClipVault is free software licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) for details.
