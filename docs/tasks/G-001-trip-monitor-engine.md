# G-001 — TripMonitorEngine (pure)
P1 · M4 · domain
SPEC: §7 paras 2–3, §10 T1   Depends on: J-004, J-011   ADRs: risk rules

## Goal
Deterministic engine: route projection, off-route hysteresis, look-ahead, revised ETA, alert dedupe/escalation.

## Scope
In: projection with progress continuity (parallel roads/loops), accuracy/jump rejection, off-route threshold + hysteresis →
degraded state, look-ahead 20–40 km, revised ETA from observed delay, skip passed zones/stops, evaluation cadence (~5 min / ~5 km),
alert decisions once per zone + escalation with cooldown, stale/unknown explicitly reported. Message wording without manoeuvres.
Out: Android service, notifications.

## Acceptance
- [ ] One alert per zone, escalation allowed, passed zones ignored (T1).

## Tests
Unit tests with synthetic tracks: drift, loops, off-route, stale data, worsening forecast.

## Validation
```bash
./gradlew :core:domain:test qualityCheck
```

## Commit
`feat(trip): add trip monitor engine with alert deduplication`
