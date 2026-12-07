# Roles

Provider-independent role cards. A session takes **one** role per run; roles are not long-running processes.
Every card has: Responsibilities · Boundaries · Tools · Skills (load on demand) · Providers · Input · Output · Acceptance.
Common contract for all roles: input = task brief (`.agents/templates/task-brief.md`); output = result JSON
(`result.schema.json`) + short Markdown handoff; never edit `docs/PROGRESS.md`, `docs/PLAN.md` or shared files unless the
card says so; never print secrets, tokens, coordinates or `local.properties` contents.

| # | Role | Writes code? | Tier |
|---|---|---|---|
| 01 | Engineering Lead / Orchestrator | shared files + integration only | high |
| 02 | Android Architect | ADRs, contracts (via lead) | high |
| 03 | Technical Researcher | docs only | efficient |
| 04 | UI/UX Designer | design docs only | efficient |
| 05 | Motion and Visual Designer | assets + docs | efficient |
| 06 | Android Feature Developer | yes (task worktree) | efficient |
| 07 | Data and Integration Engineer | yes (task worktree) | efficient |
| 08 | Algorithms Engineer | yes (task worktree) | high |
| 09 | Independent Code Reviewer | no (read-only) | high |
| 10 | QA and Test Engineer | tests (task worktree) | efficient |
| 11 | Accessibility Specialist | read-only; fixes only when assigned | efficient |
| 12 | Performance and Release Engineer | build/perf config (exclusive tasks) | efficient |
