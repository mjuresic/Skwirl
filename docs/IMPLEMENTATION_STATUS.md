# Implementation status

Weather milestone, 2026-12-09. This snapshot follows the task rows, decisions and blockers in
[PROGRESS](PROGRESS.md). [PLAN](PLAN.md) defines the tier gates. The P0 gate remains open for lead review.

| SPEC area | Status | Evidence |
|---|---|---|
| §1, §5 Weather assignment | Done | W-001–W-014 deliver city search, optional current location, current/hourly/daily forecasts, saved and recent places, offline cache and reconnect behavior. W-023 records the integrated defect and polish batch. [Task evidence](PROGRESS.md#task-status) |
| §2 Research, visual design and accessibility | Partial | D-001–D-003 and W-021 document research and the original visual system. W-009 records the API 37 visual review, and W-016 records deterministic screenshot checks. D-005 (adaptive/monochrome launcher icon, native splash) and W-024 (mascot on welcome/empty states) are done and reviewed; device captures of launcher/splash are pending (B-11) and the provisional mark awaits owner approval (B-2). W-019 completed static and automated checks with limits. [Design research](DESIGN_RESEARCH.md), [accessibility evidence and pending checks](ACCESSIBILITY.md) |
| §3–4 Android foundation and quality | Done | Kotlin, Compose, Hilt and separated domain/data/UI modules. T-002–T-008, T-010, T-012 and T-014 record toolchain and quality work. W-023 records the latest post-integration gate exit 0. [Architecture](ARCHITECTURE.md), [testing](TESTING.md) |
| §6 Journey Planner and Smart Departure | Open | J-001–J-014 are locked until the P0 gate. The submission defaults to Journey off (`JOURNEY_ENABLED`). Mapbox access is pending (B-3). [Plan](PLAN.md), [scope decision](PROGRESS.md#decisions-log) |
| §7 Live Trip Guard and deterministic replay | Deferred | G-001–G-007 are optional backlog by owner decision. The planned Journey checkpoint is J-014. [Scope decision](PROGRESS.md#decisions-log) |
| §8 Optional integrations | Deferred | X-001–X-006 are locked by the tier gate. The completed P0 motion uses native Compose (D-004, W-021). [Plan](PLAN.md), [task evidence](PROGRESS.md#task-status) |
| §9 Privacy and observability | Partial | W-013/W-018 record location handling, cache controls and consent. T-009 and W-017 record no-op verification and configured-build checks with synthetic Firebase config. Live Firebase delivery remains open (B-4, Q-005). [Observability](OBSERVABILITY.md) |
| §10 Verification, performance and CI | Partial | W-015 CUJs passed on API 37. W-019 recorded feature 29/29 and app 11/13. API 33 and the human device pass remain open (B-7, B-11). T-011 added CI and passed the local equivalent. Hosted CI has no run (B-6). Performance evidence is in Q-001, pending integration with Q-002, and is emulator-only. [Testing matrix](TESTING.md), [CI workflow](../.github/workflows/ci.yml) |
| §11 Git and quality discipline | Partial | PROGRESS records local integration commits, review rounds and validation by task. No remote is configured (B-6). [Task evidence](PROGRESS.md#task-status) |
| §12–13 Milestone and reviewer handoff | Open | README, testing and status documents are present. W-020 fresh-clone verification and reviewer media from the running app remain pending. [README](../README.md), [W-020 acceptance](tasks/W-020-p0-gate-docs.md) |

## P0 gate checklist

Each row maps to [SPEC §1.1](../SPEC.md#11-scope-gates). See [task evidence](PROGRESS.md#task-status)
and [blockers](PROGRESS.md#blockers--owner-input-needed) for the corresponding records.

| P0 item | Status | Evidence or open condition |
|---|---|---|
| City search | Done | W-003, W-010 and W-011 implement search and selection. W-015 covers search → pick → forecast. |
| GPS option | Done | W-013 implements tap-to-request location. The API 37 walkthrough exercised approximate grant, timeout and denial. W-015 covers the permission denial journey. |
| Current/hourly/daily forecast | Done | W-001, W-002, W-008 and W-009 implement and render forecasts. W-015 checks all three sections. |
| Cache | Done | W-004 and W-005 cover the Room cache and offline-first repository. W-014 and W-015 cover offline, stale and reconnect behavior. |
| Loading/error/empty states | Done | W-009 and W-011 implement the states. W-016 records deterministic goldens. |
| Original design | Done with limits | D-003, W-009, W-021 (design + motion), D-005 (icon + splash, reviewed from rendered layers and goldens), W-024 (mascot moments, goldens). Pending: on-device launcher/splash capture (B-11) and owner approval of the provisional mark (B-2). |
| Accessibility | Open | W-019 recorded ATF and focus/semantics checks. Human TalkBack, Switch Access, Voice Access, Accessibility Scanner and physical keyboard checks remain pending, as does the API 33 device matrix. |
| Tests | Open | W-015 app 12/12 and feature 29/29 on API 37. W-019 app 11/13 and feature 29/29, with the held UiAutomation session blocking the location denial test. A clean connected run and API 33 coverage remain open. |
| Automated quality gates | Done | W-023 post-integration `qualityCheck assembleDebug assembleRelease assembleMinifiedSmoke` exit 0. |
| Configured observability | Done for the PLAN gate | T-009 no-op isolation verified, W-017 manual traces and W-018 consent implemented. Synthetic Firebase configuration passed build checks. Live verification is open (B-4, Q-005), which PLAN allows for P0. |
| README | Open | Setup, commands and scope documented. Fresh-clone build is pending lead validation, and reviewer media from the running app is pending. |
| CI | Open | T-011 workflow integrated and local equivalent passed. Hosted CI not executed (B-6). |
