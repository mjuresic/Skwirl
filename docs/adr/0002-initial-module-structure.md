# ADR-0002 — Initial module structure and layering

**Status:** Proposed, finalised by T-007. **Date:** 2026-12-07

## Context
SPEC §4 suggests an end-state graph and warns against over-modularisation. Domain must stay pure Kotlin.

## Decision (initial graph)
```text
:app                 composition root, Navigation 3, Hilt wiring, services (later)
:core:domain         pure Kotlin/JVM: models, contracts (WeatherRepository, LocationProvider…), algorithms
:core:data           Retrofit/OkHttp/serialization, Room, DataStore, provider adapters → implements domain contracts
:core:designsystem   theme/tokens, reusable components, preview helpers
:core:testing        fakes, fixtures, test clock (test-only consumers)
:feature:weather     search + dashboard UI and state holders
:feature:journey     added at M2 (J-008)
:benchmark           added at M6 (Q-001)
```
- `:core:model` is **not** created: domain models live in `:core:domain` until a second consumer justifies a split.
- Dependency direction: feature → domain, designsystem; data → domain; app → everything. No feature→feature, no data→UI.
- Shared Gradle config in a small `build-logic` included build with 3–4 convention plugins (android-library,
  jvm-library, compose, hilt) because ≥5 modules share it. No plugin framework beyond that.

## Alternatives rejected
Single module (weak boundary enforcement for pure domain); per-use-case modules (ceremony, slower builds).

## Consequences
Domain purity is compiler-enforced. Convention plugins add a little indirection; keep them small and documented.
