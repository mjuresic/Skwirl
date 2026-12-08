# ADR-0002 — Initial module structure and layering

**Status:** Accepted (T-007, with the deviations below). **Date:** 2026-12-07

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

Graph, rules and plugin table: [docs/ARCHITECTURE.md](../ARCHITECTURE.md).

## As implemented in T-007 (deviations)
- **Plugins:** `skwirl.android.application`, `skwirl.android.library`, `skwirl.android.compose`, `skwirl.jvm.library` and
  `skwirl.quality` (Lint policy, Detekt, Kover variant, module `qualityCheck`). The application plugin and the separate
  quality plugin were added so SDK levels and gates have one definition for `:app` and the libraries alike.
- **No `skwirl.hilt` yet.** A plugin with nothing to apply would be dead configuration; T-008 adds it with Hilt/KSP.
- **`:app` depends only on `:core:designsystem` and `:feature:weather`** for now; `:core:data`/`:core:domain` follow in
  T-008 when Hilt binds implementations.
- **`:core:testing` is Kotlin/JVM**, not Android: its fakes implement pure domain contracts and a JVM module keeps them
  usable from `:core:domain` tests. Android-only test helpers (Compose rules) would get their own module if needed.
- **JVM modules apply the standalone `com.android.lint` plugin** so Lint analyses them (and Android modules stop treating
  `:core:domain` as an external jar).
- **Coverage:** one merged root report (Kover `coverage` variant: `debug` for Android, `jvm` for Kotlin). `:core:testing`
  is excluded because it holds test code.
- `:core:domain` started with a wiring marker (`DomainLayer`) plus a purity test; W-001 replaced the marker with the weather domain.

## As implemented in T-008
- **`skwirl.hilt`** applies Hilt and KSP to `:app` and `:core:data`. Features and `:core:designsystem` do not apply it
  until they have something to inject.
- **DI providers and qualifiers live in `:core:data`**, not `:app`: its repositories consume the qualifiers and cannot
  depend on `:app`. This makes `:app` depend on `:core:data`. A separate `:core:common` module for three annotations and
  two small modules was not worth it; revisit if a module outside `:core:data` needs a qualified dispatcher.
- **Debug diagnostics** use a Hilt `Set<StartupTask>` that only `app/src/debug` contributes to, so release needs no stub
  and no build-type check. A debug `Application` subclass was rejected (it complicates `@HiltAndroidApp` and test setup);
  so was a debug `ContentProvider` (boilerplate for the same effect).
- **`kotlin-metadata-jvm` constraint:** Dagger 2.61 depends on 2.3.21, which fails on Kotlin 2.5.0 output with
  `Provided Metadata instance has version 2.5.0, while maximum supported version is 2.4.0`. `skwirl.hilt` raises it to
  the project's Kotlin version on the KSP processor classpaths only, as discussed in
  [google/dagger#5415](https://github.com/google/dagger/issues/5415). Cost: a combination Dagger has not released or
  tested itself. Remove it once a Dagger release depends on 2.5.0 or newer.

## As implemented in T-014
- **KSP empty class output workaround** (`KspEmptyClassOutput.kt`, applied by `skwirl.hilt`): each KSP task deletes its
  `build/generated/ksp/<variant>/classes` directory if it is empty. Without this, incremental builds fail with
  `Number of loaded files in snapshots differs` ([google/ksp#3334](https://github.com/google/ksp/issues/3334), open on
  2026-12-08). Cause: with AGP built-in Kotlin that directory is on the KSP task's own input classpath; since KSP 2.3.15
  ([google/ksp#3316](https://github.com/google/ksp/pull/3316)) a run with nothing to process leaves it behind. Details and
  reproduction: [T-014](../tasks/T-014-ksp-incremental-flake.md).
- Incremental KSP stays on. Rejected: `ksp.incremental=false` (gives up incremental processing to avoid one stray
  directory) and pinning KSP 2.3.14 (also passed the reproduction, but the next upgrade would silently bring the failure
  back).
- **Remove it** when a stable KSP release fixes #3334 and the T-014 reproduction passes without it. A module that applies
  KSP without `skwirl.hilt` must call `deleteEmptyKspClassOutput()` too.

## Alternatives rejected
Single module (weak boundary enforcement for pure domain); per-use-case modules (ceremony, slower builds);
precompiled script plugins (catalog access needs workarounds; class plugins are as short here).

## Consequences
Android-SDK purity of `:core:domain` is compiler-enforced (JVM plugin); other JVM frameworks are kept out by
review of its dependencies plus `DomainPurityTest`'s probes of selected framework classes. Convention plugins add a little indirection; keep them small and documented.
The convention plugins compile against AGP/KGP/Detekt/Kover `compileOnly` from the catalog; the root `apply false`
declarations provide the runtime copies, so plugin versions change only in `libs.versions.toml`.
