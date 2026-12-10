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
| Gradle plugins applied to `:app` | None | `com.google.gms.google-services`, `com.google.firebase.crashlytics` |
| App compile & runtime classpaths | Zero `firebase`, `analytics`, or `measurement` artifacts on `:app` compile/runtime classpaths (and all library modules) | Firebase BoM `35.2.0` + `firebase-crashlytics` + `firebase-perf` (main modules, never `-ktx`, never `firebase-analytics`) |
| `BuildConfig.FIREBASE_CONFIGURED` | `false` | `true` |
| Compiled Hilt binding | `app/src/diagnosticsNoOp/kotlin` → `NoOpDiagnostics` | `app/src/diagnosticsFirebase/kotlin` → `SanitizingDiagnostics(FirebaseDiagnosticsReporter())` |
| Crashlytics R8 mapping upload | Not applicable | Disabled by default on all build types (`false`); enabled on `release` **only** when `-Pskwirl.crashlyticsUpload=true` is passed |
| Perf automatic HTTP instrumentation | Absent | Absent on all build types |

> **Scope of the isolation claim:** in unconfigured builds, zero Firebase, Analytics or Measurement dependencies appear
> on `:app`'s compile/runtime classpaths, library classpaths, or packaged APKs. The root build declares the Firebase
> plugin aliases with `apply false`. The Performance Gradle plugin stays unapplied in both build paths.

### Layering (`Diagnostics` boundary)

- `com.mobile.skwirl.core.data.diagnostics.Diagnostics` (with `DiagnosticsTrace`, `DiagnosticsTraceName`,
  `DiagnosticsAttribute`, `WeatherTraceAttributes`, `WeatherDashboardTrace`, `CitySearchDiagnosticsTrace`, inline
  `trace(...)`, `DiagnosticsSanitizer`, `DiagnosticsReporter`, `SanitizingDiagnostics`, and `NoOpDiagnostics`) lives in
  `:core:data` with **zero** Firebase dependencies.
- `:core:domain` stays pure Kotlin with no Android, Hilt or Firebase references (ADR-0002, ADR-0006).
- `:feature:weather` depends on `:core:domain` and `:core:designsystem` only (never `:core:data`, ADR-0002) and
  exposes a minimal, domain-typed `WeatherTraces` seam (`NoOpWeatherTraces` by default) that accepts no free-form
  strings, coordinates, queries, place names or identifiers.
- `:app` is the only module that conditionally applies Firebase plugins or depends on Firebase SDKs, and binds both
  `Diagnostics` and `WeatherTraces` via Hilt (`DiagnosticsModule` in `diagnosticsNoOp` vs `diagnosticsFirebase`).

## 2. Local setup (owner-provided Firebase project)

Never commit `google-services.json`, service account credentials or signing keys.

1. In the Firebase Console, register Android app `com.mobile.skwirl`. Also register `com.mobile.skwirl.review`,
   `com.mobile.skwirl.smoke` and `com.mobile.skwirl.benchmark` if you build those variants while the config is
   present; the google-services plugin fails any variant whose package is missing from the file. `debug` and `release`
   both use `com.mobile.skwirl`.
2. Download `google-services.json` and either:
   - place it at `app/google-services.json` (already listed in `.gitignore`), or
   - keep it outside the repository and pass `-Pskwirl.googleServicesFile=/path/to/google-services.json` to Gradle.
3. Build locally without uploading mappings:
   ```bash
   ./gradlew :app:assembleRelease
   ```
   By default `CrashlyticsExtension.mappingFileUploadEnabled` is `false` for **every** build type (including `release`)
   so local or synthetic-config builds never send R8 mapping files to Google.
4. In the owner's release publishing pipeline only, explicitly opt into R8 mapping upload for `release`:
   ```bash
   ./gradlew :app:assembleRelease -Pskwirl.crashlyticsUpload=true
   ```
   `debug`, `review`, and `minifiedSmoke` always keep `mappingFileUploadEnabled = false`.
5. Never ship a production crash button. Any deliberate crash or non-fatal verification happens only in an explicitly
   enabled local test build (Q-005). No code is needed for the test crash (V-015):
   ```bash
   ./gradlew :app:installDebug                       # with the config present
   # In the app: Settings -> About -> switch on crash and performance reports.
   adb shell am crash com.mobile.skwirl              # the system throws inside the app's main thread
   adb shell am start -n com.mobile.skwirl/.MainActivity   # Crashlytics sends the report on the next launch
   ```
   The report should appear under Crashlytics -> Issues within a few minutes, with a sanitized message
   (`unknown:<exception class>`) and no place names or coordinates.

## 3. Privacy hard gate and data handling

SPEC §9.1 treats telemetry privacy as a hard gate. Privacy is enforced structurally in `Diagnostics` and
`SanitizingDiagnostics`, not only by convention:

- **Forbidden in telemetry:** raw coordinates, city search queries, searched addresses, user identifiers, route
  geometries, tokens or credentials must never appear in trace names, custom attributes, logs or Crashlytics custom
  keys.
- **Allow-listed trace names and attributes:** `Diagnostics.startTrace(...)` only accepts the six SPEC §9.1
  `DiagnosticsTraceName` enum values (`weather_dashboard_load`, `city_search_response`, `route_plan_load`,
  `route_weather_evaluation`, `map_ready`, `trip_monitor_initialization`). Attributes are restricted to the sealed
  `DiagnosticsAttribute` hierarchy (`Outcome`, `Source`, `CacheHit`, `Category`, `Stage`, `ResultCountBucket`) with
  low-cardinality enum / boolean values, plus runtime allow-list filtering and a 5-attribute cap in
  `DiagnosticsSanitizer` (unapproved keys or values are dropped before reaching `DiagnosticsReporter`).
- **Consent enforced before any SDK call (`TelemetryConsent`, W-018):** both `SanitizingDiagnostics` and
  `FirebaseDiagnosticsReporter` default in-memory collection to `false` until `setCollectionEnabled(true)` is applied
  from `TelemetryConsent`. When disabled, `startTrace(...)` returns an inert no-op trace without allocating or starting
  a Firebase `Trace`, `recordNonFatal(...)` drops exceptions before reaching Crashlytics, and opting out while a trace
  is in flight drops subsequent attributes before stopping the underlying handle.
- **Sanitized non-fatal exceptions:** `SanitizingDiagnostics.recordNonFatal(...)` ignores `CancellationException` and
  rebuilds the throwable and its cause chain into `SanitizedNonFatalException` instances containing **only** the
  low-cardinality `DiagnosticsErrorCategory`, original exception class names, and stack frames. Original exception
  messages, cause messages, and suppressed exceptions are stripped so HTTP URLs with coordinates or queries can never
  leak into Crashlytics.
- **Sanitized fatal crashes (V-015):** in configured builds a startup task wraps the Crashlytics crash handler in
  `SanitizingCrashHandler` (`:core:data`). Every uncaught exception goes through the same `DiagnosticsSanitizer` as the
  non-fatals before it reaches Crashlytics. Only class names and stack frames are kept, so an exception message that
  holds a place name or coordinates never leaves the device. ANRs carry no exception message.
- **Endpoint audit and disabled automatic HTTP/HTTPS network instrumentation (W-017):**

  | Endpoint | Request shape | Sensitive data in URL | Decision |
  |---|---|---|---|
  | Open-Meteo Forecast & Metadata (`OpenMeteoApi`) | `GET https://api.open-meteo.com/v1/forecast?latitude=...&longitude=...` | Raw coordinates (`latitude`, `longitude`) in query string | Do not auto-instrument; measure via `weather_dashboard_load` custom trace |
  | Open-Meteo Geocoding (`OpenMeteoGeocodingApi`) | `GET https://geocoding-api.open-meteo.com/v1/search?name=...` | Raw user search query (`name`) in query string | Do not auto-instrument; measure via `city_search_response` custom trace |
  | Mapbox Directions (M2) | `GET https://api.mapbox.com/directions/v5/.../{lon},{lat};{lon},{lat}` | Raw origin/destination/waypoint coordinates in URL **path** | Do not auto-instrument; measure via `route_plan_load` custom trace |

  The Performance Gradle plugin stays unapplied across `debug`, `release`, `review`, and `minifiedSmoke`. No variant
  gets the plugin's OkHttp or `HttpURLConnection` instrumentation, even with
  `-PfirebasePerformanceInstrumentationEnabled=true`. Configured builds keep the `firebase-perf` SDK for sanitized
  custom traces. Debug-only HTTP logging (`RedactedHttpLoggingInterceptor` in `OpenMeteoHttpClient`) logs only HTTP
  method, encoded path, status code or exception class simple name, and duration.

  Never emit per-frame, per-keystroke or per-GPS traces; use local Macrobenchmarks for gestures and recomposition.
- **No Firebase Analytics:** `firebase-analytics` is never added, even for Crashlytics breadcrumbs.
  - Unconfigured builds have zero `firebase`, `analytics` or `measurement` dependencies on `:app`'s compile/runtime
    classpaths.
  - Configured builds include only `firebase-crashlytics` and `firebase-perf` (no `firebase-analytics` or
    `play-services-measurement`). Note that `firebase-crashlytics` pulls the inert interop interface
    `firebase-measurement-connector` (no Analytics runtime), and `firebase-perf` pulls `firebase-config` internally for
    Firebase SDK sampling/kill-switch controls; Skwirl does not use Analytics or Remote Config.
- **What is collected when opted in (configured builds only):**
  - Crashlytics: fatal crashes, ANRs, and sanitized unexpected non-fatals (category, exception class names, stack
    frames, and allow-listed low-cardinality attributes; expected network/permission failures and coroutine
    cancellations are not reported).
  - Performance Monitoring: app startup and the six explicit `DiagnosticsTraceName` custom traces with allow-listed
    low-cardinality attributes.
  - Firebase Installations ID: managed by the Firebase SDK solely for telemetry transport/delivery, not linked to any
    user account or location history.

### Weather & search custom traces and `reportFullyDrawn()` (W-017)

All custom trace attributes are built via `WeatherTraceAttributes` in `:core:data` and validated against
`DiagnosticsSanitizer`. Coordinates, query text, place names, region/country strings, identifiers, HTTP status codes and
`WeatherError.detail` strings are never read when constructing attributes.

| Trace (`DiagnosticsTraceName`) | Start | Stop | Allow-listed attributes |
|---|---|---|---|
| `weather_dashboard_load` | (1) `WeatherDashboardViewModel` starts observing an unsettled `(Selection, clearsCount)` load, or (2) `startRefresh` starts an explicit/retry/reconnect refresh | First `WeatherUiState.Content` or `WeatherUiState.Error` emitted for initial load; repository return for refresh; `finally` on cancellation/superseding by a newer place selection or cache clear (never left open; `CancellationException` always rethrown) | `source` (`cache` \| `network`), `cache_hit` (`true` \| `false`), `outcome` (`success` \| `cancelled` \| `offline` \| `timeout` \| `network_error` \| `http_error` \| `parse_error` \| `rate_limited` \| `not_found` \| `unknown_error`) |
| `city_search_response` | `PlaceSearchViewModel.executeSearch` after the 300 ms debounce settles (one trace per settled search request; intermediate keystrokes cancelled during debounce emit zero traces) | Search result or typed error returned, or `finally` when cancelled in flight or rejected by the cross-dispatcher generation stale guard (never left open; `CancellationException` always rethrown) | `source` (`network` \| `local` when short-circuited offline), `result_count_bucket` (`0` \| `1-5` \| `6+` on `success`), `outcome` (`success` \| `cancelled` \| `offline` \| `timeout` \| `network_error` \| `http_error` \| `parse_error` \| `rate_limited` \| `not_found` \| `unknown_error`) |

- **Startup time-to-full-display (`Activity.reportFullyDrawn()`):** `WeatherHomeScreen` uses AndroidX
  `ReportDrawn` when the screen first draws `WeatherUiState.Content` or `WeatherUiState.NoPlace` (the first-run
  welcome). The activity's reporter handles the one-shot callback across recompositions, refreshes and navigation
  returns. `Loading` and `Error` skip the reporting composable.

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
    fun recordNonFatal(
        throwable: Throwable,
        category: DiagnosticsErrorCategory = DiagnosticsErrorCategory.UNKNOWN,
        attributes: Set<DiagnosticsAttribute> = emptySet(),
    )
    fun startTrace(name: DiagnosticsTraceName): DiagnosticsTrace
    fun setCollectionEnabled(enabled: Boolean)
}
```

For W-018 (Settings / privacy controls):

1. Store the user's opt-in choice in backup-excluded SharedPreferences `skwirl_privacy` behind the domain `TelemetryConsent`
   (default `false`, off by default; W-018), applied at process start by `TelemetryStartupModule`. A failed opt-out still
   disables collection for the running process.
2. On Settings toggle change (and when applying saved preferences on startup), call:
   `diagnostics.setCollectionEnabled(enabled)`.
3. Optionally read `diagnostics.isConfigured` to indicate whether this build includes Firebase telemetry or is a
   credential-free no-op build.
4. Explain SDK-specific opt-out behaviour in the Settings privacy copy:
   - **Crashlytics:** enabling takes effect immediately; disabling calls `setCrashlyticsCollectionEnabled(false)` and
     `deleteUnsentReports()`, and takes full effect on the next app launch (Firebase SDK behaviour).
   - **Performance Monitoring:** enabling and disabling via `isPerformanceCollectionEnabled` take effect immediately and
     persist across launches. Revoking consent discards in-flight custom traces. A subsequent opt-in allows only new
     traces to report.

## 5. CI and automated test behaviour

- Automated CI runs **without** `app/google-services.json`, testing the credential-free no-op path:
  ```bash
  test ! -f app/google-services.json && ./gradlew qualityCheck assembleDebug assembleRelease assembleReview assembleMinifiedSmoke
  ```
- Fail-closed classpath isolation check across all release/minified runtime classpaths (fails if Gradle fails **or**
  if any forbidden artifact is present):
  ```bash
  set -euo pipefail
  for cfg in releaseRuntimeClasspath reviewRuntimeClasspath minifiedSmokeRuntimeClasspath; do
    deps=$(./gradlew --quiet :app:dependencies --configuration "$cfg")
    if printf '%s\n' "$deps" | grep -E 'FAILED|\(n\)'; then
      echo "Unresolved dependencies on $cfg: isolation result inconclusive" >&2
      exit 1
    fi
    if printf '%s\n' "$deps" | grep -iE 'analytics|measurement|firebase'; then
      echo "FORBIDDEN dependency on $cfg" >&2
      exit 1
    fi
    echo "ok: no firebase/analytics/measurement on $cfg"
  done
  ```
- Unit tests (`DiagnosticsTest`, `WeatherDiagnosticsTracesTest`, `DiagnosticsSelectionTest`,
  `WeatherDashboardTracesTest`, `PlaceSearchTracesTest`, `WeatherFullyDrawnTest`) verify `NoOpDiagnostics` /
  `NoOpWeatherTraces` selection, `TelemetryConsent` off-by-default gating, hostile-input rejection on
  `WeatherTraceAttributes`, matched `start`/`stop` pairs across success/typed-error/cancellation/superseding flows
  without swallowing `CancellationException`, one-shot `reportFullyDrawn()`, nested exception message/URL/coordinate
  stripping via `DiagnosticsReporter`, absence of Firebase classes on the unconfigured classpath, and the manifest
  opt-out defaults.
- Unit, UI, benchmark, and replay builds never send external telemetry. If a release CI pipeline later builds signed
  configured artifacts, mount `google-services.json` from the CI secret store outside the checkout, pass
  `-Pskwirl.googleServicesFile=<secret-path>` without echoing secret contents to logs, and pass
  `-Pskwirl.crashlyticsUpload=true` only on publishing builds.

## 6. Verification status

- **Unconfigured no-op path (T-009, 2026-12-08):** verified with `qualityCheck`, `assembleDebug`, `assembleRelease`,
  `assembleReview`, `assembleMinifiedSmoke`, and the fail-closed dependency check confirming zero
  `firebase`/`analytics`/`measurement` artifacts on `releaseRuntimeClasspath`, `reviewRuntimeClasspath`, and
  `minifiedSmokeRuntimeClasspath`.
- **Configured path compile, plugin & upload-gating check (T-009, 2026-12-08):** verified with a temporary synthetic
  non-project JSON file kept outside Git (passed via `-Pskwirl.googleServicesFile` and deleted immediately after):
  - `google-services` `4.6.0`, `firebase-crashlytics-gradle` `3.0.8`, `perf-plugin` `2.0.2`, and `firebase-bom`
    `35.2.0` (`firebase-crashlytics` `21.1.0`, `firebase-perf` `23.0.1`) compiled `:app:compileDebugKotlin`,
    `:app:compileReleaseKotlin`, `:app:testDebugUnitTest`, and `:app:assembleRelease` (R8 full mode +
    `:app:lintVitalRelease`) on AGP `9.5.3` / Gradle `9.9.3` with configuration cache stored, and confirmed zero
    `firebase-analytics` / `play-services-measurement` on `releaseRuntimeClasspath`.
  - `--dry-run` confirmed `:app:uploadCrashlyticsMappingFileRelease` is **absent** from `:app:assembleRelease` by
    default and **present** only when `-Pskwirl.crashlyticsUpload=true` is passed (dry-run only; no upload executed).
- **Live Firebase project telemetry (Q-005), Crashlytics part verified 2026-12-10:** owner Firebase project, real
  `app/google-services.json` kept local and ignored by Git, debug build (`com.mobile.skwirl`) on the API 37 emulator.
  - Steps: `./gradlew :app:installDebug`, Settings → About → "Crash and performance reports" on,
    `adb shell am crash com.mobile.skwirl`, relaunch.
  - Device log (`setprop log.tag.FirebaseCrashlytics DEBUG`, reset to INFO afterwards): Crashlytics handled
    `SanitizedNonFatalException: unknown:android.app.RemoteServiceException$CrashedByAdbException`, reported
    "automatic data collection ENABLED by API" (consent switch) and "report successfully enqueued to DataTransport".
    The original message ("shell-induced crash") appeared only in the local `AndroidRuntime` logcat line, which the
    platform prints before any handler runs.
  - The owner confirmed the issue in the Firebase console (Crashlytics) the same day. No screenshot is kept in the repo.
  - Still pending: Performance console traces (`weather_dashboard_load`, `city_search_response`) and a release build
    with `-Pskwirl.crashlyticsUpload=true` for mapping symbolication.
