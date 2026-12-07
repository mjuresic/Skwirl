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
