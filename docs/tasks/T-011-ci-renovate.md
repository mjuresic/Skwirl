# T-011 — GitHub Actions CI and Renovate
P0 · M0 · ci
SPEC: §10 para 1, §10.3 bullet 1, §3.1 (Renovate, CodeQL conditional), §4.1 bullet 6   Depends on: T-006, T-009, T-010

## Goal
Credential-free CI enforcing the quality gate on push/PR.

## Scope
In: `.github/workflows/ci.yml` (actions pinned by full commit SHA, `permissions: contents: read`, JDK setup matching ADR-0001,
Gradle setup with safe caching, `./gradlew qualityCheck assembleDebug assembleRelease`, upload lint/test/kover reports);
gradle wrapper validation; `renovate.json` (grouped AndroidX/Kotlin, no automerge); CodeQL only if it works for Kotlin/Android
without blocking — else document skip; dependency licence inventory approach noted for Q-004.
Out: emulator workflows (added in W-015), pushing to a remote (needs owner authorization).

## Acceptance
- [ ] Workflow YAML validated locally (`actionlint` if available, else record not run).
- [ ] CI run evidence recorded **only** if the owner has pushed to a remote; otherwise "CI not executed: no remote".
- [ ] No secrets required; Firebase stays unconfigured in CI.

## Tests
`act` or remote run if available; otherwise local equivalent command run.

## Validation
```bash
./gradlew qualityCheck assembleDebug assembleRelease   # local equivalent of CI
git remote -v
```

## Commit
`ci: establish automated quality gates` · `chore: add Renovate dependency updates`

## Notes (T-011 worker, 2026-12-09)

**Evidence.** CI not executed: no remote (`git remote -v` is empty). Local equivalent on macOS arm64:
`./gradlew qualityCheck assembleDebug assembleRelease assembleMinifiedSmoke --continue` → BUILD SUCCESSFUL in 4m 3s,
550 tasks executed; JUnit XML: 637 tests, 0 failures, 0 errors, 5 skipped; `FIREBASE_CONFIGURED = false`.
`actionlint` not run (not installed). `renovate-config-validator` not run (not installed); JSON parses and both custom
regexes match the catalog.

**Action pins** (tag → commit read with `git ls-remote`, releases at least 14 days old):

| Action | Version | Released |
|---|---|---|
| `actions/checkout` | v7.0.1 | 2026-07-20 |
| `actions/setup-java` | v6.3.0 | 2026-11-14 |
| `gradle/actions` (`wrapper-validation`, `setup-gradle`) | v6.4.1 | 2026-10-28 |
| `actions/upload-artifact` | v7.0.2 | 2026-10-07 |

`setup-gradle` uses `cache-provider: basic` (MIT). Its default `enhanced` provider is proprietary
([DISTRIBUTION.md](https://github.com/gradle/actions/blob/v6.4.1/DISTRIBUTION.md)); switching is an owner decision.

**First remote run: expected risk.** Roborazzi goldens were recorded on macOS arm64; Linux x64 font rendering may fail
`verifyRoborazziDebug`. The gate is not weakened. If it fails, compare the uploaded diff images, then decide: record
goldens on the CI platform, or run screenshot verification on a macOS arm64 runner.

**CodeQL: skipped.** CodeQL supports Kotlin 1.8.0 to 2.4.2x
([supported languages](https://codeql.github.com/docs/codeql-overview/supported-languages-and-frameworks/), read
2026-12-09); this project is on Kotlin 2.5.0 (ADR-0001), and the toolchain is not downgraded for a secondary tool
(SPEC §3.1). Revisit when 2.5 is listed. Code scanning on a private repository also needs a GitHub paid add-on.

**Renovate.** The config does nothing until the owner pushes and enables the Renovate app. Security fix PRs bypass the
14-day wait (Renovate behaviour); nothing automerges.

**Licence inventory approach for Q-004** (not implemented):
1. Scope: what ships, i.e. `:app` `releaseRuntimeClasspath` of the unconfigured build; list the extra Firebase
   artifacts separately for a configured build. Test and build tooling are out of the shipped inventory.
2. Preferred tool: `app.cash.licensee` (SPDX allow-list that fails on an unknown or disallowed licence and writes a JSON
   report). Verify its latest stable version and AGP 9.5 / Gradle 9.9 / configuration-cache compatibility before adding it.
3. Fallback if incompatible: `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` plus a review of
   each POM's licence, committed as a dated table.
4. Non-code assets stay in `docs/ASSET_LICENSES.md`.
