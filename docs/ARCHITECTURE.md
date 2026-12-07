# Architecture

Pragmatic clean architecture with unidirectional data flow (SPEC §4). Module decisions: [ADR-0002](adr/0002-initial-module-structure.md).

## Module graph (T-007)

```mermaid
graph TD
    app[":app"] --> designsystem[":core:designsystem"]
    app --> weather[":feature:weather"]
    weather --> designsystem
    weather --> domain[":core:domain"]
    data[":core:data"] --> domain
    testing[":core:testing"] --> domain
```

```text
:app                 Android application: composition root (Hilt wiring from T-008, navigation, services later)
:feature:weather     Android library + Compose: weather search and dashboard UI, state holders (empty until W-xxx)
:core:designsystem   Android library + Compose: theme, tokens, reusable components (holds the template theme)
:core:data           Android library: network, cache, repositories, provider adapters (empty until W-xxx)
:core:domain         Kotlin/JVM: models, contracts, algorithms (only a wiring marker until W-001)
:core:testing        Kotlin/JVM: fakes, fixtures, test clock for domain contracts (testImplementation only)
```

`:app` will also depend on `:core:data` and `:core:domain` once T-008 binds implementations with Hilt.
`:feature:journey` (M2, J-008) and `:benchmark` (M6, Q-001) are added later.

## Rules

- `:core:domain` is pure Kotlin: no Android, Compose, Retrofit, Room, Mapbox, Firebase or AI SDKs. It uses the Kotlin JVM
  plugin, so the Android SDK is not on its classpath. JVM libraries (e.g. Retrofit) could still be added explicitly:
  `DomainPurityTest` only probes selected framework classes on the test runtime classpath, so reviewers must also check
  `:core:domain` dependency changes (`./gradlew :core:domain:dependencies`).
- Features depend on `:core:domain` contracts and `:core:designsystem`, never on `:core:data` or on another feature.
- `:core:data` implements domain contracts and never depends on UI modules.
- `:app` wires everything; it is the only module that may see every other one.
- `:core:testing` is consumed only through `testImplementation`/`androidTestImplementation`.
- No circular dependencies (Gradle rejects them).

## Build logic

Shared configuration lives in the `build-logic` included build (`build-logic/src/main/kotlin/com/mobile/skwirl/buildlogic`).
Versions come from `gradle/libs.versions.toml`; platform levels from `SkwirlBuild.kt`.

| Plugin | Applies | Used by |
|---|---|---|
| `skwirl.android.application` | `com.android.application`, SDK levels, JDK 17 toolchain, `skwirl.quality` | `:app` |
| `skwirl.android.library` | `com.android.library`, SDK levels, JDK 17 toolchain, `skwirl.quality` | `:core:data`, `:core:designsystem`, `:feature:*` |
| `skwirl.android.compose` | Compose compiler, `buildFeatures.compose`, Compose BOM + preview tooling | `:app`, `:core:designsystem`, `:feature:*` |
| `skwirl.jvm.library` | `org.jetbrains.kotlin.jvm`, JDK 17 toolchain, `skwirl.quality` | `:core:domain`, `:core:testing` |
| `skwirl.quality` | Lint policy, Detekt (syntax-only, ADR-0005), Kover `coverage` variant, module `qualityCheck` | all modules (via the above) |

There is no `skwirl.hilt` plugin yet: T-008 adds it with the first Hilt dependencies (ADR-0002).

Platform levels: compileSdk 37.1, targetSdk 37, minSdk 33 (never lower), JDK 17 toolchain.

The root `qualityCheck` runs `spotlessCheck`, every module's `qualityCheck` (Android: `lintDebug`, `lintRelease`,
`detekt`, `testDebugUnitTest`; JVM: `lint`, `detekt`, `test`) and the merged Kover report. A new module gets its gates by
applying a `skwirl.*` plugin; one that has a build file but no convention plugin fails `qualityCheck`.
