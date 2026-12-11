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

A six-minute [demo script](docs/DEMO.md) walks through both tabs.

## Build and run

Install the Android SDK (platform 37.1 and Platform-Tools), JDK 25 for the Gradle daemon (`JAVA_HOME`) and JDK 17 for
the project toolchain. Then, with an emulator or device on Android 13 (API 33) or later:

```bash
./gradlew :app:installDebug
adb shell am start -n com.mobile.skwirl/.MainActivity   # debug has a second launcher activity (LeakCanary)
```

The default build needs no secrets, tokens or Firebase project. Optional owner configuration, all in
`local.properties` or untracked files and never in Git:

| Option | Effect |
|---|---|
| `MAPBOX_PUBLIC_TOKEN=pk.…` | Mapbox Directions with live traffic and closures instead of OSRM ([ADR-0013](docs/adr/0013-journey-routing-provider.md)) |
| `app/google-services.json` | Crashlytics and Performance, off until the user opts in ([Observability](docs/OBSERVABILITY.md)) |
| `-Pskwirl.journey=false` | The Weather-only app |

## Architecture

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
- **One source of truth per screen.** ViewModels expose immutable state collected with `collectAsStateWithLifecycle`;
  repositories are main-safe and offline first; errors are typed, and cancellation is never swallowed.
- **Time is explicit.** Instants and an injected `Clock` everywhere; a place's own `ZoneId` for display
  ([ADR-0008](docs/adr/0008-time-handling.md)), tested across DST changes.
- **Optional things stay removable.** Firebase is absent from the classpath without a config file
  ([ADR-0006](docs/adr/0006-firebase-build-isolation.md)); Mapbox is one adapter behind a `RouteProvider` contract.

Modules, DI bindings, navigation and build logic: [Architecture](docs/ARCHITECTURE.md). Every decision with an
alternative worth recording is an [ADR](docs/adr/).

## Quality

```bash
./gradlew qualityCheck   # Spotless, Android Lint (debug + release), Detekt, unit + Robolectric tests, Kover
```

- About 900 JVM tests: domain algorithms, repositories against recorded provider responses, ViewModels, and Compose UI
  on Robolectric, including 200 % font layouts.
- 99 Roborazzi screenshot goldens (light / dark, phone / expanded width, large text), verified on Linux CI.
- Instrumented critical user journeys (search → forecast, offline relaunch, permission denial, plan a trip and change
  departure) and Accessibility Test Framework checks on the main screens.
- GitHub Actions with SHA-pinned actions runs the gate, the release builds and the screenshot verification on every push
  and pull request.
- `:benchmark` measures startup and scrolling and generates the Baseline and Startup Profiles packaged in release.

Commands, device matrix and recorded results: [Testing](docs/TESTING.md). Accessibility evidence:
[Accessibility](docs/ACCESSIBILITY.md). Performance: [Performance](docs/PERFORMANCE.md).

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

One engineer owned scope, design review and every merge. The implementation was AI-assisted: a lead agent planned
tasks from the SPEC and dispatched them to Claude, Codex and Gemini writers in isolated Git worktrees, and every
significant change was reviewed by a model from a different provider before it was integrated. The protocol, its
failure drills and the routing rules are in [Agent workflow](docs/AGENT_WORKFLOW.md) and
[ADR-0007](docs/adr/0007-multi-provider-orchestration.md); the task log is [Progress](docs/PROGRESS.md). The code and
documentation are written so that a developer without any AI tooling can continue the work.

## Build variants

| Variant | R8 and resource shrinking | Signing | Application ID | Use |
|---|---|---|---|---|
| `debug` | off | debug key | `com.mobile.skwirl` | development, StrictMode, LeakCanary, instrumented tests |
| `release` | on, all packages | none (unsigned APK) | `com.mobile.skwirl` | what would ship; sign outside the repository |
| `review` | as `release` | debug key | `com.mobile.skwirl.review` | try the release code on a device, next to debug |
| `minifiedSmoke` | as `release` | debug key | `com.mobile.skwirl.smoke` | never shipped; checks the minified data path |

```bash
./gradlew :app:assembleReview
adb install -r app/build/outputs/apk/review/app-review.apk
```

No variant needs a signing secret, and none is stored in the repository. Each minified build writes
`app/build/outputs/mapping/<variant>/mapping.txt`; keep the one of a distributed build to de-obfuscate its stack traces
(`retrace mapping.txt trace.txt`, in the SDK's `cmdline-tools`). `configuration.txt` next to it lists every keep rule R8
received and where it came from. The app's own rules go in `app/src/main/keepRules/`.

All variants forbid cleartext HTTP and trust only system certificates (`res/xml/network_security_config.xml`). From
Android 17 the platform itself still allows cleartext to loopback addresses, which do not leave the device.

Smoke check of the minified build (device or emulator; run it after changing keep rules, R8 settings or a library that
uses reflection):

```bash
./gradlew :app:assembleMinifiedSmoke
adb install -r app/build/outputs/apk/minifiedSmoke/app-minifiedSmoke.apk
adb shell am instrument -w com.mobile.skwirl.smoke/com.mobile.skwirl.smoke.MinifiedSmokeInstrumentation
```

It passes with `smoke=PASS` and `INSTRUMENTATION_CODE: -1`; `am instrument` exits 0 even on failure, so read the output.
It replays the recorded Open-Meteo responses through Retrofit and kotlinx.serialization, stores the result with Room,
and reads it back through `WeatherRepository` and the dashboard ViewModel from the real Hilt graph, without network.
`-e live true` adds one real request for the public Zagreb city centre.

It is a build type with its own instrumentation, not an `androidTest` with `testBuildType`: a separate test APK can only
call classes that R8 left in place, so it would need extra keep rules and would no longer test what ships. The limit:
the check's own calls are one more input to R8, so this build is close to `release` but not byte-identical to it.
