# W-010 — City search state holder (debounce, cancellation)
P0 · M1 · ui logic
SPEC: §5.2, §10 W1   Depends on: W-003, W-007   ADRs: —

## Goal
Search logic that never shows stale results and never auto-picks an ambiguous city.

## Scope
In: query flow with ~300 ms debounce, min length (2), `mapLatest`/`flatMapLatest` cancellation, states (idle/recent/loading/
results/empty/error/offline), retry, selection event; query kept in `SavedStateHandle`.
Out: UI.

## Acceptance
- [ ] Obsolete request cancelled and its late response ignored (virtual time test).
- [ ] No result is selected without explicit user action.

## Tests
Turbine + `TestScope` virtual time: debounce, cancellation, min length, empty, error, retry, Unicode query.

## Validation
```bash
./gradlew :feature:weather:testDebugUnitTest qualityCheck
```

## Commit
`feat(search): add cancellable city search state holder`
