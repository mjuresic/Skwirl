# J-014 — Journey CUJ, screenshots and traces
P1 · M3 · test/observability
SPEC: §10.1 CUJ 4 and 6, §9.1 traces list, §10 J4   Depends on: J-013, J-010, W-016   ADRs: 0004, 0006

## Goal
`PlanJourneyAndChangeDeparture` CUJ, journey screenshot tests and `route_plan_load`, `route_weather_evaluation`, `map_ready` traces.

## Scope
In: fixture route adapter clearly identified; verify zero extra forecast requests during drag; screenshots of timeline/departure
sheet (map disabled); traces with sanitized attributes.
Out: Mapbox live smoke (manual, record separately).

## Acceptance
- [ ] CUJ green on emulator (record device) or "not run" with reason.

## Tests
CUJ + screenshots.

## Validation
```bash
./gradlew qualityCheck verifyRoborazziDebug connectedDebugAndroidTest
```

## Commit
`test(ui): cover journey planning journey` · `feat(observability): instrument journey operations`
