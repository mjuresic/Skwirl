---
name: skwirl-task-execution
description: Use when implementing a Skwirl task from a brief as a writer role (feature, data, algorithms, QA, perf) inside an assigned git worktree.
---
# Execute a Skwirl task brief

- Work only in the worktree from the brief; change only `owns` paths. Shared-file needs → `shared_change_requests`.
- Read: task file, listed SPEC sections (`awk '/^### 5.2/,/^### 5.3/' SPEC.md`), listed ADRs. Not the whole SPEC.
- If a checkpoint exists, continue from it; do not redo verified steps.
- TDD: failing test → implementation → green. Tests ship in the same commit as behaviour.
- After each step write `<run>/checkpoint.md`. Do **not** stage or commit: leave changes in the worktree and list
  `proposed_commits` (conventional message + files); the lead commits after verification. Run `git diff --check` yourself.
- Run every validation command; record outcome and a short real output tail. `not_run` + reason is honest; "pass" without running is not.
- Accessibility acceptance applies to every UI change. No secrets/coordinates in code, logs, prompts or results.
- End with result JSON (`.agents/templates/result.schema.json`) saved to `<run>/result.json`.
