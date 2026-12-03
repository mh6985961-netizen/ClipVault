# ClipVault — Device QA & Regression Testing Strategy (`DEVICE_QA_AND_REGRESSION.md`)

> **Document Status**: Source-verified baseline audit (Documentation Stage — no code modifications applied).  
> **Environment Reality**: Google AI Studio Build mode executes in a headless Linux cloud container with **NO Android Emulator and NO ADB**. Every verification gate below is explicitly split into **Cloud-Verifiable Gates** (executed by the agent) and **Physical-Device QA Gates** (executed on target hardware by the developer/QA tester).

---

## 1. Existing Test Suite Inventory (19 Files in `app/src/test/java/com/example/`)

### 1.1 Pure-JVM Regression Suites (Cloud-Verifiable — 16 Suites)
These suites run cleanly in AI Studio Build mode without needing Robolectric Android framework JAR downloads:

| Test File | Subsystem Covered | Cloud Execution Status |
| :--- | :--- | :--- |
| `ClipMergeAndActionsEngineTest.kt` | Clip merging & batch actions | Pure-JVM compatible |
| `ClipRepositoryUnitTest.kt` | Repository business rules & deduplication | Pure-JVM compatible |
| `ClipVaultUiAndQrTest.kt` | UI helpers & ZXing QR generation logic | Pure-JVM compatible |
| `ContentClassifierAndSensitiveTest.kt` | URL/Code/Email/Phone classifier & sensitive-data detector | Pure-JVM compatible |
| `DynamicIconResolverTest.kt` | Launcher icon alias resolution (`15` variants) | Pure-JVM compatible |
| `ExampleUnitTest.kt` | Baseline sanity test | Pure-JVM compatible |
| `FluidPhysicsEngineTest.kt` | Magnetic pull, rubber-band, velocity projection | **Verified PASS** (prior turn) |
| `PerformanceOptimizationTest.kt` | Derived state, stable keys, startup snapshot contracts | **Verified PASS** (prior turn) |
| `PowerToolsEnginesTest.kt` | Templates & auto-rules evaluation | Pure-JVM compatible |
| `QuickAddStabilityTest.kt` | Quick-add input edge cases & saver bounds | Pure-JVM compatible |
| `QuickBubbleEngineTest.kt` | `QuickBubbleGeometryEngine`, `BubbleGestureStateMachine`, `QuickBubbleLifecycleStateMachine` | **Verified PASS** (prior turn) |
| `QuickPasteEngineTest.kt` | Direct paste eligibility & fallback decision rules | Pure-JVM compatible |
| `RevisionAndTagEngineTest.kt` | Clip revision diffing & custom tag indexing | Pure-JVM compatible |
| `SeedPaletteEngineTest.kt` | Material 3 expressive seed palette & contrast resolution | Pure-JVM compatible |
| `SpotlightSearchEngineTest.kt` | Fuzzy spotlight ranking & query tokenization | Pure-JVM compatible |
| `SpringPhysicsSolverTest.kt` | Closed-form underdamped/critical/overdamped oscillator math | **Verified PASS** (prior turn) |
| `TextTransformAndBackupTest.kt` | Text transforms & Moshi JSON backup round-trip | Pure-JVM compatible |

### 1.2 Robolectric Suites (2 Files — Known Cloud Container Limitation)
| Test File | Subsystem Covered | Cloud Execution Status |
| :--- | :--- | :--- |
| `ClipRepositoryDatabaseTest.kt` | Room `ClipVaultDatabase` + `MIGRATION_1_2` under Robolectric | **BLOCKED IN CLOUD** — Maven Central HTTP 429 rate-limit when fetching uncached `android-all-instrumented-16-robolectric-*.jar` |
| `ExampleRobolectricTest.kt` | Robolectric Compose / Activity harness | **BLOCKED IN CLOUD** — Same Robolectric SDK JAR download limitation |

> **Important Rule**: Never run unfiltered `gradle :app:testDebugUnitTest` as a blocking gate in AI Studio until Robolectric SDK JARs are cached or Robolectric SDK config pins a locally cached API level. Always target pure-JVM suites explicitly via `--tests`.

---

## 2. Cloud-Verifiable Automated Regression Gates

Run in this exact order (never execute `compile_applet` and `gradle` concurrently):

### Gate C1 — Compilation & Clean Compose Compiler Metrics
1. Run `compile_applet` — must finish with **0 errors**.
2. To inspect main-app Compose stability without `:app:compileDebugUnitTestKotlin` overwriting root report files:
   ```bash
   gradle :app:compileDebugKotlin --rerun-tasks
   ```
   Check `app/build/compose_compiler/debug/app-module.json`:
   - `skippableComposables / restartableComposables` must **never regress** below current baseline (`740 / 1,338 = 55.3%`) and must improve toward `≥ 75%` as fixes land.
   - `knownUnstableArguments` must not increase above `64`.

### Gate C2 — Pure-JVM Regression Execution
```bash
gradle :app:testDebugUnitTest \
  --tests "com.example.PerformanceOptimizationTest" \
  --tests "com.example.QuickBubbleEngineTest" \
  --tests "com.example.SpringPhysicsSolverTest" \
  --tests "com.example.FluidPhysicsEngineTest" \
  --tests "com.example.QuickPasteEngineTest" \
  --tests "com.example.ContentClassifierAndSensitiveTest" \
  --tests "com.example.SpotlightSearchEngineTest" \
  --tests "com.example.DynamicIconResolverTest" \
  --tests "com.example.TextTransformAndBackupTest" \
  --tests "com.example.ClipRepositoryUnitTest"
```
**Acceptance**: 100% pass rate, 0 skipped assertions.

### Gate C3 — Release Dependency & Static Hygiene Check
1. Confirm LeakCanary is excluded from release builds:
   ```bash
   gradle :app:dependencies --configuration releaseRuntimeClasspath | grep -i leakcanary
   ```
   **Acceptance**: No matches.
2. Confirm no `.fallbackToDestructiveMigration()` or clipboard payload logging was introduced.
3. Run `lint_applet` before milestone releases (not required on every micro-edit).

---

## 3. Physical-Device QA Matrix (Mandatory Before Release Sign-Off)

Because visual rendering, 90/120Hz frame pacing, `WindowManager` overlays, IME behavior, BiometricPrompt, and Accessibility services cannot be executed inside AI Studio Build mode, run the following structured matrix on a physical Android device (ideally Android 13–16, 90/120Hz display):

### QA-01: Cold-Start Theme & Splash Parity
- [ ] **Matrix**: Test all 6 combinations of OS Theme (`Light`, `Dark`) × App Theme (`System`, `Light`, `Dark`).
- [ ] Force-stop ClipVault (`adb shell am force-stop com.aistudio.clipvault.kvxrmp`), cold-launch from home screen, record 60fps screen video.
- [ ] **Pass Criterion**: Zero dark-to-light or light-to-dark flash between OS starting window and first Compose frame (`BUG-11` tracks the current cross-polarity failure).

### QA-02: Quick Bubble Full Lifecycle & Geometry
- [ ] Enable Quick Bubble from Settings; grant `SYSTEM_ALERT_WINDOW` and `POST_NOTIFICATIONS`.
- [ ] Observe first attach frame: verify bubble appears immediately at saved edge/height with matching theme (`BUG-03`).
- [ ] While service is running, return to Settings → tap **Left Edge**, **Right Edge**, and **Reset Position** → return to Home screen and verify live position updated without restarting service (`BUG-02`, `BUG-01`).
- [ ] Drag collapsed bubble to **top 15%**, **middle 50%**, and **bottom 85%** on both `LEFT` and `RIGHT` edges; expand and collapse at each position. Verify handle does not teleport between top and bottom corners (`BUG-05`) and zero wasted dead space appears above the bottom-corner handle.
- [ ] Drag collapsed bubble into bottom-center Dismiss target: verify magnetic lock-in haptic, clean dismissal (`TEMPORARILY_DISMISSED`), and restoration behavior on returning to ClipVault.
- [ ] Rotate Portrait ↔ Landscape while collapsed AND while expanded: verify bubble/panel stays completely inside safe bounds (status bar, nav bar, camera cutout).

### QA-03: Quick Bubble + Keyboard (IME) & Direct Paste
- [ ] Open a third-party messaging/notes app, tap a text field so the soft keyboard (Gboard/OEM IME) appears.
- [ ] Tap Quick Bubble to expand: inspect whether workspace panel overlaps keyboard keys (`BUG-06`).
- [ ] Tap Search inside Quick Bubble: verify keyboard focuses search field cleanly, panel shifts above IME, and Back key closes Search.
- [ ] In normal expanded browsing (Search closed), swipe system Back: document whether workspace collapses (`BUG-04`).
- [ ] Enable `QuickPasteAccessibilityService`, tap a clip row over Notes/Messages/Chrome: verify direct paste inserts text into the focused input and auto-collapses if enabled. Disable Accessibility service and confirm graceful clipboard-copy + "Enable Quick Paste" banner fallback.
- [ ] Long-press collapsed orb over another app after copying new text: verify `QuickBubbleCaptureActivity` captures clipboard without visible flash or Recents entry.

### QA-04: Primary App Gestures, Accessibility & Scaling
- [ ] Scrub horizontally across all 4 tabs of `ExpressiveFloatingNavigationDock` in one continuous drag without lifting finger (`BUG-08`).
- [ ] Swipe right (Copy) and swipe left (Pin) on multiple clip cards; verify feedback and list re-sorting (`BUG-14`).
- [ ] Enable **TalkBack**: navigate main vault cards and Quick Bubble workspace; verify every action is reachable and every button meets 48dp target usability (`BUG-07`).
- [ ] Set Android **Font Size = 150% / 200%** and **Remove Animations / Reduced Motion = ON**: verify no clipped buttons/text and no spring bounce.

### QA-05: System Integration, Persistence & Data Safety
- [ ] Switch Launcher Icon variant in Settings → press Home (`onStop`) → confirm no UI freeze (`BUG-13`), icon updates cleanly on home screen, and app remains launchable.
- [ ] Reboot device with `autoStartOnBoot = true`: verify Quick Bubble starts automatically (or surfaces clear status if Android 15+ OEM policy blocks FGS start — `BUG-12`).
- [ ] Export JSON backup via SAF → add/delete a clip → import JSON backup → verify lossless restore of clips, pins, collections, and zero data corruption.
- [ ] Share text and an image from Gallery/Chrome into ClipVault via Android Share sheet → verify capture and Coil thumbnail rendering.

### QA-06: Performance & LeakCanary Soak Test
- [ ] Run **Debug** build through 20x open/close, rotate, settings toggle, and bubble expand/collapse cycles → verify **0 LeakCanary leaks**.
- [ ] Run **Release** build `dumpsys gfxinfo` + `am start-activity -W` + Perfetto trace per `PERFORMANCE_SPECIFICATION.md` Section 4.2 → verify TTID ≤ 450ms (p50) and Jank < 1% (60Hz) / < 2% (120Hz).

---

## 4. Existing Regression Gaps to Close (Future Test Additions)

When bug fixes are approved, add pure-JVM regression tests for:
1. **Top-pocket vs. bottom-pocket expanded handle geometry & protrusion parity** (`QuickBubbleEngineTest.kt` — covers `BUG-05`).
2. **Settings-driven `dockedEdge` / `verticalFraction` live updates while service active** (`QuickBubbleEngineTest.kt` — covers `BUG-01`, `BUG-02`).
3. **Cold-start snapshot hydration for Quick Bubble preferences** (`PerformanceOptimizationTest.kt` — covers `BUG-03`).
4. **Monotonic timebase & `ACTION_CANCEL` velocity safety in `BubbleGestureStateMachine`** (`QuickBubbleEngineTest.kt` — covers `BUG-15`, `BUG-16`).
5. **Room schema export + `MIGRATION_1_2` verification** once Robolectric/Room migration test harness is runnable locally (`BUG-17`).

---

## 5. Missing Information & Unverified Assumptions

- **No Physical Device Matrix Defined**: Exact target test devices (OEMs, Android API versions 24–36, refresh rates, foldable support) have not been specified.
- **No CI Pipeline Configured**: No `.github/workflows/` CI configuration currently executes these regression gates on PRs.
- **Robolectric Offline Cache**: Robolectric tests (`ClipRepositoryDatabaseTest.kt`, `ExampleRobolectricTest.kt`) cannot execute inside AI Studio Build mode due to Maven Central HTTP 429 rate-limiting on `android-all-instrumented-16-robolectric-*.jar`; they must be verified in Android Studio or a cached CI runner.
