# S-005 — Structured handoff between two providers
Squad · M00-B · validation
SPEC: —   Depends on: S-004, S-006   ADRs: 0007

## Goal
Provider B resumes provider A's partially completed fixture task from checkpoint + git only, without redoing work.

## Scope
In: fixture task in `.agents/fixtures/hello-squad/`: step 1 add `steps.md` line "step 1 by A"; step 2 "step 2 by B". A (e.g. Claude)
does step 1, commits, writes checkpoint, returns `partial`. B (e.g. Codex) gets brief-2 pointing to the checkpoint.
Out: application code.

## Acceptance
- [ ] Branch history shows exactly one step-1 commit (by A's run) and one step-2 commit (by B's run).
- [ ] B's result references the checkpoint and does not repeat step 1.

## Validation
```bash
git log --oneline main..squad/S-005-codex; cat .agents/fixtures/hello-squad/steps.md
```

## Commit
`docs: record cross-provider handoff validation` (fixture branch is not merged; deleted after evidence recorded)
