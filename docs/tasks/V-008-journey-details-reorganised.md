# V-008 — Journey details: scannable, not a wall of text
P0 · M1 · ui   Depends on: V-007   ADRs: —

## Goal
Owner feedback (2026-12-10): the detailed plan is hard to follow. Use less text, more icons and better organisation.

## Scope
In:
- **Checkpoints.** A horizontal swipeable strip, like the hourly strip, with time, place, weather icon, temperature
  and hazard chip. Tapping one selects it on the map and opens a compact detail card.
- **Smart departure.** One recommendation card ("Leave 07:30 · dry roads · +0 min") with an Apply button. The
  alternatives and the explanation collapse.
- **Departure.** The slider sits with the hero summary.
- **Evidence.** Forecast evidence and source details move into an expandable "About this forecast" section.
Out: domain changes.

## Acceptance
- [ ] The first screen after planning shows the map, summary, recommendation and the strip without scrolling on a
      Pixel 7 Pro.
- [ ] Every collapsed section is reachable and announced by TalkBack. The strip is keyboard and D-pad traversable.
- [ ] Goldens and Journey JVM tests are updated.
