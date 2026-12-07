# D-003 — Screen inventory, wireframes and design tokens
P0 · M0 · design
SPEC: §2.4, §2.5, §1 (three experiences)   Depends on: D-001, D-002   ADRs: —

## Goal
Wireframe-level decisions and a token spec that UI tasks implement without re-deciding design.

## Scope
In: `docs/design/SCREENS.md`: inventory (Weather home, search/results, saved places, journey map + route input + departure
sheet, trip guard active, settings/about/data sources), per screen: purpose, states (loading/content/empty/error/stale/offline),
ASCII wireframe compact + expanded, TalkBack reading order, primary actions. Navigation model: two top-level destinations,
bottom bar compact, rail/list-detail expanded; sheets/dialogs for small tasks.
`docs/design/TOKENS.md`: color roles (warm acorn accent, ink/slate, light theme first-class, semantic hazard colors + icon +
text incl. UNKNOWN) with measured contrast ratios, type scale, spacing, shape, motion (incl. reduced-motion rules).
Out: Compose implementation (W-006).

## Acceptance
- [ ] Every screen lists all states and an accessible alternative for any map/chart-only info.
- [ ] Each foreground/background token pair lists a computed contrast ratio (≥4.5:1 text, ≥3:1 large text/graphics).
- [ ] Decisions trace to D-001/D-002 references.

## Tests / Validation
Contrast computed with a script or tool; record method. `git diff --check`.

## Commit
`docs: define screen inventory, wireframes and design tokens`

## Inputs from D-002 (2026-12-07)
- Start from `docs/DESIGN_RESEARCH.md` "Weather screen design decisions" and "Screen inventory".
- Verify ≥3:1 contrast for daily range bar, current-temperature marker and track (light + dark).
- Design the Trip Guard view (not covered by the Mobbin research).
