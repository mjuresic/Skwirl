---
name: skwirl-algorithm-verification
description: Use when developing or reviewing Skwirl pure-Kotlin algorithms (route index, ETA, sampling, hazard rules, zones, departure ranking, trip monitor).
---
# Algorithm verification

- Before code: write invariants (monotonic distance/time, ETA formula, severity precedence, UNKNOWN never LOW) and a case table
  (input → expected → why) from SPEC, not from intuition about the implementation.
- Deterministic fixtures only: fixed `Clock`, fixed zones (Europe/Zagreb DST 2026-03-29 and 2026-10-25), no randomness unless seeded.
- Cover boundaries at/below/above each threshold, empty/degenerate inputs (zero-length segments, repeated points), horizon edges.
- Keep functions pure; measure hot paths with a report-only timing test; never assert wall-clock thresholds that flake.
- Reviewer (other provider) re-derives ≥3 expected values by hand and records them in `independent_checks`.
