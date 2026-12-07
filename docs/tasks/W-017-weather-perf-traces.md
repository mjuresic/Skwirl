# W-017 — Performance traces for weather flows + privacy audit
P0 · M1 · observability
SPEC: §9.1 "Performance Monitoring", "Privacy is a hard gate"   Depends on: T-009, W-009, W-011   ADRs: 0006

## Goal
`weather_dashboard_load` and `city_search_response` custom traces with defined start/end and low-cardinality attributes.

## Scope
In: traces through the `Diagnostics` boundary; cancellation/error handling (stop trace with outcome attribute); `reportFullyDrawn()`
when dashboard content first shows; audit monitored endpoints (Open-Meteo URLs contain coordinates in query) and document
network instrumentation decision.
Out: live verification (Q-005).

## Acceptance
- [ ] No coordinates/queries in names/attributes (unit test on attribute builder).
- [ ] No-op build unaffected.

## Tests
Unit tests with fake Diagnostics asserting start/stop and attributes.

## Validation
```bash
./gradlew qualityCheck assembleDebug assembleRelease
```

## Commit
`feat(observability): instrument weather and search operations`
