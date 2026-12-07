# G-002 — Trip session persistence and recovery
P1 · M4 · data
SPEC: §7 para 1 (process death, recover/resume), §4 para 2 (Room for trip state), §9 (backup rules)   Depends on: G-001, W-004   ADRs: data caching

## Goal
Active session + dedupe keys persisted; explicit resume after interruption; excluded from backups.

## Scope
In: Room entities + migration test (first real schema evolution), recovery state ("monitoring interrupted — resume?"),
backup/data-extraction rules excluding trip state.
Out: automatic restart on reboot (forbidden).

## Acceptance
- [ ] Migration test passes; no destructive migration.

## Tests
DAO + migration tests.

## Validation
```bash
./gradlew qualityCheck
```

## Commit
`feat(trip): persist trip sessions for explicit recovery`
