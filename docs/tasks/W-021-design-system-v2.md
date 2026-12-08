# W-021 — Design system v2 refinement (visual direction v2)
P0 · M1 · ui   Depends on: W-006, VISUAL_DIRECTION v2   ADRs: —
SPEC: §2.4, §2.5 "Text and display", "Motion"

## Goal
Bring `:core:designsystem` to `docs/design/VISUAL_DIRECTION.md` v2 so W-009 composes a premium, non-generic dashboard.

## Scope
In: bundled subset Fraunces + Inter (OFL 1.1, pinned google/fonts commit, notices + audit, latin-ext for Croatian, ≤ ~450 KB),
v2 type roles; hero/sheet/tile/sheetEdge/chart colour roles and the condition × day/night atmosphere table (TOKENS.md),
atmosphere composable (gradient + glow, crossfade, one-off glow settle per MOTION.md lead decision, reduced motion),
refinements of HazardBadge, StatTile, StaleBanner/StatusBanner, SectionHeader, TemperatureRangeBar (4 dp track / 8 dp fill),
ErrorRetry per VISUAL_DIRECTION §5; night icons for clear and partly cloudy; extend ColorTokensTest to the new tables;
previews (light/dark, 200 % font, compact/expanded).
Out: dashboard screen composition (W-009).

## Acceptance
- [ ] Tokens match TOKENS.md v2 (test); only contrast-verified pairs on the atmosphere.
- [ ] Components meet accessibility rules (48 dp, semantics, no colour-only meaning); previews render at 200 % font.
- [ ] Reduced motion: glow settle and crossfade are instant.

## Validation
`./gradlew :core:designsystem:testDebugUnitTest qualityCheck assembleDebug`

## Commit
`feat(ui): refine design system to visual direction v2`
