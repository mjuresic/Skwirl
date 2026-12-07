# Progress

Single source of truth for status. Update in the same commit as each task. Statuses: `todo`, `in-progress (agent, date)`,
`done (date)`, `blocked (reason)`, `deferred (reason)`. Record **actual** validation results only.

## Current state — 2026-12-07

- Phase: **M00-B complete: squad validated with Claude Code, Codex and Antigravity; no feature code written.**
  Repository is the unmodified Android Studio template + planning docs + `.agents/`.
- Git: local repository on `main` (T-001 done). No remote. Nothing pushed.
- Gates: Squad gate closed 2026-12-07 · P0 open · P1 locked · P2/P3 locked.

## Next

Next: **T-003** (Spotless/ktlint, exclusive). Parallel-safe docs: D-001, D-002, D-006.
agy allow rules added by owner and verified (2026-12-07).
Parallel-safe docs tasks in solo mode meanwhile: D-001, D-002 (Claude + Mobbin), D-006.

## Environment facts (verified 2026-12-07)

- AGP 9.5.3, Gradle 9.6.0, Kotlin 2.2.10 (AGP-bundled), compile/target 37, minSdk 33, JDK 25 daemon.
- Baseline `./gradlew :app:assembleDebug :app:testDebugUnitTest` → **BUILD SUCCESSFUL in 30s** (template code).
- MCP: Mobbin connected (Claude Code plugin). Claude Docs connected. **No Lottie MCP.** Gemini CLI binary not on PATH.
- Emulator AVD `Pixel_7_Pro` (API 37). No API 33 image. No device attached. `adb` only at `$ANDROID_HOME/platform-tools/adb`.
- Dependency versions: `docs/DEPENDENCY_AUDIT.md`.

## Blockers / owner input needed

| ID | Blocker | Affects | Fallback |
|---|---|---|---|
| B-1 | ~~Git author identity / SPEC.md~~ resolved: owner's global git identity; SPEC.md committed | T-001 | — |
| B-2 | Approved mascot artwork not in repo | D-005 | original placeholder vector, blocker stays open |
| B-3 | Mapbox public token / downloads token | J-005, J-010 | routing-unavailable state + timeline/schematic fallback |
| B-4 | Firebase project + `google-services.json` | T-009 configured path, Q-005 | verified no-op build; live verification pending |
| B-5 | No Lottie MCP configured | D-004 | native Compose motion |
| B-6 | No Git remote / `gh` CLI | T-011 CI execution | local equivalent command; CI unverified |
| B-7 | No API 33 system image / physical device | W-015 min-API run, Q-002 | install image; benchmarks marked pending |
| B-8 | ~~agy writer permissions~~ resolved: owner added scoped allow rules; still no curl / out-of-cwd reads | — | inline data in briefs |
| B-9 | ~~Android CLI update~~ done (1.1.17123800); telemetry still on unless `--no-metrics` is passed | — | always pass `--no-metrics` |
| B-10 | Programmatic quota only for agy (`agy usage --json`); Claude/Codex interactive (or T3 Usage view) | provider selection | manual selection by owner |

## Task status

| ID | Status | Validation evidence / notes |
|---|---|---|
| S-001 | done (2026-12-07) | Claude 2.1.332: `claude auth status` → authMethod claude.ai, `-p` → ok. Codex 0.174.0 installed (brew cask): `codex login status` → Logged in using ChatGPT; `forced_login_method="chatgpt"` added to ~/.codex/config.toml (backup `config.toml.bak-skwirl-20261207`); read-only exec → ok. agy 1.5.25 installed (installer reviewed): flags verified via --help; owner signed in (oauth-personal; no modelProvider); headless `-p` → ok (12k tokens). No *_API_KEY env vars. |
| S-002 | done (2026-12-07) | Android CLI 1.0 → 1.1.17123800. Installed `android-cli`, `agp-9-upgrade` (project scope; copies in `.agents/skills` + `.claude/skills`), Apache licence added, Skwirl skills symlinked for Claude. Discovery: Claude ✓ 9/9, Codex ✓ 9/9, agy ✓ 9/9. |
| S-003 | done (2026-12-07) | Mobbin: one `search_screens` call from Claude returned 3 iOS screens (MCP works). Codex/agy: no Mobbin config (UI/UX stays on Claude). Lottie: official hosted LottieFiles MCP (`https://mcp.lottiefiles.com/mcp`, OAuth) + Creator MCP exist; not added — deferred to D-004 with owner sign-in. |
| S-004 | done (2026-12-07) — Claude, Codex, agy (gemini-4-carbon-low, 30k tokens, accurate) | Read-only brief (summarise PLAN tier gates) → schema-valid results from claude-sonnet-5-5 and gpt-6.1-sol, both accurate; no repo changes. First attempt failed on schema portability → fixed (commit 13b9e71, `templates/SCHEMAS.md`). Usage seen: Codex 40k input tokens (18k cached); Claude 28k cache-read. |
| S-005 | done for Claude→Codex (2026-12-07) | Claude did step 1, checkpointed, stopped (`partial`); lead committed; Codex resumed from checkpoint only, noticed git superseded the checkpoint, did step 2 only. History: one commit per step with correct `Implemented-by`. Fixture branch deleted. |
| S-006 | done (2026-12-07) | Parallel writers: Claude (S-006a) and Codex (S-006b) in separate worktrees; main HEAD unchanged; branches each contain only their file; worktrees removed, branches deleted. Finding: Codex `workspace-write` cannot write `.agents/**` nor the worktree index in `<main>/.git/worktrees/` → rule adopted for all providers: workers don't commit, lead commits with `Implemented-by:` trailer. |
| S-007 | done (2026-12-07) — Codex + agy reviewers | agy: plan mode auto-denied `command` and `write_file` probes (no files written); review with diff inlined → `request_changes`, 2 blockers (Sum.kt:4, :6); file-based brief failed (read_file outside cwd auto-denied, exit 0, empty output) → inline pattern adopted. Codex: Seeded off-by-one + false "tests pass" claim → Codex read-only review `request_changes` with 2 major findings (Sum.kt:4, :6). Write probes: Codex read-only → `operation not permitted`; Claude plan mode + read-only allowedTools → edit blocked (it wrote a plan note under `~/.claude/plans/`, outside repo). Approval request produced; branch not merged; deleted. Gate is procedural. |
| S-008 | done (2026-12-07) | Claude writer killed (SIGKILL, exit 137) right after its step-1 checkpoint — real crash, no result JSON. `usage_limited` result clearly **simulated** by lead. Codex recovered from checkpoint + files: steps 2–5, 0 duplicates. No real usage-limit error observed (quota not deliberately exhausted). |
| S-009 | deferred | until ≥5 squad tasks |
| T-001 | done (2026-12-07) | `git log`: template import → gitignore hardening → SPEC → planning docs. Secrets check: none tracked. `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL. `git diff --check` flags only pre-existing template whitespace (gradlew.bat CRLF, settings.gradle.kts, libs.versions.toml) and SPEC.md Markdown line breaks — left intact; template whitespace for T-003. |
| T-002 | done (2026-12-07) | Squad run: writer claude-opus-5-5 (headless worktree), reviewer codex gpt-6.2-astra high → approve (2 doc nits fixed). Kotlin 2.5.0 (KGP 2.2.10 -> 2.5.0 via root compose plugin), JVM 17 toolchain, Compose BOM 2026.12.00, compileSdk 37.1/target 37/min 33. Lead on main after merge c616bc5: `clean assembleDebug assembleRelease testDebugUnitTest lintDebug` → BUILD SUCCESSFUL. Live Maven metadata matches catalog. Side effect: SDK platform 37.1 auto-installed. |
| T-003 | in-progress (orchestrator: cli-lead; writer antigravity, reviewer claude; 2026-12-07) | |
| T-004 | todo | |
| T-005 | todo | |
| T-006 | todo | |
| T-007 | todo | |
| T-008 | todo | |
| T-009 | todo | |
| T-010 | todo | |
| T-011 | todo | |
| T-012 | done (2026-12-07) | Squad run: writer antigravity gemini-4-neon-high (first agy writer task), reviewer codex gpt-6.1-sol → approve (1 doc nit fixed). Wrapper 9.6.0 → 9.9.3, generated by Gradle, dist SHA-256 pinned, jar SHA-256 = official 621008af…. Lead on main after merge c5a5708: `./gradlew --version` 9.9.3; `clean assembleDebug assembleRelease testDebugUnitTest lintDebug` → BUILD SUCCESSFUL; no deprecations; config cache reused. |
| D-001 | todo | |
| D-002 | todo | |
| D-003 | todo | |
| D-004 | todo | P2 |
| D-005 | todo | needs B-2 |
| D-006 | todo | |
| W-001 – W-020 | todo | |
| J-001 – J-014 | locked (P0 gate) | |
| G-001 – G-007 | locked (P0 gate) | |
| X-001 – X-006 | locked (P1 gate) | |
| Q-001 – Q-006 | todo (after gates) | |

Expand a range row into individual rows when its first task starts.

## Decisions log

- 2026-12-07 — Planning structure, PROGRESS vs IMPLEMENTATION_STATUS split (ADR-0003).
- 2026-12-07 — Screenshot tests via Roborazzi, Google plugin alpha-only (ADR-0004, proposed).
- 2026-12-07 — Squad: file-based protocol over official CLIs, no orchestration framework installed (ADR-0007, proposed).
  Rejected: zetbrush/multiagents (no licence, permission bypass); triforge/metaswarm (too heavy). Candidates for later: ryderderder/orchestrator, porch review.
- 2026-12-07 — Only the lead writes PROGRESS in squad mode (ADR-0003 amendment).
- 2026-12-07 — Owner approved ADR-0007, the M00-B install/validation plan, and T-001 first.
- 2026-12-07 — T3 Code (Beta) 0.1.13 = preferred orchestration candidate under owner evaluation; CLI workflow stays fallback; one orchestrator per task (ADR-0007 addendum, `docs/T3CODE_INTEGRATION.md`). Skwirl is not a T3 project yet (checked read-only).
- 2026-12-07 — agy `--output-format json` `.response` may contain progress text before the schema JSON; the lead parses the last JSON object (T-012).
- 2026-12-07 — Claude writer `--allowedTools` patterns don't match piped/compound Bash (`curl … | grep`); give writers pre-verified version data or allow the plain command (T-002 lesson).
- 2026-12-07 — Workers never stage/commit; the lead commits verified changes with an `Implemented-by:` trailer (S-006 finding).
- 2026-12-07 — Codex workers run with `--ignore-user-config` so the owner's desktop plugins (Slack, Calendar, browser, computer use) and memories never load in Skwirl runs; `forced_login_method` passed with `-c`.

## Handoff notes

- Planning session (Claude Code, 2026-12-07): created AGENTS/CLAUDE/GEMINI.md, PLAN, PROGRESS, DEPENDENCY_AUDIT, ADR 0001–0006,
  70 task files. No application code changed. No validation beyond the baseline build above was run.
- M00-B session (Claude Code, 2026-12-07): researched 7 repos + Android/Codex/Antigravity docs; created `.agents/` (config.yaml,
  12 roles, 7 skills, 5 workflows, templates + 2 JSON schemas), `docs/AGENT_WORKFLOW.md`, ADR-0007, S-001…S-009 tasks; updated
  AGENTS/CLAUDE/GEMINI.md, PLAN, ADR-0003, `.gitignore` (`.agents/state/`). Nothing installed. No squad validation executed;
  JSON schemas only parse-checked. No application code changed.
