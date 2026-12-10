# V-007 — Route hero: real map and clear summary
P0 · M2 · ui/platform   Depends on: J-015, V-006   ADRs: 0014

## Goal
Owner feedback (2026-12-10): the summary must be beautiful and clear, and the route should be on a real map, not a
drawing.

## Scope
In:
- **Map.** MapLibre 13.8.0 with the OpenFreeMap style. The route is a GeoJSON line coloured by hazard level, with
  departure, arrival and checkpoint markers. Fit bounds respect the sheet and insets. The camera does not reset on
  slider changes. Tapping a checkpoint selects it. OSM attribution is shown.
- **Summary.** A large serif arrival time, distance, drive time, worst hazard with its place, and the best departure.
- **Fallbacks.** Without tiles, the route draws over a blank style. In tests and screenshot builds the existing
  schematic stands in.
Out: navigation, location puck.

## Acceptance
- [ ] Krk → Zagreb shows the map with a coloured route and the summary in one glance.
- [ ] The map is `contentDescription`-summarised and the timeline remains the accessible mirror.
- [ ] R8 release build runs; there is no leak on leaving Journey.
