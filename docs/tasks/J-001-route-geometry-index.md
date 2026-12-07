# J-001 — Route model and cumulative distance/duration index
P1 · M2 · domain
SPEC: §6.2 para 1, §10 J1   Depends on: W-020 (P0 gate)   ADRs: —

## Goal
Pure Kotlin validated route geometry with monotonic cumulative distance and drive-time index.

## Scope
In (`:core:domain`): `Route`, `RouteLeg`, `RoutePoint`, annotation-based segment durations/distances; validation (segment count
mismatch, zero-length segments, repeated coordinates, NaN); degraded-ETA flag when annotations missing (leg/step approximation);
position/time interpolation at distance or time.
Out: sampling, networking.

## Acceptance
- [ ] Cumulative distance and time strictly non-decreasing; mismatch handled with typed result.
- [ ] Never uses straight-line distance as route length.

## Tests
Unit tests incl. repeated coords, zero segments, annotation mismatch, missing annotations.

## Validation
```bash
./gradlew :core:domain:test qualityCheck
```

## Commit
`feat(journey): add route geometry index`
