# T-006 — Test infrastructure, Kover and aggregate qualityCheck task
P0 · M0 · build/test
SPEC: §4.1 bullets 2–3, §10 intro, §10.1 table   Depends on: T-004, T-005   ADRs: —

## Goal
One documented command runs every relevant gate; coverage reports are generated.

## Scope
In: catalog entries for JUnit4, kotlinx-coroutines-test, Turbine, (Truth optional), AndroidX Test, Compose UI test;
Kover 0.9.11 with XML + HTML reports (merged across modules once they exist); root `qualityCheck` task depending on actual
tasks (`spotlessCheck`, `lintDebug`, `detekt` if adopted, `testDebugUnitTest`, `koverXmlReport`) — verify wiring with
`--dry-run`; replace template example tests with a meaningful smoke test or remove them.
Out: screenshot/benchmark tooling.

## Acceptance
- [ ] `./gradlew qualityCheck --dry-run` lists every expected task; real run passes.
- [ ] Kover reports exist at documented paths; no exclusions to inflate coverage.
- [ ] AGENTS.md command section still accurate.

## Tests
Smoke test proving the JVM test + coroutine test setup works.

## Validation
```bash
./gradlew qualityCheck --dry-run | grep -E 'spotless|lint|detekt|test|kover'
./gradlew qualityCheck && ls app/build/reports/kover/
```

## Commit
`test: configure test dependencies and Kover coverage` · `build: add aggregate qualityCheck task`
