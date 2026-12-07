# S-005 — Structured handoff between two providers
Squad · M00-B · validation
SPEC: —   Depends on: S-004, S-006   ADRs: 0007

## Goal
Provider B resumes provider A's partially completed fixture task from checkpoint + git only, without redoing work.

## Scope
In: fixture task in `squad-fixture/` on the validation branch (Codex cannot write under `.agents/`): step 1 add `steps.md` line
"step 1 by A"; step 2 "step 2 by B". A (e.g. Claude) does step 1, writes checkpoint, returns `partial`; the lead commits step 1. B (e.g. Codex) gets brief-2 pointing to the checkpoint.
Out: application code.

## Acceptance
- [ ] Branch history shows exactly one step-1 commit and one step-2 commit (lead commits with `Implemented-by:` A / B).
- [ ] B's result references the checkpoint and does not repeat step 1.

## Validation
```bash
git log --format='%s%n%b' main..squad/S-005-codex; cat squad-fixture/steps.md
```

## Commit
`docs: record cross-provider handoff validation` (fixture branch is not merged; deleted after evidence recorded)
