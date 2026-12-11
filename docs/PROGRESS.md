# Progress

The status of every task in [PLAN](PLAN.md), updated in the same commit as the work. Statuses: `todo`, `in-progress`,
`done (date)`, `partial`, `deferred (reason)`. Evidence is what was actually run; anything not run says so. The
detailed per-run notes (writer, reviewer, rounds) live in Git history: `git log -p -- docs/PROGRESS.md`.

## Where things stand — 2026-12-11

- **Weather (P0)** is complete: city search, optional approximate location, current / hourly / 7-day forecast, saved
  and recent places, offline-first Room cache with staleness rules, English and Croatian, original design with the
  owner's mascot, deterministic screenshot tests, and CI.
- **Journey Planner and Smart Departure** are on by default: keyless OSRM routing (Mapbox when a token is configured),
  timed checkpoints with forecast hazards, MapLibre map, road names and status, saved trips, 49-slot departure ranking.
- **Live Trip Guard** (SPEC §7) and the optional P2/P3 integrations are deferred by owner decision.
- Every change on `main` passed `./gradlew qualityCheck` (Spotless, Android Lint debug + release, Detekt, unit and
  Robolectric tests, Kover) and the hosted CI workflow, which also verifies the Roborazzi goldens on Linux.

### Open items

| Item | Status | Notes |
|---|---|---|
| Assistive technology by a person (TalkBack, Switch Access, D-pad) | not run | ATF checks, semantics tests and a 200 % text pass on device are done (Q-003); see [ACCESSIBILITY](ACCESSIBILITY.md). |
| API 33 run (minSdk) | not run | Only an API 37 emulator image is installed; no physical device. |
| Live Mapbox routing | needs owner token | Keyless OSRM and the offline demo cover every clone (ADR-0013, ADR-0014). |
| Firebase Performance traces, R8 mapping upload | owner project | Crashlytics delivery verified with the owner's project (Q-005). |
| Release-candidate performance numbers | emulator only | Benchmarks and Baseline Profile ship; physical-device numbers are not claimed ([PERFORMANCE](PERFORMANCE.md)). |
| Detekt 2.x | T-013 | Waits for a stable release that supports AGP 9 built-in Kotlin. |
| `SettingsFlowTest` language test | flaky | Races the locale recreation; the wait was hardened on 2026-12-11 and it passed 7 of 8 runs, one hung under Gradle with no cause found ([TESTING](TESTING.md#recorded-results)). |

## How the work was organised

One human owner set scope, approved merges and pushes, and reviewed the APK by hand. An AI lead agent planned tasks
from SPEC, dispatched writers and integrated their work. Writers (Claude, Codex, Gemini via Antigravity) worked in
isolated Git worktrees on one task each, never committed, and returned a structured result. Every significant change
was reviewed read-only by a model from a **different provider**; the lead re-ran the gate, fixed or re-dispatched the
findings, and committed with an `Implemented-by:` trailer. Interrupted runs resumed from a written checkpoint, on another
provider when needed. The protocol, its validation drills (S-001 – S-008) and the routing rules are in
[AGENT_WORKFLOW](AGENT_WORKFLOW.md) and [ADR-0007](adr/0007-multi-provider-orchestration.md).

## Task status

### Squad setup

| ID | Status | Evidence |
|---|---|---|
| S-001 | done (2026-12-07) | Claude Code, Codex and Antigravity CLIs signed in with subscriptions only; no API keys in the environment. |
| S-002 | done (2026-12-07) | Android CLI and the official `android-cli` and `agp-9-upgrade` skills installed; every project skill discovered by each provider. |
| S-003 | done (2026-12-07) | Mobbin MCP verified from Claude; Lottie MCP checked in D-004 and not needed. |
| S-004 | done (2026-12-07) | A read-only brief returned schema-valid results from all three providers; schema portability fix in `templates/SCHEMAS.md`. |
| S-005 | done (2026-12-07) | Claude did step 1 and checkpointed; Codex resumed from the checkpoint alone and did step 2 without duplication. |
| S-006 | done (2026-12-07) | Two writers in parallel worktrees, `main` untouched. Finding: workers don't commit, the lead does. |
| S-007 | done (2026-12-07) | A seeded off-by-one and a false "tests pass" claim: both reviewers returned `request_changes` naming the two defects; read-only modes blocked writes. |
| S-008 | done (2026-12-07) | Writer killed mid-run after its checkpoint; another provider finished steps 2–5 with no duplicates. |
| S-009 | deferred | Retrospective on the squad protocol; superseded by running it in T3 Code. |

### Foundation

| ID | Status | Evidence |
|---|---|---|
| T-001 | done (2026-12-07) | Template import, hardened `.gitignore`, SPEC and planning docs; no secrets tracked. |
| T-002 | done (2026-12-07) | Kotlin 2.5.0, JDK 17 toolchain, compileSdk 37.1 / target 37 / minSdk 33. Clean debug and release build, tests and lint pass. |
| T-003 | done (2026-12-07) | Spotless + ktlint + Compose rules for Kotlin and KTS (ADR-0005). |
| T-004 | done (2026-12-07) | Android Lint gate on debug and release, no baseline; a planted unused string fails the build. |
| T-005 | done (2026-12-07) | Detekt 1.23.8 with Compose rules, no baseline; planted violations fail. No type resolution on Kotlin 2.5 (ADR-0005). |
| T-006 | done (2026-12-07) | coroutines-test, Turbine, AndroidX Test, Kover; root `qualityCheck`. |
| T-007 | done (2026-12-07) | `build-logic` conventions; `:core:domain` (pure JVM), `:core:data`, `:core:designsystem`, `:core:testing`, `:feature:weather` (ADR-0002). |
| T-008 | done (2026-12-07) | Hilt + KSP, injected `Clock` and dispatchers; StrictMode and LeakCanary in debug only (none in the release dex). |
| T-009 | done (2026-12-08) | Firebase Crashlytics / Performance applied only when a config file exists; otherwise a no-op `Diagnostics` and nothing Firebase on the classpath (ADR-0006). |
| T-010 | done (2026-12-08) | R8 + resource shrinking (release 4.6 → 2.6 MB), `review` build type, cleartext forbidden, `minifiedSmoke` self-test of the minified Hilt graph. |
| T-011 | done (2026-12-09) | GitHub Actions pinned by SHA, wrapper validation, fails if a Firebase config is committed, `qualityCheck` + release + `minifiedSmoke`; Renovate with a 14-day minimum age. |
| T-012 | done (2026-12-07) | Gradle wrapper 9.9.3 with a pinned distribution checksum. |
| T-013 | todo | Detekt 2.x once a stable release supports AGP 9 built-in Kotlin. |
| T-014 | done (2026-12-08) | KSP 2.3.15 incremental failure reproduced (google/ksp#3334); build-logic deletes the empty output directory that triggers it. Removal condition in ADR-0002. |

### Design

| ID | Status | Evidence |
|---|---|---|
| D-001 | done (2026-12-07) | RainViewer research: 14 sourced observations and API terms ([DESIGN_RESEARCH](DESIGN_RESEARCH.md)). |
| D-002 | done (2026-12-07) | 15 Mobbin queries, 38 cited references across 9 areas. |
| D-003 | done (2026-12-07) | [SCREENS](design/SCREENS.md) and [TOKENS](design/TOKENS.md): light and dark roles; hazard levels as icon + word + colour; `contrast.py` checks every pair. |
| D-004 | done for P0 (2026-12-08) | [MOTION](design/MOTION.md); native Compose motion only, no Lottie dependency. |
| D-005 | done (2026-12-09) | Adaptive and themed launcher icon, platform splash; replaced by the owner's mascot in V-001. |
| D-006 | done (2026-12-07) | [ACCESSIBILITY](ACCESSIBILITY.md) checklist, test methods and matrix. |

### Weather (P0)

| ID | Status | Evidence |
|---|---|---|
| W-001 | done (2026-12-07) | Pure-Kotlin weather and place model, all WMO codes, freshness policy, typed errors; DST tests for Zagreb and Lord Howe (ADR-0008). |
| W-002 | done (2026-12-07) | Open-Meteo forecast client: UTC instants, nulls kept, mismatched arrays dropped per variable, typed errors incl. 429 Retry-After, cancellation propagated (ADR-0009). |
| W-003 | done (2026-12-08) | Open-Meteo geocoding with same-name disambiguation; the query is never logged. |
| W-004 | done (2026-12-08) | Room cache: normalised tables, transactional replace, coverage checked on read, LRU of 20 places + 7-day age (ADR-0011). |
| W-005 | done (2026-12-08) | Offline-first repository: the cache is the single source of truth, one in-flight refresh per place, 429 hold, partial-forecast protection. |
| W-006 | done (2026-12-07) | Design system: tokens as Material 3 schemes, components, original weather and hazard icons. |
| W-007 | done (2026-12-08) | Navigation 3 shell, back stack saved per destination, adaptive bar / rail, edge-to-edge, predictive back (ADR-0010). |
| W-008 | done (2026-12-08) | Dashboard view model: immutable state, next 24 h in the place's zone, 7 local days, restored after process death. |
| W-009 | done (2026-12-08) | Weather home: condition × day/night atmosphere, hourly curve with a list alternative, 7-day ranges, details, every state; adaptive layouts. |
| W-010 | done (2026-12-08) | Search view model: debounce, request generations, explicit selection; six review rounds on race conditions, each with tests. |
| W-011 | done (2026-12-08) | Accessible search screen; focus returns to the opener. |
| W-012 | done (2026-12-08) | Saved places and recents in Room (schema 2 with a tested migration); undo restores the position. |
| W-013 | done (2026-12-08) | Optional "Use my location": platform `LocationManager`, rounded to 0.01°, never logged or saved; denial handled without a prompt loop. |
| W-014 | done (2026-12-08) | Network monitor, stale / offline banner with the cache age, refresh on reconnect. |
| W-015 | done (2026-12-09) | Three instrumented CUJs on fixtures (search → forecast, offline relaunch, location denial). API 37: app 13/13, feature 31/31. |
| W-016 | done (2026-12-09) | Roborazzi goldens: light / dark, compact / expanded, 200 % font (ADR-0004). Linux CI is the golden source. |
| W-017 | done (2026-12-09) | Manual performance traces with fixed names and allow-listed values; revoking consent drops traces. |
| W-018 | done (2026-12-09) | Settings with opt-in diagnostics; trimmed in V-013. |
| W-019 | done with limits (2026-12-09) | Static accessibility audit and fixes with tests; ATF checks on API 37. The hands-on pass is Q-003. |
| W-020 | done with limits (2026-12-11) | README, TESTING and DEMO with app media, refreshed in Q-006; a fresh clone builds with only `sdk.dir`. API 33 is not run. |
| W-021 | done (2026-12-08) | Bundled Fraunces + Inter (OFL), type roles, 16 sky atmospheres, reduced-motion aware. |
| W-022 | done (2026-12-09) | English and Croatian with native per-app language; on API 37 both the in-app selector and Android Settings apply. |
| W-023 | done (2026-12-09) | Defect batch: rate-limit message after clearing the cache, HTTP clients built off the main thread, redacted invariant messages. |
| W-024 | done (2026-12-09) | Decorative mascot on the welcome and empty-search screens. |
| W-025 | done (2026-12-11) | Field report (UK, approximate location): the first three taps failed. Wait 30 s (the platform limit) instead of 10 s, fall back to the newest last known position, accept fixes up to 15 min old; 18 Robolectric tests, cross-provider review approved. Not reproduced on a device. |
| W-026 | done (2026-12-11) | With approximate permission the fused provider runs at low power on Wi-Fi/cell positioning only, so it never answered on the emulator. Every enabled provider is now asked at once and the first usable position wins; 20 Robolectric tests; on emulator-5554 the GPS answered in about 4 s (before: time-out). Not checked on a physical phone; independent review not_run (time). |

### Visual refresh and owner review

| ID | Status | Evidence |
|---|---|---|
| V-001 | done (2026-12-10) | Owner's mascot: nine poses derived by a script from the original sheets, weather-aware pose and remark, Canvas sky scenes that play once. |
| V-002 | done (2026-12-10) | Splash scene and welcome meadow; the exit starts at the first frame. |
| V-003 | done (2026-12-10) | Mascot easter egg: labelled button, polite live region, plays once. |
| V-004 | done (2026-12-10) | Persimmon accent and clearer skies; `contrast.py`: 6434 pairs, 0 failing. |
| V-005 | done (2026-12-10) | 2.3 s skippable launch intro with a glyph-outline wordmark; off with reduced motion and TalkBack. |
| V-006 | done (2026-12-10) | Journey shares the Weather look: sky hero for the worst stretch, arrival time as the hero numeral. |
| V-007 | done (2026-12-10) | MapLibre map on OpenFreeMap with a hazard-coloured route; trip summary. Fixed repeated OSRM vertices. |
| V-008 | done (2026-12-10) | "Along the way" checkpoint strip with one detail card. |
| V-009 | done (2026-12-10) | Map labels for places and temperatures; Smart Departure says "tomorrow". |
| V-010 | done (2026-12-10) | Saved trips in Room (schema 3, auto-migration), undo on remove. |
| V-011 | done (2026-12-10) | Road and nearest town at each checkpoint ("A6 · near Delnice") (ADR-0015). |
| V-012 | done (2026-12-10) | Road status: Mapbox closures when configured, OSM bridges and tunnels via Valhalla; "unknown" is never shown as "none" (ADR-0016). |
| V-013 | done (2026-12-10) | Settings trimmed to Language and About; a Data sources page with the required attributions. |
| V-014 | done (2026-12-10) | Shape-coded risk signs that carry the word, never colour alone. |
| V-015 | done (2026-12-10) | Fatal crashes reach Crashlytics without messages (class names and frames only). |
| R-001 | done (2026-12-11) | Owner's APK review and testers' notes: the offline demo is only a fallback, trips survive process death, "New trip", saved trips always reachable, approximate location only, and smaller fixes. |
| R-002 | done (2026-12-11) | Search results ranked on the device by name match, settlement size and distance; the reference point never leaves the device. |
| R-003 | done (2026-12-11) | Independent principal-level code review. Findings 1–6 fixed in R-001 / R-002. Follow-ups fixed: atomic saved-trip toggle; a failed saved-trips read keeps the last list and retries; map line across the antimeridian; camera fitted once per route; benchmark locale pinned; unused placeholder removed; undo restores a deleted saved trip at its visible position (Codex follow-up review). Item 9 (one persistence path for the Weather selection) deferred: the selection is covered by race tests, and a refactor this late risks more than it saves. `qualityCheck :benchmark:assemble :app:compileDebugAndroidTestKotlin` exit 0. |

### Journey

| ID | Status | Evidence |
|---|---|---|
| J-001 – J-004 | done (2026-12-09) | Route geometry index, timed checkpoints, hazard evaluation and zone merging; RiskProfile v1 (ADR-0012). |
| J-005 | done (2026-12-09) | Mapbox Directions client and offline demo routes (ADR-0013). |
| J-006 | done (2026-12-09) | Batched route forecasts and offline sampling; cancellation-safe 429 hold. |
| J-007 | done (2026-12-09) | Planning use case; offline re-evaluation makes zero provider calls. |
| J-008 | done (2026-12-10) | Localized planner and input restoration; API 37 connected 5/5 with ATF. |
| J-009 | done (2026-12-10) | Accessible checkpoint timeline; API 37 connected 6/6. |
| J-010 | done (2026-12-10) | Route schematic without a token; markers on their own lane at 100 checkpoints. |
| J-011 | done (2026-12-09) | 49 offline departure slots; 100-checkpoint evaluation p95 0.33 ms on the host. |
| J-012 | done (2026-12-10) | Departure controls; a Start / replay race and a date-boundary crash fixed with tests. |
| J-013 | done (2026-12-10) | Smart Departure ranking in the view model, on the injected dispatcher. |
| J-014 | done (2026-12-10) | Map-ready trace; Journey goldens recorded on Linux CI (`84081bf`). Device CUJ not run. |
| J-015 | done (2026-12-10) | Keyless OSRM routing for any two places (ADR-0014). |

### Quality and release

| ID | Status | Evidence |
|---|---|---|
| Q-001 – Q-002 | done (2026-12-09) | `:benchmark` module; Baseline and Startup Profiles packaged in release; startup and frame-timing benchmarks. Emulator numbers only ([PERFORMANCE](PERFORMANCE.md)). |
| Q-003 | done with limits (2026-12-11) | 200 % text pass on an API 37 emulator, light theme, across Weather and Journey: titles keep words whole (`WholeWordsAutoSize`), route tiles stack, checkpoint chips widen with the text, Smart Departure badges move under the times; covered by Robolectric layout tests. Not covered: a person using TalkBack / Switch Access, dark theme at 200 %, largest display size, API 33. |
| Q-004 | done with limits (2026-12-11) | Merged manifest audited: MapLibre's fine-location and Wi-Fi-state permissions removed, so the release asks for coarse location, network state and internet only; lint debug + release exit 0; review build draws the map on API 37. Secrets scan of the whole history clean. Minified smoke `smoke=PASS`. The open-source licence screen is deferred: it needs a new dependency (owner approval); data and asset licences are covered in Settings and ASSET_LICENSES. |
| Q-005 | in-progress | Crashlytics delivery verified with the owner's project; Performance traces and mapping upload pending. |
| Q-006 | done (2026-12-11) | README, ARCHITECTURE module graph, TESTING, DEMO (Journey section), IMPLEMENTATION_STATUS and ACCESSIBILITY rewritten for a reviewer. Also fixed: the instrumented Weather journeys test graph lacked the saved-trips binding since V-010 (Hilt failed at test build time, which `compileDebugAndroidTestKotlin` does not run); the Journey hero's actions wrapped under the mascot; the planner set no text colour of its own, so outside the app scaffold its headings were black on the dark sheet. Instrumented tests repaired: the trip CUJ waits for the plan and drags the departure slider from its thumb; the Smart Departure test expects tomorrow's label for a late-evening sample. Connected run on API 37: 59/59 (app 14, weather 31, journey 10, design system 4) after one flaky ATF contrast result in the place picker that passed on three reruns. |
| G-001 – G-007 | deferred (owner, 2026-12-09) | Live Trip Guard and replay: optional backlog. |
| X-001 – X-006 | deferred (owner, 2026-12-09) | Optional integrations. |

## Decisions log

Newest first. Decisions with alternatives worth recording are ADRs in [`docs/adr/`](adr/).

- **2026-12-11 — Reader docs are separate from process records.** [`docs/README.md`](README.md) lists what a reviewer
  should read (how it was built, decisions, tech stack, architecture, AI workflow) apart from the files that exist for
  the agents (this file, PLAN, `tasks/`, `.agents/`). Build variants moved from the README to [BUILD](BUILD.md).
- **2026-12-11 — Approximate location only.** The app declares `ACCESS_COARSE_LOCATION` only; a weather place is a
  town. SPEC §7 lists fine location for the deferred Trip Guard service, which would add it back with its own rationale.
- **2026-12-11 — The offline demo is a fallback, never the route.** Live providers are tried first; the demo is used,
  and labelled, only when they fail offline.
- **2026-12-11 — Restore re-plans.** After process death an unstarted trip is planned again from its inputs; a started
  trip keeps its departure time. Plans are not persisted.
- **2026-12-11 — Search ranks on the device.** Open-Meteo has no proximity parameter, and the reference point stays local.
- **2026-12-10 — Settings keeps Language and About.** Clear actions removed (deviation from SPEC §9): recents are
  cleared in search, the forecast cache evicts itself, Android "Clear storage" removes everything. Diagnostics stay
  opt-in and appear only in builds with Firebase.
- **2026-12-10 — Journey on by default** for the submission; `-Pskwirl.journey=false` gives the Weather-only build.
- **2026-12-10 — Keyless map and routing.** MapLibre + OpenFreeMap and OSRM, so every clone shows a real map without a
  token; Mapbox stays the configured path (ADR-0014, deviation from SPEC's Mapbox-only wording).
- **2026-12-10 — Linux CI is the golden source** for screenshots; macOS antialiasing differs on curved edges. No
  tolerance added (ADR-0004 addendum).
- **2026-12-10 — Native Compose motion only.** Splash, intro and sky scenes are Canvas code that plays once
  (WCAG 2.2.2); no Lottie or AGSL.
- **2026-12-09 — Scope.** Trip Guard (G-001 – G-007) and optional integrations deferred; the Journey checkpoint (J-014)
  replaces the full P1 gate. English + Croatian promoted to P0.
- **2026-12-08 — Location via the platform `LocationManager`**, not Fused: no Play services dependency.
- **2026-12-08 — Location privacy.** Fixes are rounded to 0.01° in the adapter, never logged, and kept out of recents and
  saved places.
- **2026-12-08 — Every user-facing string in resources** from the start, so localisation was translation only.
- **2026-12-08 — Compound clickables** with a custom spoken label use `clearAndSetSemantics`, so TalkBack reads them once.
- **2026-12-07 — Open-Meteo free tier** for the showcase (ADR-0009), with attribution wherever forecast data appears.
- **2026-12-07 — Hilt on Kotlin 2.5** needs a `kotlin-metadata-jvm` constraint on KSP classpaths until google/dagger#5415
  ships (ADR-0002).
- **2026-12-07 — Squad protocol over official CLIs**, no orchestration framework (ADR-0007); T3 Code orchestrates, the
  CLI workflow is the fallback. Workers never commit; only the lead writes this file.
- **2026-12-07 — Design.** Brand palette with dynamic colour off; stale banner after 15 min (current) / 60 min (forecast).

## Handoff

- Start here, then the task file in `docs/tasks/`, then only the SPEC sections it lists.
- Local gate: `./gradlew qualityCheck :app:assembleDebugAndroidTest` (add `-Pskwirl.disableFirebase=true` when a local
  Firebase config exists). Assembling the test APK runs Hilt's test graph, which compiling the test sources alone does not.
  Screenshots are verified on CI. To record goldens, push a `screenshots/<name>` branch and commit the images from the
  `quality-reports` artifact (`build/outputs/roborazzi/recorded`).
- Debug builds have two launcher activities (LeakCanary): launch with `--activity .MainActivity`.
- A checkout older than `0e0857c` (the KSP fix, T-014) may need one `./gradlew clean`.
