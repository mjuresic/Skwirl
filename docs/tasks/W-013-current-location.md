# W-013 — Current location option with graceful permission handling
P0 · M1 · platform
SPEC: §5.2 last sentences, §10 W3, §10.1 CUJ 3, §9 (privacy)   Depends on: W-012, T-008   ADRs: —

## Goal
Optional "use my location" that never blocks search.

## Scope
In: `LocationProvider` domain contract; platform `LocationManager` adapter (owner decision 2026-12-08; Fused may be added later) (current location, approximate accepted, timeout); permission
request only on explicit tap; rationale; denied/permanently denied → settings link; GPS disabled; revoked at runtime; reverse
lookup to nearest place name (Open-Meteo has no reverse geocoding — verify; fall back to coordinates label "Current location").
Out: background location (forbidden).

## Acceptance
- [ ] Denial never loops prompts; search remains usable.
- [ ] Coordinates never logged.

## Tests
Fake LocationProvider state holder tests (granted/denied/timeout/disabled). UI Automator CUJ in W-015.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(weather): add optional current location`
