# G-007 — Trip CUJ, service tests and P1 gate
P1 · M4 · test/gate
SPEC: §10.1 CUJ 5, §10 T1/T2, §9.1 (trip_monitor_initialization)   Depends on: G-005, G-006, J-014   ADRs: —

## Goal
`ReplayTripAndReceiveAlert` CUJ, trace, and P1 gate review.

## Scope
In: UI Automator notification inspection (if permitted), stop releases resources, `trip_monitor_initialization` trace,
docs update (README feature matrix, TESTING, ACCESSIBILITY journey audit, IMPLEMENTATION_STATUS).
Out: P2 work.

## Acceptance
- [ ] P1 rows of SPEC §1.1 each marked with evidence or open.

## Tests
CUJ.

## Validation
```bash
./gradlew qualityCheck connectedDebugAndroidTest
```

## Commit
`test(trip): cover replay alert journey` · `docs: record P1 status`
