# Testing

Most behaviour is tested on the JVM: domain rules and algorithms in plain Kotlin, repositories against recorded provider
responses, ViewModels with an injected clock and dispatchers, and Compose UI on Robolectric. Roborazzi guards the
visuals. A small set of instrumented tests covers what needs a real device: system dialogs, process restoration, the Hilt
graph and the Accessibility Test Framework (ATF). People check assistive technologies and performance separately.

## Commands

Use the SDK and JDK setup in the [README](../README.md#build-and-run).

```bash
./gradlew qualityCheck                                   # Spotless, Lint, Detekt, JVM + Robolectric tests, Kover
./gradlew :feature:journey:testDebugUnitTest --tests '*Smart*'   # one module, filtered
./gradlew :feature:weather:compareRoborazziDebug         # local visual diff (Mac diffs include edge noise)
./gradlew :app:connectedDebugAndroidTest :feature:weather:connectedDebugAndroidTest \
          :feature:journey:connectedDebugAndroidTest :core:designsystem:connectedDebugAndroidTest
```

Add `-Pskwirl.disableFirebase=true` when a local Firebase config exists. With more than one device attached, choose one
with `ANDROID_SERIAL`.

### Screenshot goldens

Goldens are rendered on Linux x64 by CI ([ADR-0004](adr/0004-screenshot-testing-roborazzi.md)), because macOS arm64
antialiases curved edges differently; there is no tolerance. On CI, `qualityCheck` verifies them; locally it does not,
unless you pass `-Pskwirl.verifyScreenshots=true`.

To update them after an intentional visual change, push the commit to a branch named `screenshots/<topic>`. CI then
records instead of verifying and uploads the images in the `quality-reports` artifact under
`<module>/build/outputs/roborazzi/recorded/`. Review them, copy them into `<module>/src/test/screenshots/`, commit,
and push the normal branch so CI verifies them.

## What is covered

| Layer | Where | What |
|---|---|---|
| Domain | `:core:domain` (JVM) | Weather model and freshness, DST handling, route geometry index, checkpoint sampling, hazard rules and zones, departure ranking and recommendation |
| Data | `:core:data` (JVM + Robolectric) | Open-Meteo, OSRM, Mapbox and Valhalla parsers on recorded responses, typed errors and `Retry-After`, Room cache, migrations and retention, saved places and trips, search ranking, location |
| UI state and Compose | `:feature:*`, `:core:designsystem` (Robolectric) | ViewModels, process-death restoration, semantics and focus order, 200 % text layouts, reduced motion |
| Screenshots | `:feature:weather` (96), `:feature:journey` (3) | Light and dark, compact and expanded width, 200 % text, Croatian |
| Instrumented | `:app`, `:feature:*`, `:core:designsystem` | Search → forecast, offline relaunch → reconnect, location denial → settings, plan a trip and change the departure, place restoration, settings, navigation accessibility, ATF checks |
| Release | `minifiedSmoke` build type | The R8-minified Hilt graph, Retrofit, serialization and Room on recorded responses ([Build](BUILD.md#minified-smoke-check)) |
| Performance | `:benchmark` | Startup, dashboard scroll and place switch; Baseline and Startup Profile generation ([Performance](PERFORMANCE.md)) |

## Recorded results

| Check | Result |
|---|---|
| `qualityCheck :benchmark:assemble :app:assembleDebugAndroidTest`, 2026-12-11 | exit 0: 900 tests, 5 skipped, 0 failures |
| Hosted CI, Linux | green on `main`; every push and pull request runs the gate, the release builds and screenshot verification |
| Connected tests, API 37 emulator, 2026-12-11 | 59 tests, all pass: `:app` 14, `:feature:weather` 31, `:feature:journey` 10, `:core:designsystem` 4. One ATF text-contrast result in the place picker failed once and passed on three reruns; treat it as flaky |
| Connected tests, final run, 2026-12-11 | `:feature:weather` 31, `:feature:journey` 10, `:core:designsystem` 4 pass; `:app` 13 of 14. The language test in `SettingsFlowTest` failed with "No compose hierarchies found" while the activity was being recreated for the new locale; its wait now treats that as "not yet". After the fix the class passed 7 of 8 runs; one run under Gradle hung after the recreation and was stopped, cause not found. Treat that test as flaky |
| Minified smoke, API 37 emulator, 2026-12-11 | `smoke=PASS`, and again in the final run |
| 200 % text pass, API 37 emulator, 2026-12-11 | Findings fixed and re-checked on device ([Accessibility](ACCESSIBILITY.md)) |
| API 33 (minSdk) | not run: no API 33 image or physical device was available |
| TalkBack, Switch Access, Voice Access by a person | not run ([Accessibility §6](ACCESSIBILITY.md#6-untested-assistive-technology)) |
| Physical-device benchmarks | not run; emulator numbers only ([Performance](PERFORMANCE.md)) |
