# J-007 — RouteRepository and journey planning orchestration
P1 · M2 · data
SPEC: §4 para 2, §6.1 para 2 (caching per terms)   Depends on: J-005, J-006, J-004   ADRs: routing provider

## Goal
One call plans a journey: route + checkpoints + prefetched forecast horizon + evaluation for current departure.

## Scope
In: `RouteRepository`, plan use-case (only if it removes duplication), saved journey inputs (not geometry unless terms allow),
Krk → Zagreb preset, typed errors, Hilt wiring.
Out: UI.

## Acceptance
- [ ] After planning, departure re-evaluation requires zero network (asserted in test with request counter).

## Tests
Repository tests with fakes/MockWebServer.

## Validation
```bash
./gradlew qualityCheck
```

## Commit
`feat(journey): integrate route planning and cumulative ETA engine`
