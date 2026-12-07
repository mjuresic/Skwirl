# J-005 — Mapbox Directions client and token setup
P1 · M2 · data
SPEC: §6.1 para 1, §9 para 1 (tokens)   Depends on: J-001   ADRs: new ADR "routing provider"

## Goal
Directions REST adapter mapping to the domain route with correct lon/lat order and no token in Git.

## Scope
In: verify current Directions API docs and terms (record date); `local.properties.example` with `MAPBOX_PUBLIC_TOKEN`
(public, restricted), BuildConfig injection, missing-token → typed `RoutingUnavailable`; request `geometries=geojson&overview=full&annotations=distance,duration`,
legs, waypoints; error mapping incl. 429; redacted logging (URLs contain coordinates).
Out: map rendering (J-010).

## Acceptance
- [ ] lon,lat ordering verified by test fixture (Krk 45.0256,14.5753 → `14.5753,45.0256`).
- [ ] Build works with no token; app shows routing-unavailable state.

## Tests
MockWebServer with recorded/synthetic fixtures; mapping into J-001 index.

## Validation
```bash
./gradlew :core:data:testDebugUnitTest qualityCheck assembleDebug
```

## Commit
`feat(journey): add Mapbox Directions client`
