# T-009 — Firebase Crashlytics/Performance with credential-free no-op build
P0 · M0 · build/observability
SPEC: §9.1 (all), §9 para 1   Depends on: T-008   ADRs: 0006

## Goal
Firebase observability wiring that builds and runs with and without `google-services.json`, collection off by default.

## Scope
In: conditional plugin application (google-services 4.6.0, crashlytics 3.0.8, perf 2.0.2), Firebase BoM 35.2.0 with
`firebase-crashlytics` + `firebase-perf`; `Diagnostics` boundary with Firebase and no-op impls; manifest defaults disabling
collection; disable Perf auto network instrumentation per ADR-0006 investigation; `docs/OBSERVABILITY.md` (setup, privacy, CI).
Out: custom traces (W-017, J-014, G-007), settings toggle UI (W-018), live project verification (Q-005).

## Acceptance
- [ ] Without config: `assembleDebug`/`assembleRelease` succeed, no Firebase init crash, no-op Diagnostics bound.
- [ ] With config (only if owner provides one locally): build succeeds; mapping upload configured for release. Otherwise
      record "configured path not verified: no Firebase project".
- [ ] `google-services.json` gitignored; no Analytics dependency on the classpath (verify).
- [ ] ADR-0006 Accepted.

## Tests
Unit test that the no-op Diagnostics is selected when Firebase is not configured (or Gradle-level check).

## Validation
```bash
test ! -f app/google-services.json && ./gradlew qualityCheck assembleDebug assembleRelease
./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep -i analytics && echo "ANALYTICS PRESENT" || echo ok
```

## Commit
`feat(observability): integrate Firebase Crashlytics and Performance behind no-op default`
