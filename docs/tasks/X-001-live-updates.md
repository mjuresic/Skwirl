# X-001 — Live Updates progress notification (optional, preferred P2)
P2 · M5 · experiment
SPEC: §7 para 4 (Live Updates), §8 intro, §3 bullet 5; https://developer.android.com/develop/ui/views/notifications/live-update   Depends on: G-007 (P1 gate)   ADRs: new ADR if adopted

## Goal
Progress-centric promoted ongoing notification on eligible API 36+ devices; ordinary notification elsewhere.

## Scope
In: verify current API/eligibility rules; runtime gating; `POST_PROMOTED_NOTIFICATIONS` only if needed; isolated adapter, removable.
Out: guaranteeing promotion.

## Acceptance
- [ ] Fallback identical in information; behaviour verified on API 37 emulator or "not run".

## Tests
Unit tests for notification builder variants.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(platform): add Live Updates trip progress`
