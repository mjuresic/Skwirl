---
name: skwirl-review
description: Use when independently reviewing a Skwirl task branch (read-only) and producing a structured verdict for the lead.
---
# Independent review

1. Stay read-only. Inputs: brief, `git diff <base>...<head>`, task file, SPEC sections, ADRs, AGENTS.md, implementer result.
2. Check, in order: scope (only owned paths) → correctness vs acceptance → tests (meaningful, deterministic, fail-before) →
   accessibility (semantics, 48dp, font scale, non-color meaning) → security/privacy (secrets, coordinates/queries in logs,
   permissions) → architecture (domain purity, no god objects) → commit hygiene.
3. Re-run validation commands; compare with implementer claims. Claims are not evidence.
4. Algorithms: independently re-derive ≥3 expected values from the spec, not from the code.
5. Each finding: severity, file:line, evidence, suggested fix. Blocker/major ⇒ `request_changes`. Missing evidence for a claimed
   check ⇒ major. Save JSON (`review.schema.json`) to `<run>/review-<round>.json`.
