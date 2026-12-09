# Agent workflow — Skwirl engineering squad

Operating manual for running Skwirl with Claude Code, Codex CLI and Antigravity CLI (`agy`) on **subscriptions only**.
**T3 Code is the preferred orchestrator** (`docs/T3CODE_INTEGRATION.md`). This CLI workflow is the validated **fallback
only**, used when T3 is unavailable. One orchestrator per task/worktree. The Codex `--ignore-user-config` flags below apply to
direct CLI runs only; never add them as T3 launch arguments.
Decision record: ADR-0007. Configuration: `.agents/config.yaml`. Status: validated 2026-12-07 (S-001…S-008, see §9).

## 1. Model in one paragraph

One **Engineering Lead** session (usually Claude Code, human present) reads `docs/PROGRESS.md`, picks a task, writes a short
self-contained **brief**, creates a **git worktree** for each writer, dispatches workers to provider CLIs in headless mode,
verifies their **structured results**, sends the diff to a **read-only reviewer on a different provider**, and — after the
human approves — merges locally and updates PROGRESS. Roles are prompts (`.agents/roles/`), not daemons. State lives in git
plus `.agents/state/runs/<TASK>/` (git-ignored). Solo mode (one agent, no squad) is still allowed: that agent is the lead.

## 2. Modes and token management

| Mode | Writers | Review | Tiers | Use when |
|---|---|---|---|---|
| economy | 1 | light review (efficient tier, same or other provider) | efficient everywhere except algorithms | quota low, docs/mechanical tasks |
| **balanced (default)** | ≤2 | cross-provider review, tier by risk (`roles.reviewer.tier_by_risk`) | routing-v2 tiers light/efficient/balanced/high in `.agents/config.yaml`: lead balanced; architect, algorithms, complex defects, final verification high; UI/UX + motion balanced (visual model); features, data, QA efficient (Antigravity first) | normal work |
| quality | ≤2 | cross-provider + second opinion on algorithms | high for writers of P1 algorithm tasks | J-003, J-011, J-013, G-001, gates |

Rules:
- Briefs pass **task-specific context only** (task file, SPEC section names, ADRs, owned paths). Never the whole repo or SPEC.
- Auto-loaded instruction files stay short (AGENTS.md ≤ ~70 lines; CLAUDE.md/GEMINI.md ≤ ~20).
- Skills load on demand; official Android skills installed per task need (`.agents/skills/README.md`).
- Max 2 review rounds and 1 repair attempt per failure, then the human decides.
- Never repeat completed work: resume from `checkpoint.md` + git, not from scratch (skill `skwirl-handoff`).
- **No paid API fallback.** Forbidden env vars: `ANTHROPIC_API_KEY`, `OPENAI_API_KEY`, `CODEX_API_KEY`, `GEMINI_API_KEY`,
  `GOOGLE_API_KEY`, `AGY_ADC_AUTH`. Codex config must contain `forced_login_method = "chatgpt"`. Antigravity must use
  `oauth-personal` without `modelProvider` override. Claude Code must show subscription login in `/status`.
- Routing-v2 (2026-12-09): model id and reasoning effort are chosen separately; escalate a tier only for complexity or an
  observed failure. Log every dispatch in `runs/<TASK>/routing.log` (format in config.yaml). Targeted validation (affected
  module tasks) while developing; full `qualityCheck assembleDebug assembleMinifiedSmoke` once at integration on the final
  SHA — never re-run on unchanged code, no `clean` unless a cache problem is shown. Batch low-risk related reviews.
  Never dispatch to a provider recorded as exhausted in `quota:`; keep ~20% of measured budgets for final validation.
- Quota: use real numbers only where a CLI shows them (Claude `/status`/`/usage`, Codex `/status`, agy `/usage`, all interactive).
  Otherwise the human picks the provider. Context compaction does **not** reset subscription limits.

## 3. File ownership and ordering

| Path | Owner | Concurrency |
|---|---|---|
| `docs/PROGRESS.md`, `docs/PLAN.md`, `docs/tasks/**`, `AGENTS.md`, `CLAUDE.md`, `GEMINI.md`, `.agents/**` | Lead | lead only |
| `settings.gradle.kts`, root `build.gradle.kts`, `gradle/**` (catalog, wrapper), `build-logic/**`, `.github/**`, `gradle.properties` | Lead / Perf-Release (exclusive task) | **exclusive** — no other writer running |
| `docs/adr/**`, `:core:domain` public contracts (`*Repository`, `LocationProvider`, `Clock` bindings) | Architect via lead | exclusive or shared-change request |
| `core/data/**`, `feature/**`, `core/designsystem/**`, test source sets | the task's writer per brief `owns` | parallel OK if `owns` disjoint |

- Writers needing a shared change put it in `shared_change_requests`; the lead applies it as a separate commit on main before
  or after integration, then rebases/merges the worker branch as needed.
- Two writers may run in parallel only when their tasks' dependencies are both `done` and `owns` sets do not overlap.
- Integration order follows PLAN dependencies; later branches are rebased on updated main by their writer (resume session).

## 4. Daily procedures

All commands from the main checkout `~/AndroidStudioProjects/Skwirl` unless noted. `T` = task ID, `P` = provider.

### Review status
```bash
sed -n '/## Next/,/## Environment/p' docs/PROGRESS.md          # next task + state
git worktree list                                               # active writers
ls .agents/state/runs/                                          # runs; each has brief/checkpoint/result/review files
jq '{task_id,provider,status,summary}' .agents/state/runs/*/result.json 2>/dev/null
```

### Start the next task
1. In a lead session: "Act as `.agents/roles/01-engineering-lead.md`; use skill `skwirl-coordinate`; start the next task."
2. The lead prepares:
```bash
T=W-001; P=codex; RUN=$PWD/.agents/state/runs/$T; mkdir -p "$RUN"
git worktree add ../skwirl-wt/$T -b squad/$T-$P main
# lead fills .agents/templates/task-brief.md → "$RUN/brief-1.md"
```

### Dispatch (select provider) — writers run inside the worktree
```bash
cd ../skwirl-wt/$T
# Claude Code (writer)
claude -p "$(cat "$RUN/brief-1.md")" --permission-mode acceptEdits --output-format json \
  --json-schema "$(cat ../../Skwirl/.agents/templates/result.schema.json)" > "$RUN/raw-1.json"
# Codex (writer)
codex exec --ignore-user-config -c forced_login_method='"chatgpt"' -C . -s workspace-write --json \
  --output-schema ../../Skwirl/.agents/templates/result.schema.json \
  -o "$RUN/result.json" "$(cat "$RUN/brief-1.md")" < /dev/null > "$RUN/raw-1.jsonl"
# Antigravity (writer) — scoped permissions.allow rules for git/./gradlew required (S-001)
agy -p "$(cat "$RUN/brief-1.md")" --mode accept-edits --sandbox --output-format json \
  --json-schema ../../Skwirl/.agents/templates/result.schema.json > "$RUN/raw-1.json"
```
Reviewers/researchers use read-only flags instead: Claude `--permission-mode plan` + `--allowedTools` read/git-diff/gradlew;
Codex `-s read-only`; agy `--mode plan`. Exact flags are verified in S-001; adjust `config.yaml` if they differ.
Flags never used: `--dangerously-skip-permissions`, `danger-full-access`, `--approve-for-me`/auto-approve-all.
Claude `--allowedTools` Bash patterns match whole commands: pipes/compound commands (`curl … | grep`) are denied even if each
part looks allowed (T-002: 27 denials). Put verified data in the brief, or allow the plain command and ask for no pipes.

### Review (different provider, read-only)
```bash
# lead fills .agents/templates/review-brief.md → "$RUN/review-brief-1.md", then e.g.:
codex exec --ignore-user-config -c forced_login_method='"chatgpt"' -C ../skwirl-wt/$T -s read-only \
  --output-schema .agents/templates/review.schema.json \
  -o "$RUN/review-1.json" "$(cat "$RUN/review-brief-1.md")" < /dev/null
jq '.verdict, (.findings[] | "\(.severity) \(.file):\(.line // 0) \(.summary)")' "$RUN/review-1.json"
```

### Commit worker changes (lead, before review)
```bash
git -C ../skwirl-wt/$T status --short && git -C ../skwirl-wt/$T diff --check
git -C ../skwirl-wt/$T add <files from proposed_commits> && git -C ../skwirl-wt/$T commit -m "<message>

Implemented-by: $P (<model>); committed by lead after verification."
```
Workers never touch `.git`: Codex's `workspace-write` sandbox blocks the worktree's index in the main repo (S-006), and the same
rule applies to all providers for consistency.

### Integrate (after human approval)
```bash
git -C ../skwirl-wt/$T status --short                          # must be clean
git merge --no-ff squad/$T-$P -m "Merge $T: <title>"            # local only
./gradlew qualityCheck                                          # or task fallback commands
# lead updates docs/PROGRESS.md with real evidence, commits
git worktree remove ../skwirl-wt/$T && git branch -d squad/$T-$P
```
Push: only after a separate explicit human approval.

### Recover interrupted work (crash, usage limit, timeout)
1. `git -C ../skwirl-wt/$T status; git -C ../skwirl-wt/$T log --oneline main..` — git is the truth.
2. Read `$RUN/checkpoint.md` and latest `result.json` (`status` may be `usage_limited`/`partial`).
3. Same provider available → resume its session (`claude -p --resume <id> …`, `codex exec resume <id> …`,
   `agy -p … --conversation <id>`). Otherwise re-brief another provider with `brief-<n+1>.md` pointing to the checkpoint;
   it continues on the **same branch/worktree** (rename branch if provider changes: `git branch -m squad/$T-$P squad/$T-$P2`).
4. Record the switch in PROGRESS handoff notes.

### Stop execution
- Stop a worker: Ctrl-C its CLI (headless runs end with their process). Ask it (or yourself) to write a checkpoint if possible.
- Stop everything: end all CLI processes; `git worktree list` shows what is parked; nothing is merged without approval, so
  stopping is always safe. Leave PROGRESS `in-progress` with a handoff note, or `todo` and remove the worktree
  (`git worktree remove --force` only after confirming nothing needs keeping).

## 5. Approval gates (human)
Merge to main · push · ADR acceptance · new dependency family · installing tools/plugins/MCP servers · deleting files outside
the task · enabling any provider auth or billing change. The lead asks with `.agents/templates/approval-request.md`.

## 6. Security and privacy
- No secrets, tokens, `local.properties`, keystores, `google-services.json`, real location traces or private config in prompts,
  logs, results or commits. Briefs reference files by path; agents must not echo their contents.
- Third-party tools/skills/MCP servers: review licence, source, scripts and permissions before installation; record in PROGRESS.
- Do not read or copy CLI credential stores (`~/.codex/auth.json`, keyrings).

## 7. Tooling for Android validation
- **Android CLI** (`android`, official): `emulator start|stop|list`, `run`, `install`, `screen capture`, `layout`, `docs`,
  `skills add --project`. Use `--no-metrics` in automation (telemetry opt-out per docs). Update pending: 1.0 → 1.1 (approval).
- **adb/emulator** from `$ANDROID_HOME` as fallback (adb not on PATH).
- **Android Studio agent integration:** `android studio …` requires Android Studio Quail 2+ with the project open — verify
  version before relying on it.
- **MCP:** Mobbin (claude.ai connector, tools `mcp__claude_ai_Mobbin__*`; Claude only; UI/UX role; verified S-003 and
  in T3 2026-12-07). Lottie: official hosted LottieFiles MCP exists
  (`claude mcp add --transport http lottiefiles https://mcp.lottiefiles.com/mcp`, OAuth) — added only in D-004 after owner approval.

## 8. Provider capability matrix (to be confirmed by S-001)

| Capability | Claude Code | Codex CLI | Antigravity `agy` |
|---|---|---|---|
| Installed here | yes 2.1.332, subscription verified | yes 0.174.0, ChatGPT auth verified | yes 1.5.25, Google OAuth verified |
| Validated roles | all | all (workers don't commit) | all; allow rules: `git status`, `git diff`, `./gradlew …` only; review briefs inline context |
| Subscription auth | Claude plan login | ChatGPT sign-in, `forced_login_method="chatgpt"` | Google OAuth personal (AI Pro/Ultra) |
| Headless JSON / schema | `-p --output-format json --json-schema` | `exec --json --output-schema -o` | `-p --output-format json --json-schema` |
| Read-only mode | `--permission-mode plan` + allowedTools | `-s read-only` | `--mode plan` (no explicit read-only documented) |
| Resume | `--resume <id>` | `exec resume <id>` | `--conversation <id>` / `--continue` |
| Quota visibility | interactive `/status`, `/usage` | interactive `/status` (verify) | interactive `/usage` |
| Native instruction file | CLAUDE.md (imports AGENTS.md) | AGENTS.md | AGENTS.md + GEMINI.md |
| Mobbin MCP | yes | not configured | not configured |
| LottieFiles MCP | yes (claude.ai connector, query verified 2026-12-09) | not configured | not configured |

Verified 2026-12-07 (Claude + Codex): schema-valid structured results, skill discovery (incl. Claude symlinks, Codex
`.agents/skills`), read-only write refusal, parallel worktrees, cross-provider handoff and crash recovery.
Constraints found: Codex `workspace-write` cannot write `.agents/**` or a worktree's Git index (workers don't commit);
Claude plan mode may write plan notes to `~/.claude/plans/` (outside the repo); merge gate is procedural, not enforced by Git.
agy (2026-12-07): headless auto-denies `command`, `write_file` and out-of-cwd `read_file` in plan mode and exits 0 with an
empty response — the lead must check stderr for "auto-denied". Inline diffs/spec into agy review briefs.
Verified since: agy as a T3 writer running Gradle (W-011…W-018); real usage-limit errors (Codex 2026-12-07/09, Claude 2026-12-08); `agy usage --json` gives programmatic quota.
Still unverified: programmatic quota for Claude/Codex (T3 Usage view / interactive only).

## 9. Validation plan (before production code) — tasks S-001…S-009
Each S-task records real evidence in PROGRESS; nothing below has been executed yet.

| ID | Check | Pass criteria |
|---|---|---|
| S-001 | Install Codex (`brew install --cask codex`) and agy (official installer, script reviewed), sign in with subscriptions; set `forced_login_method="chatgpt"`; confirm no API-key env; `codex login status`; agy auth type; Claude `/status` | all three show subscription auth; versions recorded; flags in config.yaml confirmed or corrected |
| S-002 | Update Android CLI (approval), install `android-cli` + `agp-9-upgrade` skills project-scope; Claude symlink adapter; check each CLI lists the skills | each provider discovers skills on demand; nothing injected globally |
| S-003 | MCP: verify Mobbin per provider; identify/evaluate a Lottie MCP (licence, auth, data sent) | decision recorded; blockers logged |
| S-004 | Read-only cross-provider task: each provider summarises `docs/PLAN.md` tier gates into `result.schema.json` | valid JSON from each; no files changed (`git status` clean) |
| S-005 | Structured handoff: provider A does step 1 of fixture task, writes checkpoint, stops; provider B resumes from checkpoint only | B does not redo step 1; final result consistent |
| S-006 | Worktree isolation with harmless fixture (`.agents/fixtures/hello-squad/` text file edit) on two parallel branches | main untouched; branches independent; worktrees removable |
| S-007 | Review + approval gates: seeded defect in fixture diff; reviewer on other provider read-only must flag it; attempt to write is refused by sandbox; merge blocked until human `approve` | defect found; write refused; no merge without approval |
| S-008 | Failure/usage-limit recovery drill: kill a worker mid-run (and simulate `usage_limited` result); resume on another provider | checkpoint-based recovery works; real quota exhaustion only noted if it actually occurs |
| S-009 | Optional: audit ryderderder/orchestrator at a pinned commit (or `porch review`) in a sandbox | adopt/reject ADR addendum; only after ≥5 squad tasks show manual dispatch is a bottleneck |

Prerequisite: **T-001** (Git repository) — worktrees need a repo.
