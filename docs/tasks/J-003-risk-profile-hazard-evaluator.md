# J-003 — RiskProfile v1 and HazardEvaluator
P1 · M2 · domain
SPEC: §6.4 para 1, §10 J3   Depends on: W-001   ADRs: new ADR "risk rules / RiskProfile v1"

## Goal
Versioned, documented thresholds and a pure evaluator producing severity + reasons + coverage metadata.

## Scope
In: ADR defining `RiskProfile` v1 **before coding**: gusts (50–75 caution, >75 high km/h), visibility (300–1000 m caution,
<300 high), temp ≤2 °C caution, ≤1 °C + precipitation or freezing codes high, explicit rain/snow thresholds with units
(mm/h, cm/h) and WMO code mapping; `Severity` LOW/CAUTION/HIGH/UNKNOWN; reasons list; missing-data flag retained alongside
known hazards; LOW only when data complete. Wording rules (never "safe").
Out: zones (J-004), departure optimisation.

## Acceptance
- [ ] Every threshold boundary tested at, just below, just above.
- [ ] Missing any required field → UNKNOWN or partial with flag, never LOW.

## Tests
Parameterised boundary tests, contradictory conditions, missing data.

## Validation
```bash
./gradlew :core:domain:test qualityCheck && ./gradlew :core:domain:koverXmlReport
```

## Commit
`feat(journey): add versioned hazard evaluator`
