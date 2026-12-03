---
name: kotlin-coroutines-and-flow
description: Official Kotlin and Android best practices for structured concurrency, Coroutines, StateFlow, SharedFlow, lifecycle-aware collection, and non-blocking IO. Use when auditing or implementing ViewModels, repositories, background services, or Compose state flows.
metadata:
  source: Official Android Developers & Kotlin Documentation
  references:
    - https://developer.android.com/kotlin/coroutines/coroutines-best-practices
    - https://kotlinlang.org/docs/coroutines-guide.html
    - https://kotlinlang.org/docs/flow.html
    - kb://android/topic/architecture/ui-layer/index
    - kb://android/topic/libraries/architecture/lifecycle
---

# Kotlin Coroutines and Flow Engineering Guide

## 1. Core Structured Concurrency Rules
- **Inject Dispatchers**: Never hardcode `Dispatchers.IO`, `Dispatchers.Default`, or `Dispatchers.Main` inside testable business logic or repositories when deterministic testing is needed; default to injected dispatchers or explicit `withContext(ioDispatcher)` inside data sources.
- **Main-Safe Suspend Functions**: Every `suspend` function exposed by repositories, engines, or DAOs MUST be safe to call from `Dispatchers.Main`. Offload disk, Room queries (non-Flow), DataStore serialization, file deletion, bitmap decode/encode, and large JSON/crypto transforms onto `Dispatchers.IO` or `Dispatchers.Default`.
- **Never Swallow `CancellationException`**: When using `try/catch (e: Exception)` or `runCatching` inside suspend functions, always rethrow `CancellationException` (e.g., `if (e is CancellationException) throw e`) so structured cancellation propagates cleanly instead of leaking coroutines.
- **No `GlobalScope`**: Tie every coroutine to an explicit lifecycle owner:
  - UI/ViewModel: `viewModelScope`
  - Compose side effects: `LaunchedEffect`, `rememberCoroutineScope()`
  - Android Services (e.g., overlay services): dedicated `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)` cancelled unconditionally in `onDestroy()`.

## 2. StateFlow, SharedFlow, and Compose Collection
- **State Holders Expose `StateFlow<UiState>`**: Convert cold upstream Flows (Room + DataStore `combine`) into hot `StateFlow` using:
  ```kotlin
  .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
      initialValue = initialUiState
  )
  ```
  `WhileSubscribed(5_000L)` keeps upstream Room/DataStore subscriptions alive across quick configuration changes while stopping background collection when the app is backgrounded.
- **Always Use `collectAsStateWithLifecycle()`**: In Compose UI, never use plain `collectAsState()` for lifecycle-bound ViewModel flows; use `collectAsStateWithLifecycle()` so collectors automatically pause when the lifecycle drops below `STARTED`.
- **Minimize Flow Emission Churn**:
  - Apply `.distinctUntilChanged()` (or `.map { ... }.distinctUntilChanged()`) before expensive downstream `combine` or UI projection steps.
  - Keep expensive filtering, sorting, or search scoring off `Dispatchers.Main` via `.flowOn(Dispatchers.Default)`.
  - Use `flatMapLatest` for search queries or dynamic filters so stale emissions cancel immediately.
- **One-Off UI Events**: Represent transient user messages or navigation triggers as state (consumed via an explicit `onConsumed()` callback) or buffered `Channel`/`SharedFlow` collected inside `repeatOnLifecycle(Lifecycle.State.STARTED)` — never drop events or re-trigger them on rotation.

## 3. DataStore & Room Concurrency Rules
- **Never `runBlocking` on the Main Thread for DataStore**: `DataStore.data.first()` performs disk I/O and can trigger ANRs if called with `runBlocking` on the UI thread. Use asynchronous collection, or for cold-start theme synchronization before first frame, read a lightweight, tiny synchronous snapshot (`SharedPreferences`) updated asynchronously alongside DataStore.
- **Batch Room Writes**: Wrap multi-row mutations (imports, merges, deletes, re-indexing) in Room `@Transaction` blocks to avoid emitting intermediate Flow updates that cause redundant recompositions.
- **Avoid Heavy Work Inside `combine` on Main**: If `combine(clipsFlow, prefsFlow, queryFlow)` executes search scoring or grouping across hundreds of clips, attach `.flowOn(Dispatchers.Default)` immediately after `combine`.

## 4. Coroutine Testing Checklist
- Use `kotlinx-coroutines-test` (`runTest`, `StandardTestDispatcher`, `UnconfinedTestDispatcher`, `advanceUntilIdle()`).
- Never use real `Thread.sleep()` in coroutine unit tests; drive virtual time via `TestScope.advanceTimeBy(...)`.
- Verify cancellation cleanup when jobs or service scopes are cancelled mid-operation.
