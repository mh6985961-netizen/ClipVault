# ClipVault — Persistent Engineering Rules (`AGENTS.md`)

> **Runtime Note (Google AI Studio Build Mode)**: AI Studio Build mode does not guarantee automatic system-prompt injection of repository `AGENTS.md` or `.skills/` files. Any agent working on ClipVault MUST explicitly read this file and the relevant `.skills/` files before designing, auditing, optimizing, or refactoring code. If exported to Android Studio, Gemini CLI, or Android CLI, these files follow the standard `AGENTS.md` + Open Agent Skills (`SKILL.md`) layout.

---

## 1. Mandatory Project Engineering Rules

1. **Inspect before modifying.**
   Read the exact target source files, data models, tests, and existing `.design-system/` documents before proposing or writing any edits. Never guess class names, state shapes, or behavior.
2. **Preserve existing architecture.**
   Maintain ClipVault's 100% offline-first MVVM architecture (`DefaultAppContainer` manual constructor DI, Room `ClipVaultDatabase`, Preferences DataStore + synchronous startup `SharedPreferences` snapshot, Jetpack Compose Material 3 UI, and Quick Bubble floating overlay service). Never modify `signingConfigs`, `debug.keystore`, `namespace`, or `applicationId`, and never add unrequested permissions or cloud SDKs.
3. **Measure before optimizing.**
   Collect concrete evidence before changing performance-sensitive code: inspect `app/build/compose_compiler/` stability/skippability metrics, audit main-thread/ANR risk paths, check pure-JVM benchmarks/tests, or analyze user-supplied Perfetto/Logcat/LeakCanary artifacts.
4. **Never claim a fix is verified without evidence.**
   Distinguish strictly between what was verified inside the cloud build container (compilation, Compose compiler reports, pure-JVM unit tests, Android Lint) and what was **not verified** (visual layout on device, 90/120Hz frame pacing, touch feel, Accessibility service paste, or Robolectric tests if Maven rate-limited).
5. **Avoid unnecessary dependencies.**
   Do not add libraries, plugins, or Gradle build features that cannot run in this environment or provide no measurable engineering value. Keep unused dependencies commented out to preserve fast builds and small APKs.
6. **Avoid blocking the main thread.**
   Never execute `runBlocking` on DataStore, synchronous Room queries, file I/O (`clip_images/`, backup JSON), full-resolution bitmap decoding, or heavy regex/search loops on `Dispatchers.Main`. Keep cold-start readiness bounded (`<= 280ms` pre-draw gate) and keep `QuickBubbleOverlayService` `WindowManager` updates coalesced.
7. **Preserve clipboard history and user data.**
   Never add `.fallbackToDestructiveMigration()`, never alter Room schemas without a verified non-destructive `Migration`, never clear user clips/collections/preferences during fixes, and never log sensitive clipboard contents.
8. **Avoid destructive testing.**
   Tests MUST use fakes, in-memory stores, or isolated temp directories—never destructive resets or commands that wipe user data or project assets. Never run `gradle clean` unless explicitly instructed as a last resort.
9. **Verify every build.**
   Run `compile_applet` after every code or Gradle change and confirm zero compilation errors before concluding a turn. Never run `compile_applet` and `gradle` concurrently.
10. **Test on the actual target device when available.**
    Because AI Studio Build mode has no attached emulator or ADB, always provide clear, minimal physical-device verification steps (see `.skills/clipvault/clipvault-physical-device-qa/SKILL.md`) for visual, gesture, animation, overlay, splash-theme, and runtime-memory changes.
11. **Run regression tests after meaningful changes.**
    Run targeted pure-JVM regression suites (`gradle :app:testDebugUnitTest --tests "..."`) covering all affected engines/logic after every meaningful change, and add new pure-JVM tests when fixing non-trivial bugs.
12. **Report unverified assumptions.**
    Explicitly state every assumption that could not be executed or observed in the cloud container (e.g., physical device rendering, OEM overlay behavior, Robolectric offline cache limits).
13. **Never add future features during a QA-only task.**
    Stay strictly inside the requested scope. Do not redesign screens, add features, or refactor unrelated working files during QA, auditing, debugging, or environment setup tasks.

---

## 2. Installed Project Skill Catalogue (`.skills/`)

### Official Android Engineering Skills (`.skills/android-official/`)
Source: `https://github.com/android/skills` (pinned commit `7f7b21730a605d112ca9f79b6e40105ce7b670ee`)
- `.skills/android-official/jetpack-compose-performance/SKILL.md` (+ 9 reference guides)
- `.skills/android-official/adaptive/SKILL.md`
- `.skills/android-official/anr-audit-and-fix/SKILL.md` (+ 3 reference guides)
- `.skills/android-official/android-profiler/SKILL.md` (+ Perfetto analysis & jank config guides)
- `.skills/android-official/testing-setup/SKILL.md` (+ Compose testing patterns)
- `.skills/android-official/edge-to-edge/SKILL.md`
- `.skills/android-official/android-permissions-security/SKILL.md`
- `.skills/android-official/android-intent-security/SKILL.md`
- `.skills/android-official/r8-analyzer/SKILL.md` (+ 3 reference guides)

### Curated Official Engineering Guides (`.skills/engineering-guides/`)
- `.skills/engineering-guides/kotlin-coroutines-and-flow/SKILL.md`
- `.skills/engineering-guides/compose-animations-and-gestures/SKILL.md`
- `.skills/engineering-guides/material3-expressive-android/SKILL.md`
- `.skills/engineering-guides/android-mobile-accessibility/SKILL.md`

### ClipVault-Specific Engineering Skills (`.skills/clipvault/`)
- `.skills/clipvault/clipvault-performance-engineering/SKILL.md`
- `.skills/clipvault/clipvault-compose-optimization/SKILL.md`
- `.skills/clipvault/clipvault-animation-and-gesture-engineering/SKILL.md`
- `.skills/clipvault/clipvault-android-lifecycle/SKILL.md`
- `.skills/clipvault/clipvault-memory-and-crash-investigation/SKILL.md`
- `.skills/clipvault/clipvault-physical-device-qa/SKILL.md`
- `.skills/clipvault/clipvault-regression-testing/SKILL.md`
- `.skills/clipvault/clipvault-code-review/SKILL.md`

### Vetted Community Engineering Skills (`/.skills/community/` — 22 Active Skills)
Curated, license-preserved MIT/Apache-2.0 skills verified readable in AI Studio (full evaluation & overlap rules in `/COMMUNITY_SKILLS_REGISTRY.md` and `/SKILL_DEPENDENCY_AND_OVERLAP_REPORT.md`):
- **From `skydoves/compose-performance-skills` (Apache-2.0, commit `1b32f817`)**: `diagnosing-compose-stability`, `deferring-state-reads`, `avoiding-subcomposition-pitfalls`, `optimizing-lazy-layouts`, `migrating-to-modifier-node`, `collecting-flows-safely`
- **From `hamen/compose_skill` (MIT, commit `f815c31d`)**: `jetpack-compose-audit`, `compose-agent`
- **From `chrisbanes/skills` (Apache-2.0, commit `47a65a24`)**: `kotlin-concurrency-and-flow`, `compose-focus-navigation`, `compose-animations`, `compose-state-and-effects`
- **From `GuillemRoca/agent-skills-android` (MIT, commit `68fd141e`, Markdown-only)**: `android-background-work`
- **From `skydoves/android-testing-skills` (Apache-2.0, commit `8665ed59`)**: `testing-animations-deterministically`, `synchronizing-with-idle`, `injecting-touch-gestures`, `asserting-bounds-and-dimensions`, `enabling-accessibility-checks`, `testing-lazy-lists`, `testing-state-restoration`, `testing-coroutines-with-runtest`, `capturing-screenshots-and-screenrecord`

### Vetted Reference-Only Packs (`/.skills/community-references/` — Inactive Unless Explicitly Consulted)
- **From `takahirom/roborazzi` (Apache-2.0, commit `b9868bf3`)**: `roborazzi/` (JVM screenshot regression & `.uitree.json` Set-of-Mark reference; inactive until Roborazzi is explicitly added to `app/build.gradle.kts`)
- **From `aldefy/compose-skill` (MIT, commit `6e838c05`)**: `aldefy-compose-references/` (`text-editing.md` for `TextFieldState`/IME & `production-crash-playbook.md`, gated against Compose BOM `2024.09.00`)

### Skill Precedence & Conflict Resolution
1. `/AGENTS.md` project invariants (preserve offline-first MVVM, manual `DefaultAppContainer` DI, non-destructive Room v2 migrations, `compile_applet`/`gradle` tooling, no unrequested dependencies).
2. `.skills/android-official/` (Google official guidance wins on Strong Skipping stability — do **not** add `ImmutableList` or `@Immutable` to collection models blindly — and on `edge-to-edge` / `android-profiler`).
3. `.skills/clipvault/` & `.skills/engineering-guides/`.
4. `.skills/community/` & `.skills/community-references/` (ignore inactive `kmp.md` / `paging.md` references, `@HiltWorker` hints in `android-background-work`, cross-links to excluded sibling skills such as `../gradle-run/SKILL.md`, and Compose 1.12+ APIs absent from BOM `2024.09.00`).

---

## 3. Verified Commands in AI Studio Build Mode
- **Primary Build & Compose Metrics Generation**: `compile_applet` (outputs Compose stability/skippability metrics to `app/build/compose_compiler/`).
- **Pure-JVM Regression Tests**:
  ```bash
  gradle :app:testDebugUnitTest \
    --tests "com.example.PerformanceOptimizationTest" \
    --tests "com.example.QuickBubbleEngineTest" \
    --tests "com.example.SpringPhysicsSolverTest" \
    --tests "com.example.FluidPhysicsEngineTest"
  ```
- **Android Lint**: `lint_applet` or `gradle :app:lintDebug`.
- **Official Android & Kotlin Docs Lookup**:
  ```bash
  android docs search "<query>"
  android docs fetch "<kb://url>"
  ```
  *(Note: Only `android docs search` and `android docs fetch` are supported in AI Studio.)*
