# T-007 — Module skeleton and convention plugins
P0 · M0 · build/architecture
SPEC: §4 (intro + module block + paragraph after)   Depends on: T-006   ADRs: 0002

## Goal
Create the initial module graph with compiler-enforced layering and shared build logic.

## Scope
In: `build-logic` included build with convention plugins (android-library, jvm-library, compose, hilt placeholder);
modules `:core:domain` (JVM), `:core:data`, `:core:designsystem`, `:core:testing`, `:feature:weather` (empty but buildable);
move template theme into `:core:designsystem`; Kover/lint/spotless/detekt apply to all modules; `docs/ARCHITECTURE.md`
with the dependency graph.
Out: Hilt wiring (T-008), feature code.

## Acceptance
- [ ] `:core:domain` has no Android/Compose/Retrofit/Room dependencies (verify via `dependencies`).
- [ ] `qualityCheck` covers all modules; app still launches the template screen.
- [ ] ADR-0002 Accepted (with any deviations).

## Tests
One trivial JVM test in `:core:domain` to prove the module is wired into `qualityCheck` and Kover.

## Validation
```bash
./gradlew projects && ./gradlew :core:domain:dependencies --configuration runtimeClasspath | grep -iE 'android|compose' && echo VIOLATION || echo ok
./gradlew qualityCheck assembleDebug
```

## Commit
`build: add convention plugins and initial module structure`

## Inputs from T-006 (2026-12-07)
- Wire every new module's gates into root `qualityCheck`: Android modules `lintDebug` + `lintRelease`, `detekt` (same
  syntax-only setup incl. the `jdkHome` override, ADR-0005), unit tests (`testDebugUnitTest`; pure Kotlin `:<module>:test`).
- Merge coverage at the root: apply Kover to the root, `kover(project(...))` per module, one custom variant (`coverage`:
  `add("debug")` for Android, `add("jvm")` for Kotlin), reports `koverXmlReportCoverage`/`koverHtmlReportCoverage`; verify the
  merged XML contains classes from an Android module and `:core:domain`. Update README report paths.
