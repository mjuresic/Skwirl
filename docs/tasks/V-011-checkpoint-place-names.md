# V-011 — What the driver sees: road and nearest town per checkpoint
P1 · M1 · data+ui   Depends on: V-009   ADRs: new ADR (reverse-geocoding provider)

## Goal
Owner (2026-12-10): "km 50" means nothing on the road. Show "A6 · near Delnice".

## Scope
In: the road ref or name from the routing response (OSRM `steps`, Mapbox `steps`) at each checkpoint; the nearest town
from a keyless reverse geocoder (Photon or Nominatim, terms re-verified at source, rate limit respected, cached).
Fallback "km 50" when offline or unknown.
Out: turn-by-turn.

## Acceptance
- [ ] Parser fixtures for steps; repository test for cache and rate limit; fallback test.
- [ ] Provider terms recorded in DEPENDENCY_AUDIT/ADR with attribution.
