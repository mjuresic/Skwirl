# J-002 — Checkpoint sampling and stop-aware ETA
P1 · M2 · domain
SPEC: §6.2 paras 1–3, §6.1 para 1 (stops validation), §10 J1   Depends on: J-001   ADRs: time handling

## Goal
Deterministic checkpoints with ETAs per `checkpointEta = departure + cumulativeDrive + completedStops`.

## Scope
In: checkpoints at origin, destination, stop boundaries, and every 25–30 km or 15–20 min (whichever first); separate arrival/
departure at stops; stop durations validated (non-negative, bounded); ETA as `Instant` + display zone; quality flag.
Out: forecast lookup.

## Acceptance
- [ ] Stop duration only added after arrival; ETAs monotonic; midnight/DST departures correct.
- [ ] ~100-checkpoint fixture generated for perf tests.

## Tests
Unit tests: sampling cadence, stops, DST (Europe/Zagreb transitions), long routes.

## Validation
```bash
./gradlew :core:domain:test qualityCheck
```

## Commit
`feat(journey): add checkpoint sampling and ETA engine`
