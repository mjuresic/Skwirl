# G-006 — Trip Guard active view
P1 · M4 · ui
SPEC: §2.4 (live guard is journey state), §2.5 "Trip Guard", §7 para 1 (status)   Depends on: G-004, J-009   ADRs: —

## Goal
Glanceable monitoring status inside Journey: progress, next zone, data freshness, degraded/off-route, stop.

## Scope
In: start/stop controls, permission flows, status announcements (polite, only meaningful changes), recovery prompt, demo label.
Out: interactive demands while driving.

## Acceptance
- [ ] Large touch targets; no information only via map or color.

## Tests
Compose UI tests + a11y checks; screenshots.

## Validation
```bash
./gradlew qualityCheck verifyRoborazziDebug assembleDebug
```

## Commit
`feat(trip): add trip guard status view`
