# ADR-0001 — Toolchain, SDK levels and dependency policy

**Status:** Accepted for SDK levels and policy; Kotlin version **Proposed**, finalised by T-002. **Date:** 2026-12-07

## Context
SPEC §3 requires latest stable compatible Kotlin/AGP/Gradle, explicit Java toolchain, version catalog, no dynamic
versions, and **minSdk 33 chosen by the project owner**. The Android Studio template already uses AGP 9.5.3,
Gradle 9.6.0, compileSdk/targetSdk 37, minSdk 33, Kotlin 2.2.10 (the KGP bundled by AGP 9.5.3), Java 11 source/target.
Observed versions are in `docs/DEPENDENCY_AUDIT.md`.

## Decision
- **minSdk 33** (Android 13) — not to be lowered. Enables AGSL, per-app language, notification permission model,
  non-rooted Baseline Profile generation. Newer APIs (Live Updates API 36+) gated at runtime.
- **compileSdk = targetSdk = 37**, provided T-002 confirms API 37 is a final release; otherwise the newest final API.
- **AGP 9.5.3, Gradle 9.6.0** (latest stable; keep wrapper SHA pinning). Use AGP built-in Kotlin support.
- **Kotlin:** target the latest stable (2.5.0) if AGP 9.5.3 built-in Kotlin, KSP 2.3.15, Hilt 2.61 and Room 2.8.5 build
  and test cleanly with it; otherwise keep AGP's bundled 2.2.10 and record the exact failure here. Compose compiler and
  serialization plugins always match the KGP version.
- **JVM:** Gradle daemon JDK 25 (already configured). Compile with an explicit Java toolchain; bytecode target
  **JVM 17** (raise from template's 11) for Android modules and pure-Kotlin modules alike.
- Version catalog only, no dynamic versions, Compose BOM, KSP (no kapt). Stable releases only; alpha/beta only via ADR
  with isolation.

## Alternatives rejected
- Lower minSdk for reach — explicitly rejected by owner.
- Stay on template Kotlin 2.2.10 without evaluation — violates "latest compatible stable" unless proven necessary.
- Preview SDK for core — forbidden by SPEC §3.

## Consequences
Small device reach (Android 13+). Kotlin newer than AGP-bundled requires an explicit KGP classpath override that must
be re-verified on every AGP upgrade. Renovate (T-011) will propose updates; each update needs a green build.
