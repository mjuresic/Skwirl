# T-010 — R8 release configuration and installable review variant
P0 · M0 · build
SPEC: §4.1 bullet 5, §9 (R8/keep rules, cleartext)   Depends on: T-008   ADRs: —

## Goal
Minified, resource-shrunk release that runs; a locally installable review build without production signing secrets.

## Scope
In: release `isMinifyEnabled`/`isShrinkResources` (AGP 9 `optimization` DSL), keep rules in `src/main/keepRules`, network
security config forbidding cleartext, `review` build type (initWith release, debug signing, `.review` suffix optional),
mapping file location documented.
Out: Baseline profiles (Q-001), Mapbox keep rules (J-010).

## Acceptance
- [ ] `assembleRelease` and `assembleReview` succeed; review APK installs and launches on emulator (record evidence or "not run").
- [ ] `mapping.txt` produced; no signing secrets in Git.

## Tests
Smoke: launch review build (manual or instrumented `ActivityScenario` against review if feasible).

## Validation
```bash
./gradlew qualityCheck assembleRelease assembleReview && find app/build/outputs/mapping -name mapping.txt
```

## Commit
`perf: enable R8 release optimization and add review variant`
