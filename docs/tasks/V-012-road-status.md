# V-012 — Road status next to the weather
P1 · M2 · domain+data+ui   Depends on: V-011   ADRs: new ADR (road-status sources)

## Goal
Owner (2026-12-10): show big things such as a closed bridge, tunnel or section next to the forecast, worldwide.

## Scope
In: a pure-Kotlin `RoadStatusProvider` contract with typed statuses (closed, restricted, works, incident, unknown).
Weather-derived exposure warnings that work everywhere (a bridge or pass under gusts, ice risk). Live incidents from
Mapbox `driving-traffic` when a token is configured, re-verified at source first. With no live source the UI says
"No live road data", never "all open".
Out: paid providers (HERE, TomTom) and scraping, though the contract allows them later.

## Acceptance
- [x] Domain tests for the merge of weather and road status; parser fixture for incidents.
- [x] UI shows status in the summary and on the checkpoint; TalkBack announces it.

## Outcome (2026-12-10)
Done, with the deviations in ADR-0016: Mapbox `driving-traffic` incidents, OSM bridges and tunnels via FOSSGIS Valhalla,
and weather exposure of long bridges. There is no single `RoadStatusProvider`, and passes are not covered. TalkBack reads the
notices as text inside the merged checkpoint card and summary. A hands-on TalkBack pass was not run.
