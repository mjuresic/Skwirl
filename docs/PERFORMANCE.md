# Performance validation

## Build and device

The `:benchmark` module runs UI Automator in a separate process. AndroidX creates
`nonMinifiedRelease` for profile capture and `benchmarkRelease` for timing. The timing target is
non-debuggable, profileable, optimized with R8 and signed with the local debug key. Both targets use
`com.mobile.skwirl.benchmark`; they can coexist with the shipping app. The two benchmark targets share
the same package and data, so run generation and timing sequentially.

Use one connected API 33+ device with a compact portrait display and English UI. Disable Wi-Fi and
mobile data on the test device before running either Gradle command:

```sh
adb shell svc wifi disable
adb shell svc data disable
```

Fixture setup reports an error if the app still sees a validated internet connection. Prefer a
physical device for timing, with a consistent refresh rate, low background activity and time to cool
between runs. Emulator numbers are development evidence only. AndroidX may skip or reject timing
runs on an emulator. Record that outcome and keep physical-device results pending.

Before the first run, start with a clean install of the benchmark package on the test device. Run
with `-Pskwirl.disableFirebase=true` to select the no-op diagnostics graph even in a checkout with
Firebase configuration. The harness launches `MainActivity` with the benchmark-only
`skwirl.benchmark.seedFixtures` intent extra before collecting profiles or taking measurements.
Setup seeds Room using recorded Open-Meteo fixtures and rolls their timestamps forward to cover the
local date. UI Automator waits for the `Benchmark fixtures ready` button or a setup error. On success
it clicks the button to close setup, then force-stops the app before the first normal launch.
The app starts on Zagreb. Both fixture cities are saved, so the place selector can switch to Split
from the saved-places sheet and return to the cached dashboard. The search screen is outside the
profile journey. Offline query entry and fallback behavior remain unverified by these runs.
Run the benchmark target with English as its effective app language. The UI Automator selectors
match English screen text and content descriptions.

## Generate and verify profiles

```sh
./gradlew :app:generateBaselineProfile -Pskwirl.disableFirebase=true
./gradlew :app:assembleRelease -Pskwirl.disableFirebase=true
```

The release-specific generator is `:app:generateReleaseBaselineProfile`. Generation uses
`BaselineProfileGenerator` on `nonMinifiedRelease`. The startup test alone opts into the Startup
Profile. The other test exercises forecast scroll, saved-place selection and Settings.
Review and commit the generated Baseline and Startup Profile text files in
`app/src/release/generated/baselineProfiles/`. Record the generator's device and output. Automatic
generation is disabled for release builds. The release build uses the Startup Profile for DEX layout
and packages the compiled Baseline Profile for ART.

Use the packaging script in the [Q-001 task notes](tasks/Q-001-baseline-profiles-benchmark-module.md).
Library dependencies already contribute profile rules, so an APK may contain the binary profile
before Skwirl's own rules have been generated. Verify the generated source files as well.

## Run and compare

```sh
./gradlew :benchmark:connectedBenchmarkAndroidTest -Pskwirl.disableFirebase=true
```

For emulator-only development runs, add
`-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`.
Use the command above without the suppression on a physical device.

This task runs `:benchmark:connectedBenchmarkReleaseAndroidTest`. Run it after profile generation.
Each case runs ten measured iterations. `CompilationMode.None()` resets ART compilation and
`CompilationMode.Partial(BaselineProfileMode.Require)` requires the packaged profile for ART.
Both modes use the same APK, including its Startup Profile DEX layout. The comparison measures ART
compilation effects with that layout held constant.

- `StartupBenchmark` measures cold, warm and hot startup using `StartupTimingMetric`. Report TTID
  and record TTFD where the app's first meaningful dashboard draw appears in the trace (W-017).
  A hot launch can reuse the already-drawn activity and omit TTFD.
- `DashboardScrollBenchmark` measures one forecast swipe and settling with `FrameTimingMetric`.
  Iteration setup resolves the scroll target.
- `PlaceSwitchBenchmark` measures selecting a saved city and returning to its forecast with
  `FrameTimingMetric`. Iteration setup opens the saved-places sheet and resolves the destination row.

Collect the AndroidX Benchmark JSON and Perfetto traces from the test's additional outputs under
`benchmark/build/outputs/`. Use the JSON metric names and units. For startup report the median
and sample count. For frame timing report the available frame duration and frame overrun percentiles
with their sample counts. Record the device model, OS/API level, build SHA and variant, compilation
mode, iteration count and any environmental or metric limitations with each result.

## Emulator development evidence

The numbers below come from the 2026-12-09 checkpoint at `b67c017`, before the journey rename and
timing changes. It used the Pixel_7_Pro AVD (`sdk_gphone16k_arm64`, Android 17 / API 37), the
`benchmarkRelease` target, offline fixtures and Firebase disabled.
The run requested 10 iterations per case. The hot startup metric yielded fewer TTID samples.
Metrics below come from `.agents/state/runs/Q-001/benchmarkData-emulator-20261209.json` in the
lead checkout.

| Startup mode | None TTID median (min–max), ms | Partial (Require) TTID median (min–max), ms |
| --- | ---: | ---: |
| Cold | 950.1 (869.6–1060.5), n=10 | 913.2 (813.0–1196.7), n=10 |
| Warm | 623.0 (424.3–1006.0), n=10 | 937.0 (460.3–1137.1), n=10 |
| Hot | 383.1 (286.7–571.4), n=6 | 390.0 (367.1–471.9), n=3 |

| Benchmark | Metric | None P50 / P90, ms | Partial (Require) P50 / P90, ms |
| --- | --- | ---: | ---: |
| Search (saved-place switch) | Frame CPU duration | 111.5 / 195.9 | 110.9 / 182.1 |
| DashboardScroll | Frame CPU duration | 67.5 / 104.8 | pending re-run |

TTFD is **pending re-run** with the W-017 fully drawn signal. The checkpoint's with-profile
DashboardScroll timed out on the hourly heading after the swipe.

The emulator timings are development evidence only. Warm startup varied widely across iterations.
These results support no performance improvement claim. Physical-device runs are pending.

The same AVD generated `baseline-prof.txt` (27,556 lines) and `startup-prof.txt` (22,762 lines)
under `app/src/release/generated/baselineProfiles/` with Firebase disabled. The release APK
contained `assets/dexopt/baseline.prof` (10,497 B) and `assets/dexopt/baseline.profm` (646 B).
Generation and APK packaging were verified at the checkpoint. Regenerate both profiles with the updated journeys and
verify release APK packaging again before closing Q-001.

## V-001 startup A/B (official mascot, sky scenes)

On 2026-12-10, `StartupBenchmark` ran back to back for `2603a99` (before V-001) and `05fdeff` (V-001). Both runs used
the same Pixel_7_Pro AVD (`sdk_gphone16k_arm64`, API 37), `benchmarkRelease`, offline fixtures, Wi-Fi and mobile data
off and Firebase disabled. Each case had 10 iterations. The data is in `.agents/state/runs/V-001/benchmarkData-*.json`
in the lead checkout. Both builds use the pre-V-001 Baseline Profile.

| Case | TTID median ms, before → after | TTFD median ms, before → after |
| --- | ---: | ---: |
| Cold, None | 1023.5 → 1162.3 | 1968.6 → 2174.1 |
| Cold, Partial (Require) | 1150.9 → 1132.4 | 2076.5 → 1996.0 |
| Warm, None | 643.5 → 721.3 | 1512.3 → 1542.6 |
| Warm, Partial (Require) | 865.4 → 704.8 | 1541.8 → 1499.2 |
| Hot, None | 477.9 (n=9) → 397.7 (n=5) | — |
| Hot, Partial (Require) | 652.0 (n=2) → 581.5 (n=8) | — |

The per-case min–max ranges overlap and the differences change sign between compilation modes. The emulator shows no
measurable startup change from V-001; this is not a claim of either a regression or an improvement. The splash has no
keep-on-screen condition. Mascot WebPs total 372 KB and launcher and splash WebPs 380 KB. Profiles were not regenerated for the new composables. Physical-device runs are pending.

V-002 adds a splash exit animation: a 220 ms icon hop under a 260 ms fade that starts after 140 ms, so it ends about
400 ms after the platform hands over. It starts only when the first app frame is ready. There is still no
keep-on-screen condition and no delay, so the app can be used as soon as before, while the fading splash is drawn on
top for about 400 ms. It is skipped when animations are off. TTID/TTFD were not re-measured for V-002
(not_run: deadline; the macrobenchmark above is the V-001 baseline). The splash WebPs (day and night) total 416 KB.
The welcome meadow is drawn in code and adds no bitmaps.

## Offline departure evaluation

J-011's report-only Gradle test measured **0.328 ms p95** on OpenJDK 17.0.20.1+1,
macOS 27.2.1 arm64, for one offline evaluation of a 100-checkpoint route. The test
used 196 warmups, 490 measured evaluations and the nearest-rank 95th percentile.
The fixture uses synthetic cached forecast lookups. Production hourly sampling,
Android and slider interaction latency still require separate measurement.
