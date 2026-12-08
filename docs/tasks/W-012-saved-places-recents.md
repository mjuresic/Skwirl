# W-012 — Saved places, recent searches and last location
P0 · M1 · data+ui
SPEC: §5.2 (recent/saved, default to last chosen), §5.3 (saved places), §9 (clear history)   Depends on: W-011, W-009   ADRs: —

## Goal
Users can save/remove places, see recents, and the app opens on the last chosen place.

## Scope
In: persistence (Room table or DataStore — justify), save/unsave from dashboard, saved places list (sheet or list-detail on
expanded), recents (bounded, clearable), last-selected place restore at launch, reorder via accessible actions (no drag-only).
Out: settings screen (W-018) except the clear API.

## Acceptance
- [ ] Cold start opens last chosen place from cache without network.
- [ ] Every action reachable via TalkBack custom actions / buttons.

## Tests
DAO/DataStore tests; state holder tests; UI test save → relaunch → restored.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(search): add saved places and recent searches`

## Design input (D-003, 2026-12-07)
Implement `docs/design/SCREENS.md` and `docs/design/TOKENS.md` (contrast verified by `docs/design/contrast.py`); do not re-decide them.

## Inputs from W-011 review (2026-12-08)
- Expanded windows: search must appear in the list pane with the previously selected forecast visible beside it until a
  result is chosen (SCREENS.md §2) — moved here from W-011 because W-012 introduces the list-detail scene. Test: expanded
  window → open search → type → previous forecast still visible → select disambiguated result → detail shows it.
- Replace `DemoPlaceProvider` and the in-memory `RecentSearches`/`PlaceSelectionHandoff` with persistent storage; keep the
  minifiedSmoke dashboard step working (it relies on Zagreb as default — call `selectPlace(zagreb)` there if needed).
- **Required (codex W-011 r2):** a chosen place must survive activity recreation between closing search and the dashboard
  collecting the pick (`SearchHost.kt` hand-off is in-memory today). Persist the selection before popping search; test:
  choose → recreate host before collection → dashboard shows the chosen place exactly once.
