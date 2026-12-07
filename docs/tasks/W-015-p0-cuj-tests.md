# W-015 — P0 Critical User Journey tests
P0 · M1 · test
SPEC: §10.1 (intro, CUJs 1–3, para "Use stable semantic selectors")   Depends on: W-013, W-014   ADRs: —

## Goal
End-to-end instrumented CUJs on deterministic fixtures.

## Scope
In: test DI (Hilt test modules) with fixture API/fake clock/fake location; CUJs `SearchCityAndReadForecast`,
`RestoreCachedForecastOffline`, `LocationPermissionDenied` (UI Automator for system dialog); test tags exposed to UI Automator
(`testTagsAsResourceId`) only where needed; optional Gradle Managed Device (API 33 + latest) definition; optional CI workflow
for emulator tests if runnable.
Out: live network.

## Acceptance
- [ ] No `Thread.sleep`, no live network, no real date dependency.
- [ ] Results recorded with device/API; API 33 run recorded or "not run: no API 33 image".

## Tests
The CUJs themselves.

## Validation
```bash
$ANDROID_HOME/emulator/emulator -avd Pixel_7_Pro -no-snapshot -no-window &   # or GMD
./gradlew :app:connectedDebugAndroidTest   # or :app:<gmd>DebugAndroidTest
```

## Commit
`test(ui): cover critical weather journeys`
