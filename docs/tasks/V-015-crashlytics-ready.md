# V-015 — Crashlytics ready to switch on
P1 · M6 · observability   Depends on: V-013, T-009, W-017, W-018   ADRs: 0006

## Goal
Owner (2026-12-10): prepare everything needed to add Crashlytics, then guide the owner through adding the Firebase
config. No secrets in Git. Live verification itself is Q-005.

## State before this task
T-009, W-017 and W-018 already provide most of this:
- Firebase plugins are applied only when `app/google-services.json` exists (or with `-Pskwirl.googleServicesFile`).
- Collection is off until the user opts in from Settings.
- Non-fatals are sanitized and traces are allow-listed.
- Mapping upload runs only with `-Pskwirl.crashlyticsUpload=true`.
- V-013 keeps the opt-in switch under Settings → About when Firebase is configured.

## Scope
In:
- Close the gap for fatal crashes. Crashlytics would send an uncaught exception's message as-is, and messages can hold
  place names, queries or coordinates. Add `SanitizingCrashHandler` (`:core:data`, no Firebase). It runs every fatal
  through `DiagnosticsSanitizer` before Crashlytics sees it. A configured-build startup task installs it.
- Update the owner setup in `docs/OBSERVABILITY.md`:
  - which packages to register;
  - a test crash with `adb shell am crash`, with no crash button in the app.
- Re-check that the configured path compiles, using a synthetic config outside the repository.

Out: live delivery evidence (Q-005), Analytics, a crash button, the Performance Gradle plugin.

## Acceptance
- [x] Fatal crashes reach the reporter with class names and stack frames only (unit test).
- [x] The default build has no Firebase on its classpath; `qualityCheck` passes.
- [x] With a synthetic config outside the repo, `:app:assembleDebug` and `:app:assembleMinifiedSmoke` pass.
- [ ] Owner: real `google-services.json` locally, opt-in, test crash visible in the console (Q-005).
