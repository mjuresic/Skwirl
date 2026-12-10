# Architecture

Pragmatic clean architecture with unidirectional data flow (SPEC §4). Module decisions: [ADR-0002](adr/0002-initial-module-structure.md).

## Module graph (T-008)

```mermaid
graph TD
    app[":app"] --> designsystem[":core:designsystem"]
    app --> data[":core:data"]
    app --> weather[":feature:weather"]
    weather --> designsystem
    weather --> domain[":core:domain"]
    data --> domain
    testing[":core:testing"] --> domain
```

```text
:app                 Android application: composition root (Hilt, Navigation 3 shell; services later)
:feature:weather     Android library + Compose: weather search and dashboard UI, state holders (placeholder Weather home until W-009)
:core:designsystem   Android library + Compose: theme, tokens, reusable components (holds the template theme)
:core:data           Android library: network, cache, repositories, provider adapters (only DI providers until W-xxx)
:core:domain         Kotlin/JVM: models, contracts, algorithms (only a wiring marker until W-001)
:core:testing        Kotlin/JVM: fakes, fixtures, test clock for domain contracts (testImplementation only)
```

`:app` depends on `:core:data` so Hilt can assemble its modules; it does not yet depend on `:core:domain` directly.
`:feature:journey` (M2, J-008) and `:benchmark` (M6, Q-001) are added later.

## Rules

- `:core:domain` is pure Kotlin: no Android, Compose, Retrofit, Room, Mapbox, Firebase or AI SDKs. It uses the Kotlin JVM
  plugin, so the Android SDK is not on its classpath. JVM libraries (e.g. Retrofit) could still be added explicitly:
  `DomainPurityTest` only probes selected framework classes on the test runtime classpath, so reviewers must also check
  `:core:domain` dependency changes (`./gradlew :core:domain:dependencies`).
- Features depend on `:core:domain` contracts and `:core:designsystem`, never on `:core:data` or on another feature.
- `:core:data` implements domain contracts and never depends on UI modules.
- `:app` wires everything; it is the only module that may see every other one.
- `:core:testing` is consumed only through `testImplementation`/`androidTestImplementation`.
- No circular dependencies (Gradle rejects them).

## Navigation (W-007)

Decisions and how to add a screen: [ADR-0010](adr/0010-navigation.md).

`MainActivity` shows `SkwirlApp` (`:app`, `navigation/`): a `NavigationSuiteScaffold` around a Navigation 3 `NavDisplay`.
Keys and the key-to-screen mapping live in `:app`; features expose screens (`WeatherHomeScreen`) and receive navigation as
callbacks, so they depend on neither Navigation 3 nor each other.

| Aspect | Behaviour |
|---|---|
| Destinations | Weather (start); Journey via `BuildConfig.JOURNEY_ENABLED`, on by default (`-Pskwirl.journey=false` removes it) |
| Back stacks | One per destination, saved across rotation and process death |
| Back | Pops the current stack, then returns to Weather, then leaves the app |
| Layout | Bar below 600 dp width, rail from 600 dp (expanded at large font), none with a single destination |
| Insets | Edge to edge; screens apply `safeDrawing`, the scaffold consumes what the bar or rail covers |

## Dependency injection (Hilt)

`SkwirlApplication` (`@HiltAndroidApp`) is the composition root and `MainActivity` is an `@AndroidEntryPoint`.
`:core:domain` has no Hilt or `javax.inject` dependency; bindings of its contracts live with their implementations.

| Binding | Provided by | Notes |
|---|---|---|
| `java.time.Clock` | `:core:data` `di/TimeModule` | UTC |
| `@IoDispatcher CoroutineDispatcher` | `:core:data` `di/CoroutinesModule` | `Dispatchers.IO` |
| `@DefaultDispatcher CoroutineDispatcher` | `:core:data` `di/CoroutinesModule` | `Dispatchers.Default` |
| `@ApplicationScope CoroutineScope` | `:core:data` `di/CoroutinesModule` | singleton, `SupervisorJob` on `Default` |
| `Set<StartupTask>` | `:app` `startup/StartupModule` | run from `SkwirlApplication.onCreate`; empty in release |

The qualifiers live in `:core:data` because repositories there need them and cannot see `:app`. Features do not depend on
`:core:data`, so they cannot inject a qualified dispatcher; they call main-safe repositories instead. The unqualified
`Clock` is injectable anywhere in the app graph.

The clock is UTC because it only answers "what instant is it". Domain data is stored and compared as `Instant`, and
anything shown to the user uses the place's `ZoneId`, never the clock's zone or the device's.

Instrumented tests run in `HiltTestApplication` (`SkwirlTestRunner`), so each needs `@HiltAndroidTest` and a
`HiltAndroidRule`. `SkwirlApplication.onCreate`, and therefore the startup tasks, do not run there.

## Debug diagnostics

Debug builds only; release has neither.

- **StrictMode:** `app/src/debug` contributes a `StartupTask` that sets thread and VM policies with `detectAll()` and
  `penaltyLog()`. Read violations with `adb logcat -s StrictMode`.
- **LeakCanary:** `debugImplementation`, installs itself and adds its own "Leaks" launcher icon. Because the debug app then
  has two launcher activities, tools that start it by package name may need `.MainActivity` named explicitly.

## Build logic

Shared configuration lives in the `build-logic` included build (`build-logic/src/main/kotlin/com/mobile/skwirl/buildlogic`).
Versions come from `gradle/libs.versions.toml`; platform levels from `SkwirlBuild.kt`.

| Plugin | Applies | Used by |
|---|---|---|
| `skwirl.android.application` | `com.android.application`, SDK levels, JDK 17 toolchain, `skwirl.quality` | `:app` |
| `skwirl.android.library` | `com.android.library`, SDK levels, JDK 17 toolchain, `skwirl.quality` | `:core:data`, `:core:designsystem`, `:feature:*` |
| `skwirl.android.compose` | Compose compiler, `buildFeatures.compose`, Compose BOM + preview tooling | `:app`, `:core:designsystem`, `:feature:*` |
| `skwirl.hilt` | Hilt + KSP, `hilt-android`, `hilt-compiler`, the `kotlin-metadata-jvm` constraint | `:app`, `:core:data` |
| `skwirl.jvm.library` | `org.jetbrains.kotlin.jvm`, JDK 17 toolchain, `skwirl.quality` | `:core:domain`, `:core:testing` |
| `skwirl.quality` | Lint policy, Detekt (syntax-only, ADR-0005), Kover `coverage` variant, module `qualityCheck` | all modules (via the above) |

Apply `skwirl.hilt` after an Android convention plugin; Hilt's Gradle plugin does not work on JVM modules. A feature
adds it when it gets its first `@HiltViewModel`. Hilt test dependencies are declared by the module that has the tests.

Platform levels: compileSdk 37.1, targetSdk 37, minSdk 33 (never lower), JDK 17 toolchain.

The root `qualityCheck` runs `spotlessCheck`, every module's `qualityCheck` (Android: `lintDebug`, `lintRelease`,
`detekt`, `testDebugUnitTest`; JVM: `lint`, `detekt`, `test`) and the merged Kover report. A new module gets its gates by
applying a `skwirl.*` plugin; one that has a build file but no convention plugin fails `qualityCheck`.
