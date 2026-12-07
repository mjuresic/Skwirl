# ADR-0005 — Static analysis and formatting stack

**Status:** Proposed, finalised by T-005 (Detekt) and T-003 (Spotless). **Date:** 2026-12-07

## Context
SPEC §3.1/§4.1: Android Lint, Detekt (subject to verified compatibility), Spotless + ktlint, shared `.editorconfig`,
no overlapping rules, no core-toolchain downgrade to satisfy secondary tools. Audit: Detekt 1.23.8 is the newest
stable but targets Kotlin 2.0.x; Detekt 2.x is alpha-only (2.0.0-alpha.7) and is the line that supports AGP 9
built-in Kotlin.

## Decision
- Formatting (finalised in T-003): Spotless `8.12.0` applied at the root `build.gradle.kts` across all Kotlin (`**/*.kt`)
  and Kotlin Gradle script (`**/*.gradle.kts`) files, excluding `**/build/**` and `.agents/**` (vendored skills). Style is owned solely by ktlint `1.8.0`
  with `io.nlopez.compose.rules:ktlint:0.6.10` for Kotlin sources, configured via the root `.editorconfig`:
  - `ktlint_code_style = ktlint_official` (aligns with `kotlin.code.style=official` in `gradle.properties` and ktlint 1.x defaults).
  - `max_line_length = 140` (accommodates Compose modifier chains and named-argument calls without excessive wrapping while remaining readable in side-by-side diffs).
  - `ktlint_function_naming_ignore_when_annotated_with = Composable` (allows PascalCase `@Composable` functions).
  - Markdown, XML, Gradle wrapper scripts (`gradlew*`) and `SPEC.md` are not targeted, and `.agents/**` is explicitly excluded,
    so vendored files and Markdown line breaks remain verbatim. This deliberately narrows T-003's original "XML and
    Markdown-whitespace" scope; `.editorconfig` still governs whitespace in editors, and Android Lint covers XML.
  - IDE: `ij_kotlin_allow_trailing_comma*` hints keep Android Studio's formatter consistent with ktlint; run
    `./gradlew spotlessApply` (or the ktlint IDE plugin) rather than relying on Reformat Code.
- Lint: Android Lint on all Android modules, `abortOnError`, `warningsAsErrors` for selected checks, no baseline.
- Detekt: T-005 spikes 1.23.8 against the actual toolchain (plain + type resolution). If it runs without crashes or
  systematic false positives → adopt it, formatting rules disabled (ktlint owns style). If not → **defer Detekt**,
  record the exact error here, keep Lint + ktlint compose-rules, and add a backlog task to adopt Detekt 2.x when stable.
  Using 2.0 alpha requires an explicit owner decision recorded in this ADR.

## Consequences
Possible temporary absence of Detekt; mitigated by Lint + ktlint compose-rules. Single owner per concern prevents conflicts.
