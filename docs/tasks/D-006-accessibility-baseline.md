# D-006 — Accessibility requirements baseline
P0 · M0 · docs/accessibility
SPEC: §2.5 (all), §2.4 para "Accessibility", §10 U1, §10.1 CUJ 6   Depends on: —   ADRs: —

## Goal
A checklist every UI task applies, so accessibility is designed in rather than audited at the end.

## Scope
In: `docs/ACCESSIBILITY.md`: targets (Android guidance + relevant WCAG 2.2 AA as engineering targets, no conformance claim),
per-component checklist (charts, slider, map/timeline, alerts, search), test methods (Compose `enableAccessibilityChecks`,
UI Check, Accessibility Scanner, manual TalkBack, 200% font + largest display size, D-pad/keyboard, Switch Access),
device matrix, findings log table (empty), untested-AT section, demo script outline (search city, explore hourly,
change departure without vision/map gestures).
Out: running audits (W-019, Q-003).

## Acceptance
- [ ] Checklist referenced from AGENTS.md is concise and actionable (≤1 screen per component).
- [ ] No claims of tests performed.

## Tests / Validation
Docs only. `git diff --check`.

## Commit
`docs: define accessibility requirements and test plan`
