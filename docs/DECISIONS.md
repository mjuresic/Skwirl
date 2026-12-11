# Key decisions

The decisions that shaped Skwirl, why they were made and what they cost. Each links to its Architecture Decision Record
(ADR) when there is one; the full list is in [`adr/`](adr/). Smaller decisions are in the "Decisions" notes of
[Progress](PROGRESS.md).

## Product

**Weather first, route intelligence second.** The weather app is the mandatory baseline and had to be complete,
accessible and tested before Journey was allowed to start. Journey was built behind a build flag
(`BuildConfig.JOURNEY_ENABLED`) so an unfinished feature could never break the shipped one, and switched on by default
only when it was complete ([ADR-0010](adr/0010-navigation.md)).

**Answer the driver's question, not the map's.** A forecast for the start and the destination says little about a two
hour drive. Journey places checkpoints along the route every 25 km or 15 minutes of driving (at most 100), fetches the
forecast for the hour the car will actually be there, and names the road and the nearest town instead of "km 50"
([ADR-0015](adr/0015-roadside-names.md)).

**Explainable risk, not a score.** Hazards are fixed, documented thresholds for gusts, rain, snow, visibility and
freezing, versioned as a `RiskProfile` ([ADR-0012](adr/0012-risk-profile-v1.md)). Each rating says which input caused
it and which forecast hour it came from. "Unknown" is a separate level: missing data is never shown as safe. The
thresholds are illustrative and not validated for a real vehicle; the ADR says so.

**Smart Departure ranks by rules a person can check.** The next 24 hours are replayed offline in 49 half-hour slots
from forecasts already fetched. Slots are compared in a fixed order: forecast coverage first, then the worst hazard,
then the time and then the distance driven in caution or high risk, then the earlier departure. No weights to tune,
and the reason for the suggestion can be shown in one sentence.

**Deferred on purpose.** Live trip monitoring, deterministic trip replay and the optional AI and platform integrations
from the SPEC were cut to protect the quality of what ships. They are listed with their reasons in
[Implementation status](IMPLEMENTATION_STATUS.md#deferred-by-owner-decision).

## Data and providers

**Open-Meteo for weather, no key** ([ADR-0009](adr/0009-weather-provider.md)). Free for non-commercial use, global
hourly data with gusts, visibility and snowfall, and a geocoding API. The cost is a non-commercial licence: a
commercial product would need a paid plan or another provider, and the ADR records that.

**Offline first, with the cache as the only source of truth** ([ADR-0011](adr/0011-data-caching.md)). The screen reads
Room; the network only writes to Room. A forecast is shown immediately with its age, refreshed once when it is missing,
stale or does not cover the needed hours, and again when the network returns. Normalised tables, explicit migrations,
no destructive fallback, and bounded retention (20 places, 7 days).

**Every clone works without keys** ([ADR-0014](adr/0014-keyless-routing-and-map.md)). Mapbox was the original choice
for routing and maps ([ADR-0013](adr/0013-journey-routing-provider.md)), but a reviewer cloning the repository has no
token and would get "routing unavailable". Routing now uses the public OSRM server and the map uses MapLibre with
OpenFreeMap tiles; a Mapbox token, when present, switches routing to Mapbox with live traffic. The cost: OSRM's demo
server is rate-limited and has no traffic, so it is a showcase default, not a production backend.

**Road status from what is free and worldwide** ([ADR-0016](adr/0016-road-status.md)). There is no free, keyless,
worldwide source of live closures. Bridges and tunnels on the route come from OpenStreetMap through a public Valhalla
server; live incidents come from Mapbox only when a token is configured. When the status is not known, the app says
"unknown" rather than "clear".

## Architecture

**Pragmatic clean architecture in eight modules** ([ADR-0002](adr/0002-initial-module-structure.md)). A pure Kotlin
domain, data behind domain contracts, features that depend only on the domain and the design system, and one
composition root. For an app of about 33,000 lines this is more structure than strictly necessary. It was chosen
because it keeps parallel work apart: two people, or two agents, can work on two modules without touching each other's
code, and the build enforces the boundaries. No separate `:core:model` or use-case layer was added until a second
consumer needs one.

**Route intelligence is plain Kotlin.** The route index, checkpoint sampling, hazard rules, zone merging and departure
ranking have no Android dependency. They run in JVM tests in milliseconds and could move to a server or a vehicle
without change.

**Time is explicit** ([ADR-0008](adr/0008-time-handling.md)). `Instant` for storage and comparison, the place's own
`ZoneId` for display, an injected `Clock` everywhere. This made DST changes and the 24-hour departure replay testable.

**Navigation 3 with one back stack per tab** ([ADR-0010](adr/0010-navigation.md)). Features expose screens and receive
navigation as callbacks, so they depend on neither the navigation library nor each other.

## Quality

**Gates from the first day** ([ADR-0005](adr/0005-static-analysis-stack.md)). Spotless with ktlint and Compose rules,
Android Lint without a baseline, Detekt, unit tests and Kover in one `qualityCheck` task, before the first feature.

**Screenshot tests on the JVM, recorded on Linux** ([ADR-0004](adr/0004-screenshot-testing-roborazzi.md)). Roborazzi
runs without an emulator, so CI can verify every golden on every push. Goldens are recorded by CI on Linux because macOS
renders curved edges differently, and there is no pixel tolerance.

**Optional means removable** ([ADR-0006](adr/0006-firebase-build-isolation.md)). Firebase is not on the classpath
unless a config file is present, and telemetry is off until the user opts in. Mapbox is one adapter behind a
`RouteProvider` contract.

**Latest stable dependencies only** ([ADR-0001](adr/0001-toolchain-sdk-and-dependency-policy.md),
[Dependency audit](DEPENDENCY_AUDIT.md)). minSdk 33, so newer platform APIs are used directly or gated at runtime; no
alpha or beta libraries.

## Process

**AI agents as a reviewed team, not an autocomplete** ([ADR-0003](adr/0003-multi-agent-workflow.md),
[ADR-0007](adr/0007-multi-provider-orchestration.md)). One lead plans and integrates; writers work in isolated Git
worktrees; a model from a different provider reviews every significant change; a person approves every merge and push.
The details and the trade-offs are in [AI workflow](AI_WORKFLOW.md).

## Deviations from the SPEC

| SPEC said | What ships | Why |
|---|---|---|
| Mapbox for routing and maps | OSRM and MapLibre + OpenFreeMap by default, Mapbox with a token | Every clone must work without a key ([ADR-0014](adr/0014-keyless-routing-and-map.md)) |
| Nearest town from Photon or Nominatim (task proposal) | The platform reverse geocoder, coarsened to about 1 km | No new provider, no new terms, no rate limit ([ADR-0015](adr/0015-roadside-names.md)) |
| One road status provider, exposure on mountain passes (task proposal) | Bridges and tunnels via Valhalla, live incidents via Mapbox | No free worldwide closure source exists ([ADR-0016](adr/0016-road-status.md)) |
| Live Trip Guard and replay (P1) | Deferred | Protect the quality of what ships |
| Optional integrations (P2/P3) | Deferred | Same |
