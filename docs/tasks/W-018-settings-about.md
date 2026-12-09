# W-018 — Settings, about and data sources
P0 · M1 · ui
SPEC: §2.4 (screen inventory), §9 (clear history/cache, providers receiving coordinates), §9.1 (telemetry toggle)   Depends on: W-012, T-009   ADRs: 0006

## Goal
Privacy controls and attribution in one place.

## Scope
In: settings screen (from top app bar): telemetry opt-in toggle (off by default, explains Crashlytics/Perf), clear recent
searches, clear cache, data sources + attributions (Open-Meteo, later Mapbox), privacy explainer (which providers receive
coordinates), app version, licences entry (Q-004 fills), reduced-motion in-app preference if needed.
Out: units/localisation selection (optional later).

## Acceptance
- [ ] Toggle actually enables/disables SDK collection (verified via code path test; live verification Q-005).
- [ ] All controls accessible, labelled, ≥48dp.

## Tests
State holder + UI tests; SharedPreferences consent tests (DataStore is not in the catalog).

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(settings): add privacy controls and data source attribution`
