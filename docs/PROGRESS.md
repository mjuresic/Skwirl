# Progress

Single source of truth for status. Update in the same commit as each task. Statuses: `todo`, `in-progress (agent, date)`,
`done (date)`, `blocked (reason)`, `deferred (reason)`. Record **actual** validation results only.

## Current state — 2026-12-07 (end of CLI-lead session)

- Phase: M00-B complete (squad validated); M0 foundation in progress: **T-001…T-008, T-012, D-001…D-003, D-006, W-001…W-004, W-006, W-007 done**. No app features yet.
- Git: local `main` (latest integration: T-005 + D-001 fast-forwarded, 8ded4a7; PROGRESS commit on top), working tree clean, no other branches or worktrees, **no remote, nothing pushed**.
- Gates: Squad gate closed · P0 open · P1 locked · P2/P3 locked.
- Orchestrator: **T3 Code is the preferred orchestrator** (owner decision 2026-12-07, ADR-0007 addendum 2); CLI workflow is
  fallback only. T-004 completed as the first native T3 pilot (success).

## Next eligible tasks (dependencies done)

Now: W-009…W-014, W-016, W-018 done (main 574b453). In progress: W-017 (codex, resumed), D-005 (codex astra, resumed); W-015 + T-011 done (main 561ac2f). Remaining P0 per `docs/PLAN.md`: W-015 (CUJ tests; UI Automator would be a new dependency → owner approval), W-017, W-019, W-020, T-011; W-022 EN+HR is P2. Codex weekly quota reset (owner, 2026-12-09). Routing-v2 adopted (config.yaml `tiers`, `quota`, `routing.log`).

## Environment facts (verified 2026-12-07)

- AGP 9.5.3, **Gradle 9.9.3**, **Kotlin 2.5.0** (KGP aligned via root compose plugin), compileSdk 37.1 / target 37 / minSdk 33,
  JDK 17 toolchain, JDK 25 Gradle daemon, configuration cache on. Spotless 8.12.0 + ktlint 1.8.0 + compose-rules 0.6.10.
- Validation on `main` after T-003 merge: `./gradlew spotlessCheck clean :app:assembleDebug :app:assembleRelease
  :app:testDebugUnitTest :app:lintDebug` → **BUILD SUCCESSFUL (106 tasks)**; no secrets tracked.
- CLIs: Claude Code 2.1.332 (claude.ai login), Codex 0.174.0 (ChatGPT login, `forced_login_method`), agy 1.5.25 (Google OAuth,
  allow rules: `git status`, `git diff`, `./gradlew …`), Android CLI 1.1.17123800, T3 Code (Beta) 0.1.13 (`t3` CLI).
- MCP: Mobbin (claude.ai connector `mcp__claude_ai_Mobbin__*`, Claude only, verified again in T3). Lottie: official LottieFiles MCP exists, not added (D-004).
- Emulator AVD `Pixel_7_Pro` (API 37 only). No API 33 image, no physical device. `adb` at `$ANDROID_HOME/platform-tools/adb`.
- Quota: `agy usage --json` headless; Claude/Codex interactive or T3 Usage view.

## Provider assignments and results (squad runs)

| Task | Writer | Reviewer | Verdict | Notes |
|---|---|---|---|---|
| T-002 | claude (claude-opus-5-5, headless) | codex (gpt-6.2-astra, high) | approve, 2 doc nits fixed | writer's piped curl denied → lead re-verified versions |
| T-012 | antigravity (gemini-4-neon-high) | codex (gpt-6.1-sol, medium) | approve, 1 nit fixed | first agy writer task |
| T-013 | todo (backlog, when Detekt 2.x stable) | |
| T-014 | done (2026-12-08) | T3: writer claude-sonnet-5-5 high (worktree): reproduced deterministically — KSP 2.3.15 leaves an empty `build/generated/ksp/<variant>/classes` dir (on KSP's own classpath under AGP built-in Kotlin) → next incremental run "Number of loaded files in snapshots differs" (google/ksp#3334, open); control KSP 2.3.14 passes. Fix: `deleteEmptyKspClassOutput()` in build-logic via `skwirl.hilt` (deletes only if empty); incremental KSP kept; ADR-0002 records removal condition. Review codex gpt-6.2-astra → approve (1 minor evidence request) → lead: gate → change :core:domain class → gate → change → gate → remove, no clean: all exit 0, 0 snapshot errors, 0 empty dirs. Fast-forwarded 0e0857c. |
| T-004 | antigravity (gemini-4-neon high) via T3 `delegate_task` worktree | codex (gpt-6.2-astra, medium) via T3 `delegate_task` | approve, 0 findings | first native T3 pilot |
| T-003 | antigravity (gemini-4-neon-medium) | claude (claude-opus-5-5, read-only) | approve, 2 minor + 3 nits fixed | lead split tooling/style commits |

Capabilities learned: Codex can't run Gradle in `workspace-write` (no network, no `~/.gradle`) → use it as reviewer or for
code-only edits; agy and Claude can build; workers never commit; agy reviewers need inlined context; agy JSON follows
progress text.

## Blockers / owner input needed

| ID | Blocker | Affects | Fallback |
|---|---|---|---|
| B-1 | ~~Git author identity / SPEC.md~~ resolved: owner's global git identity; SPEC.md committed | T-001 | — |
| B-2 | Approved mascot artwork not in repo | D-005 | original placeholder vector, blocker stays open |
| B-3 | Mapbox public token / downloads token | J-005, J-010 | routing-unavailable state + timeline/schematic fallback |
| B-4 | Firebase project + `google-services.json` | T-009 configured path, Q-005 | verified no-op build; live verification pending |
| B-5 | ~~No Lottie MCP~~ resolved 2026-12-08: LottieFiles MCP (claude.ai connector) verified from a delegated Claude session; direct `lottiefiles`/`creator-mcp` servers still need interactive auth (not needed) | D-004 | — |
| B-6 | No Git remote / `gh` CLI | T-011 CI execution | local equivalent command; CI unverified |
| B-7 | No API 33 system image / physical device | W-015 min-API run, Q-002 | install image; benchmarks marked pending |
| B-8 | ~~agy writer permissions~~ resolved: owner added scoped allow rules; still no curl / out-of-cwd reads | — | inline data in briefs |
| B-9 | ~~Android CLI update~~ done (1.1.17123800); telemetry still on unless `--no-metrics` is passed | — | always pass `--no-metrics` |
| B-10 | Programmatic quota only for agy (`agy usage --json`); Claude/Codex interactive (or T3 Usage view) | provider selection | manual selection by owner |

## Task status

| ID | Status | Validation evidence / notes |
|---|---|---|
| S-001 | done (2026-12-07) | Claude 2.1.332: `claude auth status` → authMethod claude.ai, `-p` → ok. Codex 0.174.0 installed (brew cask): `codex login status` → Logged in using ChatGPT; `forced_login_method="chatgpt"` added to ~/.codex/config.toml (backup `config.toml.bak-skwirl-20261207`); read-only exec → ok. agy 1.5.25 installed (installer reviewed): flags verified via --help; owner signed in (oauth-personal; no modelProvider); headless `-p` → ok (12k tokens). No *_API_KEY env vars. |
| S-002 | done (2026-12-07) | Android CLI 1.0 → 1.1.17123800. Installed `android-cli`, `agp-9-upgrade` (project scope; copies in `.agents/skills` + `.claude/skills`), Apache licence added, Skwirl skills symlinked for Claude. Discovery: Claude ✓ 9/9, Codex ✓ 9/9, agy ✓ 9/9. |
| S-003 | done (2026-12-07) | Mobbin: one `search_screens` call from Claude returned 3 iOS screens (MCP works). Codex/agy: no Mobbin config (UI/UX stays on Claude). Lottie: official hosted LottieFiles MCP (`https://mcp.lottiefiles.com/mcp`, OAuth) + Creator MCP exist; not added — deferred to D-004 with owner sign-in. |
| S-004 | done (2026-12-07) — Claude, Codex, agy (gemini-4-carbon-low, 30k tokens, accurate) | Read-only brief (summarise PLAN tier gates) → schema-valid results from claude-sonnet-5-5 and gpt-6.1-sol, both accurate; no repo changes. First attempt failed on schema portability → fixed (commit 13b9e71, `templates/SCHEMAS.md`). Usage seen: Codex 40k input tokens (18k cached); Claude 28k cache-read. |
| S-005 | done for Claude→Codex (2026-12-07) | Claude did step 1, checkpointed, stopped (`partial`); lead committed; Codex resumed from checkpoint only, noticed git superseded the checkpoint, did step 2 only. History: one commit per step with correct `Implemented-by`. Fixture branch deleted. |
| S-006 | done (2026-12-07) | Parallel writers: Claude (S-006a) and Codex (S-006b) in separate worktrees; main HEAD unchanged; branches each contain only their file; worktrees removed, branches deleted. Finding: Codex `workspace-write` cannot write `.agents/**` nor the worktree index in `<main>/.git/worktrees/` → rule adopted for all providers: workers don't commit, lead commits with `Implemented-by:` trailer. |
| S-007 | done (2026-12-07) — Codex + agy reviewers | agy: plan mode auto-denied `command` and `write_file` probes (no files written); review with diff inlined → `request_changes`, 2 blockers (Sum.kt:4, :6); file-based brief failed (read_file outside cwd auto-denied, exit 0, empty output) → inline pattern adopted. Codex: Seeded off-by-one + false "tests pass" claim → Codex read-only review `request_changes` with 2 major findings (Sum.kt:4, :6). Write probes: Codex read-only → `operation not permitted`; Claude plan mode + read-only allowedTools → edit blocked (it wrote a plan note under `~/.claude/plans/`, outside repo). Approval request produced; branch not merged; deleted. Gate is procedural. |
| S-008 | done (2026-12-07) | Claude writer killed (SIGKILL, exit 137) right after its step-1 checkpoint — real crash, no result JSON. `usage_limited` result clearly **simulated** by lead. Codex recovered from checkpoint + files: steps 2–5, 0 duplicates. No real usage-limit error observed (quota not deliberately exhausted). |
| S-009 | deferred | until ≥5 squad tasks (3 so far); likely superseded by the T3 Code evaluation |
| T-001 | done (2026-12-07) | `git log`: template import → gitignore hardening → SPEC → planning docs. Secrets check: none tracked. `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL. `git diff --check` flags only pre-existing template whitespace (gradlew.bat CRLF, settings.gradle.kts, libs.versions.toml) and SPEC.md Markdown line breaks — left intact; template whitespace for T-003. |
| T-002 | done (2026-12-07) | Squad run: writer claude-opus-5-5 (headless worktree), reviewer codex gpt-6.2-astra high → approve (2 doc nits fixed). Kotlin 2.5.0 (KGP 2.2.10 -> 2.5.0 via root compose plugin), JVM 17 toolchain, Compose BOM 2026.12.00, compileSdk 37.1/target 37/min 33. Lead on main after merge c616bc5: `clean assembleDebug assembleRelease testDebugUnitTest lintDebug` → BUILD SUCCESSFUL. Live Maven metadata matches catalog. Side effect: SDK platform 37.1 auto-installed. |
| T-003 | done (2026-12-07) | Squad run: writer antigravity gemini-4-neon-medium, reviewer claude-opus-5-5 (read-only) → approve; review fixes committed (explicit `.agents/**` exclude, IDE trailing-comma hints, ADR/audit wording). Tooling commit builds alone (spotlessCheck fails there as intended); after style commit all green. Lead on main after merge e030216: `spotlessCheck clean assembleDebug assembleRelease testDebugUnitTest lintDebug` → BUILD SUCCESSFUL. Deviation: Spotless targets Kotlin + KTS only (no XML/Markdown) — recorded in ADR-0005. |
| T-004 | done (2026-12-07) | T3 pilot (orchestrator t3code). Writer antigravity gemini-4-neon high (`delegate_task` isolation=worktree, `~/.t3/worktrees/Skwirl/…`); worker discovered 9/9 skills incl. `android-cli`, `agp-9-upgrade`. Main HEAD unchanged (278a24d) and clean during worker + review. Lead in worktree: `spotlessCheck clean :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest` → exit 0, SARIF 0 results, no baseline; probe unused string → `Error … [UnusedResources]`, reverted. Review codex gpt-6.2-astra (shared checkout, read-only) → approve, 0 findings, reran lint itself. Owner approved merge; on main after merge f24f779 same command → exit 0. `config/lint/lint.xml`: 3 version-update checks informational with rationale. |
| T-005 | done (2026-12-07) | T3: writer claude-sonnet-5-5 (worktree) → **Detekt 1.23.8 adopted syntax-only** (`./gradlew detekt`), compose rules 0.4.28, `config/detekt/detekt.yml`, no baseline; type resolution unsupported (no detektMain; Kotlin 2.5 metadata errors), `jdkHome` unset to avoid JDK 25 version-parse crash; evidence in ADR-0005 (Accepted). Lead: removed worker probe file; planted empty generic catch → EmptyCatchBlock/TooGenericExceptionCaught fail. Review codex gpt-6.2-astra → request_changes (1 major: global MagicNumber property exemption) → lead scoped it to `Color.kt` file-level suppression; palette passes, unrelated magic number fails. Full gate on main after fast-forward 8df2ca7: `spotlessCheck clean detekt :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest` → exit 0. Known: Detekt plugin reintroduces Gradle 10/11 deprecation warnings → T-013. |
| T-006 | done (2026-12-07) | T3: writer claude-sonnet-5-5 (worktree): coroutines-test 1.11.0, Turbine 1.2.1, AndroidX Test core/runner 1.7.0, Kover 0.9.11 (XML+HTML, no exclusions), root `qualityCheck`; JVM smoke test (runTest virtual time + Turbine) and MainActivity launch test (worker ran it on API 37 emulator: 1/1 pass); README quality gates. Review codex gpt-6.2-astra → request_changes (1 major: release lint missing; 1 minor: README generated-code note) → fixed by lead. On main after fast-forward 33c67a4: `clean qualityCheck :app:assembleRelease` → exit 0. Notes: coroutines BOM moves shipped runtime 1.9.0→1.11.0; coverage 0/63 lines (no production code under test yet); Kover adds a Gradle 10 deprecation (`Task.getAnt()`) → T-013/Gradle 10 planning. |
| T-007 | done (2026-12-07) | T3: writer claude-opus-5-5 medium (worktree): `build-logic` (skwirl.android.application/library/compose, jvm.library, quality), modules `:core:domain` (JVM, stdlib only), `:core:data`, `:core:designsystem` (template theme moved), `:core:testing` (JVM), `:feature:weather`; root `qualityCheck` runs every module's lint (debug+release / JVM lint), detekt, tests + merged root Kover (`build/reports/kover/reportCoverage.xml`). Review codex gpt-6.2-astra high → approve, 1 minor (purity wording) fixed by lead. On main after fast-forward 5d95ca9: `clean qualityCheck assembleDebug` → exit 0. ADR-0002 Accepted (no Hilt plugin until T-008; :core:testing excluded from merged coverage). |
| T-008 | done (2026-12-07) | T3: writer claude-sonnet-5-5 high (worktree): `skwirl.hilt` (Hilt 2.61 + KSP 2.3.15) on :app and :core:data; `SkwirlApplication`, `@AndroidEntryPoint` MainActivity; UTC `Clock`, `@IoDispatcher`/`@DefaultDispatcher`/`@ApplicationScope` in `:core:data` DI; StrictMode (debug source set) + LeakCanary 2.14 (debugImplementation); Hilt test runner. Hilt 2.61 fails on Kotlin 2.5 metadata → `kotlin-metadata-jvm` 2.5.0 constraint on ksp classpaths only (remove when google/dagger#5415 ships). Release APK: 0 LeakCanary / StrictMode-setup classes (apkanalyzer/dex). Review codex gpt-6.2-astra → request_changes (evidence-only major + 1 minor test) → lead: policy-behaviour test; on API 37 emulator instrumented 8/8 pass; cold launch of debug 91b549a → MainActivity displayed (+2s), 0 StrictMode lines in app process. On main after fast-forward 26acc6b: `clean qualityCheck assembleDebug assembleRelease` → exit 0. Not run: release APK launch (unsigned), API 33. |
| T-009 | done (2026-12-08, on `overnight/integration`) | T3: writer antigravity gemini-4-neon high: Firebase Crashlytics/Perf (BoM 35.2.0, google-services 4.6.0, crashlytics-gradle 3.0.8, perf-plugin 2.0.2) applied only when `app/google-services.json` (or `-Pskwirl.googleServicesFile`) exists; otherwise no Firebase on app classpaths and a no-op `Diagnostics` (source-set-selected Hilt module); collection off by default; Perf HTTP instrumentation disabled; mapping upload only with `-Pskwirl.crashlyticsUpload=true`; sanitized non-fatals (no messages) + allow-listed traces/attributes; ADR-0006 Accepted; `docs/OBSERVABILITY.md`. Review codex: r1 (2 major, 1 minor) → repair; r2 approve + 2 minors fixed by lead. Gate on integration incl. release/review/minifiedSmoke exit 0; fail-closed classpath loop ok. Configured path verified only with a synthetic config (compile/R8/dry-run) — live project not verified (B-4, Q-005). |
| T-010 | done (2026-12-08, on `overnight/integration`) | T3: writer claude-sonnet-5-5 high (resumed after Claude limit): R8 + resource shrinking over the whole app (template packageScope removed; release 4.6 → 2.6 MB), unsigned release, debug-signed `review` build type, cleartext-forbidden network security config, never-shipped `minifiedSmoke` build type with self-instrumentation (Retrofit/serialization/Room/repository/dashboard VM through minified Hilt graph). Emulator API 37: review install + launch 0 FATAL; smoke PASS (+ live HTTPS); negative control (Retrofit rules removed) crashed. No custom keep rules needed. Review codex gpt-6.2-astra → approve, 0 findings. Gate after rebase: `qualityCheck assembleRelease assembleReview assembleMinifiedSmoke` exit 0. T-011 must assemble minifiedSmoke. |
| T-011 | done (2026-12-09) | T3: writer claude-sonnet-5-5 medium: `.github/workflows/ci.yml` (push/PR, contents: read, cancel-in-progress, actions pinned by verified SHA: checkout v7.0.1, setup-java v6.3.0, gradle/actions v6.4.1, upload-artifact v7.0.2; wrapper validation; Temurin 17+25; cache written on default branch only; fails if google-services.json present; gate `qualityCheck assembleDebug assembleRelease assembleMinifiedSmoke`; reports uploaded) + `renovate.json` (grouped, no automerge, 14-day age). CodeQL skipped (Kotlin 2.5.0 unsupported). Writer local gate exit 0 (637 tests). Review: agy failed (quota) → codex gpt-6.1-sol → approve, 0 findings. Fast-forwarded 561ac2f. **CI not executed: no remote** (B-6); actionlint/renovate validator not installed. Risk: Roborazzi goldens from macOS may differ on Linux. |
| T-012 | done (2026-12-07) | Squad run: writer antigravity gemini-4-neon-high (first agy writer task), reviewer codex gpt-6.1-sol → approve (1 doc nit fixed). Wrapper 9.6.0 → 9.9.3, generated by Gradle, dist SHA-256 pinned, jar SHA-256 = official 621008af…. Lead on main after merge c5a5708: `./gradlew --version` 9.9.3; `clean assembleDebug assembleRelease testDebugUnitTest lintDebug` → BUILD SUCCESSFUL; no deprecations; config cache reused. |
| D-001 | done (2026-12-07) | T3: writer claude-sonnet-5-5 (worktree, web fetch) → RainViewer section in `docs/DESIGN_RESEARCH.md`: 14 observations with URL/date/adopt-reject, API terms table (rate-limit statements conflict; nowcast discontinued; P3 radar = observed only), 5 dashboard takeaways; 14 pages fetched. Light review codex gpt-6.1-sol → approve, 0 findings (live spot-checks agree). Fast-forwarded 8ded4a7. |
| D-002 | done (2026-12-07) | T3: writer claude-sonnet-5-5 (worktree) made 15 real Mobbin calls (`mcp__claude_ai_Mobbin__search_screens` ×14, `search_flows` ×1; no writes to Mobbin); `docs/DESIGN_RESEARCH.md` 9 areas, 38 citations cross-checked against tool output; light review codex gpt-6.1-sol → approve, 0 findings. Fast-forwarded to ab2e504 with owner approval. Limits: iOS/web references only (Android via M3), no stale-cache/skeleton examples, Trip Guard not covered (→ D-003). |
| D-003 | done (2026-12-07) | T3: writer claude-sonnet-5-5 (worktree) → `docs/design/SCREENS.md` (all screens, states, compact/expanded wireframes, TalkBack order, accessible alternatives; Weather home most detailed), `TOKENS.md` (M3 roles light+dark, hazard LOW/CAUTION/HIGH/UNKNOWN icon+word+colour, range bars, type/spacing/shape/motion), `contrast.py`: 278 pairs, 0 failing (lead re-ran). Review codex gpt-6.1-sol → approve; formula + output verified; 1 minor (stale thresholds) fixed by lead. Owner accepted: dynamic colour off, search via place selector, stale 15 min current / 60 min forecast. Fast-forwarded 997984e. Not device-tested. |
| D-004 | partial (2026-12-08) — P0 slice done | T3 Motion designer claude-sonnet-5-5: LottieFiles MCP verified (`mcp__claude_ai_LottieFiles_MCP__{graphql_execute,operations_list,schema_details,schema_search}`, read-only calls only); `docs/design/MOTION.md` (Weather home motion, reduced-motion per item); 6 Lottie candidates (Lottie Simple License) in `docs/design/lottie/` as references; `docs/ASSET_LICENSES.md`. Light review codex gpt-6.1-sol → approve, 1 minor fixed. Lead decision: **P0 uses native Compose only, no lottie-compose**; sky window = W-009 P0 polish; remaining X-004 stays P2. Integrated under overnight authorization. |
| D-005 | in-progress (t3code, 2026-12-09) writer agy claude-opus-5-5 high | provisional original vector if no owner art (B-2 stays open); + native SplashScreen, adaptive/monochrome icon |
| D-006 | done (2026-12-07) | T3: writer antigravity gemini-4-neon medium (worktree) → `docs/ACCESSIBILITY.md` (targets, per-component Compose checklist, test methods, matrix, empty findings log, untested AT, CUJ 6 script; no tests claimed). Light review codex gpt-6.1-sol → approve, 2 minor + 1 nit fixed by lead (3571e2f). Fast-forwarded with owner approval; AGENTS.md now points to the checklist. |
| W-001 | done (2026-12-07) | T3: writer antigravity gemini-4-neon high (worktree): pure-Kotlin weather/place model (typed units, nulls for missing), all 29 Open-Meteo WMO codes + Unknown, Forecast (immutable, FreshnessPolicy 15m/60m half-open, interior-gap coverage, single clock read), next-24h/local-day helpers, WeatherError/DomainResult, WeatherRepository/PlaceSearchRepository contracts (emission contract in KDoc), fakes + MutableClock in :core:testing; ADR-0008 time handling. Review codex gpt-6.2-astra: round 1 request_changes (3 major, 4 minor) → writer repair; round 2 all fixed + 1 minor (WMO 97 intensity) fixed by lead. 41 tests (Zagreb DST 23h/25h, Lord Howe 30-min DST). On main after fast-forward 277b6c7: `clean qualityCheck assembleDebug` → exit 0; `:core:domain` runtime = stdlib + coroutines. |
| W-006 | done (2026-12-07) | T3: writer claude-sonnet-5-5 high (worktree): D-003 tokens as light/dark M3 schemes (dynamic colour off; token-for-token test), spacing/shape/motion via `SkwirlTheme`, reduced-motion helper, original weather/hazard icons (`docs/design/ICONS.md`), SectionHeader, StatTile, HazardBadge, StaleBanner/StatusBanner, ErrorRetry, TemperatureRangeBar, preview helpers. 33 Robolectric tests; worker ran 4 ATF accessibility-check tests on API 37 emulator (instrumented only — ATF inert under Robolectric). Review codex gpt-6.2-astra → request_changes (1 major: range bar with missing bound) → fixed by lead with regression test. On main after fast-forward ac24b7b: `clean qualityCheck assembleDebug` → exit 0. Not run: TalkBack/manual, API 33. Known: XML window theme still light (W-007). |
| W-002 | done (2026-12-07) | T3: writer claude-sonnet-5-5 high (worktree): Open-Meteo client in `:core:data` (Retrofit 3.0.0, OkHttp 5.5.1, kotlinx-serialization 1.13.0): unixtime → UTC Instants, daily dates via `utc_offset_seconds`, nulls kept, unknown WMO, mismatched arrays dropped per variable with typed warnings, ≥1 weather value required, typed errors incl. 429 Retry-After, ≤3 requests per fetch (OkHttp follow-ups disabled on derived client), cancellation propagated, debug-only redacted logging; Zagreb fixture + synthetic edge payloads; ADR-0009. Review codex gpt-6.2-astra: round 1 request_changes (2 major, 2 minor, ADR paid-key wording) → writer repair; round 2 approve + 1 minor KDoc fixed by lead. 45 tests; 2 live calls OK. Rebased onto T-008 (4 add-only conflicts resolved by lead). On main after fast-forward 5f86a9c: `clean qualityCheck assembleDebug assembleRelease` → exit 0. Not run: R8 smoke of the client (app doesn't call it yet). |
| W-007 | done (2026-12-08) | T3: writer claude-sonnet-5-5 high (worktree): Navigation 3 1.2.2 shell, typed `@Serializable` keys, saved back stack per top-level destination, NavigationSuiteScaffold (bar <600dp, rail ≥600dp; none when only Weather), edge-to-edge, predictive back, DayNight window theme, Weather placeholder, Journey behind `BuildConfig.JOURNEY_ENABLED` (off); ADR-0010. Worker emulator API 37: rotation, process death (debug + release), D-pad/keyboard, dark cold start without flash, 200% font. Review: Codex usage-limited → **antigravity gemini-4-neon** (implementer Claude) → approve, 3 minor + 2 nits; lead fixed (insets/scroll order, titles, ATF test API 34+ and warnings fail). Suggested `hasVisualOverflow` check failed only under Robolectric; lead verified on emulator at font scale 2.0 that both nav labels render fully → kept line-count check. Instrumented 6/6. On main after fast-forward cd79547: `clean qualityCheck assembleDebug assembleRelease` → exit 0. |
| W-003 | done (2026-12-08) | T3: writer claude-sonnet-5-5 medium (worktree; attempt 1 lost to a usage limit before edits): Open-Meteo geocoding `PlaceSearchRepository` (NFC-trimmed query, count 1..100, optional language, same-name disambiguation via admin2, invalid zone/coords skipped with typed warnings, all-unusable → Parse), shared `OpenMeteoCallExecutor` (forecast behaviour unchanged), `@OpenMeteoHttp` singleton OkHttp + `@HttpDebugLogging` (default off), query never logged. Review codex gpt-6.2-astra → request_changes: 1 major (public city coordinates in fixture → resolved by owner rule clarification), 1 minor (error envelope) fixed by lead. 93 :core:data tests after rebase onto W-004; on main after fast-forward 5b0465a gate green. |
| W-004 | done (2026-12-08) | T3: writer antigravity gemini-4-neon high (worktree): Room 2.8.5 normalised cache (places, snapshots, hourly, daily; cascading FKs), canonical PlaceKey, transactional replace, read-time coverage filtering via domain `currentHourForecast` with FRESH/STALE/EXPIRED_COVERAGE, LRU 20 places + 7-day max age (incl. replace target), hits re-labelled with the requested place, Hilt singleton DB, schema v1 exported, no destructive migration; ADR-0011. Review: round 1 Claude attempt hit usage limit; codex gpt-6.2-astra round 1 request_changes (2 major, 1 minor + lead API request) → writer repair; round 2 approve, 0 findings. 72 :core:data tests. On main after fast-forward fe88eb3 (+clean): `qualityCheck assembleDebug assembleRelease` → exit 0. |
| W-005 | done (2026-12-08, on `overnight/integration`) | T3: writer claude-sonnet-5-5 high: OfflineFirstWeatherRepository (cache single source of truth, first snapshot from initial read + refresh decision, one in-flight refresh per place on app scope with unique completion numbers, read-back-only refresh success, 429 hold honouring Retry-After (1 min default, 1 day cap), partial-forecast protection (6 h), storage errors → typed snapshots keeping content, cache cancellation/Error propagate), Hilt bindings. Review codex gpt-6.2-astra: round 1 (2 major, 1 minor) → repair; round 2 (2 major, 1 minor) → **round 3 by lead exception (owner away, narrow findings)** → approve, 0 findings. 135 :core:data tests. Owner confirmed defaults 1 min / 1 day / 6 h (2026-12-08). |
| W-008 | done (2026-12-08, on `overnight/integration`) | T3: writer claude-sonnet-5-5 high: WeatherDashboardViewModel + immutable WeatherUiState (no place/loading/error/content with staleness, banner priority, refreshing), presentation on feature-local `@PresentationDispatcher`, next 24h in place zone, 7 local days (DST, offset-qualified repeated hour), SavedStateHandle restore + Zagreb demo default, minute re-evaluation, selection-scoped messages. Review codex: round 1 (2 major, 3 minor) → repair → round 2 approve. 44 feature tests. Combined with W-005: `clean qualityCheck assembleDebug assembleRelease` exit 0 (Hilt graph validated end to end). |
| W-009 | done (2026-12-08) | T3: writer claude-opus-5-5 high: Weather home on the condition × day/night atmosphere (Fraunces hero numeral, acorn degree, provenance + Open-Meteo attribution), pinned app bar (transparent over hero, solid when scrolled, 2 dp refresh line without semantics), one sheet with hourly temperature curve + precipitation bars (list alternative, default at large font), 7-day range rows (tight/two-line), details tiles (no UV), banners by priority, loading/error/offline/empty states, pull-to-refresh, window-size-class adaptive layouts, reduced-motion aware motion, one-time load announcement. Reviews: codex code r1 (5 major, 2 minor) + antigravity emulator visual critique r1 (4 must) → repair; on-device ATF found 46 dp target → fixed; codex r2 approve; antigravity visual r2 approve ('meets premium bar for first P0 release'). API 37 emulator: app instrumented 6/6, DashboardAccessibilityChecksTest 8/8, live Open-Meteo data, 0 FATAL; 122 feature JVM tests. Fast-forwarded 97cc99d with owner approval; gate on main green. Follow-ups: 200 % 'View as chart' 12 dp indent; optional inline refresh spinner. Not run: TalkBack/Switch Access manual (W-019), API 33. |
| W-010 | done (2026-12-08) | T3: writer antigravity gemini-4-neon high: PlaceSearchViewModel — NFC-trimmed query in SavedStateHandle, min 2 code points, 300 ms debounce, unique request generations (no settled-phase reuse), immutable per-request previous rows, publication on Main (search on presentation dispatcher via flowOn), offline/error/empty/results states, retry gated on current generation, stable ids, explicit-only selection, replaceable RecentSearches. Review codex: 6 rounds (r1–r5 state-machine/race defects; owner-approved extra rounds; last two fixes by lead with mutation-checked race + reducer tests) → r6 approve, 0 findings. 32 search tests. Fast-forwarded 94382e4 with owner approval; gate on main green. |
| W-011 | done (2026-12-08) | T3: writer claude-opus-5-5 high: accessible city search screen (Navigation 3 key, shared-bounds bar transition, debounced results with stale-row guard, 'Updating results for …' at 0.8 dim ≥4.5:1, recents, offline/error/empty states), identity-based PlaceSelectionHandoff, focus return to the opener incl. after process recreation. Reviews: codex r1 (3 major + on-device contrast) → writer repair; codex r2: items 1,3,4 fixed, 2 partial (pick lost if the activity is recreated between pop and collection → carried into W-012 as a required test, owner decision); lead on-device found duplicate TalkBack labels on selector and rows → fixed 49e9fee, codex approve. API 37: search→select Split flow verified, Weather/Search ATF 17/17; 156 feature + 23 app JVM tests. Fast-forwarded 49e9fee with owner approval. Not run: antigravity visual critique (visuals unchanged since r1 PNGs), TalkBack manual (W-019). |
| W-012 | done (2026-12-08) | T3: writer codex gpt-6.2-astra high (data, Room v2 + tested migration, domain PlaceLibrary, persisted recents/last selection/pick hand-off, expanded list-detail host, PlaceRestorationTest; stopped twice by Codex usage limits, lead finished validation) + claude-opus-5-5 UI pass to SCREENS §3 (saved rows, options menu = custom actions, relative age, bookmark toggle, undo restoring position). Reviews antigravity gemini-4-neon high: r1 request_changes (5 major: per-row flow + touchPlace churn, unserialized writes, hidden read error, stale pane search, reduced motion) → claude repair (13/13 fixed, mutation-checked tests); r2 request_changes (1 major stale WhileSubscribed replay + 3 minor + nit) → lead fix 9ab3fd9 (mutation-checked) → approve. Gate `qualityCheck assembleDebug assembleMinifiedSmoke` exit 0 (one transient lint-analysis crash on a prior run); API 37 connected app 8/8, feature 17/17. Fast-forwarded 9ab3fd9 with owner approval. Not run: screenshots of the repaired sheet (emulator held by another agent-device session), expanded-width capture (no tablet AVD), TalkBack manual (W-019). Follow-ups: network monitor for the offline line; Undo survives rotation/close; width-change UI test. |
| W-013 | done (2026-12-08) | T3: writer claude-sonnet-5-5 (restarted after a Claude limit): optional 'Use my location' in search + welcome, platform LocationManager.getCurrentLocation (owner decision, no new deps) + async Geocoder name, 10 s timeout, fixes > 2 min rejected, 0.01° rounding in the adapter, never logged, kept out of recents/saved, late fix never beats a newer choice (CAS on selection mark), time zone from Open-Meteo timezone=auto for the rounded position with conservative offline fallback. Reviews antigravity: r0 approve + 6 minor (focus, double-read labels, resume binder calls, double-apply race, DE time-zone bug, weak test) → writer fixed with failing-first tests; r1 approve + 1 minor (call timeout) → lead fix 7453948. Gate exit 0; connected feature 23/23, app 8/8. Lead emulator walkthrough (API 37, public Zagreb centre via test provider): dialog only on tap, approximate grant, located → Zagreb + correct local time, timeout → Retry, deny → rationale → deny → Open settings, no prompt loop. Fast-forwarded 7453948 with owner approval. Not run: TalkBack manual (W-019), UI Automator CUJ 3 (W-015). |
| W-014 | done (2026-12-08) | T3: writer antigravity gemini-4-neon high: event-driven NetworkMonitor (default-network callback, INTERNET+VALIDATED, registered before sampling) driving dashboard, saved-places Offline line and search offline state; stale/offline banner with cache age; debounced reconnect auto-refresh (connectivity generations, serialized on main; pending reconnect kept across in-flight refresh); 429 deadlines owned by the repository (`refreshAutomatically`); once-only polite 'Forecast updated' (independent of an Undo snackbar); focus kept across refresh/banner dismissal; expired coverage stated; 'tomorrow' in hourly summary and spoken hours (midnight/DST). Reviews codex gpt-6.2-astra: r1 4 major + 1 minor → repair; r2 2 major → repair (failing-first tests); r3 1 race → lead fix a85a6d6 → approve (round 3+ by lead exception, narrow timing findings). Gate exit 0; connected feature 25/25, app 8/8; writer emulator airplane-mode/reconnect walkthrough with light/dark captures. Fast-forwarded a85a6d6 with owner approval. Not run: TalkBack manual (W-019). |
| W-015 | done (2026-12-09) | T3: writer codex gpt-6.2-sol high: 3 deterministic instrumented CUJs (`WeatherJourneysTest`: search→pick→current/hourly/daily; seeded cache + offline relaunch → cached forecast, offline banner with age, reconnect refresh; real system dialog denied twice → rationale → blocked → Open settings, no prompt loop, provider never called) on fixtures (in-process OkHttp interceptor, MutableClock, fake location), UI Automator 2.4.1 (owner-approved, androidTest only, AndroidX release notes). API 37 emulator: app 12/12, feature 29/29. Review agy claude-sonnet-5-5 → approve (stale-age check loose; Settings package hard-coded; `@Suppress(INVISIBLE_*)` reuse of internal Room providers → follow-up testFixtures). Fast-forwarded d288cea (overnight owner authorization); gate `qualityCheck assembleDebug assembleMinifiedSmoke` exit 0. Not run: API 33 (no image). |
| W-016 | done (2026-12-09) | T3: writer codex gpt-6.2-astra (stopped by the Codex weekly limit; lead finished recording/validation): Roborazzi 1.79.0 (owner-approved new dependency; latest stable ≥ 2 weeks, verified at source) via `skwirl.screenshot` convention, which adds `verifyRoborazziDebug` to each module's quality gate; 48 deterministic goldens (dashboard content/loading/error/offline/expired, search results/empty/offline, saved-places sheet, location states; light/dark, compact/expanded, 200% font) with bundled fonts, en-US, UTC, fixed clock, reduced motion. ADR-0004 Accepted. Reviews antigravity: r0 approve + 4 minor/2 nit (gate wiring, silent skip, incoherent expired sample, saved-row H/L wrap, dark sheet scrim, docs) → claude-sonnet-5-5 fixes 1065ec6 → approve, 0 findings. Determinism: verify ×2 + --rerun-tasks pass, byte-identical re-record, swapped golden fails the gate. Gate exit 0. Fast-forwarded 1065ec6 with owner approval. Note: goldens recorded on macOS arm64; Linux CI may need a small threshold. |
| W-017 | in-progress (t3code, 2026-12-09) | writer antigravity gemini-4-carbon high |
| W-018 | done (2026-12-09) | T3: writer claude-sonnet-5-5: Settings from a top-bar 'More options' menu — telemetry opt-in (off by default, backup-excluded SharedPreferences behind domain TelemetryConsent, applied at start and on change; 'Not available in this build' without Firebase), clear recent searches / clear cached forecasts (confirmed, saved places kept; dashboard drops retained state, in-flight refresh cannot write cleared data back, 429 holds survive), accurate provider disclosure, data sources, version, licences placeholder. 12 settings goldens; dashboard goldens re-recorded for the menu button. Review antigravity: approve + 1 minor + 2 nit (recorded as follow-ups). Gate exit 0 incl. verifyRoborazziDebug; writer: connected feature 29 + app 9, emulator walkthrough. Fast-forwarded 75da313 with owner approval. Not run: live Firebase collection (Q-005), TalkBack manual (W-019). |
| W-019 – W-020 | todo | W-019 audit: codex blocked (sandbox denies gradle + device CLI) → agy-hosted Claude after 07:02Z |
| W-023 | todo | P0 defect/polish batch from W-016/W-018 follow-ups |
| W-022 | todo (P2) | English + Croatian localization, planned 2026-12-08 |
| W-021 | done (2026-12-08, on `overnight/integration`) | T3: writer claude-opus-5-5 high (resumed after Claude limit): bundled subset Fraunces + Inter (OFL 1.1, google/fonts @1179807583d5, 386,772 B, reproducible script), v2 type roles + hero text styles, hero/sheet/tile/chart roles, 16 condition × day/night atmospheres, `AtmosphereBackground` (crossfade, one-off glow settle, reduced motion, pause off-screen), refined components, night icons, previews + opt-in Robolectric capture (71 PNGs/iteration, 4 iterations). Reviews: codex code r1 (3 major) + antigravity visual critique (4 must) → writer repair; codex r2 (1 major, glow-less arrival) → lead fix with mutation-checked test → codex r3 approve. Dark day glows changed to cool azure (contrast 6440/0 failing). Gate on integration: `qualityCheck assembleDebug assembleRelease assembleReview assembleMinifiedSmoke` exit 0. 65 designsystem tests. |
| J-001 – J-014 | locked (P0 gate; authorized to start after W-020, owner 2026-12-09) | |
| G-001 – G-007 | deferred (owner 2026-12-09: optional backlog, not scheduled) | |
| X-001 – X-006 | locked (P1 gate) | |
| Q-001 – Q-006 | todo (after gates) | |

Expand a range row into individual rows when its first task starts.

## Decisions log

- 2026-12-07 — Planning structure, PROGRESS vs IMPLEMENTATION_STATUS split (ADR-0003).
- 2026-12-07 — Screenshot tests via Roborazzi, Google plugin alpha-only (ADR-0004, proposed).
- 2026-12-07 — Squad: file-based protocol over official CLIs, no orchestration framework installed (ADR-0007, accepted).
  Rejected: zetbrush/multiagents (no licence, permission bypass); triforge/metaswarm (too heavy). Candidates for later: ryderderder/orchestrator, porch review.
- 2026-12-07 — Only the lead writes PROGRESS in squad mode (ADR-0003 amendment).
- 2026-12-07 — Owner approved ADR-0007, the M00-B install/validation plan, and T-001 first.
- 2026-12-07 — Spotless formats Kotlin + KTS only; XML left to Android Lint, Markdown/vendored files verbatim (T-003, ADR-0005).
- 2026-12-07 — Owner is migrating squad coordination to T3 Code; cli-lead released all tasks at the end of its session.
- 2026-12-07 — T3 Code (Beta) 0.1.13 = preferred orchestration candidate under owner evaluation; CLI workflow stays fallback; one orchestrator per task (ADR-0007 addendum, `docs/T3CODE_INTEGRATION.md`). Skwirl is not a T3 project yet (checked read-only).
- 2026-12-07 — agy `--output-format json` `.response` may contain progress text before the schema JSON; the lead parses the last JSON object (T-012).
- 2026-12-07 — Claude writer `--allowedTools` patterns don't match piped/compound Bash (`curl … | grep`); give writers pre-verified version data or allow the plain command (T-002 lesson).
- 2026-12-07 — Workers never stage/commit; the lead commits verified changes with an `Implemented-by:` trailer (S-006 finding).
- 2026-12-07 — Codex workers run with `--ignore-user-config` so the owner's desktop plugins (Slack, Calendar, browser, computer use) and memories never load in Skwirl runs; `forced_login_method` passed with `-c`.

- 2026-12-07 — T3 audit: delegate_task (Claude/Codex/Antigravity) verified; Mobbin verified; emulator boot + screenshot via T3
  device tools verified; Lottie unavailable. Owner confirmed subscription sign-in for all three providers, `DO_NOT_TRACK=1`,
  Auto-accept edits, local-branch worktrees. Codex T3 launch args (`--ignore-user-config`) broke Codex in T3 → withdrawn; do not reintroduce.
- 2026-12-07 — T3 Code adopted as preferred orchestrator; CLI workflow is fallback only; no T3 Workflow scripts yet (ADR-0007 addendum 2).

- 2026-12-07 — T3 `delegate_task` worktrees get a T3-generated semantic branch name (e.g. `squad/configure-android-lint-gate`),
  renamed after start; the lead resolves the branch via `git worktree list` and merges by commit SHA (T-004 lesson).
- 2026-12-07 — Each new Android module must apply the shared lint policy and be covered by `qualityCheck` (T-004 review note → T-006/T-007).

- 2026-12-07 — **T3 pilot successful** (T-004); T3 is the working orchestrator. Owner policy: ≤2 concurrent workers, efficient
  models for routine work, cross-provider review kept, no approval for routine selection/delegation/testing/branch commits,
  approval only for merge into main and push; linear integration for small tasks. Priority: first polished accessible weather screen.

- 2026-12-07 — Design decisions (D-003, owner-accepted): Skwirl brand palette (dynamic colour off); search reached via the
  place selector/saved places; stale banner 15 min current / 60 min forecast (adjustable), oldest displayed section drives it.

- 2026-12-07 — Hilt 2.61 + Kotlin 2.5: `kotlin-metadata-jvm` 2.5.0 constraint on KSP processor classpaths (ADR-0002); remove once
  Dagger supports Kotlin 2.5 metadata (google/dagger#5415). DI providers/qualifiers live in `:core:data` (`core.data.di`).
- 2026-12-07 — Debug builds have two launcher activities (LeakCanary): launch with `--activity .MainActivity`.

- 2026-12-07 — Owner accepts Open-Meteo's free non-commercial tier for the interview showcase (ADR-0009); any commercial use needs a
  new owner decision + ADR. UI must show "Weather data by Open-Meteo.com" (CC BY 4.0) wherever forecast data appears.
- 2026-12-08 — KSP incremental flake fixed (T-014). Existing checkouts/worktrees created before 0e0857c may fail once more:
  run `find . -path '*/build/generated/ksp/*/classes' -type d -empty -delete` (or `./gradlew clean`) once.

- 2026-12-09 — Scope (owner, overnight authorization): Trip Guard G-001…G-007 deferred to the optional backlog (no
  TripGuardService, trip persistence, background location, trip notifications, replay, P2/P3, TTS/A2UI/AppFunctions/Live
  Updates). New **Journey checkpoint** closed by J-014 (no G-007); the full P1 gate is not claimed. Q-001/Q-002 weather
  benchmarks move before Journey; essential Lottie + motion count as P0 visual quality; D-005 adds native SplashScreen
  (no splash Activity, no artificial delay). Order: P0 rest → D-005/splash → Q-001/Q-002 → W-020 → J-001…J-014 → Q.
  Unfinished Journey stays off (`JOURNEY_ENABLED`) in the submission build.
- 2026-12-09 — Routing-v2 (owner): four tiers (light/efficient/balanced/high) with effort separate from model id (verified in
  T3 catalog); lead default balanced; reviewer tier by risk, low-risk reviews may be batched; Antigravity first for routine
  features/data/QA; Astra/Opus reserved for algorithms, architecture, complex defects, key design, final verification;
  Fable/Claude for UI/UX + motion. Quota measured: Codex exhausted until 2026-12-10 14:02; Claude weekly 87% used (reset 12-10 05:59), agy Gemini weekly 40% (reset
  12-14, floor 20%). UI Automator approved for W-015 (owner). LottieFiles MCP verified from Claude; creator-mcp failed to load. Routing is procedural;
  tool-enforced: auth/env, sandbox/permission modes, worktree isolation, Gradle gates.
- 2026-12-07/08 — Provider limits: Codex usage limit and Claude 5-hour limit both hit ~22:40–00:30, reset 01:00. Reviews were
  re-routed to the remaining provider (W-007 → Antigravity); interrupted W-004 review and W-003 writer re-dispatched after reset.
  No paid fallback used. Only one worker uses the emulator at a time (W-007/W-004 overlap observed).

- 2026-12-08 — Owner: the "no coordinates in Git" rule means **user/device** coordinates and location traces; public city/place
  coordinates in fixtures and demo data are allowed (AGENTS.md wording clarified).

- 2026-12-08 01:40 — **Overnight autonomy (owner, until ~09:00 local, tonight only):** P0 only; lead may integrate P0 branches into
  local main without per-task approval when independent review passes, gates pass, no unresolved major/critical findings and
  post-integration validation passes. No push/PR/destructive ops/paid fallback/new subscriptions. Design quality bar raised:
  premium, non-generic dashboard with iterative emulator screenshot critique; LottieFiles MCP now connected (claude.ai connector).

- 2026-12-08 ~03:00 — **Integration branch:** the Claude Code auto-mode classifier denied fast-forwarding `main` and removing
  worktrees despite the overnight authorization, so the lead did not work around it: reviewed, gate-green P0 work is stacked on
  local branch **`overnight/integration`** (main untouched). Morning: owner reviews and runs
  `git switch main && git merge --ff-only overnight/integration`, then removes integrated worktrees (`git worktree list`).
- 2026-12-08 — **Visual direction v2** integrated (`docs/design/VISUAL_DIRECTION.md`): Fraunces + Inter, condition × day/night hero
  atmosphere (6440 contrast pairs, 0 failing), one content sheet, hourly temperature curve. Antigravity review round 1
  request_changes → lead fixes → round 2 approve. P0 motion: static atmosphere + crossfade + one-off glow settle
  (`motionSettle`); sky-window particles/clouds deferred to X-004 (P2). New task W-021 (design system v2 refinement).

- 2026-12-08 11:17 — **Overnight session stopped** (authorization window ended; Claude 5-hour limit until 11:00 hit twice).
  Integrated on `overnight/integration` (not main): visual direction v2, D-004 P0 motion slice, W-005, W-008, W-021, T-010,
  T-009. Parked: W-010 (owner review). Paused: W-009 (repair WIP). Main untouched; owner fast-forwards after review.

- 2026-12-08 — Owner fast-forwarded `main` to the overnight integration branch (6abc2f1) and confirmed W-005 policy defaults:
  1-minute automatic-refresh pause after a 429 without Retry-After, 1-day cap on rate-limit holds, 6-hour partial-forecast
  protection. W-010: owner approved one targeted fix + review.

- 2026-12-08 — Owner priorities for W-011…W-016: **blazingly fast** (no jank, no main-thread work, stable keys, minimal
  recomposition, baseline-profile-friendly), **beautiful transitions** (native Compose, reduced-motion aware) and **no data
  bugs on screen** (never stale/wrong place/time/units; races covered by tests). Order: W-011 → W-012 → W-013 → W-014 → W-016.
- 2026-12-08 — Localization planned as W-022 (P2, EN + HR). From now on every user-facing string lives in resources (plurals
  via `pluralStringResource`, no string concatenation, locale-aware number/date formatting) so W-022 is translation only.

- 2026-12-08 — Compound clickables with a custom spoken label use `clearAndSetSemantics` (after `clickable`) so TalkBack does
  not read the label and the merged visible text twice; tests assert no merged `Text` on those nodes.

- 2026-12-08 — W-012: saved places persist in Room (schema v2, auto-migration from v1, tested); user places are excluded from
  cloud backup and device transfer and never logged. Saved rows read the cache through a read-only observation that never
  changes LRU recency. The saved-places "Offline" line follows the dashboard's last refresh result (no connectivity monitor
  yet). Hidden-list state uses `WhileSubscribed(5 s, replayExpirationMillis = 0)` so nothing stale is replayed on reopen.

- 2026-12-08 — W-013 location uses the platform `LocationManager.getCurrentLocation` (owner decision), not Fused /
  play-services-location: no new dependency family, works without Google Play. Fused may be added later as another adapter
  behind the domain `LocationProvider`.

- 2026-12-08 — W-013 privacy: device fixes are rounded to 0.01° (~1.1 km) in the adapter, never logged, not added to recents
  or saved (only the last selection, pruned on the next choice unless saved); the rounded position is sent to Open-Meteo
  for the forecast and for its time zone (`timezone=auto`). Unnamed places are labelled "Current location (date, time)".
  W-018 privacy text must mention that the forecast cache keeps rounded coordinates until evicted.
- 2026-12-08 — (resolved in W-014) W-009 follow-up: the hourly precipitation summary ("… at 7:00 PM") must say "tomorrow" when the hour is on
  the next local day (seen on device at 22:08).

- 2026-12-09 — Follow-ups (from W-016): the "7 days" header is static even when an old cache has ≤ 6 days; the Wind card can show
  "Not available" with "Gusts —" underneath. Codex is out of quota until 2026-12-10 14:02; use Claude/Antigravity pairs meanwhile.

- 2026-12-09 — W-018 decisions: telemetry consent in SharedPreferences (no DataStore; no new deps); no switch in builds without
  Firebase; no in-app reduce-motion row (system setting honoured); providers and data sources inline on one settings page.
  SCREENS.md §4 still lists a Display/Reduce motion row and sub-pages — update it or open a task if the owner wants them.
- 2026-12-09 — Follow-ups (W-018): (1) review minor — a pre-clear refresh settling with 429 after "Clear cached forecasts" shows
  "No forecast is available" instead of the rate-limit message (`RefreshCoordinator.kt:176`, keep lastError with the hold);
  (2) nits — dashboard briefly resets to Loading(place = null) after returning from a cache clear; settings link-error snackbars
  queue instead of replacing; 4 dp gap above "Not available in this build."; (3) OkHttpClient built on the main thread when the
  dashboard VM is created (~0.5 s StrictMode on emulator debug) → perf task; (4) before Q-005 enables Crashlytics: sanitize
  fatal-crash messages (ForecastSnapshot require() includes place names); (5) dashboard attribution link uses
  LocalUriHandler.openUri (throws without a browser) → reuse the guarded openInBrowser.

## Handoff notes

- Planning session (Claude Code, 2026-12-07): created AGENTS/CLAUDE/GEMINI.md, PLAN, PROGRESS, DEPENDENCY_AUDIT, ADR 0001–0006,
  70 task files. No application code changed. No validation beyond the baseline build above was run.
- M00-B session (Claude Code, 2026-12-07): researched 7 repos + Android/Codex/Antigravity docs; created `.agents/` (config.yaml,
  12 roles, 7 skills, 5 workflows, templates + 2 JSON schemas), `docs/AGENT_WORKFLOW.md`, ADR-0007, S-001…S-009 tasks; updated
  AGENTS/CLAUDE/GEMINI.md, PLAN, ADR-0003, `.gitignore` (`.agents/state/`). Nothing installed. No squad validation executed;
  JSON schemas only parse-checked. No application code changed.
- CLI-lead execution session (Claude Code, 2026-12-07): ran T-001, S-001…S-008, T-002, T-012, T-003 (all merged locally with
  owner approval; nothing pushed); wrote `docs/T3CODE_INTEGRATION.md`. Final state: `main` = T-003 merge `e030216` + handoff commit, clean, no worktrees, no
  background agent processes, Gradle daemon stopped. Run artifacts (briefs, results, reviews) are in git-ignored
  `.agents/state/runs/` on this machine only.

## Handoff — for the next orchestrator (T3 Code or CLI)

1. T3 settings confirmed by owner 2026-12-07 (see `docs/T3CODE_INTEGRATION.md`). No Codex launch args in T3. Never use
   push/PR/merge buttons without approval; keep agent credits; no T3 Workflow scripts yet.
2. **Claim** the task in this file (`in-progress (orchestrator: t3code; writer …; reviewer …; date)`) before any worker starts.
3. **Pending owner decisions:** T3 adoption (ADR-0007 addendum); Detekt 2.x alpha use if 1.23.8 fails (T-005); mascot artwork
   (B-2); Git remote for CI (T-011, B-6); install an API 33 emulator image (B-7); Mapbox/Firebase credentials later (B-3, B-4).
4. **Active blockers:** B-2, B-3, B-4, B-6, B-7, B-10 (table above); none blocks T-004, T-005, D-001, D-002, D-006.
