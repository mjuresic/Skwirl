# W-016 — Screenshot regression tests (Roborazzi)
P0 · M1 · test
SPEC: §10 para after table, §10.1 "Visual regression"   Depends on: W-009, W-011   ADRs: 0004

## Goal
Deterministic screenshots for dashboard and search states.

## Scope
In: Roborazzi + Robolectric setup in a convention plugin; screenshots for dashboard content/loading/error/stale, search
results/empty, light/dark, compact/expanded, font scale 2.0; pinned locale/zone/clock/fonts; animations disabled; golden
images committed; `verifyRoborazziDebug` added to `qualityCheck`.
Out: map screenshots.

## Acceptance
- [ ] `verifyRoborazzi*` passes twice in a row locally (determinism).
- [ ] ADR-0004 Accepted.

## Tests
Screenshot tests.

## Validation
```bash
./gradlew recordRoborazziDebug && ./gradlew verifyRoborazziDebug qualityCheck
```

## Commit
`test(ui): add screenshot regression tests`
