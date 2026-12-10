# Implementation status

Weather milestone, 2026-12-10. This snapshot follows the task rows, decisions and blockers in
[PROGRESS](PROGRESS.md). [PLAN](PLAN.md) defines the tier gates. The P0 gate remains open for lead review.

| SPEC area | Status | Evidence |
|---|---|---|
| §1, §5 Weather assignment | Done | W-001–W-014 deliver city search, optional current location, current/hourly/daily forecasts, saved and recent places, offline cache and reconnect behavior. W-023 records the integrated defect and polish batch. [Task evidence](PROGRESS.md#task-status) |
| §2 Research, visual design and accessibility | Partial | D-001–D-003 and W-021 document research and the original visual system. W-009 records the API 37 visual review, and W-016 records deterministic screenshot checks. V-001–V-005 ship the owner-supplied mascot, refreshed launcher and splash, native Compose sky scenes, and launch intro. API 37 evidence covers light and dark cold start, skip and first-run welcome. W-019 completed static and automated checks with limits. [Design research](DESIGN_RESEARCH.md), [accessibility evidence and pending checks](ACCESSIBILITY.md) |
| §3–4 Android foundation and quality | Done | Kotlin, Compose, Hilt and separated domain/data/UI modules. T-002–T-008, T-010, T-012 and T-014 record toolchain and quality work. W-023 records the latest post-integration gate exit 0. [Architecture](ARCHITECTURE.md), [testing](TESTING.md) |
| §6 Journey Planner and Smart Departure | Open | J-001–J-004 are integrated. J-005 Directions and the no-token fallback are integrated. J-006 route forecast batching and offline sampling are integrated, including a cancellation-safe rate-limit hold. J-007 planning and offline reevaluation are integrated after independent review and full Gradle validation. J-008 localized route inputs, J-009 accessible timeline and J-011 offline departure slots are integrated. J-010 no-token route schematic, J-012 departure controls, J-013 smart departure and J-014 map-ready timing, CUJ and screenshots are integrated after independent review and repair; host gate and hosted CI pass, device CUJ and connected tests are not run. Journey is on by default (`JOURNEY_ENABLED`, owner 2026-12-10). Mapbox access is pending (B-3). [Plan](PLAN.md), [scope decision](PROGRESS.md#decisions-log) |
| §7 Live Trip Guard and deterministic replay | Deferred | G-001–G-007 are optional backlog by owner decision. The planned Journey checkpoint is J-014. [Scope decision](PROGRESS.md#decisions-log) |
| §8 Optional integrations | Deferred | X-001–X-006 are locked by the tier gate. The completed P0 motion uses native Compose (D-004, W-021). [Plan](PLAN.md), [task evidence](PROGRESS.md#task-status) |
| §9 Privacy and observability | Partial | W-013/W-018 record location handling, cache controls and consent. T-009 and W-017 record no-op verification and configured-build checks with synthetic Firebase config. Live Firebase delivery remains open (B-4, Q-005). [Observability](OBSERVABILITY.md) |
| §10 Verification, performance and CI | Partial | W-015 CUJs passed on API 37. The W-022 candidate passed a new API 37 connected run with app 13/13 and Weather feature 31/31. A fresh API 37 run on `754f6ad` passed app 13/13 and Weather feature 31/31. API 33 and the human device pass remain open (B-7, B-11). T-011 added CI and passed the local equivalent. Hosted Quality gate run 48457569279 passed on `bc3cca6` with 96 Linux screenshot goldens (B-6). Q-001/Q-002 have recovered API 37 startup and frame timing evidence, and the rebuilt release APK packages the Baseline Profile. Final-candidate measurements remain open. [Testing matrix](TESTING.md), [CI workflow](../.github/workflows/ci.yml) |
| §11 Git and quality discipline | Partial | PROGRESS records local integration commits, review rounds and validation by task. The owner-approved GitHub remote and hosted CI evidence are recorded under B-6. [Task evidence](PROGRESS.md#task-status) |
| §12–13 Milestone and reviewer handoff | Open | README, testing and status documents are present. W-020 records a fresh-clone local pass. The README has app captures and the reviewer walkthrough is in [DEMO](DEMO.md). [README](../README.md), [W-020 acceptance](tasks/W-020-p0-gate-docs.md) |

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
| Original design | Done with limits | D-003, W-009 and W-021 provide the visual system and motion. V-001–V-005 integrate the official mascot and launch treatment, with API 37 splash and intro evidence. Expanded device and manual accessibility checks remain open. |
| English and Croatian | Integrated with manual release checks open | W-022 `f5256f4` implements device default, English fallback and native per-app selection. API 37 selector and activity recreation passed. Native Android Settings applied Croatian (Croatia) on API 37 and the app picked up the override on relaunch. Other device-language and reboot cases remain open. |
| Accessibility | Open | W-019 recorded ATF and focus/semantics checks. Human TalkBack, Switch Access, Voice Access, Accessibility Scanner and physical keyboard checks remain pending, as does the API 33 device matrix. |
| Tests | Open | W-015 app 12/12 and feature 29/29 on API 37. W-019 app 11/13 and feature 29/29, with the held UiAutomation session blocking the location denial test. W-022 takeover validation passed app 13/13 and Weather feature 31/31 on API 37. API 33 remains open. |
| Automated quality gates | Done | W-023 post-integration `qualityCheck assembleDebug assembleRelease assembleMinifiedSmoke` exit 0. |
| Configured observability | Done for the PLAN gate | T-009 no-op isolation verified, W-017 manual traces and W-018 consent implemented. Synthetic Firebase configuration passed build checks. Live verification is open (B-4, Q-005), which PLAN allows for P0. |
| README | Open | Setup, commands and scope documented. W-020 records a fresh-clone build pass. The README has app captures and the reviewer walkthrough is in [DEMO](DEMO.md). |
| CI | Done | T-011 workflow integrated. Hosted Quality gate run 48457569279 passed on `bc3cca6`, including Linux screenshot verification. |
