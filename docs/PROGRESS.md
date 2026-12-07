# Progress

Single source of truth for status. Update in the same commit as each task. Statuses: `todo`, `in-progress (agent, date)`,
`done (date)`, `blocked (reason)`, `deferred (reason)`. Record **actual** validation results only.

## Current state — 2026-12-07

- Phase: **planning + M00-B squad design complete; no feature code written; squad not yet validated.**
  Repository is the unmodified Android Studio template + planning docs + `.agents/`.
- Git: local repository on `main` (T-001 done). No remote. Nothing pushed.
- Gates: Squad gate (S-001…S-008) open · P0 open · P1 locked · P2/P3 locked.

## Next

1. **S-001** — install Codex + agy (approved 2026-12-07); owner completes interactive subscription sign-ins.
2. Then S-002…S-008 in order (`docs/PLAN.md`); squad gate must close before T-002.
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
| B-8 | Codex CLI and Antigravity `agy` not installed (Codex config exists, no binary) | S-001, all cross-provider work | Claude-only squad with fresh-session review |
| B-9 | Android CLI update 1.0 → 1.1 pending; telemetry on unless `--no-metrics` | S-002 | keep 1.0, pass `--no-metrics` |
| B-10 | No programmatic quota for any provider (interactive `/status`/`/usage` only) | provider selection | manual selection by owner |

## Task status

| ID | Status | Validation evidence / notes |
|---|---|---|
| S-001 – S-008 | todo (ADR-0007 approved 2026-12-07) | nothing executed yet |
| S-009 | deferred | until ≥5 squad tasks |
| T-001 | done (2026-12-07) | `git log`: template import → gitignore hardening → SPEC → planning docs. Secrets check: none tracked. `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL. `git diff --check` flags only pre-existing template whitespace (gradlew.bat CRLF, settings.gradle.kts, libs.versions.toml) and SPEC.md Markdown line breaks — left intact; template whitespace for T-003. |
| T-002 | todo | |
| T-003 | todo | |
| T-004 | todo | |
| T-005 | todo | |
| T-006 | todo | |
| T-007 | todo | |
| T-008 | todo | |
| T-009 | todo | |
| T-010 | todo | |
| T-011 | todo | |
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

## Handoff notes

- Planning session (Claude Code, 2026-12-07): created AGENTS/CLAUDE/GEMINI.md, PLAN, PROGRESS, DEPENDENCY_AUDIT, ADR 0001–0006,
  70 task files. No application code changed. No validation beyond the baseline build above was run.
- M00-B session (Claude Code, 2026-12-07): researched 7 repos + Android/Codex/Antigravity docs; created `.agents/` (config.yaml,
  12 roles, 7 skills, 5 workflows, templates + 2 JSON schemas), `docs/AGENT_WORKFLOW.md`, ADR-0007, S-001…S-009 tasks; updated
  AGENTS/CLAUDE/GEMINI.md, PLAN, ADR-0003, `.gitignore` (`.agents/state/`). Nothing installed. No squad validation executed;
  JSON schemas only parse-checked. No application code changed.
