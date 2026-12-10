# V-009 — Journey map labels and the departure day
P0 · M1 · ui   Depends on: V-008   ADRs: ADR-0014

## Goal
Owner review (2026-12-10) on a multi-stop route: the map does not tell a stop from a sampled checkpoint, and Smart
Departure shows "Leave 6:13 AM" without saying it is tomorrow. Routing apps put the answer on the map: Waymo and
Apple Maps label the route itself (Mobbin), and Transit leads with "Leave … / Arrive …".

## Scope
In:
- **Map labels.** Origin, stops and destination are drawn larger, with their place name. Every checkpoint shows its
  temperature ("11°") next to the dot. Text uses OpenFreeMap glyphs, so no extra assets are needed.
- **Day.** A departure or arrival on another day than today reads "Tomorrow 6:13 AM" (or the weekday). This covers
  Smart Departure, the departure controls and the hero.
Out: road names and nearest towns (V-011).

## Acceptance
- [ ] JVM test: the map GeoJSON marks place checkpoints and carries the temperature label.
- [ ] JVM test: the day label is shown only for a day other than today.
- [ ] Emulator: Krk → Rijeka (20 min) → Zagreb shows labelled stops and temperatures on the map.
