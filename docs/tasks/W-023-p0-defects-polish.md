# W-023 — P0 defect and polish batch (recorded follow-ups)
P0 · M1 · weather   Depends on: W-017, W-018   ADRs: —

## Goal
Close the recorded W-016/W-018 follow-ups that affect correctness on screen, startup and robustness before the P0 gate.

## Scope
In:
1. 429 settling after "Clear cached forecasts" shows "No forecast is available" instead of the rate-limit message
   (`RefreshCoordinator.kt:176`, keep lastError with the hold) — failing-first test.
2. Dashboard briefly resets to `Loading(place = null)` after returning from a cache clear — keep the selected place.
3. Settings link-error snackbars queue instead of replacing; 4 dp gap above "Not available in this build."
4. OkHttpClient/Retrofit built on the main thread when the dashboard VM is created (StrictMode ~0.5 s on emulator debug)
   → lazy / background construction (startup).
5. Sanitize fatal-crash messages before Crashlytics can be enabled (`ForecastSnapshot` `require()` includes place names).
6. Dashboard attribution link uses `LocalUriHandler.openUri` (throws without a browser) → guarded open used by Settings.
7. "7 days" header static when the cache holds fewer days → derive from data (plural resource).
8. Wind card shows "Not available" with "Gusts —" underneath → one coherent unavailable state.
Out: new features, visual redesign.

## Acceptance
- [ ] Each item has a regression test where automatable (failing first); goldens re-recorded only for items 3/7/8 with a
      visual diff note.
- [ ] No main-thread network client construction (test or StrictMode evidence).

## Validation
```bash
./gradlew qualityCheck assembleDebug assembleMinifiedSmoke
```

## Commit
`fix(weather): …` per item group
