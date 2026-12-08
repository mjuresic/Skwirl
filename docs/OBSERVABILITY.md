# Observability (Firebase Crashlytics & Performance Monitoring)

Skwirl uses Firebase Crashlytics and Firebase Performance Monitoring as optional, opt-in operational telemetry
([SPEC §9.1](../SPEC.md), [ADR-0006](adr/0006-firebase-build-isolation.md)). App functionality never depends on
Firebase configuration or connectivity, and reviewers can build, test and run every variant without a Firebase project.

## 1. Build isolation (two build paths)

`app/build.gradle.kts` checks whether a Firebase configuration file is present using Gradle's configuration-cache-safe
`providers.fileContents(...)` API:

1. Default location: `app/google-services.json` (gitignored in `.gitignore`).
2. Optional external path: `-Pskwirl.googleServicesFile=/abs/path/to/google-services.json` (useful in CI so a secret
   file stays outside the Git working tree).

| Aspect | Unconfigured path (default) | Configured path (config file present) |
|---|---|---|
| Gradle plugins applied | None (`apply false` at root only) | `com.google.gms.google-services`, `com.google.firebase.crashlytics`, `com.google.firebase.firebase-perf` |
| Firebase SDKs on `:app` classpath | None (`releaseRuntimeClasspath` has zero `firebase`/`analytics`/`measurement`) | Firebase BoM `35.2.0` + `firebase-crashlytics` + `firebase-perf` (main modules, never `-ktx`, never `firebase-analytics`) |
| `BuildConfig.FIREBASE_CONFIGURED` | `false` | `true` |
| Compiled Hilt binding | `app/src/diagnosticsNoOp/kotlin` → `NoOpDiagnostics` | `app/src/diagnosticsFirebase/kotlin` → `FirebaseDiagnostics` |
| Crashlytics R8 mapping upload | Not applicable | `release`: enabled (`true`); `debug`, `review`, `minifiedSmoke`: disabled (`false`) |
| Perf automatic HTTP instrumentation | Not applicable | Disabled (`setInstrumentationEnabled(false)`) on all build types |

### Layering (`Diagnostics` boundary)

- `com.mobile.skwirl.core.data.diagnostics.Diagnostics` (plus `DiagnosticsTrace`, inline `trace(...)`, and
  `NoOpDiagnostics`) lives in `:core:data` with **zero** Firebase dependencies.
- `:core:domain` stays pure Kotlin with no Android, Hilt or Firebase references (ADR-0002, ADR-0006).
- `:app` is the only module that conditionally applies Firebase plugins or depends on Firebase SDKs, and binds
  `Diagnostics` via Hilt (`DiagnosticsModule`).

## 2. Local setup (owner-provided Firebase project)

Never commit `google-services.json`, service account credentials or signing keys.

1. In the Firebase Console, register Android app `com.mobile.skwirl` (and optionally `com.mobile.skwirl.review` /
   `com.mobile.skwirl.smoke` if you also want to assemble `review` or `minifiedSmoke` with `google-services.json`
   present).
2. Download `google-services.json` and either:
   - place it at `app/google-services.json` (already listed in `.gitignore`), or
   - keep it outside the repository and pass `-Pskwirl.googleServicesFile=/path/to/google-services.json` to Gradle.
3. Build as usual:
   ```bash
   ./gradlew :app:assembleRelease
   ```
   For a configured `release` build, `CrashlyticsExtension.mappingFileUploadEnabled` is `true`, so R8 mapping files
   upload to Crashlytics. `debug`, `review`, and `minifiedSmoke` keep `mappingFileUploadEnabled = false`.
4. Never ship a production crash button. Any deliberate crash or non-fatal verification happens only in an explicitly
   enabled local test build (Q-005).

## 3. Privacy hard gate and data handling

SPEC §9.1 treats telemetry privacy as a hard gate:

- **Forbidden in telemetry:** raw coordinates, city search queries, searched addresses, user identifiers, route
  geometries, tokens or credentials must never appear in trace names, custom attributes, logs or Crashlytics custom keys.
- **No automatic HTTP/HTTPS network instrumentation:** Firebase Performance Monitoring for Android provides no per-host
  or per-URL denylist for automatic bytecode network instrumentation. Because Mapbox Directions URLs carry coordinates
  in URL paths and Open-Meteo URLs carry coordinates/queries in query parameters, `FirebasePerfExtension` disables
  automatic bytecode instrumentation (`setInstrumentationEnabled(false)`) across every build type. Network/operation
  timing uses sanitized custom traces with low-cardinality attributes instead:
  - `weather_dashboard_load`
  - `city_search_response`
  - `route_plan_load`
  - `route_weather_evaluation`
  - `map_ready`
  - `trip_monitor_initialization`
  (Firebase limits: <= 5 attributes per trace, key <= 40 chars, value <= 100 chars. Never emit per-frame or per-GPS
  traces; use local Macrobenchmarks for gestures and recomposition.)
- **No Firebase Analytics:** `firebase-analytics` is never added, even for Crashlytics breadcrumbs.
  - Unconfigured builds have zero `firebase`, `analytics` or `measurement` dependencies on `releaseRuntimeClasspath`.
  - Configured builds include only `firebase-crashlytics` and `firebase-perf` (no `firebase-analytics` or
    `play-services-measurement`). Note that `firebase-crashlytics` pulls the inert interop interface
    `firebase-measurement-connector` (no Analytics runtime), and `firebase-perf` pulls `firebase-config` internally for
    Firebase SDK sampling/kill-switch controls; Skwirl does not use Analytics or Remote Config.
- **What is collected when opted in (configured builds only):**
  - Crashlytics: fatal crashes, ANRs, and explicitly recorded unexpected non-fatals with sanitized low-cardinality
    attributes (expected network/permission failures and coroutine `CancellationException`s are never reported).
  - Performance Monitoring: app startup and the explicit custom traces listed above with sanitized low-cardinality
    attributes.
  - Firebase Installations ID: managed by the Firebase SDK solely for telemetry transport/delivery, not linked to any
    user account or location history.

## 4. Consent defaults and Settings API (W-018)

### Manifest defaults (`app/src/main/AndroidManifest.xml`)

Both SDKs are disabled at startup by default:

```xml
<meta-data
    android:name="firebase_crashlytics_collection_enabled"
    android:value="false" />
<meta-data
    android:name="firebase_performance_collection_enabled"
    android:value="false" />
```

- `firebase_performance_collection_enabled="false"` (not `firebase_performance_collection_deactivated="true"`) is used
  deliberately: `*_deactivated="true"` permanently blocks Performance Monitoring at compile time and ignores runtime
  `setPerformanceCollectionEnabled(true)`, which would break the Settings opt-in toggle.
- Both tags are harmless when Firebase is not on the classpath.

### How W-018 toggles collection

`Diagnostics` exposes:

```kotlin
interface Diagnostics {
    val isConfigured: Boolean
    fun recordNonFatal(throwable: Throwable, attributes: Map<String, String> = emptyMap())
    fun startTrace(name: String): DiagnosticsTrace
    fun setCollectionEnabled(enabled: Boolean)
}
```

For W-018 (Settings / privacy controls):

1. Store the user's opt-in choice in DataStore (default `false`, off by default).
2. On Settings toggle change (and when applying saved preferences on startup), call:
   `diagnostics.setCollectionEnabled(enabled)`.
3. Optionally read `diagnostics.isConfigured` to indicate whether this build includes Firebase telemetry or is a
   credential-free no-op build.
4. Explain SDK-specific opt-out behaviour in the Settings privacy copy:
   - **Crashlytics:** enabling takes effect immediately; disabling calls `setCrashlyticsCollectionEnabled(false)` and
     `deleteUnsentReports()`, and takes full effect on the next app launch (Firebase SDK behaviour).
   - **Performance Monitoring:** enabling and disabling via `isPerformanceCollectionEnabled` take effect immediately and
     persist across launches.

## 5. CI and automated test behaviour

- Automated CI runs **without** `app/google-services.json`, testing the credential-free no-op path:
  ```bash
  test ! -f app/google-services.json && ./gradlew qualityCheck assembleDebug assembleRelease assembleReview assembleMinifiedSmoke
  ./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep -iE 'analytics|measurement|firebase' || echo "no firebase on release classpath (unconfigured)"
  ```
- Unit tests (`DiagnosticsTest`, `DiagnosticsSelectionTest`) verify `NoOpDiagnostics` selection, `trace(...)`
  start/stop/error/cancellation semantics, absence of Firebase classes on the unconfigured classpath, and the manifest
  opt-out defaults.
- Unit, UI, benchmark, and replay builds never send external telemetry. If a release CI pipeline later builds signed
  configured artifacts, mount `google-services.json` from the CI secret store outside the checkout and pass
  `-Pskwirl.googleServicesFile=<secret-path>` without echoing secret contents to logs.

## 6. Verification status

- **Unconfigured no-op path (T-009, 2026-12-08):** verified with `qualityCheck`, `assembleDebug`, `assembleRelease`,
  `assembleReview`, `assembleMinifiedSmoke`, and `:app:dependencies --configuration releaseRuntimeClasspath` confirming
  zero `firebase`/`analytics`/`measurement` dependencies on the unconfigured release classpath.
- **Configured path compile & plugin compatibility check (T-009, 2026-12-08):** verified with a temporary synthetic
  non-project JSON file kept outside Git (passed via `-Pskwirl.googleServicesFile` and deleted immediately after):
  `google-services` `4.6.0`, `firebase-crashlytics-gradle` `3.0.8`, `perf-plugin` `2.0.2`, and `firebase-bom` `35.2.0`
  (`firebase-crashlytics` `21.1.0`, `firebase-perf` `23.0.1`) compiled `:app:compileDebugKotlin`,
  `:app:compileReleaseKotlin`, `:app:testDebugUnitTest`, and `:app:assembleRelease` (including R8 full mode,
  `:app:lintVitalRelease`, and `:app:uploadCrashlyticsMappingFileRelease`) on AGP `9.5.3` / Gradle `9.9.3` with
  configuration cache stored, and confirmed zero `firebase-analytics` / `play-services-measurement` on
  `releaseRuntimeClasspath`.
- **Live Firebase project telemetry (Q-005):** **configured path not verified: no Firebase project** (live crash/non-fatal
  delivery, mapping symbolication, and Performance console traces remain pending until owner Firebase project access is
  available in Q-005).
