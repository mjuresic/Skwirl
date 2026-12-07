# ADR-0001 — Toolchain, SDK levels and dependency policy

**Status:** Accepted (Kotlin version finalised by T-002). **Date:** 2026-12-07

## Context
SPEC §3 requires latest stable compatible Kotlin/AGP/Gradle, explicit Java toolchain, version catalog, no dynamic
versions, and **minSdk 33 chosen by the project owner**. The Android Studio template already uses AGP 9.5.3,
Gradle 9.6.0, compileSdk/targetSdk 37, minSdk 33, Kotlin 2.2.10 (the KGP bundled by AGP 9.5.3), Java 11 source/target.
Observed versions are in `docs/DEPENDENCY_AUDIT.md`.

## Decision
- **minSdk 33** (Android 13) — not to be lowered. Enables AGSL, per-app language, notification permission model,
  non-rooted Baseline Profile generation. Newer APIs (Live Updates API 36+) gated at runtime.
- **targetSdk = 37, compileSdk = 37.1** (`release(37) { minorApiLevel = 1 }`). Both are final platforms:
  `platforms/android-37.0/source.properties` and `android-37.1/source.properties` have empty `AndroidVersion.CodeName`,
  `AndroidVersion.PreviewSdkInt=0`, `IsBaseSdk=true`. compileSdk 37.1 is required by Compose BOM 2026.12.00
  (Compose 1.13.1): with compileSdk 37.0, `:app:checkDebugAarMetadata` fails with "Dependency
  'androidx.compose.foundation:foundation-android:1.13.1' requires libraries and applications that depend on it to
  compile against version 37.1 or later of the Android APIs." targetSdk stays 37 (minor SDKs don't change runtime
  behaviour opt-ins).
- **AGP 9.5.3, Gradle 9.6.0** (keep wrapper SHA pinning). Use AGP built-in Kotlin support (no `kotlin-android` plugin).
- **Kotlin 2.5.0** (latest stable) over AGP 9.5.3's bundled KGP 2.2.10. Mechanism, as documented in
  "Choose a Kotlin Gradle plugin version" (developer.android.com/build/migrate-to-built-in-kotlin#kgp-version): declaring
  `org.jetbrains.kotlin.plugin.compose` at 2.5.0 in the root `plugins {}` block makes Gradle align KGP to that version;
  no `buildscript` classpath override needed. Evidence (T-002, 2026-12-07): `./gradlew buildEnvironment` shows
  `org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10 -> 2.5.0` and `compose-compiler-gradle-plugin:2.5.0`; clean
  `assembleDebug assembleRelease testDebugUnitTest lintDebug` BUILD SUCCESSFUL, no Kotlin compiler warnings.
  Compose compiler and serialization plugins always use the same `kotlin` catalog version. KSP 2.3.15, Hilt 2.61 and
  Room 2.8.5 compatibility with 2.5.0 is re-checked by the tasks that add them; if one fails without a supported fix,
  revisit this ADR and record the exact error.
- **JVM:** Gradle daemon JDK 25 (already configured). Explicit toolchain `kotlin { jvmToolchain(17) }` (compiles both
  Java and Kotlin with JDK 17); `compileOptions` source/target **17** (raised from template's 11). Built-in Kotlin's
  `jvmTarget` follows `targetCompatibility`. Pure-Kotlin modules use the same toolchain and target.
- Version catalog only, no dynamic versions, Compose BOM, KSP (no kapt). Stable releases only; alpha/beta only via ADR
  with isolation.

## Alternatives rejected
- Lower minSdk for reach — explicitly rejected by owner.
- Stay on template Kotlin 2.2.10 — 2.5.0 builds and tests cleanly, so staying back would violate "latest compatible stable".
- `buildscript { classpath(kotlin-gradle-plugin) }` override — redundant while a root Kotlin plugin declaration aligns KGP.
- Compose BOM older than 2026.12.00 to stay on compileSdk 37.0 — 37.1 is a final platform; raising compileSdk doesn't
  change runtime behaviour.
- Preview SDK for core — forbidden by SPEC §3.

## Consequences
Small device reach (Android 13+). Kotlin newer than AGP-bundled depends on root plugin alignment; re-verify with
`./gradlew buildEnvironment | grep kotlin-gradle-plugin` on every AGP/Kotlin upgrade (AGP 9.6 changes the default KGP to
2.4.20). CI and developer machines need SDK platform 37.1 (AGP auto-installs it when licences are accepted).
Renovate (T-011) will propose updates; each update needs a green build.
