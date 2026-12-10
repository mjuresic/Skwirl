# ADR-0004 — Screenshot testing with Roborazzi

**Status:** Accepted. **Date:** 2026-12-08

## Context
SPEC §10/§10.1 require screenshot regression via *compatible stable* tooling. Google's Compose Preview Screenshot
Testing plugin has only alpha releases (0.0.1-alpha16 on 2026-12-07). Candidates: Roborazzi 1.81.0 (Robolectric,
JVM, stable), Paparazzi 1.3.5 (layoutlib, stable). Roborazzi 1.81.0 (2 December) and 1.80.0 (30 November) were less
than two weeks old when the dependency was added, so 1.79.0 (12 November), the newest stable release past that age, is
pinned (`docs/DEPENDENCY_AUDIT.md`, "Roborazzi release evidence").

## Decision
Use **Roborazzi 1.79.0** with Robolectric Native Graphics on the JVM: runs in credential-free CI without an emulator, works
with Compose semantics and Hilt-free composables, can capture previews. Pin fonts, locale, time zone, theme, font
scale and disable animations in fixtures.

## Alternatives rejected
Compose Preview Screenshot Testing (alpha); Paparazzi (layoutlib lags new AGP/compileSdk more often, weaker semantics
interop). Revisit if the Google plugin reaches stable.

## Consequences
Robolectric rendering differs slightly from devices; screenshots are regression evidence, not device fidelity proof.

## Recording and verification

Run `./gradlew recordRoborazziDebug` after an intentional visual change. Review the PNG diff under
`feature/weather/src/test/screenshots/`. Run `./gradlew verifyRoborazziDebug` to compare against those files.
The `skwirl.screenshot` convention plugin adds the Debug verification task to the module's `qualityCheck`, which the
root `qualityCheck` depends on. The gate never records. Screenshot tests are never skipped: on a plain unit-test run they
compose every state and `captureRoboImage` does nothing.

The 48 images use bundled fonts, API 33 Native Graphics, mdpi, US English and UTC. Dashboard and search use
fixed presentation samples. The saved-places sheet derives row times from a fixed clock. Compact and expanded
dashboard and search frames measure 393 × 852 and 1040 × 852 pixels. The compact dashboard content and search
results and the saved-places sheet also run at font scale 2.0. All cases use the reduced-motion theme and wait for
Compose to settle.

Determinism evidence (2026-12-08, lead run): after one `recordRoborazziDebug`, `verifyRoborazziDebug` passed twice in a
row and once more with `--rerun-tasks`; replacing one golden with another image made verification fail (exit 1), so
the gate catches regressions. The first recording attempt hit a transient `java.io.EOFException` from the unit-test
JVM and passed on retry.

After the review fixes (2026-12-09): a forced re-record produced byte-identical files for all 48 images,
`verifyRoborazziDebug` passed twice and once more with `--rerun-tasks`, and a missing plus a swapped golden failed
`:feature:weather:qualityCheck` without recording anything.

## Addendum 2026-12-10: Linux CI is the golden source

The first CI run on GitHub (Ubuntu 24.04, x64) failed 8 `WeatherScreenshotTest` cases against the macOS arm64
goldens. The diffs were antialiasing on curved edges only (clouds, sun, arcs, rounded corners); text, layout and
colours matched. A tolerance would have hidden that noise but also small real regressions, so the goldens are now
recorded on CI instead (`ScreenshotConventionPlugin`):

- CI verifies on every push. A `screenshots/…` branch records and uploads the images in the CI artifact; they are
  committed from there.
- Local `qualityCheck` skips verification, since a Mac cannot match Linux goldens. `-Pskwirl.verifyScreenshots=true`
  forces it; `compareRoborazziDebug` shows changes.
- Trade-off: a visual regression is caught on CI, not before the push. The comment in `ci.yml` that says the goldens
  come from macOS is now stale; it needs a token with the `workflow` scope to change.
