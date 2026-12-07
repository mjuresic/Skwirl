# T-008 — Hilt DI, dispatchers/clock providers, StrictMode and LeakCanary
P0 · M0 · build
SPEC: §3 bullet 4, §3 bullet 7 (java.time/clock), §4.1 bullet 4   Depends on: T-007   ADRs: 0001, 0002

## Goal
DI composition root in place with injectable `Clock` and dispatchers; debug-only diagnostics.

## Scope
In: Hilt 2.61 + KSP, `@HiltAndroidApp` Application, `@AndroidEntryPoint` MainActivity, qualifiers for IO/Default dispatchers,
`java.time.Clock` binding; debug-only StrictMode (thread + VM policies, log penalty) and LeakCanary (`debugImplementation`).
Out: repositories.

## Acceptance
- [ ] Release APK contains no LeakCanary classes and no StrictMode setup (check with `apkanalyzer` or dex listing).
- [ ] Debug app launches without StrictMode violations from our code (manual run on emulator, record result).

## Tests
Hilt test runner configured for instrumented tests (`HiltTestApplication`); one compile-time verified module test if useful.

## Validation
```bash
./gradlew qualityCheck assembleDebug assembleRelease
# emulator: $ANDROID_HOME/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk && adb logcat -d | grep -i StrictMode
```

## Commit
`build: add Hilt dependency injection and debug diagnostics`
