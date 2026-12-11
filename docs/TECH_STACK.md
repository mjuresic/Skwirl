# Tech stack

Libraries, services and tools used to build Skwirl, and why each one is there. Versions are pinned in
[`gradle/libs.versions.toml`](../gradle/libs.versions.toml); every one is the latest stable release at the time it was
added, verified at its source ([Dependency audit](DEPENDENCY_AUDIT.md)). No alpha or beta libraries.

## Platform

| | Version | Notes |
|---|---|---|
| Kotlin | 2.5.0 | AGP built-in Kotlin; Compose compiler plugin of the same version |
| Android Gradle Plugin | 9.5.3 | Gradle 9.9.3, configuration cache on |
| SDK levels | min 33, target 37, compile 37.1 | Android 13 and later ([ADR-0001](adr/0001-toolchain-sdk-and-dependency-policy.md)) |
| JDK | 17 toolchain, 25 for the Gradle daemon | |

## App libraries

```mermaid
flowchart LR
    subgraph UI["UI"]
        compose["Compose BOM 2026.12.00<br/>Material 3, adaptive"]
        nav["Navigation 3 1.2.2"]
        lifecycle["Lifecycle 2.11.1"]
        maplibre["MapLibre 13.8.0"]
    end
    subgraph DI["Wiring"]
        hilt["Hilt 2.61 + KSP 2.3.15"]
    end
    subgraph Data["Data"]
        retrofit["Retrofit 3.0.0"]
        okhttp["OkHttp 5.5.1"]
        ser["kotlinx.serialization 1.13.0"]
        room["Room 2.8.5"]
    end
    subgraph Core["Everywhere"]
        coroutines["Coroutines 1.11.0"]
        time["java.time"]
    end
    UI --> Core
    Data --> Core
    DI -.-> UI
    DI -.-> Data
```

| Area | Library | Version | Why |
|---|---|---|---|
| UI | Jetpack Compose (BOM) | 2026.12.00 | Declarative UI; Material 3 with adaptive layouts and the navigation suite |
| Navigation | Navigation 3 | 1.2.2 | Back stacks as plain state, one per tab ([ADR-0010](adr/0010-navigation.md)) |
| State | Lifecycle (ViewModel, `collectAsStateWithLifecycle`) | 2.11.1 | Lifecycle-aware state collection |
| Activity | Activity Compose | 1.13.0 | Edge to edge, predictive back |
| DI | Hilt (Dagger) + AndroidX Hilt | 2.61 / 1.4.0 | Compile-time graph, ViewModel injection |
| Codegen | KSP | 2.3.15 | For Hilt and Room |
| Async | Kotlin Coroutines and Flow | 1.11.0 | Main-safe repositories, structured cancellation |
| Network | Retrofit + OkHttp | 3.0.0 / 5.5.1 | HTTP with timeouts, retries and typed errors |
| JSON | kotlinx.serialization | 1.13.0 | Reflection-free parsing, R8 friendly |
| Storage | Room | 2.8.5 | Forecast cache, saved places and trips, explicit migrations ([ADR-0011](adr/0011-data-caching.md)) |
| Map | MapLibre Native Android | 13.8.0 | Open-source vector map, no key ([ADR-0014](adr/0014-keyless-routing-and-map.md)) |
| Startup | ProfileInstaller | 1.4.1 | Installs the Baseline and Startup Profiles |
| Observability (optional) | Firebase Crashlytics and Performance (BOM) | 35.2.0 | Only when a config file is present, opt-in ([ADR-0006](adr/0006-firebase-build-isolation.md)) |
| Debug only | LeakCanary | 2.14 | Memory leak detection |

## Data services

All free and keyless by default.

| Service | Used for | Terms |
|---|---|---|
| [Open-Meteo](https://open-meteo.com/) forecast API | Current, hourly and daily weather, forecasts along a route | CC BY 4.0, non-commercial tier ([ADR-0009](adr/0009-weather-provider.md)) |
| Open-Meteo geocoding (GeoNames data) | City search | Same |
| [OSRM](https://project-osrm.org/) public server | Driving routes | Light use, one request per second |
| [OpenFreeMap](https://openfreemap.org/) | Vector map tiles | No key; © OpenMapTiles, © OpenStreetMap contributors |
| FOSSGIS Valhalla | Bridges and tunnels on the route | One request per second ([ADR-0016](adr/0016-road-status.md)) |
| Android `Geocoder` | Your town name, the nearest town at each checkpoint | On-device platform service, coarse points only |
| Mapbox Directions (optional) | Routing with live traffic and incidents | Only with the owner's public token |

## Testing and quality

| Tool | Version | Role |
|---|---|---|
| JUnit 4 | 4.13.2 | Test runner |
| Turbine | 1.2.1 | Testing `Flow` emissions |
| Robolectric | 4.18.1 | Compose UI and Android APIs on the JVM |
| Roborazzi | 1.79.0 | Screenshot tests on the JVM, verified on Linux CI ([ADR-0004](adr/0004-screenshot-testing-roborazzi.md)) |
| AndroidX Test, Espresso, UI Automator | 1.7.0 / 3.7.0 / 2.4.1 | Instrumented tests and critical user journeys |
| Accessibility Test Framework | via `ui-test-junit4-accessibility` (Compose BOM) | `enableAccessibilityChecks()` on the main screens |
| Spotless + ktlint + Compose rules | 8.12.0 / 1.8.0 / 0.6.10 | Formatting ([ADR-0005](adr/0005-static-analysis-stack.md)) |
| Android Lint | AGP | Debug and release, no baseline |
| Detekt + Compose rules | 1.23.8 / 0.4.28 | Static analysis |
| Kover | 0.9.11 | Coverage report |
| AndroidX Benchmark (Macrobenchmark, Baseline Profile plugin) | 1.5.0 | Startup and scrolling, profile generation ([Performance](PERFORMANCE.md)) |
| GitHub Actions | | The gate, release builds and screenshot verification on every push, actions pinned by SHA |

## Development tools

| Tool | Used for |
|---|---|
| Android Studio and the Android SDK command-line tools | Building, emulators, layout inspection |
| `android` CLI | Device and SDK management, docs lookup |
| Git worktrees | One isolated checkout per parallel task |
| Mobbin | Design references from comparable apps ([Design research](DESIGN_RESEARCH.md)) |
| Python scripts | Colour-contrast checks, mascot and wordmark asset export (`docs/design/`) |

## AI tools

Used under subscriptions, without API keys. How they were used together is in [AI workflow](AI_WORKFLOW.md).

| Tool | Models | Main use |
|---|---|---|
| Claude Code | Claude Opus 5.5, Sonnet 5.5 | Lead (planning, integration, verification), architecture, UI, algorithms |
| OpenAI Codex CLI | gpt-6.2-sol, gpt-6.2-astra | Data layer, migrations, instrumented tests, independent review |
| Google Antigravity | gemini-4-neon, gemini-4-carbon | Feature implementation, UI |
| T3 Code | (orchestrator) | Running and watching the agents, isolated worktrees, emulator control |
