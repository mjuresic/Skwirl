# Documentation map

Start with the [README](../README.md). The pages below are grouped by who they are for.

## Read these

The story of the project, in the order it is best read:

| Page | What it answers |
|---|---|
| [How it was built](HOW_WE_BUILT_IT.md) | The five days: plan, order of work, what the history shows |
| [Decisions](DECISIONS.md) | The choices that shaped the app, their cost, and deviations from the SPEC |
| [Tech stack](TECH_STACK.md) | Libraries, services and tools, with versions and reasons |
| [Architecture](ARCHITECTURE.md) | How weather, Journey and Smart Departure work; modules and rules |
| [AI workflow](AI_WORKFLOW.md) | How AI agents were used as a reviewed team, with numbers and trade-offs |

Reference, when you need the detail:

| Page | Contents |
|---|---|
| [SPEC](../SPEC.md) | The product contract the app was built against |
| [Implementation status](IMPLEMENTATION_STATUS.md) | What is done, not done and deferred, mapped to the SPEC |
| [Testing](TESTING.md) | Test commands, coverage by layer, latest recorded results |
| [Build](BUILD.md) | Build variants, optional configuration, the minified smoke check |
| [Demo](DEMO.md) | A six-minute walkthrough of the app |
| [Accessibility](ACCESSIBILITY.md) | Checklist and evidence |
| [Performance](PERFORMANCE.md) | Benchmarks, profiles and measured numbers |
| [Observability](OBSERVABILITY.md) | Optional Firebase, consent, what is reported |
| [ADRs](adr/) | One record per architecture decision |
| [Asset licences](ASSET_LICENSES.md) | Fonts, artwork, data and map attributions |

Design background: [Design research](DESIGN_RESEARCH.md) (references from comparable apps) and [`design/`](design/)
(visual direction, tokens, screens, motion, icons, mascot).

## Process records

These files exist for the AI agents that built the app, and as a record of how the work went and why. They are useful
for finding when and why something was decided, not for understanding the app.

| File | Role |
|---|---|
| [Progress](PROGRESS.md) | The task log: status, evidence and handoff notes for every task. The source of truth during development |
| [Plan](PLAN.md) | Roadmap, tier gates and the task index with dependencies |
| [`tasks/`](tasks/) | One specification per task, with acceptance criteria and the SPEC sections to read |
| [Dependency audit](DEPENDENCY_AUDIT.md) | Where each version was verified and when |
| [Agent workflow](AGENT_WORKFLOW.md) | The agents' operating manual: roles, dispatch, review, recovery |
| [T3 Code integration](T3CODE_INTEGRATION.md) | How the orchestrator was used and its limits |
| [`AGENTS.md`](../AGENTS.md), [`CLAUDE.md`](../CLAUDE.md), [`GEMINI.md`](../GEMINI.md) | Rules loaded automatically by each coding agent |
| [`.agents/`](../.agents/) | Role cards, skills, workflows and result schemas |
| `.claude/skills/` | Links that expose the skills to Claude Code |
