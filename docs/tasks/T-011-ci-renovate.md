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
