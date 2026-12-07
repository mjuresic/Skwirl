# J-004 — Hazard zone merging
P1 · M2 · domain
SPEC: §6.4 para 2, §10 J3   Depends on: J-002, J-003   ADRs: risk rules

## Goal
Adjacent checkpoints merge into zones with stable IDs and conservative route-distance bounds.

## Scope
In: zone merging by severity/reason, stable ID derivation (route-distance based), conservative segment assignment, evidence
and freshness kept separate from severity.
Out: UI.

## Acceptance
- [ ] Same inputs → same zone IDs (needed for alert dedupe in G-001).

## Tests
Unit tests: merge, split, UNKNOWN interleaving, stability under small ETA shifts.

## Validation
```bash
./gradlew :core:domain:test qualityCheck
```

## Commit
`feat(journey): merge checkpoints into hazard zones`
