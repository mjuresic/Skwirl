# Q-001 — Benchmark module, Baseline and Startup Profiles
P0* · M6 · perf (*cross-tier showcase deliverable)
SPEC: §10.2 para 1, §10.1 "Performance", §3 bullet 7   Depends on: W-015 (can start after P0 gate)   ADRs: —

## Goal
`:benchmark` module generating Baseline + Startup Profiles from CUJs; profiles packaged in release.

## Scope
In: baselineprofile plugin 1.5.0, `BaselineProfileRule` journeys (cold launch → weather content, city selection, forecast scroll,
journey/departure if implemented), profileinstaller, verify packaging in release APK, document command/device.
Out: measurements (Q-002).

## Acceptance
- [ ] Generated profile committed (intentionally versioned) with generation evidence; Firebase disabled during generation.

## Tests
Generation run on emulator API 33+ (record device).

## Validation
```bash
./gradlew :app:generateReleaseBaselineProfile   # verify actual task name
```

## Commit
`perf: add startup baseline profiles`
