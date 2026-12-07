# W-014 — Offline, stale and refresh UX hardening
P0 · M1 · ui
SPEC: §5.3 paras 1–2, §10 W3, §10.1 CUJ 2   Depends on: W-009, W-012   ADRs: data caching

## Goal
Clear cache age, stale indicator and recovery; valid-time vs retrieval-time distinguished.

## Scope
In: connectivity awareness (no polling), stale banner with age ("Updated 2 h ago"), polite announcement on refresh complete,
focus preserved during refresh, expired-coverage handling (hide hours past coverage), retry.
Out: new data features.

## Acceptance
- [ ] Airplane mode with cache: content + age + stale banner; refresh failure keeps data.
- [ ] Focus not reset by refresh (TalkBack manual check recorded or "not run").

## Tests
State holder + UI tests for stale/offline/recovery.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(weather): improve offline and stale forecast experience`
