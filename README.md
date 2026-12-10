# Skwirl

Skwirl is a native Android weather app and an interview showcase built with Kotlin and Jetpack Compose.
Search for a city or use your current location to see current conditions, hourly weather and a daily outlook.
The Journey tab plans a route, shows forecast hazards at timed checkpoints and suggests a better departure time.
Without a Mapbox token it uses offline route presets. Build with `-Pskwirl.journey=false` for the Weather-only app.
Live Trip Guard and deterministic trip replay are deferred. See the [product contract](SPEC.md) and
[implementation status](docs/IMPLEMENTATION_STATUS.md).

| Feature | Status |
|---|---|
| City search, recents and saved places | Implemented, including last-place restoration |
| Current location | Implemented as an optional action with an approximate-location path |
| Current, hourly and daily forecast | Implemented, with a list alternative to the hourly chart |
| Offline cache and loading, error and empty states | Implemented, with cache age and refresh on reconnect |
| Original adaptive Weather design | Implemented with the owner-supplied mascot, splash scene and reduced-motion support. Foldable and tablet captures are open |
| Accessibility | Automated checks recorded. Human assistive-technology and API 33 checks are open |
| Tests and automated quality gates | Local gate passed. Device coverage has gaps listed in [Testing](docs/TESTING.md) |
| Observability | No-op build verified. Live Firebase verification is pending |
| Journey Planner and Smart Departure | Implemented with offline route presets, a departure slider, an accessible checkpoint timeline and route schematic, and smart departure ranking. Live Mapbox routing needs a token |
| README and CI | Setup documented. Fresh-clone build and hosted GitHub Actions CI pass, including Linux screenshot verification |

## Screenshots

Captured from the debug build on an API 37 emulator (Pixel 7 Pro) on 10 December 2026.
The forecast is live Open-Meteo data for Split, chosen through search.

| Welcome | Search | Forecast | Dark theme | Croatian |
|---|---|---|---|---|
| ![First-run welcome with the squirrel waving in a meadow](docs/media/welcome-light.png) | ![Place search results for Split](docs/media/search-light.png) | ![Forecast dashboard for Split with the mascot under a cloud](docs/media/dash-light.png) | ![The same forecast in the dark theme](docs/media/dash-dark.png) | ![The forecast with the app language set to Croatian](docs/media/dash-hr.png) |

| Launch: splash, SKWIRL intro, welcome | Tap the mascot |
|---|---|
| ![Animated capture: after the squirrel splash scene, the squirrel hops across the sky, its paw prints become the SKWIRL wordmark, and the intro fades into the welcome screen](docs/media/splash-welcome.gif) | ![Animated capture: tapping the mascot changes its remark](docs/media/chatter.gif) |

A short [demo script](docs/DEMO.md) walks through the Weather flow.

## Build and run

Install JDK 17 for the project toolchain, JDK 25 for the Gradle daemon and the Android SDK
(SDK platform 37.1 and Platform-Tools). Set `JAVA_HOME` to JDK 25. Make JDK 17 discoverable by
Gradle and set `ANDROID_HOME` or configure the SDK location through Android Studio.
The app targets API 37 and requires Android API 33 or later. Accept the SDK licenses before building.

With an emulator running or a device connected:

```bash
./gradlew :app:installDebug
adb shell am start -n com.mobile.skwirl/.MainActivity
```

Open the place selector, search for a city such as Zagreb, and select it. With a forecast loaded,
switch to airplane mode and reopen the app to see the cached forecast and its age. Reconnect to
see the refresh. You can also try **Use my location** from the welcome or search screen.

The default build needs no secrets, tokens or Firebase project. Network access is needed for initial
dependency downloads and live weather. Firebase is optional and diagnostics are a no-op in the
default build. See [Observability](docs/OBSERVABILITY.md) for owner setup and consent behavior.

## Architecture

```mermaid
flowchart TD
    app[":app"] --> weather[":feature:weather"]
    app --> data[":core:data"]
    weather --> ds[":core:designsystem"]
    weather --> domain[":core:domain"]
    data --> domain
    testing[":core:testing"] --> domain
```

| Module | Responsibility |
|---|---|
| `:app` | Android entry point, Hilt wiring and optional diagnostics |
| `:feature:weather` | Weather screens, navigation and UI state |
| `:core:designsystem` | Shared Compose components, typography and visual tokens |
| `:core:domain` | Pure Kotlin contracts and weather models |
| `:core:data` | Open-Meteo adapters, Room cache and repository implementations |
| `:core:testing` | Shared test fakes and fixtures |
| `build-logic` | Gradle conventions and shared quality gates |

The domain contracts keep weather rules independent of Android and providers. The data layer
serves cached weather through those contracts, and the app selects the concrete adapters.
[Architecture details](docs/ARCHITECTURE.md)

## Privacy and attribution

Weather data by [Open-Meteo.com](https://open-meteo.com/) under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).
Open-Meteo place search uses [GeoNames](https://www.geonames.org/) data under the same license.
Skwirl uses Open-Meteo's free non-commercial tier for this showcase.

Location is requested when you choose **Use my location**. The app rounds the fix to 0.01°
before sending it to Open-Meteo for weather and time zone. The local forecast cache can retain
the rounded position until eviction. Settings can clear cached forecasts and recent searches
while keeping saved places. In configured Firebase builds, telemetry is off by default and requires opt-in.

## Evidence and known limitations

- Local post-integration `qualityCheck assembleDebug assembleRelease assembleMinifiedSmoke` exited 0 (W-023).
  The fresh-clone check is pending lead validation. Hosted CI has no recorded run because the project has no remote (B-6).
- API 37 emulator results are recorded. API 33 has not been run (B-7). Human TalkBack and Switch Access
  passes remain pending alongside the other device checks in [Accessibility](docs/ACCESSIBILITY.md).
- The mascot artwork is owner-supplied (V-001). The [screenshots](#screenshots) come from the running app on an API 37
  emulator; the checked-in Roborazzi goldens are test renders. Foldable, tablet and physical-device captures are pending.
- **Use my location** with *Approximate* times out on the stock emulator, which has no network location provider.
  Precise, denied, permanently denied and location-off paths behave as designed there. Devices with network location
  are expected to resolve approximate fixes; this is not yet verified on a physical device. A last-known-location
  fallback is a candidate follow-up.
- Performance evidence is in Q-001, pending integration with Q-002. Measurements recorded so far are emulator-only.
  See [Testing](docs/TESTING.md) for commands and [Progress](docs/PROGRESS.md) for the branch checkpoint.

## Quality gates

Needs the Android SDK (`ANDROID_HOME` or `local.properties`). The Gradle daemon runs on JDK 25 and compiles with a
JDK 17 toolchain.

```bash
./gradlew qualityCheck assembleDebug assembleRelease assembleMinifiedSmoke
```

| Gate | Command |
|---|---|
| Formatting (ktlint + Compose rules) | `./gradlew spotlessCheck` (fix with `./gradlew spotlessApply`) |
| One module's Lint, Detekt and unit tests | `./gradlew :core:domain:qualityCheck` (any module path) |
| Android Lint | `./gradlew :app:lintDebug :app:lintRelease` per Android module; `./gradlew :core:domain:lint` per JVM module |
| Detekt (syntax-only, [ADR-0005](docs/adr/0005-static-analysis-stack.md)) | `./gradlew detekt` |
| JVM unit tests | `./gradlew testDebugUnitTest :core:domain:test :core:testing:test` |
| Merged coverage (Kover) | `./gradlew :koverXmlReportCoverage :koverHtmlReportCoverage` |

Coverage reports (merged over `:app`, `:core:data`, `:core:designsystem`, `:core:domain`, `:feature:weather`):
`build/reports/kover/reportCoverage.xml` and `build/reports/kover/htmlCoverage/index.html`. They measure JVM unit tests
of the debug variant (Android) and `jvm` target (Kotlin modules) only; instrumented tests do not contribute.
`:core:testing` is excluded (test fakes). No classes are excluded, so compiler-generated code (e.g. Compose
`ComposableSingletons`, lambda classes, Dagger/Hilt factories) counts in the totals and can lower or shift percentages; read per-class results
for the code under test rather than the headline number.

Modules, dependency injection, debug diagnostics (StrictMode, LeakCanary) and build logic:
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

Run screenshot verification directly with `./gradlew :feature:weather:verifyRoborazziDebug`
(also part of `qualityCheck`). Benchmark and profile commands require the pending benchmark
module. [Testing commands and results](docs/TESTING.md)

Device checks and the installable review build run separately:

```bash
./gradlew :app:connectedDebugAndroidTest :feature:weather:connectedDebugAndroidTest
./gradlew :app:assembleReview
```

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
