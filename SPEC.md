# Skwirl — Android Weather & Route Intelligence

**Implementation specification for Claude Code** · 2026-12-07  
**Purpose:** Verne Android engineering interview showcase  
**Status:** Proposed requirements, not a claim of implemented functionality

## 0. Read this first — operating contract for Claude Code

Build a small, exceptionally polished native Android product, not a technology catalog. Verne explicitly asks for city search, a useful weather preview, Material guidelines, Kotlin, and evidence of architectural quality, modern Android knowledge, and delivery speed. Everything else is differentiation, not an excuse to compromise the assignment.

- Inspect the repository, existing code, assets, configuration, and Git status before changing anything. Preserve user changes and existing history. Treat this document as the product contract, not permission to overwrite working code.
- Start with a short implementation plan, dependency compatibility audit, design research, and a vertical slice. Maintain `docs/IMPLEMENTATION_STATUS.md` with completed work, remaining work, validation results, blockers and deferred features. Update it per milestone; do not create a commit per status update.
- Implement in small, reviewable, independently buildable increments. Run relevant checks before committing. Never claim a test, MCP call, device run, benchmark or build succeeded without actual evidence.
- Prefer official stable libraries, current idiomatic APIs and simple solutions. Do not select alpha versions merely for novelty. Experimental integrations must be isolated and removable.
- Keep the ordinary weather experience excellent even without Mapbox credentials, AI hardware, location permission, or network after cached data exists. A clearly labelled offline demo may use fixtures; never silently substitute fake live data.
- No backend, account system, subscriptions, behavioral analytics SDK, full navigation engine or cloud AI by default. Firebase Crashlytics and Performance Monitoring are explicitly approved for opt-in operational observability only. No copying proprietary UI/assets or scraping restricted data. No secrets in Git.
- When ambiguity is non-blocking, choose a reasonable default and document it. When a provider licence, credential or hardware dependency is unavailable, deliver a graceful fallback and record the limitation. Do not invent tool outputs or API contracts.

## 1. Product and positioning

**Name:** Skwirl. **Mascot:** an expressive little explorer squirrel, with warm orange fur, fluffy tail, tiny acorn cap and yellow backpack if consistent with supplied assets. Use the user's approved mascot artwork when available; do not recreate or replace it without need.

**Tagline (proposed):** Know the weather. Plan the journey.

Three connected experiences:
1. **Weather:** search for a city or use current location; current conditions, 24-hour and seven-day forecast.
2. **Journey:** plan a route, inspect forecast along it at estimated arrival times, and compare departure times.
3. **Trip Guard:** user-started monitoring of upcoming forecast hazards while travelling; replayable interview demo.

The home screen must immediately satisfy the original assignment. Route features should be discoverable but never impede basic weather. This is a forecast-based mobility companion, not navigation, a collision avoidance system, a road-safety certification tool or a representation of Verne's actual vehicle ODD.

### 1.1 Scope gates

| Tier | Scope | Gate |
|---|---|---|
| P0 — assignment | City search, GPS option, current/hourly/daily forecast, cache, loading/error/empty states, original design, accessibility, tests, automated quality gates, configured observability, README, CI | Complete and polish before expanding |
| P1 — signature showcase | Mapbox planning, timed checkpoints, departure slider, deterministic hazard engine, Smart Departure, live foreground trip guard, deterministic replay, accessible adaptive UI | Ship only after P0 is robust |
| P2 — selected platform differentiation | Live Updates fallback, voice/TTS, AppFunctions, lightweight AGSL or Lottie motion, official warnings if permitted | Choose a small coherent subset; prioritize Live Updates and AppFunctions |
| P3 — stretch | On-device natural language agent, radar, alternative routes, Glance widget, camera links | Only if previous tiers are finished; no blockers introduced into core |

**Owner scope decision 2026-12-09:** the live foreground trip guard and deterministic replay (§7) are deferred to the optional backlog for the December 11 submission. P1 delivery is the Journey Planner + Smart Departure slice, closed by a Journey checkpoint (J-014); the full P1 gate is not claimed. Essential Lottie/motion is part of P0 visual quality.

**Owner delivery decision 2026-12-09:** Weather P0 is the highest priority for Friday, December 11, end of day Zagreb time. Journey Planner and Smart Departure may proceed while owner-dependent P0 validation is pending. Keep unfinished Journey off through `JOURNEY_ENABLED`. Replace provisional mascot artwork with the official owner-supplied illustrations and use their expressions to refine the Weather visual identity.

P0 is the contractual minimum. P1 is the intended differentiator, not a promise to ship every stretch feature. Benchmarking, accessibility, tests, documentation and Git hygiene apply across tiers, not as optional features.

## 2. Research and design workflow

### 2.1 Competitive research — RainViewer

Study https://www.rainviewer.com/ and https://www.rainviewer.com/features.html before designing. Learn from its radar-first interaction, temporal playback, location selection, forecast hierarchy, weather legends, alerts, map controls, and handling of complex weather information. Distinguish observed radar from forecast and nowcast. Record concrete observations, source URLs, dates, and what Skwirl adopts or deliberately rejects in `docs/DESIGN_RESEARCH.md`. Also examine a small number of high-quality weather, mapping and travel products using Mobbin.

RainViewer is a product reference, not a requirement to use its API or clone its UI. Its radar API is optional; verify its current terms, coverage, quotas, attribution and permitted caching before implementation: https://www.rainviewer.com/api.html and https://www.rainviewer.com/terms.html. Never use competitor screenshots or brand assets in shipped UI.

### 2.2 Mandatory Mobbin MCP workflow

If Mobbin MCP is configured in Claude Code, discover its actual tools and use them before building screens. Search for weather dashboards, hourly forecast, map/bottom sheet, city search, journey timelines, alerts, and adaptive layouts. Examine relevant screens and flows, not merely thumbnails. Record actual references and actionable design principles. Produce a small screen inventory and wireframe-level decisions before implementing UI. Use references for patterns, not pixel-for-pixel reproduction. If MCP is unavailable or authentication fails, explicitly log the blocker, use public permitted references, and continue; do not pretend it was used.

### 2.3 Optional Lottie MCP

Discover the configured Lottie MCP and use it only if it can help source or create suitable licensed motion assets. Verify asset licence, attribution, file size, offline packaging, Android compatibility, and animation performance. Record provenance in `docs/ASSET_LICENSES.md`. Prefer existing approved squirrel assets and minimal native Compose motion; static vector fallback always available. Do not add a Lottie dependency for one trivial animation. No perpetual animation when offscreen; respect system animation settings and provide reduced-motion alternatives.

### 2.4 Design direction

Premium weather utility meets friendly explorer identity. Not a children's app. Warm squirrel/acorn accent against deep ink/slate backgrounds, legible weather typography, carefully controlled semantic hazard colors, light theme as a first-class experience. Material 3 Expressive where stable and appropriate; design tokens for color, spacing, type, shape and motion. Avoid a wall of identical cards, excessive glass blur, unnecessary gradients or arbitrary iconography. Mascot is a small contextual character (welcome, empty search, weather mood), not a distracting driver alert. Original app icon and launcher assets. Use vector weather icons or appropriately licensed assets. English and Croatian are required. Follow the device language by default, fall back to English, and support native Android per-app language selection. Localize strings, units, numbers, dates and plurals. Use lightweight native Compose weather animation where practical, honoring reduced motion.

Screen inventory: Weather home, search/results, saved places, journey map with route input and departure sheet, trip guard active view, settings/about/data sources. Prefer dialogs/sheets for small tasks; avoid needless destinations. Two top-level destinations Weather/Journey; live guard is journey state. Compact phones use bottom navigation; larger widths use adaptive rail/list-detail or map/detail arrangement if justified. Handle edge-to-edge, insets, keyboard, rotation, resizing and process recreation.

Accessibility: TalkBack semantics and logical traversal, 48dp touch targets, text scaling without clipping, sufficient contrast, semantic labels on charts and map segments, equivalent list/timeline for map-only information, no color-only severity encoding, reduced motion. Provide realistic previews for every major screen state. Test dark/light and compact/expanded layouts.

### 2.5 Accessibility — first-class product requirement (P0)

Accessibility is a deliberate professional differentiator for this interview, not a final polish task. Apply Android accessibility guidance and relevant WCAG 2.2 AA criteria as engineering targets, without claiming formal conformance or certification. Every core workflow must be usable without relying on sight, precise gestures, audio or color alone. Build accessibility into the design system and every feature acceptance check.

- TalkBack: meaningful roles, headings, state descriptions, logical focus and reading order, sensible grouping, descriptive action labels and localized content descriptions for meaningful icons; decorative mascot and weather artwork must not create redundant focus stops. Never read every visual element separately if a concise grouped summary works better. Announce loading completion, errors and important updates politely; do not announce every slider tick or GPS change. Preserve focus during refresh, navigation and sheet transitions where possible.
- Text and display: support system font scaling up to 200% and large display size; allow content to reflow and scroll rather than clamp font scale. No clipped temperatures, labels or alerts. Verify dark and light themes, high contrast, and color vision deficiencies. Aim for contrast ratios of at least 4.5:1 for normal text and 3:1 for large text and meaningful controls/graphics where applicable.
- Motor accessibility: minimum 48dp touch targets, generous spacing, no drag-only operations, no gesture-only hidden features. Support keyboard/D-pad focus, Switch Access or equivalent switch navigation, and external input where practical. Do not impose short response timeouts.
- Weather charts: expose concise summaries and an accessible hour-by-hour list with units, times and missing-data descriptions. Temperature range bars must have a textual equivalent. Distinguish forecast from observed data.
- Journey map: provide a fully usable alternative timeline/list of checkpoints, risk reasons, ETA, distance and weather; users must be able to plan, inspect, adjust and start/stop a journey without interacting with map pins or color-coded polylines. Hazard categories use text and icons as well as color, including UNKNOWN.
- Departure slider: expose range, selected time and accessibility actions; provide discrete accessible earlier/later buttons or a time picker and a recommended-departure action. Do not require precise dragging. Announce final selection and a concise risk summary rather than flooding accessibility services.
- Trip Guard: alerts convey equivalent information in text, optionally sound, vibration and TTS; do not require hearing or looking at a moving map. Respect notification settings and user preferences. Avoid attention-demanding interactions while travelling.
- Motion: respect system animator duration scale and offer a reduced-motion/static experience; no flashing, essential information encoded only in animation, or continuous decorative motion in accessibility mode. Pause decorative animation when offscreen/backgrounded.
- Test real Compose semantics using accessibility checks, inspect previews with Android Studio UI Check, use Accessibility Scanner where available, and manually exercise TalkBack and large fonts. Automated scans complement rather than replace manual validation. Include keyboard/D-pad and switch navigation checks where available.
- Document accessible alternatives, test devices, exact checks, findings and fixes in `docs/ACCESSIBILITY.md`. Include an interview demo that searches a city, explores the hourly forecast and changes a journey departure without relying on vision or map gestures. Document untested assistive technologies honestly.

## 3. Android technology policy

Use official release notes to resolve exact compatible versions at implementation time. The following are verified reference points on 2026-12-07, not a full tested version matrix: Navigation 3 stable 1.2.2; Material 3 Adaptive stable 1.3.0; AndroidX stable index lists AppFunctions 1.0.0. Gemini integration remains gated by developer preview access; ML Kit GenAI Agent API documentation describes a developer preview. Do not equate library stability with broad hardware or assistant availability.

- Kotlin 2.x latest compatible stable, K2, current stable Android Gradle Plugin and Gradle wrapper, JDK as required by AGP; Java toolchain explicit. Use Gradle Kotlin DSL, version catalog, Compose BOM where appropriate, KSP for supported processors, no dynamic dependency versions. Record exact SDK/toolchain decisions in ADR.
- **Minimum SDK: 33 (Android 13), explicitly selected by the project owner.** This deliberately prioritizes modern Android capabilities, native GPU-accelerated animations, maintainability and development velocity. Do not lower it. Use the latest stable Android compileSdk and targetSdk supported by the selected toolchain. Gate platform-specific features at runtime. Edge-to-edge and predictive back. No preview SDK requirement for core.
- Native Jetpack Compose, Material 3 / Expressive stable components, Navigation 3, lifecycle-aware `collectAsStateWithLifecycle`, typed navigation keys and saved state; adaptive layouts via Material 3 Adaptive where valuable.
- Hilt DI; Coroutines and Flow; Retrofit + OkHttp + Kotlinx Serialization; Room; DataStore; Fused Location Provider; Mapbox Maps SDK v11 or newer compatible stable Compose integration, Directions REST API. Choose Open-Meteo geocoding for cities by default to avoid unnecessary Mapbox search dependency; Mapbox geocoding optional for route inputs where address precision is needed and terms allow.
- Modern notifications: foreground location service, AndroidX notification compatibility, optional progress-centric Live Updates on supported versions; fallback to ordinary persistent notification. WorkManager only for genuinely deferrable work, not live GPS or exact timers.
- `java.time` for instants/durations/zones; immutable models; structured concurrency; injected clock and dispatchers where needed. Baseline Profile and Macrobenchmark for meaningful critical journeys; screenshot tests via compatible stable tooling, Compose UI tests, Android lint. Prefer proven libraries over home-grown infrastructure.
- AGSL RuntimeShader is available at minSdk 33; use only if it enhances a screen and performs well; provide static/reduced-motion fallback. AppFunctions and on-device ML are optional isolated adapters, not architecture foundations.

References: https://developer.android.com/jetpack/androidx/versions/stable-channel ; https://developer.android.com/jetpack/androidx/releases/navigation3 ; https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive ; https://developer.android.com/ai/appfunctions ; https://developer.android.com/develop/ui/views/notifications/live-update . Verify Mapbox, Open-Meteo, Android SDK and ML Kit docs separately before use.

### 3.1 Engineering toolchain and production observability

Configure Android Lint, Detekt (subject to verified compatibility), Spotless with ktlint, shared `.editorconfig`, Kover coverage, Firebase Crashlytics and Firebase Performance Monitoring using Firebase BoM and current main SDKs, debug-only LeakCanary and StrictMode, R8 code/resource shrinking, Baseline Profiles and Startup Profiles, Macrobenchmark, Compose screenshot and accessibility tests, and CI. Use Gradle configuration/build caches where verified, Version Catalog, and convention plugins if shared configuration justifies them. Use a single dependency update bot (Renovate preferred, Dependabot acceptable). Consider GitHub CodeQL only if supported by the selected repository/toolchain and it provides useful checks without blocking core work.

Use stable versions and verify plugins against Kotlin/AGP/Gradle/JDK and AGP built-in Kotlin behavior. Do not downgrade the core toolchain or disable modern build capabilities merely to satisfy Detekt, Kover, Firebase plugins or another secondary tool. If incompatibility cannot be resolved with a supported release, record the exact problem, use the remaining checks, and mark the affected integration deferred rather than silently bypassing it. Do not add overlapping formatting rules or redundant monitoring stacks.

## 4. Architecture and code quality

Pragmatic clean architecture with UDF (MVVM/MVI-style), not a custom MVI framework. Start with a modest module graph and split only when boundaries provide testability or independent ownership. Suggested end state:

```text
:app                  # composition root, navigation, DI, service integration
:core:model           # pure Kotlin shared value types, if justified
:core:designsystem    # theme, reusable UI and previews
:core:data            # network, cache, repositories and provider adapters
:core:domain          # pure Kotlin contracts and weather/route/trip algorithms
:feature:weather      # screen and state holder
:feature:journey      # map, planner, departure and trip UI
:benchmark            # separate benchmark/test target when added
```

A smaller initial module structure is acceptable; avoid splitting every use case into a module. Domain must not depend on Android, Retrofit, Room, Mapbox, Compose or AI SDKs. Data implements domain interfaces. UI depends on domain contracts and design system. App wires dependencies. Mapbox renderer and foreground service are platform adapters; keep risk logic out of both. No circular dependencies, god ViewModels, generic BaseUseCase/BaseViewModel, service locators, global mutable state or needless interface-per-class abstractions.

`WeatherRepository`, `RouteRepository`, `LocationProvider`, `Clock`, `TripMonitorEngine`, `HazardEvaluator`, `DepartureOptimizer` have explicit responsibilities. UI state exposes durable loading/content/empty/error/refreshing/stale conditions, immutable state and event methods; transient effects use lifecycle-appropriate delivery rather than replaying navigation or notifications. Use `SavedStateHandle`/navigation state for reconstructable inputs; persist meaningful trip state in Room, not giant Bundles. Room is source of truth for cached forecasts; refresh updates atomically. DTO/entity/domain mappings at boundaries, explicit typed errors, cancellation propagated, bounded retries for transient requests, no catch-all swallowing cancellation. Use dispatcher injection where useful and main-safe repositories.

Document module dependency graph and ADRs for navigation, data caching, provider choice, risk rules, time handling, and optional AI. Include rejected alternatives and cost of decisions. Use descriptive names, focused functions, idiomatic Kotlin, consistent formatting, limited public API, comments for why not what. Keep production code free from demo-only shortcuts.

### 4.1 Automated code quality gates (P0)

- Configure Android Lint across Android modules, Detekt across Kotlin modules with Compose-aware rules, and Spotless/ktlint formatting from M0. Use type-aware analysis where supported. Share `.editorconfig`, lint and Detekt configurations; avoid conflicts between style tools. Exclude generated code where appropriate. No blanket suppressions, disabling checks globally, or unnecessary baselines in greenfield code. Any local suppression requires a narrow scope and documented rationale.
- Fail CI for actionable lint/static-analysis/format violations. Provide one documented aggregate Gradle quality task (for example `qualityCheck`) that runs the actual relevant module tasks. Keep local formatting/check commands discoverable in README. Verify task wiring rather than assuming task names.
- Kover: generate machine-readable and HTML reports for supported JVM tests/modules, especially pure Kotlin algorithms and state transitions. Cover risk branches, unknown/stale data, time arithmetic, failure paths and service state; do not chase an arbitrary repository-wide percentage or exclude code to inflate coverage. Record coverage limitations for instrumented and generated code.
- Use Room schema export and migration tests for any actual schema evolution. Use debug-only StrictMode for main-thread I/O diagnostics and LeakCanary to inspect map, screen and service lifecycle leaks. Use structured, redacted logging; avoid logging coordinates, addresses, tokens or personal data.
- Use configuration cache and build cache only after verifying compatibility; do not hide failures. Measure build or runtime optimization before claiming benefit. Centralize meaningful repeated Gradle configuration; avoid a convention-plugin framework for its own sake.
- R8 and resource shrinking enabled in release; validate a minified release build, mapping files, keep rules, serialization, Mapbox and optional integrations. Provide a locally installable review variant without production signing secrets.
- Use dependency update automation, dependency licence inventory and appropriate dependency verification/security checks. CodeQL is conditional; document if unavailable. No SonarQube, Sentry alongside Crashlytics, Datadog, OpenTelemetry or dedicated infrastructure for this project.

## 5. Weather data and dashboard (P0)

### 5.1 Providers

Open-Meteo forecast `https://api.open-meteo.com/v1/forecast`; geocoding `https://geocoding-api.open-meteo.com/v1/search`. Verify actual response schema, units, forecast limits and terms: https://open-meteo.com/en/docs and https://open-meteo.com/en/terms . Free public access is not a blanket commercial licence; validate interview and any later commercial usage. Attribute sources visibly.

Request current temperature, apparent temperature, humidity, precipitation, weather code, wind speed and gusts; hourly temperature, precipitation probability, precipitation, rain, snowfall, visibility, wind speed/gusts, weather code; daily max/min temperature, precipitation probability max, weather code, sunrise/sunset as useful. Use explicit units (Celsius, km/h, mm, visibility meters; snowfall units per API). Handle nullable fields, unknown weather codes, malformed or partial responses, and array length inconsistencies. Do not substitute zero for missing weather.

Use UTC/epoch-based instant matching for route requests; convert to relevant location zone for display. Daily summaries must respect local calendar days. Never apply device timezone blindly to all cities. Handle DST transitions and differing zones. Validate multi-location response shape; support single object and array where documented. Bound and chunk requests to provider limits. Deduplicate equivalent coordinates; associate results by explicit request/order contract, not rounded returned coordinates alone.

### 5.2 Search

Debounced autocomplete (~300 ms starting point), cancellation of obsolete requests, minimum useful query length, clear button, keyboard actions, disambiguation via city/region/country, recent searches and saved locations. Show loading, empty, retry and offline states. Never silently pick the first ambiguous city. Support Unicode input and Croatian place names. Location permission only on explicit action; accept approximate location and gracefully handle denial, disabled GPS, timeout, and revoked permissions. Default to search or last chosen location; no permission required to use core app.

### 5.3 Dashboard

Hero: city, local time, current temperature, weather condition, feels-like, min/max, source and update timestamp. Hourly: next 24 hours from current time, scrollable and readable, temperature and rain probability; daily: seven local dates, icons, min/max range bars and precipitation probability. Details: humidity, wind/gusts, visibility, sunrise/sunset where available. Saved places and refresh action. Clear cache age and stale indicator; distinguish valid forecast time from retrieval timestamp. No misleading claims of observation when values are model forecasts.

Cache by place/coordinates and request coverage, include retrieval/expiry timestamps; suggested freshness policy 15 min current, 60 min forecast (document adjustable defaults). Keep last usable data on transient errors; show stale age and refresh. Never present expired forecast for a time outside its actual coverage. Bounded cache and retention. Use Room schema export and migration tests; do not destructively migrate production data. Follow provider storage terms.

## 6. Journey planner (P1)

### 6.1 Inputs and map

Origin, optional ordered waypoints with stop durations, destination, departure instant. Validate locations, non-negative bounded stop duration, identical endpoints, request limits and route length. Demo preset Krk → Zagreb using initial coordinates 45.0256,14.5753 and 45.8150,15.9819 (verify display labels; route is illustrative). Mapbox uses longitude,latitude order. Fetch driving route geometry `geometries=geojson&overview=full&annotations=distance,duration` with legs and snapped waypoints; choose driving-traffic only if warranted and available. See https://docs.mapbox.com/api/navigation/directions/ . Respect Mapbox attribution and credential restrictions. No claim of live traffic unless actually provided.

Map shows route, departure/arrival, checkpoints, legend, hazard segments, selected checkpoint detail, fit bounds respecting sheet/insets, user location only with permission. Prefer style layers and GeoJSON sources for scalable segment rendering; avoid one Android view per point. Camera movement should not reset on slider changes. Route summary includes distance, estimated duration, stop time, forecast coverage, data age. Accessible timeline mirrors map data. Cache saved route geometry only if provider terms allow; otherwise save user inputs and refetch.

### 6.2 Pure Kotlin route and ETA engine

Construct a cumulative distance/duration index from validated geometry and leg annotations; check segment counts, zero-length segments and mismatches. Do not assume equal travel time per vertex or use straight-line distance as route length. If annotations are unavailable, use documented leg/step approximation and mark ETA quality degraded. Include origin, destination, stop boundaries and regular checkpoints; baseline sampling every 25–30 km or 15–20 minutes, whichever occurs first; refine around terrain/forecast gradients only within bounded provider budget. Avoid claiming street-level weather precision from coarse models. Interpolate positions and driving duration along segments. Keep route distance and cumulative drive time monotonic.

`checkpointEta = departureInstant + cumulativeDriveDuration + completedStopDurations`.

Represent arrival and departure at stops separately; add stop duration only after arrival; optional stop risk interval. Use map-matched route points and cumulative time, not GPS straight-line distance. Treat all ETAs as estimates. For future departure, current routing duration may be a fixed assumption; do not imply future traffic optimization unless supported.

Fetch forecast for all sampled points covering departure through +24h plus full drive/stops and interpolation margin. At least 48h for typical short routes; compute dynamic coverage and cap to provider horizon. Cache bounded multi-point batches; no requests while dragging slider. Use nearest valid hourly bucket for categorical fields; optionally interpolate continuous fields with documented semantics, never interpolate weather codes or treat accumulated precipitation as instantaneous. For hazards, conservatively preserve relevant adjacent extremes and show forecast resolution. Missing horizon or required fields => UNKNOWN/partial coverage, not green.

### 6.3 Departure slider and Smart Departure

Slider offsets 0–24h in 30-minute increments (49 values), anchored to a captured current instant. On drag recompute ETA, checkpoint forecasts, severity and segment styling from in-memory data. No networking, no blocking main thread, no camera reset; cancel obsolete expensive work and publish latest result only. Display actual departure/arrival date and local time including tomorrow/DST. Explicit refresh re-anchors now and updates data. Initial target: p95 recalculation under 100 ms for a representative 100-checkpoint route, measured in release-like configuration; report measured result, not a fabricated guarantee.

Smart Departure evaluates all 49 slots using same pure evaluator. Rank by known coverage, highest severity, exposure duration/distance and transparent tie-break (earliest feasible departure). Arrival deadline optional; no feasible option should be explicit. Prefer interpretable rank over a misleading probability score. If a 0–100 heuristic is shown, label it a non-validated relative index and explain weights. No guarantee of safe travel. Unknown coverage must not be preferred merely because no hazards are detected. Show best available option, tradeoff, top hazard reasons and alternative times. Do not imply departure optimizer optimizes traffic when route duration is held constant.

### 6.4 Hazard engine

Define `LOW`, `CAUTION`, `HIGH`, `UNKNOWN` with multiple contributing reasons and source/time/coverage metadata. Initial illustrative thresholds (not scientifically validated or Verne ODD): gust >=50 and <=75 km/h caution, >75 high; visibility 300–1000m caution, <300 high; temperature <=2°C caution; <=1°C plus precipitation or freezing-rain code high potential freezing conditions; moderate rain caution, heavy rain/snow high according to documented configurable thresholds. Define exact rain/snow thresholds and units in a versioned `RiskProfile` before coding, test all boundaries. Use WMO codes where applicable. Highest known severity wins; retain missing-data flag even if a known high hazard exists. LOW only when relevant data complete and no rules triggered. Never describe LOW as safe/optimal. Air temperature is not road surface temperature; forecasts are not confirmed road conditions. Explain reasons such as predicted gusts, not invented certainty about ice. No vehicle-specific ODD claim.

Merge adjacent checkpoints into hazard zones with stable IDs/route distances and conservative segment assignment; do not overstate spatial resolution. Keep rule evidence and data freshness separate from severity. Unit tests cover thresholds, missing data, contradictory conditions, and zone grouping.

## 7. Live Trip Guard (P1)

User explicitly starts/stops monitoring while app is visible. Foreground service with location type, persistent notification and stop action. Manifest as appropriate: INTERNET, ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION, FOREGROUND_SERVICE, FOREGROUND_SERVICE_LOCATION, POST_NOTIFICATIONS (runtime on applicable API), optional POST_PROMOTED_NOTIFICATIONS for eligible Live Updates. Do not request background location unless a separately justified requirement truly needs it; no hidden tracking, automatic background starts or bypasses of OS restrictions. Handle permission and notification denial, GPS disabled, service startup restrictions, process death, task dismissal, user stopping service, device reboot and battery restrictions honestly. No automatic reboot restart. Prefer explicit recover/resume after interruption and show monitoring status.

`TripGuardService` is a lifecycle adapter around injected `TripMonitorEngine`. Use location stream with adaptive accuracy/cadence and bounded battery use. Evaluate at most every ~5 min or ~5 km moved, sooner near a risk when justified; separate GPS updates from forecast refresh cadence. Project location onto route polyline using distance and progress continuity to avoid wrong branch on parallel roads/loops; reject poor accuracy or implausible jumps; use off-route threshold/hysteresis. If off-route, mark monitoring degraded and offer replan; don't alert for unrelated route. Look ahead 20–40 km along remaining route (optionally ETA window); use revised ETA from progress and observed delay, not original departure blindly. Skip passed stops/zones; persist active session and notification dedupe keys if appropriate. Forecast refresh bounded by freshness policy, connectivity and rate limits. Stale/unknown coverage explicitly reported, no silent all-clear.

Trigger actionable notifications once per hazard zone and severity escalation, with hysteresis/cooldown and stable identity; do not repeat sound every GPS update. High-priority channel only for meaningful high hazards, caution quieter by default, respect notification preferences and DND. Example: “Forecast ahead: possible freezing precipitation in ~25 km; gusts up to 80 km/h.” No imperative driving manoeuvres. Provide deterministic TTS summary only if user opts in; respect audio focus and avoid intrusive narration. No screen interaction required while driving. Android Live Updates progress display when eligible and enabled by system; ordinary notification fallback, never guarantee promotion. End service and release location/audio resources on stop/arrival.

### 7.1 Deterministic Trip Replay

Must be available as a clearly labelled demo mode (separate source set or explicit build/runtime flag; no accidental live/demo mixing). Inject `LocationProvider`, `WeatherProvider` and clock; production FusedLocation/OpenMeteo adapters and recorded/synthetic replay adapters. Bundled legally redistributable fixtures: route, timestamped coordinates, weather snapshots, hazard zones. Scenario Krk → Zagreb via Gorski kotar where appropriate, winter conditions synthetic and visibly labelled. Playback start/pause/reset and speed control e.g. 1x/10x/30x; same domain engine and dedupe rules as live mode. Optional debug simulate-alert action; replay must demonstrate actual pipeline, not fake notification only. Test missing connectivity, worsening forecast, location drift/off-route, stale data and stop action. Never claim synthetic scenario reflects current weather. Ensure replay works without weather credentials; Mapbox map may require token, provide route timeline or schematic fallback if no map access.

## 8. Selective modern Android integrations (P2/P3)

### 8.1 AppFunctions (preferred optional differentiator)

Expose typed read-only functions such as `searchLocations`, `getWeather`, `evaluateRouteWeather`, `findOptimalDeparture`, `getTripStatus` via Android AppFunctions adapter where platform supports it. Reuse existing domain contracts; validate arguments and enforce permission/data boundaries. Do not expose private location/history by default or start tracking from agent invocation without explicit user consent. Test discovery and execution with officially supported tooling/ADB according to current documentation; Gemini availability requires separate preview onboarding. Provide reproducible demo instructions and report actual supported device. No dependency on assistant integration for normal app.

### 8.2 Voice and on-device intelligence

Optional voice query via platform speech recognizer with keyboard fallback and clear consent; check availability, microphone permission and whether provider sends audio remotely. TTS can read deterministic weather and trip summaries. On supported devices optionally use ML Kit GenAI Prompt/Agent APIs to translate natural language into structured route/weather query or summarize actual domain results. Example: “I need to arrive in Zagreb by noon tomorrow, stopping in Rijeka for 30 minutes.” User confirms parsed itinerary before starting trip. AI is orchestration/presentation only; no invented forecast, risk rules, safety assessment or autonomous side effects. Validate typed tool arguments and output; handle unavailable model, download, timeout, cancellation and unsupported language; deterministic fallback. No cloud API key or backend required. ML Kit Agent API is preview; isolate or defer if incompatible. See https://developer.android.com/ai and current ML Kit GenAI docs.

### 8.3 Official warnings, radar, cameras

If permitted and feasible, integrate MeteoAlarm/CAP or DHMZ official alerts via documented endpoint, attribution and licence. Distinguish official warnings from Skwirl estimates. Intersect alert geometry with route segments AND time validity; handle updates, cancellations, timezone, missing geometry and uncertainty. Do not scrape. Radar optional from RainViewer if allowed; timestamped frame playback, legend, missing coverage, observed versus forecast distinction; bound tile caching and network use. HAK traffic/news/camera integration explicitly deferred unless a documented permitted source exists; official links are sufficient. No scraping HAK or automated camera inference by default. Camera AI cannot establish road safety. Glance widget and alternative-route comparison are stretch only.

## 9. Reliability, security, privacy and delivery

No hardcoded secrets, private tokens, signing keys, credentials, personal GPS traces or proprietary assets in repo/logs. Provide `local.properties.example` or equivalent documented environment setup, gitignore local secrets; Mapbox public runtime token with minimum scopes and restrictions as supported, secret download token only if actually needed and kept outside APK/Git. Do not pretend client tokens are secret. Keep CI secrets in secret store; no token echoing. Validate provider terms including cache/offline, attribution, quotas and commercial use. Use TLS, no cleartext exceptions, minimal permissions, redacted HTTP logging in debug only; release logging avoids coordinates/queries. Location processed locally except necessary provider calls; explain which providers receive coordinates, allow user clear history/cache; no tracking analytics. Only the approved Crashlytics and Performance Monitoring integrations described below; no behavioral analytics. R8/release build and verify keep rules; dependency licence/provenance list, manifest/exported component audit, backup rules for sensitive trip state. Handle 429 Retry-After, timeouts, offline, cancellation, invalid payloads, rate limits and permission loss. Bounded parallelism, no unbounded retries or GPS polling.

### 9.1 Firebase production observability (P0)

Integrate Firebase Crashlytics and Firebase Performance Monitoring as lightweight operational telemetry. Use Firebase BoM and main `firebase-crashlytics` and `firebase-perf` modules (not discontinued standalone KTX modules). Verify Google Services, Crashlytics and Performance Gradle plugin compatibility; network instrumentation requires the appropriate Performance plugin. Keep Firebase outside pure Kotlin domain code. Use a small diagnostics boundary and no-op implementation where useful, not a generalized telemetry framework.

**Crashlytics:** collect fatal crashes, ANRs and actionable unexpected non-fatals only in explicitly configured/consented builds. Do not report expected network/permission failures as crashes. Configure and verify R8 mapping upload for configured release builds; verify a deliberate test crash/non-fatal only in an explicitly enabled test environment, never an exposed production crash button. Record sanitized diagnostic context and verification evidence. Do not enable Analytics simply for breadcrumbs.

**Performance Monitoring:** measure app startup, supported HTTP metrics and a handful of meaningful custom traces: `weather_dashboard_load`, `city_search_response`, `route_plan_load`, `route_weather_evaluation`, `map_ready`, `trip_monitor_initialization`. Define trace start/end, cancellation/error handling and low-cardinality attributes. Use local benchmarks for departure recalculation, slider gestures and recomposition; never emit per-frame/per-GPS traces. Verify automatic network instrumentation and custom traces in a configured Firebase project before claiming success.

**Privacy is a hard gate:** no raw coordinates, city queries, searched addresses, user identifiers, route geometries or credentials in custom keys, logs, trace names or attributes. Automatic HTTP instrumentation may capture URL path information; Mapbox Directions paths can contain coordinates. Audit each monitored endpoint, including third-party SDK traffic, and disable automatic network instrumentation for affected build/configurations if sensitive paths cannot be reliably excluded. Prefer sanitized custom timing traces; do not rely on URL query stripping alone. Document Firebase's data handling, user-facing privacy information, and collection controls. Disable collection by default until the appropriate user choice/configuration; provide a setting to disable telemetry and explain any SDK-specific behavior. No analytics, auth, Firestore, Remote Config, FCM or additional Firebase services unless separately justified.

**Build and test isolation:** the reviewer must be able to build and use Skwirl without creating a Firebase project or supplying `google-services.json`. Provide a tested unconfigured/no-op variant or conditional build wiring; do not just catch runtime initialization failures when a Gradle plugin requires config. Keep local/private project config and credentials out of Git as project policy; document configuration and CI secrets. Disable external telemetry in unit/UI/benchmark/replay fixtures and automated CI. Test both configured and unconfigured build paths where credentials exist. If Firebase project access is unavailable, ship the verified no-op path, document setup and explicitly mark live telemetry verification pending. App functionality never depends on Firebase connectivity.

## 10. Verification and acceptance criteria

Use JUnit (compatible stable), kotlinx-coroutines-test, Turbine where helpful, MockWebServer, Room tests, Compose UI tests and accessibility checks. Prefer real pure Kotlin logic and repository tests over mock-heavy superficial coverage. No fixed arbitrary coverage target; report meaningful Kover coverage and critical branches. CI on PR/push: reproducible Gradle wrapper, lint, Spotless/ktlint formatting and compatible Detekt, Kover reports, JVM tests, debug assemble, release compile/assemble where credentials permit; device tests separately if available. Use pinned action versions and minimal permissions. Credential-free CI must not be dependent on personal local files; implement build configuration/fallback where feasible. Report any checks that cannot run.

| ID | Acceptance test |
|---|---|
| W1 | Search disambiguates cities, cancels stale response, handles no results and network failure. |
| W2 | Forecast shows current, next 24h and seven local dates; correct units, missing values, DST and unknown codes. |
| W3 | Cache renders with age offline; permission denial does not block city search; refresh failure retains data. |
| J1 | Route and stops produce monotonic cumulative ETA; annotation mismatch handled; lon/lat order verified. |
| J2 | All 49 departure slots calculated offline from prefetched horizon; no network calls on drag; stop time and date changes correct. |
| J3 | Risk thresholds, missing/stale data, zone merging and Smart Departure ranking tested with deterministic fixtures. |
| J4 | Map route segments/markers and accessible timeline agree; map credentials missing leads to graceful fallback. |
| T1 | Replay advances actual trip engine; one alert per zone, escalation allowed, passed zones ignored. |
| T2 | Service starts only by user, stop releases resources, denied permissions/off-route/process interruption handled. |
| U1 | Dark/light, compact/expanded, TalkBack, large font and reduced motion verified; major screen states have previews. |
| P1 | Baseline Profile journey and Macrobenchmark startup/scroll/slider as applicable; document device, build, measured values and limits. |
| A1 | Optional AppFunctions validated with supported tooling, AI unavailable fallback works; no fake capability claims. |

Add test cases for midnight/DST, long route beyond forecast horizon, repeated coordinates/zero segments, out-of-order locations, 429, partial batch failure, saved-state restoration and stale cache. Screenshot regression tests for stable dashboard/search/journey states; disable nondeterministic map/animation in screenshot fixtures. Benchmark release-like build on real device/emulator where supported; record baseline vs optimized if measured. Do not invent latency or coverage.

### 10.1 Mandatory test strategy and critical user journeys (CUJs)

Tests are a deliverable, not an optional stretch goal. Implement useful automated tests incrementally, alongside feature commits. The modern approach requested here is **Critical User Journeys (CUJs)**: end-to-end flows automated with Compose UI testing and UI Automator, reused where appropriate for Macrobenchmark and Baseline Profile generation. CUJ is a testing concept, not a separate library. Use the latest compatible stable AndroidX Test/UI Automator APIs; newer preview DSLs may be evaluated only if isolated and justified.

| Layer | Required coverage / tooling |
|---|---|
| Pure Kotlin JVM | JUnit, coroutine test scheduler, Turbine as useful; route geometry/ETA, hazard thresholds, missing/stale values, 49 departure slots, stop durations, DST, alert deduplication and escalation. |
| Data integration | MockWebServer with recorded/synthetic payloads; cancellation, HTTP errors/429, parsing, partial batches, Room atomic writes/cache expiration; Room DAO and migration instrumentation where needed. |
| State holders | Deterministic fake repositories and clock; loading, refresh, search cancellation, cached data, permission denial, process-restorable inputs and error recovery. |
| Compose UI | Semantic assertions and interactions on primary screens; accessibility checks (e.g. `enableAccessibilityChecks()` with compatible Compose testing dependencies), accessible slider alternatives, large text and error/retry states. |
| End-to-end CUJ | Android instrumented tests with UI Automator for app/system interactions, permission dialogs, notifications and process-level flows; use Compose tests for in-app semantics where preferable. |
| Visual regression | Compatible Compose screenshot tooling for deterministic dashboard, search, journey and accessible states; pin fonts, locale, time, theme and animation settings. |
| Performance | Dedicated `:benchmark` (or template-equivalent) module with Macrobenchmark, UI Automator and Baseline Profile generation. Release-like, non-debuggable/profileable target; startup and frame timing metrics. |

**Required functional CUJs** (implement P0 journeys before P1; shipped features require their relevant tests):

1. `SearchCityAndReadForecast`: launch, search a city using deterministic fixture, select result, verify current/hourly/daily forecast, scroll and return.
2. `RestoreCachedForecastOffline`: load a forecast, recreate/relaunch with simulated network failure, verify cached data and stale indicator; refresh and recover.
3. `LocationPermissionDenied`: deny location permission via system dialog; verify search remains usable and no crash/permission loop occurs.
4. `PlanJourneyAndChangeDeparture`: use Krk → Zagreb fixture, inspect route and checkpoint list, adjust departure via slider or accessible controls, verify ETAs/risk changes and zero extra forecast requests during drag. Map network rendering may be replaced by a clearly identified test adapter; separately smoke-test actual Mapbox on a configured device.
5. `ReplayTripAndReceiveAlert`: start labelled replay through real monitor engine, verify one alert per hazard zone and escalation, inspect notification using UI Automator if permitted, stop trip and verify service/location resources released.
6. `AccessibleWeatherAndJourney`: semantic checks of search, forecast, risk timeline and departure controls; manual TalkBack walkthrough, 200% font and non-color severity checks. Do not equate automation with actual screen reader testing.

Use stable semantic selectors/test tags only when useful; expose Compose test tags to UI Automator via supported semantics where needed. Avoid arbitrary `Thread.sleep`, coordinate-only clicks, reliance on real weather conditions, GPS movement, personal API keys, live network, current date or animation timing. Use deterministic dependency injection, seeded data, fake clock/location and explicit readiness/idling conditions. Keep test-only components out of production release.

### 10.2 Performance engineering and Baseline Profiles

Generate Baseline Profiles from high-value CUJs: cold launch to meaningful weather content, city selection, forecast scrolling, and journey opening/departure interaction if implemented. Use AndroidX Baseline Profile plugin/template and UI Automator with `BaselineProfileRule`; include Startup Profiles where supported and appropriate. API 33+ permits supported non-rooted profile generation. Verify profiles are packaged in the release build and document actual generation command/device. Separate profile-generation scripts, functional assertions and benchmark measurements so failures remain interpretable.

Use `MacrobenchmarkRule`, startup timing (TTID/TTFD when meaningful), frame timing/jank metrics for scrolling and slider interaction, and `reportFullyDrawn()` tied to meaningful initial content. Compare compilation modes with/without profile where feasible. Use Android Studio Profiler, Perfetto traces, Compose stability/compiler reports and App Quality Insights to investigate actual problems; do not tune stability annotations or force skipping without evidence. Avoid benchmarking on an ordinary emulator as if it were representative physical-device performance. Prefer a real device for timing, and state environmental limitations. Use deterministic fixtures and disable Firebase during measurement. Record model, OS, build type, compilation mode, iterations, median/percentiles and limitations; do not invent results or claim improvements without measurements.

### 10.3 CI, release checks and evidence

- From M0, CI validates build, Android Lint, compatible Detekt, Spotless, JVM/unit integration tests, Kover reports and minified release build where supported. Publish actual test/coverage/static analysis reports. Run Compose UI, screenshot and CUJ instrumentation on a suitable emulator/Gradle Managed Device where supported; document device setup and separate slower workflows when justified. Use pinned action versions, least privileges and cache only safe outputs.
- Test minimum API 33 and latest stable Android API; check API 34+ foreground service/permission behavior and API 36+ Live Updates on relevant devices if implemented. Verify dark/light, compact/expanded, large fonts, reduced motion and accessibility. Run release smoke test and actual provider integration separately from hermetic tests.
- Require real test files and successful runnable checks for core features. If a device, Firebase config, provider token or compatible plugin is unavailable, mark the relevant test as not run with the actual blocker; never call a test passed because it compiles. Do not let optional infrastructure block a credential-free reviewer build.
- Maintain `docs/TESTING.md`, `docs/ACCESSIBILITY.md` and `docs/PERFORMANCE.md` with commands, test matrix, actual outcomes, benchmark artifacts and limitations. Add evidence to README without overwhelming the reviewer. Baseline Profiles and benchmark execution are intended showcase deliverables; if hardware is unavailable, include working test code and explicitly report pending measurements.

## 11. Git history — interview evaluation requirement

Git is a first-class deliverable. A reviewer should see coherent engineering decisions and evolution, not a one-shot generated dump.

- Inspect existing branches and history. Never rewrite, force-push, amend others' commits, fabricate historical work, backdate or manufacture authorship. Do not push remotely without explicit authorization. Avoid destructive commands. Work on existing agreed branch or create a sensible local feature branch if safe. Do not add unrelated user changes to commits.
- Use conventional descriptive commits, each logical and preferably green. Review `git diff --check`, status and staged diff before committing. Run appropriate tests/build and record actual results. Commit tests with behavior changes. Separate mechanical refactors from behavioral changes. Avoid giant commits, WIP spam, generated build outputs, binaries without purpose, unrelated formatting and unnecessary merge commits. Do not hide AI assistance if employer requires disclosure; document tooling truthfully without inventing personal work.
- Example sequence, adapt to actual existing state rather than force it:
  1. `chore: initialize Android toolchain and quality checks`
  2. `docs: capture architecture and design decisions`
  3. `feat(weather): add forecast domain and Open-Meteo client`
  4. `feat(weather): implement cached forecast repository`
  5. `feat(search): add cancellable city search and saved places`
  6. `feat(ui): build accessible weather dashboard and Skwirl theme`
  7. `feat(journey): integrate route planning and cumulative ETA engine`
  8. `feat(journey): evaluate timed forecasts and departure options`
  9. `feat(trip): add foreground monitoring and alert deduplication`
  10. `feat(demo): add deterministic winter trip replay`
  11. `feat(platform): add supported notification or AppFunctions integration`
  12. `perf: add baseline profiles and benchmark critical journeys`
  13. `docs: document setup, tradeoffs and interview demo`

Commit list is illustrative, not a requirement to create empty or redundant commits. Include meaningful bodies for non-obvious decisions; keep history readable. Before handoff, inspect graph/log, clean status, check secrets and validate fresh-clone instructions. No artificial commit count targets.

### 11.1 Continuous quality and commit discipline

Configure quality tooling and CI early, commit tests alongside implementation, and run checks before commits. Example additional commits (adapt to real work; no empty commits): `build: configure lint and Kotlin static analysis`, `build: add Spotless and shared code conventions`, `ci: establish automated quality gates`, `test: configure Kover coverage reporting`, `feat(observability): integrate Firebase Crashlytics`, `feat(observability): instrument critical app operations`, `test(ui): cover critical weather and journey flows`, `fix(a11y): improve accessible forecast and departure controls`, `perf: enable R8 release optimization`, `perf: add startup baseline profiles`, `perf: benchmark journey planning engine`. Keep main buildable, never postpone all formatting or testing to the final commit, and keep diagnostic configuration and generated artifacts out of Git except intentionally versioned profiles/schema/test fixtures.

## 12. Milestones and definition of done

M0 — audit repository/toolchain/MCP availability; design references, accessibility requirements, ADRs, API 33 minimum, setup/CI, Android Lint, Detekt compatibility audit, Spotless/ktlint, Kover, Firebase configured/no-op build strategy, R8 and test infrastructure. Establish quality gates before major features. M1 — complete weather vertical slice with unit, repository, Compose UI and first CUJ tests, then polished screens, cache, accessibility and Firebase traces. M2 — route input/map, pure ETA/sampling/risk engine and deterministic tests. M3 — slider, Smart Departure and route UI performance. M4 — foreground service and replay, notification behavior. M5 — select one or two optional modern platform features; verify availability and fallbacks. M6 — final polish, manual accessibility audit, complete CUJs, Baseline/Startup Profiles, Macrobenchmark and Perfetto evidence where useful, R8 release validation, configured Firebase telemetry verification if available, docs, clean Git review and demo rehearsal. Stop adding features when core quality is at risk.

Definition of done: working installable native app; reviewer can build from fresh clone using README; original assignment works without optional provider credentials; no known critical bugs or secrets; checks executed and results documented; core screens look deliberately designed; algorithms explainable and tested; optional features clearly marked; actual limitations visible. Release APK only if requested and safely built, never include signing secrets. Do not label production-ready as an absolute guarantee: this is a production-minded interview showcase, not a certified mobility product.

## 13. Reviewer deliverables

- `README.md`: concise product description, screenshots/GIF or short video from actual app, build/run commands, SDK/JDK prerequisites, token setup, feature matrix, demo instructions, architecture diagram and rationale, API attribution, known limitations, tests/benchmark results and tradeoffs.
- `docs/ARCHITECTURE.md`, ADRs, `docs/DESIGN_RESEARCH.md`, `docs/ASSET_LICENSES.md`, `docs/IMPLEMENTATION_STATUS.md`; keep useful, not bureaucratic. Include `docs/TESTING.md`, `docs/ACCESSIBILITY.md`, `docs/PERFORMANCE.md`, a short test matrix, actual quality/observability results and source references. Optional `CLAUDE.md` concise repo-specific commands/invariants referencing this spec, not duplicate requirements.
- Reviewer demo (~3–5 min): search a city and view weather; show offline cache and UI quality; plan Krk → Zagreb, drag departure slider and explain no extra network calls; show Smart Departure and hazard reason; run labelled replay through hazard zone and show notification/stop; demonstrate optional AppFunctions if actually available; demonstrate TalkBack or accessible journey controls; finish with domain and CUJ tests, architecture, quality gates, actual measured performance and Firebase evidence if verified. Show real data and synthetic replay distinctly.
- Final handoff report: implemented/deferred features, exact versions, real commands and results, known issues, provider/licensing blockers, MCP research actually performed, Git commit summary. No invented measurements or screenshots.

## 14. Reference links

- RainViewer: https://www.rainviewer.com/ ; https://www.rainviewer.com/features.html ; https://www.rainviewer.com/api.html
- Android stable releases: https://developer.android.com/jetpack/androidx/versions/stable-channel
- Navigation 3: https://developer.android.com/jetpack/androidx/releases/navigation3
- Adaptive: https://developer.android.com/jetpack/androidx/releases/compose-material3-adaptive
- AppFunctions: https://developer.android.com/ai/appfunctions
- ML Kit / Android AI: https://developer.android.com/ai
- Live Updates: https://developer.android.com/develop/ui/views/notifications/live-update
- Mapbox Directions: https://docs.mapbox.com/api/navigation/directions/
- Open-Meteo: https://open-meteo.com/en/docs

- Android UI Automator and CUJs: https://developer.android.com/training/testing/other-components/ui-automator
- Baseline Profiles: https://developer.android.com/topic/performance/baselineprofiles/overview
- Macrobenchmark: https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview
- Accessibility testing: https://developer.android.com/guide/topics/ui/accessibility/testing
- Detekt compatibility: https://detekt.dev/docs/introduction/compatibility/
- Firebase Android setup: https://firebase.google.com/docs/android/setup
- Firebase Performance: https://firebase.google.com/docs/perf-mon/get-started-android
- Crashlytics: https://firebase.google.com/docs/crashlytics/get-started?platform=android
- Kover: https://github.com/Kotlin/kotlinx-kover
- Spotless: https://github.com/diffplug/spotless

**Guiding principle:** Make the weather app excellent first. Make the mobility features useful and deterministic. Use modern Android features where they genuinely improve the result. Leave the reviewer with evidence of judgment, not a list of buzzwords.
