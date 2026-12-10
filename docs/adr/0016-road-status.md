# ADR-0016 — Road status next to the weather

- Status: Accepted
- Date: 2026-12-10
- Related: ADR-0013, ADR-0014, ADR-0015, V-012
- Deviates from: the V-012 task file, which proposed one `RoadStatusProvider` contract and exposure on mountain passes

## Context
The owner asked for "big things" such as a closed bridge, tunnel or section next to the forecast, and asked for it to work
worldwide. No free and keyless worldwide source of live closures exists. HERE and TomTom are paid, and scraping is out.
Two things are available without new cost:
- Mapbox `driving-traffic` returns live incidents per leg when a public token is configured. The owner supplied one.
- OpenStreetMap knows every bridge and tunnel. The FOSSGIS Valhalla server map-matches a line to OSM edges with
  `bridge` and `tunnel` flags.

## Decision
- **Live incidents (Mapbox only).** With a token, the route comes from `directions/v5/mapbox/driving-traffic`. The parser
  reads each leg's `incidents` (verified live: HTTP 200, present only when incidents exist). Geometry indices are placed by
  the leg's annotation distances, scaled to the leg's route length, like road spans (ADR-0015). Without usable distances,
  an incident covers its whole leg: a closure is never dropped. `closed` or `road_closure` maps to CLOSED,
  `construction` to WORKS, `lane_restriction` to RESTRICTED, and anything else to INCIDENT. OSRM routes carry
  `incidents = null` ("unknown"), never an empty list.
- **Bridges and tunnels (worldwide).** After the plan is shown, `ValhallaRoadStructures` sends the route's own vertices,
  as an encoded polyline6, to `trace_attributes` (`map_snap`, only `edge.bridge/tunnel/length/names`). The server
  limits a request to 200 km (verified: error 154 at 410 km). The route is sent in 190 km slices, one request per second
  (FOSSGIS policy), with at most 10 slices; a longer trip reports "unknown". Edge lengths are scaled onto each slice's
  route distance. Pieces of one structure merge within 50 m. Only structures of 500 m or more are kept, because shorter
  A6/A1 viaducts would flood the summary. A name that looks like a road number ("A6") is never used as a bridge name.
  Any failure gives null ("couldn't be checked"), never "none".
- **Weather exposure (domain, pure).** `roadNotices` marks a bridge exposed when the checkpoints on it, or else the one
  nearest its middle, have WIND_GUST or POTENTIAL_FREEZING at CAUTION or HIGH. Tunnels are sheltered. Notices follow the
  selected departure, because they are recomputed from its evaluation.
- **Display.** The summary has a "Road status" section:
  - up to three notices (closures first, then high-risk bridges), then "+N more";
  - whether live traffic was checked. With none, it says "No live traffic data: closures unknown";
  - how many long bridges and tunnels were checked;
  - OSM/FOSSGIS attribution with a "Fix the map" link.

  The checkpoint card shows the notices on its own stretch, halfway to each neighbour.

## Consequences
- Works offline and without a token. The section then says "unknown", and the plan never waits for it.
- Only the route line goes to FOSSGIS: no place names, device id or user data. User-Agent is the generic routing agent.
- A volunteer-run server is a demo dependency. Production would self-host Valhalla behind the same `RoadStructureSource`.
- Mountain passes, and a live "is the bridge closed now" signal outside Mapbox coverage, are not covered. Seasonal
  closures (e.g. HAK) need per-country sources.
