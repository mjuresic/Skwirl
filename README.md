# Skwirl

A native Android weather app that also answers the question a driver, or a driverless car, actually has: *what will the
weather be on the road, at the time I get there?* Kotlin, Jetpack Compose, clean architecture, offline first, English
and Croatian, minSdk 33.

- **Weather.** Search any city or use your approximate location for current conditions, the next 24 hours and a 7-day
  outlook. Forecasts are cached in Room and served offline with their age; they refresh when the network returns.
- **Journey.** Plan a trip between two places. Skwirl routes it, places timed checkpoints along the line, fetches the
  forecast for each one at the hour you will pass it, and flags wind gusts, rain, snow, low visibility and freezing risk
  on an accessible timeline and a map. **Smart Departure** replays the next 24 hours in 30-minute slots and suggests a
  departure with less exposure, optionally before an arrival deadline.
- **No keys needed.** Every clone gets real routing (OSRM) and a real map (MapLibre + OpenFreeMap). A Mapbox token,
  when configured, switches routing to Mapbox with live traffic and closures. A labelled offline demo route is used only
  when the live services cannot be reached.

The product contract is [SPEC](SPEC.md); what is done, what is not and why is in
[implementation status](docs/IMPLEMENTATION_STATUS.md).

## Screenshots

Captured from the debug build on an API 37 emulator (Pixel 7 Pro). The forecast is live Open-Meteo data for Split.

| Welcome | Search | Forecast | Dark theme | Croatian |
|---|---|---|---|---|
| ![First-run welcome with the squirrel waving in a meadow](docs/media/welcome-light.png) | ![Place search results for Split](docs/media/search-light.png) | ![Forecast dashboard for Split with the mascot under a cloud](docs/media/dash-light.png) | ![The same forecast in the dark theme](docs/media/dash-dark.png) | ![The forecast with the app language set to Croatian](docs/media/dash-hr.png) |

| Launch: splash, SKWIRL intro, welcome | Tap the mascot |
|---|---|
| ![Animated capture: after the squirrel splash scene, the squirrel hops across the sky, its paw prints become the SKWIRL wordmark, and the intro fades into the welcome screen](docs/media/splash-welcome.gif) | ![Animated capture: tapping the mascot changes its remark](docs/media/chatter.gif) |

Journey, with a live route from Split to Zagreb (keyless OSRM routing, MapLibre map, Open-Meteo forecasts per checkpoint):

| Plan | Trip and map | Smart Departure | Along the way |
|---|---|---|---|
| ![Journey planner with Split as the origin and Zagreb as the destination](docs/media/journey-planner.png) | ![Planned trip: arrival time, a rain remark from the mascot, and the route on a map with a temperature at each checkpoint](docs/media/journey-trip.png) | ![Departure controls and the Smart Departure card recommending a calmer departure tomorrow](docs/media/journey-departure.png) | ![Checkpoint strip with the time, weather and risk at each town along the route](docs/media/journey-along-the-way.png) |

A six-minute [demo script](docs/DEMO.md) walks through both tabs.

## Build and run

Install the Android SDK (platform 37.1 and Platform-Tools), JDK 25 for the Gradle daemon (`JAVA_HOME`) and JDK 17 for
the project toolchain. Then, with an emulator or device on Android 13 (API 33) or later:

```bash
./gradlew :app:installDebug
adb shell am start -n com.mobile.skwirl/.MainActivity   # debug has a second launcher activity (LeakCanary)
```

The default build needs no secrets, tokens or Firebase project. A Mapbox token (live traffic), a Firebase config and
the Weather-only build are optional; see [Build](docs/BUILD.md#optional-configuration). Release, review and minified
variants are described there too.

## Documentation

Read in this order; each page stands on its own.

1. [How it was built](docs/HOW_WE_BUILT_IT.md): the five days, the order of the work and what the history shows.
2. [Decisions](docs/DECISIONS.md): the choices that shaped the app, what they cost, and where it deviates from the SPEC.
3. [Tech stack](docs/TECH_STACK.md): libraries, services and tools, with versions and reasons.
4. [Architecture](docs/ARCHITECTURE.md): how weather, Journey and Smart Departure work, with diagrams; modules and rules.
5. [AI workflow](docs/AI_WORKFLOW.md): how AI coding agents were used as a reviewed team, with numbers and trade-offs.

Everything else, including which files are process records kept for the agents, is listed in the
[documentation map](docs/README.md).

## Architecture at a glance

Pragmatic clean architecture with unidirectional data flow. The domain is plain Kotlin; data implements its contracts;
features depend only on the domain and the design system; `:app` wires everything with Hilt.

```mermaid
flowchart TD
    app[":app"] --> weather[":feature:weather"]
    app --> journey[":feature:journey"]
    app --> data[":core:data"]
    weather --> ds[":core:designsystem"]
    weather --> domain[":core:domain"]
    journey --> ds
    journey --> domain
    data --> domain
```

- **Route intelligence is pure Kotlin** in `:core:domain`: a route geometry index, checkpoints timed along the
  route's drive time, hazard rules ([RiskProfile v1](docs/adr/0012-risk-profile-v1.md)), zone merging and
  departure ranking. It runs and is tested without Android, and replays a departure offline from forecasts already fetched.
- **Offline first.** The Room cache is the single source of truth; the network only writes to it.
- **Time is explicit.** Instants and an injected `Clock` everywhere; a place's own `ZoneId` for display
  ([ADR-0008](docs/adr/0008-time-handling.md)), tested across DST changes.
- **Optional things stay removable.** Firebase is absent from the classpath without a config file
  ([ADR-0006](docs/adr/0006-firebase-build-isolation.md)); Mapbox is one adapter behind a `RouteProvider` contract.

## Quality

```bash
./gradlew qualityCheck   # Spotless, Android Lint (debug + release), Detekt, unit + Robolectric tests, Kover
```

- About 900 JVM tests: domain algorithms, repositories against recorded provider responses, ViewModels, and Compose UI
  on Robolectric, including 200 % font layouts.
- 99 Roborazzi screenshot goldens (light / dark, phone / expanded width, large text), verified on Linux CI.
- 59 instrumented tests: critical user journeys (search → forecast, offline relaunch, permission denial, plan a trip and
  change departure) and Accessibility Test Framework checks on the main screens.
- GitHub Actions with SHA-pinned actions runs the gate, the release builds and the screenshot verification on every push
  and pull request.
- `:benchmark` measures startup and scrolling and generates the Baseline and Startup Profiles packaged in release.

Commands and the latest recorded results: [Testing](docs/TESTING.md). Build variants and the minified smoke check:
[Build](docs/BUILD.md). Accessibility: [Accessibility](docs/ACCESSIBILITY.md). Performance: [Performance](docs/PERFORMANCE.md).

## Privacy and attribution

Location is approximate only (`ACCESS_COARSE_LOCATION`), requested when you tap **Use my location**, rounded to 0.01°
before it leaves the device and never logged. Search results are ranked on the device, so the reference point is not
sent anywhere. In builds with Firebase, telemetry is off until the user opts in. Settings → Data sources lists what
each provider receives.

Weather by [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0, free non-commercial tier), place search with
[GeoNames](https://www.geonames.org/) data. Routing by [OSRM](https://project-osrm.org/), map tiles by
[OpenFreeMap](https://openfreemap.org/) © OpenMapTiles, bridges and tunnels via the FOSSGIS Valhalla server; map and
road data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) (ODbL). The mascot artwork is the
owner's ([asset licences](docs/ASSET_LICENSES.md)).

## Known limitations

- Device evidence is from an API 37 emulator. API 33 (minSdk) and physical devices have not been run.
- TalkBack, Switch Access and Voice Access have not been exercised by a person; automated checks and a 200 % text pass
  have ([Accessibility](docs/ACCESSIBILITY.md)).
- Performance numbers are emulator-only and support no improvement claim.
- The release APK is about 56 MB because MapLibre ships native code for four ABIs; an App Bundle delivers one
  (about 12 MB of native code on arm64).
- The OSRM demo server is rate-limited (one request per second) and has no traffic; it is a showcase default, not a
  production routing backend.
- Live Trip Guard (SPEC §7) and the optional integrations are deferred by owner decision.

## How it was built

One engineer owned the scope, the design review and every merge, over five days in December 2026. The code was written
with AI coding agents from three providers working as a small team: a lead agent planned tasks from the SPEC and
dispatched them to writers in isolated Git worktrees, and a model from a different provider reviewed every significant
change before it was integrated. The code and documentation are written so that a developer without any AI tooling can
continue the work. The full story is in [How it was built](docs/HOW_WE_BUILT_IT.md) and [AI workflow](docs/AI_WORKFLOW.md).
