# ADR-0014 — Keyless routing (OSRM) and keyless map (MapLibre + OpenFreeMap)

- Status: Accepted
- Date: 2026-12-10
- Related: ADR-0013, J-010, J-015, V-007
- Deviates from: SPEC §3 bullet 4 and §6.1, which name Mapbox for routing and maps

## Context
Reviewers clone the repo without a Mapbox token. ADR-0013 then gives them three hand-authored demo routes matched by
exact coordinates, so any city picked from search fails with "routing unavailable". The owner reported this on
2026-12-10 and asked for a real map instead of a drawn schematic.

## Decision
- **Routing.** A Mapbox token still selects Mapbox Directions. Without one, Journey calls the public OSRM demo server
  (`router.project-osrm.org`, `driving`, `geometries=geojson&overview=full&annotations=distance,duration`). Its
  response has the Directions v5 shape, so `DirectionsParser` is reused. The source is `RouteSource.OSRM` and the UI
  credits "OSRM · © OpenStreetMap contributors".
- **Usage policy.** OSRM demo terms allow light, non-commercial use and at most one request per second, with no SLA.
  The provider spaces requests at least 1 s apart and sends a generic `User-Agent` with no user data. It does not log
  coordinates. A production build would run its own OSRM, Valhalla or a paid router.
- **Offline.** If OSRM fails with a connection, timeout, rate-limit or server error, and both endpoints are within
  25 km of a bundled preset, the preset fixture is returned and labelled as a demo route. Other failures stay typed
  errors. Journey never uses a straight line as the route length (SPEC §6.2).
- **Map.** MapLibre Native Android 13.8.0 (stable, Maven Central, BSD-2) renders OpenFreeMap vector tiles (no key, no
  registration, OSM attribution required). The route, hazard segments and checkpoints are GeoJSON sources and style
  layers. The accessible timeline stays the primary representation. When tiles fail, the map shows the route over a
  blank style rather than blocking the screen.

## Consequences
- Every clone gets real routes and a real map. The Mapbox paths from ADR-0013 and J-010 stay as an option for owners
  with a token.
- One new runtime dependency (MapLibre) and two third-party services without an SLA. Both are isolated in their own
  classes and are removable.
- Route geometry is kept in memory only, as ADR-0013 already requires.
