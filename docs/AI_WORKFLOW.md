# AI workflow

Skwirl was written with AI coding agents. Not one assistant in a chat window, but a process modelled on a small
engineering team: one lead, writers in isolated checkouts, reviewers from a different AI provider, and one person who
owns the scope and approves everything that cannot be undone.

It is more process than a five-day app strictly needs. The point was to try, at small scale, how a team would use
several AI agents in parallel without losing control of quality. This page explains how it worked, with numbers from
the Git history, and what it cost. The operating manual the agents follow is [Agent workflow](AGENT_WORKFLOW.md); the
decision records are [ADR-0003](adr/0003-multi-agent-workflow.md) and
[ADR-0007](adr/0007-multi-provider-orchestration.md).

## In numbers

| | | Source |
|---|---|---|
| Commits | 275 over five days | `git rev-list --count HEAD` |
| Commits written by a delegated agent | 98 | `Implemented-by:` trailer |
| Task specifications | 103 | [`tasks/`](tasks/) |
| Agent roles | 12 | [`.agents/roles/`](../.agents/roles/) |
| Architecture decision records | 16 | [`adr/`](adr/) |
| Logged dispatch decisions (which model, why) | 68 | `routing.log` per task, git-ignored |
| JVM tests at the end | about 900 | [Testing](TESTING.md) |

```mermaid
pie showData
    title Commits by delegated writer (Implemented-by trailer)
    "Claude (Opus 5.5, Sonnet 5.5)" : 44
    "Codex (gpt-6.2-sol, gpt-6.2-astra)" : 34
    "Antigravity (gemini-4-neon, gemini-4-carbon)" : 20
```

The other 177 commits were made by the lead session directly: documentation, integration, small fixes and these
pages.

## Three principles

- **State lives in Git, not in a conversation.** [Progress](PROGRESS.md) is the single source of truth. Every session,
  from any provider, starts by reading it, so a crash, a usage limit or a switch of tool loses nothing.
- **Nobody reviews their own work.** Code written by one provider is reviewed, read-only, by another.
- **Evidence, not claims.** Agents return a structured result: what changed, which commands ran with which output, and
  what was not run and why. Inventing a validation result is an explicit violation of the shared rules
  ([AGENTS.md](../AGENTS.md)).

## Roles

Roles are short prompt cards, not running processes. Each one says what the role is responsible for, which paths it may
change and what it must return.

```mermaid
flowchart LR
    owner(["Owner<br/>scope, approvals, merges"])
    lead["Engineering lead<br/>plans, dispatches, verifies, commits"]
    subgraph writers["Writers, one Git worktree each"]
        arch["Architect<br/>Algorithms"]
        feat["Feature, Data, QA"]
        ui["UI / UX, Motion,<br/>Accessibility"]
        perf["Performance,<br/>Release"]
    end
    reviewer["Independent reviewer<br/>other provider, read-only"]
    owner <--> lead
    lead -- brief --> writers
    writers -- structured result --> lead
    lead -- diff --> reviewer
    reviewer -- verdict --> lead
```

The rules that keep it stable:

- **Only the lead writes shared files** such as [Progress](PROGRESS.md) and [Plan](PLAN.md). A writer that needs a
  change asks for it in its result.
- **Writers never commit.** The lead reads the diff in the writer's worktree, reruns the validation and commits with an
  `Implemented-by: <tool> (<model>, <effort>)` trailer, so the history says who wrote what.
- **A brief carries only the task's context:** the task file, the names of the SPEC sections, the relevant ADRs and the
  paths the writer owns. Never the whole repository or the whole SPEC.
- **A person approves what cannot be undone:** a merge to `main`, a push, accepting an ADR, a new dependency, a new tool
  and anything that costs money. Agents do the rest on their own.

## The life of a task

```mermaid
flowchart TD
    A["Lead picks the next task<br/>from Progress"] --> B["Brief: task file, SPEC sections,<br/>ADRs, owned paths"]
    B --> C["Writer implements in its own<br/>worktree and branch"]
    C --> D["Structured result:<br/>changes, commands run, not run"]
    D --> E["Lead reads the diff and<br/>reruns the validation"]
    E --> F["Reviewer from another provider,<br/>read-only"]
    F --> G{"Verdict"}
    G -- "changes requested<br/>(at most two rounds)" --> C
    G -- "approved" --> H["Lead commits with<br/>Implemented-by trailer"]
    G -- "still failing after two rounds" --> P["Owner decides"]
    H --> I["Progress updated in the<br/>same commit; CI runs"]
```

Small documentation and mechanical changes are made by the lead directly, but they pass the same gate.

The loop has a ceiling: at most two review rounds and one fix attempt per finding, then a person decides. Without it,
agents can keep fixing each other indefinitely.

When a writer stopped on a usage limit, the next session continued from the checkpoint on the same branch, often with a
different provider. W-017, for example, was started by Antigravity, stopped on Gemini's five-hour limit, continued by
Codex from the checkpoint and verified by the lead.

## Several providers, in parallel

Three providers, all used through subscriptions. Paying for API keys as a fallback is explicitly ruled out.

| Tool | Models | Best at |
|---|---|---|
| Claude Code | Opus 5.5, Sonnet 5.5 | Lead, architecture, UI with design references, hard algorithms |
| Codex CLI | gpt-6.2-sol, gpt-6.2-astra | Data layer, Room migrations, instrumented tests, review |
| Antigravity | gemini-4-neon, gemini-4-carbon | Feature work, UI |

**Orchestration.** On day one the workflow was a file-based protocol that runs on the plain command-line tools in
headless mode, with a JSON schema for results. It was validated the same day with eight drills (S-001 to S-008):
structured results, worktree isolation, handing a task from one provider to another, a read-only reviewer refusing to
write, and recovery after a crash. After that, [T3 Code](T3CODE_INTEGRATION.md) became the main orchestrator: it starts
a delegated task in its own worktree and shows its progress. The command-line protocol stays as the fallback, and nothing
in `.agents/` depends on T3 Code.

**Parallel work has rules:**

- At most **two writers** at a time, only when their dependencies are done and the paths they own do not overlap.
- Tasks that change the build (`settings.gradle.kts`, `gradle/`, `build-logic/`) are **exclusive**.
- **One orchestrator per task**, recorded in Progress, so two lead sessions never touch the same worktree.

**Routing by risk.** The model and the reasoning effort are chosen separately. Routine work goes to efficient models;
the strongest model is used when a task is hard or a cheaper one has already failed at it. Every dispatch decision is
logged with its reason. About 20 % of each provider's weekly budget was kept for the final validation.

## Five layers of quality control

AI writes fast and sounds confident, so quality had to come from structure, not trust.

1. **A result contract.** A writer returns JSON that follows [`result.schema.json`](../.agents/templates/result.schema.json),
   not prose: changed files, commands with their output, and `not_run: <reason>` for anything skipped.
2. **The lead reruns it.** A writer's result is never taken at its word. The lead runs the targeted validation in the
   worktree, and the full gate once on the final commit.
3. **Review by another provider.** Required for every code or build change, read-only, with a verdict and findings by
   severity ([`review.schema.json`](../.agents/templates/review.schema.json)). When the other providers were out of
   quota, the lead reviewed and Progress says so.
4. **A ceiling and escalation.** Two review rounds, then the owner decides.
5. **Automatic gates.** `qualityCheck` (formatting, Lint for debug and release with no baseline, Detekt, unit tests,
   coverage), screenshot goldens and GitHub CI on every push.

### Example: city search (W-010)

The search ViewModel was written by Antigravity and reviewed by Codex. The first review found three major issues, which
were fixed. The second found three more, and the lead asked for a redesign around request generations instead of more
patches. The third approved those fixes but found a new race: after the five-second `WhileSubscribed` stop, a query
changed while the screen was in the background could briefly show the previous query's results.

At that point the ceiling stopped the automatic loop and the task waited for the owner. A targeted fix was approved and
the task closed after six review rounds in total, each race covered by a regression test. It is the kind of bug a
person easily misses in code review; here a model from a different provider caught it.

## Seeing the screen

Tests say the code works, not that the screen looks right. A UI task was not done until an agent had looked at the real
screen.

- **Before code: research.** Design started from references, not from a model's taste: an analysis of a comparable
  weather app, 38 cited references from Mobbin across nine areas, then screens and tokens for light and dark, with a
  script that checks the contrast of every colour pair ([Design research](DESIGN_RESEARCH.md), [`design/`](design/)).
- **During work: the emulator.** A fixed checklist (skill `skwirl-visual-validation`): animations off for determinism,
  each state captured in light and dark, at 100 % and 200 % text, on compact and expanded widths, and the semantics read
  from the layout tree (labels, roles, headings, 48 dp touch targets). Through T3 Code the agent drives the emulator and
  the owner watches it live.
- **After work: pixels locked.** 99 Roborazzi goldens and instrumented accessibility checks on every main screen. What
  an agent cannot check, such as how TalkBack sounds, is listed as a check for a person.

## Working overnight

Agents do not sleep; people do. Overnight autonomy was a written, limited permission recorded in Progress before the
owner left, never an open-ended run.

The first night's rules (8 December, from 01:40 until about 09:00):

- P0 tasks only;
- the lead may integrate a branch without per-task approval only if an independent review passed, the gates are green,
  no major or critical finding is open and validation after integration passes;
- integration goes to a separate `overnight/integration` branch, never to `main`;
- no push, no pull request, nothing destructive, no paid fallback.

That night integrated the second visual direction, the core of the motion design, the offline-first repository and four
more tasks. City search was parked for the owner because it hit the review ceiling. The session stopped at 11:17 after
hitting Claude's five-hour limit twice. In the morning the owner reviewed the branch and fast-forwarded `main` to it.

| Night (22:00 to 09:00) | Commits |
|---|---|
| 7 → 8 December | 45 |
| 8 → 9 December | 44 |
| 9 → 10 December | 22 |
| 10 → 11 December | 12 |

The worst outcome of a bad night is a few local commits thrown away in the morning.

## What worked

- **Speed without losing control.** 275 commits and about 900 tests in five days, and no merge to `main` or push
  happened without the owner's approval.
- **Resilience to limits.** Usage limits really happened, on every provider. None lost work, because the state was in
  Git and in checkpoints, not in a model's context.
- **Diversity catches bugs.** A model from another provider does not share the writer's blind spots; the search race
  above is one example.
- **Fixed cost.** Three subscriptions, no per-token billing, so comparing models cost nothing extra.
- **Human gates where they matter.** The owner approved what is irreversible, not every step.
- **Code a person can maintain.** A standing rule for every agent: no over-engineering, tests in the same commit, and
  documentation a developer without AI tools can follow.

## What it cost

- **Process overhead.** 121 of the 275 commits are documentation. For a small task, the brief, worktree and review can
  take longer than the work.
- **The lead is a bottleneck.** Every integration, verification and Progress update passes through one session, with its
  own context and quota limits.
- **Tools have sharp edges.** One tool in read-only mode silently refused commands and exited 0 with an empty answer;
  another's sandbox could not write to a worktree's Git index; a third rejected every piped shell command under its
  allow-list. Each cost time before it was written down.
- **Quota is not visible programmatically** for every provider, so routing was sometimes a guess.
- **Visual regressions show up on CI**, because goldens are recorded on Linux and development happened on a Mac.

**When not to use it:** for a five-line bug or a one-off script, one agent is enough. The process pays off when the work
does not fit in one context and mistakes are expensive. That is why solo mode is still allowed in
[AGENTS.md](../AGENTS.md).

## What next

1. Turn the standard flows in [`.agents/workflows/`](../.agents/workflows/) into scripts instead of running them by hand.
2. Render screenshot goldens in a local Linux container, so visual changes are seen before CI.
3. Read quota for every provider, so routing uses the real budget.
4. Run the independent review as a CI step on pull requests, with the same verdict schema.

In one sentence: AI does not replace an engineering process, it speeds one up, but only if the process exists. Roles,
isolation, result contracts, independent review and human approval are the tools a human team uses too; here they are
written down precisely enough for a model to follow.
