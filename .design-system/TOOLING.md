# ClipVault — Environment & Tooling Record (`TOOLING.md`)

## Runtime & Build Environment (Verified)
- **Host OS:** Linux x86_64 gVisor cloud container (`4.19.0-gvisor`).
- **Toolchain:** Gradle `9.3.1`, AGP `9.1.1`, Kotlin `2.4.21`, KSP `2.3.5`, Compose BOM `2024.09.00`, OpenJDK `21.0.13` (Eclipse Adoptium).
- **Android SDK:** `ANDROID_SDK_ROOT=/opt/android/sdk`, `compileSdk = 36.1`, `targetSdk = 36`, `minSdk = 24`.
- **Additional Runtimes Present:** Node.js `v22.23.4`, npm/npx `10.9.9`, Python `3.11.2` (without `google.protobuf`), Git `2.39.5` (workspace is not an initialized git repo), `android` CLI (`/usr/local/bin/android` — restricted to `android docs search` and `android docs fetch` only).
- **Font & Visual Asset Tooling:** `font-util` (`space_grotesk.ttf`, `plus_jakarta_sans.ttf`, `jetbrains_mono.ttf` bundled in `app/src/main/res/font/`); `generate_image` + ImageMagick (`convert`) for adaptive launcher icon & empty vault art.

## Installed Engineering Tooling & Diagnostics
- **Build Verification:** `compile_applet` (Gradle Kotlin DSL build verification).
- **Compose Compiler Stability & Skippability Reports:** Enabled via `composeCompiler { reportsDestination / metricsDestination = layout.buildDirectory.dir("compose_compiler") }` using the built-in `org.jetbrains.kotlin.plugin.compose` (`2.4.21`) plugin (zero extra dependencies).
- **Debug Memory Leak Detection:** `debugImplementation("com.squareup.leakcanary:leakcanary-android:2.14")` (active in debug APKs on physical Android devices; zero release APK impact).
- **Static Analysis (Android Lint):** Built into AGP `9.1.1` (`lint_applet` / `gradle :app:lintDebug`).
- **Unit Testing:** `gradle :app:testDebugUnitTest --tests ...` (16 pure-JVM JUnit 4 + `kotlinx-coroutines-test` suites verified runnable).
- **Official Knowledge Base Access:** `android docs search` / `android docs fetch` (`kb://android/...`, `kb://JetBrains/...`) + `search_web` (`developer.android.com`, `kotlinlang.org`, `github.com/android/skills`).

## Installed Project Skills & Rules (`.skills/` & `/AGENTS.md`)
- **Official Android Skills (`.skills/android-official/`):** 9 official skills (32 files) fetched verbatim from `https://github.com/android/skills` at commit `7f7b21730a605d112ca9f79b6e40105ce7b670ee` (`jetpack-compose-performance`, `adaptive`, `anr-audit-and-fix`, `android-profiler`, `testing-setup`, `edge-to-edge`, `android-permissions-security`, `android-intent-security`, `r8-analyzer`).
- **Curated Official Guides (`.skills/engineering-guides/`):** 4 official-source guides (`kotlin-coroutines-and-flow`, `compose-animations-and-gestures`, `material3-expressive-android`, `android-mobile-accessibility`).
- **ClipVault-Specific Skills (`.skills/clipvault/`):** 8 architecture-grounded skills (`clipvault-performance-engineering`, `clipvault-compose-optimization`, `clipvault-animation-and-gesture-engineering`, `clipvault-android-lifecycle`, `clipvault-memory-and-crash-investigation`, `clipvault-physical-device-qa`, `clipvault-regression-testing`, `clipvault-code-review`).
- **Vetted Community Skills (`/.skills/community/` & `/.skills/community-references/`):** 22 active curated MIT/Apache-2.0 skills (6 `skydoves/compose-performance-skills`, 2 `hamen/compose_skill`, 4 `chrisbanes/skills`, 1 `GuillemRoca/agent-skills-android`, 9 `skydoves/android-testing-skills`) plus 2 reference-only packs (`takahirom/roborazzi`, `aldefy` cherry-picked Compose refs); 11 additional repositories audited and excluded or held reference-only for license/runtime/duplication hygiene — see `/COMMUNITY_SKILLS_REGISTRY.md` and `/SKILL_DEPENDENCY_AND_OVERLAP_REPORT.md`.
- **Persistent Rules:** `/AGENTS.md` (13 mandatory project engineering rules + skill index & precedence rules).

## Known Environment Limitations
- **No Auto-Loading Confirmation for Project `.skills/` or `AGENTS.md`:** AI Studio Build mode auto-injects built-in platform skills from `/skills/system_skills/`, not workspace `.skills/` or `AGENTS.md`. The agent can read workspace skills explicitly via `view_file`.
- **No MCP Server Configuration/Invocation:** AI Studio Build mode does not support custom MCP server registration or invocation.
- **No Android Emulator / ADB / Physical Device Access:** No emulator, instrumented tests (`androidTest`), Macrobenchmark (`FrameTimingMetric`), Maestro, or Perfetto live recording can execute inside the cloud container.
- **Detekt Incompatibility:** Detekt `1.23.x` does not support Gradle `9.3.1` / Kotlin `2.4.21`; Detekt `2.0.0-alpha.5/.6` requires Gradle `9.5.1–9.6.1`, which conflicts with the container's locked Gradle `9.3.1` toolchain.
- **Robolectric Offline Cache:** Unfiltered Robolectric tests (`ClipRepositoryDatabaseTest`, `ClipVaultUiAndQrTest`, `ExampleRobolectricTest`) can hit Maven Central HTTP `429` rate limits when fetching `android-all-instrumented-16-robolectric-*.jar`.
- **R8 Analyzer Python Scripts:** Container Python lacks `google.protobuf` (`protobuf>=6.33.4`); R8 Markdown analysis guides are installed, while `.pb` trace scripts require external Python protobuf or Android Studio.
