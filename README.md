# Skwirl

Native Android weather and route-intelligence showcase (Kotlin, Jetpack Compose). The product contract is
[SPEC.md](SPEC.md); current status is in [docs/PROGRESS.md](docs/PROGRESS.md).

## Quality gates

Needs the Android SDK (`ANDROID_HOME` or `local.properties`). The Gradle daemon runs on JDK 25 and compiles with a
JDK 17 toolchain.

```bash
./gradlew qualityCheck    # all gates below, plus coverage reports
```

| Gate | Command |
|---|---|
| Formatting (ktlint + Compose rules) | `./gradlew spotlessCheck` (fix with `./gradlew spotlessApply`) |
| One module's Lint, Detekt and unit tests | `./gradlew :core:domain:qualityCheck` (any module path) |
| Android Lint | `./gradlew :app:lintDebug :app:lintRelease` per Android module; `./gradlew :core:domain:lint` per JVM module |
| Detekt (syntax-only, [ADR-0005](docs/adr/0005-static-analysis-stack.md)) | `./gradlew detekt` |
| JVM unit tests | `./gradlew testDebugUnitTest :core:domain:test :core:testing:test` |
| Merged coverage (Kover) | `./gradlew :koverXmlReportCoverage :koverHtmlReportCoverage` |

Coverage reports (merged over `:app`, `:core:data`, `:core:designsystem`, `:core:domain`, `:feature:weather`):
`build/reports/kover/reportCoverage.xml` and `build/reports/kover/htmlCoverage/index.html`. They measure JVM unit tests
of the debug variant (Android) and `jvm` target (Kotlin modules) only; instrumented tests do not contribute.
`:core:testing` is excluded (test fakes). No classes are excluded, so compiler-generated code (e.g. Compose
`ComposableSingletons`, lambda classes, Dagger/Hilt factories) counts in the totals and can lower or shift percentages; read per-class results
for the code under test rather than the headline number.

Modules, dependency injection, debug diagnostics (StrictMode, LeakCanary) and build logic:
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

Not part of `qualityCheck`:

```bash
./gradlew :app:connectedDebugAndroidTest    # instrumented tests, needs a device or emulator
./gradlew :app:assembleRelease              # minified release build
```
