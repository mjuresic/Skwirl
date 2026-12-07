# J-012 — Departure slider with accessible alternatives
P1 · M3 · ui
SPEC: §6.3 para 1, §2.5 "Departure slider", §10 J2   Depends on: J-011, J-009   ADRs: —

## Goal
Slider + earlier/later buttons + time picker updating timeline/map without network or camera reset.

## Scope
In: slider with range/state semantics, custom accessibility actions, discrete earlier/later buttons, time picker, display of actual
departure/arrival date+local time ("tomorrow"), latest-only recomputation off main, polite announcement of final selection +
concise risk summary (not per tick), refresh re-anchors.
Out: Smart Departure ranking (J-013).

## Acceptance
- [ ] Zero network calls during drag (request-counting test).
- [ ] Operable without dragging.

## Tests
State holder tests; Compose UI tests incl. accessibility actions.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(journey): add accessible departure time controls`
