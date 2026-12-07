# Q-005 — Configured Firebase telemetry verification
P0 · M6 · observability (requires owner Firebase project)
SPEC: §9.1 Crashlytics + Performance + Build/test isolation paras   Depends on: W-017, J-014, G-007   ADRs: 0006

## Goal
Evidence that crashes/non-fatals, mapping upload and custom traces reach a configured project, with consent honoured.

## Scope / Acceptance
- [ ] Test crash/non-fatal only in an explicitly enabled test build; never a production crash button.
- [ ] Traces visible in console (record date, build, screenshot path kept outside repo if sensitive).
- [ ] If no project access: "live telemetry verification pending" recorded; no-op path stays verified.

## Validation
Manual; record commands and console evidence in `docs/OBSERVABILITY.md`.

## Commit
`docs: record Firebase telemetry verification`
