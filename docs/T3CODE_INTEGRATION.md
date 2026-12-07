# T3 Code integration guide

**Status (2026-12-07):** T3 Code is the **preferred orchestrator** for the Skwirl squad (owner decision after the capability
audit; ADR-0007 addendum). The validated CLI workflow (`docs/AGENT_WORKFLOW.md`) is the **fallback only**. Roles, skills,
workflows, templates, schemas and PROGRESS are unchanged; T3 replaces dispatch, worktree creation and monitoring.

## What T3 Code replaces and what it doesn't

| Squad piece | With T3 Code | Unchanged |
|---|---|---|
| Dispatching briefs to providers | Lead thread calls native `delegate_task` (provider/model in `target`) | Briefs from `.agents/templates/task-brief.md` |
| Worktree per writer | `delegate_task` with `isolation: "worktree"` (new checkout from the lead's current commit) | One task per worktree, `owns` paths |
| Monitoring, approvals, phone access | T3 UI / mobile app; child completion wakes the lead | Human approval gates (merge, push, ADRs, installs) |
| Emulator control / screenshots | T3 device tools (`device_open`, `agent-device`, `device_screenshot`) | `skwirl-visual-validation` checklist |
| Usage / quota | T3 **Usage → Limits** (also `agy usage --json`) | Manual provider choice when unknown |

Do **not** author T3 Workflow scripts (`~/.t3/workflows/*.ts`) yet: the documented `.agents/workflows/*.md` are run by the lead
with `delegate_task`. Revisit only if manual dispatch becomes a bottleneck.

## Rule: one orchestrator per task

A task is managed by exactly one orchestrator, `t3code` (default) or `cli-lead` (fallback), never both.
1. Before starting, check `docs/PROGRESS.md` and `git worktree list`. If the task is active elsewhere, stop.
2. The lead claims the task in PROGRESS (`in-progress (orchestrator: t3code; …)`) and writes
   `.agents/state/runs/<TASK>/OWNER` before any worker starts. Commit the claim first: worktrees start from the lead's commit.
3. Switching orchestrators: stop all workers, checkpoint, merge or park the branch, remove the old worktree, update PROGRESS, then claim again.

## T3 settings for Skwirl (confirmed by owner 2026-12-07)

1. **Permissions:** project default **Auto-accept edits**. Never Full access. Reviewers are read-only by brief (and must not
   edit); children cannot be given a runtime mode above the lead's.
2. **Provider sign-in:** Claude subscription (Claude Pro), Codex via ChatGPT (Plus), Antigravity via Google account. No API keys
   anywhere; paid API fallback is forbidden. **Do not add Codex launch arguments**: `--ignore-user-config` made Codex
   unavailable in T3 and must not be reintroduced. Do not change working provider auth settings.
3. **Worktrees** start from the local branch (no remote exists).
4. **Source control:** never use T3 push / PR / merge buttons without explicit owner approval. Keep **Remove agent credits when
   merging** OFF.
5. **Telemetry:** `DO_NOT_TRACK=1` set. Labs → Agent feedback off. Remote access off unless needed.

## Running a task in T3

1. Lead thread (Claude, role `01-engineering-lead`, skill `skwirl-coordinate`) claims the task and commits the claim.
2. Writer: `delegate_task` with `isolation: "worktree"`, `role: "implementation"`, `target.providerInstanceId` = `claudeAgent` |
   `codex` | `antigravity`, plus model. The `task` text is the filled brief (self-contained; the child has no parent history).
   Workers **do not commit**; their final message is the result JSON. The lead saves it to `.agents/state/runs/<TASK>/`.
3. Lead verifies in the child worktree (`git -C <wt> status/diff`, reruns validation), then commits with the
   `Implemented-by:` trailer on the worktree branch.
4. **Independent review = a new `delegate_task` on a different provider**, `role: "review"`, `isolation: "shared"`, read-only by
   brief, reviewing `git diff main...<branch>`. Never a provider switch inside the writer's thread.
5. UI tasks: screenshots via T3 device tools on the emulator (`skwirl-visual-validation`).
6. Integration: lead merges locally (`git merge --no-ff`) only after owner approval, then updates PROGRESS.

## Capabilities (audit 2026-12-07)

| Capability | Status |
|---|---|
| `delegate_task` to Claude, Codex, Antigravity (cross-provider) | verified (capabilities query) |
| Mobbin MCP | verified from a Claude thread: claude.ai connector, tools `mcp__claude_ai_Mobbin__*`; Claude only |
| Lottie MCP | unavailable (B-5, D-004) |
| Official Android skills (`android-cli`, `agp-9-upgrade`) | verified: Claude lead + Antigravity delegated worker (9/9 skills, T-004) |
| Emulator boot + screenshot via T3 device tools | verified (`Pixel_7_Pro`, API 37) |
| Worktree isolation via `delegate_task` | verified in T-004: main HEAD unchanged and clean during writer + review |

## Pilot result (T-004, 2026-12-07)

Successful: Antigravity writer in a `delegate_task` worktree, Codex read-only review (approve, 0 findings), lead verification,
owner-approved local merge `f24f779`, post-merge validation green. Notes: T3 renames worktree branches to semantic names after
start (merge by SHA, find the branch via `git worktree list`); stopping the lead thread also stops its delegated tasks.

## Operating policy (owner, 2026-12-07)

- Up to 2 concurrent workers on independent tasks; build-file tasks stay exclusive.
- Efficient models (Sonnet, gpt-6.1-sol, gemini-4-carbon) for routine work; high tier only for complex engineering.
- Cross-provider independent review stays mandatory for code/build changes.
- No approval needed for task selection, delegation, testing or task-branch commits. Approval still required to merge into
  `main` and to push. Small tasks integrate linearly (rebase + fast-forward) when that keeps history meaningful.
- No further orchestration-infrastructure work; priority is the first polished, accessible weather screen.

## Fallback

If T3 is unavailable or lacks a capability, continue with `docs/AGENT_WORKFLOW.md` (CLI). Follow the orchestrator-switch steps
above. Nothing in `.agents/` depends on T3.
