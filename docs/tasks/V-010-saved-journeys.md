# V-010 — Saved journeys
P0 · M1 · data+ui   Depends on: V-008   ADRs: —

## Goal
Owner (2026-12-10): save a journey, like a saved city, and pick it again later.

## Scope
In: Room table for saved journeys (origin, ordered stops with dwell, destination, name) with a migration test; a
"Save trip" action on a planned route; a "Saved trips" list on the Journey planner. Choosing one fills the planner
and plans it from now. Remove works with an undo snackbar.
Out: syncing; saved departure times.

## Acceptance
- [ ] DAO, repository and migration tests; view-model test for save, load and remove.
- [ ] TalkBack labels for save, the list rows and remove. EN and HR strings.
- [ ] Emulator: save Krk → Rijeka → Zagreb, restart the app, plan it again from the list.
