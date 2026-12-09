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
The checkpoint generated both profiles with Firebase disabled on the Pixel_7_Pro AVD
(`sdk_gphone16k_arm64`, API 37). The release APK contained both compiled profile assets.
See [performance evidence](../PERFORMANCE.md#emulator-development-evidence) for sizes and line counts.
Regenerate both profiles and verify release packaging with the updated journeys before
closing Q-001. City selection exercises the saved-places sheet. The search screen and its offline behavior remain unverified here.

## Validation
```bash
./gradlew :app:generateBaselineProfile -Pskwirl.disableFirebase=true
./gradlew :app:assembleRelease -Pskwirl.disableFirebase=true

# Run from the repository root after generation.
set -eu
profiles=app/src/release/generated/baselineProfiles
for kind in baseline startup; do
  find "$profiles" -type f -name "*$kind-prof.txt" -size +0c | grep -q .
done
set -- app/build/outputs/apk/release/*.apk
test "$#" -eq 1
for asset in assets/dexopt/baseline.prof assets/dexopt/baseline.profm; do
  unzip -Z1 "$1" | grep -Fx "$asset"
done
```

## Commit
`perf: add startup baseline profiles`
