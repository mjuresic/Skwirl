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
- [ ] Domain tests for the merge of weather and road status; parser fixture for incidents.
- [ ] UI shows status in the summary and on the checkpoint; TalkBack announces it.
