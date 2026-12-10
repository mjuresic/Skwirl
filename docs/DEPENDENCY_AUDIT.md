# Dependency audit

**Audit date:** 2026-12-07. **Method:** latest non-alpha/beta/rc version read from `maven-metadata.xml` on
Google Maven (`dl.google.com/android/maven2`), Maven Central and the Gradle Plugin Portal; web search for products
without public metadata. "Latest stable" ≠ "verified compatible": compatibility is only verified once a task builds
and tests with it. Update the **Verified in** column with the task ID and real result.

**T-002 note (2026-12-07):** in the T-002 run, outbound HTTP (curl/WebFetch) wasn't permitted, so nothing was re-read from
maven-metadata. The "latest stable" values below are from this audit, made the same day. Gradle resolved every T-002
catalog version successfully. **Lead re-verification (same day):** live maven-metadata confirmed AGP 9.5.3, Compose BOM
2026.12.00, core-ktx 1.19.1, activity-compose 1.13.0, lifecycle 2.11.1, androidx.test ext-junit 1.3.0, espresso-core 3.7.0
and Kotlin 2.5.0 as latest stable. The build lint reported that Gradle 9.9.3 is newer than the 9.6.0 wrapper; that follow-up
was completed in T-012 (verified against `services.gradle.org`, wrapper upgraded to 9.9.3).

## Installed environment (observed)

| Item | Observed |
|---|---|
| Gradle wrapper | 9.9.3 (SHA-256 pinned, `validateDistributionUrl=true`; upgraded from 9.6.0 in T-012) |
| Gradle daemon JVM | JDK 25 (`gradle-daemon-jvm.properties`, foojay resolver); Android Studio JBR 25.0.4.1 |
| Android SDK platforms | android-35, 36, 36.1, 37.0, 37.1 (37.1 auto-installed by AGP during T-002) · build-tools up to 37.0.0 |
| Emulator | AVD `Pixel_7_Pro`, system image API 37.0 arm64 only (no API 33 image installed) |
| Tools | `adb` present in SDK `platform-tools` but not on PATH; `gh` not installed; `cmdline-tools/latest` present as of T-008 (`apkanalyzer`) |
| Baseline build | `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL (2026-12-07, template code) |

## Toolchain and core

| Artifact | Template | Latest stable 2026-12-07 | Notes | Verified in |
|---|---|---|---|---|
| AGP `com.android.tools.build:gradle` | 9.5.3 | 9.5.3 | AGP 9 built-in Kotlin; POM bundles KGP 2.2.10 | T-002 ✅ |
| Gradle wrapper | 9.6.0 | 9.9.3 | `gradle-9.9.3-bin.zip`, distribution SHA-256 pinned, `validateDistributionUrl=true` (`services.gradle.org`, 2026-12-07) | T-012 ✅ (clean debug+release build, unit tests, lint `--warning-mode=all`, zero Gradle deprecation warnings, config cache reuse) |
| Kotlin (KGP / compose / serialization plugins) | 2.2.10 | 2.5.0 | KGP aligned to 2.5.0 via root `kotlin-compose` plugin (`buildEnvironment`: `2.2.10 -> 2.5.0`), ADR-0001 | T-002 ✅ KGP + Compose compiler (build+test+lint); serialization plugin 2.5.0 W-002 ✅ |
| Build-logic plugin APIs (T-007) | — | catalog versions | `compileOnly` in `build-logic`: `com.android.tools.build:gradle`, `kotlin-gradle-plugin`, `compose-compiler-gradle-plugin`, `detekt-gradle-plugin`, `kover-gradle-plugin`, all on the existing `agp`/`kotlin`/`detekt`/`kover` refs; `com.android.library`, `com.android.lint` (AGP artifact) and `org.jetbrains.kotlin.jvm` (KGP artifact) add no new versions. `buildEnvironment` still shows `kotlin-gradle-plugin:2.2.10 -> 2.5.0` | T-007 ✅ |
| KSP | — | 2.3.15 | KSP2 versioning decoupled from Kotlin; works with Kotlin 2.5.0 and AGP built-in Kotlin. **Incremental builds need the empty class output workaround** ([ksp#3334](https://github.com/google/ksp/issues/3334), ADR-0002); recheck on every upgrade | T-008 ✅ (`:app`, `:core:data`; debug, release, androidTest); T-014 ✅ with the workaround (incremental debug, release, unit test) |
| compileSdk / targetSdk | 37 / 37 | 37.1 / 37 | Both final (`source.properties`: empty CodeName, PreviewSdkInt=0). compileSdk 37.1 required by Compose 1.13.1 AAR metadata | T-002 ✅ |
| JVM bytecode / toolchain | 11 / none | 17 / `jvmToolchain(17)` | ADR-0001 | T-002 ✅ |
| Compose BOM | 2026.02.01 | 2026.12.00 | Compose 1.13.1; needs compileSdk ≥ 37.1. Material3 1.5.0 latest stable artifact | T-002 ✅ |
| androidx.core:core-ktx | 1.10.1 | 1.19.1 | | T-002 ✅ |
| androidx.activity:activity-compose | 1.8.0 | 1.13.0 | | T-002 ✅ |
| androidx.lifecycle (runtime-ktx now; runtime-compose, viewmodel-navigation3 later) | 2.6.1 | 2.11.1 | catalog key `lifecycle` | T-002 ✅ |
| androidx.navigation3 (`-runtime`, `-ui`) | — | 1.2.2 | matches SPEC reference point; 1.3.0 is alpha only. Apache-2.0 | W-007 ✅ (`qualityCheck`; back stack restored after process death on API 37) |
| androidx.compose.material3.adaptive:adaptive | — | 1.3.0 | matches SPEC reference point; version from the Compose BOM; 1.4.0 is alpha only. `adaptive-navigation3` not added yet. Apache-2.0 | W-007 ✅ |
| `material3-adaptive-navigation-suite` | — | 1.5.0 | version from the Compose BOM; 1.6.0 is alpha only. Apache-2.0 | W-007 ✅ |
| `lifecycle-viewmodel-navigation3` | — | 2.11.1 | `lifecycle` ref; 2.12.0 is alpha only. Apache-2.0 | W-007 ✅ (build; no ViewModel uses it yet) |
| `kotlinx-serialization-core` | — | 1.13.0 | `@Serializable` nav keys in `:app`, `kotlinxSerialization` ref. Apache-2.0 | W-007 ✅ |
| Hilt `com.google.dagger` (`hilt-android`, `-compiler`, `-android-testing`, Gradle plugin) | — | 2.61 | **Needs the `kotlin-metadata-jvm` constraint below on Kotlin 2.5.0** | T-008 ✅ with the constraint (`qualityCheck`, debug + release assemble, 4 instrumented tests on API 37) |
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | — | 2.5.0 | KSP processor classpaths only (`skwirl.hilt`), tied to `kotlin`. Replaces Dagger's 2.3.21, [dagger#5415](https://github.com/google/dagger/issues/5415) | T-008 ✅ (`2.3.21 -> 2.5.0`) |
| androidx.hilt (lifecycle-viewmodel-compose) | — | 1.4.0 | | — |
| Room (`room-runtime`, `room-ktx`, `room-compiler`, `room-testing` (W-012, tests only), `androidx.room` Gradle plugin) | — | 2.8.5 | KSP (`kotlin-metadata-jvm` constraint from `skwirl.hilt`), schema export via `room { schemaDirectory(...) }`, Apache-2.0 | W-004 ✅ (`:core:data` Robolectric unit tests + `qualityCheck` + schema v1 export) |
| DataStore | — | 1.3.0 | | — |
| WorkManager | — | 2.12.0 | only if genuinely deferrable work exists | — |
| kotlinx-coroutines (BOM, `-core`, `-test`) | — | 1.11.0 | BOM constrains the app runtime too; without it the app resolved 1.9.0 transitively while unit tests ran 1.11.0 | T-006 ✅ (unit tests; release assemble); W-001 ✅ (`-core` in `:core:domain`, `:core:domain:test` + `qualityCheck`) |
| kotlinx-serialization-json (+ `org.jetbrains.kotlin.plugin.serialization` on the `kotlin` ref) | — | 1.13.0 | Runtime 1.13.0 with compiler plugin 2.5.0. Apache-2.0 | W-002 ✅ (`:core:data` unit tests + `qualityCheck`); T-010 ✅ (minified, see below) |
| Retrofit | — | 3.0.0 | No converter artifact: bodies are parsed in `:core:data` (ADR-0009). Its POM asks for OkHttp 4.12.0, resolved to 5.5.1. Apache-2.0 | W-002 ✅ (unit tests); T-010 ✅ (minified, see below) |
| OkHttp (+ `mockwebserver3`, test only) | — | 5.5.1 | Android variant `okhttp-android` runs in JVM unit tests. Apache-2.0 | W-002 ✅ (unit tests); T-010 ✅ (minified, see below) |
| play-services-location | — | 21.4.0 | | — |
| core-splashscreen | — | 1.2.0 | | — |
| AppFunctions | — | 1.0.0 | P2, isolated | — |
| Mapbox Maps Android (+ Compose ext.) | — | v11.35.0 per release tracker (unverified) | Mapbox Maven returned 404 unauthenticated; likely needs a secret downloads token — verify in J-010 | — |
| MapLibre Native Android `org.maplibre.gl:android-sdk` | — | 13.8.0 (2026-12-10, Maven Central; the `20xx.xx.x-globe` builds are a separate experimental track) | Keyless Journey map on OpenFreeMap tiles (ADR-0014). Only `JourneyRouteMap.kt` uses it. BSD-2-Clause | V-006 (debug build, emulator: map, route, checkpoints, dark style) |
| Lottie Compose | — | 6.7.1 | P2 only, only if justified (D-004) | — |

V-011 adds no dependency or provider (ADR-0015). Road names come from the `steps` of the existing OSRM or Mapbox
response (same OSRM demo terms: ≤ 1 request/s, OSM attribution already shown). Towns come from the platform
`android.location.Geocoder` that the Weather tab already uses, with coarse 0.01° points, one at a time, cached.
Photon and Nominatim were not added.

V-012 adds no dependency. It adds one keyless provider: the FOSSGIS Valhalla server
(`valhalla1.openstreetmap.de/trace_attributes`, verified 2026-12-10). Its terms are a valid User-Agent, at most 1 request per
second, OSM attribution and a "fix the map" link, and no heavy use. Requests are 190 km slices, at most 10 per trip, sent
only after a plan is shown (ADR-0016). With a token, the Mapbox route uses the `driving-traffic` profile for live incidents.

## Quality, test and performance tooling

| Artifact | Latest stable | Notes | Verified in |
|---|---|---|---|
| Spotless Gradle plugin | 8.12.0 | | — |
| ktlint | 1.8.0 | via Spotless | — |
| Detekt `io.gitlab.arturbosch.detekt` | 1.23.8 | Built for Kotlin 2.0.21. Syntax-only here: `jdkHome` unset for JDK 25, no type resolution or variant tasks, ADR-0005 | T-005 ✅ (syntax-only `detekt`) |
| Detekt `dev.detekt` 2.x | **none** (2.0.0-alpha.7 newest) | Alpha only → not allowed by default; see ADR-0005 | — |
| Compose rules `io.nlopez.compose.rules:ktlint` | 0.6.10 | via Spotless | T-003 ✅ |
| Compose rules `io.nlopez.compose.rules:detekt` | 0.6.10 | **Pinned to 0.4.28**: last release for Detekt 1.x; 0.5+ targets 2.x alpha and is silently ignored by 1.x | T-005 ✅ (0.4.28) |
| Kover `org.jetbrains.kotlinx.kover` | 0.9.11 | AGP 9 supported since 0.9.4/0.9.5. Its report tasks call the deprecated `Task.getAnt()` (removal in Gradle 10) | T-006 ✅ (XML + HTML, AGP 9.5.3 built-in Kotlin); T-007 ✅ (merged root `coverage` variant over Android `debug` + Kotlin `jvm`) |
| JUnit 4 | 4.13.2 | | T-002 ✅, T-006 ✅ |
| Turbine `app.cash.turbine:turbine` | 1.2.1 | | T-006 ✅ |
| Truth | 1.4.5 | optional; not adopted in T-006, JUnit assertions suffice | — |
| AndroidX Test core / runner / ext-junit / espresso | 1.7.0 / 1.7.0 / 1.3.0 / 3.7.0 | ext-junit + espresso in catalog since T-002 (template had 1.1.5 / 3.5.1); core + runner added in T-006. 1.8.0 / 1.4.0 / 3.8.0 lines are alpha only | T-006 ✅ (instrumented launch smoke test 1/1 on Pixel_7_Pro AVD, Android 17; API 33 not tested) |
| `androidx.test.uiautomator:uiautomator` | 2.4.1 | `:app` androidTest only. Released 2026-11-04, verified 2026-12-09. [AndroidX release notes](https://developer.android.com/jetpack/androidx/releases/test-uiautomator#2.4.1) | W-015 |
| Robolectric | 4.18.1 | JVM Compose tests in `:core:designsystem` (also Roborazzi later) and Room in-memory tests in `:core:data`. Runs SDK 33: the test JVM is the JDK 17 toolchain and SDK 36+ needs Java 21. Downloads its `android-all` jar from Maven Central on first run | W-006 ✅ (JVM Compose tests, native graphics); W-004 ✅ (`:core:data` Room in-memory tests) |
| Compose UI test (`ui-test-junit4`, `ui-test-junit4-accessibility`, `ui-test-manifest`), `foundation` | BOM (1.13.1) | `enableAccessibilityChecks()` needs API 34+ **and a device**: under Robolectric ATF stops at `AndroidComposeView` and reports every check NOT_RUN | W-006 ✅ (JVM semantics tests; ATF checks 4/4 on Pixel_7_Pro AVD, Android 17) |
| Roborazzi | 1.79.0 | JVM screenshot tests and Gradle plugin, ADR-0004 | W-016 ✅ (`:feature:weather` record + verify with AGP 9.5.3, Gradle 9.9.3 configuration cache, Robolectric 4.18.1 SDK 33; a missing or wrong golden fails the gate) |
| Compose Preview Screenshot Testing plugin | none stable (0.0.1-alpha16) | rejected, ADR-0004 | — |
| ATF accessibility-test-framework | 4.1.1 (transitive) | used by `enableAccessibilityChecks()`; version comes from `ui-test-junit4-accessibility` 1.13.1, not pinned by us | W-006 ✅ (instrumented) |
| AndroidX Macrobenchmark `androidx.benchmark:benchmark-macro-junit4` | 1.5.0 | Stable 2026-09-09. Test APK only. [AndroidX Benchmark release notes](https://developer.android.com/jetpack/androidx/releases/benchmark#1.5.0) | Q-001 benchmark build and emulator profile generation verified at `b67c017` (2026-12-09) |
| Baseline Profile Gradle plugin `androidx.baselineprofile` | 1.5.0 | Stable 2026-09-09. The Benchmark train supports the AGP 9 DSL. [AndroidX Benchmark release notes](https://developer.android.com/jetpack/androidx/releases/benchmark#1.5.0), [plugin marker](https://dl.google.com/dl/android/maven2/androidx/baselineprofile/group-index.xml) | Q-001 build and emulator profile generation verified at `b67c017` (2026-12-09) |
| AndroidX ProfileInstaller `androidx.profileinstaller:profileinstaller` | 1.4.1 | Stable 2024-10-02. App runtime. [AndroidX ProfileInstaller release notes](https://developer.android.com/jetpack/androidx/releases/profileinstaller#1.4.1) | Q-001 emulator profile generation and release APK packaging verified at `b67c017` (2026-12-09) |
| LeakCanary | 2.14 | debug only; 3.0 is alpha (the metadata `<release>` points at `3.0-alpha-9`) | T-008 ✅ (starts on API 37; absent from release dex and manifest) |

**T-006 re-verification (2026-12-07)**, `maven-metadata.xml` read for each:
- `https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-test/maven-metadata.xml` → 1.11.0
- `https://repo1.maven.org/maven2/app/cash/turbine/turbine/maven-metadata.xml` → 1.2.1
- `https://plugins.gradle.org/m2/org/jetbrains/kotlinx/kover/org.jetbrains.kotlinx.kover.gradle.plugin/maven-metadata.xml` → 0.9.11
  (changelog: `https://raw.githubusercontent.com/Kotlin/kotlinx-kover/main/CHANGELOG.md`)
- `https://dl.google.com/android/maven2/androidx/test/{core,runner}/maven-metadata.xml` → 1.7.0;
  `.../test/ext/junit/` → 1.3.0; `.../test/espresso/espresso-core/` → 3.7.0
- `https://dl.google.com/android/maven2/androidx/compose/compose-bom/maven-metadata.xml` → 2026.12.00 (Compose UI test)
- `https://repo1.maven.org/maven2/junit/junit/maven-metadata.xml` → 4.13.2;
  `https://repo1.maven.org/maven2/com/google/truth/truth/maven-metadata.xml` → 1.4.5

**W-006 verification (2026-12-07)**, `maven-metadata.xml` read for each:
- `https://repo1.maven.org/maven2/org/robolectric/robolectric/maven-metadata.xml` → 4.18.1 (4.19 is beta only)
- `https://dl.google.com/android/maven2/androidx/compose/compose-bom/maven-metadata.xml` → 2026.12.00; its POM maps
  `ui-test-junit4-accessibility` to 1.13.1

**T-008 verification (2026-12-07)**, `maven-metadata.xml` read for each:
- `https://repo1.maven.org/maven2/com/google/dagger/hilt-android/maven-metadata.xml` → 2.61 (same for
  `hilt-compiler`, `hilt-android-gradle-plugin`); release notes: `https://github.com/google/dagger/releases`
- `https://repo1.maven.org/maven2/com/google/devtools/ksp/symbol-processing-gradle-plugin/maven-metadata.xml` → 2.3.15;
  release notes: `https://github.com/google/ksp/releases`
- `https://repo1.maven.org/maven2/com/squareup/leakcanary/leakcanary-android/maven-metadata.xml` → latest non-alpha 2.14
- `https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-metadata-jvm/maven-metadata.xml` → 2.5.0 listed
**T-014 verification (2026-12-08)**:
- `https://repo1.maven.org/maven2/com/google/devtools/ksp/symbol-processing-gradle-plugin/maven-metadata.xml` → 2.3.15 is
  still the latest, so no newer release can fix #3334. [ksp#3315](https://github.com/google/ksp/pull/3315) (merged
  2026-12-05, unreleased) handles unreadable snapshot files; from its diff it does not cover this mismatch on an
  incremental run.

**W-002 verification (2026-12-07)**, `maven-metadata.xml` read for each:
- `https://repo1.maven.org/maven2/com/squareup/retrofit2/retrofit/maven-metadata.xml` → 3.0.0
- `https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp/maven-metadata.xml` and `.../okhttp3/mockwebserver3/` → 5.5.1
- `https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-serialization-json/maven-metadata.xml` → 1.13.0
- `https://plugins.gradle.org/m2/org/jetbrains/kotlin/plugin/serialization/org.jetbrains.kotlin.plugin.serialization.gradle.plugin/maven-metadata.xml`
  → 2.5.0
- Licence (SPEC §9): the POMs of retrofit 3.0.0, okhttp and mockwebserver3 5.5.1 and kotlinx-serialization-json 1.13.0 on
  Maven Central each declare Apache License 2.0.

**W-007 verification (2026-12-07)**, `maven-metadata.xml` read for each, under `https://dl.google.com/android/maven2/`:
- `androidx/navigation3/navigation3-runtime/maven-metadata.xml` and `.../navigation3-ui/` → 1.2.2
- `androidx/lifecycle/lifecycle-viewmodel-navigation3/maven-metadata.xml` → 2.11.1
- `androidx/compose/material3/adaptive/adaptive/maven-metadata.xml` → 1.3.0
- `androidx/compose/material3/material3-adaptive-navigation-suite/maven-metadata.xml` → 1.5.0
- `androidx/compose/compose-bom/2026.12.00/compose-bom-2026.12.00.pom` maps `adaptive` to 1.3.0 and the navigation suite
  to 1.5.0
- `https://repo1.maven.org/maven2/org/jetbrains/kotlinx/kotlinx-serialization-core/maven-metadata.xml` → 1.13.0
- Licence (SPEC §9): each of these POMs declares Apache License 2.0.

**W-004 verification (2026-12-07)**, `maven-metadata.xml` and POM read on Google Maven:
- `https://dl.google.com/android/maven2/androidx/room/room-runtime/maven-metadata.xml` → 2.8.5 (same for `room-ktx`,
  `room-compiler`, `room-testing`, `room-gradle-plugin`, and plugin marker `androidx.room.gradle.plugin`)
- Licence (SPEC §9): `room-runtime-2.8.5.pom` declares The Apache Software License, Version 2.0.
- Compatibility: verified with Kotlin 2.5.0, KSP 2.3.15, AGP 9.5.3, Gradle 9.9.3 (configuration cache stored), Hilt
  2.61, and Robolectric 4.18.1 (`sdk = 33`).

## R8, keep rules and shrinking (T-010, checked 2026-12-08)

AGP 9.5.3: `buildTypes { release { optimization { enable = true } } }` enables R8 and optimized resource shrinking and
adds the default Android rules; `packageScope` defaults to `**` and keep rules come from `src/<sourceSet>/keepRules`.
R8 full mode is the default (`android.enableR8.fullMode` is not set). `initWith` copies the `optimization` block.
Sources: [Enable app optimization](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization);
`Optimization.kt` in `gradle-api-9.5.3-sources.jar`, `OptimizationImpl.kt` and `BooleanOption.kt` in
`gradle-9.5.3-sources.jar`.

The template's `packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")` (experimental) is removed: it left app,
Dagger, Retrofit and OkHttp code unshrunk and unobfuscated. Release APK: 4 574 766 bytes with it, 2 591 788 without
(debug: 39 751 456; same sources, 2026-12-08).

No app or `:core:data` keep rules are needed. Rules read inside the resolved artifacts, and seen in R8's
`configuration.txt`:

| Library | Shipped rules cover | Upstream guidance |
|---|---|---|
| Retrofit 3.0.0 (`META-INF/proguard/retrofit2.pro`) | service interfaces, generic signatures of return types and `suspend`, annotations | [README](https://github.com/square/retrofit/tree/3.0.0): R8 applies them automatically |
| kotlinx.serialization 1.13.0 (`META-INF/com.android.tools/r8/`) | `Companion`, `serializer()`, annotations of `@Serializable` classes | [README, Android](https://github.com/Kotlin/kotlinx.serialization/tree/v1.13.0#android): extra rules only for **named** companion objects (Skwirl has none) |
| OkHttp 5.5.1 (`proguard.txt` in the AAR) | `-dontwarn` for optional platforms | [README](https://github.com/square/okhttp/tree/parent-5.5.1) |
| Room 2.8.5 (`proguard.txt`) | constructor of `RoomDatabase` subclasses, so `*_Impl` can be created | rules in the artifact |
| Dagger / Hilt 2.61 | entry point interfaces, ViewModel key names | rules in the artifacts |

Network security config: apps targeting API 28+ already default to no cleartext and system CAs only; Skwirl states it
explicitly. [Network security configuration](https://developer.android.com/privacy-and-security/security-config) also
documents the implicit loopback cleartext allowance on API 37+.

Runtime check: `minifiedSmoke` build type (README, "Build variants"), passed on an API 37 emulator. With Retrofit's
rules ignored, the same check crashed with `ClassCastException`.

## Bundled fonts (W-021, not Gradle dependencies)

Two font assets, no catalog entry. Full provenance, SHA-256 and the reproducible subset command:
`core/designsystem/fonts/README.md` (script `core/designsystem/fonts/subset-fonts.sh`).

| Asset | Source (`google/fonts` commit `1179807583d55291a13604e30b6affd988d08bb4`, `main` on 2026-12-08) | Licence | Shipped | Verified in |
|---|---|---|---|---|
| `skwirl_fraunces.ttf` | `ofl/fraunces/Fraunces[SOFT,WONK,opsz,wght].ttf`, 360,440 B; instanced to wght 300–600, opsz 20–144, SOFT 50–100, WONK 0; subset latin + latin-ext | SIL OFL 1.1 (`OFL.txt`, no Reserved Font Name; `METADATA.pb` license "OFL") | 231,908 B | W-021 ✅ (variation axes render in Robolectric native graphics, API 33; not yet seen on a device) |
| `skwirl_inter.ttf` | `ofl/inter/Inter[opsz,wght].ttf`, 876,576 B; instanced to wght 400–600, opsz 14; subset latin + latin-ext, all layout features (`tnum`) | SIL OFL 1.1 (as above) | 154,864 B | W-021 ✅ (as above) |

Build tool used only to make the files (not shipped, not in Gradle): fontTools 4.56.0 from PyPI in a throwaway venv.
The fonts must appear in the in-app open-source notices (W-018).

## Firebase (P0 observability, ADR-0006)

| Artifact | Latest stable (2026-12-08) | Licence | Notes | Verified in |
|---|---|---|---|---|
| `com.google.firebase:firebase-bom` | 35.2.0 | Apache-2.0 | Maps `firebase-crashlytics` → `21.1.0`, `firebase-perf` → `23.0.1` (main modules; `-ktx` modules discontinued). Applied only when Firebase config exists; never `firebase-analytics` | T-009 ✅ (unconfigured no-op path: absent from classpath; configured compile + R8 + unit tests checked with temporary synthetic config outside Git; live Firebase project telemetry pending Q-005) |
| `com.google.gms:google-services` (`com.google.gms.google-services`) | 4.6.0 | Apache-2.0 | Root `apply false`; applied to `:app` only when `app/google-services.json` or `-Pskwirl.googleServicesFile` exists | T-009 ✅ (AGP 9.5.3, Gradle 9.9.3, config cache stored) |
| `com.google.firebase:firebase-crashlytics-gradle` (`com.google.firebase.crashlytics`) | 3.0.8 | Apache-2.0 | Conditional on config; `mappingFileUploadEnabled` defaults to `false` (enabled for `release` only with `-Pskwirl.crashlyticsUpload=true`) | T-009 ✅ (AGP 9.5.3, Gradle 9.9.3, config cache stored; `--dry-run` gating verified) |
| `com.google.firebase:perf-plugin` (`com.google.firebase.firebase-perf`) | 2.0.2 | Apache-2.0 | Conditional on config; `setInstrumentationEnabled(false)` on all build types (ADR-0006 privacy gate) | T-009 ✅ (AGP 9.5.3, Gradle 9.9.3, config cache stored) |

**T-009 verification (2026-12-08)**, `maven-metadata.xml` and POMs read on Google Maven (`https://dl.google.com/android/maven2/`):
- `com/google/firebase/firebase-bom/maven-metadata.xml` → `35.2.0`; `firebase-bom-35.2.0.pom` maps `firebase-crashlytics` to `21.1.0` and `firebase-perf` to `23.0.1` (both POMs declare Apache-2.0; neither pulls `firebase-analytics` or `play-services-measurement`; `firebase-crashlytics` pulls the inert interop interface `firebase-measurement-connector:20.0.1` and `firebase-perf` pulls `firebase-config:24.0.1` internally).
- `com/google/gms/google-services/maven-metadata.xml` → `4.6.0` (plugin marker `com.google.gms.google-services.gradle.plugin-4.6.0.pom`, Apache-2.0).
- `com/google/firebase/firebase-crashlytics-gradle/maven-metadata.xml` → `3.0.8` (plugin marker `com.google.firebase.crashlytics.gradle.plugin-3.0.8.pom`, Apache-2.0).
- `com/google/firebase/perf-plugin/maven-metadata.xml` → `2.0.2` (plugin marker `com.google.firebase.firebase-perf.gradle.plugin-2.0.2.pom`, Apache-2.0).
- Firebase docs read (2026-12-08): `https://firebase.google.com/docs/perf-mon/disable-sdk?platform=android` (`firebase_performance_collection_enabled` vs `firebase_performance_collection_deactivated`, `instrumentationEnabled`) and `https://firebase.google.com/docs/crashlytics/android/customize-crash-reports` (`firebase_crashlytics_collection_enabled`, `setCrashlyticsCollectionEnabled`).

## Roborazzi release evidence · 2026-12-08

The official release history lists 1.81.0 on December 2 and 1.80.0 on November 30. The newest stable release at least 14 days old was 1.79.0, published November 12. Maven Central lists the matching plugin under Apache-2.0. [GitHub releases](https://github.com/takahirom/roborazzi/releases) · [1.79.0 release](https://github.com/takahirom/roborazzi/releases/tag/1.79.0) · [Plugin POM](https://repo.maven.apache.org/maven2/io/github/takahirom/roborazzi/roborazzi-gradle-plugin/1.79.0/roborazzi-gradle-plugin-1.79.0.pom)

## Re-verification command

```bash
curl -s https://dl.google.com/android/maven2/<group/path>/<artifact>/maven-metadata.xml | grep -o '<version>[^<]*' | tail
curl -s https://repo1.maven.org/maven2/<group/path>/<artifact>/maven-metadata.xml | grep -o '<release>[^<]*'
```
