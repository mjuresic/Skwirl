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
- [x] Parser fixtures for steps (`krk-karlovac-zagreb-steps.json`, `OsrmRoutingTest`); cache test (`RouteTownsTest`:
  coarse key, one lookup per point, failures retried, LRU); fallback test (`JourneyRoadsideTest`: offline → "Checkpoint N").
- [x] Provider terms recorded in DEPENDENCY_AUDIT/ADR-0015 (no new provider; OSRM attribution unchanged).

## Deviation
The town comes from the platform Geocoder (`locality` only), not from Photon or Nominatim. This means no new provider,
terms or third-party rate limit. Instead of a rate-limit test, lookups run one at a time and are cached (ADR-0015).
