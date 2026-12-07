# J-013 — Smart Departure ranking
P1 · M3 · domain+ui
SPEC: §6.3 para 2, §10 J3   Depends on: J-011, J-012   ADRs: risk rules

## Goal
Transparent ranking of 49 slots with tradeoffs and reasons; no safety guarantee.

## Scope
In: rank by known coverage, highest severity, exposure duration/distance, earliest-feasible tie-break; optional arrival deadline;
"no feasible option" state; UI card with best option, tradeoff, top reasons, alternatives, "apply" action; copy states route duration
held constant (no traffic optimisation). No probability score (or labelled non-validated index if shown).
Out: notifications.

## Acceptance
- [ ] Unknown coverage never preferred over known LOW.
- [ ] Copy reviewed for no "safe"/"optimal guarantee" wording.

## Tests
Deterministic ranking fixtures incl. ties, all-unknown, deadline infeasible.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(journey): add Smart Departure recommendations`
