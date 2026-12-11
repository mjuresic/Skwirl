# Skwirl implementation plan

Roadmap derived from `SPEC.md` (2026-12-07). SPEC wins on conflict. Status lives in `docs/PROGRESS.md`; task specs in
`docs/tasks/`. Workflow: `AGENTS.md` and ADR-0003.

## Tier gates (SPEC §1.1, §12)

| Gate | Opens when | Blocks |
|---|---|---|
| **P0 gate** (assignment) | All P0 rows done with evidence: city search, GPS option, current/hourly/daily, cache, loading/error/empty, English and Croatian, original design with owner-supplied illustrations, accessibility, tests, quality gates, observability (no-op verified; live pending allowed), README, CI. Closed by **W-020**. | Every `J-`, `G-` task |
| **Gate exception** (owner 2026-12-09, revised authorization) | J-series may start before the P0 gate closes; remaining P0 device validation, CI execution and owner approvals no longer block Journey. P0 stays the mandatory baseline and is not marked complete until its items close. Journey stays behind `JOURNEY_ENABLED` (off) until complete. | — |
| **Journey checkpoint** (owner 2026-12-09) | Mapbox planning (or documented fallback), timed checkpoints, hazard engine, departure slider, Smart Departure, accessible adaptive journey UI. Closed by **J-014**. Unfinished Journey stays behind `JOURNEY_ENABLED` (off) in the submission build. | Q-005 journey part |
| ~~P1 gate~~ (signature, **deferred**) | Full P1 incl. Trip Guard + replay; closed by G-007. Trip Guard (G-001…G-007) is in the deferred optional backlog (owner 2026-12-09) → the full P1 gate is **not** claimed. | Every `X-` task (also deferred) |
| Quality (cross-tier) | `Q-` tasks run after the highest shipped gate; Q-001/Q-002 weather benchmarks run **before** Journey work (owner 2026-12-09); deferred G-tasks never block Q-tasks. Testing, accessibility, docs and Git hygiene apply to **every** task, not only Q. | Handoff |

Stop adding features when core quality is at risk (SPEC §12). P2: choose a small coherent subset, Live Updates + AppFunctions
first. P3 only after P2.

## Execution model (M00-B)

Tasks are executed by the multi-provider squad described in `docs/AGENT_WORKFLOW.md` (ADR-0007): one lead, ≤2 writers in
separate worktrees, read-only cross-provider review, human approval for merge/push. Workflow per task type:
`.agents/workflows/README.md`. **Squad mode is not used on application code until S-001…S-008 pass**; until then T-001 and
docs-only design tasks may run in solo mode.

## Milestones and dependency graph

```text
M00-B Squad        ADR-0007 approval → S-001 → S-002, S-003, S-004 ; T-001 + S-004 → S-006 → S-005, S-007 ; S-005 → S-008
                   (S-009 deferred until ≥5 squad tasks)   ══ SQUAD GATE: S-001…S-008 ══ before T-002
M0 Foundation      T-002 → T-012 (wrapper; any time before T-011)
                   T-001 → T-002 → T-003 → T-004 ─┐
                                    └→ T-005 ─────┴→ T-006 → T-007 → T-008 → T-009 ─┐
                                                                       └→ T-010 ────┴→ T-011
   Design (parallel, no code deps)  D-001, D-002 → D-003 ;  D-006
M1 Weather (P0)    T-007 → W-001 → W-002 → W-003
                                    W-002 → W-004 → W-005
                   D-003 + T-007 → W-006 → W-007 (needs T-008)
                   W-005 + W-007 → W-008 → W-009
                   W-003 + W-007 → W-010 → W-011 → W-012 → W-013
                   W-009 + W-012 → W-014 ;  W-013 + W-014 → W-015
                   W-009 + W-011 → W-016, W-017 (needs T-009) ;  W-012 + T-009 → W-018
                   D-003 → D-005 (+ native splash, adaptive/monochrome icon) ;  W-014 + W-016 + W-018 → W-019
                   W-015 → Q-001 → Q-002 (weather startup/TTID/TTFD/frames, before Journey)
                   W-015..W-019 + W-022 + W-023 + T-011 + D-005 → W-020  ══ P0 GATE ══
M2 Journey engine  J-001 → J-002 ;  W-001 → J-003 ;  J-002 + J-003 → J-004
                   J-001 → J-005 ;  W-002 + J-002 → J-006 ;  J-004 + J-005 + J-006 → J-007
                   J-007 → J-008 → J-009 → J-010
M3 Departure       J-007 → J-011 → J-012 → J-013 → J-014 (needs J-010, W-016)  ══ JOURNEY CHECKPOINT ══
M4 Trip guard      DEFERRED (owner 2026-12-09): J-004 + J-011 → G-001 → … → G-007 (P1 gate) — not scheduled
M5 Optional        X-001 Live Updates, X-002 AppFunctions (preferred) ; X-003 TTS ; D-004 → X-004 ; X-005 ; X-006 P3
M6 Release         Q-001 → Q-002 ; Q-003 ; Q-004 ; Q-005 ; Q-002 + Q-003 + Q-004 → Q-006
```

Q-001/Q-002 start after W-015 (weather CUJs) and are extended with Journey journeys after J-012/J-014.

## Task index

| ID | Title | Tier | Depends on |
|---|---|---|---|
| S-001 | Install Codex + agy, verify subscription auth | squad | ADR-0007 approval |
| S-002 | Selective Android skills + Android CLI update | squad | S-001 |
| S-003 | MCP availability (Mobbin per provider, Lottie) | squad | S-001 |
| S-004 | Read-only cross-provider smoke task | squad | S-001 |
| S-005 | Structured handoff between providers | squad | S-004, S-006 |
| S-006 | Worktree isolation fixture | squad | S-004, T-001 |
| S-007 | Review + human approval gates | squad | S-006 |
| S-008 | Failure / usage-limit recovery drill | squad | S-005 |
| S-009 | Optional orchestrator re-evaluation | squad | ≥5 squad tasks |
| T-001 | Git repository and honest baseline history | P0 | — |
| T-002 | Toolchain/dependency upgrade, finalise ADR-0001 | P0 | T-001, squad gate |
| T-003 | Spotless, ktlint, .editorconfig | P0 | T-002 |
| T-004 | Android Lint gate | P0 | T-003 |
| T-005 | Detekt compatibility spike | P0 | T-003 |
| T-006 | Test infra, Kover, `qualityCheck` | P0 | T-004, T-005 |
| T-007 | Module skeleton + convention plugins | P0 | T-006 |
| T-008 | Hilt, clock/dispatchers, StrictMode, LeakCanary | P0 | T-007 |
| T-009 | Firebase with no-op default build | P0 | T-008 |
| T-010 | R8 release + review variant | P0 | T-008 |
| T-011 | CI + Renovate | P0 | T-006, T-009, T-010 |
| T-012 | Gradle wrapper → latest stable | P0 | T-002 |
| T-013 | Detekt 2.x migration (backlog, when stable) | P2 | T-005 |
| T-014 | Incremental KSP snapshot flake in :app | P0 | T-008 |
| D-001 | RainViewer research | P0 | — |
| D-002 | Mobbin MCP research | P0 | — |
| D-003 | Screen inventory, wireframes, tokens | P0 | D-001, D-002 |
| D-005 | Mascot (provisional if no owner art) + adaptive launcher icon + native splash | P0 | D-003 |
| D-006 | Accessibility requirements baseline | P0 | — |
| W-001 | Weather domain model, WMO, time ADR | P0 | T-007 |
| W-002 | Open-Meteo forecast client | P0 | W-001 |
| W-003 | Open-Meteo geocoding client | P0 | W-002 |
| W-004 | Room forecast cache | P0 | W-002 |
| W-005 | Offline-first WeatherRepository | P0 | W-004 |
| W-006 | Design system foundation | P0 | D-003, T-007 |
| W-021 | Design system v2 refinement (visual direction v2) | P0 | W-006 |
| W-023 | P0 defect and polish batch (recorded follow-ups) | P0 | W-017, W-018 |
| W-024 | Mascot moments (welcome + empty states) | P0 | D-005, W-021 |
| W-025 | "Use my location" fails on the first tries with approximate permission (field report) | P0 | W-013 |
| W-026 | "Use my location" never answers where Wi-Fi and cell positioning are off (emulator) | P0 | W-025 |
| V-001 | Official mascot, launcher/splash, weather-aware mascot + sky scenes | P0 | D-005, W-021, W-024, W-022 |
| V-004 | Vivid persimmon palette (owner 2026-12-10) | P0 | V-001, W-021 |
| V-002 | Splash scene + wordmark + welcome meadow | P0 | V-001, V-004 |
| V-003 | Mascot chatter easter egg | P1 | V-001 |
| V-005 | Launch intro: paw-print SKWIRL wordmark (owner 2026-12-10) | P0 | V-002 |
| V-006 | Journey shares the Weather look (owner 2026-12-10) | P0 | J-014, V-004 |
| V-007 | Route hero: real map (MapLibre) + clear summary | P0 | J-015, V-006 |
| V-008 | Journey details: strip, condensed Smart Departure | P0 | V-007 |
| V-009 | Journey map labels (stops, temperatures) and departure day | P0 | V-008 |
| V-010 | Saved journeys | P0 | V-008 |
| V-011 | Road and nearest town per checkpoint | P1 | V-009 |
| V-012 | Road status next to the weather | P1 | V-011 |
| V-013 | Settings: only Language and About, Data sources page, reachable from Journey | P1 | V-012 |
| V-014 | Journey risk labels: icon + text, nicer than coloured words | P1 | V-013 |
| V-015 | Crashlytics ready to switch on (Firebase config supplied by the owner) | P1 | V-013 |
| W-022 | Localization: English + Croatian (per-app language) | **P0** (owner 2026-12-09) | W-018 |
| W-007 | Navigation 3 adaptive shell | P0 | W-006, T-008 |
| W-008 | Dashboard state holder | P0 | W-005, W-007 |
| W-009 | Dashboard UI | P0 | W-008, W-006 |
| W-010 | Search state holder | P0 | W-003, W-007 |
| W-011 | Search UI | P0 | W-010, W-006 |
| W-012 | Saved places, recents, last place | P0 | W-011, W-009 |
| W-013 | Current location option | P0 | W-012, T-008 |
| W-014 | Offline/stale UX | P0 | W-009, W-012 |
| W-015 | P0 CUJ tests | P0 | W-013, W-014 |
| W-016 | Screenshot tests (Roborazzi) | P0 | W-009, W-011 |
| W-017 | Weather Perf traces + privacy audit | P0 | T-009, W-009, W-011 |
| W-018 | Settings, privacy, attribution | P0 | W-012, T-009 |
| W-019 | P0 manual accessibility audit | P0 | W-014, W-016, W-018 |
| W-020 | **P0 gate**: README, TESTING, IMPLEMENTATION_STATUS | P0 | W-015–W-019, T-011 |
| J-001 | Route geometry index | P1 | P0 gate |
| J-002 | Checkpoints + ETA | P1 | J-001 |
| J-003 | RiskProfile v1 + HazardEvaluator | P1 | W-001 |
| J-004 | Hazard zones | P1 | J-002, J-003 |
| J-005 | Mapbox Directions client | P1 | J-001 |
| J-006 | Multi-point forecast + sampling | P1 | W-002, J-002 |
| J-007 | RouteRepository orchestration | P1 | J-004, J-005, J-006 |
| J-008 | Journey input UI | P1 | J-007, W-011 |
| J-009 | Accessible checkpoint timeline | P1 | J-008 |
| J-010 | Mapbox map + fallback | P1 | J-009 |
| J-011 | 49-slot evaluation engine | P1 | J-007 |
| J-012 | Departure slider + accessible controls | P1 | J-011, J-009 |
| J-013 | Smart Departure | P1 | J-011, J-012 |
| J-014 | Journey CUJ, screenshots, traces | P1 | J-013, J-010, W-016 |
| J-015 | Keyless routing (OSRM) for any two places (owner 2026-12-10) | P0 | J-007 |
| G-001 | TripMonitorEngine (deferred) | optional | J-004, J-011 |
| G-002 | Trip session persistence (deferred) | optional | G-001, W-004 |
| G-003 | Trip notifications (deferred) | optional | G-001 |
| G-004 | TripGuardService (deferred) | optional | G-002, G-003, W-013 |
| G-005 | Deterministic replay (deferred) | optional | G-004 |
| G-006 | Trip Guard UI (deferred) | optional | G-004, J-009 |
| G-007 | Trip CUJ + P1 gate (deferred) | optional | G-005, G-006, J-014 |
| D-004 | Lottie MCP / motion evaluation | P2 | D-003, W-006 |
| X-001 | Live Updates (preferred) | P2 | G-007 |
| X-002 | AppFunctions (preferred) | P2 | G-007 |
| X-003 | TTS / voice | P2 | G-007 |
| X-004 | AGSL/Lottie motion | P2 | D-004, W-020 |
| X-005 | Official warnings feasibility | P2 | G-007 |
| X-006 | P3 stretch backlog | P3 | X-001, X-002 |
| Q-001 | Benchmark module + Baseline/Startup Profiles | cross (before J) | W-015 |
| Q-002 | Macrobenchmarks + PERFORMANCE.md | cross | Q-001 |
| Q-003 | Final accessibility audit | cross | W-019 (+ J-014 when shipped) |
| Q-004 | Release validation, licences, secrets | cross | T-010, P0 gate (+ Journey checkpoint if reached) |
| Q-005 | Firebase live verification | cross | W-017 (+ J-014) |
| Q-006 | Final docs, demo, handoff | cross | Q-002, Q-003, Q-004 |

## SPEC traceability

| SPEC | Covered by |
|---|---|
| §0 operating contract | AGENTS.md, ADR-0003, every task |
| §1/§1.1 scope gates | this file (gates), W-020, G-007 |
| §2.1 RainViewer | D-001 · §2.2 Mobbin: D-002 · §2.3 Lottie: D-004, X-004 · §2.4 design: D-003, D-005, W-006 |
| §2.5 accessibility | D-006, every UI task, W-019, Q-003 |
| §3 / §3.1 toolchain | T-002–T-011, DEPENDENCY_AUDIT.md, ADR-0001/0005 |
| §4 / §4.1 architecture & gates | ADR-0002, T-003–T-008, T-010, T-011 |
| §5 weather | W-001–W-014 |
| §6 journey | J-001–J-014 |
| §7 / §7.1 trip guard & replay | G-001–G-007 (deferred, owner 2026-12-09) |
| §8 integrations | X-001–X-006 |
| §9 / §9.1 security, Firebase | T-009, T-010, W-017, W-018, Q-004, Q-005 |
| §10 acceptance W1–A1, CUJs | W-010 (W1), W-008/W-009 (W2), W-014/W-015 (W3), J-001/J-002 (J1), J-011/J-012 (J2), J-003/J-004/J-013 (J3), J-010/J-014 (J4), G-001 (T1), G-004/G-007 (T2), W-019/Q-003 (U1), Q-001/Q-002 (P1), X-002 (A1) |
| §11 Git | AGENTS.md, T-001, every task commit boundary, Q-006 |
| §12 milestones / DoD | this file, W-020, G-007, Q-006 |
| §13 deliverables | W-020, Q-006 (README, ARCHITECTURE, DESIGN_RESEARCH, ASSET_LICENSES, TESTING, ACCESSIBILITY, PERFORMANCE, IMPLEMENTATION_STATUS) |

## Known risks

- **Detekt 2.x**: no stable release supports AGP 9 built-in Kotlin yet; Detekt 1.23.8 runs without type resolution
  (ADR-0005, T-013).
- **Kotlin newer than the AGP-bundled version** can break KSP, Hilt or Room; mitigated by the KSP workaround (T-014) and
  the `kotlin-metadata-jvm` constraint (ADR-0002).
- **Mapbox** needs an owner token; without one, routing falls back to keyless OSRM and the offline demo (ADR-0014).
- **Firebase** needs the owner's project; without it, a no-op path ships. Crashlytics delivery is verified; Performance
  traces and mapping upload are pending (Q-005).
- **Devices**: only an API 37 emulator image; API 33 testing needs a new system image, and representative benchmarks
  need a physical device.
- **Provider availability**: any one AI provider can hit a usage limit mid-task. Every run checkpoints so another
  provider can resume it (S-005, S-008, skill `skwirl-handoff`).
