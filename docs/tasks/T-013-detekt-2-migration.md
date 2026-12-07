# T-013 — Adopt Detekt 2.x when stable
P2 · backlog · build
SPEC: §4.1 bullet 1   Depends on: T-005, a stable Detekt 2.x release   ADRs: 0005

## Goal
Type-aware Detekt analysis on the real toolchain, without the T-005 workarounds.

## Scope
In: move from `io.gitlab.arturbosch.detekt` 1.23.8 to the stable `dev.detekt` 2.x plugin; enable type resolution / variant
tasks; compose rules matching Detekt 2 (0.6.x line); drop the `jdkHome` override; remove Gradle 10/11 deprecation warnings;
update ADR-0005 + DEPENDENCY_AUDIT. Must happen before any Gradle 10 upgrade.
Out: Detekt 2.x alpha (needs an owner decision).

## Acceptance
- [ ] Type-resolved Detekt task runs on all Kotlin modules and is part of `qualityCheck`; no baseline.
- [ ] No Gradle deprecation warnings from Detekt.

## Validation
`./gradlew qualityCheck --warning-mode all`

## Commit
`build: migrate to Detekt 2`
