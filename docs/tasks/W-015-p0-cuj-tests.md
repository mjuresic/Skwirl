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
- [x] No `Thread.sleep`, no live network, no real date dependency.
- [x] Results recorded with device/API; API 33 run recorded or "not run: no API 33 image".

## Tests
The CUJs themselves.

All three run through `:app`'s existing Hilt runner. The app uses its Room repositories with a fresh in-memory
database per test, fixture Open-Meteo responses, a controlled clock, and fake connectivity and location. The offline
journey seeds Room through the normal search and forecast load, closes and relaunches the activity, then verifies
refresh on reconnect. The permission journey clears Android's denial flags before and after the test and checks the
real permission dialog and app details screen. Selectors use Compose semantics and system resource IDs.

## Validation
```bash
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest :feature:weather:connectedDebugAndroidTest
./gradlew qualityCheck assembleDebug
```

- Pixel_7_Pro (`emulator-5554`), API 37 — `:app` 12/12 passed, including all three CUJs. `:feature:weather` 29/29 passed.
- API 33 — not run: no API 33 image.
- `qualityCheck assembleDebug` — `BUILD SUCCESSFUL in 33s`. Roborazzi verification passed on the preceding run
  and was up to date on the final run. The goldens were not re-recorded.

## Commit
`test(ui): cover critical weather journeys`
