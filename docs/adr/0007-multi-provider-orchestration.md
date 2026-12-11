# ADR-0007 — Multi-provider agent orchestration approach

**Status:** Accepted by owner 2026-12-07 (approach); capabilities validated by S-001…S-008 on 2026-12-07. **Date:** 2026-12-07
**Amends:** ADR-0003 (only the coordinator writes shared status in squad mode).

## Context
Skwirl should be built by a squad that uses existing **subscriptions** (Claude Code, ChatGPT/Codex, Google AI) through
official local CLIs, with specialised roles, isolated worktrees, independent (ideally cross-provider) review, persistent
task state and careful use of quota. No paid API fallback. Prefer lightweight, auditable tooling over a custom platform.

### Local facts (observed 2026-12-07)
| Item | State |
|---|---|
| Claude Code | `claude` 2.1.332 installed; headless `-p`, `--output-format json`, `--json-schema`, `--permission-mode`, `--allowedTools`, `--resume`, `--worktree` present |
| Codex CLI | **not installed**; `~/.codex/config.toml` exists (`model = "gpt-6.1-sol"`, effort `low`), no `forced_login_method` |
| Antigravity CLI `agy` | **not installed**; `~/.gemini/antigravity-cli/skills/` exists (empty) |
| Gemini CLI | not installed (legacy; Antigravity docs present Gemini CLI as predecessor with a migration path) |
| Android CLI | `android` 1.0.15985488 installed (1.1.17123800 available) |
| Other | Python 3.15, jq present; tmux, Node, jj absent; no `*_API_KEY` env vars set; no Git repo yet |

### Candidates evaluated (GitHub API + README/tree inspection, 2026-12-07)
| Project | Licence · activity | What it is | Assessment |
|---|---|---|---|
| ryderderder/orchestrator | MIT · 14★ · last push 2026-08-09 | Single-file Python (stdlib) + tmux; spawn/dispatch headless tasks with JSON results, worktree per writer, `land` after review, quota "unknown" stated honestly, custom-provider schema (agy example) | **Best fit in shape** (small, auditable, subscription CLIs, worktrees). Risks: young, single maintainer, 4 months without pushes, installer is `curl \| bash` / "agent fetch & follow", needs tmux. Candidate for **optional** adoption after code audit at a pinned commit (S-009). |
| CodeAlive-AI/pragmatic-orchestration (`porch`) | MIT · 97★ · active (2026-12-06) | Skills + `porch` CLI: read-only multi-model **review**, steerable **delegate**, session search, quota (Codex/Grok only) | `review` mode is a good cross-provider reviewer. `delegate` is documented as a *full-access runtime* → conflicts with our permission posture. Install via `npx skills` (no Node locally). Keep as alternative for review only. |
| Ninety2UA/agent-triforge | MIT · 0★ · active · 765 files | Plugin framework: lead + 8-CLI builder pool, leases, worktrees, cross-review, `ops/` state, autonomous `at-ship` | Feature-complete but heavy, requires all three CLIs, many personas and phases (token cost), autonomous modes. Rejected as default; ideas reused (pinned cross-reviewer, per-task worktree, knowledge notes). |
| dsifry/metaswarm | MIT · 447★ · active · 38 open issues | 18 agents, 13 skills, self-learning reflection, TDD gates; Claude/Gemini CLI/Codex | Mature-looking but large, injects lots of process; targets legacy Gemini CLI. Rejected; TDD/quality-gate ideas reused. |
| zetbrush/multiagents | **No licence** · 39★ | Bun MCP broker daemon; drivers run `agy --dangerously-skip-permissions`, auto-approve Codex command/file requests, rewrite global `~/.codex/config.toml`, `~/.claude.json` | **Rejected**: no licence (all rights reserved), bypasses permission checks, modifies global configs. |
| msitarzewski/agency-agents | MIT · 173k★ | Persona prompt library + installer app | Reference material only (e.g. code-reviewer, mobile-release-engineer personas). Not installed; personalities add tokens without engineering value. |
| android/skills + Android CLI | Apache-2.0 · official Google | `SKILL.md` skills (navigation-3, adaptive, edge-to-edge, testing-setup, jetpack-compose-performance, r8-analyzer, android-permissions-security, appfunctions, agp-9-upgrade, android-cli…); CLI with `emulator`, `screen capture`, `layout`, `run`, `docs`, `skills add --project` | **Adopt**, selected skills only, project scope, on demand. Note CLI telemetry (opt out with `--no-metrics`). |

Provider CLI facts used (official docs, summarised; verify in S-001): Codex — `codex exec` with `--json`, `-o`,
`--output-schema`, `-s read-only|workspace-write`, `-C`, `codex exec resume`; subscription forced with
`forced_login_method = "chatgpt"`; `codex login status`. Antigravity — `agy -p` with `--output-format json`, `--json-schema`,
`--mode plan|accept-edits|auto`, `--sandbox`, scoped `permissions.allow` rules, headless soft-denies unapproved actions;
personal Google AI Pro/Ultra via `oauth-personal`; API key path (`GEMINI_API_KEY` + `modelProvider`) bills the Gemini API and
is **forbidden** here; `/usage` interactive only; reads `AGENTS.md` + `GEMINI.md`, workspace skills in `.agents/skills/`.

## Decision
1. **No orchestration framework is installed now.** Use a *file-based protocol* (this repo's `.agents/` + `docs/`) executed by
   the vendors' own CLIs in headless mode, coordinated by one Engineering Lead session (human-in-the-loop). This is a
   procedure plus prompt/contract files, not a platform.
2. **Execution layer** = official CLIs only: `claude -p`, `codex exec`, `agy -p`, each with its *own* safe permission mode
   (read-only for reviewers/researchers; workspace-write limited to the task worktree for writers). Never
   `--dangerously-skip-permissions`, `danger-full-access`, or auto-approve-all.
3. **Isolation** = one Git worktree + branch per writer (`../skwirl-wt/<TASK>`, branch `squad/<TASK>-<provider>`); max two
   concurrent writers; shared files owned by the coordinator (see `docs/AGENT_WORKFLOW.md`).
4. **State** = committed `docs/PROGRESS.md` (coordinator only) + git-ignored run directory `.agents/state/runs/<TASK>/`
   holding brief, checkpoints, structured results and reviews (JSON + Markdown, schemas in `.agents/templates/`).
5. **Review** = independent reviewer role, different provider than the implementer whenever available, read-only.
6. **Skills** = official Android skills installed project-scope for the specific tasks that need them; Skwirl's own
   process skills in `.agents/skills/`; nothing injected wholesale.
7. **Escalation path:** if, after ~5 squad tasks, manual dispatch is the bottleneck, re-evaluate (S-009) ryderderder/orchestrator
   at an audited pinned commit (tmux UX, JSON results, `land`) or `porch review` for multi-model review. Adoption needs a new ADR.

## Alternatives rejected
Full frameworks (triforge, metaswarm): more autonomy and process than this project needs; higher token use and attack surface.
multiagents: licence and permission bypass. Custom orchestrator code: not justified while CLIs already offer headless JSON,
schemas, sandboxes and resume.

## Consequences
+ Auditable, minimal dependencies, provider-agnostic, works with one provider only (degraded mode).
− Dispatch is manual/semi-manual (copy-paste commands from `docs/AGENT_WORKFLOW.md`); no live dashboard; quota visible only
  where a CLI exposes it (Claude `/status`/`/usage`, Codex `/status`, agy `/usage` — interactive), otherwise manual provider choice.

## Addendum 1 — T3 Code as preferred orchestration candidate (2026-12-07)
The owner downloaded T3 Code (Beta) 0.1.13 (`pingdotgg/t3code`, MIT) and is evaluating it manually. It is now the **preferred
candidate** for the orchestration and monitoring layer: it drives the same signed-in CLIs (Claude Code, Codex, Antigravity), gives
each thread a worktree, supports cross-provider handoff, a usage/limits view, phone approvals and a host CLI (`t3 thread`).
Decisions: no other orchestration framework is installed and no custom runtime is built; roles, skills, task contracts,
workflows, schemas and PROGRESS are kept unchanged; the CLI workflow stays the fallback; **exactly one orchestrator manages a
task or worktree** (claim in PROGRESS + `OWNER` file). Guardrails (permission mode, Codex launch args, no push/PR without
approval, keep agent credits, telemetry off, no T3 Workflow scripts) are in `docs/T3CODE_INTEGRATION.md`. Adoption beyond
evaluation needs an owner decision recorded here.

## Addendum 2 — T3 Code adopted as preferred orchestrator (2026-12-07)
After the T3 capability audit the owner approved T3 Code as the **preferred orchestrator**; the CLI workflow is the fallback
only. Dispatch uses T3's native `delegate_task` (worktree isolation for writers, a new task on a different provider for
review). The Codex launch arguments from Addendum 1 (`--ignore-user-config …`) made Codex unavailable in T3 and are withdrawn
for T3; provider auth stays as configured by the owner (subscriptions only). T-004 is the first native T3 pilot.
