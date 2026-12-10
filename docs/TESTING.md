# Testing

Start with fast JVM tests for domain rules, repository behavior and UI state. Use Robolectric for Android behavior
on the JVM and Roborazzi for visual regressions. Use connected Compose tests and the Accessibility Test Framework (ATF)
for rendered interactions and automated accessibility checks. Keep a small set of deterministic device journeys for
cross-screen behavior and system dialogs. Run human assistive-technology checks and performance measurements separately.

## Commands

Use the SDK and JDK setup in the [README](../README.md).

```bash
./gradlew qualityCheck assembleDebug assembleRelease assembleMinifiedSmoke
./gradlew testDebugUnitTest :core:domain:test :core:testing:test
./gradlew :feature:weather:compareRoborazziDebug   # local: see visual changes (diffs on a Mac include edge noise)
./gradlew :app:connectedDebugAndroidTest :feature:weather:connectedDebugAndroidTest
```

`qualityCheck` includes Spotless, Android Lint, Detekt, JVM tests and Kover reports. Screenshot goldens are rendered
on Linux x64 by CI (ADR-0004, 2026-12-10 addendum), because macOS arm64 antialiases curved edges differently. On CI,
`qualityCheck` also verifies them; locally it does not, unless you pass `-Pskwirl.verifyScreenshots=true`.

To update goldens after an intentional visual change, push the commit to a branch named `screenshots/<topic>`. CI then
records instead of verifying and uploads the images under `feature/weather/build/outputs/roborazzi/recorded/` in the
`quality-reports` artifact. Review them, copy them into `feature/weather/src/test/screenshots/`, commit, and push the
normal branch so CI verifies them.

For connected tests, select one available device or emulator and run on API 33 and the latest stable API.
Follow the [manual accessibility matrix](ACCESSIBILITY.md#6-untested-assistive-technology) for device settings and assistive
technologies. The [minified smoke instructions](../README.md#build-variants) cover fixture replay and the separate live HTTPS path.

## Recorded results

Results are snapshots from the named [PROGRESS task rows](PROGRESS.md#task-status). Counts from different runs
describe their own scope and should be read independently.

| Layer | Coverage and entry point | Latest recorded evidence |
|---|---|---|
| JVM unit and integration | Kotlin domain, repository fixtures, ViewModels, diagnostics, consent | W-023 post-integration `qualityCheck assembleDebug assembleRelease assembleMinifiedSmoke` exit 0. T-011 writer's local gate exit 0 (637 tests). |
| Robolectric | Android behavior and Compose rendering on the JVM through `testDebugUnitTest` | W-019 records Robolectric 200 % font/dark goldens and a post-integration gate exit 0. |
| Roborazzi | Dashboard, search, saved-places, location and settings states, covering theme, width and large text | W-016: 48 deterministic goldens, verify ×2 + --rerun-tasks pass, byte-identical re-record, swapped golden fails the gate. W-018: 12 settings goldens, gate exit 0 incl. verifyRoborazziDebug. W-023 recorded 8 goldens and the post-integration gate exited 0. These counts describe the individual changes. |
| ATF | Connected Weather accessibility checks | W-019 API 37 feature 29/29 (ATF checks). |
| Connected app and feature | Instrumented Compose tests, state restoration and system interactions | W-019 API 37 feature 29/29, app 11/13. A held UiAutomation session blocked `locationPermissionDenied` (B-11). API 33 not run (B-7). |
| Critical user journeys (CUJs) | `WeatherJourneysTest`: city search through forecast sections, seeded offline relaunch through reconnect, real permission denial through Open settings | W-015: 3 deterministic instrumented CUJs, API 37 emulator app 12/12, feature 29/29. The later W-019 run recorded app 11/13 as above. |
| Release smoke and provider integration | Debug-signed minified smoke instrumentation and separate live request | T-010 API 37 review install + launch 0 FATAL, smoke PASS (+ live HTTPS), negative control crashed after removing Retrofit rules. W-009 records live Open-Meteo data on API 37. |
| Human device checks | TalkBack, Switch Access, Voice Access, Accessibility Scanner and physical keyboard | Not run (W-019, B-11). API 33 setup is also pending (B-7). |
| Profiles and macrobenchmarks | Baseline/Startup Profiles, startup TTID/TTFD and weather scroll frame timing | PROGRESS records profiles generated and packaged, and emulator benchmarks run on the Q-001/Q-002 work branch. Performance evidence is in Q-001, pending integration. Physical-device measurement is pending (B-7). |
| Hosted CI | Credential-free quality gate and report upload in [CI](../.github/workflows/ci.yml) | Not run, no remote (T-011, B-6). Local gate evidence appears above. |
| Fresh-clone verification | Build the credential-free project from a separate clone | Pending lead validation (W-020). |

## Profiles and benchmarks

Run these on the Q-001/Q-002 checkout containing the benchmark module. The current Weather checkout
does not include these tasks. The commands come from the [profile brief](tasks/Q-001-baseline-profiles-benchmark-module.md)
and the [macrobenchmark brief](tasks/Q-002-macrobenchmarks.md).

```bash
./gradlew :app:generateReleaseBaselineProfile
./gradlew :benchmark:connectedBenchmarkAndroidTest
```

Generate profiles on an API 33+ test target with Firebase disabled. Record target device and OS, build,
compilation mode, iterations, metrics and the benchmark JSON artifact when publishing results. The
Q-001/Q-002 checkpoint in [PROGRESS](PROGRESS.md#next-eligible-tasks-dependencies-done) is the evidence
available here while the performance report awaits integration.
