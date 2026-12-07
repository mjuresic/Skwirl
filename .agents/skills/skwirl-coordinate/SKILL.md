---
name: skwirl-coordinate
description: Use when acting as the Skwirl Engineering Lead - choosing the next task, dispatching workers to providers, creating worktrees, routing cross-provider review, integrating branches and updating docs/PROGRESS.md.
---
# Coordinate a Skwirl task

1. `git status` clean on main; read `docs/PROGRESS.md` → next task; read its task file; check deps done and tier gate open.
2. Choose workflow (`.agents/workflows/`), roles, providers (`.agents/config.yaml`), tier. Ask the human when quota is unknown
   and the choice matters. Never more than 2 writers; tasks touching shared paths are **exclusive**.
3. Create run dir `.agents/state/runs/<TASK>/` and worktree:
   `git worktree add ../skwirl-wt/<TASK> -b squad/<TASK>-<provider> main`
4. Fill `.agents/templates/task-brief.md` → `<run>/brief-<n>.md`. Pass only the task file, SPEC sections, ADRs and owned paths.
5. Dispatch with the provider command from `docs/AGENT_WORKFLOW.md`; save raw stdout to `<run>/raw-<n>.jsonl`.
6. Verify yourself: `git -C ../skwirl-wt/<TASK> status --short` + `diff`; scope only `owns`; rerun validation in the worktree.
   Then commit the worker's changes on the task branch per `proposed_commits`, adding trailer
   `Implemented-by: <provider> (<model>); committed by lead after verification.`
7. Review: different provider, read-only, `review-brief.md`. ≤2 review rounds, then escalate to human.
8. Apply approved `shared_change_requests` yourself (separate commit). Write `approval-request.md`; wait for human `approve`.
9. On approval: `git merge --no-ff squad/<TASK>-<provider>` on main, run `./gradlew qualityCheck` (or task fallback),
   update PROGRESS (status, evidence, next) and commit. Remove worktree: `git worktree remove ../skwirl-wt/<TASK>`; keep run dir.
10. Never push without a separate explicit human approval.
