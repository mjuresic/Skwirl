# W-001 — Weather domain model, WMO codes and time handling
P0 · M1 · domain
SPEC: §4 para "WeatherRepository…", §5.1 paras 2–3, §3 bullet "java.time"   Depends on: T-007   ADRs: new ADR "time handling"

## Goal
Pure Kotlin, immutable weather/place models and typed errors that every later layer uses.

## Scope
In (`:core:domain`): `Coordinates` (validated lat/lon), `Place` (name, region, country, zone, coords), `CurrentConditions`,
`HourlyForecast`, `DailyForecast` (local `LocalDate`), `Forecast` with retrieval/expiry `Instant`s and coverage; nullable values
modelled explicitly (never 0 for missing); `WeatherCondition` mapped from WMO codes incl. `Unknown(code)`; units as typed values;
`WeatherError` sealed type; `WeatherRepository`, `PlaceSearchRepository` contracts returning `Flow`/results; ADR on time handling
(UTC instants, location zone for display, DST, local calendar days).
Out: networking, storage.

## Acceptance
- [ ] No Android/third-party imports in domain (except kotlinx-coroutines-core).
- [ ] WMO mapping covers all documented codes + unknown fallback; tests for every branch.
- [ ] Daily grouping by location-local date handles DST (e.g. Europe/Zagreb 2026-03-29, 2026-10-25) and differing zones.

## Tests
JVM unit tests: WMO mapping, coordinate validation, next-24h slicing from an injected `Clock`, DST days (23h/25h).

## Validation
```bash
./gradlew :core:domain:test qualityCheck
```

## Commit
`feat(weather): add forecast domain model and time handling`
