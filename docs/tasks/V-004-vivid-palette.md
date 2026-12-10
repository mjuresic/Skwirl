# V-004 — Vivid persimmon palette
P0 · M1 · design   Depends on: V-001, W-021   ADRs: ADR-0005 (narrow scope)

## Goal
Owner feedback (2026-12-10): the brown light-mode accent felt dull. Make the app happier and more vivid without
looking like a kids' app.

## Scope
In: replace the brown "acorn" accent with persimmon, a red-orange taken from the mascot's fur (light `primary`
`#A83B00`, dark `#FFAA73`). Light skies are clearer and brighter, `secondary` and `tertiary` move to a clear blue, and
the containers are recomputed. Every pair is rechecked with `contrast.py`, and `TOKENS.md`, `Color.kt`,
`Atmosphere.kt` and `Theme.kt` are updated. The range track is reclassified as decorative: the H/L text carries the
values.
Out: new colour meanings, dynamic colour, hazard colours (unchanged), saturated pastel or rainbow fills.

## Acceptance
- [x] `contrast.py`: 6434 theme/foreground/background combinations, 0 failing rows.
- [x] Temperature stays persimmon and precipitation stays blue; hazard palette untouched.
- [x] Goldens re-recorded (light and dark) and reviewed.

## Validation
`./gradlew qualityCheck assembleDebug`; emulator screenshots in light and dark.

## Commits
`feat(design): vivid persimmon palette`. See PROGRESS.
