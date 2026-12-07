# W-009 — Accessible weather dashboard UI
P0 · M1 · ui
SPEC: §5.3 para 1, §2.5 bullets "TalkBack", "Weather charts"   Depends on: W-008, W-006   ADRs: —

## Goal
Polished dashboard: hero, hourly strip, daily range bars, details, source attribution, update time.

## Scope
In: hero (city, local time, temp, condition, feels-like, min/max, source, updated-at), hourly (24 items, temp + rain prob,
accessible list summary), daily (7 rows, icons, range bars with textual equivalent, precip prob), details (humidity, wind/gusts,
visibility, sunrise/sunset), stale banner, refresh (pull + button), empty/error/loading states, previews for every state,
Open-Meteo attribution. Hero grouped for TalkBack; headings; forecast-not-observation wording.
Out: search (W-011).

## Acceptance
- [ ] TalkBack: hero read as one concise summary; hourly items include time + unit; missing data announced as "not available".
- [ ] 200% font: no clipping (scroll/reflow). Previews light/dark/compact/expanded for content/loading/error/stale.
- [ ] Compose accessibility checks pass.

## Tests
Compose UI tests with `enableAccessibilityChecks()`: content, stale, error retry, missing values.

## Validation
```bash
./gradlew :feature:weather:testDebugUnitTest qualityCheck assembleDebug
```

## Commit
`feat(ui): build accessible weather dashboard`

## Inputs from D-002 / D-006 (2026-12-07)
- Hourly strip has an explicit "View as list" alternative; default to the list at large font scale (starting threshold 1.5,
  untested — confirm on device). Follow `docs/DESIGN_RESEARCH.md` weather screen decisions and `docs/ACCESSIBILITY.md`.

## Design input (D-003, 2026-12-07)
Implement `docs/design/SCREENS.md` and `docs/design/TOKENS.md` (contrast verified by `docs/design/contrast.py`); do not re-decide them.
