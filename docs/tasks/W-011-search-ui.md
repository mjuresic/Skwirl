# W-011 — City search UI
P0 · M1 · ui
SPEC: §5.2, §2.5, §2.4 (sheets/dialogs)   Depends on: W-010, W-006   ADRs: —

## Goal
Accessible search experience (screen or full-height sheet per D-003) with disambiguated results.

## Scope
In: search field with clear button, IME search action, results showing city + region + country, recent searches,
loading/empty/retry/offline states, mascot empty state (decorative), focus management (focus field on open, announce result
count politely), keyboard navigation.
Out: saved places persistence (W-012), location (W-013).

## Acceptance
- [ ] Result count/empty/error announced once (live region), not per keystroke.
- [ ] Works with hardware keyboard only.

## Tests
Compose UI tests: type → results → select; empty; error retry; a11y checks.

## Validation
```bash
./gradlew :feature:weather:testDebugUnitTest qualityCheck assembleDebug
```

## Commit
`feat(search): add accessible city search screen`

## Design input (D-003, 2026-12-07)
Implement `docs/design/SCREENS.md` and `docs/design/TOKENS.md` (contrast verified by `docs/design/contrast.py`); do not re-decide them.
