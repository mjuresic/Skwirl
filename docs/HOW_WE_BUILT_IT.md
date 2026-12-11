# How Skwirl was built

Skwirl went from an empty Android Studio template to the app in the [README](../README.md) in five days, 7 to 11
December 2026. One engineer owned the scope, the design review and every merge. The code was written with AI coding
agents working as a small team; that process has its own page, [AI workflow](AI_WORKFLOW.md). This page is the
engineering story: the order of the work, why it went in that order, and what the history shows.

All numbers below come from `git log` on `main`, not from estimates.

## The plan before the code

Work started from a written product contract, [SPEC](../SPEC.md), not from a prompt. On the first day it was split into
small tasks with explicit dependencies and acceptance criteria ([PLAN](PLAN.md), one file per task in
[`tasks/`](tasks/)). Tasks were grouped into tiers so the mandatory part could never be put at risk by the interesting
part:

| Tier | Scope | Rule |
|---|---|---|
| P0 | The weather app: search, location, current / hourly / daily forecast, offline cache, states, two languages, accessibility, tests, CI | Must be complete before anything else is claimed |
| P1 | Journey: routing, timed checkpoints, hazard rules, Smart Departure | Allowed to start once P0 was stable; hidden behind a build flag until finished |
| P2 / P3 | Trip guard, live updates, optional AI features | Deferred on purpose; listed in [Implementation status](IMPLEMENTATION_STATUS.md) |

"Stop adding features when core quality is at risk" is a written rule in the SPEC, and it decided several cuts.

## Timeline

```mermaid
gantt
    title Five days, 7-11 December 2026
    dateFormat YYYY-MM-DD HH:mm
    axisFormat %a %H:%M
    section Foundation
    Toolchain, quality gates, modules       :2026-12-07 03:00, 2026-12-07 22:00
    Agent workflow and its drills           :2026-12-07 03:00, 2026-12-07 06:00
    section Weather (P0)
    Design research and visual direction    :2026-12-07 20:00, 2026-12-08 07:00
    Domain, Open-Meteo, Room cache          :2026-12-07 21:00, 2026-12-08 02:00
    Search, dashboard, places, location     :2026-12-08 01:00, 2026-12-08 23:00
    Settings, CI, observability, profiles   :2026-12-09 01:00, 2026-12-09 12:00
    Croatian localization                   :2026-12-09 12:00, 2026-12-09 14:00
    section Journey (P1)
    Route index, checkpoints, hazards       :2026-12-09 12:00, 2026-12-09 13:00
    Routing, forecasts, 49 departure slots  :2026-12-09 19:00, 2026-12-09 23:30
    Planner, timeline, Smart Departure UI   :2026-12-10 04:00, 2026-12-10 10:30
    Map, saved trips, road names and status :2026-12-10 11:00, 2026-12-10 15:30
    section Finish
    Mascot, motion, branding                :2026-12-10 00:00, 2026-12-10 03:00
    Fixes, search ranking, validation, docs :2026-12-10 15:30, 2026-12-11 14:00
```

### Day 1: foundation before features

The first commits are build work, not screens: the toolchain upgraded to the latest stable versions, the Gradle
wrapper, Spotless, Android Lint, Detekt, the test stack, Kover and one aggregate `qualityCheck` task. Only then came
the convention plugins and the module structure, and the first domain model at the end of the day.

The reason is cost. A formatter, a linter and a module boundary added on day 4 means rewriting three days of code; added
on day 1 they cost an hour and every later commit is checked against them.

### Day 2: the weather app

The forecast path was built bottom up: the Open-Meteo client, the Room cache, the offline-first repository, then the
dashboard state holder and only then the UI. Search, saved places and the optional location followed. Before the UI,
a design research task collected references from comparable apps and fixed the visual direction, tokens and screens in
[`design/`](design/).

### Day 3: hardening P0, starting Journey

CI with SHA-pinned actions, observability behind a no-op default, the launcher icon and splash, macrobenchmarks with
Baseline Profiles, and the Croatian translation. The Journey engine started the same day as pure Kotlin with no UI: a
route geometry index, timed checkpoints, the hazard evaluator, hazard zones and the evaluation of 49 departure slots
offline. Each piece shipped with its own tests before anything depended on it.

### Day 4: Journey UI and the map

The planner, the accessible checkpoint timeline and Smart Departure landed in the morning, and Journey was switched on
by default. Feedback from using the app on a device then drove the afternoon: a real map instead of a drawn schematic,
road and town names instead of "km 50", saved trips, road status next to the weather, and risk signs that differ by
shape and word, not only colour.

### Day 5: polish, ranking, validation

Search result ranking on the device, a package regroup inside the larger modules, a full validation run and these
documents.

## What the history shows

```mermaid
xychart-beta
    title "Commits per day"
    x-axis ["Mon 7", "Tue 8", "Wed 9", "Thu 10", "Fri 11"]
    y-axis "Commits" 0 --> 90
    bar [72, 83, 67, 38, 15]
```

```mermaid
pie showData
    title Commit types (275 commits)
    "docs" : 121
    "fix" : 57
    "feat" : 50
    "test" : 16
    "build" : 16
    "other (chore, perf, refactor, style, ci)" : 15
```

- **`docs` is the largest type, on purpose.** Each finished task records its evidence in [Progress](PROGRESS.md) and
  each decision with an alternative worth keeping becomes an [ADR](adr/). That is what let work move between sessions
  and between tools without losing context.
- **`fix` outnumbers `feat`.** Most fixes came from independent review and from using the app on a device, before the
  change reached `main`. Many `feat` commits are whole tasks with their tests.
- **Tests ship with the code.** The 16 `test` commits are mostly screenshot goldens recorded on CI; unit and UI tests
  are in the same commit as the behaviour they cover.

Size at the end, in lines of Kotlin: about 33,100 production, 26,200 test (24,000 JVM, 2,100 instrumented) and
1,500 in other source sets such as benchmarks. About 900 JVM tests, 59 instrumented tests and 99 screenshot goldens.

## Practices that held up

- **Contracts before implementations.** Domain interfaces and models came first, so the UI and the data layer could be
  written and tested in parallel against fakes.
- **One source of truth per piece of state.** The Room cache for forecasts, one immutable UI state per screen.
- **Typed errors and explicit time.** No exception crosses a layer boundary as a surprise, and every "now" comes from an
  injected `Clock`, which made the 24-hour departure replay testable.
- **Evidence, not claims.** Validation results are recorded as they were run, or as `not_run` with a reason.
  [Testing](TESTING.md) has the latest run.
- **Small, green, conventional commits.** Every commit on `main` passes the gate; history reads as a changelog.

## What was cut

Trip guard (live monitoring during a drive), the optional AI features and the platform integrations from the SPEC's
optional tiers were deferred by decision, not left half done. The [Implementation status](IMPLEMENTATION_STATUS.md)
lists each with its reason, and [Decisions](DECISIONS.md) explains the larger trade-offs.
