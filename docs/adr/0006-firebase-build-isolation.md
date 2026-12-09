# ADR-0006 — Firebase build isolation and consent

**Status:** Accepted (T-009). **Date:** 2026-12-08

## Context

SPEC §9.1 requires Firebase Crashlytics and Firebase Performance Monitoring as P0 operational telemetry, with strict
build isolation and privacy constraints:
- Reviewers and CI must be able to build, test and run Skwirl without creating a Firebase project or supplying
  `google-services.json`.
- Telemetry collection must be off by default until explicit user opt-in in Settings (W-018).
- No raw coordinates, search queries, addresses, user identifiers, route geometries or credentials may appear in
  telemetry.
- Firebase Performance Monitoring automatic HTTP/HTTPS instrumentation captures URL paths (which carry raw coordinates
  in Mapbox Directions requests) and has no per-host/per-URL exclusion list on Android.
- Firebase Analytics (`firebase-analytics` / `play-services-measurement`) is forbidden, including for Crashlytics
  breadcrumbs.
- Pure Kotlin `:core:domain` must stay completely free of Firebase and Android dependencies (ADR-0002).

## Decision

1. **Conditional plugin and SDK application in `app/build.gradle.kts`.**
   - Root `build.gradle.kts` declares `com.google.gms.google-services` (`4.6.0`), `com.google.firebase.crashlytics`
     (`3.0.8`), and `com.google.firebase.firebase-perf` (`2.0.2`) with `apply false` only.
   - `app/build.gradle.kts` checks for `app/google-services.json` (or an external file passed via
     `-Pskwirl.googleServicesFile=<path>` for CI secrets kept outside the checkout) using Gradle's
     configuration-cache-safe `providers.fileContents(...).asBytes.isPresent`.
   - When absent (the default), none of the three Firebase plugins are applied and no Firebase dependencies are added
     to `:app`. `:app`'s compile and runtime classpaths (and all library modules) contain zero `firebase`, `analytics`
     or `measurement` artifacts (the three plugins remain declared with `apply false` in root `build.gradle.kts`, so
     they resolve on Gradle's root buildscript classpath only).
   - When present, all three plugins are applied and `:app` depends on `com.google.firebase:firebase-bom:35.2.0` with
     main `firebase-crashlytics` (`21.1.0`) and `firebase-perf` (`23.0.1`) modules only (no discontinued `-ktx`
     modules and never `firebase-analytics`).
   - `google-services.json` is listed in `.gitignore` and never committed.

2. **`Diagnostics` boundary in `:core:data`, compile-time binding in `:app`.**
   - `com.mobile.skwirl.core.data.diagnostics.Diagnostics` (with `DiagnosticsTrace`, allow-listed
     `DiagnosticsTraceName` and sealed `DiagnosticsAttribute`, inline `trace(...)`, `DiagnosticsSanitizer`,
     `DiagnosticsReporter`, `SanitizingDiagnostics`, and `NoOpDiagnostics`) lives in `:core:data` with zero Firebase
     dependencies so `:core:data` repositories (W-017) and settings persistence (W-018) can inject it while
     `:core:domain` stays pure Kotlin.
   - `SanitizingDiagnostics` enforces the privacy hard gate before delegating to `DiagnosticsReporter`: it ignores
     `CancellationException`, rebuilds non-fatal exceptions and their cause chains into `SanitizedNonFatalException`
     (retaining only failure category, original exception class names and stack frames; stripping all messages, cause
     messages and suppressed exceptions), and filters attributes against the allow-list (dropping any unapproved key
     or value, capped at 5).
   - `:app` exposes `BuildConfig.FIREBASE_CONFIGURED` and registers exactly one compile-time Kotlin source directory in
     `android.sourceSets.named("main")`:
     - unconfigured: `app/src/diagnosticsNoOp/kotlin` → Hilt binds `NoOpDiagnostics`;
     - configured: `app/src/diagnosticsFirebase/kotlin` → Hilt binds
       `SanitizingDiagnostics(FirebaseDiagnosticsReporter())`.
   - No reflection, no duplicate Hilt bindings, and no Firebase classes on unconfigured app compile/runtime classpaths.

3. **Consent defaults and runtime toggle.**
   - `app/src/main/AndroidManifest.xml` disables both SDKs by default:
     - `firebase_crashlytics_collection_enabled = false`
     - `firebase_performance_collection_enabled = false` (specifically **not**
       `firebase_performance_collection_deactivated = true`, which permanently disables Performance Monitoring at
       compile time and ignores runtime opt-in).
   - Both `<meta-data>` entries are harmless when Firebase is absent.
   - Settings (W-018) toggles runtime collection via `Diagnostics.setCollectionEnabled(enabled)`. In
     `FirebaseDiagnostics`, disabling collection calls `setCrashlyticsCollectionEnabled(false)`,
     `deleteUnsentReports()`, and sets `Firebase.performance.isPerformanceCollectionEnabled = false`.

4. **Disable automatic Performance HTTP instrumentation; prefer sanitized custom traces.**
   - Because Firebase Performance Monitoring on Android provides no per-host/per-URL exclusion list and Mapbox
     Directions / Open-Meteo URLs carry coordinates and queries, `app/build.gradle.kts` does **not apply the Firebase
     Performance Gradle plugin** (W-017, 2026-12-09): without its bytecode transform automatic network instrumentation
     cannot exist, and no Gradle property can re-enable it. The `firebase-perf` SDK stays for manual traces.
   - Performance timing relies on sanitized custom traces (`weather_dashboard_load`, `city_search_response`,
     `route_plan_load`, `route_weather_evaluation`, `map_ready`, `trip_monitor_initialization`) with low-cardinality
     attributes (<= 5 per trace, key <= 40 chars, value <= 100 chars).

5. **R8 mapping upload and test/CI isolation.**
   - In configured builds, `CrashlyticsExtension.mappingFileUploadEnabled` defaults to `false` across every build type
     (including `release`), so local or synthetic-config builds never upload R8 mappings to Google. Passing
     `-Pskwirl.crashlyticsUpload=true` enables `mappingFileUploadEnabled = true` for `release` only (never for
     `debug`, `review`, or `minifiedSmoke`).
   - Unit tests, UI tests, benchmarks, replay fixtures and automated CI run on the unconfigured no-op path.

## Alternatives rejected

- **Catching Firebase init failures at runtime:** the Google Services Gradle plugin still fails the build without
  `google-services.json`, and Firebase SDKs would remain on unconfigured classpaths.
- **Adding `firebase-analytics` for Crashlytics breadcrumbs:** forbidden by SPEC §9 and §9.1.
- **Setting `firebase_performance_collection_deactivated=true` in `main/AndroidManifest.xml`:** permanently overrides
  `setPerformanceCollectionEnabled(true)` at runtime and would prevent W-018 from enabling collection when the user
  opts in.
- **Putting `Diagnostics` in `:app`:** prevents `:core:data` repositories and settings persistence from injecting it
  without violating ADR-0002 module dependency direction.
- **A dedicated `build-logic` convention plugin for Firebase:** only `:app` ever touches Firebase; keeping the
  conditional block in `app/build.gradle.kts` avoids extra `compileOnly` plugin dependencies in `build-logic`
  (ADR-0002).

## Consequences

- Two build paths (`unconfigured` default and `configured`) must stay green. CI exercises the unconfigured path and
  classpath isolation; configured-path compilation is verified via `-Pskwirl.googleServicesFile` with a non-project
  synthetic config kept outside Git; live Firebase project telemetry verification (crashes, mapping symbolication,
  console traces) is deferred to Q-005 when owner project credentials exist.
- See [docs/OBSERVABILITY.md](../OBSERVABILITY.md) for local setup, privacy details, CI behaviour and the W-018 API.
