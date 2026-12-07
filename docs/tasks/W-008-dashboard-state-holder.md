# W-008 — Weather dashboard state holder
P0 · M1 · ui logic
SPEC: §4 para 2 (UI state), §5.3, §10.1 "State holders"   Depends on: W-005, W-007   ADRs: —

## Goal
ViewModel exposing durable immutable dashboard state for the selected place.

## Scope
In (`:feature:weather`): `WeatherUiState` (loading/content/empty/error/refreshing/stale), derived presentation models (hero,
next 24h from now, 7 local days, details) computed off main; refresh action; selected place restored from `SavedStateHandle`/
last chosen place; transient messages via lifecycle-safe channel.
Out: composables.

## Acceptance
- [ ] Next-24h starts at current hour in **location** zone; 7 local dates correct across DST.
- [ ] Refresh failure keeps content and flags error.

## Tests
Fake repository + test clock + `runTest`/Turbine: all states, refresh failure, restoration.

## Validation
```bash
./gradlew :feature:weather:testDebugUnitTest qualityCheck
```

## Commit
`feat(weather): add dashboard state holder`
