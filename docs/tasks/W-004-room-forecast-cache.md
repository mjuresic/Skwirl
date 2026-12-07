# W-004 — Room forecast cache with freshness policy
P0 · M1 · data
SPEC: §5.3 para 2, §4 para "Room is source of truth", §4.1 bullet 4   Depends on: W-002   ADRs: new ADR "data caching"

## Goal
Bounded, atomic, time-aware forecast cache as source of truth.

## Scope
In: Room 2.8.5 (KSP) DB, entities for place + forecast snapshot (retrieval/expiry instants, coverage window), DAO with
transactional replace, freshness policy (15 min current / 60 min forecast, configurable), retention bound (e.g. N places, max age),
schema export to `core/data/schemas/` committed; never serve values outside coverage; injected `Clock`.
Out: repository orchestration (W-005).

## Acceptance
- [ ] Refresh writes atomically (no half-updated forecast visible).
- [ ] Expired-coverage hours filtered; stale vs expired distinguished.
- [ ] Schema JSON committed; no `fallbackToDestructiveMigration` in release.

## Tests
Room in-memory tests (Robolectric or instrumented — choose and document): atomic replace, retention eviction, freshness boundaries.

## Validation
```bash
./gradlew :core:data:testDebugUnitTest qualityCheck && ls core/data/schemas
```

## Commit
`feat(weather): add Room forecast cache`
