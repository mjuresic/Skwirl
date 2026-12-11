# Architecture

Pragmatic clean architecture with unidirectional data flow (SPEC §4). Module decisions: [ADR-0002](adr/0002-initial-module-structure.md).
The first half of this page explains how the main features work; the second half is the reference: modules, packages,
rules, navigation, DI and build logic. Why it is shaped this way: [Decisions](DECISIONS.md#architecture).

## Layers

```mermaid
flowchart TB
    subgraph UI["UI: :feature:weather, :feature:journey, :core:designsystem"]
        screen["Composable screen"] -- events --> vm["ViewModel"]
        vm -- "immutable UiState<br/>(collectAsStateWithLifecycle)" --> screen
    end
    subgraph Domain[":core:domain, pure Kotlin"]
        contracts["Contracts<br/>WeatherRepository, RouteProvider, …"]
        algorithms["Algorithms<br/>route index, checkpoints, hazards, ranking"]
        models["Models, typed errors, Instant + ZoneId"]
    end
    subgraph Data[":core:data"]
        repos["Repositories (main-safe)"]
        remote["Open-Meteo, OSRM, Mapbox, Valhalla<br/>Retrofit + kotlinx.serialization"]
        local["Room: forecast cache,<br/>saved places and trips"]
    end
    vm --> contracts
    vm --> algorithms
    repos -. implements .-> contracts
    repos --> remote
    repos --> local
    app[":app: Hilt wiring, navigation"] -.-> UI
    app -.-> Data
```

State flows down as one immutable object per screen; events flow up as function calls. The ViewModel is the only
place that combines them. Errors cross layers as typed results, never as exceptions, and coroutine cancellation is
always rethrown.

## Weather: offline first

The Room cache is the only source of truth. The screen never waits for the network to show something it already has.

```mermaid
sequenceDiagram
    participant UI as Dashboard
    participant VM as DashboardViewModel
    participant Repo as OfflineFirstWeatherRepository
    participant DB as Room cache
    participant RC as RefreshCoordinator
    participant API as Open-Meteo
    UI->>VM: collect state
    VM->>Repo: observeForecast(place)
    Repo->>DB: read forecast
    DB-->>Repo: cached forecast (or none)
    Repo-->>VM: ForecastSnapshot(cached forecast, freshness)
    VM-->>UI: content with its age
    alt missing, stale or does not cover the needed hours
        Repo-->>VM: ForecastSnapshot(isRefreshing = true)
        Repo->>RC: refresh(place)
        Note over RC: one refresh per place at a time,<br/>runs in the application scope,<br/>honours a 429 hold
        RC->>API: GET forecast (retries 0.5 s, 1 s; Retry-After up to 10 s)
        API-->>RC: forecast
        RC->>DB: write normalised rows
        DB-->>Repo: new forecast
        Repo-->>VM: ForecastSnapshot(new forecast)
        VM-->>UI: content
    end
```

- **Freshness** (`FreshnessPolicy`): current conditions are fresh for 15 minutes, hourly and daily data for 60. A stale
  forecast is still shown, with its age; it is never replaced by an error.
- **Partial data** (`PartialForecastPolicy`): a response missing some fields is kept and the missing parts are shown
  as unknown, not as zero.
- **Refresh** happens once when the data is missing, stale or out of range, when the network returns and when the user
  pulls to refresh. There is no polling timer. A failed refresh keeps the cached forecast on screen and reports the
  typed error next to it (`ForecastSnapshot.lastError`).
- **Retention:** 20 places and 7 days, four normalised tables, explicit migrations ([ADR-0011](adr/0011-data-caching.md)).
- **Search** calls the Open-Meteo geocoding API and ranks the results on the device (`PlaceRanking`) by distance,
  settlement size and name match, so the user's position never leaves the phone.
- **Location** is optional and approximate: `ACCESS_COARSE_LOCATION`, rounded to 0.01° (about 1 km) before use, and
  turned into a town name by the platform geocoder.

## Journey: weather along the route

```mermaid
flowchart LR
    input["From, To,<br/>departure"] --> plan["PlanningRouteRepository"]
    plan --> provider{"RouteProvider"}
    provider -- "token set" --> mapbox["Mapbox Directions"]
    provider -- "default" --> osrm["OSRM"]
    provider -- "network failure,<br/>near a preset" --> demo["Labelled demo route"]
    mapbox --> index
    osrm --> index
    demo --> index
    index["RouteIndex<br/>O(log n) position lookup"] --> sampler["CheckpointSampler<br/>every 25 km or 15 min,<br/>max 100"]
    sampler --> forecast["Route forecast<br/>Open-Meteo, batched"]
    forecast --> hazards["HazardEvaluator<br/>RiskProfile v1"]
    hazards --> zones["Hazard zones<br/>merged stretches"]
    zones --> ui["Timeline, map,<br/>trip at a glance"]
```

1. **Route.** `PlanningRouteRepository` validates the input and asks the `RouteProvider` for a driving route. OSRM is the
   keyless default, Mapbox is used when a token is configured, and a labelled demo route is returned only when the live
   service cannot be reached and both ends are within 25 km of a bundled preset ([ADR-0014](adr/0014-keyless-routing-and-map.md)).
   A straight line is never used as a route.
2. **Index.** `RouteIndexBuilder` turns the geometry into cumulative distances and drive times, so "where is the car
   after 37 minutes" is a binary search.
3. **Checkpoints.** `CheckpointSampler` places a checkpoint every 25 km or every 15 minutes of driving, whichever comes
   first, at most 100 per trip, and gives each one the time the car will pass it.
4. **Forecasts.** The forecast for every checkpoint is fetched in batches, and the hour that matches the checkpoint's
   arrival time is selected.
5. **Hazards.** `HazardEvaluator` applies [RiskProfile v1](adr/0012-risk-profile-v1.md) to that hour: wind gusts, rain,
   snowfall, visibility and freezing temperature each give LOW, CAUTION or HIGH, and missing data gives UNKNOWN.
   Adjacent checkpoints with the same rating merge into hazard zones.
6. **Context.** After the plan is shown, the road name and the nearest town are added to each checkpoint
   ([ADR-0015](adr/0015-roadside-names.md)), and bridges, tunnels and, with Mapbox, live incidents are added as road
   status ([ADR-0016](adr/0016-road-status.md)). These are best effort and never block the plan.

The UI shows the same result three ways: a trip summary with the share of the drive in calm weather, a checkpoint
timeline that works with a screen reader, and a MapLibre map with the route coloured by risk. Risk is always an icon
shape, a word and a colour, never colour alone.

| Trip and map | Along the way |
|---|---|
| ![Planned trip from Split to Zagreb with the route on a map and a temperature at each checkpoint](media/journey-trip.png) | ![Checkpoint strip with the time, weather and risk at each town along the route](media/journey-along-the-way.png) |

## Smart Departure: replaying the next 24 hours

Once the forecasts are fetched, changing the departure time needs no network. `JourneyPlan.evaluate(departure)` shifts
every checkpoint's arrival time and picks the matching forecast hour again.

```mermaid
flowchart LR
    plan["JourneyPlan<br/>(route + forecasts)"] --> slots["49 departure slots<br/>now … +24 h, every 30 min"]
    slots --> eval["evaluate(departure)<br/>for each slot, offline"]
    eval --> rank["rankDepartureSlots"]
    rank --> deadline{"Arrival<br/>deadline?"}
    deadline --> rec["recommendDeparture"]
    rec --> available["Available:<br/>best slots"]
    rec --> nofeasible["NoFeasibleOption"]
    rec --> insufficient["InsufficientForecast"]
    rec --> unavailable["Unavailable"]
```

Slots are ranked by fixed rules, compared in order until one differs:

1. more checkpoints with a known forecast;
2. a lower worst hazard;
3. less time driven in caution or high risk;
4. fewer kilometres driven in caution or high risk;
5. the earlier departure.

There are no weights to tune, and the app can say in one sentence why it suggests a slot. If the best feasible slot is
still UNKNOWN, the answer is "not enough forecast", not a recommendation.

![Smart Departure suggesting a calmer departure tomorrow, below the controls for moving the departure by 30 minutes](media/journey-departure.png)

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
