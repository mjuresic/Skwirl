# Dependency audit

**Audit date:** 2026-12-07. **Method:** latest non-alpha/beta/rc version read from `maven-metadata.xml` on
Google Maven (`dl.google.com/android/maven2`), Maven Central and the Gradle Plugin Portal; web search for products
without public metadata. "Latest stable" ≠ "verified compatible": compatibility is only verified once a task builds
and tests with it. Update the **Verified in** column with the task ID and real result.

## Installed environment (observed)

| Item | Observed |
|---|---|
| Gradle wrapper | 9.6.0 (SHA-pinned) |
| Gradle daemon JVM | JDK 25 (`gradle-daemon-jvm.properties`, foojay resolver); Android Studio JBR 25.0.4.1 |
| Android SDK platforms | android-35, 36, 36.1, 37.0 · build-tools up to 37.0.0 |
| Emulator | AVD `Pixel_7_Pro`, system image API 37.0 arm64 only (no API 33 image installed) |
| Tools | `adb` present in SDK `platform-tools` but not on PATH; `gh` not installed; `cmdline-tools` not installed |
| Baseline build | `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL (2026-12-07, template code) |

## Toolchain and core

| Artifact | Template | Latest stable 2026-12-07 | Notes | Verified in |
|---|---|---|---|---|
| AGP `com.android.tools.build:gradle` | 9.5.3 | 9.5.3 | AGP 9 built-in Kotlin; POM bundles KGP 2.2.10 | baseline build |
| Kotlin (KGP / compose / serialization plugins) | 2.2.10 | 2.5.0 | Upgrade beyond AGP-bundled KGP must be verified (T-002) | — |
| KSP | — | 2.3.15 | KSP2 versioning decoupled from Kotlin | — |
| compileSdk / targetSdk | 37 / 37 | 37 | Platform installed; confirm API 37 is a final (non-preview) release in T-002 | baseline build |
| Compose BOM | 2026.02.01 | 2026.12.00 | Material3 1.5.0 latest stable artifact | — |
| androidx.core:core-ktx | 1.10.1 | 1.19.1 | | — |
| androidx.activity:activity-compose | 1.8.0 | 1.13.0 | | — |
| androidx.lifecycle (runtime-compose, viewmodel-navigation3) | 2.6.1 | 2.11.1 | | — |
| androidx.navigation3 | — | 1.2.2 | matches SPEC reference point | — |
| androidx.compose.material3.adaptive (+ adaptive-navigation3) | — | 1.3.0 | matches SPEC reference point | — |
| Hilt `com.google.dagger` | — | 2.61 | | — |
| androidx.hilt (lifecycle-viewmodel-compose) | — | 1.4.0 | | — |
| Room | — | 2.8.5 | KSP | — |
| DataStore | — | 1.3.0 | | — |
| WorkManager | — | 2.12.0 | only if genuinely deferrable work exists | — |
| kotlinx-coroutines | — | 1.11.0 | | — |
| kotlinx-serialization-json | — | 1.13.0 | | — |
| Retrofit | — | 3.0.0 | | — |
| OkHttp (+ mockwebserver) | — | 5.5.1 | | — |
| play-services-location | — | 21.4.0 | | — |
| core-splashscreen | — | 1.2.0 | | — |
| AppFunctions | — | 1.0.0 | P2, isolated | — |
| Mapbox Maps Android (+ Compose ext.) | — | v11.35.0 per release tracker (unverified) | Mapbox Maven returned 404 unauthenticated; likely needs a secret downloads token — verify in J-010 | — |
| Lottie Compose | — | 6.7.1 | P2 only, only if justified (D-004) | — |

## Quality, test and performance tooling

| Artifact | Latest stable | Notes | Verified in |
|---|---|---|---|
| Spotless Gradle plugin | 8.12.0 | | — |
| ktlint | 1.8.0 | via Spotless | — |
| Detekt `io.gitlab.arturbosch.detekt` | 1.23.8 | Built for Kotlin 2.0.x; AGP 9 support unconfirmed | — |
| Detekt `dev.detekt` 2.x | **none** (2.0.0-alpha.7 newest) | Alpha only → not allowed by default; see ADR-0005 | — |
| Compose rules for detekt `io.nlopez.compose.rules` | 0.6.10 | | — |
| Kover | 0.9.11 | | — |
| JUnit 4 | 4.13.2 | | baseline build |
| Turbine | 1.2.1 | | — |
| Truth | 1.4.5 | optional | — |
| AndroidX Test runner / ext-junit / espresso | 1.7.0 / 1.3.0 / 3.7.0 | | — |
| UI Automator | 2.4.1 | | — |
| Robolectric | 4.18.1 | for Roborazzi | — |
| Roborazzi | 1.81.0 | screenshot tests, ADR-0004 | — |
| Compose Preview Screenshot Testing plugin | none stable (0.0.1-alpha16) | rejected, ADR-0004 | — |
| ATF accessibility-test-framework | 2.1 | used by `enableAccessibilityChecks()` | — |
| Benchmark macro / baselineprofile plugin | 1.5.0 / 1.5.0 | | — |
| profileinstaller | 1.4.1 | | — |
| LeakCanary | 2.14 | debug only | — |

## Firebase (P0 observability, ADR-0006)

| Artifact | Latest stable | Verified in |
|---|---|---|
| Firebase BoM | 35.2.0 | — |
| `com.google.gms:google-services` | 4.6.0 | — |
| `firebase-crashlytics-gradle` | 3.0.8 | — |
| `firebase` `perf-plugin` | 2.0.2 | — |

## Re-verification command

```bash
curl -s https://dl.google.com/android/maven2/<group/path>/<artifact>/maven-metadata.xml | grep -o '<version>[^<]*' | tail
curl -s https://repo1.maven.org/maven2/<group/path>/<artifact>/maven-metadata.xml | grep -o '<release>[^<]*'
```
