# T3 Code integration guide (evaluation)

**Status:** T3 Code (Beta) 0.1.13 is the **preferred candidate** for the squad's orchestration and monitoring layer, under the
owner's manual evaluation (ADR-0007 addendum). The validated CLI workflow (`docs/AGENT_WORKFLOW.md`) stays the fallback.
Facts below come from the upstream docs (`pingdotgg/t3code`, MIT, read 2026-12-07) and local read-only checks. Items marked
**[owner verify]** need a check in the T3 app.

## What T3 Code replaces and what it doesn't

| Squad piece | With T3 Code | Unchanged |
|---|---|---|
| Dispatching briefs to providers | T3 threads (UI, or `t3 thread start` on this machine) | Briefs from `.agents/templates/task-brief.md` |
| Worktree per writer | T3 thread worktrees (`~/.t3/worktrees/…`) | One task per worktree, `owns` paths |
| Monitoring, approvals, phone access | T3 UI / mobile app | Human approval gates (merge, push, ADRs, installs) |
| Cross-provider handoff | T3 portable handoff (budgeted history) | Checkpoint + git remain the source of truth |
| Usage / quota | T3 **Usage → Limits** (also `agy usage --json`) | Manual provider choice when unknown |
| Roles, skills, workflows, schemas, PROGRESS | — | Fully kept; T3 does not replace them |

Do **not** author T3 Workflow scripts (`~/.t3/workflows/*.ts`, Labs): that would be a second orchestration runtime.

## Rule: one orchestrator per task

A task is managed by exactly one orchestrator, either `cli-lead` or `t3code`, never both.
1. Before starting, check `docs/PROGRESS.md` (the task row names its orchestrator) and `git worktree list`
   (CLI worktrees live in `../skwirl-wt/`, T3 worktrees in `~/.t3/worktrees/`). If either shows the task active elsewhere, stop.
2. The lead claims the task in PROGRESS (`in-progress (orchestrator: t3code|cli-lead; …)`) and writes
   `.agents/state/runs/<TASK>/OWNER` before any worker starts.
3. Switching orchestrators: stop all workers, checkpoint, merge or park the branch, remove the old worktree, update PROGRESS, then claim again.

## Required T3 settings for Skwirl

1. **Permissions:** T3's default for new threads is **Full access**, which violates AGENTS.md. Set the Skwirl project default to
   **Auto-accept edits** (writers). Use **Supervised** for reviewers and researchers. Never Full access.
2. **Codex instance:** add launch arguments `--ignore-user-config -c forced_login_method="chatgpt"` so desktop plugins and
   memories never load and subscription login is enforced. **[owner verify: launch args are applied]**
3. **Claude instance:** sign-in method **Claude subscription** (not Anthropic Console). **Antigravity instance:** Google sign-in
   (not Gemini API key). No API keys in instance environment variables.
4. **Source control:** never use T3's push / open-PR / merge buttons without explicit owner approval. Keep **Remove agent
   credits when merging** OFF (honest attribution).
5. **Telemetry:** export `DO_NOT_TRACK=1` (or `T3CODE_TELEMETRY_ENABLED=false`) in the shell profile and restart T3.
   Keep **Labs → Agent feedback** off.
6. **Remote access** (LAN, Tailscale, T3 Connect): off unless needed. Phone approvals are fine; no guest links to this repo.

## Running a task in T3

1. The lead (human or a Claude thread acting as `.agents/roles/01-engineering-lead.md`) claims the task and writes the brief.
2. Writer thread: new thread in **worktree** mode from base `main`. On this machine:
   ```bash
   t3 thread start . - --worktree main --provider codex --model gpt-6.1-sol --title "T-0xx writer" --json < .agents/state/runs/T-0xx/brief-1.md
   ```
   Brief rules stay the same: owned paths only, **do not commit** (the lead commits with an `Implemented-by:` trailer), final
   message = result JSON. Inside T3, workers write their checkpoint into the final message; the lead saves it to the run directory.
3. **Independent review = a new thread, never a provider switch.** A portable handoff carries the implementer's history, so it
   is not independent. Start a fresh **Supervised** thread with a different provider in the main checkout (no worktree), using
   `review-brief.md` and the branch name (`git diff main...<branch>`).
4. UI tasks: screenshots stay emulator-based (`skwirl-visual-validation`); T3's browser previews don't replace them.
5. Integration: the lead merges locally (`git merge --no-ff`) after owner approval and updates PROGRESS, exactly as in the CLI workflow.

## Compatibility

| Requirement | Finding | Status |
|---|---|---|
| Mobbin MCP | T3 drives the local Claude Code install "including skills and plugins"; Mobbin is a Claude Code plugin, so it should be available in Claude threads. Not configured for Codex or agy (same as CLI). | **[owner verify]** one Mobbin search from a Claude thread |
| Lottie MCP | Add it to Claude Code (`claude mcp add --transport http lottiefiles https://mcp.lottiefiles.com/mcp`) or agy (`~/.gemini/config/mcp_config.json`), and T3 threads inherit it; MCP OAuth sign-in has a T3 "Finish sign-in" flow. Deferred to D-004. | pending D-004 |
| Official Android skills | Claude threads load project `.claude/skills` (copies + Skwirl symlinks present); agy loads `.agents/skills` (after `.gemini/skills`). Codex isn't covered by the T3 docs, but the CLI reads `.agents/skills` natively. agy creates empty `.gemini/skills` / `.agents/skills` dirs on start (`.gemini/` is git-ignored). | **[owner verify]** a Codex thread lists the skills |
| Cross-provider review | Supported through separate threads per provider; provider switching mid-thread is not independent (see above). | OK with rule |
| Worktree isolation | Per-thread worktrees under `~/.t3/worktrees`; they show in `git worktree list`. | OK |
| Subscriptions only | T3 "does not resell tokens"; uses your signed-in CLIs. API-key sign-in options exist per provider: don't select them. | OK with settings |
| Quota | T3 Usage → Limits; `agy usage --json` works headless (verified 2026-12-07). Claude/Codex limits shown when their usage access is allowed. | partly verified |

## Fallback

If T3 is unavailable, misbehaves, or a task needs a capability T3 lacks, continue with `docs/AGENT_WORKFLOW.md`. Follow the
orchestrator-switch steps above. Nothing in `.agents/` depends on T3.
