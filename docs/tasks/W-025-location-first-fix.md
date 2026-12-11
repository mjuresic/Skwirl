# W-025 — "Use my location" fails on the first tries
P0 · defect (field report 2026-12-11)   Depends on: W-013   ADRs: —

## Report
A tester in North Yorkshire (UK) allowed approximate location, but "Use my location" failed on the first three taps
and worked on the fourth. Not reproduced: the tester's device and its messages are not available to us.

## Likely cause (from AOSP `LocationProviderManager`, Android 14; the tester's sequence is not verified)
- An approximate-only request runs at `QUALITY_LOW_POWER`; how long the device's provider then takes is device-specific.
- The platform waits up to 30 s for `getCurrentLocation` (`MAX_GET_CURRENT_LOCATION_TIMEOUT_MS`); Skwirl gave up after
  10 s and showed "Couldn't find your location in time."
- A new request is answered at once with a position at most 30 s old (`MAX_CURRENT_LOCATION_AGE_MS`), so once a late
  position arrived, the next tap succeeded at once: the pattern in the report.
- `getLastKnownLocation` was never asked. For approximate-only apps the platform refreshes it at most every 10 minutes
  (`MIN_COARSE_INTERVAL_MS`), which the old 2-minute age limit would have rejected anyway.

## Scope
In `PlatformLocationProvider` only:
- wait up to 30 s, the platform's own limit (the screen shows progress and Cancel; SPEC §3: no short response
  timeouts);
- when no usable position comes back (time-out or `null`), use the newest last known position of the enabled
  providers;
- accept positions up to 15 minutes old, dated when they were taken.

Out: Play services, fine location, background location, changes to the screen or its strings.

## Acceptance
- [x] A time-out or a `null` answer with a recent last known position gives that position, dated correctly.
- [x] A last known position older than 15 minutes is never used; the time-out or unavailable message stays.
- [x] The newest last known position of the enabled providers wins; the platform request is cancelled on time-out.
- [x] Positions are still coarsened and never logged.

## Validation
`./gradlew qualityCheck`; an on-device check on a physical phone with approximate location, when one is available.

## Commit
`fix(location): wait for the platform and fall back to a recent last known position`
