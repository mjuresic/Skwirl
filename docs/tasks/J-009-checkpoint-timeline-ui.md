# J-009 — Accessible checkpoint timeline
P1 · M2 · ui
SPEC: §2.5 "Journey map", §6.1 para 2 (route summary), §10 J4   Depends on: J-008   ADRs: —

## Goal
List/timeline equal to the map: checkpoints, ETA (date/local time), distance, weather, severity icon+text, reasons.

## Scope
In: route summary (distance, duration, stops, coverage, data age), timeline items grouped for TalkBack, hazard zone headers,
UNKNOWN shown explicitly, selection syncs with map later.
The summary hazard hour identifies the strongest forecast bucket. Reasons can come from either adjacent raw hour. Use the raw evidence when showing the timestamp of an individual reason.

Out: map.

## Acceptance
- [ ] Plan, inspect and start journey possible without the map.

## Tests
Compose UI tests + a11y checks; screenshot states.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(journey): add accessible checkpoint timeline`
