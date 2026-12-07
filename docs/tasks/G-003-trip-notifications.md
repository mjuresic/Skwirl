# G-003 — Trip notification channels and alerts
P1 · M4 · platform
SPEC: §7 para 4, §2.5 "Trip Guard"   Depends on: G-001   ADRs: —

## Goal
Ongoing monitoring notification + hazard alerts with correct channels, permission handling and text equivalence.

## Scope
In: channels (monitoring low, caution default/quiet, high only for meaningful high hazards), POST_NOTIFICATIONS runtime request
on explicit action, denial fallback (in-app status), stable notification IDs per zone, stop action, DND respected.
Out: Live Updates (X-001), TTS (X-003).

## Acceptance
- [ ] No repeated sound per GPS update; denial handled.

## Tests
Unit tests for notification content builder; instrumented check via UI Automator in G-007.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(trip): add trip guard notifications`
