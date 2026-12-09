# W-024 — Mascot moments (welcome + empty states)
P0 · M1 · design/motion   Depends on: D-005, W-021   ADRs: —

## Goal
Give the first-run welcome and the empty/no-results states a recognizable Skwirl moment using the original (provisional)
squirrel mark from D-005, animated natively once (no Lottie dependency, per MOTION.md §10 and owner 2026-12-09 "essential
motion is P0 visual quality").

## Scope
In: decorative `ImageVector`/`VectorDrawable` copy of the D-005 mark in `:core:designsystem` (`contentDescription = null`),
placed on the welcome (NoPlace) block and search empty/no-results states; one short native entrance (≤ 600 ms: fade + small
rise, optional tail-curl rotation via `graphicsLayer`), played once per arrival, instant under reduced motion; tokens from
TOKENS.md; light/dark; large font (mark shrinks or hides at 200 %); adaptive layouts.
Out: Lottie, looping motion, mascot on data screens, new colours.

## Acceptance
- [ ] Decorative only (no semantics), never gates focus/input; no main-thread cost beyond composition.
- [ ] Reduced motion → static final frame (test).
- [ ] Goldens re-recorded only for welcome/empty states; ATF checks pass.

## Validation
`./gradlew qualityCheck assembleDebug`

## Commit
`feat(ui): add Skwirl mascot to welcome and empty states`
