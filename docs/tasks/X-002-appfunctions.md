# X-002 — AppFunctions read-only adapter (optional, preferred P2)
P2 · M5 · experiment
SPEC: §8.1, §10 A1; https://developer.android.com/ai/appfunctions   Depends on: G-007   ADRs: new ADR "optional AI/agent integration"

## Goal
Typed read-only functions (`searchLocations`, `getWeather`, `evaluateRouteWeather`, `findOptimalDeparture`, `getTripStatus`)
reusing domain contracts.

## Scope
In: AppFunctions 1.0.0 (verify), argument validation, no private history/location exposure by default, no tracking start,
test with official tooling/ADB per current docs, demo instructions, supported-device report.
Out: dependency on Gemini assistant availability.

## Acceptance
- [ ] Discovery/execution evidence recorded or "not run: <reason>"; no fake capability claims.

## Tests
Unit tests for function adapters; tooling-based execution test if available.

## Validation
```bash
./gradlew qualityCheck assembleDebug
```

## Commit
`feat(platform): expose read-only AppFunctions`
