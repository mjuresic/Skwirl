# Build variants and release checks

How to build each variant, what R8 does to it, and how to check that the minified build still works. Setup (SDK, JDKs)
is in the [README](../README.md#build-and-run); test commands are in [Testing](TESTING.md).

## Variants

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

## Optional configuration

All of it lives in `local.properties` or untracked files, never in Git. The default build needs none of it.

| Option | Effect |
|---|---|
| `MAPBOX_PUBLIC_TOKEN=pk.…` | Mapbox Directions with live traffic and closures instead of OSRM ([ADR-0013](adr/0013-journey-routing-provider.md)) |
| `app/google-services.json` | Crashlytics and Performance, off until the user opts in ([Observability](OBSERVABILITY.md)) |
| `-Pskwirl.journey=false` | The Weather-only app |
| `-Pskwirl.disableFirebase=true` | Ignore a local `google-services.json` (used by CI and the test runs) |

## Minified smoke check

Run it on a device or emulator after changing keep rules, R8 settings or a library that uses reflection:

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
