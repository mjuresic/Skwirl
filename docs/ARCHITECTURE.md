# Architecture

Pragmatic clean architecture with unidirectional data flow (SPEC §4). Module decisions: [ADR-0002](adr/0002-initial-module-structure.md).

## Module graph

```mermaid
graph TD
    app[":app"] --> weather[":feature:weather"]
    app --> journey[":feature:journey"]
    app --> data[":core:data"]
    app --> designsystem[":core:designsystem"]
    weather --> designsystem
    weather --> domain[":core:domain"]
    journey --> designsystem
    journey --> domain
    data --> domain
    testing[":core:testing"] --> domain
    benchmark[":benchmark"] -. instruments .-> app
```

```text
:app                 Composition root: Hilt graph, Navigation 3 shell, build variants, optional Firebase diagnostics
:feature:weather     Search, dashboard, places, settings: screens and ViewModels
:feature:journey     Journey planner, checkpoint timeline, Smart Departure, MapLibre route map, saved trips
:core:designsystem   Theme, tokens, hazard badges, mascot and sky scenes, shared Compose components
:core:data           Open-Meteo, OSRM / Mapbox / Valhalla adapters, Room cache, repositories, location
:core:domain         Pure Kotlin: weather and journey models, contracts, route and hazard algorithms
:core:testing        Fakes, fixtures and a test clock for the domain contracts (test source sets only)
:benchmark           Macrobenchmarks and Baseline / Startup Profile generation against the release build
```

## Packages

Inside a module, code is grouped by what it is about, not by layer. Tests use the package of the code they test.

| Module | Packages |
|---|---|
| `:core:domain` | `weather`, `place`, `location`, `route` (route geometry, index, provider contract), `journey` (plan, checkpoints, evaluation, departure ranking, road notices, saved journeys), `hazard`, `time`, `network`, `privacy`, `result` |
| `:core:data` | `weather/openmeteo`, `weather/repository`, `search`, `location`, `journey` (OSRM / Mapbox / Valhalla, route forecast), `local` (Room database, forecast cache, place and journey libraries), `di`, `diagnostics`, `network`, `privacy` |
| `:feature:weather` | `dashboard` (+ `ui`), `search` (+ `ui`), `places`, `location`, `settings`, `diagnostics` |
| `:feature:journey` | root (`JourneyScreen`, `JourneyViewModel`, hero, shared layout, messages, mood), `planner`, `departure`, `route`, `checkpoints`, `trips` |
| `:core:designsystem` | `theme`, `component`, `icon`, `preview` |

The journey packages call each other (the screen composes all of them; they share the layout helpers in the root). They
help a reader find code; they are not enforced boundaries. Module boundaries are the enforced ones.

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
