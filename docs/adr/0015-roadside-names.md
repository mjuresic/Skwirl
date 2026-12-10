# ADR-0015 — Road and nearest town per checkpoint

- Status: Accepted
- Date: 2026-12-10
- Related: ADR-0013, ADR-0014, V-011
- Deviates from: the V-011 task file, which proposed Photon or Nominatim for the nearest town

## Context
The owner said "km 50" means nothing on the road and asked for what the driver actually sees, such as "A6 · near
Delnice". The route already comes from OSRM or Mapbox Directions. What is missing is a road name and a town for each
checkpoint between places.

## Decision
- **Road.** The route request now adds `steps=true`. Each step's `ref` (first token before `;`, so `A6;E65` → `A6`) or
  else its `name` becomes a `RoadSpan` on `ProvidedRoute`. Step distances are scaled onto the leg's measured length, so
  spans line up with the checkpoints' route distances. Contiguous spans on the same road merge. `roadAt(meters)` is a
  binary search. If a leg's step distances are invalid (negative, non-finite or zero in total), that leg gets no spans.
  Unnamed steps leave a gap. No step geometry is used, and turn-by-turn stays out of scope.
- **Town.** `RouteTowns` uses the platform `ReverseGeocoder` that the Weather tab already uses. It reads only
  `Address.locality`; a region, county or street never stands in for a town. It is not Photon or Nominatim, so there is
  no new provider, no new terms and no third-party rate limit. Lookups:
  - send only the checkpoint point coarsened to 0.01° (about 1 km);
  - run one at a time (Mutex), only for checkpoints between places, after the plan is shown;
  - are cached in memory, LRU 512 per coarse point. Failures are not cached, so a later plan retries.
  A new plan, or editing the route, cancels the lookups.
- **Display.** Between places the title is "A6 · near Delnice" (HR "A6 · blizu mjesta Delnice"). With only one of the two, it shows
  that one. With neither (offline, no Geocoder backend, an unnamed road), it falls back to "Checkpoint 5" and the
  distance. Places keep "Stop 1 · Rijeka". The chips show the town, else the road, else the km.

## Consequences
- Works worldwide wherever OSM has `ref`/`name` and the device has a Geocoder backend. Devices without Google Play
  services usually have no backend, so they see roads but no towns.
- The route response is larger with steps (step geometry included), but there is still one routing request per plan.
- The town arrives a moment after the plan. Map labels and goldens are unchanged.
- A production app could swap in a self-hosted Photon behind the same `ReverseGeocoder` contract.
