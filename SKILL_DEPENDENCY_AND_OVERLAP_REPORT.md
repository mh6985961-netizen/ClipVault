# ClipVault — Skill Dependency, Security & Overlap Report (`SKILL_DEPENDENCY_AND_OVERLAP_REPORT.md`)

> **Generated**: 2026-11-30  
> **Scope**: Complete audit of ClipVault's multi-tier skill architecture across built-in platform skills (`/skills/system_skills/`), Google official skills (`/.skills/android-official/`), curated official guides (`/.skills/engineering-guides/`), ClipVault custom skills (`/.skills/clipvault/`), active community skills (`/.skills/community/` — 22 skills), reference-only community packs (`/.skills/community-references/` — 2 packs), and all 11 newly audited Phase-2 candidates.

---

## 1. Executive Summary

- **Total Installed & Verified Project-Local Artifacts**:
  - **9** Google official Android skills (`/.skills/android-official/`, Apache-2.0, `android/skills` @ `7f7b2173`)
  - **4** Curated official guides (`/.skills/engineering-guides/`, official doc summaries)
  - **8** ClipVault domain-specific skills (`/.skills/clipvault/`)
  - **22** Vetted permissive-licensed (MIT / Apache-2.0) community skills (`/.skills/community/` — 17 Phase-1 + 5 Phase-2)
  - **2** Vetted permissive-licensed reference-only packs (`/.skills/community-references/` — `roborazzi` + `aldefy-compose-references`)
- **Zero Copyleft Contamination**: Both `maxrave-dev/kotlin-footguns` (**GPL-3.0**) and `Gracker/Perfetto-Skills` (**AGPL-3.0-or-later**) were excluded from installation to preserve a clean MIT/Apache-2.0 workspace skill boundary.
- **Zero Untrusted Runtime Scripts**: No third-party shell hooks (`hooks/*.sh`), binary downloaders (`bootstrap_trace_processor.py`), OpenCode JS plugins, or Mobilerun harnesses were copied into `/.skills/`. All installed community skills operate purely as verified project-local Markdown instructions readable via `view_file`.
- **Zero App Code / Gradle Impact**: No Kotlin files, XML manifests/resources, or Gradle dependencies (`app/build.gradle.kts`, `gradle/libs.versions.toml`) were modified.

---

## 2. Ten-Topic ClipVault Coverage Matrix & Honest Gap Analysis

| # | ClipVault Technical Topic | Primary Official / Built-In Owner | ClipVault Domain Owner | Community & Reference-Only Additions | Honest Coverage Gaps & Container Limits |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1** | **Android `WindowManager` & Floating Overlays** (`QuickBubbleOverlayService`, `TYPE_APPLICATION_OVERLAY`) | `.skills/android-official/android-permissions-security`, `anr-audit-and-fix` | `.skills/clipvault/clipvault-android-lifecycle`, `clipvault-memory-and-crash-investigation`, `/FLOATING_BUBBLE_BEHAVIOUR.md` | *(No specialized community `SKILL.md` found on GitHub for `WindowManager` / `TYPE_APPLICATION_OVERLAY`)*; `aldefy-compose-references/production-crash-playbook.md` adds `DrawScope` zero-size crash guard for overlay subtrees. | **Device Gap**: OEM `WindowManager` elevation, IME window Z-order, and multi-display insets cannot run in AI Studio cloud (`clipvault-physical-device-qa` required). |
| **2** | **Android Touch Dispatch & Gesture Handling** (`pointerInput`, drag/dismiss, partial gestures) | `.skills/engineering-guides/compose-animations-and-gestures` | `.skills/clipvault/clipvault-animation-and-gesture-engineering`, `/INTERACTION_AND_GESTURE_SPECIFICATION.md` | `skydoves/injecting-touch-gestures` (`performTouchInput` partial `down`/`move`/`cancel` testing); `hamen/compose-agent` (`references/gestures` if present / `animation.md`). | **Hardware Gap**: Real 90/120Hz touch slop, velocity tracker feel, and system back-edge gesture arbitration require physical device testing. |
| **3** | **Physics-Based Animations & Spring Motion** (`SpringPhysicsSolver`, `FluidPhysicsEngine`, `Animatable`) | `.skills/engineering-guides/compose-animations-and-gestures`, `.skills/android-official/jetpack-compose-performance` | `.skills/clipvault/clipvault-animation-and-gesture-engineering`, `/ANIMATION_AND_MOTION_SPECIFICATION.md` | `chrisbanes/compose-animations` (`Animatable` vs target APIs, `AnimatedContent` target identity bug, frame-rate `drawBehind`), `skydoves/deferring-state-reads`, `skydoves/migrating-to-modifier-node`, `skydoves/testing-animations-deterministically`. | Pure-JVM spring math runs in cloud (`SpringPhysicsSolverTest`, `FluidPhysicsEngineTest`); rendered frame pacing requires `dumpsys gfxinfo` / Perfetto on device. |
| **4** | **Android Foreground Services & Lifecycle** (`specialUse` FGS, `MainActivity`, `BootReceiver`, `QuickPasteAccessibilityService`) | `.skills/android-official/android-permissions-security`, `android-intent-security`, `anr-audit-and-fix` | `.skills/clipvault/clipvault-android-lifecycle`, `/LIFECYCLE_AND_SYSTEM_INTEGRATION.md` | `GuillemRoca/android-background-work` (API 34+ `foregroundServiceType`, `ServiceCompat.startForeground`, `POST_NOTIFICATIONS`, Doze/WorkManager). | **Override**: Ignore `@HiltWorker` in `android-background-work` (ClipVault uses `DefaultAppContainer`). API 35/36 FGS boot-start timeouts need real OS verification. |
| **5** | **Android Input Methods & Keyboard / IME Awareness** (`TextFieldState`, `imePadding`, focus restoration) | `.skills/android-official/edge-to-edge` (§IME `WindowInsetsRulers.Ime` vs `imePadding()`) | `/FLOATING_BUBBLE_BEHAVIOUR.md` (`FLAG_NOT_FOCUSABLE` toggle) | `chrisbanes/compose-focus-navigation` (`FocusRequester` in `LaunchedEffect`, `onPreviewKeyEvent`), **Reference-Only** `aldefy-compose-references/text-editing.md` (`TextFieldState` IME composition safety). | **BOM Gap**: ClipVault pins Compose BOM `2024.09.00`; rich `TextFieldBuffer` APIs from Compose 1.12 in `text-editing.md` are inactive. Floating window IME resize on device unverified in cloud. |
| **6** | **Android Window Insets & Edge-to-Edge** (`enableEdgeToEdge`, safeDrawing, cutout, nav bar contrast) | `.skills/android-official/edge-to-edge`, `.skills/android-official/adaptive` | `/ARCHITECTURE.md`, `clipvault-compose-optimization` | `hamen/jetpack-compose-audit` (edge-to-edge & `drawable-v31` Android 12+ splash icon audit). | 3-button nav scrim, foldable hinge, and cutout rendering require emulator/physical device screenshot inspection. |
| **7** | **Kotlin Concurrency & Race-Condition Diagnosis** (`StateFlow`, `Channel`, cancellation, main-thread blocking) | `.skills/engineering-guides/kotlin-coroutines-and-flow`, `.skills/android-official/anr-audit-and-fix` | `/PERFORMANCE_SPECIFICATION.md`, `/KNOWN_BUGS_AND_REPRODUCTION.md` (`BUG-10`) | `chrisbanes/kotlin-concurrency-and-flow` (scope ownership, `CancellationException` rethrow in broad `catch`/`runCatching`, `Channel(Channel.BUFFERED).receiveAsFlow()`, `stateIn` immediate-read race), `skydoves/collecting-flows-safely`, `skydoves/testing-coroutines-with-runtest`. | **Clean-Room Note**: `maxrave-dev/kotlin-footguns` (excluded for GPL-3.0) highlighted a key audit check already validated here: never write a `MutableStateFlow` twice synchronously inside one callback without guarding conflation overwrite order. |
| **8** | **Android Memory Leaks** (LeakCanary, `WindowManager` detach, Coil bitmap bounds, `TransactionTooLargeException`) | `.skills/android-official/android-profiler`, `r8-analyzer` | `.skills/clipvault/clipvault-memory-and-crash-investigation`, `app/build.gradle.kts` (`leakcanary-android:2.14`) | **Reference-Only** `aldefy-compose-references/production-crash-playbook.md` (`remember(config)` key staleness, `DrawScope` zero-size crash, `collectAsStateWithLifecycle`). | *(No dedicated community `LeakCanary` `SKILL.md` found on GitHub)*. Live heap dumps / `.hprof` traces can only be captured from a debug APK on a physical device. |
| **9** | **Android Screenshot Regression Testing** (JVM & device visual diffs) | `.skills/android-official/testing-setup`, `.skills/system_skills/robolectric-testing` | `.skills/clipvault/clipvault-physical-device-qa`, `/DEVICE_QA_AND_REGRESSION.md` | `skydoves/capturing-screenshots-and-screenrecord` (ADB capture runbook), **Reference-Only** `takahirom/roborazzi` (`captureRoboImage`, `RoborazziRule`, `.uitree.json` Set-of-Mark). | **Dependency & Cache Limit**: Roborazzi is **not** installed in `app/build.gradle.kts`, and container Robolectric downloads can hit Maven `429`. Screenshot verification stays device-side unless Roborazzi is explicitly added. |
| **10** | **Android Accessibility & Interaction Quality** (TalkBack, 48dp touch targets, focus order, M3 semantics) | `.skills/engineering-guides/android-mobile-accessibility`, `.skills/engineering-guides/material3-expressive-android`, `/skills/system_skills/design-guidelines` | `.skills/clipvault/clipvault-code-review`, `/KNOWN_BUGS_AND_REPRODUCTION.md` (`BUG-07`) | `skydoves/asserting-bounds-and-dimensions`, `skydoves/enabling-accessibility-checks`, `chrisbanes/compose-focus-navigation`. | `AccessibilityValidator` / TalkBack traversal cannot execute in headless container (`enabling-accessibility-checks` is unreliable under Robolectric; requires API 34+ device). |

---

## 3. Overlap, Contradiction & Precedence Resolution Matrix

Whenever multiple installed skills address the same Compose, Kotlin, or Android mechanism, apply the strict precedence hierarchy defined in `/AGENTS.md`:

> **Tier 1:** `/AGENTS.md` + `/ARCHITECTURE.md` (Project Invariants)  
> **Tier 2:** `/.skills/android-official/` (Google Official Skills)  
> **Tier 3:** `/.skills/clipvault/` + `/.skills/engineering-guides/`  
> **Tier 4:** `/.skills/community/` + `/.skills/community-references/`

| Conflict Area | Conflicting Guidance Observed | Winning Rule in ClipVault | Source of Resolution |
| :--- | :--- | :--- | :--- |
| **Strong Skipping & Collections** | Older `skydoves` siblings (`stabilizing-compose-types`, excluded) push `@Immutable` / `kotlinx.collections.immutable.ImmutableList` everywhere. | **Do NOT wrap collections in `ImmutableList` or add `@Immutable` blindly**; measure `app/build/compose_compiler/` reports under Kotlin `2.4.21` Strong Skipping first. | Tier 2: `.skills/android-official/jetpack-compose-performance` + `hamen/jetpack-compose-audit` |
| **Dependency Injection** | `GuillemRoca/android-background-work` mentions `@HiltWorker`; excluded repos (`haidrrrry`) assume `@HiltViewModel`. | **Use manual constructor DI (`DefaultAppContainer`)**. Ignore `@HiltWorker`/`hiltViewModel()` recipes unless user asks to adopt Hilt. | Tier 1: `/AGENTS.md` Rule #2 & `/ARCHITECTURE.md` |
| **Navigation Architecture** | `hamen/compose-agent` includes Navigation 3 recipes; ClipVault uses Nav2 / custom state routing (`BackHandler`). | Preserve ClipVault's existing Nav2 / custom state-switching navigation unless migration is requested. | Tier 1: `/AGENTS.md` + System Android Guidelines |
| **Gradle Runner Links** | `chrisbanes/skills` cross-links `../gradle-run/SKILL.md` (not installed); other packs mention `./gradlew`. | **Never use `./gradlew` or `gradlew`** in this container; use `compile_applet` or `gradle <task>` per `/AGENTS.md` Rule #9/#11. | Tier 1: `/AGENTS.md` §3 + Environment Constraints |
| **Coroutine `Channel` & Catching** | `prasad-vennam` (excluded) calls `Channel()` un-buffered and swallows `catch (e: Exception) {}`. | Use `Channel(Channel.BUFFERED).receiveAsFlow()` only when one-consumer buffer across collector gap matches product contract; **always rethrow `CancellationException`**. | Tier 3/4: `kotlin-coroutines-and-flow` + `chrisbanes/kotlin-concurrency-and-flow` |
| **Multiplatform & Compose Version** | `hamen/compose-agent` ships `kmp.md` & `paging.md`; `aldefy` `text-editing.md` notes Compose 1.12 `TextFieldBuffer`; `chrisbanes/compose-state-and-effects` notes Preview tooling gating. | Ignore KMP/Paging sections (ClipVault is Android-only, no Paging 3). Gate any Compose API against `gradle/libs.versions.toml` Compose BOM `2024.09.00`. | Tier 1: `/AGENTS.md` Rule #2/#5 |
| **Cross-Skill Broken Relative Links** | Selective installation intentionally excluded 19 `skydoves/compose-performance-skills`, 45 `skydoves/android-testing-skills`, 17 `chrisbanes/skills`, and 29 `GuillemRoca` skills. | Agents MUST treat cross-links to omitted sibling skills (e.g., `../gradle-run/SKILL.md`, `../compose-ui-testing-patterns/SKILL.md`, `android-device-testing`, `stabilizing-compose-types`) as intentionally excluded and substitute the mapped installed ClipVault/Official skill above. | `/COMMUNITY_SKILLS_REGISTRY.md` §4 |

---

## 4. Security & License Audit Summary (All Evaluated Repos)

| Repository | License | Executable / Hook Files Audited | Security Findings | Action Taken |
| :--- | :--- | :--- | :--- | :--- |
| `chrisbanes/skills` | Apache-2.0 | `.opencode/plugins/chrisbanes-skills.js`, `scripts/release.py`, `scripts/gitlab_code_host_live_check.py` | Maintainer release tooling & OpenCode host plugin; selected skill folders contain zero scripts. | Stripped `.opencode/` & `scripts/`; copied only 4 pure Markdown skills + `LICENSE`. |
| `GuillemRoca/agent-skills-android` | MIT | `hooks/sdd-cache-{pre,post,purge,selftest}.sh`, `hooks/session-start*.sh`, `hooks/simplify-ignore*.sh`, `scripts/validate-skills.sh` | Well-written SSRF-defended doc cache hooks (`curl --proto '=https'`, private IP blocks, HMAC), but target Claude Code hooks unused in AI Studio; `simplify-ignore.sh` mutates files in-place. | Stripped ALL `hooks/` & `scripts/`; copied only `android-background-work/SKILL.md` + `LICENSE`. |
| `takahirom/roborazzi` | Apache-2.0 | None inside `skills/roborazzi/` | Pure Markdown + 13 references. | Copied verbatim to `community-references/roborazzi/` + `LICENSE` (inactive reference). |
| `aldefy/compose-skill` | MIT | `scripts/{check-description-length,check-versions,validate-plugin-manifest}.sh`, `scripts/check-routing.py` | Benign local CI validators (zero network, zero arbitrary exec). | Excluded mega-skill & scripts; copied only 2 MIT `.md` references + `LICENSE`. |
| `erkamyaman/unslopovich` | MIT | `bin/install.js`, `skills/unslop-anything/scripts/detect.js` | Zero-dep local `fs`/regex script; safe statically, zero network/exec. | Excluded (redundant with `.design-system/` + M3 Expressive). |
| `maxrave-dev/kotlin-footguns` | **GPL-3.0** | `scripts/build_index.py` | Benign local Markdown index checker; **GPL-3.0 copyleft license**. | Excluded due to GPL-3.0 + KMP/Desktop/Media3 skew. |
| `Gracker/Perfetto-Skills` | **AGPL-3.0-or-later** | `bootstrap_trace_processor.py`, `perfetto_*.py` | Downloads external binary via HTTPS w/ SHA-256 lock (`trace-processor-lock.json`); runs local subprocess; **AGPL-3.0-or-later copyleft**. | Excluded due to AGPL-3.0 + external binary + duplicate of `android-official/android-profiler`. |
| `ehmo/platform-design-skills` | MIT | None | Pure Markdown; stale Accompanist permission pattern. | Excluded. |
| `haidrrrry/compose-kotlin-agent-skills` | MIT | `scripts/validate_skills.py`, `scripts/update_lock.sh` | Benign local frontmatter validator. | Excluded (redundant + Hilt lock-in). |
| `prasad-vennam/Awesome-Android-AI-Agent-Skills` | MIT | `scripts/*.py` | Local catalog generators only; skills contain technical inaccuracies. | Excluded. |
| `new-silvermoon/awesome-android-agent-skills` | Apache-2.0 | None | Broken repo (`README.md` targets non-existent `.github/skills/`). | Excluded. |
| Phase-1 repos (`skydoves` ×2, `hamen`, `santimattius`, `droidrun`) | Apache-2.0 / MIT | Phase-1 audited (`hamen/jetpack-compose-audit/scripts/`, `droidrun` Python daemon) | Only `droidrun/mobile-harness` required incompatible live ADB/HTTP/Cloud execution and was excluded. | 17 skills installed cleanly in `/.skills/community/`. |

---

## 5. Verification Checklist

- [x] Temporary clone staging directories `/tmp/skill-eval2` and `/tmp/skill-eval2-extra` removed cleanly.
- [x] Every newly added skill (`kotlin-concurrency-and-flow`, `compose-focus-navigation`, `compose-animations`, `compose-state-and-effects`, `android-background-work`) and reference pack (`roborazzi`, `aldefy-compose-references`) verified readable via `view_file`.
- [x] Zero modifications made to ClipVault source files, `AndroidManifest.xml`, `res/`, or Gradle build files.
