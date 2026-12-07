# W-005 — Offline-first WeatherRepository
P0 · M1 · data
SPEC: §4 para 2, §5.3 para 2, §10 W3   Depends on: W-004   ADRs: data caching

## Goal
Repository exposing cached forecast immediately, refreshing per policy, keeping last good data on failure.

## Scope
In: `WeatherRepository` impl: `observe(place)` emits cached (with age/stale flags) then refresh result; explicit `refresh()`;
transient failure keeps data and surfaces typed error; 429 respects Retry-After; dispatcher injection; Hilt bindings.
Out: UI.

## Acceptance
- [ ] Offline with cache → content + stale flag + error, never blank. Offline without cache → typed error.
- [ ] Concurrent refreshes for same place deduplicated.

## Tests
Fake API + in-memory DB + test clock; Turbine on flows: fresh, stale, expired, offline, 429, cancellation.

## Validation
```bash
./gradlew :core:data:testDebugUnitTest qualityCheck
```

## Commit
`feat(weather): implement cached forecast repository`
