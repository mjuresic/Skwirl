# G-004 — TripGuardService foreground location service
P1 · M4 · platform
SPEC: §7 paras 1–2, §5.2 (permissions), §10 T2   Depends on: G-002, G-003, W-013   ADRs: —

## Goal
User-started foreground service (type location) wrapping the injected engine; releases everything on stop/arrival.

## Scope
In: manifest permissions per SPEC §7 (no background location), start only from visible UI action, FGS start restrictions handled,
adaptive location request cadence, forecast refresh bounded separately, stop action, task-dismissal behaviour documented,
battery/permission loss handling, LeakCanary check.
Out: replay adapters (G-005).

## Acceptance
- [ ] Service never starts without user action; stop releases location (verified in test).
- [ ] API 34+ FGS type behaviour checked on API 37 emulator; API 33 run or "not run".

## Tests
Service tests with fake engine/location (Robolectric or instrumented).

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(trip): add foreground trip guard service`
