# J-006 — Multi-point forecast batching and time sampling
P1 · M2 · data+domain
SPEC: §5.1 para 3, §6.2 para 4, §10 J2   Depends on: W-002, J-002   ADRs: data caching

## Goal
Fetch forecasts for all checkpoints covering departure..+24h + drive + margin, then sample by instant offline.

## Scope
In: dedupe equivalent coordinates, chunk to provider limits, preserve request-order association, partial batch failure handling,
bounded parallelism; dynamic coverage (≥48h typical, capped at horizon); bounded cache; sampler: nearest hourly bucket for
categorical, documented interpolation for continuous, never interpolate codes, accumulated precip not instantaneous,
outside horizon → UNKNOWN.
Out: UI.

## Acceptance
- [ ] Result association by order contract, not rounded coordinates.
- [ ] Partial batch failure yields partial coverage flags.

## Tests
MockWebServer multi-location fixtures; sampler unit tests incl. horizon edge, DST.

## Validation
```bash
./gradlew :core:data:testDebugUnitTest :core:domain:test qualityCheck
```

## Commit
`feat(journey): fetch and sample route forecasts`
