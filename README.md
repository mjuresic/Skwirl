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
./gradlew :app:assembleReview               # minified build you can install
```

## Build variants

| Variant | R8 and resource shrinking | Signing | Application ID | Use |
|---|---|---|---|---|
| `debug` | off | debug key | `com.mobile.skwirl` | development, StrictMode, LeakCanary, instrumented tests |
| `release` | on, all packages | none (unsigned APK) | `com.mobile.skwirl` | what would ship; sign outside the repository |
| `review` | as `release` | debug key | `com.mobile.skwirl.review` | try the release code on a device, next to debug |
| `minifiedSmoke` | as `release` | debug key | `com.mobile.skwirl.smoke` | never shipped; checks the minified data path |

```bash
./gradlew :app:assembleReview
adb install -r app/build/outputs/apk/review/app-review.apk
```

No variant needs a signing secret, and none is stored in the repository. Each minified build writes
`app/build/outputs/mapping/<variant>/mapping.txt`; keep the one of a distributed build to de-obfuscate its stack traces
(`retrace mapping.txt trace.txt`, in the SDK's `cmdline-tools`). `configuration.txt` next to it lists every keep rule R8
received and where it came from. The app's own rules go in `app/src/main/keepRules/`.

All variants forbid cleartext HTTP and trust only system certificates (`res/xml/network_security_config.xml`). From
Android 17 the platform itself still allows cleartext to loopback addresses, which do not leave the device.

Smoke check of the minified build (device or emulator; run it after changing keep rules, R8 settings or a library that
uses reflection):

```bash
./gradlew :app:assembleMinifiedSmoke
adb install -r app/build/outputs/apk/minifiedSmoke/app-minifiedSmoke.apk
adb shell am instrument -w com.mobile.skwirl.smoke/com.mobile.skwirl.smoke.MinifiedSmokeInstrumentation
```

It passes with `smoke=PASS` and `INSTRUMENTATION_CODE: -1`; `am instrument` exits 0 even on failure, so read the output.
It replays the recorded Open-Meteo responses through Retrofit and kotlinx.serialization, stores the result with Room,
and reads it back through `WeatherRepository` and the dashboard ViewModel from the real Hilt graph, without network.
`-e live true` adds one real request for the public Zagreb city centre.

It is a build type with its own instrumentation, not an `androidTest` with `testBuildType`: a separate test APK can only
call classes that R8 left in place, so it would need extra keep rules and would no longer test what ships. The limit:
the check's own calls are one more input to R8, so this build is close to `release` but not byte-identical to it.
