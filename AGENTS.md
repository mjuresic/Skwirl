# AGENTS.md — Skwirl shared engineering rules

Skwirl is a native Android weather + route-intelligence interview showcase (Kotlin, Compose).
These rules apply to every coding agent (Claude Code, Codex, Antigravity, others). Keep this file short.

## Which mode are you in?

- **Squad worker** (you received a brief from `.agents/templates/task-brief.md`): follow the brief and your role card in
  `.agents/roles/`. Work only in the given worktree and owned paths. Return the structured result. **Do not edit
  `docs/PROGRESS.md`, `docs/PLAN.md` or shared files** — request changes in `shared_change_requests`.
- **Lead / solo agent** (no brief): you are the Engineering Lead. Follow the session protocol below and `docs/AGENT_WORKFLOW.md`.

## Session protocol (lead / solo — no conversation history is assumed)

1. Read `docs/PROGRESS.md` (state, next task, handoff notes). Do **not** read all of `SPEC.md`.
2. Pick the task under **Next**, or the lowest-ID `todo` task whose dependencies are `done`. Respect tier gates (`docs/PLAN.md`).
3. Read the task file `docs/tasks/<ID>-*.md`, only the SPEC sections it lists (`awk '/^### 5.2/,/^### 5.3/' SPEC.md`), and its ADRs.
4. Mark it `in-progress` in PROGRESS. Inspect `git status` first; never discard others' work.
5. Implement or dispatch only the task scope. New work → new task file + PLAN row, not scope creep.
6. Run the validation commands; record **actual** results. Independent review is required for significant code changes.
7. Update PROGRESS in the same commit as the integrated work. Only the lead writes PROGRESS.
8. Stopping mid-task: leave it `in-progress` with a checkpoint/handoff note (skill `skwirl-handoff`).

## Non-negotiables

- `SPEC.md` is the product contract; SPEC wins on conflict. Record deviations in an ADR or PROGRESS "Decisions".
- **minSdk = 33.** Never lower it. Gate newer APIs at runtime.
- Never fabricate validation results, tool/MCP output, measurements, screenshots or Git history. "not_run: <reason>" is fine.
- No secrets, tokens, `local.properties` contents, keystores, `google-services.json`, user/device coordinates or private config in Git,
  logs, prompts or results. Subscriptions only: never use or suggest paid API-key fallback.
- Stable pinned dependencies only (`gradle/libs.versions.toml`, `docs/DEPENDENCY_AUDIT.md`); re-verify at source before changes.
- Accessibility (checklist: `docs/ACCESSIBILITY.md`) and tests are acceptance criteria of every UI/behaviour task, shipped in the same commit.
- Optional P2/P3 integrations are isolated and removable; core works without Mapbox token, Firebase, location or network.
- Never use permission-bypass flags (`--dangerously-skip-permissions`, `danger-full-access`, auto-approve-all).

## Architecture (details: `docs/adr/`)

Pragmatic clean architecture + UDF. `:core:domain` is pure Kotlin (no Android/Retrofit/Room/Mapbox/Compose/Firebase).
Data implements domain contracts; UI depends on domain + design system; `:app` wires Hilt. Immutable UI state,
`collectAsStateWithLifecycle`, `java.time` + injected `Clock`, injected dispatchers, typed errors, never swallow cancellation.

## Git

- Conventional, logical, green commits (`feat(weather): …`, `build: …`, `test: …`). `git diff --check` + staged review first.
- Parallel writers use separate worktrees/branches `squad/<TASK>-<provider>`; workers never stage/commit — the lead commits
  verified changes with an `Implemented-by:` trailer. Reviewers are read-only.
- **One orchestrator per task/worktree** (`cli-lead` or `t3code`), claimed in PROGRESS + `.agents/state/runs/<TASK>/OWNER`;
  never touch a task or worktree another orchestrator owns (`docs/T3CODE_INTEGRATION.md`).
- Never force-push, rewrite shared history, backdate, merge to `main` or push without explicit human approval.
- Disclose AI assistance truthfully; use the attribution trailer your tool/user requires.

## Commands

```bash
./gradlew qualityCheck          # aggregate gate: spotless, lint (debug+release), detekt, unit tests, Kover
./gradlew assembleDebug testDebugUnitTest lintDebug
./gradlew spotlessCheck         # formatting gate (ktlint + Compose rules); fix with ./gradlew spotlessApply
```
JDK 25 Gradle daemon. `adb` is at `$ANDROID_HOME/platform-tools/adb`; prefer the official `android` CLI (`--no-metrics`).
