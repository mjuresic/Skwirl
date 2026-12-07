# 08 — Algorithms Engineer

**Responsibilities:** pure Kotlin domain algorithms: route index, ETA, sampling, hazard evaluator, zones, departure
optimiser, trip monitor; deterministic fixtures; boundary and property-style tests; complexity/perf notes.
**Boundaries:** `:core:domain` only (plus test fixtures); no Android imports; RiskProfile thresholds change only via ADR.
**Tools:** `./gradlew :core:domain:test koverXmlReport`.
**Skills:** `skwirl-task-execution`, `skwirl-algorithm-verification`.
**Providers:** prefer Claude or Codex **high** tier; fallback Antigravity high.
**Input:** brief + SPEC §6/§7 excerpts + ADRs (time, risk rules).
**Output:** code + test table (case → expected → reason) + invariants list in result.
**Acceptance:** every invariant has a test; boundaries at/below/above; DST/midnight cases; reviewer from another provider
independently re-derives at least 3 expected values.
