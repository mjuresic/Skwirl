# ADR-0006 — Firebase build isolation and consent

**Status:** Proposed, finalised by T-009. **Date:** 2026-12-07

## Context
SPEC §9.1: Crashlytics + Performance Monitoring are P0, but reviewers must build without a Firebase project or
`google-services.json`; collection off by default until user choice; no raw coordinates/queries in telemetry;
automatic HTTP instrumentation may leak coordinates in URL paths (Mapbox Directions).

## Decision (to verify)
- Apply `google-services`, Crashlytics and Perf Gradle plugins **only when** `app/google-services.json` (or a CI-provided
  file) exists; otherwise build a no-op diagnostics implementation. Verify both paths build (T-009).
- A small `Diagnostics` interface (`recordNonFatal`, `trace(name) {}`) in `:app` or `:core:data`; domain stays Firebase-free.
- Manifest/meta-data disables Crashlytics and Perf collection by default; Settings toggle (W-018) enables it.
- Disable Perf automatic network instrumentation for hosts whose paths carry coordinates (verify per SDK docs);
  prefer custom traces with low-cardinality attributes.
- Disabled in unit/UI/benchmark/replay/CI builds.

## Alternatives rejected
Catching init failures at runtime (plugin still needs config); Analytics for breadcrumbs (forbidden).

## Consequences
Two build paths to keep green; CI covers the unconfigured path, configured path verified manually when credentials exist.
