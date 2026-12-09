# Q-002 — Macrobenchmarks and performance report
P0* · M6 · perf
SPEC: §10.2 para 2, §10 P1, §10.3 bullet 4   Depends on: Q-001   ADRs: —

## Goal
Measured startup/scroll/slider metrics with and without profiles in `docs/PERFORMANCE.md`.

## Scope
In: `MacrobenchmarkRule` startup (TTID/TTFD), frame timing for forecast scroll and departure slider; compilation modes;
Perfetto traces where useful; record model, OS, build, mode, iterations, median/percentiles, limitations (emulator ≠ device).
Out: invented numbers.

## Acceptance
- [ ] Every number backed by a benchmark JSON artifact path; pending if no hardware.

## Tests
The [emulator checkpoint](../PERFORMANCE.md#emulator-development-evidence) records TTID and frame
CPU duration. TTFD and DashboardScroll with a required Baseline Profile are pending re-run.
The checkpoint's saved-place switch preceded the rename to `PlaceSwitchBenchmark` and the move
of sheet opening into iteration setup. Physical-device measurements are pending.

## Validation
```bash
./gradlew :benchmark:connectedBenchmarkAndroidTest -Pskwirl.disableFirebase=true

# Emulator-only development evidence.
./gradlew :benchmark:connectedBenchmarkAndroidTest -Pskwirl.disableFirebase=true \
  -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR
```

The task invokes `:benchmark:connectedBenchmarkReleaseAndroidTest`. See [the performance runbook](../PERFORMANCE.md) for
fixture setup, device requirements and result recording.

## Commit
`perf: benchmark critical journeys`
