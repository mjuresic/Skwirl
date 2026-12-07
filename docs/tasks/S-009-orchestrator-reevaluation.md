# S-009 — Optional orchestrator re-evaluation (deferred)
Squad · later · research
SPEC: —   Depends on: ≥5 tasks executed via squad   ADRs: 0007

## Goal
Decide whether manual dispatch justifies adopting a lightweight execution layer.

## Scope
In: measure friction (time per dispatch, errors); audit ryderderder/orchestrator source at a pinned commit (single Python file:
read fully, no `curl | bash`, install by copying the reviewed file), or `porch review` for multi-model review; test in a sandbox
clone with fixtures only.
Out: frameworks requiring permission bypass or global config rewrites.

## Acceptance
- [ ] ADR-0007 addendum: adopt (pinned commit, scope) or reject, with evidence.

## Validation
Sandbox run logs recorded.

## Commit
`docs: re-evaluate orchestration layer`
