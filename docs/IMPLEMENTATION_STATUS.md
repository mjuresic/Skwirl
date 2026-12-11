# Implementation status

As of 2026-12-11. Task-level evidence is in [PROGRESS](PROGRESS.md); this page maps it to the SPEC.

## Done

| SPEC area | What ships |
|---|---|
| §5 Weather (P0) | City search with on-device ranking, optional approximate location, current / 24-hour / 7-day forecast, saved and recent places, last place restored, offline-first Room cache with staleness rules and refresh on reconnect. |
| §6 Journey and Smart Departure | Keyless OSRM routing (Mapbox when a token is configured), timed checkpoints, hazard rules for gusts, rain, snow, visibility and freezing, merged hazard zones, an accessible timeline and a MapLibre map, road names and bridges / tunnels, saved trips, departure slider, and Smart Departure ranking 49 half-hour slots with an optional arrival deadline. A labelled offline demo route is the fallback when live services fail. |
| §2 Design | Original visual system with the owner's mascot, native Compose sky scenes, splash and a one-time intro that respects reduced motion; light and dark; phone and expanded layouts. |
| §2.5 Accessibility | Semantics and focus order with tests, ATF checks on the main screens, non-colour hazard encoding, 48 dp targets, a list alternative to every chart, and a 200 % text pass on device ([Accessibility](ACCESSIBILITY.md)). |
| §3 Localisation | English and Croatian, device default with a per-app language picker. |
| §4 Architecture | Pure-Kotlin domain, data behind domain contracts, Hilt, UDF with immutable state, injected `Clock` and dispatchers, typed errors ([Architecture](ARCHITECTURE.md), [ADRs](adr/)). |
| §9 Privacy and observability | Approximate location only, rounded to 0.01° and never logged; Firebase isolated from the default build and opt-in where configured; data sources and what each receives listed in Settings. |
| §10 Quality | `qualityCheck` gate, about 900 JVM tests, 99 Roborazzi goldens verified on Linux CI, instrumented CUJs, release / review / minified-smoke build types, `:benchmark` with Baseline and Startup Profiles. |

## Validation on 2026-12-11

| Check | Result |
|---|---|
| `./gradlew qualityCheck :benchmark:assemble :app:assembleDebugAndroidTest` | exit 0 (900 tests, 5 skipped, 0 failures) |
| Hosted CI (GitHub Actions, Linux) | gate, release builds and screenshot verification green on the integrated branch |
| Connected tests, API 37 emulator | 59 tests; the final run passed all but one flaky language test in `SettingsFlowTest`, fixed and rerun, see [Testing](TESTING.md#recorded-results) |
| Minified smoke (`MinifiedSmokeInstrumentation`) | `smoke=PASS` |
| Release manifest | permissions: coarse location, network state, internet; the launcher activity is the only exported component without a permission guard; cleartext forbidden |
| Secrets scan of the full Git history | no tokens, keys, `google-services.json`, `local.properties` or keystores |

## Not done

| Item | Why |
|---|---|
| API 33 (minSdk) and physical-device runs | No API 33 image or device was available; everything on device ran on an API 37 emulator. |
| TalkBack, Switch Access, Voice Access by a person | Automated checks and the 200 % pass do not replace them; the checklist is in [Accessibility §6](ACCESSIBILITY.md#6-untested-assistive-technology). |
| Live Mapbox routing | Needs the owner's token; the adapter is tested against recorded responses. |
| Firebase Performance traces, R8 mapping upload | Need the owner's Firebase project; Crashlytics delivery is verified. |
| Physical-device performance numbers | Benchmarks run on an emulator only and support no improvement claim ([Performance](PERFORMANCE.md)). |
| Open-source licence screen | Needs a new dependency; the data and asset licences are covered in Settings and [Asset licences](ASSET_LICENSES.md). |

## Deferred by owner decision

- Live Trip Guard and deterministic replay (SPEC §7, G-001 – G-007).
- Optional integrations (SPEC §8, X-001 – X-006).
- Detekt 2.x, until a stable release supports AGP 9 built-in Kotlin (T-013).
