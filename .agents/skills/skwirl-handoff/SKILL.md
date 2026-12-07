---
name: skwirl-handoff
description: Use when resuming Skwirl work started by another agent or provider, when stopping mid-task, or when a provider hits a usage limit, crash or timeout.
---
# Handoff and recovery

**Stopping (any reason):** commit nothing broken to main; on your task branch either commit a WIP-free coherent step or leave
changes uncommitted; write `<run>/checkpoint.md` (template) with exact branch, SHA, uncommitted files, steps done, next step,
commands + outcomes. Set result `status` to `partial`, `usage_limited` or `failed`.

**Usage limit detected** (CLI error mentioning limit/quota/rate, or non-zero exit with such text): stop immediately, checkpoint,
do not retry in a loop. The lead switches provider manually; context compaction does not reset subscription limits.

**Resuming:** read only `<run>/checkpoint.md`, the latest `result.json`, `git log main..HEAD`, `git status` in the worktree, and
the brief. Verify the checkpoint against git (trust git over prose). Continue from "Next steps". Never redo completed, verified steps.

**Crash without checkpoint:** reconstruct from `git status`/`git diff`/raw log; record that the checkpoint was missing.
