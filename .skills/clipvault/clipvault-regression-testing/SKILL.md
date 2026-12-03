---
name: clipvault-regression-testing
description: ClipVault-specific regression testing workflow mapping all 19 unit test suites, pure-JVM test execution commands, known Robolectric offline Maven 429 limitations, Compose compiler metric verification, and post-change verification gates.
metadata:
  project: ClipVault
  paired_official_skill: .skills/android-official/testing-setup/SKILL.md
---

# ClipVault Regression Testing

## 1. ClipVault Test Suite Inventory (`app/src/test/java/com/example/`)

### Pure-JVM Fast Regression Suites (Verified Runnable in AI Studio)
Run targeted suites using `gradle :app:testDebugUnitTest --tests "..."` (NEVER use `./gradlew` and NEVER run concurrently with `compile_applet`):
1. `com.example.PerformanceOptimizationTest` — Startup snapshot, caching, optimization invariants.
2. `com.example.QuickBubbleEngineTest` — `QuickBubbleGeometryEngine`, docking, origin expansion, bounds clamping, section logic.
3. `com.example.QuickPasteEngineTest` — `QuickPasteEngine` paste routing & fallback logic.
4. `com.example.SpringPhysicsSolverTest` — `SpringPhysicsSolver` convergence, damping, stability.
5. `com.example.FluidPhysicsEngineTest` — `FluidPhysicsEngine` motion curves & velocity continuity.
6. `com.example.SpotlightSearchEngineTest` — Spotlight ranking, fuzzy matching, filtering.
7. `com.example.ClipRepositoryUnitTest` — Repository business logic with fakes.
8. `com.example.ContentClassifierAndSensitiveTest` — `ContentClassifier` & `SensitiveContentDetector` accuracy.
9. `com.example.ClipMergeAndActionsEngineTest` — `ClipMergeAndActionsEngine` merge & action rules.
10. `com.example.PowerToolsEnginesTest` — `AutoRoutingEngine`, `DevCodecAndCryptoEngine`, `SnippetTemplateEngine`.
11. `com.example.RevisionAndTagEngineTest` — `RevisionAndTagEngine` version history & tagging.
12. `com.example.TextTransformAndBackupTest` — `TextTransformEngine` & `VaultBackupManager` round-trip serialization.
13. `com.example.DynamicIconResolverTest` — Launcher icon alias resolution (`15` aliases).
14. `com.example.SeedPaletteEngineTest` — Deterministic Material 3 seed palette generation.
15. `com.example.QuickAddStabilityTest` — Quick-add stability & edge cases.
16. `com.example.ExampleUnitTest` — Baseline sanity check.

### Robolectric Android-Resource Suites (Environment Caveat)
- `com.example.ClipRepositoryDatabaseTest`
- `com.example.ClipVaultUiAndQrTest`
- `com.example.ExampleRobolectricTest`
> **Known AI Studio Sandbox Limitation**: Running Robolectric tests (`@RunWith(RobolectricTestRunner::class)`) can fail with HTTP `429 Too Many Requests` when Robolectric attempts to download `android-all-instrumented-16-robolectric-*.jar` from Maven Central if not cached. Do **NOT** run unfiltered `gradle :app:testDebugUnitTest` blindly and assume failure means broken app logic — check whether the failure is a Robolectric artifact download `429` vs an actual assertion failure, and ALWAYS report Robolectric tests as `NOT VERIFIED` if blocked by Maven rate limiting!

## 2. Mandatory Post-Change Verification Gate
After ANY meaningful code edit to ClipVault:
1. **Compile Gate**: Run `compile_applet` (verifies Kotlin 2.4.21, Compose compiler, KSP for Room & Moshi, resources, and APK packaging).
2. **Targeted Pure-JVM Regression Run**: Execute all pure-JVM test classes relevant to the changed subsystem (or all 16 pure-JVM suites after cross-cutting changes).
3. **Compose Compiler Stability Check (for UI changes)**: Inspect `app/build/compose_compiler/app_debug-module.json` to confirm skippable composable ratio did not regress.
4. **Lint Check (when changing Manifest, lifecycle, resources, or security code)**: Run `lint_applet` or `gradle :app:lintDebug`.
5. **New Regression Test**: Whenever fixing a non-trivial logic, geometry, physics, classifier, or backup bug, add a focused pure-JVM unit test covering the exact regression case so it can run reliably in AI Studio without Robolectric network dependencies.
