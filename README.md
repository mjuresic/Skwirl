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
| Android Lint (both variants) | `./gradlew :app:lintDebug :app:lintRelease` |
| Detekt (syntax-only, [ADR-0005](docs/adr/0005-static-analysis-stack.md)) | `./gradlew :app:detekt` |
| JVM unit tests | `./gradlew :app:testDebugUnitTest` |
| Coverage (Kover) | `./gradlew :app:koverXmlReportDebug :app:koverHtmlReportDebug` |

Coverage reports: `app/build/reports/kover/reportDebug.xml` and `app/build/reports/kover/htmlDebug/index.html`.
They measure JVM unit tests of the debug variant only; instrumented tests do not contribute. No classes are excluded,
so compiler-generated code (e.g. Compose `ComposableSingletons`, lambda classes) counts in the totals and can lower
or shift percentages; read per-class results for the code under test rather than the headline number.

Not part of `qualityCheck`:

```bash
./gradlew :app:connectedDebugAndroidTest    # instrumented tests, needs a device or emulator
./gradlew :app:assembleRelease              # minified release build
```
