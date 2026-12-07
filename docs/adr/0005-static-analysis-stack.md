# ADR-0005 — Static analysis and formatting stack

**Status:** Accepted (Spotless in T-003, Detekt in T-005). **Date:** 2026-12-07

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
- Detekt (finalised in T-005): **adopt `1.23.8` for syntax-only analysis** with `io.nlopez.compose.rules:detekt:0.4.28`.
  Type-resolved analysis is **not supported** on this toolchain and is deferred.
  - Task: `./gradlew detekt` (`:app:detekt`, also run by `check`). It covers every source set under `app/src`.
  - Config: `config/detekt/detekt.yml` on top of the defaults, no baseline. It applies Detekt's documented Compose
    adjustments and disables the rules that overlap ktlint formatting and file naming. No `detekt-formatting` plugin.
  - `jdkHome` is unset on `Detekt` tasks. Without this the task crashes (see Evidence).
  - Detekt 2.x alpha is not used. It requires an explicit owner decision recorded in this ADR.

## Evidence (T-005, 2026-12-07)
Toolchain: AGP 9.5.3 (built-in Kotlin), Kotlin 2.5.0, Gradle 9.9.3, JDK 17 toolchain, JDK 25.0.4.1 daemon.

Versions read from `maven-metadata.xml` and the published POMs:
- Detekt 1.x: `1.23.8` is the newest stable
  (`https://plugins.gradle.org/m2/io/gitlab/arturbosch/detekt/io.gitlab.arturbosch.detekt.gradle.plugin/maven-metadata.xml`,
  `https://repo1.maven.org/maven2/io/gitlab/arturbosch/detekt/detekt-gradle-plugin/maven-metadata.xml`).
- Detekt 2.x: newest is `2.0.0-alpha.7` (`https://repo1.maven.org/maven2/dev/detekt/detekt-gradle-plugin/maven-metadata.xml`).
- Compose rules: `0.6.10` is newest but depends on `dev.detekt:detekt-core:2.0.0-alpha.7`; `0.4.28` is the last release
  on `io.gitlab.arturbosch.detekt:detekt-core:1.23.8` (`https://repo1.maven.org/maven2/io/nlopez/compose/rules/detekt/`).
- Compatibility table: 1.23.8 was built with Gradle 8.12.1, Kotlin 2.0.21, AGP 8.8.1 and tested up to JDK 21
  (`https://detekt.dev/docs/introduction/compatibility/`). **This project is outside that tested range.**

Observed:
1. Default plugin setup, `./gradlew detekt` (same with compose rules 0.6.10, 0.4.28 or none):
   ```
   Execution failed for task ':app:detekt' (registered by plugin 'io.gitlab.arturbosch.detekt').
   > 25.0.4.1
   Caused by: java.lang.IllegalArgumentException: 25.0.4.1
       at org.jetbrains.kotlin.com.intellij.util.lang.JavaVersion.parse(JavaVersion.java:307)
   ```
   With `jdkHome` unset the same task analyses the sources and reports findings.
2. No `detektMain` or variant tasks are registered (only `detekt`, `detektBaseline`, `detektGenerateConfig`):
   `Cannot locate tasks that match ':app:detektMain' as task 'detektMain' not found in project ':app'.`
3. Adding the debug compile classpath to `detekt` by hand (temporary probe) gives metadata errors such as:
   ```
   kotlin-stdlib-2.5.0.jar!/META-INF/kotlin-stdlib.kotlin_module: error: module was compiled with an incompatible
   version of Kotlin. The binary version of its metadata is 2.5.0, expected version is 2.
   ```
   (line cut by the log capture) and `material3 ... metadata is 2.2.0, expected version is 2.0.0`.
4. Compose rules `0.6.10` on Detekt 1.23.8 produces no Compose findings and no warning. `0.4.28` reports them.
5. Before configuration, the template code had 10 findings (`FunctionNaming` on composables, `MagicNumber` on colour
   properties, `UnusedPrivateMember` on a preview). With the documented Compose settings it is clean.
6. Planted violations (missing modifier, mutable parameter, empty/generic/swallowing catch, unused property in
   `androidTest`) fail the task. They were reverted.
7. Planted violations inside and after `when` guards, context parameters and explicit backing fields were reported.
   Genuinely invalid Kotlin produced **no parse error**, so a green run is not proof that a file was fully understood.

## Consequences
- Rules needing type information do not run or are unreliable. Do not count on Detekt for them.
- The parser is Kotlin 2.0.21. Newer syntax may be mis-analysed silently; the compiler remains the syntax authority.
- Compose rules run twice: ktlint (`0.6.10`, newer) and Detekt (`0.4.28`, for SPEC §4.1 "Compose-aware rules").
  A suppression may be needed in both. If they disagree, ktlint `0.6.10` wins and the Detekt rule is disabled.
- The Detekt plugin emits Gradle deprecation warnings (`ReportingExtension.file(String)`, removal in Gradle 10;
  `Configuration.setVisible(boolean)`, removal in Gradle 11), ending T-012's zero-warning state. Gradle 10 will need a
  newer Detekt or its removal.
- Backlog: move to Detekt 2.x when stable (type resolution, matching compose rules, drop the `jdkHome` override).
- Removal is small: the plugin alias in both build files, the `detekt` blocks in `app/build.gradle.kts`, the catalog
  entries and `config/detekt/`.
- Single owner per concern (formatting: Spotless/ktlint) prevents style conflicts.
