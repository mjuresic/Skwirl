# W-002 — Open-Meteo forecast client and mapping
P0 · M1 · data
SPEC: §5.1 (all), §9 (TLS, logging, 429)   Depends on: W-001   ADRs: new ADR "weather provider choice"

## Goal
Typed, resilient Open-Meteo forecast client that maps to domain models without inventing data.

## Scope
In (`:core:data`): verify actual schema/units/limits/terms at https://open-meteo.com/en/docs and /en/terms (record date);
Retrofit 3 + OkHttp 5 + kotlinx-serialization; request current/hourly/daily fields listed in SPEC §5.1 with explicit units,
`timezone` handling; DTOs + mapper handling nulls, unknown codes, malformed/partial payloads, array length mismatch; error
mapping (IO, HTTP, 429 Retry-After, parse) to `WeatherError`; bounded retry for transient errors only; debug-only redacted
logging (no coordinates). Multi-location request shape (object vs array) supported in the mapper for J-006.
Out: caching (W-004), geocoding (W-003).

## Acceptance
- [ ] Recorded fixtures (real response captured once, committed as test resource; no secrets) + synthetic edge payloads.
- [ ] Missing fields stay null/unknown; mismatched arrays → typed partial result or error, never index crash.
- [ ] Cancellation propagates (test). ADR records provider terms check.

## Tests
MockWebServer: success, nulls, unknown code, mismatched arrays, 500, 429 with Retry-After, timeout, malformed JSON, cancellation.

## Validation
```bash
./gradlew :core:data:testDebugUnitTest qualityCheck
```

## Commit
`feat(weather): add Open-Meteo forecast client`

## Note from D-003 (2026-12-07)
Consider also requesting hourly `apparent_temperature` and `relative_humidity_2m` (verify at source) so feels-like and
humidity stay available when cached current values age past the current hour.
