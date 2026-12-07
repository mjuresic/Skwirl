# W-006 — Design system foundation (theme, tokens, core components)
P0 · M1 · ui
SPEC: §2.4, §2.5 bullets "Text and display", "Motion"   Depends on: D-003, T-007   ADRs: —

## Goal
Skwirl theme implementing D-003 tokens in `:core:designsystem`, replacing template purple theme.

## Scope
In: light/dark color schemes (dynamic color decision documented), typography, spacing/shape/motion tokens via
CompositionLocals, reduced-motion helper reading animator scale, weather icon set (vector, licensed/original, provenance),
hazard severity badge (icon + text + color incl. UNKNOWN), basic components (section header with heading semantics,
stat row, error/retry, stale banner), preview helpers (light/dark, font scale 2.0, compact/expanded).
Out: feature screens.

## Acceptance
- [ ] No color-only semantics; badge text present for every severity.
- [ ] Previews for each component at 200% font render without clipping (visual check + screenshot in W-016).
- [ ] Touch targets ≥48dp in interactive components.

## Tests
Compose UI tests with accessibility checks for interactive components (Robolectric or instrumented).

## Validation
```bash
./gradlew :core:designsystem:testDebugUnitTest qualityCheck assembleDebug
```

## Commit
`feat(ui): add Skwirl design system and theme`

## Design input (D-003, 2026-12-07)
Implement `docs/design/SCREENS.md` and `docs/design/TOKENS.md` (contrast verified by `docs/design/contrast.py`); do not re-decide them.
