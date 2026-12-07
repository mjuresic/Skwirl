# J-011 — 49-slot departure evaluation engine and JVM benchmark
P1 · M3 · domain/perf
SPEC: §6.3 para 1, §10 J2   Depends on: J-007   ADRs: —

## Goal
Recompute ETAs, checkpoint forecasts and severity for any of 49 offsets (0–24 h, 30 min) from in-memory data fast.

## Scope
In: anchor instant captured; evaluation function pure; precomputation where helpful; JVM microbenchmark or timed test for
representative 100-checkpoint route (record p95, release-like JVM not equal to device — note it).
Out: UI.

## Acceptance
- [ ] All 49 slots evaluated offline; date rollover/DST correct.
- [ ] Measured timing recorded with environment; no fabricated guarantee.

## Tests
Unit tests for slots, stop/date changes; timing test (non-flaky, report-only).

## Validation
```bash
./gradlew :core:domain:test qualityCheck
```

## Commit
`feat(journey): evaluate timed forecasts for departure options`
