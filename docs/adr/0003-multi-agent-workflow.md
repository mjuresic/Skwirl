# ADR-0003 — Multi-agent workflow and progress tracking

**Status:** Accepted; amended by ADR-0007 (squad mode). **Date:** 2026-12-07

## Context
Claude Code, Gemini CLI and other agents alternate without shared conversation history. SPEC.md is ~60 KB; loading it
every session wastes context. SPEC §0 asks for `docs/IMPLEMENTATION_STATUS.md` updated per milestone (no commit per
status update); the owner additionally asked for `docs/PROGRESS.md` updated after every task.

## Decision
- Auto-loaded files (`AGENTS.md`, `CLAUDE.md`, `GEMINI.md`) stay short; CLAUDE/GEMINI import AGENTS.md.
- `docs/PLAN.md` = roadmap, tier gates, task index. `docs/tasks/<ID>-*.md` = immutable-ish task specs listing the SPEC
  sections to read. `docs/PROGRESS.md` = the only mutable status table + handoff notes.
- PROGRESS is updated **in the same commit** as the task's work (satisfies "no commit per status update").
- `docs/IMPLEMENTATION_STATUS.md` (reviewer-facing, SPEC §0/§13) is created in W-020 and refreshed at each milestone
  gate from PROGRESS.
- Task IDs: `T-` foundation, `D-` design, `W-` weather (P0), `J-` journey (P1), `G-` trip guard (P1),
  `X-` optional experiments (P2/P3), `Q-` final quality/release. IDs are never reused.

## Consequences
Agents must keep PROGRESS accurate; stale PROGRESS is the main failure mode, so each task's acceptance includes it.

## Amendment (ADR-0007, 2026-12-07)
In squad mode only the Engineering Lead writes `docs/PROGRESS.md`, `docs/PLAN.md` and task files; workers report through
structured results in `.agents/state/runs/<TASK>/` (git-ignored) and the lead records durable outcomes in PROGRESS within the
integration commit. Task ID prefix `S-` added for squad tooling tasks. Solo mode is unchanged (the solo agent is the lead).
