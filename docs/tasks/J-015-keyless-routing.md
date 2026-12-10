# J-015 — Keyless routing for any two places
P0 · M1 · data   Depends on: J-007   ADRs: 0013, 0014

## Goal
Owner feedback (2026-12-10): routing fails for cities picked from search and only the typed presets work. Without a
Mapbox token, any two places must route.

## Scope
In: `OsrmRouteProvider` shares the HTTP path with Mapbox and reuses `DirectionsParser`. Add `RouteSource.OSRM`. Enforce
1 request per second, a generic User-Agent and no logging. Fall back to the preset fixture within 25 km when offline.
Add the attribution string (EN and HR). Tests and the androidTest keep a deterministic fixture-only factory.
Out: self-hosted routing, alternatives, traffic.

## Acceptance
- [x] With no token, Zagreb → Pula from search returns a real route labelled OSRM.
- [x] Offline Krk → Zagreb still gives the labelled demo route. Offline Zagreb → Pula gives a typed connection error.
- [x] OSRM `NoRoute` and HTTP 400 map to typed errors; 429 keeps Retry-After. No coordinates in logs.
- [x] Unit tests: MockWebServer for OSRM, the fallback matrix and request spacing.

## Validation
`./gradlew qualityCheck`. Emulator: a search-picked route on API 37.
