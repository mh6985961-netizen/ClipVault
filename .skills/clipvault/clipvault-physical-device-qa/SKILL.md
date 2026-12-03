---
name: clipvault-physical-device-qa
description: Structured physical-device QA protocol for ClipVault when the user tests APK builds on their real Android phone — covering startup theme consistency, Quick Bubble ergonomics, 90/120Hz fluidity, Accessibility direct paste, and Perfetto/Logcat evidence collection.
metadata:
  project: ClipVault
  environment_note: AI Studio cloud runtime has NO emulator or ADB; physical-device checks are executed by the user and verified via screenshots, traces, or logs.
---

# ClipVault Physical Device QA Protocol

## 1. Honesty Boundary
The AI Studio cloud build environment has **no Android emulator, no ADB connection, and no access to the user's physical phone**. Never claim a visual, animation, touch-feel, or frame-timing fix is verified on-device until the user installs the APK and reports back (or provides screenshots / logs / Perfetto traces).

## 2. Targeted Device Verification Matrix
Provide the user with concise, high-signal checks tailored to the exact area changed:

### A. Cold Start & Theme Consistency
- Force-stop ClipVault, launch in **Dark Mode** and **Light Mode** (plus **System** and **Dynamic Color**).
- Verify: Zero white/black theme flash between launcher icon tap, Android 12+ splash icon, and first Compose frame; status/navigation bar icon contrast matches background immediately.

### B. Quick Bubble Floating Overlay Ergonomics
- Verify docked bubble sits cleanly at the left/right screen edge with zero awkward dead space.
- Tap bubble -> verify **Fixed Bottom Pocket + True Origin Expansion** originates cleanly from the bubble corner and collapses back into it without frame jump.
- Open keyboard (IME) inside another app (e.g., messaging app or search bar) -> verify expanded panel and docked bubble do not trap input focus (`FLAG_NOT_FOCUSABLE` restored on collapse).
- Drag bubble to `QuickBubbleDismissTarget` -> verify haptic feedback, clean dismissal, and clean restart from ClipVault Settings.
- Rotate phone (portrait <-> landscape) while bubble is active -> verify bubble clamps inside safe bounds (`QuickBubbleGeometryEngine`).

### C. Scrolling & Gesture Fluidity (60 / 90 / 120 Hz)
- Enable **Developer Options -> Profile HWUI rendering -> On screen as bars** (optional).
- Rapidly fling `HomeScreen`, `FavoritesScreen`, `CollectionsScreen`, `FluidSpotlightPalette`, and `QuickBubbleWorkspacePanel` with 50+ clips (including images & code snippets).
- Test horizontal swipe gestures on clip cards (`SwipeableExpressiveClipWrapper`) vs vertical scroll — verify zero stuck swipes or accidental scroll locks.

### D. Lifecycle, Privacy & Core Data Safety
- Copy text/URL/OTP in another app -> return to ClipVault or tap Quick Bubble capture -> verify clip persists after force-stop & relaunch.
- Toggle a custom launcher icon in Settings -> press Home (`onStop`) -> verify launcher icon updates cleanly without mid-session crash.
- If `QuickPasteAccessibilityService` is enabled -> test 1-tap paste into a real `EditText` (Notes/Browser/Chat) and verify fallback-to-copy if field rejects paste.
- Check LeakCanary notification (debug builds) after opening/closing Quick Bubble 3 times and rotating `MainActivity` 3 times.

## 3. Evidence Request Format (When Investigating Device-Only Bugs)
Ask the user ONLY for the minimum evidence needed:
- **Layout / visual bug**: Screenshot (portrait/landscape, light/dark) noting exact screen or Quick Bubble edge side.
- **Jank / stutter**: Screen recording or Perfetto `.pftrace` recorded via Android's built-in **System Tracing** quick tile (using `.skills/android-official/android-profiler/recording/workflows/perfetto-trace-recording/references/example-configs/app_jank.pftxt` guidance).
- **Crash / ANR / Leak**: Stack trace, LeakCanary text export, or `adb logcat` excerpt around `com.aistudio.clipvault.kvxrmp`.
