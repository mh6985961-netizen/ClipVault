---
name: clipvault-code-review
description: ClipVault-specific code review and refactoring gate verifying offline privacy, Room data preservation, signing config safety, main-thread ANR safety, Compose stability, accessibility, and scope discipline before completing any change.
metadata:
  project: ClipVault
  paired_rules: /AGENTS.md
---

# ClipVault Code Review & Refactoring Gate

## 1. Non-Negotiable Architecture & Safety Invariants
Reject or fix immediately if a diff violates ANY of the following:
- **Zero Unrequested Permissions**: No new `<uses-permission>` added to `AndroidManifest.xml` without explicit user approval. Never add `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `INTERNET` (ClipVault is 100% offline), or broad queries.
- **Signing & Build Integrity**: `signingConfigs` (`release`, `debugConfig`), `debug.keystore`, `namespace = "com.example"`, and `applicationId = "com.aistudio.clipvault.kvxrmp"` MUST remain completely untouched.
- **Clipboard History & Data Preservation**: Never add `.fallbackToDestructiveMigration()` to `ClipVaultDatabase`, never alter Room entity columns without a safe `Migration`, and never wipe user clips/collections/preferences during fixes or tests.
- **Offline Privacy**: Zero cloud telemetry, zero unrequested network calls, zero sensitive clipboard values printed to `Log.d` / `Log.i` / `Log.e`.
- **Scope Discipline**: During QA, bug-fix, or optimization tasks, do NOT sneak in redesigns, new product features, or unrelated refactors.

## 2. Main-Thread & Concurrency Review
- No `runBlocking` on `Dispatchers.Main` (especially DataStore or Room).
- No synchronous `File`, `BitmapFactory`, JSON serialization, or large regex loops inside Compose bodies or `Activity`/`Service` lifecycle callbacks.
- Every `try/catch` inside a `suspend` function rethrows `CancellationException`.
- Every `Service` `CoroutineScope` and `ClipboardManager` listener is cancelled/unregistered in `onDestroy()`.

## 3. Jetpack Compose & UI Review
- Every `LazyColumn`/`LazyRow` item block provides unique `key` and `contentType`.
- Rapidly changing states (IME insets, scroll offset, animation floats, drag positions) use `derivedStateOf`, `Modifier.offset { ... }`, or `Modifier.graphicsLayer { ... }` rather than recomposing parent containers.
- No hardcoded hex color strings in screens; all colors flow from `MaterialTheme.colorScheme` / `Theme.kt`.
- All interactive elements preserve `>= 48.dp` touch targets, `contentDescription` (or `null` for decorative icons), and existing `Modifier.testTag(...)` identifiers.
- `LocalReducedMotion` is respected on new or modified animations.

## 4. Verification & Honesty Audit
Before finalizing any task, verify:
- [ ] Every modified file was inspected prior to editing.
- [ ] `compile_applet` succeeded after the final edit.
- [ ] Relevant pure-JVM regression tests executed and passed.
- [ ] Any check that could NOT run in AI Studio (physical-device frame pacing, visual layout rendering, Robolectric if rate-limited) is explicitly labeled as **not verified on device** rather than claimed as verified.
