# W-026 — "Use my location" never answers where Wi-Fi and cell positioning are off
P0 · defect (found on the emulator 2026-12-11)   Depends on: W-025   ADRs: —

## Report
On the emulator, "Use my location" always ended with "Couldn't find your location in time." with approximate
permission granted, also after W-025.

## Cause (from `dumpsys location` on the emulator)
- Skwirl asked only the first enabled provider, the fused one. With approximate permission the platform runs that
  request at `LOW_POWER`, which the fused provider serves from Wi-Fi and cell positioning only; the GPS is not started.
- The emulator has no network provider (and phones can have Wi-Fi and cell positioning switched off), so the request
  never got a position, and the last known positions were days old.

## Scope
In `PlatformLocationProvider` only: ask every enabled provider at once within the same 30 s; the first usable
position wins and the other requests are cancelled. A provider that gives up or answers with a too-old position does
not end the search. The last known fallback, coarsening, ages and messages are unchanged.

Out: fine location, Play services, changes to the screen or its strings.

## Acceptance
- [x] Every enabled provider is asked; the first usable answer wins and cancels the others.
- [x] A provider giving up or answering with an old position leaves the others to answer; the time-out stays 30 s.
- [x] Cancellation and time-out stop every platform request.
- [x] On the emulator (approximate permission, no network provider) "Use my location" shows the town in seconds.

## Validation
`./gradlew qualityCheck`; emulator-5554 (Android 17): before, a time-out after 30 s; after, the GPS answered in about
4 s and the forecast for Zagreb showed (`dumpsys location`: GPS delivered, the fused request was cancelled).
Not checked on a physical phone.

## Commit
`fix(location): ask every enabled provider at once`
